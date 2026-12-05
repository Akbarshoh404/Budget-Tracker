package uz.angrykitten.pulchi.ui.screens.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import uz.angrykitten.pulchi.data.fx.FxCurrencies
import uz.angrykitten.pulchi.ui.components.PulchiChip
import uz.angrykitten.pulchi.ui.components.PulchiSwitch
import uz.angrykitten.pulchi.ui.util.cleanAmountInput
import uz.angrykitten.pulchi.ui.util.parseAmountMinor
import uz.angrykitten.pulchi.ui.util.ThousandsSeparatorTransformation
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import uz.angrykitten.pulchi.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiCurrencyPicker
import uz.angrykitten.pulchi.ui.components.PulchiTextField
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSecondaryButton
import uz.angrykitten.pulchi.ui.components.PulchiSurfaceCard
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.motion.pulchiPopIn
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiAmbientGlow

/** Registry order (UZS, $, €, ₽, ₸, …) — the same order as every other currency picker. */
private const val PAGE_COUNT = 4

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val monthStartDay by viewModel.monthStartDay.collectAsStateWithLifecycle()
    var budgetText by rememberSaveable { mutableStateOf("") }
    // "Your wallets" answers (amounts as typed; parsed on finish).
    var cashText by rememberSaveable { mutableStateOf("") }
    var cardEnabled by rememberSaveable { mutableStateOf(true) }
    var cardText by rememberSaveable { mutableStateOf("") }
    var savingsEnabled by rememberSaveable { mutableStateOf(false) }
    var savingsText by rememberSaveable { mutableStateOf("") }
    var finishing by remember { mutableStateOf(false) }
    val cardName = stringResource(R.string.nav_wallet_card)
    val savingsName = stringResource(R.string.nav_wallet_savings_usd)

    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == PAGE_COUNT - 1

    // PulchiPrimaryButton already plays the confirm haptic. Navigates once everything is saved.
    val finish = {
        if (!finishing) {
            finishing = true
            viewModel.finish(
                walletPlan = OnboardingDefaults.WalletPlan(
                    cashBalanceMinor = parseAmountMinor(cashText),
                    cardEnabled = cardEnabled,
                    cardBalanceMinor = parseAmountMinor(cardText),
                    savingsEnabled = savingsEnabled,
                    savingsBalanceMinor = parseAmountMinor(savingsText)
                ),
                names = OnboardingDefaults.WalletNames(card = cardName, savings = savingsName),
                overallBudgetMinor = parseAmountMinor(budgetText).takeIf { it > 0L },
                onDone = onComplete
            )
        }
    }
    val skip = {
        viewModel.completeOnboarding()
        onComplete()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            // Signed distance of this page from the settled position: drives the parallax.
            val pageOffset = { (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction }
            when (page) {
                0 -> OnboardingPage(
                    icon = Icons.Rounded.Shield,
                    showLogo = true,
                    pageOffset = pageOffset,
                    headline = stringResource(R.string.set_onb_private_title),
                    line = stringResource(R.string.set_onb_private_line)
                ) {
                    // Optional: pick the app language right away (per-app locale, like Settings).
                    LanguageChips()
                }
                1 -> OnboardingPage(
                    icon = Icons.Rounded.CurrencyExchange,
                    pageOffset = pageOffset,
                    headline = stringResource(R.string.set_onb_currency_title),
                    line = stringResource(R.string.set_onb_currency_line)
                ) {
                    CurrencyAndCycleCard(
                        currencySymbol = currencySymbol,
                        monthStartDay = monthStartDay,
                        onCurrencySelected = viewModel::setCurrency,
                        onDayChanged = viewModel::setMonthStartDay
                    )
                }
                2 -> OnboardingPage(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    pageOffset = pageOffset,
                    heroSize = 112.dp,
                    headline = stringResource(R.string.nav_onb_wallets_title),
                    line = stringResource(R.string.nav_onb_wallets_line)
                ) {
                    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
                        WalletAnswer(
                            icon = Icons.Rounded.Payments,
                            title = stringResource(R.string.default_name_cash),
                            enabled = true,
                            onEnabledChange = null,
                            amount = cashText,
                            onAmountChange = { cashText = cleanAmountInput(it) },
                            currency = currencySymbol
                        )
                        Spacer(Modifier.height(14.dp))
                        WalletAnswer(
                            icon = Icons.Rounded.CreditCard,
                            title = cardName,
                            enabled = cardEnabled,
                            onEnabledChange = { cardEnabled = it },
                            amount = cardText,
                            onAmountChange = { cardText = cleanAmountInput(it) },
                            currency = currencySymbol
                        )
                        // A separate dollar savings wallet only makes sense when the base isn't $.
                        if (currencySymbol != OnboardingDefaults.SAVINGS_CURRENCY) {
                            Spacer(Modifier.height(14.dp))
                            WalletAnswer(
                                icon = Icons.Rounded.Savings,
                                title = savingsName,
                                enabled = savingsEnabled,
                                onEnabledChange = { savingsEnabled = it },
                                amount = savingsText,
                                onAmountChange = { savingsText = cleanAmountInput(it) },
                                currency = OnboardingDefaults.SAVINGS_CURRENCY
                            )
                        }
                    }
                }
                else -> OnboardingPage(
                    icon = Icons.Rounded.Savings,
                    pageOffset = pageOffset,
                    headline = stringResource(R.string.set_onb_budget_title),
                    line = stringResource(R.string.nav_onb_budget_line)
                ) {
                    PulchiTextField(
                        value = budgetText,
                        onValueChange = { budgetText = cleanAmountInput(it) },
                        label = stringResource(R.string.nav_overall_budget_label),
                        placeholder = stringResource(R.string.nav_overall_budget_hint),
                        prefix = currencySymbol,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        visualTransformation = ThousandsSeparatorTransformation,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            PageIndicator(current = pagerState.currentPage, count = PAGE_COUNT)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PulchiSecondaryButton(
                    text = stringResource(R.string.set_onb_skip),
                    onClick = skip,
                    modifier = Modifier.weight(1f),
                    height = 54.dp
                )
                PulchiPrimaryButton(
                    text = if (isLast) stringResource(R.string.set_onb_get_started) else stringResource(R.string.set_continue),
                    enabled = !finishing,
                    onClick = {
                        if (isLast) {
                            finish()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OnboardingPage(
    icon: ImageVector,
    headline: String,
    line: String,
    showLogo: Boolean = false,
    pageOffset: () -> Float = { 0f },
    heroSize: Dp = 168.dp,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    // Centred when it fits; scrolls on small screens / large fonts instead of clipping the form.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val minHeight = maxHeight
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = minHeight)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(heroSize)
                // Hero lags behind the swipe and shrinks a touch — depth without extra chrome.
                .graphicsLayer {
                    if (!reduced) {
                        val o = pageOffset()
                        translationX = o * size.width * 0.45f
                        val sc = 1f - 0.14f * kotlin.math.abs(o).coerceAtMost(1f)
                        scaleX = sc
                        scaleY = sc
                        alpha = 1f - 0.5f * kotlin.math.abs(o).coerceAtMost(1f)
                    }
                }
                .pulchiPopIn()
                .pulchiAmbientGlow(colors.accentPrimary, peakAlpha = 0.14f),
            contentAlignment = Alignment.Center
        ) {
            if (showLogo) {
                uz.angrykitten.pulchi.ui.components.PulchiLogoMark(size = heroSize * 0.64f)
            } else Box(
                modifier = Modifier
                    .size(heroSize * 0.69f)
                    .glass(shape = CircleShape, strong = true, tint = colors.accentSubtle, elevation = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(52.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = headline,
            style = MaterialTheme.typography.headlineLarge,
            color = colors.contentPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = line,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        content()
    }
    }
}

@Composable
private fun CurrencyAndCycleCard(
    currencySymbol: String,
    monthStartDay: Int,
    onCurrencySelected: (String) -> Unit,
    onDayChanged: (Int) -> Unit
) {
    val colors = PulchiTheme.colors
    PulchiSurfaceCard(contentPadding = PaddingValues(16.dp)) {
        PulchiCurrencyPicker(
            options = FxCurrencies.supportedSymbols,
            selected = currencySymbol,
            onSelect = onCurrencySelected
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.set_onb_month_starts),
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(
                icon = Icons.Rounded.Remove,
                contentDescription = stringResource(R.string.set_onb_earlier_day),
                onClick = { if (monthStartDay > 1) onDayChanged(monthStartDay - 1) }
            )
            Text(
                text = stringResource(R.string.set_day_n, monthStartDay),
                style = MaterialTheme.typography.titleMedium,
                color = colors.accentPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                // Min, not fixed: "День 28" outgrew a fixed 72dp at large font and lost the number.
                modifier = Modifier.widthIn(min = 72.dp).padding(horizontal = 4.dp)
            )
            GlassIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.set_onb_later_day),
                onClick = { if (monthStartDay < 28) onDayChanged(monthStartDay + 1) }
            )
        }
    }
}

/** One wallet question: icon, name, optional on/off switch and a starting-balance field. */
@Composable
private fun WalletAnswer(
    icon: ImageVector,
    title: String,
    enabled: Boolean,
    onEnabledChange: ((Boolean) -> Unit)?,
    amount: String,
    onAmountChange: (String) -> Unit,
    currency: String
) {
    val colors = PulchiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onEnabledChange != null) {
                PulchiSwitch(checked = enabled, onCheckedChange = onEnabledChange)
            }
        }
        if (enabled) {
            PulchiTextField(
                value = amount,
                onValueChange = onAmountChange,
                label = stringResource(R.string.nav_onb_starting_balance),
                placeholder = stringResource(R.string.nav_onb_starting_balance_hint),
                prefix = currency,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = ThousandsSeparatorTransformation,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** System / English / Русский / O'zbek — applied as the per-app language (Android 13+). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageChips() {
    val context = LocalContext.current
    val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
    val activeTag = remember { localeManager?.applicationLocales?.toLanguageTags().orEmpty() }
    val choices = listOf(
        "" to stringResource(R.string.language_system),
        "en" to stringResource(R.string.language_en),
        "ru" to stringResource(R.string.language_ru),
        "uz" to stringResource(R.string.language_uz)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        choices.forEach { (tag, label) ->
            val selected = if (tag.isEmpty()) activeTag.isEmpty() else activeTag.startsWith(tag)
            PulchiChip(
                label = label,
                selected = selected,
                leadingIcon = if (tag.isEmpty()) Icons.Rounded.Language else null,
                onClick = {
                    if (!selected) {
                        localeManager?.applicationLocales =
                            if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
                    }
                }
            )
        }
    }
}

@Composable
private fun PageIndicator(current: Int, count: Int) {
    val colors = PulchiTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            val active = current == index
            val width by animateDpAsState(
                targetValue = if (active) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "dotWidth"
            )
            val tint by animateColorAsState(
                targetValue = if (active) colors.accentPrimary else colors.contentTertiary.copy(alpha = 0.35f),
                label = "dotColor"
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}
