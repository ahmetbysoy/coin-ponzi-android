package com.ramazanflow.domain.analytics

import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.TradeSide
import kotlin.math.log10

internal object SizeProfiles {
    const val MICRO_BUCKETS = 60
    private const val LOG_MIN_USD = 0.0
    private const val LOG_MAX_USD = 7.0

    val labels = arrayOf("<$1K", "$1K–$10K", "$10K–$50K", "$50K–$100K", "$100K–$500K", "$500K–$1M", "$1M+")
    private val tierMinimums = longArrayOf(
        0L, 1_000_000_000L, 10_000_000_000L, 50_000_000_000L,
        100_000_000_000L, 500_000_000_000L, 1_000_000_000_000L,
    )

    fun tierIndex(notionalMicros: Long): Int {
        for (index in tierMinimums.lastIndex downTo 0) {
            if (notionalMicros >= tierMinimums[index]) return index
        }
        return 0
    }

    fun microIndex(notionalMicros: Long): Int {
        val usd = (notionalMicros / 1_000_000.0).coerceAtLeast(1.0)
        val normalized = (log10(usd) - LOG_MIN_USD) / (LOG_MAX_USD - LOG_MIN_USD)
        return (normalized * MICRO_BUCKETS).toInt().coerceIn(0, MICRO_BUCKETS - 1)
    }
}

class SecondAccumulator(val epochSecond: Long) {
    var buyNotionalMicros = 0L; private set
    var sellNotionalMicros = 0L; private set
    var totalQuoteMicros = 0L; private set
    var totalQuantitySats = 0L; private set
    var tradeCount = 0; private set
    var firstPriceMicros = 0L; private set
    var lastPriceMicros = 0L; private set

    val summaryBuyCount = LongArray(7)
    val summarySellCount = LongArray(7)
    val summaryBuyNotional = LongArray(7)
    val summarySellNotional = LongArray(7)
    val microBuyNotional = LongArray(SizeProfiles.MICRO_BUCKETS)
    val microSellNotional = LongArray(SizeProfiles.MICRO_BUCKETS)

    fun addTrade(trade: NormalizedTrade) {
        val summary = SizeProfiles.tierIndex(trade.quoteMicros)
        val micro = SizeProfiles.microIndex(trade.quoteMicros)
        if (trade.side == TradeSide.BUY) {
            buyNotionalMicros = saturatedAdd(buyNotionalMicros, trade.quoteMicros)
            summaryBuyCount[summary]++
            summaryBuyNotional[summary] = saturatedAdd(summaryBuyNotional[summary], trade.quoteMicros)
            microBuyNotional[micro] = saturatedAdd(microBuyNotional[micro], trade.quoteMicros)
        } else {
            sellNotionalMicros = saturatedAdd(sellNotionalMicros, trade.quoteMicros)
            summarySellCount[summary]++
            summarySellNotional[summary] = saturatedAdd(summarySellNotional[summary], trade.quoteMicros)
            microSellNotional[micro] = saturatedAdd(microSellNotional[micro], trade.quoteMicros)
        }
        totalQuoteMicros = saturatedAdd(totalQuoteMicros, trade.quoteMicros)
        totalQuantitySats = saturatedAdd(totalQuantitySats, trade.quantitySats)
        if (firstPriceMicros == 0L) firstPriceMicros = trade.priceMicros
        lastPriceMicros = trade.priceMicros
        tradeCount++
    }

    private fun saturatedAdd(left: Long, right: Long): Long =
        if (right > 0L && left > Long.MAX_VALUE - right) Long.MAX_VALUE else left + right
}
