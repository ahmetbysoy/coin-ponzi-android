package com.ramazanflow.core.model

data class MicroBucket(
    val index: Int,
    val buyNotionalMicros: Long,
    val sellNotionalMicros: Long,
)

data class MicroSizeProfile(
    val buckets: List<MicroBucket> = List(60) { MicroBucket(it, 0L, 0L) },
    val minLogUsd: Double = 0.0,
    val maxLogUsd: Double = 7.0,
    val maxVolumeMicros: Long = 1L,
    val revision: Long = 0L,
)

data class SummaryBucket(
    val label: String,
    val buyCount: Long,
    val sellCount: Long,
    val buyNotionalMicros: Long,
    val sellNotionalMicros: Long,
)

data class FlowAggregateRecord(
    val symbol: String,
    val bucketStart: Long,
    val buyNotionalMicros: Long,
    val sellNotionalMicros: Long,
    val tradeCount: Int,
    val vwapMicros: Long,
)

data class MarketUiState(
    val currentPriceMicros: Long = 0L,
    val timeframeOpenPriceMicros: Long = 0L,
    val timeframeSeconds: Int = 300,
    val buyNotionalMicros: Long = 0L,
    val sellNotionalMicros: Long = 0L,
    val vwapMicros: Long = 0L,
    val tradesPerSecond: Float = 0f,
    val totalTrades: Long = 0L,
    val microSizeProfile: MicroSizeProfile = MicroSizeProfile(),
    val summaryProfile: List<SummaryBucket> = emptyList(),
    val priceSeriesMicros: List<Long> = emptyList(),
    val tape: List<NormalizedTrade> = emptyList(),
    val updatedAt: Long = 0L,
) {
    val priceChangePercent: Double
        get() = if (timeframeOpenPriceMicros > 0L) {
            (currentPriceMicros - timeframeOpenPriceMicros).toDouble() /
                timeframeOpenPriceMicros.toDouble() * 100.0
        } else 0.0

    val imbalance: Double
        get() {
            val total = buyNotionalMicros + sellNotionalMicros
            return if (total > 0L) {
                (buyNotionalMicros - sellNotionalMicros).toDouble() / total.toDouble()
            } else 0.0
        }
}
