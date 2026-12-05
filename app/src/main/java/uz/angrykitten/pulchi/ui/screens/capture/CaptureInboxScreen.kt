package uz.angrykitten.pulchi.ui.screens.capture

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.capture.CaptureDirection
import uz.angrykitten.pulchi.capture.CaptureSources
import uz.angrykitten.pulchi.capture.WalletReason
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.LocalPulchiToaster
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.components.PulchiEmptyState
import uz.angrykitten.pulchi.ui.components.PulchiIconMapper
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiScreenHeader
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSettingsRow
import uz.angrykitten.pulchi.ui.components.PulchiSwipeAction
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.screens.transactions.AddEditTransactionSheet
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
import java.text.DateFormat
import java.util.Date

/** Review inbox for auto-captured card payments. Nothing is added until the user says so. */
@Composable
fun CaptureInboxScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: CaptureInboxViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editing by viewModel.editing.collectAsStateWithLifecycle()
    val toaster = LocalPulchiToaster.current
    val context = LocalContext.current
    val colors = PulchiTheme.colors
    var mappingCard by remember { mutableStateOf<String?>(null) }

    val addedMsg = stringResource(R.string.capture_added)
    val ignoredMsg = stringResource(R.string.capture_ignored)
    val undoLabel = stringResource(R.string.main_undo)

    fun add(row: InboxRow) = viewModel.add(row) { undo -> toaster?.showToast(addedMsg, undoLabel, onAction = undo, success = true) }
    fun ignore(row: InboxRow) = viewModel.ignore(row) { undo -> toaster?.showToast(ignoredMsg, undoLabel, onAction = undo) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            PulchiScreenHeader(
                title = stringResource(R.string.capture_inbox_title),
                onBack = onBack,
                subtitle = if (state.rows.isNotEmpty()) {
                    pluralStringResource(R.plurals.capture_banner_count, state.rows.size, state.rows.size)
                } else null
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.capture_settings_cd),
                    onClick = onOpenSettings
                )
            }
        }

        if (state.loaded && state.rows.isEmpty()) {
            item(key = "empty") {
                PulchiEmptyState(
                    title = stringResource(R.string.capture_empty_title),
                    subtitle = stringResource(if (state.enabled) R.string.capture_empty_sub_on else R.string.capture_empty_sub_off),
                    icon = Icons.Rounded.NotificationsActive,
                    actionLabel = if (state.enabled) null else stringResource(R.string.capture_empty_action),
                    onAction = if (state.enabled) null else onOpenSettings
                )
            }
        }

        if (state.rows.size > 1) {
            item(key = "add_all") {
                PulchiPrimaryButton(
                    text = stringResource(R.string.capture_add_all),
                    icon = Icons.Rounded.DoneAll,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        viewModel.addAll { n, undo ->
                            val msg = context.resources.getQuantityString(R.plurals.capture_added_all, n, n)
                            toaster?.showToast(msg, undoLabel, onAction = undo, success = true)
                        }
                    }
                )
            }
        }

        items(state.rows, key = { it.item.id }) { row ->
            PulchiSwipeActions(
                itemKey = row.item.id,
                clip = false,
                peekOnce = row == state.rows.first(),
                leadingActions = listOf(
                    PulchiSwipeAction(stringResource(R.string.capture_add), Icons.Rounded.AddCircle, colors.positive) { add(row) }
                ),
                trailingActions = listOf(
                    PulchiSwipeAction(stringResource(R.string.capture_ignore), Icons.Rounded.VisibilityOff, colors.negative) { ignore(row) }
                ),
                fullSwipeLeading = true
            ) {
                CaptureCard(
                    row = row,
                    onAdd = { add(row) },
                    onEditAdd = { viewModel.editAndAdd(row) },
                    onIgnore = { ignore(row) },
                    onMapCard = { mappingCard = it }
                )
            }
        }
    }

    mappingCard?.let { card ->
        WalletPickerDialog(
            title = stringResource(R.string.capture_map_card_title, card),
            wallets = state.wallets,
            onPick = { w ->
                viewModel.mapCard(card, w.id)
                mappingCard = null
            },
            onDismiss = { mappingCard = null }
        )
    }

    // "Edit & add": the add sheet opens pre-filled; cancelling leaves the capture in the inbox.
    editing?.let { row ->
        val prefill = remember(row.item.id) { viewModel.prefillFor(row) }
        var marked by remember(row.item.id) { mutableStateOf(false) }
        CompositionLocalProvider(LocalPulchiToaster provides toaster) {
            AddEditTransactionSheet(
                prefill = prefill,
                onDismiss = { viewModel.editClosed() },
                onSaved = { viewModel.editClosed() },
                onEntrySaved = { saved ->
                    // Only the first save is this capture ("Save & add another" makes unrelated entries).
                    if (!marked) {
                        marked = true
                        viewModel.markAdded(row, saved.transactionIds.firstOrNull())
                        if (!saved.addAnother) {
                            toaster?.showToast(addedMsg, undoLabel, onAction = {
                                saved.undo?.invoke()
                                viewModel.unmarkAdded(row)
                            }, success = true)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun CaptureCard(
    row: InboxRow,
    onAdd: () -> Unit,
    onEditAdd: () -> Unit,
    onIgnore: () -> Unit,
    onMapCard: (String) -> Unit
) {
    val colors = PulchiTheme.colors
    val item = row.item
    val income = item.direction == CaptureDirection.CREDIT
    val amountText = MoneyFormatter.format(Money(item.amountMinor), item.currency, showPlus = income)
    val source = CaptureSources.find(item.sourcePackage)?.label ?: item.sourcePackage
    val whenText = remember(item.postedAt) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.postedAt))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .glass(shape = CircleShape, strong = true, tint = if (income) colors.positiveSubtle else colors.accentSubtle, elevation = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    PulchiIconMapper.categoryIcon(row.category),
                    null,
                    tint = if (income) colors.positive else colors.accentPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.merchant.ifBlank { stringResource(R.string.capture_unknown_merchant) },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.contentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$whenText · ${stringResource(R.string.capture_from_app, source)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                amountText,
                style = MaterialTheme.typography.titleMedium,
                color = if (income) colors.positive else colors.contentPrimary,
                maxLines = 1,
                modifier = Modifier.privacyRedact(false)
            )
        }

        // Suggestion: type · category · wallet
        val typeLabel = stringResource(if (income) R.string.capture_income_suggestion else R.string.capture_expense_suggestion)
        val walletText = row.wallet?.let { w ->
            val name = displayName(w)
            if (row.suggestion.walletReason == WalletReason.CARD && item.cardLast4 != null) {
                "$name (${stringResource(R.string.capture_wallet_by_card, item.cardLast4)})"
            } else name
        } ?: stringResource(R.string.capture_no_wallet)
        Text(
            listOf(typeLabel, displayName(row.category), walletText).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (item.cardLast4 != null && row.suggestion.walletReason != WalletReason.CARD) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onMapCard(item.cardLast4) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CreditCard, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.capture_map_card, item.cardLast4),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentPrimary
                )
            }
        }

        // Three text buttons with icons left ~20dp for a label on a 360dp phone ("Д…", "Изм…").
        // Two text buttons share the row and Ignore is a round icon button, so labels fit.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            PulchiSecondaryButton(
                text = stringResource(R.string.capture_add),
                onClick = onAdd,
                height = 42.dp,
                modifier = Modifier.weight(1f)
            )
            PulchiSecondaryButton(
                text = stringResource(R.string.capture_edit_add),
                onClick = onEditAdd,
                height = 42.dp,
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(
                icon = Icons.Rounded.VisibilityOff,
                contentDescription = stringResource(R.string.capture_ignore),
                tint = colors.negative,
                onClick = onIgnore
            )
        }
    }
}

@Composable
internal fun WalletPickerDialog(
    title: String,
    wallets: List<Wallet>,
    onPick: (Wallet) -> Unit,
    onDismiss: () -> Unit
) {
    PulchiDialog(
        title = title,
        onDismissRequest = onDismiss,
        dismissLabel = stringResource(R.string.capture_disclosure_later),
        icon = Icons.Rounded.CreditCard
    ) {
        Column {
            wallets.forEach { w ->
                PulchiSettingsRow(
                    title = displayName(w),
                    valueText = w.currency,
                    showChevron = false,
                    onClick = { onPick(w) }
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
