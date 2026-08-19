package com.ramazanflow.data.market

import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.TradeSide
import org.junit.Assert.assertEquals
import org.junit.Test

class TradeParsersTest {
    @Test fun parsesBinanceFixtureExactly() {
        val json = resource("binance-aggtrade.json")
        val trade = BinanceTradeParser.parse(json, MarketSymbol.BTC_USDT, 1_700_000_000_123L).single()
        assertEquals(67_421_500_000L, trade.priceMicros)
        assertEquals(100_000L, trade.quantitySats)
        assertEquals(TradeSide.BUY, trade.side)
    }

    @Test fun parsesBybitFixtureExactly() {
        val json = resource("bybit-trade.json")
        val trade = BybitTradeParser.parse(json, MarketSymbol.BTC_USDT, 1_700_000_000_123L).single()
        assertEquals(67_420_250_000L, trade.priceMicros)
        assertEquals(200_000L, trade.quantitySats)
        assertEquals(TradeSide.SELL, trade.side)
    }

    private fun resource(name: String): String = checkNotNull(javaClass.classLoader?.getResource(name)).readText()
}
