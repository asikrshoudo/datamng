package com.thekami.datamanager.widget

import com.thekami.datamanager.R

internal enum class WidgetSize(val label: Int, val width: Int, val height: Int) {
    SMALL(R.string.widget_picker_small, 110, 44), MEDIUM(R.string.widget_picker_medium, 220, 96),
    LARGE(R.string.widget_picker_large, 220, 220)
}

internal data class WidgetLayout(val content: WidgetSize, val tight: Boolean, val chart: Boolean, val storage: Boolean, val brand: Boolean) {
    companion object {
        fun fit(preset: WidgetSize, width: Float, height: Float, font: Float = 1f): WidgetLayout {
            val effectiveHeight = height / (1f + (font - 1f).coerceAtLeast(0f) * 0.7f)
            val content = when {
                preset == WidgetSize.SMALL || width < 138 || effectiveHeight < 80 -> WidgetSize.SMALL
                preset == WidgetSize.MEDIUM || effectiveHeight < 152 -> WidgetSize.MEDIUM
                else -> WidgetSize.LARGE
            }
            return WidgetLayout(content, width < 180 || (content == WidgetSize.SMALL && effectiveHeight < 53) ||
                (content == WidgetSize.MEDIUM && effectiveHeight < 104), effectiveHeight >= 168, effectiveHeight >= 206, width >= 105)
        }
    }
}

internal fun <T : Any> continuousRuns(values: List<T?>): List<List<IndexedValue<T>>> {
    val runs = mutableListOf<MutableList<IndexedValue<T>>>()
    var run: MutableList<IndexedValue<T>>? = null
    values.forEachIndexed { index, value ->
        if (value == null) run = null
        else {
            val next = run ?: mutableListOf<IndexedValue<T>>().also { runs.add(it); run = it }
            next.add(IndexedValue(index, value))
        }
    }
    return runs
}
