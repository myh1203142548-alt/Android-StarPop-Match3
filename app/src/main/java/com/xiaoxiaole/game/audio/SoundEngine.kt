package com.xiaoxiaole.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    private val pentatonicFreqs = doubleArrayOf(
        523.25, // C5
        587.33, // D5
        659.25, // E5
        783.99, // G5
        880.00, // A5
        1046.50, // C6
        1174.66, // D6
        1318.51  // E6
    )

    private val clickBuffer = synthesizeTone(420.0, 520.0, 45, 0.25)
    private val swapBuffer = synthesizeTone(360.0, 540.0, 75, 0.28)
    private val invalidBuffer = synthesizeTone(240.0, 150.0, 120, 0.28)
    private val matchBuffers = pentatonicFreqs.map { freq ->
        synthesizeChime(freq, 175, 0.38)
    }
    private val blastBuffer = synthesizeBlast(260, 0.45)
    private val winBuffer = synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.50), 95, 0.40)
    private val loseBuffer = synthesizeArpeggio(doubleArrayOf(440.0, 392.0, 329.63), 130, 0.32)

    fun playClick() = playBuffer(clickBuffer)
    fun playSwap() = playBuffer(swapBuffer)
    fun playInvalid() = playBuffer(invalidBuffer)

    fun playMatch(combo: Int) {
        val idx = (combo - 1).coerceIn(0, matchBuffers.lastIndex)
        playBuffer(matchBuffers[idx])
    }

    fun playSpecialBlast() = playBuffer(blastBuffer)
    fun playWin() = playBuffer(winBuffer)
    fun playLose() = playBuffer(loseBuffer)

    fun release() {
        scope.cancel()
    }

    private fun playBuffer(samples: ShortArray) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val byteCount = samples.size * 2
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
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L / sampleRate) + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizeTone(startFreq: Double, endFreq: Double, durationMs: Int, amplitude: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * t
            val attack = (i / (sampleRate * 0.006)).coerceAtMost(1.0)
            val env = attack * exp(-4.5 * t)
            phase += 2.0 * PI * freq / sampleRate
            val sample = sin(phase) * env * amplitude
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeChime(freq: Double, durationMs: Int, amplitude: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val attack = (i / (sampleRate * 0.005)).coerceAtMost(1.0)
            val env = attack * exp(-5.0 * t)
            val fundamental = sin(2.0 * PI * freq * i / sampleRate)
            val harmonic = 0.35 * sin(2.0 * PI * (freq * 2.0) * i / sampleRate) * exp(-8.0 * t)
            val sample = (fundamental + harmonic) * env * amplitude
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeBlast(durationMs: Int, amplitude: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phaseLow = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val attack = (i / (sampleRate * 0.004)).coerceAtMost(1.0)
            val env = attack * exp(-4.2 * t)
            val lowFreq = 190.0 * exp(-2.2 * t) + 55.0
            phaseLow += 2.0 * PI * lowFreq / sampleRate
            val shimmer = 0.4 * sin(2.0 * PI * 987.77 * i / sampleRate) * exp(-5.5 * t) +
                0.3 * sin(2.0 * PI * 1318.51 * i / sampleRate) * exp(-6.0 * t)
            val sample = (0.75 * sin(phaseLow) + shimmer) * env * amplitude
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(freqs: DoubleArray, noteMs: Int, amplitude: Double): ShortArray {
        val noteSamples = (sampleRate * noteMs) / 1000
        val tailSamples = (sampleRate * 140) / 1000
        val total = freqs.size * noteSamples + tailSamples
        val out = ShortArray(total)
        val accum = DoubleArray(total)

        freqs.forEachIndexed { nIdx, freq ->
            val startIdx = nIdx * noteSamples
            val len = noteSamples + tailSamples
            for (j in 0 until len) {
                val pos = startIdx + j
                if (pos >= total) break
                val t = j.toDouble() / len
                val attack = (j / (sampleRate * 0.006)).coerceAtMost(1.0)
                val env = attack * exp(-4.2 * t)
                accum[pos] += sin(2.0 * PI * freq * j / sampleRate) * env * amplitude * 0.75
            }
        }
        for (i in 0 until total) {
            out[i] = (accum[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
