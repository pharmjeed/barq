package com.pharmjeed.barq.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.pharmjeed.barq.content.Beep
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Short soft UI sounds (mutable from settings). */
enum class UiTone { TAP, PLACE, SOFT, STEP, SUCCESS, SPARK }

/** Generated PCM sine tones (spec §1.7, §7) — no audio files. */
class Tones {
    private val executor = Executors.newSingleThreadExecutor()

    fun play(beeps: List<Beep>) {
        if (beeps.isEmpty()) return
        val copy = beeps.toList()
        try {
            executor.execute { playBlocking(copy) }
        } catch (e: Exception) {
            // executor shut down
        }
    }

    fun play(tone: UiTone) {
        play(preset(tone))
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun preset(tone: UiTone): List<Beep> = when (tone) {
        UiTone.TAP -> listOf(Beep(f = 660.0, ms = 45.0, v = 0.25))
        UiTone.PLACE -> listOf(Beep(f = 523.0, ms = 60.0, v = 0.3), Beep(f = 659.0, ms = 70.0, v = 0.3))
        UiTone.SOFT -> listOf(Beep(f = 330.0, ms = 90.0, v = 0.2))
        UiTone.STEP -> listOf(Beep(f = 587.0, ms = 50.0, v = 0.22))
        UiTone.SUCCESS -> listOf(
            Beep(f = 523.0, ms = 110.0, v = 0.35),
            Beep(f = 659.0, ms = 110.0, v = 0.35),
            Beep(f = 784.0, ms = 200.0, v = 0.35),
        )
        UiTone.SPARK -> listOf(
            Beep(f = 784.0, ms = 90.0, v = 0.3),
            Beep(f = 988.0, ms = 90.0, v = 0.3),
            Beep(f = 1175.0, ms = 90.0, v = 0.3),
            Beep(f = 1568.0, ms = 260.0, v = 0.3),
        )
    }

    private fun playBlocking(beeps: List<Beep>) {
        val rate = SAMPLE_RATE
        var total = 0
        for (b in beeps) {
            val ms = (b.rest ?: b.ms ?: 0.0).coerceIn(0.0, 5000.0)
            total += (ms * rate / 1000.0).toInt()
        }
        if (total <= 0) return
        val minBytes = max(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), 0)
        val samples = ShortArray(max(total, minBytes / 2 + 1))
        var pos = 0
        for (b in beeps) {
            val restMs = b.rest
            if (restMs != null) {
                pos += (restMs.coerceIn(0.0, 5000.0) * rate / 1000.0).toInt()
                continue
            }
            val n = ((b.ms ?: 0.0).coerceIn(0.0, 5000.0) * rate / 1000.0).toInt()
            val f = (b.f ?: 440.0).coerceIn(20.0, 8000.0)
            val v = (b.v ?: 0.8).coerceIn(0.0, 1.0)
            val ramp = min(n / 2, (rate * 0.008).toInt()).coerceAtLeast(1)
            for (i in 0 until n) {
                if (pos + i >= samples.size) break
                val env = when {
                    i < ramp -> i.toDouble() / ramp
                    i > n - ramp -> (n - i).toDouble() / ramp
                    else -> 1.0
                }
                val s = sin(2.0 * PI * f * i / rate) * v * env * 0.6
                samples[pos + i] = (s * Short.MAX_VALUE).toInt().toShort()
            }
            pos += n
        }
        var track: AudioTrack? = null
        try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track = t
            t.write(samples, 0, samples.size)
            t.play()
            Thread.sleep((samples.size * 1000L) / rate + 60L)
            t.stop()
        } catch (e: Throwable) {
            // no audio device (e.g. an emulator started with -noaudio): stay silent
        } finally {
            try {
                track?.release()
            } catch (e: Throwable) {
                // ignore
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 22050
    }
}
