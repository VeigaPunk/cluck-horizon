package com.ds4cc.cluckhorizon.ui

import android.content.Context
import android.content.SharedPreferences
import com.ds4cc.cluckhorizon.sim.Checkpoint
import com.ds4cc.cluckhorizon.sim.Content
import com.ds4cc.cluckhorizon.sim.Tuning

/** Everything that survives the process. Reads never trust what is on disk. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var best: Int = int(BEST, 0, 0 until Tuning.SCORE_LIMIT)
        private set

    /** Highest playable sector, zero-based. */
    var unlocked: Int = int(UNLOCKED, 0, Content.sectors.indices)
        private set

    private val sectorBest = IntArray(Content.sectors.size) { int(SECTOR_BEST + it, 0, 0 until Tuning.SCORE_LIMIT) }

    var checkpoint: Checkpoint? = Checkpoint.decode(string(CHECKPOINT), unlocked)
        private set

    /** Start of the sector the checkpoint is in, for "restart sector". */
    var sectorStart: Checkpoint? = Checkpoint.decode(string(SECTOR_START), unlocked)
        private set

    var howToSeen: Boolean = bool(HOW_TO, false)
        private set

    var settings: Settings = Settings().let { d ->
        Settings(
            music = int("music", d.music, 0..10),
            effects = int("effects", d.effects, 0..10),
            stick = bool("stick", d.stick),
            alwaysFire = bool("alwaysFire", d.alwaysFire),
            haptics = bool("haptics", d.haptics),
            reducedMotion = bool("reducedMotion", d.reducedMotion),
            leftHanded = bool("leftHanded", d.leftHanded),
        )
    }
        private set

    fun save(s: Settings) {
        settings = s
        edit {
            putInt("music", s.music)
            putInt("effects", s.effects)
            putBoolean("stick", s.stick)
            putBoolean("alwaysFire", s.alwaysFire)
            putBoolean("haptics", s.haptics)
            putBoolean("reducedMotion", s.reducedMotion)
            putBoolean("leftHanded", s.leftHanded)
        }
    }

    fun sectorBest(sector: Int) = sectorBest[sector]

    /** True when [score] is a new record. */
    fun offerBest(score: Int): Boolean {
        if (score <= best) return false
        best = score
        edit { putInt(BEST, score) }
        return true
    }

    fun offerSectorBest(sector: Int, score: Int): Boolean {
        if (score <= sectorBest[sector]) return false
        sectorBest[sector] = score
        edit { putInt(SECTOR_BEST + sector, score) }
        return true
    }

    fun unlock(sector: Int) {
        val next = sector.coerceIn(unlocked, Content.sectors.lastIndex)
        if (next == unlocked) return
        unlocked = next
        edit { putInt(UNLOCKED, next) }
    }

    fun saveCheckpoint(c: Checkpoint?, updateSectorStart: Boolean = true) {
        checkpoint = c
        if (updateSectorStart && (c == null || c.wave == 0)) sectorStart = c
        edit {
            putString(CHECKPOINT, c?.encode())
            putString(SECTOR_START, sectorStart?.encode())
        }
    }

    fun markHowToSeen() {
        howToSeen = true
        edit { putBoolean(HOW_TO, true) }
    }

    private inline fun edit(change: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(change).apply()

    // A value of the wrong type throws ClassCastException; treat it like a missing one.
    private fun <T> safely(fallback: T, read: () -> T): T = try { read() } catch (_: ClassCastException) { fallback }

    private fun int(key: String, fallback: Int, range: IntRange) =
        safely(fallback) { prefs.getInt(key, fallback) }.let { if (it in range) it else fallback }

    private fun bool(key: String, fallback: Boolean) = safely(fallback) { prefs.getBoolean(key, fallback) }
    private fun string(key: String) = safely<String?>(null) { prefs.getString(key, null) }

    companion object {
        const val FILE = "cluck_horizon"
        const val BEST = "best"
        const val UNLOCKED = "unlocked"
        const val SECTOR_BEST = "sectorBest"
        const val CHECKPOINT = "checkpoint"
        const val SECTOR_START = "sectorStart"
        const val HOW_TO = "howToSeen"
    }
}
