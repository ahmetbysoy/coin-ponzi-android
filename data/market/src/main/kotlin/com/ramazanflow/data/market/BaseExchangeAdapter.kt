package com.ramazanflow.data.market

import com.ramazanflow.core.model.ConnectionState
import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.ExchangeId
import com.ramazanflow.core.model.MarketSymbol
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.network.ExchangeAdapter
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

abstract class BaseExchangeAdapter(
    final override val id: ExchangeId,
    private val client: OkHttpClient,
) : ExchangeAdapter {
    private sealed interface Control {
        data object Connect : Control
        data object Disconnect : Control
        data class Switch(val symbol: MarketSymbol) : Control
        data class Opened(val generation: Long, val socket: WebSocket) : Control
        data class Failed(val generation: Long, val error: Throwable) : Control
        data class Closed(val generation: Long) : Control
        data class Stale(val generation: Long) : Control
    }
    private data class RawMessage(val generation: Long, val text: String, val receivedAt: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val controls = Channel<Control>(Channel.UNLIMITED)
    private val rawDrops = AtomicLong()
    private val rawMessages = Channel<RawMessage>(
        capacity = 2_048,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
        onUndeliveredElement = { rawDrops.incrementAndGet() },
    )
    private val tradeOutput = Channel<NormalizedTrade>(
        capacity = 5_000,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val _status = MutableStateFlow(ConnectionStatus(id))
    final override val status: StateFlow<ConnectionStatus> = _status.asStateFlow()
    final override val trades: Flow<NormalizedTrade> = tradeOutput.receiveAsFlow()

    private var desiredConnected = false
    private var currentSymbol = MarketSymbol.BTC_USDT
    private var generation = 0L
    private var socket: WebSocket? = null
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var staleJob: Job? = null
    private var accepted = 0L
    private var parseErrors = 0L
    private var lastMessageAt = 0L
    private var lastStatusAt = 0L

    init { scope.launch { runActor() } }

    protected abstract fun socketUrl(symbol: MarketSymbol): String
    protected abstract fun parse(text: String, symbol: MarketSymbol, receivedAt: Long): List<NormalizedTrade>
    protected open fun onSocketOpened(socket: WebSocket, symbol: MarketSymbol) = Unit

    final override fun connect() { controls.trySend(Control.Connect) }
    final override fun disconnect() { controls.trySend(Control.Disconnect) }
    final override fun switchSymbol(symbol: MarketSymbol) { controls.trySend(Control.Switch(symbol)) }

    private suspend fun runActor() {
        while (currentCoroutineContext().isActive) {
            select<Unit> {
                controls.onReceive { command -> handleControl(command) }
                rawMessages.onReceive { message -> handleRaw(message) }
            }
        }
    }

    private fun handleControl(command: Control) {
        when (command) {
            Control.Connect -> { desiredConnected = true; openSocket() }
            Control.Disconnect -> closeDesired()
            is Control.Switch -> {
                currentSymbol = command.symbol
                if (desiredConnected) openSocket()
            }
            is Control.Opened -> if (command.generation == generation && desiredConnected) {
                socket = command.socket
                reconnectAttempt = 0
                lastMessageAt = System.currentTimeMillis()
                _status.value = snapshot(ConnectionState.CONNECTED, lastConnected = lastMessageAt)
                onSocketOpened(command.socket, currentSymbol)
                startStaleWatch(command.generation)
            } else command.socket.cancel()
            is Control.Failed -> if (command.generation == generation && desiredConnected) {
                scheduleReconnect(command.error.message)
            }
            is Control.Closed -> if (command.generation == generation && desiredConnected) scheduleReconnect("Socket closed")
            is Control.Stale -> if (command.generation == generation && desiredConnected) {
                socket?.cancel()
                scheduleReconnect("Stale stream")
            }
        }
    }

    private fun handleRaw(message: RawMessage) {
        if (message.generation != generation || !desiredConnected) return
        lastMessageAt = message.receivedAt
        try {
            val trades = parse(message.text, currentSymbol, message.receivedAt)
            trades.forEach { trade ->
                accepted++
                tradeOutput.trySend(trade)
            }
        } catch (_: Exception) {
            parseErrors++
        }
        if (message.receivedAt - lastStatusAt >= 1_000L) {
            lastStatusAt = message.receivedAt
            _status.value = snapshot(ConnectionState.CONNECTED)
        }
    }

    private fun openSocket() {
        if (!desiredConnected) return
        reconnectJob?.cancel()
        staleJob?.cancel()
        socket?.cancel()
        val expectedGeneration = ++generation
        _status.value = snapshot(if (reconnectAttempt == 0) ConnectionState.CONNECTING else ConnectionState.RECONNECTING)
        val request = Request.Builder().url(socketUrl(currentSymbol)).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                controls.trySend(Control.Opened(expectedGeneration, webSocket))
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                rawMessages.trySend(RawMessage(expectedGeneration, text, System.currentTimeMillis()))
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                controls.trySend(Control.Failed(expectedGeneration, t))
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                controls.trySend(Control.Closed(expectedGeneration))
            }
        })
    }

    private fun scheduleReconnect(reason: String?) {
        if (reconnectJob?.isActive == true || !desiredConnected) return
        reconnectAttempt++
        _status.value = snapshot(ConnectionState.RECONNECTING, error = reason)
        reconnectJob = scope.launch {
            val wait = minOf(30_000L, 1_000L shl minOf(reconnectAttempt, 5)) + Random.nextLong(500L)
            delay(wait)
            controls.send(Control.Connect)
        }
    }

    private fun startStaleWatch(expectedGeneration: Long) {
        staleJob?.cancel()
        staleJob = scope.launch {
            while (isActive) {
                delay(5_000L)
                if (System.currentTimeMillis() - lastMessageAt > 20_000L) {
                    controls.send(Control.Stale(expectedGeneration))
                    break
                }
            }
        }
    }

    private fun closeDesired() {
        desiredConnected = false
        reconnectJob?.cancel(); reconnectJob = null
        staleJob?.cancel(); staleJob = null
        generation++
        socket?.close(1_000, "Client stop")
        socket = null
        _status.value = snapshot(ConnectionState.DISCONNECTED)
    }

    private fun snapshot(state: ConnectionState, lastConnected: Long? = _status.value.lastConnectedAt, error: String? = null) =
        ConnectionStatus(
            exchange = id,
            state = state,
            lastConnectedAt = lastConnected,
            lastTradeAt = lastMessageAt.takeIf { it > 0L },
            reconnectAttempt = reconnectAttempt,
            accepted = accepted,
            rawMessageDrops = rawDrops.get(),
            parseErrors = parseErrors,
            error = error,
        )

    final override fun destroy() {
        desiredConnected = false
        socket?.cancel()
        scope.coroutineContext[Job]?.cancel()
        controls.close(); rawMessages.close(); tradeOutput.close()
    }
}
