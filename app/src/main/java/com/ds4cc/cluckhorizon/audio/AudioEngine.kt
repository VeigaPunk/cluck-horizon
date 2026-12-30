package com.ds4cc.cluckhorizon.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.util.Log
import java.io.File
import java.util.concurrent.atomic.AtomicIntegerArray

/**
 * Plays the synthesized sounds. Every call is safe from the UI thread and nothing here throws:
 * a device without working audio simply stays quiet.
 */
class AudioEngine(context: Context) {
    private val app = context.applicationContext
    private val manager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val soundIds = AtomicIntegerArray(Sfx.entries.size)
    private val lastPlayed = LongArray(Sfx.entries.size)
    private val music = MusicPlayer(attributes)

    @Volatile private var pool: SoundPool? = null
    @Volatile private var released = false
    private var sfxVolume = 1f
    private var resumed = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> { music.duck(1f); if (resumed) music.resume() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> music.duck(0.3f)
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> music.pause()
        }
    }
    private var focusRequest: Any? = null

    init {
        quietly("sound pool") {
            pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attributes).build()
        }
        Thread({ quietly("sfx") { loadEffects() } }, "cluck-sfx").apply {
            priority = Thread.MIN_PRIORITY
            isDaemon = true
            start()
        }
    }

    /** Renders each effect once into the cache, then hands the files to SoundPool. */
    private fun loadEffects() {
        val dir = File(app.cacheDir, "sfx-v$CACHE_VERSION").apply { mkdirs() }
        // UI tick first: it is the first thing anyone hears.
        for (sfx in Sfx.entries.sortedByDescending { it == Sfx.UI_TICK }) {
            quietly("sfx ${sfx.name}") { loadEffect(dir, sfx) }
        }
    }

    private fun loadEffect(dir: File, sfx: Sfx) {
        if (released) return
        val file = File(dir, "${sfx.name.lowercase()}.wav")
        if (!file.exists() || file.length() <= Wav.HEADER) {
            dir.mkdirs()
            val part = File(dir, "${sfx.name}.part")
            part.writeBytes(Wav.encode(sfx.render(), Sfx.RATE))
            if (!part.renameTo(file)) return
        }
        val p = pool ?: return
        // Playing an id that is still decoding is a harmless no-op, so no completion tracking.
        soundIds.set(sfx.ordinal, p.load(file.path, 1))
    }

    fun setVolumes(musicVolume: Float, effectVolume: Float) {
        sfxVolume = effectVolume.coerceIn(0f, 1f)
        music.setVolume(musicVolume.coerceIn(0f, 1f))
    }

    /** [pan] runs from -1 (left) to 1 (right). Bursts of the same sound are thinned out. */
    fun play(sfx: Sfx, pan: Float = 0f, rate: Float = 1f) {
        val id = soundIds.get(sfx.ordinal)
        if (id == 0 || !resumed || sfxVolume <= 0f) return
        val now = System.nanoTime()
        if (now - lastPlayed[sfx.ordinal] < MIN_GAP_NS) return
        lastPlayed[sfx.ordinal] = now
        val v = sfx.gain * sfxVolume
        quietly("play") {
            pool?.play(id, v * (1f - 0.5f * maxOf(0f, pan)), v * (1f + 0.5f * minOf(0f, pan)), if (sfx.gain > 0.5f) 2 else 1, 0, rate)
        }
    }

    fun playMusic(song: Song?) = music.setSong(song)

    /** Quieter music behind the pause menu. */
    fun hush(on: Boolean) = music.hush(if (on) 0.4f else 1f)

    fun resume() {
        if (resumed || released) return
        resumed = true
        quietly("focus") { requestFocus() }
        quietly("music") { music.resume() }
        quietly("pool") { pool?.autoResume() }
    }

    fun pause() {
        if (!resumed) return
        resumed = false
        quietly("pool") { pool?.autoPause() }
        quietly("music") { music.pause() }
        quietly("focus") { abandonFocus() }
    }

    fun release() {
        pause()
        released = true
        quietly("music") { music.release() }
        quietly("pool") { pool?.release() }
        pool = null
    }

    private fun requestFocus() {
        val m = manager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = focusRequest as? AudioFocusRequest
                ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attributes)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build().also { focusRequest = it }
            m.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            m.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonFocus() {
        val m = manager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (focusRequest as? AudioFocusRequest)?.let { m.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            m.abandonAudioFocus(focusListener)
        }
    }

    private companion object {
        const val CACHE_VERSION = 1
        const val MIN_GAP_NS = 35_000_000L
    }
}

/** Runs [block]; audio trouble is logged and swallowed because it must never end a flight. */
internal inline fun quietly(what: String, block: () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        Log.w("CluckAudio", "$what unavailable", e)
    }
}
