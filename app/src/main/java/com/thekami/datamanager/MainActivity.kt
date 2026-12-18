package com.thekami.datamanager

import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import com.thekami.datamanager.ui.AppRoot
import com.thekami.datamanager.ui.theme.DataManagerTheme
import com.thekami.datamanager.ui.tv.TvDashboard
import com.thekami.datamanager.widget.UsageWidget

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val tv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
            if (tv) {
                TvDashboard(refreshKey = resumeTick)
            } else {
                DataManagerTheme { AppRoot(refreshKey = resumeTick) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        UsageWidget.requestUpdate(this)
    }
}
