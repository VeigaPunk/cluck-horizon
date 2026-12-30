package com.ds4cc.cluckhorizon.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import kotlin.math.max

/**
 * Owns the music thread: it synthesizes the current song a small buffer at a time and writes it to a
 * streaming track. Song changes fade through silence. While paused the thread sleeps.
 */
internal class MusicPlayer(private val attributes: AudioAttributes) {
    private val lock = Object()
    private var wanted: Song? = null
    private var running = false
    private var closed = false
    private var thread: Thread? = null

    @Volatile private var volume = 0.7f
    @Volatile private var duck = 1f
    @Volatile private var hush = 1f

    fun setSong(song: Song?) = synchronized(lock) {
        wanted = song
        lock.notifyAll()
    }

    fun setVolume(v: Float) {
        volume = v
        synchronized(lock) { lock.notifyAll() }
    }

    fun duck(level: Float) {
        duck = level
    }

    fun hush(level: Float) {
        hush = level
    }

    fun resume() = synchronized(lock) {
        if (closed) return@synchronized
        running = true
        if (thread == null) {
            thread = Thread({ quietly("music thread") { loop() } }, "cluck-music").apply {
                isDaemon = true
                start()
            }
        }
        lock.notifyAll()
    }

    fun pause() = synchronized(lock) {
        running = false
        lock.notifyAll()
    }

    fun release() = synchronized(lock) {
        closed = true
        running = false
        lock.notifyAll()
    }

    private fun openTrack(): AudioTrack {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(MusicSynth.RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val min = AudioTrack.getMinBufferSize(MusicSynth.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack(attributes, format, max(min * 2, FRAMES * 4 * 4), AudioTrack.MODE_STREAM, 0)
    }

    private fun loop() {
        var track: AudioTrack? = null
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val audio = openTrack()
            track = audio
            val synth = MusicSynth()
            val buffer = ShortArray(FRAMES * 2)
            var current: Song? = null
            var fade = 0f
            var level = 0f
            var playing = false
            while (true) {
                val target = synchronized(lock) {
                    // Nothing to do: paused, muted, or no song.
                    while (!closed && (!running || (wanted == null && fade <= 0f) || volume <= 0f)) {
                        if (playing) {
                            audio.pause()
                            audio.flush()
                            playing = false
                        }
                        fade = 0f
                        level = 0f
                        lock.wait()
                    }
                    if (closed) return
                    wanted
                }
                if (target !== current && fade <= 0f) {
                    current = target
                    if (target != null) synth.play(target)
                }
                val goal = if (target === current && target != null) 1f else 0f
                fade = if (goal > fade) minOf(goal, fade + FADE_STEP) else maxOf(goal, fade - FADE_STEP)
                synth.render(buffer, FRAMES, LEVEL)
                val next = fade * volume * duck * hush
                ramp(buffer, level, next)
                level = next
                if (!playing) {
                    audio.play()
                    playing = true
                }
                if (audio.write(buffer, 0, buffer.size) < 0) return
            }
        } finally {
            track?.let { quietly("track release") { it.release() } }
            synchronized(lock) { thread = null }
        }
    }

    private fun ramp(buffer: ShortArray, from: Float, to: Float) {
        for (i in 0 until FRAMES) {
            val g = from + (to - from) * i / FRAMES
            buffer[i * 2] = (buffer[i * 2] * g).toInt().toShort()
            buffer[i * 2 + 1] = (buffer[i * 2 + 1] * g).toInt().toShort()
        }
    }

    private companion object {
        const val FRAMES = 1024
        const val FADE_STEP = 0.08f
        const val LEVEL = 0.8f
    }
}
