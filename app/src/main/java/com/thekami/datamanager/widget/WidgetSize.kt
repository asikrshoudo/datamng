package com.thekami.datamanager.widget

internal enum class WidgetSize { SMALL, MEDIUM, LARGE }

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
