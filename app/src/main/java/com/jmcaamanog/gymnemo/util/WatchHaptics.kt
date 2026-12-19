package com.jmcaamanog.gymnemo.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Feedback háptico otimizado para Samsung Galaxy Watch (Wear OS API 30+).
 */
object WatchHaptics {

    @Suppress("DEPRECATION")
    private fun vibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun vibrateOneShot(context: Context, durationMs: Long, amplitude: Int) {
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        } catch (_: Exception) {
        }
    }

    private fun vibrateWaveform(context: Context, timings: LongArray, amplitudes: IntArray) {
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } catch (_: Exception) {
        }
    }

    /** Pulso curto para detent de coroa/bezel giratório e steppers. */
    fun tick(context: Context) {
        vibrateOneShot(context, 18L, 110)
    }

    /** Pulso médio para contagem regressiva (3-2-1). */
    fun countdownTick(context: Context) {
        vibrateOneShot(context, 35L, 160)
    }

    /** Pulso duplo forte ao iniciar a série ("VAI!"). */
    fun go(context: Context) {
        vibrateWaveform(
            context,
            longArrayOf(0L, 60L, 50L, 120L),
            intArrayOf(0, 200, 0, 255)
        )
    }

    /** Pulso duplo de celebração ao atingir a meta de repetições. */
    fun repTargetReached(context: Context) {
        vibrateWaveform(
            context,
            longArrayOf(0L, 80L, 70L, 140L),
            intArrayOf(0, 220, 0, 255)
        )
    }

    /** Vibração tripla inconfundível quando o tempo de descanso termina. */
    fun restComplete(context: Context) {
        vibrateWaveform(
            context,
            longArrayOf(0L, 140L, 85L, 140L, 85L, 220L),
            intArrayOf(0, 230, 0, 230, 0, 255)
        )
    }
}
