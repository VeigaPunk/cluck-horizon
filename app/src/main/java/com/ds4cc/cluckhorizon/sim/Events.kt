package com.ds4cc.cluckhorizon.sim

enum class EventType {
    SHOT, MISSILE, BULLET_HIT, BIRD_DOWN, BIRD_ESCAPED, BIRD_DIVE, EGG_LAID, EGG_SPLAT, MISSILE_BLAST,
    CRATE, RATIONS, EXTRA_LIFE, DEATH, RESPAWN, WAVE_START,
    BOSS_SPAWN, BOSS_WARN, BOSS_SPECIAL, BOSS_ENRAGE, BOSS_HIT, BOSS_DOWN,
    SECTOR_CLEAR, GAME_OVER, WIN,
}

/** Bounded, allocation-free event list. The owner drains it once per frame with [clear]. */
class EventQueue(private val capacity: Int = 512) {
    private val types = Array(capacity) { EventType.SHOT }
    private val xs = FloatArray(capacity)
    private val ys = FloatArray(capacity)
    private val values = IntArray(capacity)
    private val details = IntArray(capacity)
    var size = 0
        private set

    fun push(type: EventType, x: Float = 0f, y: Float = 0f, value: Int = 0, detail: Int = 0) {
        if (size == capacity) return
        types[size] = type
        xs[size] = x
        ys[size] = y
        values[size] = value
        details[size] = detail
        size++
    }

    fun type(i: Int) = types[i]
    fun x(i: Int) = xs[i]
    fun y(i: Int) = ys[i]

    /** Score, tier or count, depending on the event. */
    fun value(i: Int) = values[i]

    /** Enemy type or special ordinal, depending on the event. */
    fun detail(i: Int) = details[i]

    fun clear() {
        size = 0
    }
}
