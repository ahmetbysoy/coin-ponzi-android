package com.ramazanflow.core.common

class RingBuffer<T>(private val capacity: Int) {
    init { require(capacity > 0) }
    private val values = arrayOfNulls<Any>(capacity)
    private var head = 0
    private var size = 0

    @Synchronized
    fun add(value: T) {
        values[head] = value
        head = (head + 1) % capacity
        if (size < capacity) size++
    }

    @Suppress("UNCHECKED_CAST")
    @Synchronized
    fun last(count: Int): List<T> {
        val actual = count.coerceIn(0, size)
        val start = (head - actual + capacity) % capacity
        return List(actual) { index -> values[(start + index) % capacity] as T }
    }

    @Synchronized fun clear() { values.fill(null); head = 0; size = 0 }
    @Synchronized fun size(): Int = size
}
