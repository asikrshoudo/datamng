package com.thekami.datamanager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF006875), onPrimary = Color.White,
    primaryContainer = Color(0xFF9DF0FC), onPrimaryContainer = Color(0xFF001F24),
    secondary = Color(0xFF496268), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE7EE), onSecondaryContainer = Color(0xFF051F24),
    background = Color(0xFFF5FAFB), onBackground = Color(0xFF172124),
    surface = Color(0xFFF5FAFB), onSurface = Color(0xFF172124),
    surfaceContainer = Color(0xFFE7F0F2), surfaceContainerHighest = Color(0xFFDBE6E9),
    surfaceVariant = Color(0xFFDBE6E9), onSurfaceVariant = Color(0xFF3E4C51),
    outlineVariant = Color(0xFFBFCFD3)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF81D4E0), onPrimary = Color(0xFF00363E),
    primaryContainer = Color(0xFF004E58), onPrimaryContainer = Color(0xFF9DF0FC),
    secondary = Color(0xFFB1CBD2), onSecondary = Color(0xFF1C343B),
    secondaryContainer = Color(0xFF324B52), onSecondaryContainer = Color(0xFFCDE7EE),
    background = Color(0xFF101719), onBackground = Color(0xFFDEE8EA),
    surface = Color(0xFF101719), onSurface = Color(0xFFDEE8EA),
    surfaceContainer = Color(0xFF1C2629), surfaceContainerHighest = Color(0xFF303B3E),
    surfaceVariant = Color(0xFF3E4C51), onSurfaceVariant = Color(0xFFBFCFD3),
    outlineVariant = Color(0xFF3E4C51)
)

@Composable
fun DataManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
