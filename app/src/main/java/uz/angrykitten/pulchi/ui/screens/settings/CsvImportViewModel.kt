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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.angrykitten.pulchi.data.backup.CsvColumnMapping
import uz.angrykitten.pulchi.data.backup.CsvImportParser
import uz.angrykitten.pulchi.data.backup.CsvTable
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import uz.angrykitten.pulchi.data.repository.WalletRepository
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.R
import javax.inject.Inject

data class CsvImportUiState(
    val table: CsvTable? = null,
    val mapping: CsvColumnMapping = CsvColumnMapping(),
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long? = null,
    val categories: List<Category> = emptyList(),
    val statusMessage: SetUiText? = null
)

@HiltViewModel
class CsvImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val categoryTagRepository: CategoryTagRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {

    private val tableFlow = MutableStateFlow<CsvTable?>(null)
    private val mappingFlow = MutableStateFlow(CsvColumnMapping())
    private val walletIdFlow = MutableStateFlow<Long?>(null)
    private val statusFlow = MutableStateFlow<SetUiText?>(null)

    val uiState: StateFlow<CsvImportUiState> = combine(
        tableFlow,
        mappingFlow,
        walletIdFlow,
        walletRepository.getActiveWallets(),
        categoryTagRepository.getAllCategories(),
        statusFlow
    ) { values ->
        val table = values[0] as CsvTable?
        val mapping = values[1] as CsvColumnMapping
        val selectedWallet = values[2] as Long?
        @Suppress("UNCHECKED_CAST")
        val wallets = values[3] as List<Wallet>
        @Suppress("UNCHECKED_CAST")
        val categories = values[4] as List<Category>
        val status = values[5] as SetUiText?

        CsvImportUiState(
            table = table,
            mapping = mapping,
            wallets = wallets,
            selectedWalletId = selectedWallet ?: wallets.firstOrNull()?.id,
            categories = categories,
            statusMessage = status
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
            tableFlow.value = parsed
            mappingFlow.value = CsvImportParser.autoDetectMapping(parsed.headers)
            statusFlow.value = SetUiText.Plural(R.plurals.set_csv_loaded, parsed.rows.size)
        }.onFailure { err ->
            statusFlow.value = SetUiText.Res(R.string.set_csv_parse_error, listOf(err.message.orEmpty()))
        }
    }

    fun updateMapping(update: (CsvColumnMapping) -> CsvColumnMapping) {
        mappingFlow.value = update(mappingFlow.value)
    }

    fun selectWallet(id: Long) {
        walletIdFlow.value = id
    }

    fun runImport(onDone: () -> Unit) = viewModelScope.launch {
        val state = uiState.value
        val table = state.table ?: return@launch
        val fallbackExpense = state.categories.firstOrNull { it.type == TransactionType.EXPENSE }?.id ?: 1L
        val fallbackIncome = state.categories.firstOrNull { it.type == TransactionType.INCOME }?.id ?: fallbackExpense

        val result = CsvImportParser.mapRowsToTransactions(
            table = table,
            mapping = state.mapping,
            walletId = state.selectedWalletId,
            categories = state.categories,
            fallbackExpenseCategoryId = fallbackExpense,
            fallbackIncomeCategoryId = fallbackIncome
        )
        withContext(Dispatchers.IO) {
            result.transactions.forEach { transactionRepository.insert(it) }
        }
        statusFlow.value = SetUiText.Res(
            R.string.set_csv_imported,
            listOf(result.transactions.size, result.skippedRows)
        )
        tableFlow.value = null
        onDone()
    }
}
