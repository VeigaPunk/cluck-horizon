package com.ds4cc.cluckhorizon.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Streams a [Song] as interleaved stereo 16-bit PCM. Fixed voices, no allocation after construction,
 * so the audio thread can call [render] forever.
 */
class MusicSynth(private val rate: Int = RATE) {
    private var song: Song? = null
    private var step = 0
    private var samplesLeft = 0

    private val lead = Voice()
    private val leadEcho = Voice()
    private val arp = Voice()
    private val bass = Voice()
    private val alarm = Voice()
    private val noise = Noise(4711)
    private var kickT = 9f
    private var snareT = 9f
    private var hatT = 9f
    private var kickPhase = 0f
    private var hatLow = 0f

    fun play(next: Song) {
        song = next
        step = 0
        samplesLeft = 0
        lead.off(); leadEcho.off(); arp.off(); bass.off(); alarm.off()
        kickT = 9f; snareT = 9f; hatT = 9f
    }

    /** Fills [frames] stereo frames; silence when no song is set. */
    fun render(out: ShortArray, frames: Int, gain: Float = 1f) {
        val s = song
        if (s == null) {
            out.fill(0, 0, frames * 2)
            return
        }
        val dt = 1f / rate
        for (i in 0 until frames) {
            if (samplesLeft == 0) {
                advance(s)
                samplesLeft = (s.stepSeconds * rate).toInt()
            }
            samplesLeft--
            val style = s.style
            val leadV = lead.next(dt) * if (style.leadWave == Wave.TRIANGLE) 0.42f else 0.24f
            val echo = leadEcho.next(dt) * if (style.leadWave == Wave.TRIANGLE) 0.15f else 0.08f
            val arpV = arp.next(dt) * if (style.soft) 0.1f else 0.085f
            val bassV = bass.next(dt) * 0.4f
            val alarmV = alarm.next(dt) * 0.05f
            val drums = drums(dt) * if (style.soft) 0.6f else 1f
            val mid = bassV + drums + leadV
            out[i * 2] = pcm((mid + echo * 0.4f + arpV * 1.25f + alarmV) * gain)
            out[i * 2 + 1] = pcm((mid + echo * 1.4f + arpV * 0.6f + alarmV) * gain)
        }
    }

    private fun pcm(x: Float): Short = (softClip(x * MASTER) * 31000f).toInt().toShort()

    private fun advance(s: Song) {
        val style = s.style
        val i = step
        val beat = i % 8
        val chord = s.chords[i / 4]
        val len = s.stepSeconds
        val note = s.melody[i]
        if (note > 0f) {
            var hold = 1
            while (hold < 4 && s.melody[(i + hold) % s.steps] == 0f) hold++
            lead.on(note, style.leadWave, style.leadDuty, len * hold * 0.95f, if (style.soft) 2.2f else 1.6f, 0.006f)
        }
        val echoNote = s.melody[(i + s.steps - 3) % s.steps]
        if (echoNote > 0f) leadEcho.on(echoNote, style.leadWave, style.leadDuty, len * 1.6f, 3f, 0.002f)
        val pitch = when (style.arp[i % style.arp.size]) { 0 -> chord.root; 1 -> chord.third; else -> chord.fifth }
        arp.on(pitch * 2f * style.arpOctave, Wave.PULSE, 0.125f, len * 0.9f, 4f, 0f)
        when (style.bass[beat]) {
            1 -> bass.on(chord.root, Wave.TRIANGLE, 0.5f, len * 1.5f, 1.4f, 0f)
            2 -> bass.on(chord.root * 2f, Wave.TRIANGLE, 0.5f, len * 1.2f, 1.8f, 0f)
            3 -> bass.on(chord.fifth, Wave.TRIANGLE, 0.5f, len * 1.4f, 1.6f, 0f)
        }
        if (style.urgent && i % 16 < 8) {
            alarm.on(chord.fifth * if (i % 2 == 0) 4f else 4.24f, Wave.SAW, 0.5f, len, 1f, 0f)
        }
        val fill = i % 64 >= 60 && !style.soft
        if (style.kick shr beat and 1 == 1) { kickT = 0f; kickPhase = 0f }
        if (style.snare shr beat and 1 == 1 || fill) snareT = 0f
        if (style.hat shr beat and 1 == 1) hatT = 0f
        step = (i + 1) % s.steps
    }

    private fun drums(dt: Float): Float {
        var v = 0f
        val n = noise.next()
        if (kickT < 0.22f) {
            kickPhase += (46f + 120f * exp(-kickT * 34f)) * dt
            v += sin(kickPhase * 2f * PI.toFloat()) * exp(-kickT * 13f) * 0.55f
            kickT += dt
        }
        if (snareT < 0.16f) {
            v += (n * 0.26f + sin(snareT * 2f * PI.toFloat() * 185f) * 0.12f) * exp(-snareT * 24f)
            snareT += dt
        }
        hatLow += (n - hatLow) * 0.45f
        if (hatT < 0.05f) {
            v += (n - hatLow) * exp(-hatT * 80f) * 0.12f
            hatT += dt
        }
        return v
    }

    private inner class Voice {
        private var wave = Wave.PULSE
        private var duty = 0.5f
        private var freq = 0f
        private var phase = 0f
        private var t = 0f
        private var length = 0f
        private var decay = 0f
        private var vibrato = 0f
        private var level = 0f

        fun on(freq: Float, wave: Wave, duty: Float, length: Float, decay: Float, vibrato: Float) {
            this.freq = freq; this.wave = wave; this.duty = duty
            this.length = length; this.decay = decay; this.vibrato = vibrato
            t = 0f
        }

        fun off() {
            length = 0f
            level = 0f
        }

        fun next(dt: Float): Float {
            val u = if (length > 0f) t / length else 1f
            val target = if (u < 1f) exp(-decay * u) else 0f
            // Slewed level: note starts and stops never click.
            level += (target - level) * min(1f, dt * 420f)
            if (level < 1e-4f && u >= 1f) return 0f
            val wobble = 1f + vibrato * sin(t * 36f) * min(1f, max(0f, t - 0.12f) * 6f)
            phase += freq * wobble * dt
            if (phase >= 1f) phase -= 1f
            t += dt
            return oscillate(wave, phase, duty) * level
        }
    }

    companion object {
        const val RATE = 44100
        private const val MASTER = 0.95f
    }
}
