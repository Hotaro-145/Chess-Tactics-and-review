package com.chesspuzzles.trainer.ui.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Hardware vibrator engine producing distinct tactile waveforms for moves,
 * captures, puzzle solves, mistakes, and completed Puzzle Rush drills.
 */
class HapticEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val canVibrate: Boolean
        get() = vibrator?.hasVibrator() == true

    private val hasAmplitude: Boolean
        get() = vibrator?.hasAmplitudeControl() == true

    fun playMove() {
        vibrateOneShot(durationMs = 18L, amplitude = 140)
    }

    fun playCapture() {
        vibrateOneShot(durationMs = 28L, amplitude = 200)
    }

    fun playSolved() {
        vibrateWaveform(
            timings = longArrayOf(0, 22, 48, 40),
            amplitudes = intArrayOf(0, 145, 0, 245)
        )
    }

    fun playWrong() {
        vibrateWaveform(
            timings = longArrayOf(0, 55, 55, 80),
            amplitudes = intArrayOf(0, 225, 0, 255)
        )
    }

    fun playDrillComplete() {
        vibrateWaveform(
            timings = longArrayOf(0, 40, 55, 55, 60, 105),
            amplitudes = intArrayOf(0, 175, 0, 215, 0, 255)
        )
    }

    fun playDrillLost() {
        vibrateWaveform(
            timings = longArrayOf(0, 85, 65, 95, 70, 130),
            amplitudes = intArrayOf(0, 240, 0, 200, 0, 150)
        )
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!canVibrate) return
        val effAmp = if (hasAmplitude) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        vib.vibrate(VibrationEffect.createOneShot(durationMs, effAmp))
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        val vib = vibrator ?: return
        if (!canVibrate) return
        val effect = if (hasAmplitude) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        vib.vibrate(effect)
    }
}
