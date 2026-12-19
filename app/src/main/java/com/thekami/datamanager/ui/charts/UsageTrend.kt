package com.thekami.datamanager.ui.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.thekami.datamanager.R
import com.thekami.datamanager.ui.formatUsage
import kotlin.math.roundToInt

internal data class UsagePoint(val date: String, val bytes: Long?)

/** Gaps break the curve. The precise values are also available in the accompanying day list. */
@Composable
internal fun UsageTrend(points: List<UsagePoint>, networkName: String) {
    if (points.isEmpty()) return
    var selected by remember(points) { mutableIntStateOf(points.indexOfLast { it.bytes != null }.coerceAtLeast(0)) }
    val opacity = remember(points) { Animatable(0.75f) }
    LaunchedEffect(opacity) { opacity.animateTo(1f, tween(180)) }
    val peak = points.mapNotNull { it.bytes }.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(networkName, style = MaterialTheme.typography.labelLarge)
            Text(formatUsage(points[selected].bytes), style = MaterialTheme.typography.headlineMedium)
            Text(points[selected].date, style = MaterialTheme.typography.bodySmall)
            Canvas(Modifier.fillMaxWidth().height(144.dp).graphicsLayer { alpha = opacity.value }.pointerInput(points, rtl) {
                detectTapGestures { position ->
                    val inset = 8.dp.toPx()
                    val x = if (rtl) size.width - position.x else position.x
                    selected = (((x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)) *
                        points.lastIndex).roundToInt().coerceIn(points.indices)
                }
            }) {
                val inset = 8.dp.toPx()
                val floor = size.height - inset
                val step = (size.width - 2 * inset).coerceAtLeast(1f) / points.lastIndex.coerceAtLeast(1)
                for (row in 0..3) {
                    val y = inset + (floor - inset) * row / 3f
                    drawLine(grid, Offset(inset, y), Offset(size.width - inset, y))
                }
                fun x(index: Int): Float {
                    val position = inset + index * step
                    return if (rtl) size.width - position else position
                }
                val positions = points.mapIndexed { index, p ->
                    p.bytes?.let { Offset(x(index), floor - ((it.toDouble() / peak) * (floor - inset)).toFloat()) }
                }
                var index = 0
                while (index < positions.size) {
                    val first = positions[index++] ?: continue
                    val curve = Path().apply { moveTo(first.x, first.y) }
                    var previous = first
                    while (index < positions.size) {
                        val next = positions[index] ?: break
                        val middle = (previous.x + next.x) / 2f
                        curve.cubicTo(middle, previous.y, middle, next.y, next.x, next.y)
                        previous = next
                        index++
                    }
                    if (previous == first) drawCircle(line, 3.dp.toPx(), first) else {
                        val area = Path().apply {
                            addPath(curve)
                            lineTo(previous.x, floor)
                            lineTo(first.x, floor)
                            close()
                        }
                        drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.24f), line.copy(alpha = 0.02f))))
                        drawPath(curve, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                drawLine(line.copy(alpha = 0.45f), Offset(x(selected), inset), Offset(x(selected), floor))
                positions[selected]?.let { point ->
                    drawCircle(surface, 6.dp.toPx(), point)
                    drawCircle(line, 4.dp.toPx(), point)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().date, style = MaterialTheme.typography.labelSmall)
                if (points.size > 1) Text(points.last().date, style = MaterialTheme.typography.labelSmall)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { selected-- }, enabled = selected > 0) {
                    Icon(painterResource(R.drawable.ic_arrow_back), null, Modifier.padding(end = 6.dp))
                    Text(stringResource(R.string.chart_previous_day))
                }
                TextButton(onClick = { selected++ }, enabled = selected < points.lastIndex) {
                    Text(stringResource(R.string.chart_next_day))
                    Icon(painterResource(R.drawable.ic_arrow_back), null, Modifier.padding(start = 6.dp).rotate(180f))
                }
            }
        }
    }
}
