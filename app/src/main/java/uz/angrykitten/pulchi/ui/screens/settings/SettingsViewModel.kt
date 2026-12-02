package uz.angrykitten.pulchi.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import uz.angrykitten.pulchi.data.local.DemoDataSeeder
import uz.angrykitten.pulchi.data.repository.BudgetRepository
import uz.angrykitten.pulchi.domain.model.BudgetLimit
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.ui.util.formatShortDate
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val currencySymbol: String = "$",
    val monthStartDay: Int = 1,
    val themeMode: String = "dark",
    val categories: List<Category> = emptyList(),
    val limits: List<BudgetLimit> = emptyList()
)

val currencyOptions = listOf("$", "€", "£", "₸", "UZS", "₩", "¥")

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val prefs: UserPreferences,
    private val demoDataSeeder: DemoDataSeeder
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.currencySymbol,
        prefs.monthStartDay,
        prefs.themeMode,
        repository.getAllCategories(),
        repository.getAllLimits()
    ) { currency, startDay, theme, cats, limits ->
        SettingsUiState(currency, startDay, theme, cats, limits)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    val accentColorHex: Flow<String> = prefs.accentColorHex
    val notificationsEnabled: Flow<Boolean> = prefs.notificationsEnabled

    fun setCurrency(symbol: String) = viewModelScope.launch { prefs.setCurrencySymbol(symbol) }
    fun setMonthStartDay(day: Int) = viewModelScope.launch { prefs.setMonthStartDay(day) }
    fun setThemeMode(mode: String) = viewModelScope.launch { prefs.setThemeMode(mode) }

    fun setAccentColor(hex: String) = viewModelScope.launch { prefs.setAccentColorHex(hex) }

    fun setNotificationsEnabled(v: Boolean) = viewModelScope.launch {
        prefs.setNotificationsEnabled(v)
    }

    fun addCategory(category: Category) = viewModelScope.launch { repository.insertCategory(category) }
    fun updateCategory(category: Category) = viewModelScope.launch { repository.updateCategory(category) }
    fun deleteCategory(category: Category, onError: () -> Unit) = viewModelScope.launch {
        if (category.isDefault) { onError(); return@launch }
        repository.deleteCategory(category)
    }

    fun setLimit(categoryId: Long, amount: Double) = viewModelScope.launch {
        repository.setLimit(BudgetLimit(categoryId, Money.fromMajor(amount).minorUnits))
    }

    fun removeLimit(categoryId: Long) = viewModelScope.launch {
        repository.deleteLimit(categoryId)
    }

    fun clearAllData(onDone: () -> Unit) = viewModelScope.launch {
        repository.clearAllTransactions()
        repository.clearAllLimits()
        onDone()
    }

    fun seedDemoData() = viewModelScope.launch {
        demoDataSeeder.seed()
    }

    fun exportPdf(context: Context) {
        Toast.makeText(context, "PDF export coming soon", Toast.LENGTH_SHORT).show()
    }

    fun exportCsv(context: Context) = viewModelScope.launch {
        val transactions = repository.getAllTransactions().first()
        val categories = repository.getAllCategories().first()

        val csv = buildString {
            appendLine("Date,Type,Category,Amount,Note")
            transactions.forEach { tx ->
                val cat = categories.find { it.id == tx.categoryId }?.name ?: "Unknown"
                val date = formatShortDate(tx.date)
                appendLine("\"$date\",${tx.type},\"$cat\",${tx.money.toMajorDouble()},\"${tx.note}\"")
            }
        }

        val fileName = "flo_export_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.csv"
        val file = File(context.cacheDir, fileName)
        file.writeText(csv)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Transactions"))
    }
}
