package uz.angrykitten.pulchi.ui.screens.settings

import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.security.PinAttemptState
import uz.angrykitten.pulchi.security.PinCheckResult
import uz.angrykitten.pulchi.ui.screens.security.formatLockout
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.platform.LocalContext
import uz.angrykitten.pulchi.ui.glass.PulchiBackdrop
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/** Every new PIN has exactly this many digits. */
const val PIN_DIGITS = 4

enum class PinFlowMode { SET, CHANGE, REMOVE }

private enum class PinStep { VERIFY, CREATE, CONFIRM, DONE }

private val IosEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * Full-screen, iOS-style passcode flow: (verify current) → create → confirm → done.
 * Mismatches shake the dots and restart the step; success shows a check and closes itself.
 */
@Composable
fun PinSetupFlow(
    mode: PinFlowMode,
    currentHash: String?,
    currentSalt: String?,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    currentLength: Int? = null,
    verifyCurrent: suspend (String) -> PinCheckResult = { PinCheckResult.LockedOut(0L) },
    lockoutRemainingMs: suspend () -> Long = { 0L },
    attempts: PinAttemptState = PinAttemptState()
) {
    // Full-screen in-app page (host animates it in). Back = Cancel; swallow taps
    // so nothing underneath is reachable.
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    PulchiBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        PinFlowContent(
            mode, currentHash, currentSalt, currentLength, onSave, onRemove, onDismiss,
            verifyCurrent, lockoutRemainingMs, attempts
        )
    }
}

@Composable
private fun PinFlowContent(
    mode: PinFlowMode,
    currentHash: String?,
    currentSalt: String?,
    currentLength: Int?,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    verifyCurrent: suspend (String) -> PinCheckResult,
    lockoutRemainingMs: suspend () -> Long,
    attempts: PinAttemptState
) {
    val colors = PulchiTheme.colors
    val haptics = LocalPulchiHaptics.current
    val reduced = LocalPulchiReducedMotion.current
    val scope = rememberCoroutineScope()

    val canVerify = !currentHash.isNullOrBlank() && !currentSalt.isNullOrBlank()
    var step by remember { mutableStateOf(if (mode != PinFlowMode.SET && canVerify) PinStep.VERIFY else PinStep.CREATE) }
    // New PINs are always 4 digits. The stored PIN may be a legacy 4-or-6 (length unknown).
    val length = PIN_DIGITS
    var entry by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    var lockoutMs by remember { mutableLongStateOf(0L) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val res = LocalContext.current.resources

    // Shares the lock screen's persisted brute-force counter; tick while locked out.
    LaunchedEffect(attempts) {
        do {
            lockoutMs = lockoutRemainingMs()
            if (lockoutMs > 0L) delay(lockoutMs.coerceAtMost(500L))
        } while (lockoutMs > 0L)
    }

    fun fail(messageRes: Int, restartTo: PinStep) {
        busy = true
        haptics.threshold()
        scope.launch {
            if (!reduced) {
                shake.animateTo(0f, keyframes {
                    durationMillis = 420
                    -22f at 50; 20f at 110; -16f at 170; 12f at 230; -6f at 300; 0f at 420
                })
            }
            delay(120)
            entry = ""
            firstPin = if (restartTo == PinStep.CREATE) "" else firstPin
            errorRes = messageRes
            step = restartTo
            busy = false
        }
    }

    fun finish() {
        haptics.success()
        step = PinStep.DONE
        scope.launch {
            delay(1000)
            onDismiss()
        }
    }

    fun onEntryComplete() {
        when (step) {
            PinStep.VERIFY -> {
                // PBKDF2 runs off the main thread inside verifyCurrent; keypad is disabled meanwhile.
                val attempt = entry
                busy = true
                scope.launch {
                    when (val r = verifyCurrent(attempt)) {
                        PinCheckResult.Success -> {
                            if (mode == PinFlowMode.REMOVE) { busy = false; onRemove(); finish() }
                            else { delay(140); entry = ""; errorRes = null; errorText = null; step = PinStep.CREATE; busy = false }
                        }
                        is PinCheckResult.LockedOut -> {
                            entry = ""; lockoutMs = r.remainingMs; busy = false
                        }
                        is PinCheckResult.Wrong -> {
                            val mayContinue = currentLength == null && attempt.length == 4 && r.lockoutRemainingMs == 0L
                            busy = false
                            if (!mayContinue) {
                                errorText = if (r.attemptsBeforeLockout in 1..2) {
                                    res.getQuantityString(R.plurals.sec2_attempts_left, r.attemptsBeforeLockout, r.attemptsBeforeLockout)
                                } else null
                                if (r.lockoutRemainingMs > 0L) lockoutMs = r.lockoutRemainingMs
                                fail(R.string.pin_wrong, PinStep.VERIFY)
                            } else if (r.lockoutRemainingMs > 0L) {
                                entry = ""; lockoutMs = r.lockoutRemainingMs
                            }
                        }
                    }
                }
            }
            PinStep.CREATE -> {
                busy = true
                scope.launch {
                    delay(140)
                    firstPin = entry; entry = ""; errorRes = null; step = PinStep.CONFIRM
                    busy = false
                }
            }
            PinStep.CONFIRM -> {
                if (entry == firstPin) { onSave(entry); finish() }
                else fail(R.string.pin_mismatch, PinStep.CREATE)
            }
            PinStep.DONE -> Unit
        }
    }

    // VERIFY shows the stored PIN's length; legacy PINs (unknown length) get 6 slots and match at 4 or 6.
    val slots = if (step == PinStep.VERIFY) (currentLength ?: 6) else length

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar: Cancel (iOS places it top-left)
        Box(Modifier.fillMaxWidth().height(48.dp)) {
            if (step != PinStep.DONE) {
                Text(
                    stringResource(R.string.pin_cancel),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accentPrimary,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onDismiss() }
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(Modifier.weight(0.6f))

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState == PinStep.DONE) {
                    (fadeIn(tween(220)) + scaleIn(spring(0.6f, 380f), initialScale = 0.85f)) togetherWith fadeOut(tween(120))
                } else {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(tween(380, easing = IosEase)) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(380, easing = IosEase)) { w -> if (forward) -w / 3 else w / 3 } + fadeOut(tween(180)))
                }
            },
            label = "pin_step"
        ) { s ->
            if (s == PinStep.DONE) {
                DoneMark(if (mode == PinFlowMode.REMOVE) R.string.pin_off_done else R.string.pin_done)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .glass(shape = CircleShape, elevation = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = colors.accentPrimary, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        stringResource(
                            when (s) {
                                PinStep.VERIFY -> R.string.pin_enter_current
                                PinStep.CREATE -> R.string.pin_create
                                else -> R.string.pin_confirm
                            }
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.contentPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    // Fixed-height line: the error replaces the hint so nothing below moves.
                    val lockoutText = if (s == PinStep.VERIFY && lockoutMs > 0L)
                        stringResource(R.string.sec2_lockout_wait, formatLockout(lockoutMs)) else null
                    Text(
                        text = lockoutText ?: (if (s == PinStep.VERIFY) errorText else null)
                            ?: errorRes?.let { stringResource(it) } ?: stringResource(
                            when (s) {
                                PinStep.VERIFY -> R.string.pin_enter_current_sub
                                PinStep.CREATE -> R.string.pin_create_sub
                                else -> R.string.pin_confirm_sub
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (errorRes != null || lockoutText != null) colors.negative else colors.contentSecondary,
                        textAlign = TextAlign.Center,
                        // Two lines: "Слишком много попыток. Повторите через 0:30" is wider than
                        // the screen, and one hard-cut line hid the wait time.
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.heightIn(min = 22.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // Dots
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            if (step != PinStep.DONE) {
                PinDots(
                    filled = entry.length,
                    total = slots,
                    modifier = Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                )
            }
        }

        Spacer(Modifier.height(36.dp))

        Spacer(Modifier.weight(0.25f))

        PulchiPinPad(
            enabled = step != PinStep.DONE && !busy && !(step == PinStep.VERIFY && lockoutMs > 0L),
            onDigit = { d ->
                if (!busy && step != PinStep.DONE && entry.length < slots &&
                    !(step == PinStep.VERIFY && lockoutMs > 0L)
                ) {
                    errorRes = null
                    errorText = null
                    entry += d
                    val complete = when (step) {
                        PinStep.VERIFY -> if (currentLength != null) entry.length == currentLength
                            else entry.length == 4 || entry.length == 6
                        else -> entry.length == length
                    }
                    if (complete) onEntryComplete()
                }
            },
            onDelete = { if (!busy && entry.isNotEmpty()) entry = entry.dropLast(1) },
            modifier = Modifier.padding(bottom = 12.dp)
        )
        // Lifts the pad off the bottom edge so the thumb reaches every key comfortably.
        Spacer(Modifier.weight(0.3f))
    }
}

@Composable
private fun DoneMark(textRes: Int) {
    val colors = PulchiTheme.colors
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.4f, spring(0.5f, 300f), label = "done")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .size((88 * scale).dp)
                .clip(CircleShape)
                .background(colors.accentPrimary),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size((44 * scale).dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(textRes), style = MaterialTheme.typography.headlineSmall, color = colors.contentPrimary)
    }
}

/** Row of passcode dots: outlined when empty, filled with a springy pop when entered. */
@Composable
fun PinDots(filled: Int, total: Int, modifier: Modifier = Modifier) {
    val colors = PulchiTheme.colors
    val desc = stringResource(R.string.pin_digits_entered, filled, total)
    Row(
        modifier = modifier.semantics { contentDescription = desc },
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        repeat(total) { i ->
            val on = i < filled
            val size by animateDpAsState(if (on) 15.dp else 13.dp, spring(0.45f, 700f), label = "dot")
            Box(
                Modifier
                    .size(15.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(if (on) colors.contentPrimary else Color.Transparent)
                        .border(1.5.dp, colors.contentPrimary.copy(alpha = if (on) 1f else 0.55f), CircleShape)
                )
            }
        }
    }
}

/** iOS-style round passcode keypad (glass keys, 1–9, 0 and delete), sized to the screen. */
@Composable
fun PulchiPinPad(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    bottomLeft: (@Composable () -> Unit)? = null
) {
    val rows = listOf("123", "456", "789")
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val hGap = 26.dp
        // As large as the width allows, capped at 88dp (iOS uses ~80pt on a 390pt screen).
        val key = ((maxWidth - hGap * 2) / 3).coerceIn(68.dp, 88.dp)
        val vGap = (key * 0.2f).coerceAtLeast(14.dp)
        Column(verticalArrangement = Arrangement.spacedBy(vGap), horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(hGap)) {
                    row.forEach { d -> PinKey(key, enabled = enabled, onClick = { onDigit(d) }) { DigitLabel(d, key) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(hGap)) {
                Box(Modifier.size(key), contentAlignment = Alignment.Center) { bottomLeft?.invoke() }
                PinKey(key, enabled = enabled, onClick = { onDigit('0') }) { DigitLabel('0', key) }
                val desc = stringResource(R.string.pin_delete)
                val haptics = LocalPulchiHaptics.current
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .size(key)
                        .pulchiPressScale(interaction, 0.88f)
                        .clip(CircleShape)
                        .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClickLabel = desc) {
                            haptics.tick()
                            onDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = desc,
                        tint = PulchiTheme.colors.contentPrimary,
                        modifier = Modifier.size(key * 0.34f)
                    )
                }
            }
        }
    }
}

private val KeyLetters = mapOf(
    '2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL",
    '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ"
)

@Composable
private fun DigitLabel(d: Char, key: androidx.compose.ui.unit.Dp) {
    val colors = PulchiTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            d.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = (key.value * 0.42f).sp,
                lineHeight = (key.value * 0.46f).sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
            ),
            color = colors.contentPrimary
        )
        // Letters (blank on 1 and 0) keep every digit on the same baseline, like iOS.
        Text(
            KeyLetters[d] ?: " ",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (key.value * 0.12f).sp,
                letterSpacing = (key.value * 0.025f).sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            ),
            color = colors.contentSecondary
        )
    }
}

@Composable
private fun PinKey(key: androidx.compose.ui.unit.Dp, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val haptics = LocalPulchiHaptics.current
    val colors = PulchiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(key)
            .pulchiPressScale(interaction, 0.92f)
            .glass(
                shape = CircleShape,
                strong = pressed,
                tint = if (pressed) colors.accentPrimary.copy(alpha = 0.22f) else Color.Unspecified,
                elevation = 4.dp
            )
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

