package com.thekami.datamanager

import android.os.Bundle
import android.content.res.Configuration
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.thekami.datamanager.ui.AppRoot
import com.thekami.datamanager.ui.theme.DataManagerTheme
import com.thekami.datamanager.ui.tv.TvDashboard
import com.thekami.datamanager.widget.UsageWidget
import com.thekami.datamanager.data.Capabilities

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)
    private var lastTvUsageAccess: Boolean? = null
    private var widgetAction by mutableStateOf<String?>(null)

    private fun isTelevision() = (resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readWidgetAction(intent)
        enableEdgeToEdge()
        setContent {
            val tv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
            if (tv) {
                TvDashboard(refreshKey = resumeTick)
            } else {
                DataManagerTheme { AppRoot(resumeTick, widgetAction) { widgetAction = null } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readWidgetAction(intent)
    }

    private fun readWidgetAction(intent: Intent?) {
        widgetAction = intent?.action?.takeIf { it == WIDGET_OVERVIEW || it == WIDGET_HISTORY || it == WIDGET_STORAGE }
    }

    companion object {
        internal const val WIDGET_OVERVIEW = "com.thekami.datamanager.widget.OVERVIEW"
        internal const val WIDGET_HISTORY = "com.thekami.datamanager.widget.HISTORY"
        internal const val WIDGET_STORAGE = "com.thekami.datamanager.widget.STORAGE"
    }

    override fun onResume() {
        super.onResume()
        if (isTelevision()) lastTvUsageAccess = Capabilities(this).hasUsageAccess()
        resumeTick++
        UsageWidget.requestUpdate(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Some TV settings panels only take window focus rather than pausing the activity.
        if (hasFocus && isTelevision()) {
            val allowed = Capabilities(this).hasUsageAccess()
            if (lastTvUsageAccess?.let { it != allowed } == true) resumeTick++
            lastTvUsageAccess = allowed
        }
    }
}
