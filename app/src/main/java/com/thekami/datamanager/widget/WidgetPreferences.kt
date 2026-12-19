package com.thekami.datamanager.widget

import android.content.Context

internal data class WidgetPreferences(
    val chart: Boolean = true,
    val storage: Boolean = true,
    val internal: Boolean = true,
    val sd: Boolean = true
) {
    fun save(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("chart", chart).putBoolean("storage", storage)
            .putBoolean("internal", internal).putBoolean("sd", sd).apply()
        UsageWidget.requestUpdate(context)
    }

    companion object {
        private const val FILE = "large_widget"

        fun load(context: Context): WidgetPreferences {
            val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            return WidgetPreferences(prefs.getBoolean("chart", true), prefs.getBoolean("storage", true),
                prefs.getBoolean("internal", true), prefs.getBoolean("sd", true))
        }
    }
}
