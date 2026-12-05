package uz.angrykitten.pulchi.ui.screens.capture

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.capture.CapturePreferences
import uz.angrykitten.pulchi.capture.CaptureRepository
import uz.angrykitten.pulchi.capture.CaptureSuggester
import uz.angrykitten.pulchi.capture.CaptureSuggestion
import uz.angrykitten.pulchi.capture.CapturedPayment
import uz.angrykitten.pulchi.data.fx.FxRateSource
import uz.angrykitten.pulchi.data.local.CategoryDao
import uz.angrykitten.pulchi.data.local.TransactionDao
import uz.angrykitten.pulchi.data.local.WalletDao
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.screens.transactions.entry.EntryPrefill
import uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemoryBuilder
import javax.inject.Inject
import kotlin.math.roundToLong

/** One inbox card: the capture plus what Pulchi proposes for it. */
@Immutable
data class InboxRow(
    val item: CapturedPayment,
    val suggestion: CaptureSuggestion,
    val category: Category?,
    val wallet: Wallet?
)

@Immutable
data class CaptureInboxState(
    val rows: List<InboxRow> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val enabled: Boolean = false,
    val loaded: Boolean = false
)

/**
 * The inbox's write side (add / undo / ignore), free of Android and ViewModel plumbing so it is
 * unit-testable against an in-memory database.
 */
class CaptureInboxActions(
    private val repository: CaptureRepository,
    private val rates: FxRateSource
) {
    private fun convert(minor: Long, from: String, to: String): Long {
        val r = rates.rate(from, to) ?: return minor
        return (minor * r).roundToLong()
    }

    /** Inserts the proposed transaction and marks the capture added. Returns the transaction id. */
    suspend fun add(row: InboxRow, fallbackCategoryId: Long): Long {
        val tx = CaptureSuggester.toTransaction(row.item, row.suggestion, row.wallet?.currency, fallbackCategoryId, ::convert)
        return repository.addAsTransaction(row.item.id, tx)
    }

    /**
     * "Edit & add": the add sheet's pre-fill for [row] (the suggestion, in the currency that was
     * paid). Nothing is stored until the user saves; then [markAdded] links the capture.
     */
    fun prefill(row: InboxRow): EntryPrefill = EntryPrefill(
        type = row.suggestion.type,
        amountMinor = row.item.amountMinor,
        currency = row.item.currency,
        payee = row.suggestion.payee,
        categoryId = row.suggestion.categoryId,
        walletId = row.suggestion.walletId,
        dateMillis = row.item.postedAt
    )

    suspend fun markAdded(itemId: Long, txId: Long?) = repository.markAdded(itemId, txId)
    suspend fun undoAdd(itemId: Long, txId: Long) = repository.undoAdd(itemId, txId)
    suspend fun ignore(itemId: Long) = repository.ignore(itemId)
    suspend fun unignore(itemId: Long) = repository.restorePending(itemId)
}

@HiltViewModel
class CaptureInboxViewModel @Inject constructor(
    private val repository: CaptureRepository,
    private val prefs: CapturePreferences,
    categoryDao: CategoryDao,
    walletDao: WalletDao,
    transactionDao: TransactionDao,
    rates: FxRateSource
) : ViewModel() {

    private val actions = CaptureInboxActions(repository, rates)

    private val memories = transactionDao.observePayeeHistory(500).map { PayeeMemoryBuilder.build(it) }
    private val lastWallets = transactionDao.observeLastPerType().map { list -> list.associate { it.type to it.walletId } }
    private val usage = transactionDao.observeCategoryUsage().map { rows ->
        rows.groupBy { it.type }.mapValues { (_, r) -> r.associate { it.categoryId to it.uses } }
    }
    private val context = combine(categoryDao.getAll(), walletDao.getActive(), memories, lastWallets, usage) { c, w, m, l, u ->
        SuggestContext(c, w, m, l, u)
    }

    private var categories: List<Category> = emptyList()

    val state: StateFlow<CaptureInboxState> = combine(repository.observePending(), context, prefs.settings) { items, ctx, settings ->
        categories = ctx.categories
        val rows = items.map { item ->
            val s = CaptureSuggester.suggest(
                item, ctx.categories, ctx.wallets, ctx.memories, settings.cardWallets, ctx.lastWallets,
                ctx.usage[if (item.direction == uz.angrykitten.pulchi.capture.CaptureDirection.CREDIT) TransactionType.INCOME else TransactionType.EXPENSE].orEmpty()
            )
            InboxRow(item, s, ctx.categories.firstOrNull { it.id == s.categoryId }, ctx.wallets.firstOrNull { it.id == s.walletId })
        }
        CaptureInboxState(rows, ctx.wallets, settings.enabled, loaded = true)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CaptureInboxState())

    /** Set by "Edit & add": the screen opens the add sheet pre-filled from this row. */
    private val _editing = MutableStateFlow<InboxRow?>(null)
    val editing: StateFlow<InboxRow?> = _editing.asStateFlow()
    fun editClosed() { _editing.value = null }

    private fun fallbackCategory(): Long = categories.firstOrNull()?.id ?: 1L

    /**
     * Captures already being added (main thread only). The row stays on screen until Room emits,
     * so a double tap, a button tap + swipe, or "Add all" right after "Add" would otherwise insert
     * the same payment twice. Cleared by Undo.
     */
    private val adding = HashSet<Long>()

    fun add(row: InboxRow, onUndoable: (undo: () -> Unit) -> Unit = {}) {
        val itemId = row.item.id
        if (!adding.add(itemId)) return
        viewModelScope.launch {
            val txId = actions.add(row, fallbackCategory())
            onUndoable {
                adding.remove(itemId)
                viewModelScope.launch { actions.undoAdd(itemId, txId) }
            }
        }
    }

    /** Opens the add sheet pre-filled with the suggestion; the capture stays in the inbox until saved. */
    fun editAndAdd(row: InboxRow) { _editing.value = row }

    fun prefillFor(row: InboxRow): EntryPrefill = actions.prefill(row)

    /** The pre-filled sheet was saved as [txId]: the capture leaves the inbox ([undo] puts it back). */
    fun markAdded(row: InboxRow, txId: Long?) {
        viewModelScope.launch { actions.markAdded(row.item.id, txId) }
    }

    /** Puts a capture marked by [markAdded] back in the inbox (its transaction is undone by the sheet). */
    fun unmarkAdded(row: InboxRow) {
        viewModelScope.launch { actions.unignore(row.item.id) }
    }

    fun ignore(row: InboxRow, onUndoable: (undo: () -> Unit) -> Unit = {}) {
        viewModelScope.launch {
            actions.ignore(row.item.id)
            onUndoable { viewModelScope.launch { actions.unignore(row.item.id) } }
        }
    }

    fun addAll(onDone: (count: Int, undo: () -> Unit) -> Unit) {
        val rows = state.value.rows.filter { adding.add(it.item.id) }
        if (rows.isEmpty()) return
        viewModelScope.launch {
            val added = rows.map { it.item.id to actions.add(it, fallbackCategory()) }
            onDone(added.size) {
                added.forEach { (item, _) -> adding.remove(item) }
                viewModelScope.launch { added.forEach { (item, tx) -> actions.undoAdd(item, tx) } }
            }
        }
    }

    fun mapCard(last4: String, walletId: Long) {
        viewModelScope.launch { prefs.mapCard(last4, walletId) }
    }

    private data class SuggestContext(
        val categories: List<Category>,
        val wallets: List<Wallet>,
        val memories: List<uz.angrykitten.pulchi.ui.screens.transactions.entry.PayeeMemory>,
        val lastWallets: Map<TransactionType, Long?>,
        val usage: Map<TransactionType, Map<Long, Int>>
    )
}

/** Pending count for the Home banner. */
@HiltViewModel
class CaptureBannerViewModel @Inject constructor(repository: CaptureRepository) : ViewModel() {
    val pendingCount: StateFlow<Int> = repository.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
}
