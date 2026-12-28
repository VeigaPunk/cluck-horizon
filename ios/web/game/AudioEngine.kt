package com.ds4cc.cluckhorizon.audio

import kotlin.math.max
import kotlin.math.min
import web.Sound
import web.Stream
import web.window

/** Same sounds, same calls and same mix as the Android class of this name; the page plays them. */
class AudioEngine {
    private val sounds = arrayOfNulls<Any>(Sfx.entries.size)
    private val lastPlayed = DoubleArray(Sfx.entries.size)
    private var sfxVolume = 1f

    private val synth = MusicSynth()
    private val pcm = ShortArray(Stream.FRAMES * 2)
    private var wanted: Song? = null
    private var current: Song? = null
    private var volume = 0.7f
    private var hush = 1f
    private var fade = 0f
    private var level = 0f

    init {
        // One sound per turn, so that the title screen moves from the first frame. UI tick first: it is heard first.
        fun render(rest: List<Sfx>) {
            val sfx = rest.firstOrNull() ?: return
            sounds[sfx.ordinal] = Sound.mono(sfx.render(), Sfx.RATE).unsafeCast<Any>()
            window.setTimeout({ render(rest.drop(1)) }, 0)
        }
        render(Sfx.entries.sortedByDescending { it == Sfx.UI_TICK })
        Stream({ volume > 0f && (wanted != null || fade > 0f) }, ::fill)
    }

    fun setVolumes(musicVolume: Float, effectVolume: Float) {
        sfxVolume = effectVolume.coerceIn(0f, 1f)
        volume = musicVolume.coerceIn(0f, 1f)
    }

    /** [pan] runs from -1 (left) to 1 (right). Bursts of the same sound are thinned out. */
    fun play(sfx: Sfx, pan: Float = 0f, rate: Float = 1f) {
        val buffer = sounds[sfx.ordinal] ?: return
        val now = window.performance.now().unsafeCast<Double>()
        if (sfxVolume <= 0f || now - lastPlayed[sfx.ordinal] < 35) return
        lastPlayed[sfx.ordinal] = now
        val v = sfx.gain * sfxVolume
        Sound.play(buffer, v * (1f - 0.5f * max(0f, pan)), v * (1f + 0.5f * min(0f, pan)), rate)
    }

    fun playMusic(song: Song?) { wanted = song }

    /** Quieter music behind the pause menu. */
    fun hush(on: Boolean) { hush = if (on) 0.4f else 1f }

    /** Song changes fade through silence. */
    private fun fill(left: FloatArray, right: FloatArray) {
        val target = wanted
        if (target !== current && fade <= 0f) {
            current = target
            if (target != null) synth.play(target)
        }
        val goal = if (target === current && target != null) 1f else 0f
        fade = if (goal > fade) min(goal, fade + FADE_STEP) else max(goal, fade - FADE_STEP)
        synth.render(pcm, left.size, 0.8f)
        val next = fade * volume * hush
        for (i in left.indices) {
            val g = (level + (next - level) * i / left.size) / 32768f
            left[i] = pcm[i * 2] * g
            right[i] = pcm[i * 2 + 1] * g
        }
        level = next
    }

    private companion object { const val FADE_STEP = 0.16f }
}
