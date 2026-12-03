package uz.angrykitten.pulchi.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import uz.angrykitten.pulchi.data.local.AppDatabase
import uz.angrykitten.pulchi.data.local.DebtDao
import uz.angrykitten.pulchi.data.local.LoanBackfill
import uz.angrykitten.pulchi.data.local.LoanContactDao
import uz.angrykitten.pulchi.data.local.LoanEventDao
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.domain.model.originEventKind
import uz.angrykitten.pulchi.domain.model.repaymentEventKind
import javax.inject.Inject
import javax.inject.Singleton

/**
 * People you lend to / borrow from and the history of every loan and repayment.
 * Debt rows stay the source of truth for open balances; events are the audit trail.
 */
@Singleton
class LoanRepository @Inject constructor(
    private val db: AppDatabase,
    private val contactDao: LoanContactDao,
    private val eventDao: LoanEventDao,
    private val debtDao: DebtDao
) {
    fun observeContacts(): Flow<List<LoanContact>> = contactDao.observeAll()

    fun observeEvents(): Flow<List<LoanEvent>> = eventDao.observeAll()

    /** Returns the contact for [name]'s key, creating it if missing. */
    suspend fun ensureContact(name: String): LoanContact = db.withTransaction {
        val key = loanPersonKey(name)
        contactDao.getByKey(key) ?: run {
            val contact = LoanContact(name = name.trim(), nameKey = key)
            val id = contactDao.insert(contact)
            if (id > 0L) contact.copy(id = id) else requireNotNull(contactDao.getByKey(key))
        }
    }

    /** Creates a contact; returns the existing id if one with the same key already exists. */
    suspend fun addContact(name: String, phone: String = "", note: String = ""): Long = db.withTransaction {
        val key = loanPersonKey(name)
        contactDao.getByKey(key)?.id ?: run {
            val id = contactDao.insert(LoanContact(name = name.trim(), nameKey = key, phone = phone.trim(), note = note.trim()))
            if (id > 0L) id else requireNotNull(contactDao.getByKey(key)).id
        }
    }

    /**
     * Edits a contact. Renaming also renames that person's debts and re-keys their events.
     * If the new name collides with another contact, this one is merged into it.
     */
    suspend fun updateContact(id: Long, name: String, phone: String, note: String) {
        db.withTransaction {
            val current = contactDao.getById(id) ?: return@withTransaction
            val newName = name.trim()
            val oldKey = current.nameKey
            val newKey = loanPersonKey(newName)

            if (newName != current.name) {
                val ids = debtDao.getAllOnce().filter { loanPersonKey(it.name) == oldKey }.map { it.id }
                if (ids.isNotEmpty()) debtDao.renameAll(ids, newName)
            }

            if (newKey == oldKey) {
                contactDao.update(current.copy(name = newName, phone = phone.trim(), note = note.trim()))
                return@withTransaction
            }

            eventDao.renamePersonKey(oldKey, newKey)
            val target = contactDao.getByKey(newKey)
            if (target != null && target.id != current.id) {
                contactDao.deleteById(current.id)
                contactDao.update(
                    target.copy(
                        name = newName,
                        phone = phone.trim().ifBlank { target.phone },
                        note = note.trim().ifBlank { target.note },
                        createdAt = minOf(target.createdAt, current.createdAt)
                    )
                )
            } else {
                contactDao.update(current.copy(name = newName, nameKey = newKey, phone = phone.trim(), note = note.trim()))
            }
        }
    }

    /** Deletes the contact, all of their events and all of their debts. */
    suspend fun deleteContact(nameKey: String) {
        db.withTransaction {
            val ids = debtDao.getAllOnce().filter { loanPersonKey(it.name) == nameKey }.map { it.id }
            if (ids.isNotEmpty()) debtDao.deleteAllByIds(ids)
            eventDao.deleteByPersonKey(nameKey)
            contactDao.deleteByKey(nameKey)
        }
    }

    /** Records a new loan (lent if [direction] is OWED_TO_ME, borrowed if I_OWE). Returns the debt id. */
    suspend fun recordLoan(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        dueDate: Long?,
        note: String
    ): Long = db.withTransaction {
        val contact = ensureContact(personName)
        val debtId = debtDao.insert(
            Debt(
                name = contact.name,
                totalAmountMinor = amountMinor,
                remainingAmountMinor = amountMinor,
                dueDate = dueDate,
                direction = direction
            )
        )
        eventDao.insert(
            LoanEvent(
                personKey = contact.nameKey,
                debtId = debtId,
                kind = originEventKind(direction),
                amountMinor = amountMinor,
                date = date,
                note = note.trim()
            )
        )
        debtId
    }

    /**
     * Applies a repayment to the person's open debts in [direction], oldest first, and logs one
     * event (RECEIVED for OWED_TO_ME, PAID for I_OWE). Returns the amount actually applied
     * (capped at what is open); nothing is logged when that is 0.
     */
    suspend fun recordRepayment(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        note: String
    ): Long = db.withTransaction {
        if (amountMinor <= 0L) return@withTransaction 0L
        val key = loanPersonKey(personName)
        val open = debtDao.getAllOnce()
            .filter { loanPersonKey(it.name) == key && it.direction == direction && it.remainingAmountMinor > 0L }
            .sortedBy { it.id }
        var left = amountMinor
        val touched = mutableListOf<Long>()
        for (debt in open) {
            if (left <= 0L) break
            val pay = minOf(left, debt.remainingAmountMinor)
            debtDao.updateRemaining(debt.id, debt.remainingAmountMinor - pay)
            touched += debt.id
            left -= pay
        }
        val applied = amountMinor - left
        if (applied > 0L) {
            ensureContact(personName)
            eventDao.insert(
                LoanEvent(
                    personKey = key,
                    debtId = touched.singleOrNull(),
                    kind = repaymentEventKind(direction),
                    amountMinor = applied,
                    date = date,
                    note = note.trim()
                )
            )
        }
        applied
    }

    /** Repays a single debt (capped at its remaining amount) and logs the event. Returns the amount applied. */
    suspend fun recordRepaymentOnDebt(
        debtId: Long,
        amountMinor: Long,
        date: Long = System.currentTimeMillis(),
        note: String = ""
    ): Long = db.withTransaction {
        val debt = debtDao.getById(debtId) ?: return@withTransaction 0L
        val applied = amountMinor.coerceIn(0L, debt.remainingAmountMinor.coerceAtLeast(0L))
        if (applied == 0L) return@withTransaction 0L
        debtDao.updateRemaining(debtId, debt.remainingAmountMinor - applied)
        val contact = ensureContact(debt.name)
        eventDao.insert(
            LoanEvent(
                personKey = contact.nameKey,
                debtId = debtId,
                kind = repaymentEventKind(debt.direction),
                amountMinor = applied,
                date = date,
                note = note.trim()
            )
        )
        applied
    }

    // ---- Hooks for the legacy Debt CRUD paths (GoalsRepository / BudgetRepository) ----

    /**
     * Inserts/replaces a debt. When it creates a new row, the person is ensured and the debt's
     * history is logged the same way the v4 migration backfills it.
     */
    suspend fun insertDebtWithHistory(debt: Debt): Long = db.withTransaction {
        val isNew = debt.id == 0L || debtDao.getById(debt.id) == null
        val id = debtDao.insert(debt)
        if (isNew) {
            ensureContact(debt.name)
            eventDao.insertAll(LoanBackfill.eventsFor(debt.copy(id = id), System.currentTimeMillis()))
        }
        id
    }

    /** Updates a debt; if its person changed, ensures the new contact and re-keys its events. */
    suspend fun updateDebtWithHistory(debt: Debt) {
        db.withTransaction {
            val before = debtDao.getById(debt.id)
            debtDao.update(debt)
            val newKey = loanPersonKey(debt.name)
            if (before != null && loanPersonKey(before.name) != newKey) {
                ensureContact(debt.name)
                eventDao.setPersonKeyForDebt(debt.id, newKey)
            }
        }
    }

    /** Deletes a debt together with its events. */
    suspend fun deleteDebtWithHistory(debt: Debt) {
        db.withTransaction {
            eventDao.deleteByDebtId(debt.id)
            debtDao.delete(debt)
        }
    }
}
