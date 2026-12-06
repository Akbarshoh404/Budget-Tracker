package uz.angrykitten.pulchi.ui.screens.goals

import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.loanPersonKey
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanPerson
import uz.angrykitten.pulchi.ui.screens.goals.debt.groupLoanPeople
import java.util.Calendar
import java.util.concurrent.TimeUnit

/*
 * Pure aggregation behind the Goals tab (savings, loans, recurring). Everything here is plain
 * Kotlin so it is unit-tested without Android; GoalsViewModel only wires flows into it.
 *
 * Rule of thumb: rows show amounts in their OWN currency, totals are converted to the base
 * currency through [CurrencySnapshot], and per-currency breakdowns are never summed raw.
 */

/** An amount in one currency (symbol as stored on wallets / prefs). */
data class CurrencyAmount(val currency: String, val minor: Long)

/** Base currency first, then the registry's display order, unknown symbols last (A→Z). */
fun orderCurrencies(amounts: Map<String, Long>, base: String): List<CurrencyAmount> {
    val order = FxCurrencies.supportedSymbols
    return amounts.entries
        .filter { it.value != 0L }
        .sortedWith(
            compareBy<Map.Entry<String, Long>> { if (it.key == base) -1 else order.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                .thenBy { it.key }
        )
        .map { CurrencyAmount(it.key, it.value) }
}

/** Currency a debt's amounts are in (legacy null = base). */
fun debtCurrency(debt: Debt, base: String): String = debt.currency ?: base

// ---------------------------------------------------------------- Savings goals

/** A goal resolved against live wallets and rates. */
data class GoalView(
    val goal: SavingsGoal,
    /** Currency of [savedMinor] / [targetMinor]. */
    val currency: String,
    val savedMinor: Long,
    val targetMinor: Long,
    val savedBaseMinor: Long,
    val targetBaseMinor: Long,
    /** Non-null when the goal mirrors this wallet's balance (deposits go through transfers). */
    val linkedWallet: Wallet?
) {
    val isLinked: Boolean get() = linkedWallet != null
    val progress: Float
        get() = if (targetMinor > 0L) (savedMinor.toFloat() / targetMinor.toFloat()).coerceIn(0f, 1f) else 0f
    val done: Boolean get() = targetMinor > 0L && savedMinor >= targetMinor
}

data class SavingsTotals(
    val savedBaseMinor: Long = 0L,
    val targetBaseMinor: Long = 0L,
    val count: Int = 0
) {
    val progress: Float
        get() = if (targetBaseMinor > 0L) (savedBaseMinor.toFloat() / targetBaseMinor.toFloat()).coerceIn(0f, 1f) else 0f
}

fun goalViews(goals: List<SavingsGoal>, txs: List<Transaction>, fx: CurrencySnapshot): List<GoalView> =
    goals.map { goal ->
        val linked = fx.wallet(goal.linkedWalletId)
        val saved = fx.goalSavedMinor(goal, txs)
        val currency = fx.goalCurrency(goal)
        GoalView(
            goal = goal,
            currency = currency,
            savedMinor = saved,
            targetMinor = goal.targetAmountMinor,
            savedBaseMinor = fx.currencyToBaseMinor(saved, currency),
            targetBaseMinor = fx.goalTargetBaseMinor(goal),
            linkedWallet = linked
        )
    }

/** Totals in the base currency (a $500 goal and a 5,000,000 so'm goal are never added raw). */
fun savingsTotals(views: List<GoalView>): SavingsTotals = SavingsTotals(
    savedBaseMinor = views.sumOf { it.savedBaseMinor },
    targetBaseMinor = views.sumOf { it.targetBaseMinor },
    count = views.size
)

// ---------------------------------------------------------------- Loans

/** Open balances per currency and their base-currency totals, for the summary tiles. */
data class LoanTotals(
    val owedToMeBaseMinor: Long = 0L,
    val iOweBaseMinor: Long = 0L,
    val owedToMeByCurrency: List<CurrencyAmount> = emptyList(),
    val iOweByCurrency: List<CurrencyAmount> = emptyList()
)

fun loanTotals(debts: List<Debt>, fx: CurrencySnapshot): LoanTotals {
    val base = fx.baseCurrency
    val open = debts.filter { it.remainingAmountMinor > 0L }
    fun byCurrency(dir: DebtDirection) = orderCurrencies(
        open.filter { it.direction == dir }
            .groupBy { debtCurrency(it, base) }
            .mapValues { (_, list) -> list.sumOf { it.remainingAmountMinor } },
        base
    )
    return LoanTotals(
        owedToMeBaseMinor = open.filter { it.direction == DebtDirection.OWED_TO_ME }.sumOf { fx.debtRemainingBaseMinor(it) },
        iOweBaseMinor = open.filter { it.direction == DebtDirection.I_OWE }.sumOf { fx.debtRemainingBaseMinor(it) },
        owedToMeByCurrency = byCurrency(DebtDirection.OWED_TO_ME),
        iOweByCurrency = byCurrency(DebtDirection.I_OWE)
    )
}

/** An open loan with a due date that is past or close. */
data class LoanReminder(
    val debt: Debt,
    val personKey: String,
    val dueDate: Long,
    /** Whole days from today to the due date (negative = overdue). */
    val daysLeft: Int
) {
    val overdue: Boolean get() = daysLeft < 0
}

data class LoanReminders(
    val overdue: List<LoanReminder> = emptyList(),
    val dueSoon: List<LoanReminder> = emptyList()
) {
    val overdueKeys: Set<String> get() = overdue.mapTo(HashSet()) { it.personKey }
    val dueSoonKeys: Set<String> get() = dueSoon.mapTo(HashSet()) { it.personKey }
}

const val LOAN_DUE_SOON_DAYS = 3

private val DAY_MS = TimeUnit.DAYS.toMillis(1)

/** Local midnight at the start of [ms]'s day. */
fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * Open loans that are overdue (due before today) or due within [soonDays] days (today included).
 * Sorted by due date, oldest first. Settled loans never remind.
 */
fun loanReminders(debts: List<Debt>, nowMs: Long, soonDays: Int = LOAN_DUE_SOON_DAYS): LoanReminders {
    val today = startOfDay(nowMs)
    val all = debts
        .filter { it.remainingAmountMinor > 0L && it.dueDate != null }
        .map { d ->
            val due = d.dueDate!!
            // Rounded so a DST shift (23h / 25h day) still counts as one day.
            val days = Math.round((startOfDay(due) - today) / DAY_MS.toDouble()).toInt()
            LoanReminder(d, loanPersonKey(d.name), due, days)
        }
        .sortedBy { it.dueDate }
    return LoanReminders(
        overdue = all.filter { it.daysLeft < 0 },
        dueSoon = all.filter { it.daysLeft in 0..soonDays }
    )
}

/** Debts with their amounts converted to the base currency — for the payoff simulation only. */
fun debtsInBase(debts: List<Debt>, fx: CurrencySnapshot): List<Debt> = debts.map {
    it.copy(
        totalAmountMinor = fx.debtTotalBaseMinor(it),
        remainingAmountMinor = fx.debtRemainingBaseMinor(it),
        currency = fx.baseCurrency
    )
}

// ---------------------------------------------------------------- Recurring

/** Currency a recurring item's amount is in: its own, else its wallet's (no wallet = base). */
fun recurringCurrency(r: RecurringTransaction, fx: CurrencySnapshot): String = r.currency ?: fx.currencyOf(r.walletId)

/**
 * One recurring amount in the base currency. Rules in their wallet's currency use the wallet's
 * rate (manual rates included, as before); rules in another currency use that currency's rate.
 */
fun recurringBaseMinor(r: RecurringTransaction, fx: CurrencySnapshot): Long {
    val cur = r.currency
    return if (cur == null || cur == fx.currencyOf(r.walletId)) fx.toBaseMinor(r.amountMinor, r.walletId)
    else fx.currencyToBaseMinor(r.amountMinor, cur)
}

/** Active recurring expenses, each converted from its own currency to the base currency. */
fun recurringOutflowBaseMinor(recurring: List<RecurringTransaction>, fx: CurrencySnapshot): Long =
    recurring.filter { !it.isPaused && it.type == TransactionType.EXPENSE }
        .sumOf { recurringBaseMinor(it, fx) }

// ---------------------------------------------------------------- Whole tab

/** Everything the Goals tab derives from raw rows + the live currency snapshot. */
data class GoalsAggregates(
    val goalViews: List<GoalView>,
    val savingsTotals: SavingsTotals,
    val people: List<LoanPerson>,
    val loanTotals: LoanTotals,
    val reminders: LoanReminders,
    val recurringOutflowBaseMinor: Long,
    /** Open "I owe" loans in the base currency (drives the payoff simulation). */
    val iOweBaseMinor: Long
)

fun aggregateGoals(
    goals: List<SavingsGoal>,
    debts: List<Debt>,
    recurring: List<RecurringTransaction>,
    contacts: List<LoanContact>,
    events: List<LoanEvent>,
    txs: List<Transaction>,
    fx: CurrencySnapshot,
    nowMs: Long
): GoalsAggregates {
    val views = goalViews(goals, txs, fx)
    val totals = loanTotals(debts, fx)
    return GoalsAggregates(
        goalViews = views,
        savingsTotals = savingsTotals(views),
        people = groupLoanPeople(debts, contacts, events, fx, nowMs),
        loanTotals = totals,
        reminders = loanReminders(debts, nowMs),
        recurringOutflowBaseMinor = recurringOutflowBaseMinor(recurring, fx),
        iOweBaseMinor = totals.iOweBaseMinor
    )
}
