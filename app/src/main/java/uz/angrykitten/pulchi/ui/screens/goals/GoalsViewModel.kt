package uz.angrykitten.pulchi.ui.screens.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.GoalsRepository
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.data.repository.LoanSnapshot
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.fx.CurrencySnapshot
import uz.angrykitten.pulchi.domain.model.LoanEventKind
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.ui.screens.goals.debt.LoanPerson
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.LoanContact
import uz.angrykitten.pulchi.domain.model.LoanEvent
import uz.angrykitten.pulchi.domain.model.RecurringFrequency
import uz.angrykitten.pulchi.domain.model.RecurringTransaction
import uz.angrykitten.pulchi.domain.model.SavingsGoal
import uz.angrykitten.pulchi.domain.usecase.DebtSimulationComparison
import uz.angrykitten.pulchi.domain.usecase.SimulateDebtPayoffUseCase
import java.util.Calendar
import javax.inject.Inject

enum class GoalsTab(@androidx.annotation.StringRes val labelRes: Int) {
    SAVINGS(uz.angrykitten.pulchi.R.string.set_savings_title),
    DEBTS(uz.angrykitten.pulchi.R.string.goals_tab_loans),
    RECURRING(uz.angrykitten.pulchi.R.string.set_recurring_title)
}

data class MilestoneEvent(
    val goalName: String,
    val percent: Int
)

data class GoalsUiState(
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val recurring: List<RecurringTransaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    /** Base currency symbol. */
    val currencySymbol: String = "$",
    /** Payoff budget, in the base currency. */
    val monthlyPayoffBudgetMinor: Long = 0L,
    /** Payoff simulation over the debts converted to the base currency. */
    val debtSimulation: DebtSimulationComparison? = null,
    /** Lend & Borrow people, sorted by name (case-insensitive). */
    val contacts: List<LoanContact> = emptyList(),
    /** Lend & Borrow history, newest first (date DESC, id DESC). */
    val loanEvents: List<LoanEvent> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val privacyMasked: Boolean = false,
    /** Active recurring expenses converted to the base currency (each may be in its wallet's currency). */
    val recurringOutflowBaseMinor: Long = 0L,
    /** Live rates/wallets snapshot; null until the first emission. */
    val fx: CurrencySnapshot? = null,
    /** Goals with saved/target in their own currency + base (linked goals mirror their wallet). */
    val goalViews: List<GoalView> = emptyList(),
    /** Savings totals in the base currency. */
    val savingsTotals: SavingsTotals = SavingsTotals(),
    /** Loan people with per-currency balances, base totals and overdue flags. */
    val loanPeople: List<LoanPerson> = emptyList(),
    /** "Owed to you" / "You owe" in base + per currency. */
    val loanTotals: LoanTotals = LoanTotals(),
    /** Open loans past their due date (phase 3 turns these into notifications). */
    val overdueLoans: List<LoanReminder> = emptyList(),
    /** Open loans due within [LOAN_DUE_SOON_DAYS] days. */
    val dueSoonLoans: List<LoanReminder> = emptyList()
)

private data class LoanData(
    val contacts: List<LoanContact>,
    val events: List<LoanEvent>,
    val wallets: List<Wallet>,
    val privacy: Boolean
)

private data class GoalsData(
    val goals: List<SavingsGoal>,
    val debts: List<Debt>,
    val recurring: List<RecurringTransaction>,
    val categories: List<Category>,
    val transactions: List<Transaction>
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val goalsRepository: GoalsRepository,
    private val loanRepository: LoanRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val prefs: UserPreferences,
    private val simulateDebtPayoff: SimulateDebtPayoffUseCase,
    private val walletRepository: WalletRepository,
    private val baseConverter: BaseCurrencyConverter,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _milestoneEvents = MutableSharedFlow<MilestoneEvent>(extraBufferCapacity = 4)
    val milestoneEvents: SharedFlow<MilestoneEvent> = _milestoneEvents.asSharedFlow()

    private val loanData = combine(
        loanRepository.observeContacts(),
        loanRepository.observeEvents(),
        walletRepository.getActiveWallets(),
        prefs.privacyModeEnabled
    ) { contacts, events, wallets, privacy -> LoanData(contacts, events, wallets, privacy) }

    private val goalsData = combine(
        goalsRepository.getAllSavingsGoals(),
        goalsRepository.getAllDebts(),
        goalsRepository.getAllRecurring(),
        categoryTagRepository.getAllCategories(),
        // Linked goals mirror their wallet's balance, which needs the full history.
        transactionRepository.getAll()
    ) { goals, debts, recurring, categories, txs -> GoalsData(goals, debts, recurring, categories, txs) }

    val uiState: StateFlow<GoalsUiState> = combine(
        goalsData,
        loanData,
        baseConverter.snapshot
    ) { data, loans, fx ->
        val agg = aggregateGoals(
            goals = data.goals,
            debts = data.debts,
            recurring = data.recurring,
            contacts = loans.contacts,
            events = loans.events,
            txs = data.transactions,
            fx = fx,
            nowMs = System.currentTimeMillis()
        )
        val iOweTotal = agg.iOweBaseMinor
        val defaultBudget = if (iOweTotal > 0L) (iOweTotal / 12L).coerceAtLeast(100_00L) else 0L
        val effectiveBudget = defaultBudget
        val simulation = if (iOweTotal > 0L && effectiveBudget > 0L) {
            simulateDebtPayoff(debtsInBase(data.debts, fx), effectiveBudget)
        } else {
            null
        }

        GoalsUiState(
            savingsGoals = data.goals,
            debts = data.debts,
            recurring = data.recurring,
            recurringOutflowBaseMinor = agg.recurringOutflowBaseMinor,
            categories = data.categories,
            currencySymbol = fx.baseCurrency,
            monthlyPayoffBudgetMinor = effectiveBudget,
            debtSimulation = simulation,
            contacts = loans.contacts,
            loanEvents = loans.events,
            wallets = loans.wallets,
            privacyMasked = loans.privacy,
            fx = fx,
            goalViews = agg.goalViews,
            savingsTotals = agg.savingsTotals,
            loanPeople = agg.people,
            loanTotals = agg.loanTotals,
            overdueLoans = agg.reminders.overdue,
            dueSoonLoans = agg.reminders.dueSoon
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalsUiState())

    fun insertGoal(goal: SavingsGoal) = viewModelScope.launch {
        goalsRepository.insertSavingsGoal(goal)
    }

    fun updateGoal(goal: SavingsGoal) = viewModelScope.launch {
        goalsRepository.updateSavingsGoal(goal)
    }

    fun deleteGoal(goal: SavingsGoal) = viewModelScope.launch {
        goalsRepository.deleteSavingsGoal(goal)
    }

    /** Deposits into an unlinked goal, in the goal's own currency. Linked goals fill via transfers. */
    fun addToSaved(goal: SavingsGoal, amountMinor: Long) = viewModelScope.launch {
        if (amountMinor <= 0L || goal.linkedWalletId != null) return@launch
        goalsRepository.addToSaved(goal.id, amountMinor)
        if (goal.targetAmountMinor <= 0L) return@launch
        val newSaved = goal.savedAmountMinor + amountMinor
        val pct = ((newSaved * 100.0) / goal.targetAmountMinor).toInt()
        val milestones = listOf(25 to 1, 50 to 2, 75 to 4, 100 to 8)
        var newMask = goal.celebratedMask
        var highestReached = 0
        for ((threshold, bit) in milestones) {
            if (pct >= threshold && (goal.celebratedMask and bit) == 0) {
                newMask = newMask or bit
                highestReached = threshold
            }
        }
        if (newMask != goal.celebratedMask) {
            goalsRepository.updateCelebratedMask(goal.id, newMask)
            if (highestReached > 0) {
                _milestoneEvents.tryEmit(MilestoneEvent(goal.name, highestReached))
            }
        }
    }

    fun insertDebt(debt: Debt) = viewModelScope.launch {
        goalsRepository.insertDebt(debt)
    }

    /**
     * Saves an edited loan and keeps its opening history entry in step (amount, currency, due
     * date), so the timeline and the loan never disagree.
     */
    fun updateDebt(debt: Debt) = viewModelScope.launch {
        goalsRepository.updateDebt(debt)
        val origin = uiState.value.loanEvents.firstOrNull {
            it.debtId == debt.id && (it.kind == LoanEventKind.LENT || it.kind == LoanEventKind.BORROWED)
        } ?: return@launch
        if (origin.amountMinor != debt.totalAmountMinor || origin.currency != debt.currency) {
            loanRepository.updateEvent(
                eventId = origin.id,
                amountMinor = debt.totalAmountMinor,
                date = origin.date,
                note = origin.note,
                currency = debt.currency,
                walletId = origin.walletId,
                dueDate = debt.dueDate
            )
        }
    }

    fun deleteDebt(debt: Debt) = viewModelScope.launch {
        goalsRepository.deleteDebt(debt)
    }

    fun updateDebtRemaining(debtId: Long, remainingMinor: Long) = viewModelScope.launch {
        goalsRepository.updateDebtRemaining(debtId, remainingMinor.coerceAtLeast(0L))
    }

    // ---- Lend & Borrow: people + history ----

    fun addContact(name: String, phone: String = "", note: String = "") = viewModelScope.launch {
        if (name.isBlank()) return@launch
        loanRepository.addContact(name, phone, note)
    }

    fun updateContact(id: Long, name: String, phone: String, note: String) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        loanRepository.updateContact(id, name, phone, note)
    }

    /** Deletes the person, their history and all their loans. Confirm in the UI first. */
    fun deleteContact(nameKey: String) = viewModelScope.launch {
        loanRepository.deleteContact(nameKey)
    }

    fun recordLoan(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long = System.currentTimeMillis(),
        dueDate: Long? = null,
        note: String = "",
        currency: String? = null,
        walletId: Long? = null
    ) = viewModelScope.launch {
        if (personName.isBlank() || amountMinor <= 0L) return@launch
        val cur = currency ?: uiState.value.fx?.baseCurrency ?: prefs.currencySymbol.first()
        loanRepository.recordLoan(personName, direction, amountMinor, date, dueDate, note, cur, walletId)
    }

    fun recordRepayment(
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        date: Long = System.currentTimeMillis(),
        note: String = "",
        /** Only loans in this currency are paid down. */
        currency: String? = null,
        walletId: Long? = null
    ) = viewModelScope.launch {
        if (personName.isBlank() || amountMinor <= 0L) return@launch
        val cur = currency ?: uiState.value.fx?.baseCurrency ?: prefs.currencySymbol.first()
        loanRepository.recordRepayment(personName, direction, amountMinor, date, note, cur, walletId)
    }

    fun recordRepaymentOnDebt(
        debtId: Long,
        amountMinor: Long,
        date: Long = System.currentTimeMillis(),
        note: String = "",
        walletId: Long? = null
    ) = viewModelScope.launch {
        if (amountMinor <= 0L) return@launch
        loanRepository.recordRepaymentOnDebt(debtId, amountMinor, date, note, walletId)
    }

    /** Edits one history entry (see [LoanRepository.updateEvent] for how balances follow). */
    fun updateLoanEntry(
        event: LoanEvent,
        amountMinor: Long,
        date: Long,
        note: String,
        currency: String,
        walletId: Long?,
        dueDate: Long?
    ) = viewModelScope.launch {
        if (amountMinor <= 0L) return@launch
        loanRepository.updateEvent(event.id, amountMinor, date, note, currency, walletId, dueDate)
    }

    fun togglePauseRecurring(r: RecurringTransaction) = viewModelScope.launch {
        goalsRepository.updateRecurring(r.copy(isPaused = !r.isPaused))
    }

    fun skipNextOccurrence(r: RecurringTransaction) = viewModelScope.launch {
        // Step along the rule's own schedule (start + n periods) rather than chaining from
        // nextDue, which drifts for the 29th-31st (31 Jan → 28 Feb → 28 Mar).
        val n = uz.angrykitten.pulchi.worker.RecurringSchedule.firstIndexOnOrAfter(r.startDate, r.frequency, r.nextDue)
        val next = uz.angrykitten.pulchi.worker.RecurringSchedule.occurrence(r.startDate, r.frequency, n + 1)
        goalsRepository.updateRecurring(r.copy(nextDue = next))
    }

    fun deleteRecurring(r: RecurringTransaction) = viewModelScope.launch {
        goalsRepository.deleteRecurring(r)
    }

    fun insertRecurring(r: RecurringTransaction) = viewModelScope.launch {
        goalsRepository.insertRecurring(r)
    }

    fun updateRecurring(r: RecurringTransaction) = viewModelScope.launch {
        goalsRepository.updateRecurring(r)
    }

    // ---- Undoable deletes (UI shows "Deleted · Undo") ----

    fun deleteGoal(goal: SavingsGoal, onDeleted: () -> Unit) = viewModelScope.launch {
        goalsRepository.deleteSavingsGoal(goal)
        onDeleted()
    }

    /** Re-inserts with the same id, so it comes back exactly as it was. */
    fun restoreGoal(goal: SavingsGoal) = viewModelScope.launch { goalsRepository.insertSavingsGoal(goal) }

    fun deleteRecurring(r: RecurringTransaction, onDeleted: () -> Unit) = viewModelScope.launch {
        goalsRepository.deleteRecurring(r)
        onDeleted()
    }

    fun restoreRecurring(r: RecurringTransaction) = viewModelScope.launch { goalsRepository.insertRecurring(r) }

    fun deleteDebtUndoable(debt: Debt, onDeleted: (LoanSnapshot) -> Unit) = viewModelScope.launch {
        onDeleted(loanRepository.deleteDebtUndoable(debt))
    }

    fun deleteContactUndoable(nameKey: String, onDeleted: (LoanSnapshot) -> Unit) = viewModelScope.launch {
        onDeleted(loanRepository.deleteContactUndoable(nameKey))
    }

    fun deleteLoanEventUndoable(event: LoanEvent, onDeleted: (LoanSnapshot) -> Unit) = viewModelScope.launch {
        onDeleted(loanRepository.deleteEventUndoable(event))
    }

    fun restoreLoans(snapshot: LoanSnapshot) = viewModelScope.launch { loanRepository.restore(snapshot) }

    companion object {
        fun advanceDate(fromMs: Long, frequency: RecurringFrequency): Long {
            val cal = Calendar.getInstance().apply { timeInMillis = fromMs }
            when (frequency) {
                RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
                RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
            }
            return cal.timeInMillis
        }
    }
}
