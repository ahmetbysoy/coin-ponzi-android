package com.ramazanflow.data.market

import com.ramazanflow.core.model.ExchangeId
import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.NormalizedTrade
import okhttp3.OkHttpClient
import okhttp3.WebSocket

class BinanceSpotAdapter(client: OkHttpClient) : BaseExchangeAdapter(ExchangeId.BINANCE_SPOT, client) {
    override fun socketUrl(symbol: MarketSymbol): String =
        "wss://stream.binance.com:9443/ws/${symbol.pair.lowercase()}@aggTrade"

    override fun parse(text: String, symbol: MarketSymbol, receivedAt: Long): List<NormalizedTrade> =
        BinanceTradeParser.parse(text, symbol, receivedAt)
}

class BybitSpotAdapter(client: OkHttpClient) : BaseExchangeAdapter(ExchangeId.BYBIT_SPOT, client) {
    override fun socketUrl(symbol: MarketSymbol): String = "wss://stream.bybit.com/v5/public/spot"

    override fun onSocketOpened(socket: WebSocket, symbol: MarketSymbol) {
        socket.send("""{"op":"subscribe","args":["publicTrade.${symbol.pair}"]}""")
    }

    override fun parse(text: String, symbol: MarketSymbol, receivedAt: Long): List<NormalizedTrade> =
        BybitTradeParser.parse(text, symbol, receivedAt)
}
