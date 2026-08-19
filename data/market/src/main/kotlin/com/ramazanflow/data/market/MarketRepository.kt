package com.ramazanflow.data.market

import com.ramazanflow.core.common.TradeDeduplicator
import com.ramazanflow.core.common.TradeValidator
import com.ramazanflow.core.model.FlowAggregateRecord
import com.ramazanflow.core.model.PipelineHealth
import com.ramazanflow.core.model.TerminalUiState
import com.ramazanflow.core.network.ExchangeAdapter
import com.ramazanflow.domain.analytics.AnalyticsActor
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MarketRepository(
    private val adapters: List<ExchangeAdapter>,
    private val analytics: AnalyticsActor,
    private val aggregateSink: suspend (FlowAggregateRecord) -> Unit,
    private val appScope: CoroutineScope,
) {
    private val lifecycleMutex = Mutex()
    private val input = Channel<com.ramazanflow.core.model.NormalizedTrade>(20_000, BufferOverflow.SUSPEND)
    private val accepted = AtomicLong()
    private val dropped = AtomicLong()
    private val validationRejects = AtomicLong()
    private val duplicateRejects = AtomicLong()
    private val _health = MutableStateFlow(PipelineHealth())
    private val _running = MutableStateFlow(false)
    private val _uiState = MutableStateFlow(TerminalUiState())
    private var ingestionJob: Job? = null

    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    init {
        analytics.start(appScope)
        val sourceFlow = combine(adapters.map { it.status }) { values -> values.toList() }
        appScope.launch {
            combine(analytics.snapshot, sourceFlow, _health, _running) { market, sources, health, running ->
                TerminalUiState(
                    market = market,
                    sources = sources,
                    health = health,
                    running = running,
                    freshness = DataFreshnessEvaluator.evaluate(sources, running),
                )
            }.collect(_uiState)
        }
        appScope.launch(Dispatchers.IO) {
            analytics.aggregates.collect { aggregate ->
                try { aggregateSink(aggregate) } catch (_: Exception) { /* next aggregate continues */ }
            }
        }
    }

    suspend fun start() = lifecycleMutex.withLock {
        if (ingestionJob?.isActive == true) return@withLock
        while (input.tryReceive().isSuccess) dropped.incrementAndGet()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        adapters.forEach { adapter ->
            adapter.connect()
            scope.launch {
                adapter.trades.collect { trade ->
                    if (input.trySend(trade).isFailure) dropped.incrementAndGet()
                }
            }
        }
        scope.launch { runBatches() }
        scope.launch { monitorHealth() }
        ingestionJob = scope.coroutineContext[Job]
        _running.value = true
    }

    suspend fun stop() = lifecycleMutex.withLock {
        adapters.forEach(ExchangeAdapter::disconnect)
        ingestionJob?.cancel()
        ingestionJob = null
        _running.value = false
    }

    suspend fun setTimeframe(seconds: Int) = analytics.setTimeframe(seconds)

    private suspend fun runBatches() {
        val validator = TradeValidator()
        val deduplicator = TradeDeduplicator()
        while (true) {
            delay(20L)
            val batch = ArrayList<com.ramazanflow.core.model.NormalizedTrade>(500)
            while (batch.size < 500) {
                val trade = input.tryReceive().getOrNull() ?: break
                if (!validator.isValid(trade)) validationRejects.incrementAndGet()
                else if (!deduplicator.isUnique(trade)) duplicateRejects.incrementAndGet()
                else batch.add(trade)
            }
            if (batch.isNotEmpty()) {
                accepted.addAndGet(batch.size.toLong())
                analytics.submit(batch)
            }
        }
    }

    private suspend fun monitorHealth() {
        while (true) {
            delay(1_000L)
            _health.value = PipelineHealth(
                accepted = accepted.get(),
                overflowDrops = dropped.get(),
                validationRejects = validationRejects.get(),
                duplicateRejects = duplicateRejects.get(),
                updatedAt = System.currentTimeMillis(),
            )
        }
    }

    fun destroy() {
        adapters.forEach(ExchangeAdapter::destroy)
        ingestionJob?.cancel()
        appScope.cancel()
    }
}
