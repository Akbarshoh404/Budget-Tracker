package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.data.backup.CsvColumnMapping
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.data.backup.CsvImportResult
import uz.angrykitten.pulchi.data.backup.CsvPreset
import uz.angrykitten.pulchi.data.backup.CsvTable
import uz.angrykitten.pulchi.data.fx.BaseCurrencyConverter
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import javax.inject.Inject

/** Where rows of one CSV account go: an existing wallet, or a new wallet created on import. */
sealed interface AccountTarget {
    data class Existing(val walletId: Long) : AccountTarget
    data object CreateNew : AccountTarget
    /** Use the default wallet chosen below. */
    data object Default : AccountTarget
}

data class CsvImportUiState(
    val table: CsvTable? = null,
    val detectedPreset: CsvPreset = CsvPreset.GENERIC,
    val preset: CsvPreset = CsvPreset.GENERIC,
    val mapping: CsvColumnMapping = CsvColumnMapping(),
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long? = null,
    val categories: List<Category> = emptyList(),
    val statusMessage: SetUiText? = null,
    /** First rows parsed with the current mapping. */
    val preview: List<CsvImportParser.PreviewRow> = emptyList(),
    /** Dry run over the whole file with the current mapping (counts only). */
    val dryRun: CsvImportResult? = null,
    /** Account column values → their currency (most used). */
    val accounts: Map<String, String?> = emptyMap(),
    val accountTargets: Map<String, AccountTarget> = emptyMap(),
    val isBusy: Boolean = false
)

/** Pure helpers (unit-tested). */
object CsvImportPlanner {

    /** Default target per account: a wallet with the same name (case-insensitive), else create one. */
    fun defaultTargets(accounts: Collection<String>, wallets: List<Wallet>): Map<String, AccountTarget> =
        accounts.associateWith { name ->
            wallets.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
                ?.let { AccountTarget.Existing(it.id) } ?: AccountTarget.CreateNew
        }

    /** Wallet for a new account: name from the file, currency from its rows (else base). */
    fun newWallet(name: String, currency: String?, baseCurrency: String, sortOrder: Int): Wallet = Wallet(
        name = name.trim().replaceFirstChar { it.titlecase() },
        icon = "wallet",
        currency = currency?.let { CsvImportParser.normalizeCurrency(it) }?.takeIf { it.isNotBlank() } ?: baseCurrency,
        sortOrder = sortOrder
    )
}

@HiltViewModel
class CsvImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val walletRepository: WalletRepository,
    private val baseConverter: BaseCurrencyConverter
) : ViewModel() {

    private data class Draft(
        val table: CsvTable? = null,
        val detected: CsvPreset = CsvPreset.GENERIC,
        val preset: CsvPreset = CsvPreset.GENERIC,
        val mapping: CsvColumnMapping = CsvColumnMapping(),
        val walletId: Long? = null,
        val targets: Map<String, AccountTarget> = emptyMap(),
        val busy: Boolean = false
    )

    private val draft = MutableStateFlow(Draft())
    private val statusFlow = MutableStateFlow<SetUiText?>(null)

    val uiState: StateFlow<CsvImportUiState> = combine(
        draft,
        walletRepository.getActiveWallets(),
        categoryTagRepository.getAllCategories(),
        statusFlow
    ) { d, wallets, categories, status ->
        val table = d.table
        val accounts = table?.let { CsvImportParser.accounts(it, d.mapping) }.orEmpty()
        val defaults = CsvImportPlanner.defaultTargets(accounts.keys, wallets)
        val dry = table?.let {
            CsvImportParser.mapRowsToTransactions(it, d.mapping, null, categories, 0L, 0L)
        }
        CsvImportUiState(
            table = table,
            detectedPreset = d.detected,
            preset = d.preset,
            mapping = d.mapping,
            wallets = wallets,
            selectedWalletId = d.walletId ?: wallets.firstOrNull()?.id,
            categories = categories,
            statusMessage = status,
            preview = table?.let { CsvImportParser.previewRows(it, d.mapping, PREVIEW_ROWS) }.orEmpty(),
            dryRun = dry,
            accounts = accounts,
            accountTargets = accounts.keys.associateWith { d.targets[it] ?: defaults.getValue(it) },
            isBusy = d.busy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CsvImportUiState())

    fun loadCsvUri(uri: Uri) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: error("Cannot read CSV")
                CsvImportParser.parse(text)
            }
        }.onSuccess { parsed ->
            val preset = CsvImportParser.detectPreset(parsed.headers)
            draft.value = draft.value.copy(
                table = parsed, detected = preset, preset = preset,
                mapping = preset.mapping(parsed.headers), targets = emptyMap()
            )
            statusFlow.value = SetUiText.Plural(R.plurals.set_csv_loaded, parsed.rows.size)
        }.onFailure { err ->
            statusFlow.value = SetUiText.Res(R.string.set_csv_parse_error, listOf(err.message.orEmpty()))
        }
    }

    /** Re-maps the columns with another preset (user override of the detection). */
    fun selectPreset(preset: CsvPreset) {
        val table = draft.value.table ?: return
        draft.value = draft.value.copy(preset = preset, mapping = preset.mapping(table.headers), targets = emptyMap())
    }

    fun updateMapping(update: (CsvColumnMapping) -> CsvColumnMapping) {
        draft.value = draft.value.copy(mapping = update(draft.value.mapping))
    }

    fun selectWallet(id: Long) {
        draft.value = draft.value.copy(walletId = id)
    }

    fun setAccountTarget(account: String, target: AccountTarget) {
        draft.value = draft.value.copy(targets = draft.value.targets + (account to target))
    }

    fun runImport(onDone: () -> Unit) = viewModelScope.launch {
        val state = uiState.value
        val table = state.table ?: return@launch
        // uiState.isBusy lags (derived flow), so a quick double tap could import every row twice.
        if (draft.value.busy) return@launch
        draft.value = draft.value.copy(busy = true)
        val fallbackExpense = state.categories.firstOrNull { it.type == TransactionType.EXPENSE }?.id ?: 1L
        val fallbackIncome = state.categories.firstOrNull { it.type == TransactionType.INCOME }?.id ?: fallbackExpense

        val result = try { withContext(Dispatchers.IO) {
            val fx = baseConverter.current()
            // Create the wallets the user asked for, then resolve every account to a wallet id.
            val walletIds = HashMap<String, Long?>()
            var order = state.wallets.size
            state.accountTargets.forEach { (account, target) ->
                walletIds[account] = when (target) {
                    is AccountTarget.Existing -> target.walletId
                    AccountTarget.Default -> null
                    AccountTarget.CreateNew -> walletRepository.insertWallet(
                        CsvImportPlanner.newWallet(account, state.accounts[account], fx.baseCurrency, order++)
                    )
                }
            }
            val walletCurrencies = walletRepository.getAllWalletsOnce().associate { it.id to it.currency }
            val r = CsvImportParser.mapRowsToTransactions(
                table = table,
                mapping = state.mapping,
                walletId = state.selectedWalletId,
                categories = state.categories,
                fallbackExpenseCategoryId = fallbackExpense,
                fallbackIncomeCategoryId = fallbackIncome,
                walletForAccount = { walletIds[it] },
                walletCurrency = { id -> id?.let { walletCurrencies[it] } ?: fx.baseCurrency },
                convert = { minor, from, to -> fx.convertMinor(minor, from, to) }
            )
            r.transactions.forEach { transactionRepository.insert(it) }
            r
        } } catch (e: kotlinx.coroutines.CancellationException) {
            draft.value = draft.value.copy(busy = false)
            throw e
        } catch (e: Exception) {
            // Don't leave the Import button disabled forever after a failed write.
            android.util.Log.w("Pulchi", "CSV import failed", e)
            draft.value = draft.value.copy(busy = false)
            statusFlow.value = SetUiText.Res(R.string.set_csv_parse_error, listOf(e.message ?: e.javaClass.simpleName))
            return@launch
        }
        statusFlow.value = SetUiText.Res(
            R.string.rem_csv_imported_detail,
            listOf(result.transactions.size, result.skippedBadDate, result.skippedBadAmount, result.skippedTransfers)
        )
        draft.value = Draft()
        onDone()
    }

    private suspend fun WalletRepository.getAllWalletsOnce(): List<Wallet> = getAllWallets().first()

    companion object {
        const val PREVIEW_ROWS = 5
    }
}
