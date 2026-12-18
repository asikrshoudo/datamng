package com.thekami.datamanager.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.thekami.datamanager.R
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.InstalledApp
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.UsageRows
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.home.PeriodPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface AppsState {
    data object Loading : AppsState
    data object NeedsAccess : AppsState
    data object Unavailable : AppsState
    data class Ready(val apps: List<AppUsage>) : AppsState
}

private enum class Sort(val label: Int) {
    MOST(R.string.sort_most), LEAST(R.string.sort_least),
    WIFI(R.string.sort_wifi), MOBILE(R.string.sort_mobile);

    fun bytes(app: AppUsage): Long? = when (this) {
        MOST, LEAST -> app.usage.reported?.total
        WIFI -> app.usage.wifi?.total
        MOBILE -> app.usage.mobile?.total
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(refreshKey: Int, period: UsagePeriod, selectPeriod: (UsagePeriod) -> Unit, selectedUid: Int?, selectApp: (Int?) -> Unit) {
    val context = LocalContext.current.applicationContext
    val capabilities = remember(context) { Capabilities(context) }
    val repository = remember(context) { AppUsageRepository(context, NetStatsRepository(context, capabilities)) }
    var sort by rememberSaveable { mutableStateOf(Sort.MOST) }
    var retry by remember { mutableIntStateOf(0) }
    val state by produceState<AppsState>(AppsState.Loading, Triple(period, refreshKey, retry)) {
        value = AppsState.Loading
        value = if (!capabilities.hasUsageAccess()) AppsState.NeedsAccess else {
            val entries = withContext(Dispatchers.IO) { repository.usage(period) }
            if (entries == null) AppsState.Unavailable else AppsState.Ready(entries)
        }
    }
    val ready = state as? AppsState.Ready
    val app = ready?.apps?.firstOrNull { it.uid == selectedUid }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(if (selectedUid == null) R.string.nav_apps else R.string.app_details)) },
            navigationIcon = {
                if (selectedUid != null) IconButton(onClick = { selectApp(null) }) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            }
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).wrapContentWidth().widthIn(max = ListMaxWidth).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state != AppsState.NeedsAccess) item { PeriodPicker(period, selectPeriod) }
            when (val current = state) {
                AppsState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                AppsState.NeedsAccess -> item { UsageAccessCard() }
                AppsState.Unavailable -> item {
                    StateCard(stringResource(R.string.no_usage_title), stringResource(R.string.no_app_usage),
                        stringResource(R.string.retry)) { retry++ }
                }
                is AppsState.Ready -> if (selectedUid != null) {
                    item {
                        if (app == null) StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note))
                        else AppDetails(app)
                    }
                } else if (current.apps.isEmpty()) {
                    item { StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note)) }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.installed_apps), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.app_visibility_note), style = MaterialTheme.typography.bodySmall)
                            SortPicker(sort) { sort = it }
                        }
                    }
                    val sorted = current.apps.sortedWith(compareBy<AppUsage> { sort.bytes(it) == null }
                        .thenBy { if (sort == Sort.LEAST) sort.bytes(it) ?: 0L else -(sort.bytes(it) ?: 0L) })
                    items(sorted, key = { it.uid }) { entry ->
                        Card(Modifier.fillMaxWidth()) {
                            ListItem(
                                modifier = Modifier.clickable { selectApp(entry.uid) },
                                leadingContent = { AppIcon(entry.apps.first()) },
                                headlineContent = { Text(entry.label) },
                                supportingContent = {
                                    if (!entry.usage.isComplete && (sort == Sort.MOST || sort == Sort.LEAST)) {
                                        Text(stringResource(R.string.usage_reported))
                                    } else if (sort == Sort.MOBILE && entry.usage.mobileIsDefaultSubscriptionOnly) {
                                        Text(stringResource(R.string.usage_mobile_default))
                                    }
                                },
                                trailingContent = { Text(formatUsage(sort.bytes(entry))) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortPicker(sort: Sort, select: (Sort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(stringResource(sort.label)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Sort.entries.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(option.label)) }, onClick = { select(option); open = false })
            }
        }
    }
}

@Composable
private fun AppDetails(app: AppUsage) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            app.apps.forEach { AppIcon(it) }
            Text(app.label, style = MaterialTheme.typography.titleLarge)
            Text(formatUsage(app.usage.reported?.total), style = MaterialTheme.typography.displaySmall)
            if (!app.usage.isComplete) Text(stringResource(R.string.usage_partial_note))
            UsageRows(app.usage)
            Text(stringResource(R.string.shared_uid_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun AppIcon(app: InstalledApp) {
    val pm = LocalContext.current.packageManager
    val bitmap by produceState<ImageBitmap?>(null, app.info.packageName, app.info.icon) {
        value = withContext(Dispatchers.IO) {
            runCatching { app.info.loadIcon(pm).toBitmap(144, 144).asImageBitmap() }.getOrNull()
        }
    }
    val icon = bitmap
    if (icon == null) Icon(painterResource(R.drawable.ic_apps), null, Modifier.size(40.dp))
    else Image(icon, null, Modifier.size(40.dp))
}
