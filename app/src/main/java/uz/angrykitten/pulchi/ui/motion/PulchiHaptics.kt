package uz.angrykitten.pulchi.ui.motion

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
class PulchiHaptics(
    private val view: View?,
    private val context: Context?,
    val enabled: Boolean
) {
    private val vibrator: Vibrator? by lazy {
        context?.let { ctx ->
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        }
    }

    fun tick() {
        if (!enabled) return
        if (!composePrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f)) {
            view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun confirm() {
        if (!enabled) return
        if (!composePrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)) {
            view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
    }

    fun threshold() {
        if (!enabled) return
        if (!composePrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f)) {
            // GESTURE_THRESHOLD_ACTIVATE is API 34+; LONG_PRESS is the closest older constant.
            view?.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                else HapticFeedbackConstants.LONG_PRESS
            )
        }
    }

    fun success() {
        if (!enabled) return
        val vib = vibrator ?: run {
            view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            return
        }
        if (vib.hasVibrator()) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.7f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.9f, 55)
                .compose()
            vib.vibrate(effect)
        } else {
            view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
    }

    private fun composePrimitive(primitiveId: Int, scale: Float): Boolean {
        val vib = vibrator ?: return false
        if (vib.hasVibrator()) {
            val supported = vib.areAllPrimitivesSupported(primitiveId)
            if (supported) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(primitiveId, scale)
                    .compose()
                vib.vibrate(effect)
                return true
            }
        }
        return false
    }
}

val LocalPulchiHaptics = staticCompositionLocalOf { PulchiHaptics(null, null, enabled = true) }
