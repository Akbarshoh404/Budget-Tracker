package uz.angrykitten.pulchi.ui.screens.security

import androidx.biometric.BiometricManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableLongStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import uz.angrykitten.pulchi.security.PinAttemptState
import uz.angrykitten.pulchi.security.PinCheckResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.ui.components.PulchiLogoMark
import uz.angrykitten.pulchi.ui.motion.LocalPulchiReducedMotion
import uz.angrykitten.pulchi.ui.screens.settings.PinDots
import uz.angrykitten.pulchi.ui.screens.settings.PulchiPinPad
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import uz.angrykitten.pulchi.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import uz.angrykitten.pulchi.ui.components.PulchiPrimaryButton
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.motion.LocalPulchiHaptics
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import uz.angrykitten.pulchi.ui.theme.pulchiPressScale

/**
 * Full-screen lock. Rendered INSTEAD of the app (nothing is composed underneath), on an opaque
 * surface. PIN checks run off the main thread through [onSubmitPin], which also enforces the
 * persisted brute-force lockout; a countdown is shown while locked out.
 */
@Composable
fun LockScreenOverlay(
    biometricEnabled: Boolean,
    pinHash: String?,
    pinSalt: String?,
    pinLength: Int? = null,
    attempts: PinAttemptState,
    onSubmitPin: suspend (String) -> PinCheckResult,
    lockoutRemainingMs: suspend () -> Long,
    onBiometricSuccess: () -> Unit
) {
    val pulchiRes = androidx.compose.ui.platform.LocalResources.current
    val colors = PulchiTheme.colors
    val context = LocalContext.current
    val haptics = LocalPulchiHaptics.current
    val hasPin = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()

    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var lockoutMs by remember { mutableLongStateOf(0L) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reduced = LocalPulchiReducedMotion.current
    val incorrectPinMsg = stringResource(R.string.set_lock_incorrect_pin)
    val res = context.resources

    // Back never reveals anything: there is nothing beneath, so just send the app away.
    BackHandler { (context as? android.app.Activity)?.moveTaskToBack(true) }

    // Countdown: re-read whenever the persisted counter changes, tick while locked out.
    LaunchedEffect(attempts) {
        do {
            lockoutMs = lockoutRemainingMs()
            if (lockoutMs > 0L) delay(lockoutMs.coerceAtMost(500L))
        } while (lockoutMs > 0L)
    }

    fun launchBiometric() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    haptics.success()
                    onBiometricSuccess()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    errorText = errString.toString()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(pulchiRes.getString(R.string.set_lock_bio_title))
            .setSubtitle(pulchiRes.getString(R.string.set_lock_bio_subtitle))
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    fun submit(pin: String) {
        busy = true
        scope.launch {
            when (val r = onSubmitPin(pin)) {
                PinCheckResult.Success -> haptics.success()
                is PinCheckResult.LockedOut -> {
                    enteredPin = ""
                    lockoutMs = r.remainingMs
                }
                is PinCheckResult.Wrong -> {
                    // Legacy PIN of unknown length: a miss at 4 digits may just mean "keep typing".
                    val mayContinue = pinLength == null && pin.length == 4 && r.lockoutRemainingMs == 0L
                    if (!mayContinue) {
                        haptics.threshold()
                        if (!reduced) {
                            shake.animateTo(0f, keyframes {
                                durationMillis = 420
                                -22f at 50; 20f at 110; -16f at 170; 12f at 230; -6f at 300; 0f at 420
                            })
                        }
                        enteredPin = ""
                        errorText = if (r.attemptsBeforeLockout in 1..2) {
                            res.getQuantityString(R.plurals.sec2_attempts_left, r.attemptsBeforeLockout, r.attemptsBeforeLockout)
                        } else incorrectPinMsg
                        if (r.lockoutRemainingMs > 0L) lockoutMs = r.lockoutRemainingMs
                    } else if (r.lockoutRemainingMs > 0L) {
                        enteredPin = ""
                        lockoutMs = r.lockoutRemainingMs
                    }
                }
            }
            busy = false
        }
    }

    // Auto-prompt once the activity is actually in front (a prompt requested while stopped is dropped).
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            lifecycleOwner.lifecycle.withResumed { launchBiometric() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Opaque base first: the overlay must fully hide the app beneath it.
            .background(colors.surface0)
            .drawBehind {
                val w = size.width
                val h = size.height
                fun orb(color: Color, cx: Float, cy: Float, r: Float) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color, Color.Transparent),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
                orb(colors.auroraA, w * 0.25f, h * 0.10f, w * 0.95f)
                orb(colors.auroraB, w * 0.90f, h * 0.45f, w * 0.85f)
                orb(colors.auroraC, w * 0.20f, h * 0.85f, w * 0.90f)
            }
            // Being a pointer-input target stops hit testing from reaching the app beneath.
            // Events are observed, not consumed, so the PIN keys inside still get their taps.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.55f))
            PulchiLogoMark(size = 72.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.set_lock_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.contentPrimary,
                textAlign = TextAlign.Center
            )

            if (hasPin) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.set_lock_enter_pin),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.contentSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                // Known length: exactly that many dots. Legacy PIN: 4, growing to 6 if needed.
                val total = pinLength ?: if (enteredPin.length > 4) 6 else 4
                PinDots(
                    filled = enteredPin.length,
                    total = total,
                    modifier = Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                )
                // Status line (error / checking / lockout); min height so the keypad doesn't move for
                // one or two lines, but large font / ru text can still grow instead of clipping.
                Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
                    when {
                        lockoutMs > 0L -> Text(
                            stringResource(R.string.sec2_lockout_wait, formatLockout(lockoutMs)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.negative,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        busy -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.contentSecondary
                        )
                        else -> Text(
                            errorText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.negative,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
                Spacer(Modifier.weight(0.3f))
                PulchiPinPad(
                    enabled = !busy && lockoutMs == 0L,
                    onDigit = { d ->
                        val max = pinLength ?: 6
                        if (!busy && lockoutMs == 0L && enteredPin.length < max) {
                            val next = enteredPin + d
                            enteredPin = next
                            errorText = null
                            val check = if (pinLength != null) next.length == pinLength
                                else next.length == 4 || next.length == 6
                            if (check) submit(next)
                        }
                    },
                    onDelete = {
                        if (!busy && enteredPin.isNotEmpty()) {
                            enteredPin = enteredPin.dropLast(1)
                            errorText = null
                        }
                    },
                    bottomLeft = if (biometricEnabled) {
                        {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { launchBiometric() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Fingerprint,
                                    contentDescription = stringResource(R.string.set_lock_biometric_cd),
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                // Lifts the pad off the bottom edge so every key sits in easy thumb reach.
                Spacer(Modifier.weight(0.35f))
            } else {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
                    Text(
                        errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.negative,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(8.dp))
                PulchiPrimaryButton(
                    text = stringResource(R.string.set_lock_unlock),
                    icon = Icons.Rounded.Fingerprint,
                    onClick = { launchBiometric() }
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "0:30", "14:59" - whole seconds, rounded up so it never shows 0:00 while still locked. */
internal fun formatLockout(ms: Long): String {
    val total = ((ms + 999) / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
