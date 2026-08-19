package com.ramazanflow.data.market

import com.ramazanflow.core.model.ConnectionState
import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.DataFreshness

object DataFreshnessEvaluator {
    fun evaluate(
        sources: List<ConnectionStatus>,
        running: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): DataFreshness {
        if (!running) return DataFreshness.OFFLINE
        if (sources.isEmpty()) return DataFreshness.UNKNOWN

        val connected = sources.filter { it.state == ConnectionState.CONNECTED }
        if (connected.isEmpty()) {
            return if (sources.any { it.state == ConnectionState.CONNECTING || it.state == ConnectionState.RECONNECTING }) {
                DataFreshness.CONNECTING
            } else {
                DataFreshness.OFFLINE
            }
        }

        val lastTrade = connected.mapNotNull { it.lastTradeAt }.maxOrNull()
            ?: return DataFreshness.CONNECTING
        return when (nowMillis - lastTrade) {
            in Long.MIN_VALUE..3_000L -> DataFreshness.LIVE
            in 3_001L..10_000L -> DataFreshness.DELAYED
            else -> DataFreshness.STALE
        }
    }
}
