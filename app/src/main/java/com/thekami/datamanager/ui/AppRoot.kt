package com.thekami.datamanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.ui.home.HomeScreen
import com.thekami.datamanager.ui.apps.AppsScreen
import com.thekami.datamanager.ui.history.HistoryScreen
import com.thekami.datamanager.ui.settings.SettingsScreen
import com.thekami.datamanager.ui.storage.StorageScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Destination(val title: Int, val icon: Int) {
    OVERVIEW(R.string.nav_overview, R.drawable.ic_dashboard),
    APPS(R.string.nav_apps, R.drawable.ic_apps),
    HISTORY(R.string.nav_history, R.drawable.ic_history),
    STORAGE(R.string.nav_storage, R.drawable.ic_storage)
}

@Composable
fun AppRoot(refreshKey: Int) {
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var destination by rememberSaveable { mutableStateOf(Destination.OVERVIEW) }
    var selectedUid by rememberSaveable { mutableStateOf<Int?>(null) }
    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
    var storageApps by rememberSaveable { mutableStateOf(false) }
    var selectedStorageApp by rememberSaveable { mutableStateOf<String?>(null) }
    val destinationState = rememberSaveableStateHolder()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        if (!UpdateChecker.installedFromPlay(context)) {
            val result = withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(context) }
            if (result is UpdateResult.Available) update = result.info
        }
    }

    BackHandler(enabled = showSettings || destination != Destination.OVERVIEW) {
        when {
            showSettings -> showSettings = false
            selectedUid != null -> selectedUid = null
            destination == Destination.STORAGE && selectedStorageApp != null -> selectedStorageApp = null
            destination == Destination.STORAGE && storageApps -> storageApps = false
            else -> destination = Destination.OVERVIEW
        }
    }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
    } else BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && maxHeight >= 320.dp
        fun select(item: Destination) {
            if (item != destination) {
                destination = item
                selectedUid = null
            }
        }
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) NavigationBar {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == destination,
                            onClick = { select(item) },
                            icon = { Icon(painterResource(item.icon), contentDescription = null) },
                            label = { Text(stringResource(item.title)) }
                        )
                    }
                }
            }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (useRail) NavigationRail {
                    Destination.entries.forEach { item ->
                        NavigationRailItem(
                            selected = item == destination,
                            onClick = { select(item) },
                            icon = { Icon(painterResource(item.icon), contentDescription = null) },
                            label = { Text(stringResource(item.title)) }
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    destinationState.SaveableStateProvider(destination.name) {
                        when (destination) {
                            Destination.OVERVIEW -> HomeScreen(refreshKey, update, period, { period = it }, onOpenSettings = { showSettings = true }) {
                                selectedUid = it
                                destination = Destination.APPS
                            }
                            Destination.APPS -> AppsScreen(refreshKey, period, { period = it }, selectedUid) { selectedUid = it }
                            Destination.HISTORY -> HistoryScreen(refreshKey)
                            Destination.STORAGE -> StorageScreen(refreshKey, storageApps, { storageApps = it }, selectedStorageApp) {
                                selectedStorageApp = it
                            }
                        }
                    }
                }
            }
        }
    }
}
