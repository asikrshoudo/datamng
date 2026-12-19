package com.thekami.datamanager.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.MainActivity
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.Distribution
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.openLink
import com.thekami.datamanager.openPlayListing
import com.thekami.datamanager.ui.home.HomeScreen
import com.thekami.datamanager.ui.apps.AppsScreen
import com.thekami.datamanager.ui.history.HistoryScreen
import com.thekami.datamanager.ui.settings.SettingsScreen
import com.thekami.datamanager.ui.storage.StorageScreen
import com.thekami.datamanager.ui.theme.LocalAppearance
import com.google.android.play.core.appupdate.AppUpdateInfo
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

private const val GITHUB_RECHECK_MS = 15 * 60_000L
private const val GITHUB_RETRY_MS = 30_000L

internal sealed interface AppSamples {
    data object Loading : AppSamples
    data object NeedsAccess : AppSamples
    data object Unavailable : AppSamples
    data class Ready(val apps: List<AppUsage>) : AppSamples
}

@Composable
fun AppRoot(refreshKey: Int, widgetAction: String? = null, onWidgetActionHandled: () -> Unit = {}) {
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var revealOrigin by remember { mutableStateOf<Offset?>(null) }
    var showReleaseNotes by rememberSaveable { mutableStateOf(false) }
    val extraAnimations = LocalAppearance.current.extraAnimations
    var destination by rememberSaveable { mutableStateOf(Destination.OVERVIEW) }
    var selectedUid by rememberSaveable { mutableStateOf<Int?>(null) }
    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
    var storageApps by rememberSaveable { mutableStateOf(false) }
    var selectedStorageApp by rememberSaveable { mutableStateOf<String?>(null) }
    var storageDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var historyDetails by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(widgetAction) {
        if (widgetAction == null) return@LaunchedEffect
        destination = when (widgetAction) {
            MainActivity.WIDGET_HISTORY -> Destination.HISTORY
            MainActivity.WIDGET_STORAGE -> Destination.STORAGE
            else -> Destination.OVERVIEW
        }
        showSettings = false
        revealOrigin = null
        selectedUid = null
        historyDetails = false
        storageApps = false
        storageDetail = null
        selectedStorageApp = null
        onWidgetActionHandled()
    }
    val destinationState = rememberSaveableStateHolder()
    var githubUpdate by remember { mutableStateOf<UpdateResult?>(null) }
    var lastGitHubCheckAt by remember { mutableStateOf<Long?>(null) }
    var playInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val playUpdate = when (playInfo?.updateAvailability()) {
        UpdateAvailability.UPDATE_AVAILABLE, UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> true
        UpdateAvailability.UPDATE_NOT_AVAILABLE -> false
        else -> null
    }
    val distribution = remember(context) { Distribution.detect(context) }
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

    fun recordGitHubCheck(result: UpdateResult) {
        githubUpdate = result
        lastGitHubCheckAt = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(distribution, refreshKey) {
        if (distribution != Distribution.GITHUB) return@LaunchedEffect
        val previousCheck = lastGitHubCheckAt
        val interval = if (githubUpdate is UpdateResult.Failed) GITHUB_RETRY_MS else GITHUB_RECHECK_MS
        if (previousCheck == null || SystemClock.elapsedRealtime() - previousCheck >= interval) {
            val result = withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(appContext) }
            // A slower background check must not undo a manual check that already finished.
            if (lastGitHubCheckAt == previousCheck) recordGitHubCheck(result)
        }
    }

    DisposableEffect(distribution, refreshKey) {
        var active = true
        if (distribution == Distribution.PLAY) {
            AppUpdateManagerFactory.create(appContext).appUpdateInfo
                .addOnSuccessListener { if (active) playInfo = it }
                .addOnFailureListener { if (active) playInfo = null }
        }
        onDispose { active = false }
    }

    fun closeSettings() {
        revealOrigin = null
        showSettings = false
    }
    BackHandler(enabled = showSettings || destination != Destination.OVERVIEW) {
        when {
            showSettings -> closeSettings()
            selectedUid != null -> selectedUid = null
            destination == Destination.STORAGE && selectedStorageApp != null -> selectedStorageApp = null
            destination == Destination.STORAGE && storageApps -> storageApps = false
            destination == Destination.STORAGE && storageDetail != null -> storageDetail = null
            destination == Destination.HISTORY && historyDetails -> historyDetails = false
            else -> destination = Destination.OVERVIEW
        }
    }

    val githubOffer = (githubUpdate as? UpdateResult.Available)?.info
    SettingsTransition(showSettings, revealOrigin, onRevealFinished = { revealOrigin = null }, settings = {
        SettingsScreen(refreshKey = refreshKey, playUpdate = playUpdate, githubUpdate = githubUpdate,
            onGitHubUpdate = ::recordGitHubCheck, onShowReleaseNotes = { showReleaseNotes = true }, onBack = ::closeSettings)
    }) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val useRail = maxWidth >= 600.dp && maxHeight >= 320.dp
            val endDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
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
                    if (!useRail) Column {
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
                    Box(Modifier.weight(1f).clipToBounds()) {
                        AnimatedContent(targetState = destination, modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val direction = if (targetState.ordinal > initialState.ordinal) endDirection else -endDirection
                                (slideInHorizontally(tween(260)) { (it / 4) * direction } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(tween(220)) { -(it / 4) * direction } + fadeOut(tween(180)))
                            }, label = "dashboard destination") { screen ->
                            destinationState.SaveableStateProvider(screen.name) {
                                when (screen) {
                                    Destination.OVERVIEW -> HomeScreen(refreshKey, githubOffer, playUpdate == true, period, { period = it }, appSamples,
                                        onPhonePermissionChanged = { appsRetry++ }, onOpenSettings = { center ->
                                            revealOrigin = if (extraAnimations) center else null
                                            showSettings = true
                                        }) {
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
    }

    val playOffer = playInfo?.takeIf { playUpdate == true }
    val offer = when {
        githubOffer != null -> UpdateOffer(Distribution.GITHUB, githubOffer.versionCode,
            stringResource(R.string.update_found, githubOffer.versionName), stringResource(R.string.open_latest_release)) {
            context.openLink(githubOffer.url)
        }
        playOffer != null -> UpdateOffer(Distribution.PLAY, playOffer.availableVersionCode().toLong(),
            stringResource(R.string.play_update_available), stringResource(R.string.open_google_play)) {
            context.openPlayListing()
        }
        else -> null
    }
    ReleaseNotices(offer, showReleaseNotes) { showReleaseNotes = false }
}
