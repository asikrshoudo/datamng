package com.thekami.datamanager.ui.tv

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.thekami.datamanager.R
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.data.dailyRanges
import com.thekami.datamanager.ui.AdaptivePanels
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.label
import com.thekami.datamanager.ui.openUsageAccess
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private enum class Page(val label: Int) {
    OVERVIEW(R.string.nav_overview), APPS(R.string.nav_apps), HISTORY(R.string.nav_history), STORAGE(R.string.nav_storage)
}

private data class TvData(
    val usage: NetworkUsage? = null,
    val apps: List<AppUsage>? = null,
    val history: List<Pair<Long, NetworkUsage>> = emptyList(),
    val volumes: List<VolumeSpace> = emptyList()
)

@Composable
fun TvDashboard(refreshKey: Int) {
    val activity = LocalContext.current
    val context = activity.applicationContext
    val capabilities = remember(context) { Capabilities(context) }
    val network = remember(context) { NetStatsRepository(context, capabilities) }
    val storage = remember(context) { StorageRepository(context) }
    val apps = remember(context) { AppUsageRepository(context, network) }
    val cellular = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) }
    val allowed = remember(refreshKey) { capabilities.hasUsageAccess() }
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
    var settingsUnavailable by remember(refreshKey) { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val data by key(page, period, refreshKey) {
        produceState<TvData?>(null) {
            value = withContext(Dispatchers.IO) {
                when {
                    page == Page.STORAGE -> TvData(volumes = listOfNotNull(storage.internalSpace()) + storage.removableSpace())
                    !allowed -> TvData()
                    page == Page.OVERVIEW -> TvData(usage = network.usage(period))
                    page == Page.APPS -> TvData(apps = apps.usage(period)?.sortedByDescending { it.usage.reported?.total ?: -1L })
                    else -> TvData(history = dailyRanges(7, System.currentTimeMillis()).map {
                        ensureActive()
                        it.start to network.usage(it)
                    }.asReversed())
                }
            }
        }
    }
    val snapshot = data
    BackHandler(page != Page.OVERVIEW) {
        page = Page.OVERVIEW
        focus.requestFocus()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 42.dp, vertical = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(Modifier.width(154.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge)
                Page.entries.forEach { item ->
                    Button(onClick = { page = item }, modifier = Modifier.fillMaxWidth().then(
                        if (item == Page.OVERVIEW) Modifier.focusRequester(focus) else Modifier
                    )) { Text(stringResource(item.label)) }
                }
            }
            key(page) {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text(stringResource(page.label), color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.headlineMedium) }
                    if (allowed && (page == Page.OVERVIEW || page == Page.APPS)) item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UsagePeriod.entries.forEach { choice ->
                                Button(onClick = { period = choice }) { Text(stringResource(choice.label)) }
                            }
                        }
                        Text(stringResource(period.label), color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge)
                    }
                    when {
                        !allowed && page != Page.STORAGE -> item {
                            TvPanel(stringResource(R.string.usage_access_title)) {
                                Text(stringResource(R.string.usage_access_explanation))
                                Button(onClick = { settingsUnavailable = !activity.openUsageAccess() }) {
                                    Text(stringResource(R.string.open_settings))
                                }
                                if (settingsUnavailable) Text(stringResource(R.string.usage_settings_unavailable))
                            }
                        }
                        snapshot == null -> item { TvPanel(stringResource(R.string.loading_measurements)) {} }
                        page == Page.OVERVIEW -> item {
                            val usage = snapshot.usage
                            AdaptivePanels(
                                first = { modifier -> Box(modifier) {
                                    TvPanel(stringResource(if (usage?.isComplete == true && cellular) R.string.usage_total else R.string.usage_reported)) {
                                        Text(formatUsage(usage.tvTotal(cellular)), style = MaterialTheme.typography.displaySmall)
                                    }
                                } },
                                second = { modifier -> Box(modifier) {
                                    TvPanel(stringResource(R.string.usage_breakdown)) { TvMetrics(usage, cellular) }
                                } }
                            )
                        }
                        page == Page.HISTORY -> items(snapshot.history, key = { it.first }) { (date, usage) ->
                            TvPanel(DateFormat.getDateInstance().format(Date(date)), focusable = true) {
                                TvMetric(R.string.usage_reported, usage.tvTotal(cellular))
                            }
                        }
                        page == Page.STORAGE -> if (snapshot.volumes.isEmpty()) {
                            item { TvPanel(stringResource(R.string.usage_unavailable)) {} }
                        } else items(snapshot.volumes) { volume ->
                            TvPanel(volume.name ?: stringResource(R.string.storage_internal), focusable = true) {
                                TvMetric(R.string.storage_available, volume.available)
                                TvMetric(R.string.storage_used, volume.used)
                                TvMetric(R.string.storage_capacity, volume.total)
                            }
                        }
                        else -> {
                            val entries = snapshot.apps
                            if (entries.isNullOrEmpty()) item { TvPanel(stringResource(R.string.no_app_usage)) {} }
                            else items(entries, key = { it.uid }) { entry ->
                                TvPanel(entry.label, focusable = true) {
                                    TvMetric(R.string.usage_reported, entry.usage.tvTotal(cellular))
                                    TvMetrics(entry.usage, cellular)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NetworkUsage?.tvTotal(cellular: Boolean): Long? = if (cellular) this?.reported?.total else this?.wifi?.total

@Composable
private fun TvPanel(title: String, focusable: Boolean = false, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.large
    val border = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent
    val focus = if (focusable) Modifier.onFocusChanged { focused = it.isFocused }.focusable() else Modifier
    Surface(modifier = Modifier.fillMaxWidth().border(2.dp, border, shape).then(focus), shape = shape) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun TvMetrics(usage: NetworkUsage?, cellular: Boolean) {
    val reported = if (cellular) usage?.reported else usage?.wifi
    TvMetric(R.string.usage_wifi, usage?.wifi?.total)
    if (cellular) TvMetric(if (usage?.mobileIsDefaultSubscriptionOnly == true) R.string.usage_mobile_default else R.string.usage_mobile,
        usage?.mobile?.total)
    TvMetric(R.string.usage_download, reported?.download)
    TvMetric(R.string.usage_upload, reported?.upload)
}

@Composable
private fun TvMetric(label: Int, bytes: Long?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(formatUsage(bytes), style = MaterialTheme.typography.titleSmall)
    }
}
