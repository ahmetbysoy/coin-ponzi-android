package com.ramazanflow.data.market

import com.ramazanflow.core.model.ConnectionState
import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.DataFreshness
import com.ramazanflow.core.model.ExchangeId
import org.junit.Assert.assertEquals
import org.junit.Test

class DataFreshnessEvaluatorTest {
    private val now = 100_000L

    @Test fun liveWhenRecentConnectedTradeExists() {
        assertEquals(DataFreshness.LIVE, DataFreshnessEvaluator.evaluate(listOf(status(ConnectionState.CONNECTED, now - 500)), true, now))
    }

    @Test fun staleWhenLatestConnectedTradeIsOld() {
        assertEquals(DataFreshness.STALE, DataFreshnessEvaluator.evaluate(listOf(status(ConnectionState.CONNECTED, now - 20_000)), true, now))
    }

    @Test fun connectingBeforeFirstTrade() {
        assertEquals(DataFreshness.CONNECTING, DataFreshnessEvaluator.evaluate(listOf(status(ConnectionState.CONNECTING, null)), true, now))
    }

    @Test fun offlineWhenPipelineIsStopped() {
        assertEquals(DataFreshness.OFFLINE, DataFreshnessEvaluator.evaluate(listOf(status(ConnectionState.CONNECTED, now)), false, now))
    }

    private fun status(state: ConnectionState, lastTradeAt: Long?) = ConnectionStatus(
        exchange = ExchangeId.BINANCE_SPOT,
        state = state,
        lastTradeAt = lastTradeAt,
    )
}
