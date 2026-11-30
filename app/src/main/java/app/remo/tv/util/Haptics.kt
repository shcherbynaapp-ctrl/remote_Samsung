package app.remo.tv.util

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import app.remo.tv.data.HapticLevel

/** Haptic vocabulary from the design system's table. */
enum class Haptic { TAP, OK, REPEAT, SWIPE, POWER, PAIRED, ERROR }

class Haptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun perform(view: View, h: Haptic, level: HapticLevel, sound: Boolean) {
        if (sound && h != Haptic.REPEAT) runCatching { audio?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.6f) }
        when (level) {
            HapticLevel.OFF -> Unit
            HapticLevel.LIGHT -> light(view, h)
            HapticLevel.STRONG -> strong(view, h)
        }
    }

    private fun light(view: View, h: Haptic) {
        val c = when (h) {
            Haptic.TAP -> HapticFeedbackConstants.KEYBOARD_TAP
            Haptic.OK -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            Haptic.REPEAT -> HapticFeedbackConstants.CLOCK_TICK
            Haptic.SWIPE -> if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CLOCK_TICK
            Haptic.POWER -> HapticFeedbackConstants.LONG_PRESS
            Haptic.PAIRED -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            Haptic.ERROR -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(c)
        if (h == Haptic.PAIRED) view.postDelayed({ view.performHapticFeedback(c) }, 90)
    }

    private fun strong(view: View, h: Haptic) {
        val v = vibrator
        if (v == null || !v.hasVibrator()) return light(view, h)
        val effect = if (Build.VERSION.SDK_INT >= 29) {
            when (h) {
                Haptic.TAP -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                Haptic.OK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                Haptic.REPEAT, Haptic.SWIPE -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                Haptic.POWER -> VibrationEffect.createOneShot(40, 255)
                Haptic.PAIRED -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                Haptic.ERROR -> VibrationEffect.createWaveform(longArrayOf(0, 18, 40, 18, 40, 18), -1)
            }
        } else {
            when (h) {
                Haptic.POWER -> VibrationEffect.createOneShot(40, 255)
                Haptic.PAIRED -> VibrationEffect.createWaveform(longArrayOf(0, 24, 60, 24), -1)
                Haptic.ERROR -> VibrationEffect.createWaveform(longArrayOf(0, 18, 40, 18, 40, 18), -1)
                Haptic.REPEAT, Haptic.SWIPE -> VibrationEffect.createOneShot(8, 200)
                else -> VibrationEffect.createOneShot(18, 255)
            }
        }
        runCatching { v.vibrate(effect) }
    }
}
