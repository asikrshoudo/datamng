package com.thekami.datamanager.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.thekami.datamanager.R

internal enum class AppFont(val label: Int) {
    MIXED(R.string.font_mixed), SYSTEM(R.string.font_system), UBUNTU(R.string.font_ubuntu), BITCOUNT(R.string.font_bitcount)
}

internal enum class AppTheme(val label: Int) {
    WALLPAPER(R.string.theme_wallpaper), OCEAN(R.string.theme_ocean), AMETHYST(R.string.theme_amethyst), FOREST(R.string.theme_forest)
}

internal data class Appearance(
    val font: AppFont = AppFont.UBUNTU,
    val theme: AppTheme = AppTheme.WALLPAPER,
    val floatingNav: Boolean = true
) {
    fun save(context: Context) {
        context.getSharedPreferences("appearance", Context.MODE_PRIVATE).edit()
            .putString("font", font.name).putString("theme", theme.name).putBoolean("floating", floatingNav).apply()
    }

    companion object {
        fun load(context: Context): Appearance {
            val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
            val savedFont = prefs.getString("font", null)
            val font = AppFont.entries.find { it.name == savedFont } ?: AppFont.UBUNTU
            val theme = AppTheme.entries.find { it.name == prefs.getString("theme", null) } ?: AppTheme.WALLPAPER
            return Appearance(font, theme, prefs.getBoolean("floating", true))
        }
    }
}

internal val LocalAppearance = staticCompositionLocalOf { Appearance() }
internal val LocalChangeAppearance = staticCompositionLocalOf<(Appearance) -> Unit> { {} }
