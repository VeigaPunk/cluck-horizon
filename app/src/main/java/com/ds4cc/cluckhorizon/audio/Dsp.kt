package com.ds4cc.cluckhorizon.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Pure-Kotlin synthesis helpers. Everything the game plays is computed from these. */

enum class Wave { SINE, TRIANGLE, PULSE, SAW }

/** One sample of a unit-amplitude oscillator at [phase] (cycles). */
fun oscillate(wave: Wave, phase: Float, duty: Float = 0.5f): Float {
    val p = phase - kotlin.math.floor(phase)
    return when (wave) {
        Wave.SINE -> sin(p * 2f * PI.toFloat())
        Wave.TRIANGLE -> 1f - 4f * abs(p - 0.5f)
        Wave.PULSE -> if (p < duty) 1f else -1f
        Wave.SAW -> 2f * p - 1f
    }
}

/** White noise from a tiny LCG: repeatable, and no shared state. */
class Noise(seed: Int = 0x1234567) {
    private var s = seed
    fun next(): Float {
        s = s * 1664525 + 1013904223
        return (s shr 16) / 32768f
    }
}

/** Mono scratch pad on which a sound effect is painted layer by layer. */
class Canvas1D(seconds: Float, val rate: Int) {
    val data = FloatArray((seconds * rate).toInt())

    fun tone(
        at: Float, length: Float, from: Float, to: Float, wave: Wave, volume: Float,
        duty: Float = 0.5f, attack: Float = 0.003f, decay: Float = 4f, vibrato: Float = 0f, vibratoHz: Float = 6f,
    ) {
        val start = (at * rate).toInt()
        val n = (length * rate).toInt()
        var phase = 0f
        for (i in 0 until n) {
            if (start + i >= data.size) return
            val u = i.toFloat() / n
            val t = i.toFloat() / rate
            val f = from * (to / from).pow(u) * (1f + vibrato * sin(2f * PI.toFloat() * vibratoHz * t))
            phase += f / rate
            data[start + i] += oscillate(wave, phase, duty) * volume * envelope(t, u, attack, decay)
        }
    }

    /** Noise through a one-pole low-pass that sweeps from [from] to [to] Hz. */
    fun noise(
        at: Float, length: Float, from: Float, to: Float, volume: Float,
        attack: Float = 0.002f, decay: Float = 4f, seed: Int = 99, highPass: Boolean = false,
    ) {
        val noise = Noise(seed)
        val start = (at * rate).toInt()
        val n = (length * rate).toInt()
        var low = 0f
        for (i in 0 until n) {
            if (start + i >= data.size) return
            val u = i.toFloat() / n
            val cutoff = from * (to / from).pow(u)
            val k = 1f - exp(-2f * PI.toFloat() * cutoff / rate)
            val raw = noise.next()
            low += (raw - low) * k
            val v = if (highPass) raw - low else low
            data[start + i] += v * volume * envelope(i.toFloat() / rate, u, attack, decay)
        }
    }

    private fun envelope(t: Float, u: Float, attack: Float, decay: Float): Float =
        min(1f, t / attack) * exp(-decay * u) * min(1f, (1f - u) * 12f)

    /** Scales to [peak] and converts to 16-bit. */
    fun toPcm(peak: Float): ShortArray {
        var max = 1e-6f
        for (v in data) max = maxOf(max, abs(v))
        val k = peak / max * 32767f
        return ShortArray(data.size) { (data[it] * k).toInt().toShort() }
    }
}

/** Gentle saturation: close to linear when quiet, and never leaves (-1, 1). */
fun softClip(x: Float): Float = x / (1f + x * x * x * x).pow(0.25f)
