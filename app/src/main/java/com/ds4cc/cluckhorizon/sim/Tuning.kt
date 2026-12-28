package com.ds4cc.cluckhorizon.sim

/** Every gameplay constant that is not per-sector content. Distances are stage units, times are seconds. */
object Tuning {
    const val DT = 1f / 120f
    const val STAGE_H = 540f
    const val MIN_STAGE_W = 960f
    const val MAX_STAGE_W = 1280f

    // Inertial flight (stick, keys, gamepad).
    const val SHIP_ACCEL = 2600f
    const val SHIP_DAMPING = 7.5f
    const val SHIP_MAX_SPEED = 400f

    // Relative drag: the ship chases a target the finger pushes around, up to a fair top speed.
    const val DRAG_GAIN = 1.3f
    const val DRAG_RESPONSE = 26f
    const val DRAG_MAX_SPEED = 900f

    const val SHIP_RADIUS = 12f
    const val SHIP_HOME_Y = STAGE_H - 70f
    const val SHIP_MIN_Y = STAGE_H - 230f
    const val SHIP_MAX_Y = STAGE_H - 34f
    const val SHIP_MARGIN_X = 24f

    const val FIRE_EVERY = 0.17f
    const val BULLET_SPEED = 560f
    const val BULLET_DAMAGE = 1
    const val MISSILE_SPEED = 330f
    const val MISSILE_HOMING = 150f
    const val MISSILE_DAMAGE = 12
    const val BLAST_RADIUS = 78f
    const val BLAST_DAMAGE = 4
    const val MISSILES_START = 2
    const val MISSILES_CAP = 6

    const val EGG_RADIUS = 6f
    const val PICKUP_SPEED = 95f
    const val PICKUP_CHANCE = 0.12f
    const val PICKUP_SCORE = 50
    const val OVERSTOCK_SCORE = 250

    const val LIVES_START = 3
    const val LIVES_CAP = 5
    const val EXTRA_LIFE_EVERY = 5000
    const val LIFE_BONUS = 200
    const val COMMANDER_SCORE = 1000
    const val RESPAWN_S = 1.2f
    const val PROTECT_S = 2f

    const val SECTOR_INTRO_S = 2.4f
    const val WAVE_GAP_S = 0.9f
    const val OUTRO_S = 2.2f

    /** After this long a flock loses patience: birds peel off one by one and do not come back. */
    const val PATIENCE_S = 38f
    const val IMPATIENT_DIVE_EVERY = 1.1f
    const val DIVE_WINDUP_S = 0.45f

    const val TELEGRAPH_S = 0.7f
    const val CHARGE_TELEGRAPH_S = 0.85f

    const val SCORE_LIMIT = 100_000_000
}
