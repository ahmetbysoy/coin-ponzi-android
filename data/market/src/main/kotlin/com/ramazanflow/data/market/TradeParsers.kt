package com.ramazanflow.data.market

import com.ramazanflow.core.common.ExactDecimalParser
import com.ramazanflow.core.common.FixedPointMath
import com.ramazanflow.core.model.ExchangeId
import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.MarketType
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.QuoteAsset
import com.ramazanflow.core.model.TradeSide
import org.json.JSONObject

object BinanceTradeParser {
    fun parse(text: String, symbol: MarketSymbol, receivedAt: Long): List<NormalizedTrade> {
        val data = JSONObject(text)
        if (data.optString("e") != "aggTrade") return emptyList()
        val price = ExactDecimalParser.priceMicros(data.getString("p"))
        val quantity = ExactDecimalParser.quantitySats(data.getString("q"))
        return listOf(
            NormalizedTrade(
                id = data.getLong("a").toString(),
                source = ExchangeId.BINANCE_SPOT,
                marketType = MarketType.SPOT,
                quoteAsset = QuoteAsset.USDT,
                symbol = symbol,
                priceMicros = price,
                quantitySats = quantity,
                quoteMicros = FixedPointMath.quoteMicros(price, quantity),
                side = if (data.getBoolean("m")) TradeSide.SELL else TradeSide.BUY,
                exchangeTimestamp = data.getLong("T"),
                receivedTimestamp = receivedAt,
            ),
        )
    }
}

object BybitTradeParser {
    fun parse(text: String, symbol: MarketSymbol, receivedAt: Long): List<NormalizedTrade> {
        val root = JSONObject(text)
        if (!root.optString("topic").startsWith("publicTrade.")) return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        return buildList(data.length()) {
            for (index in 0 until data.length()) {
                val item = data.getJSONObject(index)
                val price = ExactDecimalParser.priceMicros(item.getString("p"))
                val quantity = ExactDecimalParser.quantitySats(item.getString("v"))
                add(
                    NormalizedTrade(
                        id = item.getString("i"),
                        source = ExchangeId.BYBIT_SPOT,
                        marketType = MarketType.SPOT,
                        quoteAsset = QuoteAsset.USDT,
                        symbol = symbol,
                        priceMicros = price,
                        quantitySats = quantity,
                        quoteMicros = FixedPointMath.quoteMicros(price, quantity),
                        side = if (item.getString("S") == "Buy") TradeSide.BUY else TradeSide.SELL,
                        exchangeTimestamp = item.getLong("T"),
                        receivedTimestamp = receivedAt,
                    ),
                )
            }
        }
    }
}
