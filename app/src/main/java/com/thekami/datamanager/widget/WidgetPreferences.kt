package com.thekami.datamanager.widget

import android.content.Context
import com.thekami.datamanager.R

internal enum class WidgetPalette(val label: Int) {
    WALLPAPER(R.string.widget_color_wallpaper), OCEAN(R.string.theme_ocean)
}

internal data class WidgetPreferences(
    val chart: Boolean = true,
    val storage: Boolean = true,
    val internal: Boolean = true,
    val sd: Boolean = true,
    val palette: WidgetPalette = WidgetPalette.WALLPAPER,
    val brandedIcon: Boolean = false,
    val largeText: Boolean = false,
    val boldText: Boolean = false
) {
    fun save(context: Context, id: Int) {
        if (id !in UsageWidget.activeWidgets(context)) return
        write(context, id)
        UsageWidget.requestUpdate(context, id)
    }

    private fun write(context: Context, id: Int) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.edit().putString(id.toString(), listOf(chart, storage, internal, sd, brandedIcon, largeText, boldText)
            .joinToString("") { if (it) "1" else "0" } + ":" + palette.name).apply()
    }

    companion object {
        private const val FILE = "widget_instances"

        fun load(context: Context, id: Int): WidgetPreferences {
            val saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(id.toString(), null)
            if (saved == null) {
                val legacy = context.getSharedPreferences("large_widget", Context.MODE_PRIVATE)
                return WidgetPreferences(legacy.getBoolean("chart", true), legacy.getBoolean("storage", true),
                    legacy.getBoolean("internal", true), legacy.getBoolean("sd", true))
            }
            val flags = saved.substringBefore(':')
            fun enabled(index: Int, fallback: Boolean = true) = flags.getOrNull(index)?.let { it == '1' } ?: fallback
            return WidgetPreferences(enabled(0), enabled(1), enabled(2), enabled(3),
                WidgetPalette.entries.firstOrNull { it.name == saved.substringAfter(':') } ?: WidgetPalette.WALLPAPER,
                enabled(4, false), enabled(5, false), enabled(6, false))
        }

        fun remove(context: Context, ids: IntArray) {
            val edit = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            ids.forEach { edit.remove(it.toString()) }
            edit.apply()
        }

        fun restore(context: Context, oldIds: IntArray, newIds: IntArray) {
            val previous = oldIds.map { load(context, it) }
            remove(context, oldIds)
            newIds.zip(previous).forEach { (id, options) -> options.write(context, id) }
        }
    }
}
