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
import uz.angrykitten.pulchi.domain.model.LoanEventKind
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

    /**
     * Records a new loan (lent if [direction] is OWED_TO_ME, borrowed if I_OWE). Returns the debt id.
     *
     * [currency] = currency of [amountMinor] (null = base). With [walletId] the money moved through
     * that wallet: lending takes it out, borrowing puts it in (balance only — never income/expense).
     */
    suspend fun recordLoan(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        dueDate: Long?,
        note: String,
        currency: String? = null,
        walletId: Long? = null
    ): Long = db.withTransaction {
        val contact = ensureContact(personName)
        val debtId = debtDao.insert(
            Debt(
                name = contact.name,
                totalAmountMinor = amountMinor,
                remainingAmountMinor = amountMinor,
                dueDate = dueDate,
                direction = direction,
                currency = currency
            )
        )
        eventDao.insert(
            LoanEvent(
                personKey = contact.nameKey,
                debtId = debtId,
                kind = originEventKind(direction),
                amountMinor = amountMinor,
                date = date,
                note = note.trim(),
                currency = currency,
                walletId = walletId
            )
        )
        debtId
    }

    /**
     * Applies a repayment to the person's open debts in [direction], oldest first, and logs one
     * event (RECEIVED for OWED_TO_ME, PAID for I_OWE). Returns the amount actually applied
     * (capped at what is open); nothing is logged when that is 0.
     *
     * With [currency] only loans in that currency (or legacy loans without one) are paid down;
     * null keeps the legacy behaviour (all loans). With [walletId] the money moved through that
     * wallet (received → in, paid → out).
     */
    suspend fun recordRepayment(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long,
        note: String,
        currency: String? = null,
        walletId: Long? = null
    ): Long = db.withTransaction {
        if (amountMinor <= 0L) return@withTransaction 0L
        val key = loanPersonKey(personName)
        val open = debtDao.getAllOnce()
            .filter { loanPersonKey(it.name) == key && it.direction == direction && it.remainingAmountMinor > 0L }
            .filter { currency == null || it.currency == null || it.currency == currency }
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
                    note = note.trim(),
                    currency = currency ?: open.firstOrNull { it.id in touched }?.currency,
                    walletId = walletId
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
        note: String = "",
        walletId: Long? = null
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
                note = note.trim(),
                currency = debt.currency,
                walletId = walletId
            )
        )
        applied
    }

    /**
     * Edits one history entry and keeps balances consistent. Returns the saved entry (null when
     * it no longer exists).
     *  - Origin (lent / borrowed): the loan's total follows [amountMinor] (what was already repaid
     *    stays repaid); its currency and [dueDate] follow too, and the loan's repayments are
     *    relabelled to the new currency (the user is correcting the loan's currency).
     *  - Repayment: the change in amount is paid down / given back on the same loan(s) in the
     *    entry's currency, capped at what is open; its currency always stays the loan's, so
     *    [currency] and [dueDate] are ignored.
     * [walletId], [date] and [note] are always taken as given.
     */
    suspend fun updateEvent(
        eventId: Long,
        amountMinor: Long,
        date: Long,
        note: String,
        currency: String?,
        walletId: Long?,
        dueDate: Long?
    ): LoanEvent? = db.withTransaction {
        val old = eventDao.getById(eventId) ?: return@withTransaction null
        if (amountMinor <= 0L) return@withTransaction old
        val isOrigin = old.kind == LoanEventKind.LENT || old.kind == LoanEventKind.BORROWED
        val saved = if (isOrigin) {
            val debt = old.debtId?.let { debtDao.getById(it) }
            if (debt != null) {
                val repaid = (debt.totalAmountMinor - debt.remainingAmountMinor).coerceAtLeast(0L)
                debtDao.update(
                    debt.copy(
                        totalAmountMinor = amountMinor,
                        remainingAmountMinor = (amountMinor - repaid).coerceAtLeast(0L),
                        currency = currency,
                        dueDate = dueDate
                    )
                )
                if (currency != debt.currency) {
                    val relabel = eventDao.getAll()
                        .filter { it.debtId == debt.id && it.id != old.id && it.currency != currency }
                        .map { it.copy(currency = currency) }
                    if (relabel.isNotEmpty()) eventDao.updateAll(relabel)
                }
            }
            old.copy(amountMinor = amountMinor, date = date, note = note.trim(), currency = currency, walletId = walletId)
        } else {
            val direction = if (old.kind == LoanEventKind.RECEIVED) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE
            val single = old.debtId?.let { debtDao.getById(it) }
            val cur = single?.currency ?: old.currency
            val candidates = single?.let { listOf(it) } ?: debtDao.getAllOnce().filter {
                loanPersonKey(it.name) == old.personKey && it.direction == direction &&
                    (cur == null || it.currency == null || it.currency == cur)
            }
            var applied = old.amountMinor
            val delta = amountMinor - old.amountMinor
            if (delta > 0L) {
                var left = delta
                for (d in candidates.sortedBy { it.id }) {
                    if (left <= 0L) break
                    val pay = minOf(left, d.remainingAmountMinor.coerceAtLeast(0L))
                    if (pay > 0L) {
                        debtDao.updateRemaining(d.id, d.remainingAmountMinor - pay)
                        left -= pay
                        applied += pay
                    }
                }
            } else if (delta < 0L) {
                var left = -delta
                for (d in candidates.sortedByDescending { it.id }) {
                    if (left <= 0L) break
                    val room = (d.totalAmountMinor - d.remainingAmountMinor).coerceAtLeast(0L)
                    val give = minOf(room, left)
                    if (give > 0L) {
                        debtDao.updateRemaining(d.id, d.remainingAmountMinor + give)
                        left -= give
                        applied -= give
                    }
                }
            }
            old.copy(amountMinor = applied, date = date, note = note.trim(), currency = cur, walletId = walletId)
        }
        eventDao.updateAll(listOf(saved))
        saved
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

    // ---- Undoable deletes: every delete returns a snapshot that [restore] puts back exactly ----

    /** Deletes a person with all their loans and history. */
    suspend fun deleteContactUndoable(nameKey: String): LoanSnapshot = db.withTransaction {
        val snapshot = LoanSnapshot(
            contact = contactDao.getByKey(nameKey),
            debts = debtDao.getAllOnce().filter { loanPersonKey(it.name) == nameKey },
            events = eventDao.getAll().filter { it.personKey == nameKey }
        )
        deleteContact(nameKey)
        snapshot
    }

    /** Deletes one loan and its events. */
    suspend fun deleteDebtUndoable(debt: Debt): LoanSnapshot = db.withTransaction {
        val snapshot = LoanSnapshot(
            contact = null,
            debts = listOfNotNull(debtDao.getById(debt.id) ?: debt),
            events = eventDao.getAll().filter { it.debtId == debt.id }
        )
        deleteDebtWithHistory(debt)
        snapshot
    }

    /**
     * Deletes one history entry and keeps balances consistent:
     *  - an origin entry (lent / borrowed) removes its whole loan;
     *  - a repayment puts its amount back on the loan(s) it paid down.
     */
    suspend fun deleteEventUndoable(event: LoanEvent): LoanSnapshot = db.withTransaction {
        val isOrigin = event.kind == LoanEventKind.LENT || event.kind == LoanEventKind.BORROWED
        val debtId = event.debtId
        if (isOrigin && debtId != null) {
            val debt = debtDao.getById(debtId)
            if (debt != null) return@withTransaction deleteDebtUndoable(debt)
        }
        val touchedBefore = mutableListOf<Debt>()
        if (!isOrigin) {
            val direction = if (event.kind == LoanEventKind.RECEIVED) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE
            val candidates = if (debtId != null) {
                listOfNotNull(debtDao.getById(debtId))
            } else {
                // Spread repayment: give it back newest-first to this person's loans in that direction
                // and currency (the same loans recordRepayment / updateEvent pay down).
                val cur = event.currency
                debtDao.getAllOnce()
                    .filter {
                        loanPersonKey(it.name) == event.personKey && it.direction == direction &&
                            (cur == null || it.currency == null || it.currency == cur)
                    }
                    .sortedByDescending { it.id }
            }
            var left = event.amountMinor
            for (d in candidates) {
                if (left <= 0L) break
                val room = (d.totalAmountMinor - d.remainingAmountMinor).coerceAtLeast(0L)
                val give = minOf(room, left)
                if (give > 0L) {
                    touchedBefore += d
                    debtDao.updateRemaining(d.id, d.remainingAmountMinor + give)
                    left -= give
                }
            }
        }
        eventDao.deleteById(event.id)
        LoanSnapshot(contact = null, debts = touchedBefore, events = listOf(event))
    }

    /** Puts back everything captured by one of the undoable deletes. */
    suspend fun restore(snapshot: LoanSnapshot) {
        db.withTransaction {
            snapshot.contact?.let { c -> if (contactDao.getByKey(c.nameKey) == null) contactDao.insert(c) }
            snapshot.debts.forEach { debtDao.insert(it) }
            if (snapshot.events.isNotEmpty()) eventDao.insertAll(snapshot.events)
        }
    }
}

/** What an undoable loan delete removed or changed, so it can be put back as it was. */
data class LoanSnapshot(
    val contact: LoanContact?,
    val debts: List<Debt>,
    val events: List<LoanEvent>
)
