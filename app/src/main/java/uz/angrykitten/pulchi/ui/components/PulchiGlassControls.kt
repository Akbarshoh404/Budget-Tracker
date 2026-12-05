package uz.angrykitten.pulchi.ui.components

import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.flow.distinctUntilChanged
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.InterDisplay
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────────────────────
// Panel material (dialogs, sheets): opaque-enough base with a faint aurora inside,
// then the liquid-glass rim. Other windows can't sample the app for blur, so the
// colour lives in the panel itself.
// ─────────────────────────────────────────────────────────────────────────────

fun Modifier.glassPanel(shape: Shape, elevation: Dp = 28.dp): Modifier = composed {
    val c = PulchiTheme.colors
    val base = if (c.isDark) c.surface1.copy(alpha = 0.94f) else Color(0xFFF7F5FF).copy(alpha = 0.94f)
    val orbA = c.accentPrimary.copy(alpha = if (c.isDark) 0.20f else 0.16f)
    val orbB = (if (c.isDark) Color(0xFF2E7BFF) else Color(0xFF3B9BFF)).copy(alpha = if (c.isDark) 0.10f else 0.10f)
    this
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val r = maxOf(size.width, size.height)
            val a = Brush.radialGradient(listOf(orbA, Color.Transparent), center = Offset(size.width * 0.1f, 0f), radius = r * 0.85f)
            val b = Brush.radialGradient(listOf(orbB, Color.Transparent), center = Offset(size.width, size.height), radius = r * 0.8f)
            onDrawBehind {
                drawOutline(outline, base)
                drawOutline(outline, a)
                drawOutline(outline, b)
            }
        }
        .glass(shape = shape, strong = false, elevation = elevation)
}

// ─────────────────────────────────────────────────────────────────────────────
// Dialog
// ─────────────────────────────────────────────────────────────────────────────

/** Bare glass dialog window: blurred + dimmed backdrop, springy glass card. */
@Composable
fun PulchiGlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = PulchiTheme.colors.isDark
    val reduced = LocalPulchiReducedMotion.current
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val view = LocalView.current
        DisposableEffect(view, dark) {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setDimAmount(if (dark) 0.55f else 0.28f)
                if (w.windowManager.isCrossWindowBlurEnabled) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.also { it.blurBehindRadius = 56 }
                }
            }
            onDispose { }
        }
        val appear = remember { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 460f)) }
        val shape = RoundedCornerShape(32.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = appear.value.coerceIn(0f, 1f)
                    val s = 0.94f + 0.06f * appear.value
                    scaleX = s; scaleY = s
                }
                .glassPanel(shape)
                .padding(horizontal = 22.dp, vertical = 22.dp),
            content = content
        )
    }
}

/**
 * Standard glass alert: optional icon orb, title, message, free content and a pair of
 * capsule buttons (Cancel + confirm). With no [onConfirm] a single full-width button closes it.
 */
@Composable
fun PulchiDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    icon: ImageVector? = null,
    message: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = PulchiTheme.colors
    PulchiGlassDialog(onDismissRequest = onDismissRequest) {
        if (icon != null) {
            val tint = if (destructive) colors.negative else colors.accentPrimary
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(56.dp)
                    .glass(shape = CircleShape, strong = true, tint = tint.copy(alpha = 0.14f), elevation = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(14.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.contentPrimary,
            textAlign = if (icon != null) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.contentSecondary,
                textAlign = if (icon != null) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (content != null) {
            Spacer(Modifier.height(16.dp))
            content()
        }
        Spacer(Modifier.height(20.dp))
        PulchiDialogButtons(
            dismissLabel = dismissLabel ?: stringResource(if (onConfirm == null) R.string.set_done else R.string.action_cancel),
            onDismiss = onDismissRequest,
            confirmLabel = confirmLabel,
            onConfirm = onConfirm,
            confirmEnabled = confirmEnabled,
            destructive = destructive
        )
    }
}

@Composable
fun PulchiDialogButtons(
    dismissLabel: String,
    onDismiss: () -> Unit,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        PulchiCapsuleButton(
            text = dismissLabel,
            onClick = onDismiss,
            filled = onConfirm == null,
            modifier = Modifier.weight(1f)
        )
        if (onConfirm != null && confirmLabel != null) {
            PulchiCapsuleButton(
                text = confirmLabel,
                onClick = onConfirm,
                filled = true,
                destructive = destructive,
                enabled = confirmEnabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** 50dp capsule. Filled = accent (or red) gradient; otherwise clear glass with primary text. */
@Composable
fun PulchiCapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 50.dp
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = GlassShapes.capsule
    val dim = if (enabled) 1f else 0.4f
    val top = if (destructive) colors.negative else colors.accentPrimary
    val bottom = if (destructive) colors.negative.copy(red = colors.negative.red * 0.82f) else colors.accentButtonFill
    val base = if (filled) {
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top.copy(alpha = dim), bottom.copy(alpha = dim))))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f * dim), Color.Transparent)))
            .border(0.75.dp, Color.White.copy(alpha = 0.4f * dim), shape)
    } else {
        modifier.glass(shape = shape, strong = true, elevation = 0.dp)
    }
    Row(
        modifier = base
            // Min height: at large font scales a two-line label grows the capsule instead of clipping.
            .heightIn(min = height)
            .pulchiPressScale(interaction, 0.96f)
            .clip(shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                if (filled) haptics.confirm() else haptics.tick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val fg = when {
            filled -> Color.White.copy(alpha = if (enabled) 1f else 0.85f)
            destructive -> colors.negative
            else -> colors.contentPrimary
        }
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        // Paired 50/50 in dialogs, a ru/uz label ("Bekor qilish") can outgrow half a 360dp dialog:
        // wrap to a second centred line rather than cutting it to "Bek…".
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Text field
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Glass text field. [label] sits above the field as a caption, [placeholder] inside it.
 * Focus lights the rim in the accent; errors in red.
 */
@Composable
fun PulchiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    prefix: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    supportingText: String? = null,
    enabled: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge
) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    val rim = when {
        isError -> colors.negative
        focused -> colors.accentPrimary
        else -> Color.Transparent
    }
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) colors.negative else colors.contentSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.accentPrimary),
            textStyle = textStyle.copy(color = if (enabled) colors.contentPrimary else colors.contentDisabled),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .glass(
                            shape = shape,
                            strong = focused,
                            tint = if (focused) colors.accentPrimary.copy(alpha = 0.05f) else Color.Unspecified,
                            elevation = 0.dp
                        )
                        .border(if (rim == Color.Transparent) 0.dp else 1.5.dp, rim, shape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(leadingIcon, null, tint = if (focused) colors.accentPrimary else colors.contentTertiary, modifier = Modifier.size(20.dp))
                    }
                    if (prefix != null) {
                        Text(prefix, style = textStyle, color = colors.contentSecondary)
                    }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, style = textStyle, color = colors.contentTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        inner()
                    }
                    if (suffix != null) {
                        Text(suffix, style = textStyle, color = colors.contentSecondary)
                    }
                    if (trailing != null) trailing()
                }
            }
        )
        if (supportingText != null) {
            Text(
                supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) colors.negative else colors.contentTertiary,
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Date picker (glass calendar)
// ─────────────────────────────────────────────────────────────────────────────

/** Local noon of [date] — what the app stores for "a day". */
fun LocalDate.toLocalNoonMillis(): Long =
    atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/**
 * Glass month calendar. Returns local-noon millis. [onClear] adds a "No date" action
 * (for optional deadlines); [minMillis] greys out earlier days.
 */
@Composable
fun PulchiDatePickerDialog(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    title: String? = null,
    minMillis: Long? = null,
    onClear: (() -> Unit)? = null
) {
    val pulchiLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val locale = pulchiLocale
    val today = remember { LocalDate.now() }
    var selected by remember { mutableStateOf(initialMillis?.toLocalDate() ?: today) }
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    var direction by remember { mutableIntStateOf(1) }
    val minDate = minMillis?.toLocalDate()

    PulchiGlassDialog(onDismissRequest = onDismiss) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = colors.contentSecondary)
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val monthTitle = remember(month, locale) {
                val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "LLLLy")
                java.text.SimpleDateFormat(pattern, locale)
                    .format(java.util.Date(month.atDay(15).toLocalNoonMillis()))
                    .replaceFirstChar { it.titlecase(locale) }
            }
            Text(
                monthTitle,
                style = MaterialTheme.typography.titleLarge,
                color = colors.contentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            RoundGlassButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.ui_prev_month)) {
                direction = -1; month = month.minusMonths(1)
            }
            Spacer(Modifier.width(8.dp))
            RoundGlassButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.ui_next_month)) {
                direction = 1; month = month.plusMonths(1)
            }
        }
        Spacer(Modifier.height(14.dp))

        val firstDow = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val dow = firstDow.plus(i.toLong())
                Text(
                    dow.getDisplayName(JTextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        AnimatedContent(
            targetState = month,
            transitionSpec = {
                (slideInHorizontally(tween(260)) { it / 3 * direction } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 3 * direction } + fadeOut(tween(160)))
            },
            label = "calendarMonth"
        ) { ym ->
            val lead = ((ym.atDay(1).dayOfWeek.value - firstDow.value) + 7) % 7
            val days = ym.lengthOfMonth()
            // Always 6 rows so the dialog never changes height between months.
            Column {
                for (row in 0 until 6) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val dayNum = row * 7 + col - lead + 1
                            Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (dayNum in 1..days) {
                                    val date = ym.atDay(dayNum)
                                    val isSel = date == selected
                                    val isToday = date == today
                                    val disabled = minDate != null && date.isBefore(minDate)
                                    DayCell(
                                        text = dayNum.toString(),
                                        selected = isSel,
                                        marked = isToday,
                                        enabled = !disabled,
                                        onClick = {
                                            haptics.tick()
                                            selected = date
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PulchiChip(
                label = stringResource(R.string.main_today),
                selected = selected == today,
                onClick = {
                    direction = if (YearMonth.from(today) >= month) 1 else -1
                    selected = today
                    month = YearMonth.from(today)
                }
            )
            if (onClear != null) {
                PulchiChip(
                    label = stringResource(R.string.ui_no_date),
                    selected = false,
                    onClick = onClear
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        PulchiDialogButtons(
            dismissLabel = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            confirmLabel = stringResource(R.string.set_done),
            onConfirm = { onConfirm(selected.toLocalNoonMillis()) }
        )
    }
}

@Composable
private fun DayCell(text: String, selected: Boolean, marked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    var m = Modifier
        .size(40.dp)
        .pulchiPressScale(interaction, 0.88f)
        .clip(CircleShape)
    m = if (selected) {
        m.background(Brush.verticalGradient(listOf(colors.accentPrimary, colors.accentButtonFill)))
            .border(0.75.dp, Color.White.copy(alpha = 0.4f), CircleShape)
    } else if (marked) {
        m.border(1.5.dp, colors.accentPrimary.copy(alpha = 0.7f), CircleShape)
    } else m
    Box(
        modifier = m
            .semantics { this.selected = selected }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (selected || marked) FontWeight.SemiBold else FontWeight.Normal),
            color = when {
                selected -> Color.White
                !enabled -> colors.contentDisabled
                marked -> colors.accentPrimary
                else -> colors.contentPrimary
            }
        )
    }
}

@Composable
private fun RoundGlassButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            // 40dp glass circle inside a 48dp touch target.
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .pulchiPressScale(interaction, 0.88f)
            .glass(shape = CircleShape, strong = true, elevation = 0.dp)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = colors.contentPrimary, modifier = Modifier.size(22.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Wheel picker (iOS-style) + time picker
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Snapping wheel. [cyclic] repeats the items (minutes, hours). Items shrink and fade away
 * from the centre band; a tick plays on every step.
 */
@Composable
fun PulchiWheelPicker(
    count: Int,
    selected: Int,
    onSelected: (Int) -> Unit,
    label: (Int) -> String,
    modifier: Modifier = Modifier,
    cyclic: Boolean = false,
    itemHeight: Dp = 44.dp,
    visibleItems: Int = 5,
    textStyle: TextStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = InterDisplay)
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val total = if (cyclic) count * 400 else count
    val startIndex = if (cyclic) count * 200 + selected else selected
    val state = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val fling = rememberSnapFlingBehavior(state)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }
    val half = visibleItems / 2
    // The collector below lives as long as the list state; always call the latest callback.
    val latestOnSelected by rememberUpdatedState(onSelected)

    LaunchedEffect(state) {
        var last = -1
        snapshotFlow {
            val idx = state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
            idx
        }.distinctUntilChanged().collect { idx ->
            val value = if (cyclic) idx % count else idx.coerceIn(0, count - 1)
            if (last != -1 && value != last) haptics.tick()
            last = value
            latestOnSelected(value)
        }
    }

    Box(
        modifier = modifier.height(itemHeight * visibleItems),
        contentAlignment = Alignment.Center
    ) {
        // Selection band
        Box(
            Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .glass(shape = RoundedCornerShape(14.dp), strong = true, tint = colors.accentPrimary.copy(alpha = 0.08f), elevation = 0.dp)
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight * half),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.3f to Color.Black,
                            0.7f to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            items(total) { i ->
                val value = if (cyclic) i % count else i
                Box(
                    Modifier
                        .height(itemHeight)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
                            if (info != null) {
                                val viewportCenter = (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2f
                                val itemCenter = info.offset + info.size / 2f
                                val d = (abs(itemCenter - viewportCenter) / (itemPx * (half + 0.5f))).coerceIn(0f, 1f)
                                val s = 1f - 0.22f * d
                                scaleX = s; scaleY = s
                                alpha = 1f - 0.65f * d
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label(value), style = textStyle, color = colors.contentPrimary)
                }
            }
        }
    }
}

/** 24-hour wheel time picker in a glass dialog. */
@Composable
fun PulchiTimePickerDialog(
    title: String,
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val colors = PulchiTheme.colors
    var h by remember { mutableIntStateOf(hour) }
    var m by remember { mutableIntStateOf(minute) }
    PulchiGlassDialog(onDismissRequest = onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.contentPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            String.format(Locale.ROOT, "%02d:%02d", h, m),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.contentSecondary
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PulchiWheelPicker(
                count = 24, selected = hour, onSelected = { h = it }, cyclic = true,
                label = { String.format(Locale.ROOT, "%02d", it) },
                modifier = Modifier.weight(1f)
            )
            Text(
                ":",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.contentSecondary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            PulchiWheelPicker(
                count = 60, selected = minute, onSelected = { m = it }, cyclic = true,
                label = { String.format(Locale.ROOT, "%02d", it) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(20.dp))
        PulchiDialogButtons(
            dismissLabel = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { onConfirm(h, m) }
        )
    }
}
