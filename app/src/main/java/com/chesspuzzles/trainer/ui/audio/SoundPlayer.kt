package com.chesspuzzles.trainer.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight zero-asset synthesized wooden chess sound effects.
 */
class SoundPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    private val movePcm = synthesizeTap(freqHz = 290.0, durationMs = 45, decay = 48.0, volume = 0.45)
    private val capturePcm = synthesizeTap(freqHz = 210.0, durationMs = 60, decay = 38.0, volume = 0.6)
    private val checkPcm = synthesizeTone(freqHz = 560.0, durationMs = 95, volume = 0.35)
    private val solvePcm = synthesizeChime(doubleArrayOf(523.25, 659.25, 783.99), 65, 0.3)
    private val errorPcm = synthesizeTone(freqHz = 165.0, durationMs = 110, volume = 0.4)

    fun playMove() = playPcm(movePcm)
    fun playCapture() = playPcm(capturePcm)
    fun playCheck() = playPcm(checkPcm)
    fun playSolve() = playPcm(solvePcm)
    fun playError() = playPcm(errorPcm)

    private fun playPcm(samples: ShortArray) {
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L) / sampleRate + 30L)
                track.release()
            }
        }
    }

    private fun synthesizeTap(freqHz: Double, durationMs: Int, decay: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-decay * t)
            val wave = sin(2.0 * PI * freqHz * t) + 0.35 * sin(2.0 * PI * freqHz * 2.1 * t)
            (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeTone(freqHz: Double, durationMs: Int, volume: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-22.0 * t)
            val wave = sin(2.0 * PI * freqHz * t)
            (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeChime(freqs: DoubleArray, stepMs: Int, volume: Double): ShortArray {
        val stepCount = (sampleRate * stepMs) / 1000
        val total = stepCount * freqs.size
        return ShortArray(total) { i ->
            val noteIdx = (i / stepCount).coerceAtMost(freqs.lastIndex)
            val localT = (i % stepCount).toDouble() / sampleRate
            val env = exp(-18.0 * localT)
            val wave = sin(2.0 * PI * freqs[noteIdx] * localT)
            (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
