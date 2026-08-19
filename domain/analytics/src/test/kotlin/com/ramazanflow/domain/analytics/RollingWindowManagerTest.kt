package com.ramazanflow.domain.analytics

import com.ramazanflow.core.common.FixedPointMath
import com.ramazanflow.core.model.ExchangeId
import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.MarketType
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.QuoteAsset
import com.ramazanflow.core.model.TradeSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RollingWindowManagerTest {
    @Test fun rollingSnapshotKeepsCompletedHistory() {
        val manager = RollingWindowManager(60)
        val base = 1_700_000_000_000L
        manager.addTrade(trade("1", TradeSide.BUY, base))
        manager.addTrade(trade("2", TradeSide.SELL, base + 1_100L))
        manager.advanceClock(base + 2_100L)
        assertEquals(2, manager.drainPendingPersistence().size)

        val snapshot = manager.buildSnapshot(60, 2L, emptyList(), base + 2_100L)
        assertEquals(2L, snapshot.totalTrades)
        assertTrue(snapshot.buyNotionalMicros > 0L)
        assertTrue(snapshot.sellNotionalMicros > 0L)
        assertEquals(60, snapshot.microSizeProfile.buckets.size)
    }

    private fun trade(id: String, side: TradeSide, timestamp: Long): NormalizedTrade {
        val price = 67_000L * FixedPointMath.MICRO_SCALE
        val quantity = 10_000_000L
        return NormalizedTrade(
            id, ExchangeId.BINANCE_SPOT, MarketType.SPOT, QuoteAsset.USDT,
            MarketSymbol.BTC_USDT, price, quantity, FixedPointMath.quoteMicros(price, quantity),
            side, timestamp, timestamp,
        )
    }
}
