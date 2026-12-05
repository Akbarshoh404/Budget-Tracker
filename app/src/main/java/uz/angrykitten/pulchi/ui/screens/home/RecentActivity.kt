package uz.angrykitten.pulchi.ui.screens.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.domain.model.Category
import uz.angrykitten.pulchi.domain.model.Money
import uz.angrykitten.pulchi.domain.model.MoneyFormatter
import uz.angrykitten.pulchi.domain.model.Transaction
import uz.angrykitten.pulchi.domain.model.TransactionType
import uz.angrykitten.pulchi.domain.model.Wallet
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.components.PulchiSwipeActions
import uz.angrykitten.pulchi.ui.components.swipeDeleteAction
import uz.angrykitten.pulchi.ui.components.swipeEditAction
import uz.angrykitten.pulchi.ui.components.PulchiTransactionRow
import uz.angrykitten.pulchi.ui.components.privacyRedact
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.util.displayName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val IosEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * Recent activity, grouped by day (Today / Yesterday / weekday + date) with each day's
 * spending on the right — like the Wallet app. Rows stagger in on first show; a newly
 * added transaction slides in with a violet glow that fades out.
 */
@Composable
internal fun RecentActivity(
    transactions: List<Transaction>,
    categories: List<Category>,
    wallets: List<Wallet>,
    currencySymbol: String,
    privacyMasked: Boolean,
    playIntro: Boolean,
    onOpen: (Long) -> Unit,
    onEdit: ((Long) -> Unit)? = null,
    onDelete: ((Transaction) -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current

    // Ids already shown — anything not in here (after the first frame) is new.
    var seen by rememberSaveable { mutableStateOf(LongArray(0)) }
    var seeded by rememberSaveable { mutableStateOf(false) }
    val wasSeeded = seeded
    SideEffect {
        val ids = transactions.map { it.id }
        if (!seeded || ids.any { it !in seen }) {
            seen = (seen.toList() + ids).distinct().takeLast(64).toLongArray()
            seeded = true
        }
    }

    val groups = transactions.groupBy { dayStart(it.date) }.toList()
    val fx = remember(wallets, currencySymbol) { uz.angrykitten.pulchi.data.fx.CurrencySnapshot(currencySymbol, wallets) }
    val todayLabel = stringResource(R.string.main_today)
    val yesterdayLabel = stringResource(R.string.main_yesterday)

    // Card height eases when a row is deleted / added instead of jumping.
    PulchiSurfaceCard(
        modifier = Modifier.animateContentSize(
            animationSpec = if (reduced) snap() else spring(dampingRatio = 0.9f, stiffness = 420f)
        ),
        contentPadding = PaddingValues(top = 2.dp, bottom = 4.dp)
    ) {
        var rowIndex = 0
        groups.forEachIndexed { gi, (day, txs) ->
            DayHeader(
                label = dayLabel(day, todayLabel, yesterdayLabel),
                // Day total in the base currency (each tx converted from its wallet's currency).
                spentMinor = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { fx.baseMinor(it) },
                currencySymbol = currencySymbol,
                privacyMasked = privacyMasked,
                topPadding = if (gi == 0) 10.dp else 14.dp
            )
            txs.forEachIndexed { i, tx ->
              // Keyed so per-row animation state follows the transaction, not its slot.
              key(tx.id) {
                val index = rowIndex++
                val isNew = remember(tx.id) { wasSeeded && tx.id !in seen }
                AnimatedRow(
                    index = index,
                    intro = playIntro && !reduced,
                    isNew = isNew && !reduced
                ) {
                    val cat = categories.find { it.id == tx.categoryId }
                    val wallet = wallets.find { it.id == tx.walletId }
                    val actions = buildList {
                        if (onEdit != null) add(swipeEditAction { onEdit(tx.id) })
                        if (onDelete != null) add(swipeDeleteAction { onDelete(tx) })
                    }
                    PulchiSwipeActions(
                        itemKey = tx.id,
                        trailingActions = actions,
                        fullSwipeTrailing = onDelete != null,
                        // First row shows the one-time "swipe for actions" peek.
                        peekOnce = index == 0
                    ) {
                        PulchiTransactionRow(
                            transaction = tx,
                            category = cat,
                            currencySymbol = wallet?.currency ?: currencySymbol,
                            privacyMasked = privacyMasked,
                            subtitleOverride = rowSubtitle(tx, cat, wallet),
                            iconGlow = true,
                            heroTransition = true,
                            onClick = { onOpen(tx.id) }
                        )
                    }
                }
                if (i < txs.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                        color = colors.contentPrimary.copy(alpha = 0.07f)
                    )
                }
              }
            }
        }
    }
}

@Composable
private fun DayHeader(
    label: String,
    spentMinor: Long,
    currencySymbol: String,
    privacyMasked: Boolean,
    topPadding: androidx.compose.ui.unit.Dp
) {
    val colors = PulchiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 2.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (spentMinor > 0L) {
            Text(
                "−" + MoneyFormatter.format(Money(spentMinor), currencySymbol),
                style = MaterialTheme.typography.labelLarge,
                color = colors.contentTertiary,
                maxLines = 1,
                modifier = Modifier.privacyRedact(privacyMasked)
            )
        }
    }
}

/** Fade/slide in (staggered on intro); new items also get a glow that fades out. */
@Composable
private fun AnimatedRow(
    index: Int,
    intro: Boolean,
    isNew: Boolean,
    content: @Composable () -> Unit
) {
    val colors = PulchiTheme.colors
    val appear = remember { Animatable(if (intro || isNew) 0f else 1f) }
    val glow = remember { Animatable(if (isNew) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (intro) delay(180L + index * 55L)
        launch { appear.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f)) }
        if (isNew) {
            delay(500)
            glow.animateTo(0f, tween(1400, easing = IosEase))
        }
    }
    Box(
        modifier = Modifier
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 18.dp.toPx()
                val s = 0.97f + 0.03f * appear.value
                scaleX = s; scaleY = s
            }
            .drawBehind {
                if (glow.value > 0.01f) {
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(
                                colors.accentPrimary.copy(alpha = 0.22f * glow.value),
                                colors.accentPrimary.copy(alpha = 0.06f * glow.value),
                                Color.Transparent
                            )
                        )
                    )
                }
            }
    ) { content() }
}

/** Date now lives in the day header, so the row line shows what's most useful instead. */
@Composable
private fun rowSubtitle(tx: Transaction, category: Category?, wallet: Wallet?): String {
    val parts = buildList {
        when {
            tx.note.isNotBlank() -> add(tx.note)
            tx.payee.isNotBlank() && category != null -> add(displayName(category))
        }
        if (wallet != null) add(displayName(wallet))
    }
    return parts.joinToString(" · ").ifBlank { timeOf(tx.createdAt) }
}

private fun timeOf(epochMillis: Long): String {
    val locale = Locale.getDefault()
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "jmm")
    return SimpleDateFormat(pattern, locale).format(Date(epochMillis))
}

private fun dayStart(epochMillis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = epochMillis
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun dayLabel(dayStartMs: Long, today: String, yesterday: String): String {
    val todayStart = dayStart(System.currentTimeMillis())
    val locale = Locale.getDefault()
    return when (dayStartMs) {
        todayStart -> today
        dayStart(todayStart - 12 * 3_600_000L) -> yesterday // DST-safe
        else -> {
            val sameYear = Calendar.getInstance().apply { timeInMillis = dayStartMs }.get(Calendar.YEAR) ==
                Calendar.getInstance().get(Calendar.YEAR)
            val skeleton = if (sameYear) "EEEEMMMMd" else "yMMMd"
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
            SimpleDateFormat(pattern, locale).format(Date(dayStartMs)).replaceFirstChar { it.titlecase(locale) }
        }
    }
}
