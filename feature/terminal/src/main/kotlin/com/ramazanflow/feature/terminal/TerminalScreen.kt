package com.ramazanflow.feature.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramazanflow.core.model.ConnectionState
import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.TerminalUiState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun TerminalRoute(viewModel: TerminalViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RamazanFlowTheme {
        TerminalScreen(state, viewModel::toggle, viewModel::setTimeframe)
    }
}

@Composable
private fun TerminalScreen(
    state: TerminalUiState,
    onToggle: () -> Unit,
    onTimeframe: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(TerminalBackground)) {
        val tablet = maxWidth >= 840.dp
        Column(Modifier.fillMaxSize()) {
            Header(state, onToggle)
            if (tablet) {
                Row(Modifier.fillMaxSize()) {
                    Sources(state.sources, Modifier.width(220.dp).fillMaxSize())
                    LazyColumn(Modifier.weight(1f)) {
                        item { PriceHero(state) }
                        item { Metrics(state) }
                        item { ProfileHeader(state, onTimeframe) }
                        item { MicroSizeProfileCanvas(state.market.microSizeProfile) }
                        item { Tape(state.market.tape) }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    item { PriceHero(state) }
                    item { Metrics(state) }
                    item { ProfileHeader(state, onTimeframe) }
                    item { MicroSizeProfileCanvas(state.market.microSizeProfile) }
                    item { Sources(state.sources, Modifier.fillMaxWidth()) }
                    item { Tape(state.market.tape) }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Header(state: TerminalUiState, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).background(TerminalPanel).border(1.dp, TerminalLine).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(32.dp).background(TerminalViolet))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("RAMAZAN FLOW", fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 1.2.sp)
            Text("LIVE MARKET MICROSTRUCTURE", color = TerminalMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
        val live = state.sources.count { it.state == ConnectionState.CONNECTED }
        Text("$live/${state.sources.size}", color = if (live > 0) TerminalBuy else TerminalMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = onToggle,
            colors = ButtonDefaults.buttonColors(containerColor = if (state.running) TerminalBuy.copy(alpha = .16f) else TerminalViolet, contentColor = if (state.running) TerminalBuy else TerminalBackground),
            shape = RoundedCornerShape(4.dp),
        ) { Text(if (state.running) "PAUSE" else "START", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PriceHero(state: TerminalUiState) {
    val market = state.market
    val change = market.priceChangePercent
    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text("BTC / USDT · CONSOLIDATED SPOT", color = TerminalMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text(formatPrice(market.currentPriceMicros), fontSize = 32.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        }
        Text(
            if (market.currentPriceMicros == 0L) "WAITING" else "%+.2f%%".format(Locale.US, change),
            color = if (change >= 0) TerminalBuy else TerminalSell,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun Metrics(state: TerminalUiState) {
    val market = state.market
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        Metric("NOTIONAL", formatUsd(market.buyNotionalMicros + market.sellNotionalMicros), Modifier.weight(1f))
        Metric("FLOW DELTA", "%+.1f%%".format(Locale.US, market.imbalance * 100), Modifier.weight(1f), if (market.imbalance >= 0) TerminalBuy else TerminalSell)
        Metric("VELOCITY", "${market.tradesPerSecond.toInt()}/s", Modifier.weight(1f))
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier, color: Color = TerminalText) {
    Column(modifier.background(TerminalPanel).padding(12.dp)) {
        Text(label, color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun ProfileHeader(state: TerminalUiState, onTimeframe: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).background(TerminalPanel)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("LOG SIZE DISTRIBUTION · 60 BUCKETS", color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
                Text("Aggressive order flow", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            listOf(60 to "1M", 300 to "5M", 900 to "15M", 3600 to "1H").forEach { (seconds, label) ->
                TextButton(onClick = { onTimeframe(seconds) }) {
                    Text(label, color = if (state.market.timeframeSeconds == seconds) TerminalViolet else TerminalMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("BUY", color = TerminalBuy, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text("USD SIZE", color = TerminalMuted, fontSize = 9.sp)
            Text("SELL", color = TerminalSell, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Sources(sources: List<ConnectionStatus>, modifier: Modifier) {
    Column(modifier.background(TerminalPanel).padding(14.dp)) {
        Text("VENUE ROUTER", color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
        Text("Data sources", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        sources.forEach { source ->
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(7.dp).height(7.dp).background(if (source.state == ConnectionState.CONNECTED) TerminalBuy else if (source.state == ConnectionState.FAILED) TerminalSell else TerminalMuted, RoundedCornerShape(50)))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(source.exchange.displayName, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text("${source.accepted} events", color = TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                }
                Text(source.state.name, color = TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
            }
            HorizontalDivider(color = TerminalLine)
        }
    }
}

@Composable
private fun Tape(trades: List<NormalizedTrade>) {
    Column(Modifier.fillMaxWidth().background(TerminalPanel).padding(14.dp)) {
        Text("FILTERED TIME & SALES", color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
        Text("Large print tape", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (trades.isEmpty()) {
            Text("\$50K üzeri gerçek işlem bekleniyor.", color = TerminalMuted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 24.dp))
        }
        trades.take(12).forEach { trade ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Text(trade.source.displayName.substringBefore(' '), color = TerminalMuted, fontSize = 9.sp, modifier = Modifier.weight(1f))
                Text(formatPrice(trade.priceMicros), fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.weight(1.3f))
                Text(formatUsd(trade.quoteMicros), fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.weight(1f))
                Text(trade.side.name, color = if (trade.side.name == "BUY") TerminalBuy else TerminalSell, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatPrice(micros: Long): String = if (micros == 0L) "—" else NumberFormat.getCurrencyInstance(Locale.US).format(micros / 1_000_000.0)
private fun formatUsd(micros: Long): String {
    val value = abs(micros / 1_000_000.0)
    return when {
        value >= 1_000_000_000 -> "\$${"%.1f".format(Locale.US, value / 1_000_000_000)}B"
        value >= 1_000_000 -> "\$${"%.1f".format(Locale.US, value / 1_000_000)}M"
        value >= 1_000 -> "\$${"%.1f".format(Locale.US, value / 1_000)}K"
        else -> "\$${value.toInt()}"
    }
}
