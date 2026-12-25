package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Procedural PCM synthesizer built on AudioTrack with zero external audio files.
 * Pre-generates crisp sound buffers in memory and plays them via low-latency pooled voices.
 */
class AudioEngine {

    @Volatile
    var enabled: Boolean = true

    private val sampleRate = 22050
    private val pentatonic = floatArrayOf(
        392.00f, 440.00f, 493.88f, 587.33f, 659.25f,
        783.99f, 880.00f, 987.77f, 1174.66f, 1318.51f,
    )

    private val trackPool: Array<AudioTrack?>
    private val voiceBusyUntil = LongArray(6)
    private var nextVoice = 0

    // Pre-synthesized PCM clips
    private val clipPaddle: ShortArray
    private val clipCrack: ShortArray
    private val clipWall: ShortArray
    private val clipFail: ShortArray
    private val clipWide: ShortArray
    private val clipVictory: ShortArray
    private val clipPing: Array<ShortArray>
    private val clipShatter: Array<ShortArray>

    private var lastPingMs = 0L
    private var lastShatterMs = 0L
    private var lastWallMs = 0L

    init {
        val maxSamples = sampleRate // 1 second max (victory fanfare)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        trackPool = Array(6) {
            try {
                AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(maxSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build().also { it.play() }
            } catch (_: Throwable) {
                null
            }
        }

        clipPaddle = synthSweep(185f, 92f, 0.085f, 0.48f, harmonic = 0.25f)
        clipCrack = synthSweep(520f, 290f, 0.055f, 0.30f, harmonic = 0.35f)
        clipWall = synthSweep(240f, 160f, 0.035f, 0.14f, harmonic = 0.1f)
        clipFail = synthFail()
        clipWide = synthWide()
        clipVictory = synthVictory()
        clipPing = Array(pentatonic.size) { i ->
            synthTone(pentatonic[i], 0.095f, 0.28f)
        }
        clipShatter = Array(5) { i ->
            val base = pentatonic[(i * 2) % pentatonic.size]
            synthShatter(base, 0.11f, 0.34f)
        }
    }

    private fun synthTone(freq: Float, durSec: Float, amp: Float): ShortArray {
        val n = (sampleRate * durSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 28f) * (1f - exp(-t * 360f))
            val s = sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * freq * 2.0 * t)
            out[i] = (s * env * amp * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthSweep(f0: Float, f1: Float, durSec: Float, amp: Float, harmonic: Float): ShortArray {
        val n = (sampleRate * durSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val p = i.toFloat() / n
            val f = f0 + (f1 - f0) * p
            phase += 2.0 * PI * f / sampleRate
            val env = exp(-p * 5.2f)
            val s = sin(phase) + harmonic * sin(phase * 2.0)
            out[i] = (s * env * amp * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthShatter(baseFreq: Float, durSec: Float, amp: Float): ShortArray {
        val n = (sampleRate * durSec).toInt()
        val out = ShortArray(n)
        var seed = (baseFreq * 131f).toInt()
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            seed = seed * 1664525 + 1013904223
            val noise = ((seed ushr 16) and 0xFFFF) / 32768f - 1f
            val env = exp(-t * 32f)
            val tone = sin(2.0 * PI * baseFreq * t) + 0.5 * sin(2.0 * PI * baseFreq * 1.5 * t)
            val s = tone * 0.68 + noise * 0.32
            out[i] = (s * env * amp * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthWide(): ShortArray {
        val n = (sampleRate * 0.24f).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 320f + 560f * (t / 0.24f)
            phase += 2.0 * PI * f / sampleRate
            val env = sin(PI * (t / 0.24f).coerceIn(0f, 1f)).toFloat()
            val s = sin(phase) + 0.4 * sin(phase * 1.5)
            out[i] = (s * env * 0.32f * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthFail(): ShortArray {
        val n = (sampleRate * 0.42f).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val p = i.toFloat() / n
            val f = 220f * (1f - p * 0.72f)
            phase += 2.0 * PI * f / sampleRate
            val env = (1f - p) * (1f - p)
            val s = sin(phase) + 0.45 * sin(phase * 0.5)
            out[i] = (s * env * 0.46f * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthVictory(): ShortArray {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        val n = (sampleRate * 0.68f).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            var sample = 0.0
            for (k in notes.indices) {
                val start = k * 0.11f
                if (t >= start) {
                    val lt = t - start
                    val env = exp(-lt * 6.5f) * (1f - exp(-lt * 180f))
                    sample += (sin(2.0 * PI * notes[k] * lt) + 0.25 * sin(2.0 * PI * notes[k] * 2.0 * lt)) * env
                }
            }
            out[i] = (sample * 0.24 * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun playClip(clip: ShortArray) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        for (attempt in trackPool.indices) {
            val idx = (nextVoice + attempt) % trackPool.size
            val track = trackPool[idx] ?: continue
            if (now >= voiceBusyUntil[idx]) {
                nextVoice = (idx + 1) % trackPool.size
                voiceBusyUntil[idx] = now + (clip.size * 1000L / sampleRate)
                try {
                    track.write(clip, 0, clip.size, AudioTrack.WRITE_NON_BLOCKING)
                } catch (_: Throwable) {
                }
                return
            }
        }
    }

    fun playPaddleBounce() = playClip(clipPaddle)

    fun playWallTick() {
        val now = System.currentTimeMillis()
        if (now - lastWallMs < 65L) return
        lastWallMs = now
        playClip(clipWall)
    }

    fun playPegPing(combo: Int) {
        val now = System.currentTimeMillis()
        if (now - lastPingMs < 38L) return
        lastPingMs = now
        val noteIdx = combo.coerceAtLeast(0) % clipPing.size
        playClip(clipPing[noteIdx])
    }

    fun playTargetCrack() {
        val now = System.currentTimeMillis()
        if (now - lastShatterMs < 35L) return
        lastShatterMs = now
        playClip(clipCrack)
    }

    fun playTargetShatter(combo: Int) {
        val now = System.currentTimeMillis()
        if (now - lastShatterMs < 36L) return
        lastShatterMs = now
        playClip(clipShatter[combo.coerceAtLeast(0) % clipShatter.size])
    }

    fun playWideActivate() = playClip(clipWide)

    fun playFail() = playClip(clipFail)

    fun playVictory() = playClip(clipVictory)

    fun release() {
        for (i in trackPool.indices) {
            try {
                trackPool[i]?.stop()
                trackPool[i]?.release()
            } catch (_: Throwable) {
            }
            trackPool[i] = null
        }
    }
}
