package com.ramazanflow.core.common

import com.ramazanflow.core.model.NormalizedTrade
import java.util.LinkedHashMap

class TradeValidator(
    private val minPriceMicros: Long = 1_000L * FixedPointMath.MICRO_SCALE,
    private val maxPriceMicros: Long = 1_000_000L * FixedPointMath.MICRO_SCALE,
) {
    fun isValid(trade: NormalizedTrade, now: Long = System.currentTimeMillis()): Boolean {
        if (trade.priceMicros !in minPriceMicros..maxPriceMicros) return false
        if (trade.quantitySats <= 0L || trade.quoteMicros <= 0L) return false
        val age = now - trade.exchangeTimestamp
        return age in -5_000L..60_000L
    }
}

class TradeDeduplicator(private val capacity: Int = 50_000) {
    private val seen = object : LinkedHashMap<String, Unit>(capacity, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?): Boolean = size > capacity
    }

    @Synchronized
    fun isUnique(trade: NormalizedTrade): Boolean {
        val key = "${trade.source}:${trade.id}"
        if (seen.containsKey(key)) return false
        seen[key] = Unit
        return true
    }

    @Synchronized
    fun clear() = seen.clear()
}
