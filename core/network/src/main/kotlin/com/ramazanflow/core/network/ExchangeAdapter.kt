package com.ramazanflow.core.network

import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.ExchangeId
import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.NormalizedTrade
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ExchangeAdapter {
    val id: ExchangeId
    val status: StateFlow<ConnectionStatus>
    val trades: Flow<NormalizedTrade>
    fun connect()
    fun disconnect()
    fun switchSymbol(symbol: MarketSymbol)
    fun destroy()
}
