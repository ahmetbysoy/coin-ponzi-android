package com.ramazanflow.domain.analytics

import com.ramazanflow.core.common.RingBuffer
import com.ramazanflow.core.model.FlowAggregateRecord
import com.ramazanflow.core.model.MarketUiState
import com.ramazanflow.core.model.NormalizedTrade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class AnalyticsActor {
    private sealed interface Command {
        data class Batch(val trades: List<NormalizedTrade>) : Command
        data class Timeframe(val seconds: Int) : Command
    }

    private val commands = Channel<Command>(capacity = 64, onBufferOverflow = BufferOverflow.SUSPEND)
    private val windows = RollingWindowManager()
    private val tape = RingBuffer<NormalizedTrade>(60)
    private val _snapshot = MutableStateFlow(MarketUiState())
    private val _aggregates = MutableSharedFlow<FlowAggregateRecord>(extraBufferCapacity = 120, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private var actorJob: Job? = null
    private var totalTrades = 0L
    private var timeframeSeconds = 300

    val snapshot: StateFlow<MarketUiState> = _snapshot.asStateFlow()
    val aggregates: SharedFlow<FlowAggregateRecord> = _aggregates.asSharedFlow()

    @Synchronized
    fun start(scope: CoroutineScope) {
        if (actorJob?.isActive == true) return
        actorJob = scope.launch { runActor() }
    }

    suspend fun submit(trades: List<NormalizedTrade>) {
        if (trades.isNotEmpty()) commands.send(Command.Batch(trades))
    }

    suspend fun setTimeframe(seconds: Int) {
        commands.send(Command.Timeframe(seconds.coerceIn(60, 3_600)))
    }

    private suspend fun runActor() {
        var nextSnapshotAt = nowMonotonicMs() + 100L
        while (currentCoroutineContext().isActive) {
            val remaining = (nextSnapshotAt - nowMonotonicMs()).coerceAtLeast(0L)
            when (val command = withTimeoutOrNull(remaining) { commands.receive() }) {
                is Command.Batch -> process(command.trades)
                is Command.Timeframe -> timeframeSeconds = command.seconds
                null -> Unit
            }
            val monotonicNow = nowMonotonicMs()
            if (monotonicNow >= nextSnapshotAt) {
                val wallNow = System.currentTimeMillis()
                windows.advanceClock(wallNow)
                flushAggregates()
                _snapshot.value = windows.buildSnapshot(timeframeSeconds, totalTrades, tape.last(30).reversed(), wallNow)
                nextSnapshotAt = monotonicNow + 100L
            }
        }
    }

    private fun process(trades: List<NormalizedTrade>) {
        trades.forEach { trade ->
            windows.addTrade(trade)
            totalTrades++
            if (trade.quoteMicros >= 50_000L * 1_000_000L) tape.add(trade)
        }
        flushAggregates()
    }

    private fun flushAggregates() {
        windows.drainPendingPersistence().forEach(_aggregates::tryEmit)
    }

    private fun nowMonotonicMs(): Long = System.nanoTime() / 1_000_000L
}
