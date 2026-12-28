package com.ds4cc.cluckhorizon.sim

/** State at the start of an encounter. `wave == waves.size` means the commander. Sector is zero-based. */
data class Checkpoint(
    val sector: Int,
    val wave: Int,
    val score: Int,
    val lives: Int,
    val missiles: Int,
    val weapon: Int,
    val seconds: Int = 0,
    val downed: Int = 0,
    val deaths: Int = 0,
    val shots: Int = 0,
    val hits: Int = 0,
) {
    fun isValid(unlocked: Int): Boolean =
        sector in Content.sectors.indices && sector <= unlocked &&
            wave in 0..Content.sectors[sector].waves.size &&
            score in 0 until Tuning.SCORE_LIMIT &&
            lives in 1..Tuning.LIVES_CAP &&
            missiles in 0..Tuning.MISSILES_CAP &&
            weapon in Content.weapons.indices &&
            seconds >= 0 && downed >= 0 && deaths >= 0 && hits in 0..shots

    fun encode(): String =
        intArrayOf(VERSION, sector, wave, score, lives, missiles, weapon, seconds, downed, deaths, shots, hits)
            .joinToString(",")

    companion object {
        private const val VERSION = 1

        /** Null for anything malformed, out of range, or ahead of what the player has unlocked. */
        fun decode(text: String?, unlocked: Int): Checkpoint? {
            val v = text?.split(',')?.map { it.toIntOrNull() ?: return null } ?: return null
            if (v.size != 12 || v[0] != VERSION) return null
            return Checkpoint(v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11])
                .takeIf { it.isValid(unlocked) }
        }
    }
}
