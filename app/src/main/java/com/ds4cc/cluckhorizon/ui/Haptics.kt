package com.ds4cc.cluckhorizon.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Short buzzes for the moments that matter. Silent on devices without a vibrator. */
class Haptics(context: Context) {
    var enabled = true

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }?.takeIf { it.hasVibrator() }
    } catch (_: RuntimeException) {
        null
    }

    fun buzz(milliseconds: Long, strength: Int) {
        val v = vibrator ?: return
        if (!enabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(milliseconds, strength.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(milliseconds)
            }
        } catch (_: RuntimeException) {
            // Vendor vibrator services can fail; a missing buzz is not worth a crash.
        }
    }
}
