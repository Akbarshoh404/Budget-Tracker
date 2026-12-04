package uz.angrykitten.pulchi.ui.screens.goals.debt
import androidx.compose.foundation.layout.Box

import uz.angrykitten.pulchi.ui.motion.pulchiAnimateItem

import uz.angrykitten.pulchi.ui.components.PulchiToastHost
import uz.angrykitten.pulchi.ui.components.cleanAmountInput
import uz.angrykitten.pulchi.ui.components.parseAmountMinor
import uz.angrykitten.pulchi.ui.components.showUndoToast
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import uz.angrykitten.pulchi.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.domain.model.Debt
import uz.angrykitten.pulchi.domain.model.DebtDirection
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.ui.components.PulchiAddButton
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.formatCurrency

@Composable
fun DebtTrackerScreen(
    navController: androidx.navigation.NavHostController? = null,
    viewModel: DebtTrackerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PulchiTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var paymentDebt by remember { mutableStateOf<Debt?>(null) }
    var loanFilter by remember { mutableStateOf(LoanFilter.ALL) }
    var openPersonKey by remember { mutableStateOf<String?>(null) }
    var paymentText by remember { mutableStateOf("") }
    var prefillName by remember { mutableStateOf("") }
    var prefillDirection by remember { mutableStateOf<DebtDirection?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    fun deleteWithUndo(d: Debt) {
        viewModel.deleteDebtUndoable(d) { snap ->
            scope.showUndoToast(snackbarHostState, context.getString(R.string.goals_deleted, d.name), context.getString(R.string.main_undo)) {
                viewModel.restoreLoans(snap)
            }
        }
    }

    val onBack: (() -> Unit)? = navController?.let { nc ->
        { nc.popBackStack(); Unit }
    }

    Scaffold(
        snackbarHost = { PulchiToastHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Box(pulchiAnimateItem()) {
                    PulchiScreenHeader(
                        title = stringResource(R.string.goals_tab_loans),
                        onBack = onBack,
                        actions = {
                            PulchiAddButton(
                                contentDescription = stringResource(R.string.loan_new),
                                onClick = { showAddSheet = true }
                            )
                        }
                    )
                }
            }

            lendBorrowItems(
                people = groupLoanPeople(uiState.debts),
                currencySymbol = uiState.currencySymbol,
                filter = loanFilter,
                onFilter = { loanFilter = it },
                onOpenPerson = { openPersonKey = it },
                onAddPerson = { showAddSheet = true },
                onAddLoan = { showAddSheet = true }
            )
        }
    }

    // Payment dialog
    paymentDebt?.let { debt ->
        val payment = (parseAmountMinor(paymentText) / 100.0).takeIf { it > 0.0 }
        val valid = payment != null && payment > 0
        PulchiDialog(
            title = stringResource(if (debt.direction == DebtDirection.I_OWE) R.string.loan_repay_title else R.string.loan_paid_back_title, debt.name),
            onDismissRequest = { paymentDebt = null },
            message = stringResource(R.string.goals_left, MoneyFormatter.format(debt.remainingMoney, uiState.currencySymbol)),
            confirmLabel = stringResource(R.string.loan_record),
            confirmEnabled = valid,
            onConfirm = {
                if (payment != null && payment > 0) {
                    val newRemaining = (debt.remainingMoney.toMajorDouble() - payment).coerceAtLeast(0.0)
                    viewModel.updateDebtRemaining(debt.id, newRemaining)
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.goals_recorded, formatCurrency(payment, uiState.currencySymbol)))
                    }
                }
                paymentDebt = null
            }
        ) {
            PulchiTextField(
                value = paymentText,
                onValueChange = { paymentText = cleanAmountInput(it) },
                label = stringResource(R.string.loan_amount),
                placeholder = stringResource(R.string.hint_loan_amount),
                prefix = uiState.currencySymbol,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    groupLoanPeople(uiState.debts).firstOrNull { it.key == openPersonKey }?.let { person ->
        PersonLoansSheet(
            person = person,
            currencySymbol = uiState.currencySymbol,
            privacyMasked = false,
            onRecord = { debt -> paymentDebt = debt; paymentText = "" },
            onEdit = { debt -> editingDebt = debt },
            onNewLoan = { name, dir -> prefillName = name; prefillDirection = dir; showAddSheet = true },
            onRepay = null,
            onEditPerson = null,
            onDismiss = { openPersonKey = null },
            onDeleteLoan = { d -> deleteWithUndo(d) },
            onDeleteEvent = { ev ->
                viewModel.deleteLoanEventUndoable(ev) { snap ->
                    scope.showUndoToast(snackbarHostState, context.getString(R.string.list_entry_deleted), context.getString(R.string.main_undo)) {
                        viewModel.restoreLoans(snap)
                    }
                }
            },
            toastHost = snackbarHostState
        )
    }

    if (showAddSheet) {
        AddEditDebtSheet(
            debt = null,
            onSave = { viewModel.insertDebt(it) },
            onDelete = null,
            onDismiss = { showAddSheet = false; prefillName = ""; prefillDirection = null },
            initialName = prefillName,
            initialDirection = prefillDirection,
            knownPeople = groupLoanPeople(uiState.debts).map { it.name }
        )
    }

    editingDebt?.let { debt ->
        AddEditDebtSheet(
            debt = debt,
            onSave = { viewModel.updateDebt(it) },
            onDelete = { d -> deleteWithUndo(d) },
            onDismiss = { editingDebt = null }
        )
    }
}
