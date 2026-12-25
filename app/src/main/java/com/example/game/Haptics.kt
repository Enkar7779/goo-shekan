package com.example.game

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class Haptics(context: Context) {

    @Volatile
    var enabled: Boolean = true

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastImpactMs = 0L

    fun tickLight() {
        val now = System.currentTimeMillis()
        if (now - lastImpactMs < 38L) return
        lastImpactMs = now
        pulse(10L, 60)
    }

    fun shatter() {
        val now = System.currentTimeMillis()
        if (now - lastImpactMs < 45L) return
        lastImpactMs = now
        pulse(16L, 120)
    }

    fun paddleBounce() {
        pulse(14L, 105)
    }

    fun widePulse() {
        pulse(28L, 180)
    }

    fun fail() {
        pulse(140L, 230)
    }

    fun victory() {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 45, 55, 65, 55, 110),
                        intArrayOf(0, 140, 0, 180, 0, 230),
                        -1,
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(longArrayOf(0, 45, 55, 65, 55, 110), -1)
            }
        } catch (_: Throwable) {
        }
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }
}
