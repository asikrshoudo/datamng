package com.thekami.datamanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val ContentMaxWidth = 1200.dp
internal val ListMaxWidth = 760.dp

/** Fit two readable panels when possible; stack at narrow widths or larger font scales. */
@Composable
internal fun AdaptivePanels(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 20.dp
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        val panelWidth = if (maxWidth >= 680.dp * fontScale) (maxWidth - gap - 1.dp) / 2 else maxWidth
        FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            val panel = Modifier.width(panelWidth)
            first(panel)
            second(panel)
        }
    }
}
