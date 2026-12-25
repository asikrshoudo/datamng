package com.thekami.datamanager.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.thekami.datamanager.R
import com.thekami.datamanager.ui.AppSamples
import com.thekami.datamanager.ui.LoadingSkeleton
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.InstalledApp
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.DashboardTopBar
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.UsageRows
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.home.PeriodPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
internal fun AppsScreen(period: UsagePeriod, selectPeriod: (UsagePeriod) -> Unit, selectedUid: Int?, state: AppSamples, retry: () -> Unit, selectApp: (Int?) -> Unit) {
    var sort by rememberSaveable { mutableStateOf(Sort.MOST) }
    val ready = state as? AppSamples.Ready
    val app = ready?.apps?.firstOrNull { it.uid == selectedUid }
    val listState = rememberLazyListState()
    val detailState = rememberLazyListState()
    val sorted = remember(ready, sort) {
        val measured = ready?.apps.orEmpty().mapNotNull { app -> sort.bytes(app)?.let { app to it } }
        (if (sort == Sort.LEAST) measured.sortedBy { it.second } else measured.sortedByDescending { it.second })
            .map { it.first }
    }
    Scaffold(topBar = {
        DashboardTopBar(
            title = stringResource(if (selectedUid == null) R.string.nav_apps else R.string.app_details),
            navigationIcon = {
                if (selectedUid != null) IconButton(onClick = { selectApp(null) }) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            }
        )
    }) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
        val split = maxWidth >= 740.dp * LocalDensity.current.fontScale.coerceAtLeast(1f) && ready?.apps?.isNotEmpty() == true
        val compactDetail = selectedUid != null && !split
        Row(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = if (split) Modifier.weight(0.54f) else Modifier.fillMaxSize().wrapContentWidth().widthIn(max = ListMaxWidth).fillMaxWidth(),
            state = if (compactDetail) detailState else listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state != AppSamples.NeedsAccess) item { PeriodPicker(period, selectPeriod) }
            if (!compactDetail && state != AppSamples.NeedsAccess) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.installed_apps), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
                    SortPicker(sort) { sort = it }
                }
            }
            when (state) {
                AppSamples.Loading -> item { LoadingSkeleton(rows = 4) }
                AppSamples.NeedsAccess -> item { UsageAccessCard() }
                AppSamples.Unavailable -> item {
                    StateCard(stringResource(R.string.no_usage_title), stringResource(R.string.no_app_usage),
                        stringResource(R.string.retry), retry)
                }
                is AppSamples.Ready -> if (compactDetail) {
                    item {
                        if (app == null) StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note))
                        else AppDetails(app)
                    }
                } else if (sorted.isEmpty()) {
                    item { StateCard(stringResource(R.string.no_usage_title), stringResource(R.string.no_app_usage),
                        stringResource(R.string.retry), retry) }
                } else {
                    items(sorted, key = { it.uid }) { entry ->
                        Card(onClick = { selectApp(entry.uid) }, modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = if (split && entry.uid == selectedUid)
                                MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)) {
                            ListItem(
                                colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                leadingContent = { AppIcon(entry.apps.first()) },
                                headlineContent = { Text(entry.label) },
                                trailingContent = { Text(formatUsage(sort.bytes(entry)), style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            )
                        }
                    }
                }
            }
        }
        if (split) {
            Column(Modifier.weight(0.46f).verticalScroll(rememberScrollState()).padding(start = 4.dp, end = 18.dp, top = 12.dp, bottom = 12.dp)) {
                if (app != null) AppDetails(app)
                else if (selectedUid != null) StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note))
                else StateCard(stringResource(R.string.app_details), stringResource(R.string.apps_pick_detail))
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
        OutlinedButton(onClick = { open = true }, shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
            Icon(painterResource(R.drawable.ic_sort), null, Modifier.size(18.dp))
            Text(stringResource(sort.label), Modifier.padding(horizontal = 8.dp))
            Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(18.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Sort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label), color = if (option == sort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) },
                    onClick = { select(option); open = false }
                )
            }
        }
    }
}

@Composable
private fun AppDetails(app: AppUsage) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                app.apps.forEach { AppIcon(it) }
            }
            Text(app.label, style = MaterialTheme.typography.titleLarge)
            Text(formatUsage(app.usage.reported?.total), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(if (app.usage.isComplete) R.string.usage_total else R.string.usage_reported),
                style = MaterialTheme.typography.bodyMedium)
            UsageRows(app.usage)
            if (app.apps.size > 1) Text(stringResource(R.string.shared_uid_note))
        }
    }
}

@Composable
internal fun AppIcon(app: InstalledApp) {
    val icon = loadedAppIcon(app)
    if (icon == null) Icon(painterResource(R.drawable.ic_apps), null, Modifier.size(40.dp))
    else Image(icon, null, Modifier.size(40.dp))
}

@Composable
internal fun loadedAppIcon(app: InstalledApp): ImageBitmap? {
    val pm = LocalContext.current.packageManager
    val bitmap by produceState<ImageBitmap?>(null, app.info.packageName, app.info.icon, app.launcher) {
        value = withContext(Dispatchers.IO) {
            fun bitmap(drawable: () -> android.graphics.drawable.Drawable) =
                runCatching { drawable().toBitmap(144, 144).asImageBitmap() }.getOrNull()
            app.launcher?.let { entry -> bitmap { entry.loadIcon(pm) } } ?: bitmap { app.info.loadIcon(pm) }
        }
    }
    return bitmap
}
