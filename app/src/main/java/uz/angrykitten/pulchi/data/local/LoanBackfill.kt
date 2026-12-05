package uz.angrykitten.pulchi.data.local

import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.domain.model.originEventKind
import uz.angrykitten.pulchi.domain.model.repaymentEventKind

/**
 * Reconstructs people + history from debt rows that have none (DB migration 3→4 and restoring
 * pre-v4 backups). Shared so both paths produce identical rows.
 *
 * - one contact per distinct [loanPersonKey], named after the newest (highest id) debt with that key
 * - per debt: an origin event (LENT / BORROWED) of the total, plus a repayment event
 *   (RECEIVED / PAID) of `total - remaining` when something was already paid back
 */
object LoanBackfill {

    fun contactsFor(debts: List<Debt>, now: Long): List<LoanContact> =
        debts.groupBy { loanPersonKey(it.name) }
            .map { (key, group) ->
                LoanContact(
                    name = group.maxBy { it.id }.name.trim(),
                    nameKey = key,
                    createdAt = now
                )
            }

    fun eventsFor(debts: List<Debt>, now: Long): List<LoanEvent> =
        debts.sortedBy { it.id }.flatMap { eventsFor(it, now) }

    fun eventsFor(debt: Debt, now: Long): List<LoanEvent> {
        val key = loanPersonKey(debt.name)
        val origin = LoanEvent(
            personKey = key,
            debtId = debt.id,
            kind = originEventKind(debt.direction),
            amountMinor = debt.totalAmountMinor,
            date = now,
            currency = debt.currency
        )
        val repaid = debt.totalAmountMinor - debt.remainingAmountMinor
        return if (repaid > 0L) {
            listOf(
                origin,
                LoanEvent(
                    personKey = key,
                    debtId = debt.id,
                    kind = repaymentEventKind(debt.direction),
                    amountMinor = repaid,
                    date = now,
                    note = "",
                    currency = debt.currency
                )
            )
        } else {
            listOf(origin)
        }
    }
}
