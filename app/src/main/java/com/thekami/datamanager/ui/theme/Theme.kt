package com.thekami.datamanager.ui.theme

import android.os.Build
import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import com.thekami.datamanager.R
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF006875), onPrimary = Color.White,
    primaryContainer = Color(0xFF9DF0FC), onPrimaryContainer = Color(0xFF001F24),
    secondary = Color(0xFF496268), onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE7EE), onSecondaryContainer = Color(0xFF051F24),
    background = Color(0xFFF5FAFB), onBackground = Color(0xFF172124),
    surface = Color(0xFFF5FAFB), onSurface = Color(0xFF172124),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F6F7),
    surfaceContainer = Color(0xFFE7F0F2), surfaceContainerHigh = Color(0xFFE1EBED), surfaceContainerHighest = Color(0xFFDBE6E9),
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
    surfaceContainerLowest = Color(0xFF0C1214), surfaceContainerLow = Color(0xFF151E20),
    surfaceContainer = Color(0xFF1C2629), surfaceContainerHigh = Color(0xFF253033), surfaceContainerHighest = Color(0xFF303B3E),
    surfaceVariant = Color(0xFF3E4C51), onSurfaceVariant = Color(0xFFBFCFD3),
    outlineVariant = Color(0xFF3E4C51)
)

private val Ubuntu = FontFamily(Font(R.font.ubuntu_regular), Font(R.font.ubuntu_bold, FontWeight.Bold))

private fun typography(font: AppFont): Typography {
    val base = Typography()
    if (font == AppFont.SYSTEM) return base
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Ubuntu),
        displayMedium = base.displayMedium.copy(fontFamily = Ubuntu),
        displaySmall = base.displaySmall.copy(fontFamily = Ubuntu),
        headlineLarge = base.headlineLarge.copy(fontFamily = Ubuntu),
        headlineMedium = base.headlineMedium.copy(fontFamily = Ubuntu),
        headlineSmall = base.headlineSmall.copy(fontFamily = Ubuntu),
        titleLarge = base.titleLarge.copy(fontFamily = Ubuntu),
        titleMedium = base.titleMedium.copy(fontFamily = Ubuntu),
        titleSmall = base.titleSmall.copy(fontFamily = Ubuntu),
        bodyLarge = base.bodyLarge.copy(fontFamily = Ubuntu),
        bodyMedium = base.bodyMedium.copy(fontFamily = Ubuntu),
        bodySmall = base.bodySmall.copy(fontFamily = Ubuntu),
        labelLarge = base.labelLarge.copy(fontFamily = Ubuntu),
        labelMedium = base.labelMedium.copy(fontFamily = Ubuntu),
        labelSmall = base.labelSmall.copy(fontFamily = Ubuntu)
    )
}

internal fun appColorScheme(context: Context, darkTheme: Boolean, theme: AppTheme): androidx.compose.material3.ColorScheme {
    val base = if (darkTheme) DarkColors else LightColors
    return when {
        theme == AppTheme.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        theme == AppTheme.AMETHYST -> if (darkTheme) base.copy(
            primary = Color(0xFFD6BCFF), onPrimary = Color(0xFF392052), primaryContainer = Color(0xFF50366A), onPrimaryContainer = Color(0xFFF0DBFF)
        ) else base.copy(primary = Color(0xFF694C86), onPrimary = Color.White, primaryContainer = Color(0xFFEEDCFF), onPrimaryContainer = Color(0xFF251038))
        theme == AppTheme.FOREST -> if (darkTheme) base.copy(
            primary = Color(0xFF9DD49A), onPrimary = Color(0xFF103811), primaryContainer = Color(0xFF295128), onPrimaryContainer = Color(0xFFBAF1B5)
        ) else base.copy(primary = Color(0xFF386934), onPrimary = Color.White, primaryContainer = Color(0xFFBAF1B5), onPrimaryContainer = Color(0xFF062106))
        else -> base
    }
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(26.dp)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var appearance by remember(context) { mutableStateOf(Appearance.load(context)) }
    val colorScheme = appColorScheme(context, darkTheme, appearance.theme)
    val fonts = remember(appearance.font) { typography(appearance.font) }
    val change: (Appearance) -> Unit = { updated -> appearance = updated; updated.save(context) }
    MaterialTheme(colorScheme = colorScheme, typography = fonts, shapes = AppShapes) {
        CompositionLocalProvider(LocalAppearance provides appearance, LocalChangeAppearance provides change,
            LocalRippleConfiguration provides null, content = content)
    }
}
