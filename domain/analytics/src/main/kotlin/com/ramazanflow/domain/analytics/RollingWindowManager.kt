package com.ramazanflow.domain.analytics

import com.ramazanflow.core.common.FixedPointMath
import com.ramazanflow.core.model.FlowAggregateRecord
import com.ramazanflow.core.model.MarketUiState
import com.ramazanflow.core.model.MicroBucket
import com.ramazanflow.core.model.MicroSizeProfile
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.SummaryBucket
import java.math.BigInteger
import java.util.ArrayDeque

class RollingWindowManager(private val maxHistorySeconds: Int = 3_600) {
    private val history = ArrayDeque<SecondAccumulator>(maxHistorySeconds + 1)
    private val pendingPersistence = ArrayDeque<FlowAggregateRecord>()
    private var current: SecondAccumulator? = null

    fun addTrade(trade: NormalizedTrade) {
        val epochSecond = trade.receivedTimestamp / 1_000L
        val active = current
        if (active == null || active.epochSecond != epochSecond) {
            active?.let(::finalize)
            current = SecondAccumulator(epochSecond).also { it.addTrade(trade) }
        } else {
            active.addTrade(trade)
        }
    }

    fun advanceClock(nowMillis: Long) {
        val active = current ?: return
        if (active.epochSecond < nowMillis / 1_000L) {
            finalize(active)
            current = null
        }
    }

    fun drainPendingPersistence(): List<FlowAggregateRecord> = buildList {
        while (pendingPersistence.isNotEmpty()) add(pendingPersistence.removeFirst())
    }

    fun buildSnapshot(
        timeframeSeconds: Int,
        totalTrades: Long,
        tape: List<NormalizedTrade>,
        nowMillis: Long,
    ): MarketUiState {
        val cutoff = nowMillis / 1_000L - timeframeSeconds
        val windows = history.filter { it.epochSecond >= cutoff }.toMutableList()
        current?.takeIf { it.epochSecond >= cutoff }?.let(windows::add)
        if (windows.isEmpty()) return MarketUiState(timeframeSeconds = timeframeSeconds, totalTrades = totalTrades, tape = tape, updatedAt = nowMillis)

        val microBuy = LongArray(SizeProfiles.MICRO_BUCKETS)
        val microSell = LongArray(SizeProfiles.MICRO_BUCKETS)
        val summaryBuyCount = LongArray(7)
        val summarySellCount = LongArray(7)
        val summaryBuy = LongArray(7)
        val summarySell = LongArray(7)
        var buy = BigInteger.ZERO
        var sell = BigInteger.ZERO
        var quote = BigInteger.ZERO
        var quantity = BigInteger.ZERO

        windows.forEach { window ->
            buy = buy.add(BigInteger.valueOf(window.buyNotionalMicros))
            sell = sell.add(BigInteger.valueOf(window.sellNotionalMicros))
            quote = quote.add(BigInteger.valueOf(window.totalQuoteMicros))
            quantity = quantity.add(BigInteger.valueOf(window.totalQuantitySats))
            for (index in microBuy.indices) {
                microBuy[index] = saturatedAdd(microBuy[index], window.microBuyNotional[index])
                microSell[index] = saturatedAdd(microSell[index], window.microSellNotional[index])
            }
            for (index in summaryBuy.indices) {
                summaryBuyCount[index] += window.summaryBuyCount[index]
                summarySellCount[index] += window.summarySellCount[index]
                summaryBuy[index] = saturatedAdd(summaryBuy[index], window.summaryBuyNotional[index])
                summarySell[index] = saturatedAdd(summarySell[index], window.summarySellNotional[index])
            }
        }

        val vwap = if (quantity == BigInteger.ZERO) 0L else quote
            .multiply(BigInteger.valueOf(FixedPointMath.SAT_SCALE))
            .divide(quantity)
            .longValueExact()
        val maxVolume = maxOf(microBuy.maxOrNull() ?: 0L, microSell.maxOrNull() ?: 0L).coerceAtLeast(1L)
        val lastCompleted = history.lastOrNull()

        return MarketUiState(
            currentPriceMicros = windows.last().lastPriceMicros,
            timeframeOpenPriceMicros = windows.first().firstPriceMicros,
            timeframeSeconds = timeframeSeconds,
            buyNotionalMicros = buy.toLongSaturated(),
            sellNotionalMicros = sell.toLongSaturated(),
            vwapMicros = vwap,
            tradesPerSecond = lastCompleted?.tradeCount?.toFloat() ?: 0f,
            totalTrades = totalTrades,
            microSizeProfile = MicroSizeProfile(
                buckets = List(SizeProfiles.MICRO_BUCKETS) { MicroBucket(it, microBuy[it], microSell[it]) },
                maxVolumeMicros = maxVolume,
                revision = totalTrades,
            ),
            summaryProfile = List(7) { index ->
                SummaryBucket(SizeProfiles.labels[index], summaryBuyCount[index], summarySellCount[index], summaryBuy[index], summarySell[index])
            },
            priceSeriesMicros = windows.takeLast(180).map { it.lastPriceMicros },
            tape = tape,
            updatedAt = nowMillis,
        )
    }

    private fun finalize(window: SecondAccumulator) {
        history.addLast(window)
        pendingPersistence.addLast(window.toRecord())
        while (history.size > maxHistorySeconds) history.removeFirst()
    }

    private fun SecondAccumulator.toRecord() = FlowAggregateRecord(
        symbol = "BTCUSDT",
        bucketStart = epochSecond * 1_000L,
        buyNotionalMicros = buyNotionalMicros,
        sellNotionalMicros = sellNotionalMicros,
        tradeCount = tradeCount,
        vwapMicros = FixedPointMath.vwapMicros(totalQuoteMicros, totalQuantitySats),
    )

    private fun saturatedAdd(left: Long, right: Long): Long = if (right > 0L && left > Long.MAX_VALUE - right) Long.MAX_VALUE else left + right
    private fun BigInteger.toLongSaturated(): Long = if (bitLength() >= 63) Long.MAX_VALUE else toLong()
}
