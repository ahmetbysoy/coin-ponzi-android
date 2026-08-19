package com.ramazanflow.core.model

enum class TradeSide { BUY, SELL }
enum class MarketType { SPOT, PERPETUAL, FUTURES }
enum class QuoteAsset { USD, USDT, USDC, EUR, BTC }
enum class ExchangeId(val displayName: String) {
    BINANCE_SPOT("Binance Spot"),
    BYBIT_SPOT("Bybit Spot"),
}

data class MarketSymbol(
    val base: String,
    val quote: String,
) {
    val pair: String get() = "$base$quote"
    val display: String get() = "$base/$quote"

    companion object {
        val BTC_USDT = MarketSymbol("BTC", "USDT")
    }
}

data class NormalizedTrade(
    val id: String,
    val source: ExchangeId,
    val marketType: MarketType,
    val quoteAsset: QuoteAsset,
    val symbol: MarketSymbol,
    val priceMicros: Long,
    val quantitySats: Long,
    val quoteMicros: Long,
    val side: TradeSide,
    val exchangeTimestamp: Long,
    val receivedTimestamp: Long,
) {
    val latencyMs: Long get() = (receivedTimestamp - exchangeTimestamp).coerceAtLeast(0L)
}
