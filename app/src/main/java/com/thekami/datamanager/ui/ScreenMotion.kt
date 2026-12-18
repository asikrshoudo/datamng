package com.thekami.datamanager.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R

internal val LocalFloatingBarClearance = staticCompositionLocalOf { 0.dp }

@Composable
internal fun LoadingSkeleton(rows: Int = 3, chart: Boolean = false) {
    val pulse = rememberInfiniteTransition(label = "skeleton")
    val opacity = pulse.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "opacity")
    val color = MaterialTheme.colorScheme.surfaceVariant
    val loading = stringResource(R.string.loading_measurements)
    Column(Modifier.fillMaxWidth().semantics { contentDescription = loading }
        .graphicsLayer { alpha = opacity.value }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (chart) Box(Modifier.fillMaxWidth().height(140.dp).background(color, RoundedCornerShape(22.dp)))
        repeat(rows) {
            Row(Modifier.fillMaxWidth().background(color.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(color, RoundedCornerShape(10.dp)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(11.dp).background(color, RoundedCornerShape(6.dp)))
                    Box(Modifier.fillMaxWidth(0.32f).height(8.dp).background(color, RoundedCornerShape(6.dp)))
                }
                Box(Modifier.size(width = 42.dp, height = 12.dp).background(color, RoundedCornerShape(6.dp)))
            }
        }
    }
}
