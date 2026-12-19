package com.thekami.datamanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.hypot

private val RevealEasing = CubicBezierEasing(0.36f, 0f, 0.40f, 1f)
private const val REVEAL_DURATION_MS = 640

@Composable
internal fun SettingsTransition(
    showSettings: Boolean,
    originInRoot: Offset?,
    onRevealFinished: () -> Unit,
    settings: @Composable () -> Unit,
    dashboard: @Composable () -> Unit
) {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val revealing = showSettings && originInRoot != null
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.localToRoot(Offset.Zero) }) {
        if (!showSettings || revealing) {
            Box(Modifier.fillMaxSize().then(if (revealing) Modifier.clearAndSetSemantics {} else Modifier)) {
                dashboard()
            }
        }
        if (showSettings) {
            val progress = remember(originInRoot) { Animatable(0f) }
            LaunchedEffect(originInRoot) {
                if (originInRoot != null) {
                    progress.animateTo(1f, tween(REVEAL_DURATION_MS, easing = RevealEasing))
                    onRevealFinished()
                }
            }
            Box(Modifier.fillMaxSize().then(
                if (originInRoot == null) Modifier else Modifier.settingsReveal(originInRoot - rootOrigin) { progress.value }
                    .pointerInput(Unit) {
                        // Keep neither screen tappable until it is clear which one is visible.
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
            )) { settings() }
        }
    }
}

private fun Modifier.settingsReveal(center: Offset, progress: () -> Float): Modifier = drawWithCache {
    val radiusAtEnd = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
    val path = Path()
    onDrawWithContent {
        val fraction = progress()
        if (fraction >= 1f) {
            drawContent()
        } else if (fraction > 0f) {
            val radius = radiusAtEnd * fraction
            path.reset()
            path.addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
            clipPath(path) { this@onDrawWithContent.drawContent() }
        }
    }
}
