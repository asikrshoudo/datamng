package com.thekami.datamanager.widget

internal enum class WidgetSize { SMALL, MEDIUM, LARGE }

/** Launcher grids differ; select by usable bounds, not by cell count or orientation. */
internal fun widgetSize(width: Float, height: Float): WidgetSize = when {
    width >= 205f && height >= 213f -> WidgetSize.LARGE
    width >= 205f && height >= 91f -> WidgetSize.MEDIUM
    else -> WidgetSize.SMALL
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
