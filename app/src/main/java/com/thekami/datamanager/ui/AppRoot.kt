package com.thekami.datamanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.Distribution
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.ui.home.HomeScreen
import com.thekami.datamanager.ui.apps.AppsScreen
import com.thekami.datamanager.ui.history.HistoryScreen
import com.thekami.datamanager.ui.settings.SettingsScreen
import com.thekami.datamanager.ui.storage.StorageScreen
import com.thekami.datamanager.ui.theme.LocalAppearance
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Destination(val title: Int, val icon: Int) {
    OVERVIEW(R.string.nav_overview, R.drawable.ic_dashboard),
    APPS(R.string.nav_apps, R.drawable.ic_android_head),
    HISTORY(R.string.nav_history, R.drawable.ic_history),
    STORAGE(R.string.nav_storage, R.drawable.ic_storage)
}

internal sealed interface AppSamples {
    data object Loading : AppSamples
    data object NeedsAccess : AppSamples
    data object Unavailable : AppSamples
    data class Ready(val apps: List<AppUsage>) : AppSamples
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
    var storageDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var historyDetails by rememberSaveable { mutableStateOf(false) }
    val destinationState = rememberSaveableStateHolder()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var playUpdate by remember { mutableStateOf<Boolean?>(null) }
    val distribution = remember(context) { Distribution.detect(context) }
    val floating = LocalAppearance.current.floatingNav
    val appContext = context.applicationContext
    val capabilities = remember(appContext) { Capabilities(appContext) }
    val appsRepository = remember(appContext) { AppUsageRepository(appContext, NetStatsRepository(appContext, capabilities)) }
    var appsRetry by remember { mutableIntStateOf(0) }
    val appSamples by key(period, refreshKey, appsRetry) {
        produceState<AppSamples>(AppSamples.Loading) {
            value = if (!capabilities.hasUsageAccess()) AppSamples.NeedsAccess else {
                val entries = withContext(Dispatchers.IO) { appsRepository.usage(period) }
                if (entries == null) AppSamples.Unavailable else AppSamples.Ready(entries)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (distribution == Distribution.GITHUB) {
            val result = withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(context) }
            if (result is UpdateResult.Available) update = result.info
        }
    }

    LaunchedEffect(distribution, refreshKey) {
        if (distribution == Distribution.PLAY) {
            AppUpdateManagerFactory.create(appContext).appUpdateInfo
                .addOnSuccessListener { info ->
                    playUpdate = when (info.updateAvailability()) {
                        UpdateAvailability.UPDATE_AVAILABLE, UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> true
                        UpdateAvailability.UPDATE_NOT_AVAILABLE -> false
                        else -> null
                    }
                }.addOnFailureListener { playUpdate = null }
        }
    }

    BackHandler(enabled = showSettings || destination != Destination.OVERVIEW) {
        when {
            showSettings -> showSettings = false
            selectedUid != null -> selectedUid = null
            destination == Destination.STORAGE && selectedStorageApp != null -> selectedStorageApp = null
            destination == Destination.STORAGE && storageApps -> storageApps = false
            destination == Destination.STORAGE && storageDetail != null -> storageDetail = null
            destination == Destination.HISTORY && historyDetails -> historyDetails = false
            else -> destination = Destination.OVERVIEW
        }
    }

    if (showSettings) {
        SettingsScreen(refreshKey = refreshKey, playUpdate = playUpdate, onBack = { showSettings = false })
    } else BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val useRail = maxWidth >= 600.dp && maxHeight >= 320.dp
        val floatingVisible = floating && !useRail && WindowInsets.ime.getBottom(LocalDensity.current) == 0
        fun select(item: Destination) {
            if (item != destination) {
                destination = item
                selectedUid = null
                historyDetails = false
                storageDetail = null
            }
        }
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && !floating) Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
                        Destination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = item == destination,
                                onClick = { select(item) },
                                icon = { Icon(painterResource(item.icon), contentDescription = null) },
                                label = { Text(stringResource(item.title), maxLines = 1) }
                            )
                        }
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
                    CompositionLocalProvider(LocalFloatingBarClearance provides if (floatingVisible) 84.dp else 0.dp) {
                        AnimatedContent(targetState = destination, modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 28 }) togetherWith fadeOut(tween(100))
                            }, label = "dashboard destination") { screen ->
                            destinationState.SaveableStateProvider(screen.name) {
                                when (screen) {
                                    Destination.OVERVIEW -> HomeScreen(refreshKey, update, playUpdate == true, period, { period = it }, appSamples,
                                        onPhonePermissionChanged = { appsRetry++ }, onOpenSettings = { showSettings = true }) {
                                        selectedUid = it
                                        destination = Destination.APPS
                                    }
                                    Destination.APPS -> AppsScreen(period, { period = it }, selectedUid, appSamples, { appsRetry++ }) { selectedUid = it }
                                    Destination.HISTORY -> HistoryScreen(refreshKey, historyDetails) { historyDetails = it }
                                    Destination.STORAGE -> StorageScreen(refreshKey, storageApps, { storageApps = it }, storageDetail,
                                        { storageDetail = it }, selectedStorageApp) {
                                        selectedStorageApp = it
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (floatingVisible) FloatingNavigation(destination, ::select,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
private fun FloatingNavigation(selected: Destination, onSelect: (Destination) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Surface(modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.height(64.dp).selectableGroup().padding(horizontal = 6.dp)) {
            Destination.entries.forEach { item ->
                val active = item == selected
                val container by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    tween(180), label = "nav indicator"
                )
                val ink = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                Column(Modifier.weight(1f).fillMaxSize().selectable(active, role = Role.Tab) { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                    Box(Modifier.size(width = 44.dp, height = 28.dp).background(container, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(item.icon), null, Modifier.size(19.dp), tint = ink)
                    }
                    Text(stringResource(item.title), style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
                }
            }
        }
    }
}
