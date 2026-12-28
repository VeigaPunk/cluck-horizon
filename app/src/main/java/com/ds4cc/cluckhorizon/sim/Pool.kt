package com.ds4cc.cluckhorizon.sim

/** Fixed-capacity object pool. Live items are `items[0 until count]`; removal swaps with the last. */
class Pool<T : Any>(capacity: Int, factory: () -> T) {
    private val items = ArrayList<T>(capacity).apply { repeat(capacity) { add(factory()) } }
    var count = 0
        private set
    val capacity get() = items.size

    operator fun get(index: Int): T = items[index]

    /** Next free item, or null when full. The caller must reset every field. */
    fun take(): T? = if (count < items.size) items[count++] else null

    fun removeAt(index: Int) {
        count--
        val gone = items[index]
        items[index] = items[count]
        items[count] = gone
    }

    fun clear() {
        count = 0
    }
}
