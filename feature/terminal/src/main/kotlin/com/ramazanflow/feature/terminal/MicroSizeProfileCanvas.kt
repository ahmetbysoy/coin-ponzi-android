package com.ramazanflow.feature.terminal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ramazanflow.core.model.MicroSizeProfile
import kotlin.math.abs
import kotlin.math.pow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive

@Composable
fun MicroSizeProfileCanvas(
    profile: MicroSizeProfile,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    require(profile.buckets.size == 60) { "Micro profile must contain exactly 60 buckets" }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val target by rememberUpdatedState(profile)
    val buy = remember { FloatArray(60) }
    val sell = remember { FloatArray(60) }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(lifecycle, reducedMotion) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (reducedMotion) {
                snapshotFlow { target.revision }.collect { revision ->
                    val current = target
                    val denominator = current.maxVolumeMicros.coerceAtLeast(1L).toFloat()
                    for (index in 0 until 60) {
                        buy[index] = current.buckets[index].buyNotionalMicros / denominator
                        sell[index] = current.buckets[index].sellNotionalMicros / denominator
                    }
                    frameTick = revision
                }
            } else {
                while (isActive) {
                    withFrameMillis { frame ->
                        val current = target
                        val denominator = current.maxVolumeMicros.coerceAtLeast(1L).toFloat()
                        var dirty = false
                        for (index in 0 until 60) {
                            val targetBuy = current.buckets[index].buyNotionalMicros / denominator
                            val targetSell = current.buckets[index].sellNotionalMicros / denominator
                            val buyDiff = targetBuy - buy[index]
                            val sellDiff = targetSell - sell[index]
                            if (abs(buyDiff) > .001f) { buy[index] += buyDiff * .14f; dirty = true } else buy[index] = targetBuy
                            if (abs(sellDiff) > .001f) { sell[index] += sellDiff * .14f; dirty = true } else sell[index] = targetSell
                        }
                        if (dirty) frameTick = frame
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = "Alış ve satış taraflarını gösteren 60 kovalı logaritmik işlem büyüklüğü profili" }
            .fillMaxWidth()
            .height(390.dp)
            .background(TerminalPanel),
    ) {
        @Suppress("UNUSED_EXPRESSION") frameTick
        val labelWidth = size.width * .19f
        val center = size.width * .5f
        val sideWidth = size.width * .5f - labelWidth - 8.dp.toPx()
        val rowHeight = size.height / 60f
        drawLine(TerminalLine, Offset(center, 0f), Offset(center, size.height), 1f)
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.rgb(123, 132, 152)
            textSize = 9.dp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
        for (screenIndex in 0 until 60) {
            val index = 59 - screenIndex
            val y = screenIndex * rowHeight
            val buyWidth = buy[index].coerceIn(0f, 1f).pow(.5f) * sideWidth
            val sellWidth = sell[index].coerceIn(0f, 1f).pow(.5f) * sideWidth
            if (buyWidth > .5f) drawRect(TerminalBuy.copy(alpha = .32f + buy[index] * .68f), Offset(center - labelWidth - buyWidth, y + .5f), Size(buyWidth, (rowHeight - 1f).coerceAtLeast(1f)))
            if (sellWidth > .5f) drawRect(TerminalSell.copy(alpha = .32f + sell[index] * .68f), Offset(center + labelWidth, y + .5f), Size(sellWidth, (rowHeight - 1f).coerceAtLeast(1f)))
            if (screenIndex % 10 == 0) {
                val logUsd = profile.minLogUsd + (index + .5) / 60.0 * (profile.maxLogUsd - profile.minLogUsd)
                val value = 10.0.pow(logUsd)
                val label = when {
                    value >= 1_000_000 -> "${(value / 1_000_000).toInt()}M"
                    value >= 1_000 -> "${(value / 1_000).toInt()}K"
                    else -> value.toInt().toString()
                }
                drawContext.canvas.nativeCanvas.drawText(label, center, y + rowHeight, paint)
            }
        }
    }
}
