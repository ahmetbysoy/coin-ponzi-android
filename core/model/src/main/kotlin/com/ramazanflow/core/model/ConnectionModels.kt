package com.ramazanflow.core.model

enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, FAILED }
enum class DataFreshness { LIVE, DELAYED, STALE, CONNECTING, OFFLINE, UNKNOWN }
enum class MotionPreference { SYSTEM, FULL, REDUCED }
enum class InterfaceDensity { COMFORTABLE, COMPACT }

data class UiPreferences(
    val motion: MotionPreference = MotionPreference.SYSTEM,
    val density: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    val hapticsEnabled: Boolean = true,
    val significantUpdatesOnly: Boolean = true,
    val whaleThresholdUsd: Long = 500_000L,
    val backgroundMonitoring: Boolean = false,
)

data class ConnectionStatus(
    val exchange: ExchangeId,
    val state: ConnectionState = ConnectionState.DISCONNECTED,
    val lastConnectedAt: Long? = null,
    val lastTradeAt: Long? = null,
    val reconnectAttempt: Int = 0,
    val accepted: Long = 0L,
    val rawMessageDrops: Long = 0L,
    val parseErrors: Long = 0L,
    val error: String? = null,
)

data class PipelineHealth(
    val accepted: Long = 0L,
    val overflowDrops: Long = 0L,
    val validationRejects: Long = 0L,
    val duplicateRejects: Long = 0L,
    val updatedAt: Long = 0L,
)

data class TerminalUiState(
    val market: MarketUiState = MarketUiState(),
    val sources: List<ConnectionStatus> = emptyList(),
    val health: PipelineHealth = PipelineHealth(),
    val running: Boolean = false,
    val freshness: DataFreshness = DataFreshness.UNKNOWN,
    val preferences: UiPreferences = UiPreferences(),
)
