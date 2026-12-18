package com.thekami.datamanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.ui.home.HomeScreen
import com.thekami.datamanager.ui.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppRoot(refreshKey: Int) {
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        if (!UpdateChecker.installedFromPlay(context)) {
            val result = withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(context) }
            if (result is UpdateResult.Available) update = result.info
        }
    }

    BackHandler(enabled = showSettings) { showSettings = false }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
    } else {
        HomeScreen(
            refreshKey = refreshKey,
            update = update,
            onOpenSettings = { showSettings = true }
        )
    }
}
