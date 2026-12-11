package com.focus.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object AlarmVibrator {

    @Volatile
    private var isVibrating = false

    fun start(context: Context, pattern: VibrationPatternOption) {
        stop(context)
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return

            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(pattern.timings, pattern.amplitudes, 0)
            } else {
                VibrationEffect.createWaveform(pattern.timings, 0)
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, attrs)
            isVibrating = true
        } catch (_: Exception) {
            isVibrating = false
        }
    }

    fun stop(context: Context) {
        try {
            getVibrator(context)?.cancel()
        } catch (_: Exception) {}
        isVibrating = false
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
