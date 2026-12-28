package com.ds4cc.cluckhorizon.sim

class Ship {
    var x = 0f
    var y = Tuning.SHIP_HOME_Y
    var vx = 0f
    var vy = 0f
    var alive = true
    var protect = 0f
    var deadT = 0f
}

enum class BirdState { FORMATION, WINDUP, DIVE }

class Bird {
    /** Enemy type index, or [DEBRIS]. */
    var type = 0
    var hp = 0
    var x = 0f
    var y = 0f

    // Formation slot, plus an offset that eases to zero while the bird flies in.
    var slotX = 0f
    var slotY = 0f
    var phase = 0f
    var param = 0f
    var offX = 0f
    var offY = 0f
    var entry = 0f
    var entryDelay = 0f

    var state = BirdState.FORMATION
    var stateT = 0f
    var vx = 0f
    var vy = 0f
    var minion = false
    var leaving = false

    /** Seconds of white flash left after a hit; presentation only. */
    var flash = 0f

    val isDebris get() = type == DEBRIS
    val halfW get() = if (isDebris) Content.DEBRIS_HALF else Content.enemies[type].halfW
    val halfH get() = if (isDebris) Content.DEBRIS_HALF else Content.enemies[type].halfH

    companion object {
        const val DEBRIS = 3
    }
}

class Bullet {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var tier = 0
}

class Missile {
    var x = 0f
    var y = 0f
    var vx = 0f
}

class Egg {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var spin = 0f
    var hot = false
}

enum class PickupKind { CRATE, RATIONS }

class Pickup {
    var x = 0f
    var y = 0f
    var t = 0f
    var kind = PickupKind.CRATE
}

enum class BossState { ENTER, FIGHT, WARN, CHARGE, RETURN }

class Boss {
    var active = false
    var x = 0f
    var y = 0f
    var hp = 0
    var maxHp = 1
    var t = 0f
    var state = BossState.ENTER
    var driftPhase = 0f
    var volleyT = 0f
    var specialT = 0f
    var specialIndex = 0

    /** Seconds until the announced special fires; > 0 only in [BossState.WARN]. */
    var warn = 0f
    var pending = Special.RADIAL
    var laneX = 0f
    var flash = 0f

    // Timed egg streams (SWEEP and SPIRAL).
    var streamLeft = 0
    var streamTotal = 1
    var streamT = 0f
    var streamDir = 1f
    var streamKind = Special.SWEEP
    var emberT = 0f

    val enraged get() = hp * 2 <= maxHp

    companion object {
        const val HOME_Y = 138f
        const val HALF_W = 62f
        const val HALF_H = 44f
    }
}
