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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.hilt.navigation.compose.hiltViewModel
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

private val currencyOptions = listOf("$", "UZS", "€", "£", "₽", "₸", "₺", "₹", "₩", "¥")
private const val PAGE_COUNT = 3

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val monthStartDay by viewModel.monthStartDay.collectAsStateWithLifecycle()
    var budgetText by remember { mutableStateOf("") }

    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == PAGE_COUNT - 1

    // PulchiPrimaryButton already plays the confirm haptic.
    val finish = {
        viewModel.setOptionalMonthlyBudget(budgetText.replace(",", ".").toDoubleOrNull())
        onComplete()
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
                )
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
                else -> OnboardingPage(
                    icon = Icons.Rounded.Savings,
                    pageOffset = pageOffset,
                    headline = stringResource(R.string.set_onb_budget_title),
                    line = stringResource(R.string.set_onb_budget_line)
                ) {
                    PulchiTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = stringResource(R.string.set_budget_limit_label),
                        placeholder = "0",
                        prefix = currencySymbol,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = PulchiTheme.colors
    val reduced = LocalPulchiReducedMotion.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(168.dp)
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
                uz.angrykitten.pulchi.ui.components.PulchiLogoMark(size = 108.dp)
            } else Box(
                modifier = Modifier
                    .size(116.dp)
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
            options = currencyOptions,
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
                maxLines = 1,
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
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(72.dp)
            )
            GlassIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.set_onb_later_day),
                onClick = { if (monthStartDay < 28) onDayChanged(monthStartDay + 1) }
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
