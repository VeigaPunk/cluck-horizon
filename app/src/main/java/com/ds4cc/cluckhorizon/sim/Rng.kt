package com.ds4cc.cluckhorizon.sim

/** Small deterministic generator (xorshift64*), so a seed fully describes a flight. */
class Rng(seed: Long) {
    private var state = if (seed == 0L) 0x1F2E3D4C5B6A7988L else seed * -0x61c8864680b583ebL xor 0x2545F4914F6CDD1DL

    init {
        if (state == 0L) state = 1L
        repeat(4) { next() }
    }

    private fun next(): Long {
        state = state xor (state ushr 12)
        state = state xor (state shl 25)
        state = state xor (state ushr 27)
        return state * 0x2545F4914F6CDD1DL
    }

    /** Uniform in [0, 1). */
    fun unit(): Float = (next() ushr 40).toFloat() / (1L shl 24)

    fun range(from: Float, to: Float): Float = from + (to - from) * unit()

    fun below(n: Int): Int = (unit() * n).toInt().coerceIn(0, n - 1)
}
