package com.ramazanflow.feature.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramazanflow.core.model.ConnectionState
import com.ramazanflow.core.model.ConnectionStatus
import com.ramazanflow.core.model.DataFreshness
import com.ramazanflow.core.model.InterfaceDensity
import com.ramazanflow.core.model.MotionPreference
import com.ramazanflow.core.model.NormalizedTrade
import com.ramazanflow.core.model.SummaryBucket
import com.ramazanflow.core.model.TerminalUiState
import com.ramazanflow.core.model.UiPreferences
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private enum class TerminalDestination(val label: String, val glyph: String) {
    OVERVIEW("Terminal", "◈"),
    FLOW("Flow", "▥"),
    TAPE("Tape", "≡"),
    SOURCES("Sources", "●"),
    MORE("More", "⚙"),
}

@Composable
fun TerminalRoute(viewModel: TerminalViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RamazanFlowTheme {
        MeaningfulHapticFeedback(state)
        TerminalScreen(
            state = state,
            onToggle = viewModel::toggle,
            onTimeframe = viewModel::setTimeframe,
            onHaptics = viewModel::setHaptics,
            onMotion = viewModel::setMotion,
            onDensity = viewModel::setDensity,
            onSignificantOnly = viewModel::setSignificantUpdatesOnly,
            onResetPreferences = viewModel::resetPreferences,
        )
    }
}

@Composable
private fun TerminalScreen(
    state: TerminalUiState,
    onToggle: () -> Unit,
    onTimeframe: (Int) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onMotion: (MotionPreference) -> Unit,
    onDensity: (InterfaceDensity) -> Unit,
    onSignificantOnly: (Boolean) -> Unit,
    onResetPreferences: () -> Unit,
) {
    var destinationIndex by rememberSaveable { mutableIntStateOf(0) }
    val destination = TerminalDestination.entries[destinationIndex]
    val reducedMotion = state.preferences.motion == MotionPreference.REDUCED

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = TerminalBackground,
        bottomBar = {
            BottomToolbar(
                selectedIndex = destinationIndex,
                onSelected = { destinationIndex = it },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(TerminalBackground),
        ) {
            Header(state, onToggle)
            FreshnessBanner(state.freshness)
            Box(Modifier.weight(1f)) {
                when (destination) {
                    TerminalDestination.OVERVIEW -> OverviewPage(state, onTimeframe, reducedMotion)
                    TerminalDestination.FLOW -> FlowPage(state, onTimeframe, reducedMotion)
                    TerminalDestination.TAPE -> TapePage(state.market.tape)
                    TerminalDestination.SOURCES -> SourcesPage(state)
                    TerminalDestination.MORE -> SettingsPage(
                        preferences = state.preferences,
                        onHaptics = onHaptics,
                        onMotion = onMotion,
                        onDensity = onDensity,
                        onSignificantOnly = onSignificantOnly,
                        onReset = onResetPreferences,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomToolbar(selectedIndex: Int, onSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = TerminalPanel,
        tonalElevation = 0.dp,
        modifier = Modifier.border(1.dp, TerminalLine),
    ) {
        TerminalDestination.entries.forEachIndexed { index, destination ->
            val selected = index == selectedIndex
            NavigationBarItem(
                selected = selected,
                onClick = { onSelected(index) },
                icon = {
                    Text(
                        text = destination.glyph,
                        fontSize = 17.sp,
                        color = if (selected) TerminalViolet else TerminalMuted,
                    )
                },
                label = {
                    Text(
                        text = destination.label,
                        fontSize = 9.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = TerminalViolet,
                    selectedTextColor = TerminalText,
                    indicatorColor = TerminalViolet.copy(alpha = .14f),
                    unselectedIconColor = TerminalMuted,
                    unselectedTextColor = TerminalMuted,
                ),
            )
        }
    }
}

@Composable
private fun MeaningfulHapticFeedback(state: TerminalUiState) {
    val haptic = LocalHapticFeedback.current
    val latest = state.market.tape.firstOrNull()
    val latestKey = latest?.let { "${it.source}:${it.id}" }
    var previousKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(latestKey) {
        val previous = previousKey
        previousKey = latestKey
        if (previous == null || latest == null || !state.preferences.hapticsEnabled) return@LaunchedEffect
        val thresholdUsd = if (state.preferences.significantUpdatesOnly) {
            state.preferences.whaleThresholdUsd
        } else {
            50_000L
        }
        if (latest.quoteMicros >= thresholdUsd * 1_000_000L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

@Composable
private fun FreshnessBanner(freshness: DataFreshness) {
    if (freshness == DataFreshness.LIVE) return
    val (message, color) = when (freshness) {
        DataFreshness.CONNECTING -> "Piyasa akışına bağlanılıyor" to TerminalViolet
        DataFreshness.DELAYED -> "Piyasa verisi gecikmeli" to Color(0xFFF1C982)
        DataFreshness.STALE -> "Piyasa verisi güncel değil" to TerminalSell
        DataFreshness.OFFLINE -> "Canlı veri akışı durduruldu" to TerminalMuted
        DataFreshness.UNKNOWN -> "Piyasa verisi bekleniyor" to TerminalMuted
        DataFreshness.LIVE -> return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = .12f))
            .semantics {
                liveRegion = if (freshness == DataFreshness.STALE) LiveRegionMode.Assertive else LiveRegionMode.Polite
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(7.dp).height(7.dp).background(color, RoundedCornerShape(50)))
        Spacer(Modifier.width(9.dp))
        Text(message, color = color, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SettingsPage(
    preferences: UiPreferences,
    onHaptics: (Boolean) -> Unit,
    onMotion: (MotionPreference) -> Unit,
    onDensity: (InterfaceDensity) -> Unit,
    onSignificantOnly: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize().background(TerminalPanel)) {
        item { SectionTitle("TERMINAL PREFERENCES", "Interface & feedback") }
        item {
            SettingSwitch(
                title = "Haptic feedback",
                description = "Yalnız anlamlı büyük işlemlerde titreşim üretir.",
                checked = preferences.hapticsEnabled,
                onChecked = onHaptics,
            )
        }
        item {
            SettingSwitch(
                title = "Significant updates only",
                description = "Feedback sıklığını whale eşiğiyle sınırlar.",
                checked = preferences.significantUpdatesOnly,
                onChecked = onSignificantOnly,
            )
        }
        item {
            ChoiceSetting(
                title = "Motion",
                description = "Reduced seçeneği Canvas interpolasyonunu kapatır.",
                values = MotionPreference.entries,
                selected = preferences.motion,
                label = { it.name.lowercase().replaceFirstChar { character -> character.uppercase() } },
                onSelected = onMotion,
            )
        }
        item {
            ChoiceSetting(
                title = "Interface density",
                description = "Canlı veri ekranındaki bilgi yoğunluğu tercihi.",
                values = InterfaceDensity.entries,
                selected = preferences.density,
                label = { it.name.lowercase().replaceFirstChar { character -> character.uppercase() } },
                onSelected = onDensity,
            )
        }
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Whale threshold", color = TerminalMuted, fontSize = 9.sp)
                Text(formatUsd(preferences.whaleThresholdUsd * 1_000_000L), fontFamily = FontFamily.Monospace, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("DataStore içinde kalıcı olarak saklanır.", color = TerminalMuted, fontSize = 9.sp)
            }
        }
        item {
            TextButton(onClick = onReset, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                Text("RESET PREFERENCES", color = TerminalSell, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(description, color = TerminalMuted, fontSize = 9.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
    HorizontalDivider(color = TerminalLine)
}

@Composable
private fun <T> ChoiceSetting(
    title: String,
    description: String,
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(description, color = TerminalMuted, fontSize = 9.sp)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            values.forEach { value ->
                TextButton(
                    onClick = { onSelected(value) },
                    modifier = Modifier
                        .background(
                            if (value == selected) TerminalViolet.copy(alpha = .14f) else TerminalBackground,
                            RoundedCornerShape(4.dp),
                        )
                        .weight(1f),
                ) {
                    Text(label(value), color = if (value == selected) TerminalViolet else TerminalMuted, fontSize = 9.sp)
                }
            }
        }
    }
    HorizontalDivider(color = TerminalLine)
}

@Composable
private fun OverviewPage(state: TerminalUiState, onTimeframe: (Int) -> Unit, reducedMotion: Boolean) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { PriceHero(state) }
        item { Metrics(state) }
        item { ProfileHeader(state, onTimeframe, title = "Market pulse") }
        item { MicroSizeProfileCanvas(state.market.microSizeProfile, Modifier.height(300.dp), reducedMotion) }
        item { SourceStrip(state.sources) }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun FlowPage(state: TerminalUiState, onTimeframe: (Int) -> Unit, reducedMotion: Boolean) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ProfileHeader(state, onTimeframe, title = "Aggressive order flow")
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = TerminalPanel,
            contentColor = TerminalViolet,
            divider = { HorizontalDivider(color = TerminalLine) },
        ) {
            listOf("MICRO 60", "SIZE TIERS").forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            label,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (selectedTab == index) TerminalText else TerminalMuted,
                        )
                    },
                )
            }
        }
        when (selectedTab) {
            0 -> LazyColumn(Modifier.fillMaxSize()) {
                item { FlowLegend() }
                item { MicroSizeProfileCanvas(state.market.microSizeProfile, reducedMotion = reducedMotion) }
                item { FlowFooter(state) }
            }
            else -> SummaryTierList(state.market.summaryProfile)
        }
    }
}

@Composable
private fun TapePage(trades: List<NormalizedTrade>) {
    LazyColumn(Modifier.fillMaxSize().background(TerminalPanel)) {
        item { SectionTitle("FILTERED TIME & SALES", "Large print tape") }
        if (trades.isEmpty()) {
            item {
                Text(
                    "\$50K üzeri gerçek işlem bekleniyor.",
                    color = TerminalMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
        items(trades.size) { index -> TradeRow(trades[index]) }
        item { Spacer(Modifier.height(18.dp)) }
    }
}

@Composable
private fun SourcesPage(state: TerminalUiState) {
    LazyColumn(Modifier.fillMaxSize().background(TerminalPanel)) {
        item { SectionTitle("VENUE ROUTER", "Exchange health") }
        items(state.sources.size) { index -> SourceRow(state.sources[index]) }
        item {
            Column(Modifier.fillMaxWidth().padding(16.dp).background(TerminalBackground).padding(14.dp)) {
                Text("PIPELINE HEALTH", color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(10.dp))
                HealthLine("Accepted", state.health.accepted.toString(), TerminalBuy)
                HealthLine("Overflow drops", state.health.overflowDrops.toString(), if (state.health.overflowDrops == 0L) TerminalBuy else TerminalSell)
                HealthLine("Validation rejects", state.health.validationRejects.toString(), TerminalMuted)
                HealthLine("Duplicates", state.health.duplicateRejects.toString(), TerminalMuted)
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
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.running) TerminalBuy.copy(alpha = .16f) else TerminalViolet,
                contentColor = if (state.running) TerminalBuy else TerminalBackground,
            ),
            shape = RoundedCornerShape(4.dp),
        ) {
            Text(if (state.running) "PAUSE" else "START", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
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
private fun ProfileHeader(state: TerminalUiState, onTimeframe: (Int) -> Unit, title: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).background(TerminalPanel).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("LOG SIZE DISTRIBUTION", color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        listOf(60 to "1M", 300 to "5M", 900 to "15M", 3600 to "1H").forEach { (seconds, label) ->
            TextButton(onClick = { onTimeframe(seconds) }) {
                Text(label, color = if (state.market.timeframeSeconds == seconds) TerminalViolet else TerminalMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun FlowLegend() {
    Row(Modifier.fillMaxWidth().background(TerminalPanel).padding(horizontal = 18.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("BUY", color = TerminalBuy, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text("USD SIZE", color = TerminalMuted, fontSize = 9.sp)
        Text("SELL", color = TerminalSell, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FlowFooter(state: TerminalUiState) {
    Row(Modifier.fillMaxWidth().background(TerminalPanel).padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("VWAP ${formatPrice(state.market.vwapMicros)}", color = TerminalMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        Text("${state.market.totalTrades} PRINTS", color = TerminalMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun SummaryTierList(buckets: List<SummaryBucket>) {
    LazyColumn(Modifier.fillMaxSize().background(TerminalPanel)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("TIER", color = TerminalMuted, fontSize = 8.sp, modifier = Modifier.weight(1.2f))
                Text("BUY", color = TerminalBuy, fontSize = 8.sp, modifier = Modifier.weight(1f))
                Text("SELL", color = TerminalSell, fontSize = 8.sp, modifier = Modifier.weight(1f))
                Text("DELTA", color = TerminalMuted, fontSize = 8.sp, modifier = Modifier.weight(1f))
            }
        }
        items(buckets.size) { index ->
            val bucket = buckets[index]
            val delta = bucket.buyNotionalMicros - bucket.sellNotionalMicros
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(bucket.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1.2f))
                Text(formatUsd(bucket.buyNotionalMicros), color = TerminalBuy, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text(formatUsd(bucket.sellNotionalMicros), color = TerminalSell, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                Text(formatSignedUsd(delta), color = if (delta >= 0) TerminalBuy else TerminalSell, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            }
            HorizontalDivider(color = TerminalLine)
        }
    }
}

@Composable
private fun SourceStrip(sources: List<ConnectionStatus>) {
    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sources.forEach { source ->
            Row(Modifier.weight(1f).background(TerminalPanel).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(7.dp).height(7.dp).background(if (source.state == ConnectionState.CONNECTED) TerminalBuy else TerminalMuted, RoundedCornerShape(50)))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(source.exchange.displayName, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Text(source.state.name, color = TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(eyebrow: String, title: String) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(eyebrow, color = TerminalMuted, fontSize = 8.sp, letterSpacing = 1.sp)
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun SourceRow(source: ConnectionStatus) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(8.dp).height(8.dp).background(if (source.state == ConnectionState.CONNECTED) TerminalBuy else if (source.state == ConnectionState.FAILED) TerminalSell else TerminalMuted, RoundedCornerShape(50)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(source.exchange.displayName, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("${source.accepted} accepted · ${source.rawMessageDrops} dropped · ${source.parseErrors} parse errors", color = TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
        }
        Text(source.state.name, color = if (source.state == ConnectionState.CONNECTED) TerminalBuy else TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
    }
    HorizontalDivider(color = TerminalLine)
}

@Composable
private fun TradeRow(trade: NormalizedTrade) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1.2f)) {
            Text(trade.source.displayName, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            Text("${trade.latencyMs}ms", color = TerminalMuted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
        }
        Text(formatPrice(trade.priceMicros), fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1.2f))
        Text(formatUsd(trade.quoteMicros), fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1f))
        Text(trade.side.name, color = if (trade.side.name == "BUY") TerminalBuy else TerminalSell, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
    HorizontalDivider(color = TerminalLine)
}

@Composable
private fun HealthLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, color = TerminalMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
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

private fun formatSignedUsd(micros: Long): String = (if (micros >= 0) "+" else "−") + formatUsd(abs(micros))
