package com.thekami.datamanager.ui.storage

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.ui.LoadingSkeleton
import com.thekami.datamanager.data.AppSpace
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.FolderStorageRepository
import com.thekami.datamanager.data.FolderStorage
import com.thekami.datamanager.data.measuredStorageTotal
import com.thekami.datamanager.data.SharedMedia
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.DashboardTopBar
import com.thekami.datamanager.ui.StatRow
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.apps.AppIcon
import com.thekami.datamanager.ui.charts.StorageRing
import com.thekami.datamanager.ui.formatUsage
import java.text.NumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Spaces(val internal: VolumeSpace?, val removable: List<VolumeSpace>, val media: SharedMedia?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(refreshKey: Int, appsOpen: Boolean, setAppsOpen: (Boolean) -> Unit,
    detail: String?, openDetail: (String?) -> Unit, selected: String?, select: (String?) -> Unit) {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) { StorageRepository(context) }
    val capabilities = remember(context) { Capabilities(context) }
    var retry by remember { mutableIntStateOf(0) }
    val allowed = remember(refreshKey, retry) { capabilities.hasUsageAccess() }
    var query by rememberSaveable { mutableStateOf("") }
    var measuredOnly by rememberSaveable { mutableStateOf(false) }
    val spaces by key(refreshKey, retry) { produceState<Spaces?>(null) {
        value = withContext(Dispatchers.IO) {
            Spaces(repository.internalSpace(), repository.removableSpace(),
                if (Build.VERSION.SDK_INT >= 26 && allowed) repository.sharedMedia() else null)
        }
    } }
    val apps by produceState<List<AppSpace>?>(null, refreshKey, retry) {
        value = null
        if (Build.VERSION.SDK_INT >= 26 && allowed) {
            value = withContext(Dispatchers.IO) { repository.appSpace() }
        }
    }
    val snapshot = spaces
    val appBytes = remember(apps) { apps?.let { measuredStorageTotal(it.map(AppSpace::total)) } }
    val volume = if (detail == "internal") snapshot?.internal else snapshot?.removable?.find { it.id == detail }
    val title = when {
        selected != null -> R.string.app_details
        appsOpen -> R.string.storage_apps
        detail == "internal" -> R.string.storage_internal
        detail == "media" -> R.string.storage_files
        detail != null -> R.string.storage_removable
        else -> R.string.nav_storage
    }
    Scaffold(topBar = {
        DashboardTopBar(title = stringResource(title), navigationIcon = {
            if (appsOpen || detail != null) IconButton(onClick = {
                when {
                    selected != null -> select(null)
                    appsOpen -> setAppsOpen(false)
                    else -> openDetail(null)
                }
            }) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
        })
    }) { padding ->
        if (!appsOpen && detail == null) {
            StorageHome(snapshot, appBytes, Modifier.padding(padding),
                openDetail = { openDetail(it) }, openApps = { setAppsOpen(true) })
        } else key(detail, selected) { LazyColumn(
            Modifier.fillMaxSize().padding(padding).wrapContentWidth()
                .widthIn(max = ListMaxWidth).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (appsOpen) {
                val measured = apps
                when {
                    Build.VERSION.SDK_INT < 26 -> item {
                        StateCard(stringResource(R.string.storage_apps), stringResource(R.string.storage_android_eight))
                    }
                    !allowed -> item { UsageAccessCard() }
                    measured == null -> item { LoadingSkeleton(rows = 4) }
                    measured.isEmpty() -> item {
                        StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note))
                    }
                    selected != null -> item {
                        val app = measured.find { it.key == selected }
                        if (app == null) StateCard(stringResource(R.string.no_app_found), stringResource(R.string.app_visibility_note))
                        else AppSpaceDetails(app)
                    }
                    else -> {
                        item {
                            OutlinedTextField(value = query, onValueChange = { query = it },
                                label = { Text(stringResource(R.string.search_apps)) }, singleLine = true,
                                modifier = Modifier.fillMaxWidth())
                            FilterChip(measuredOnly, { measuredOnly = !measuredOnly },
                                label = { Text(stringResource(R.string.storage_measured_only)) })
                            if (measured.none { it.total != null }) {
                                TextButton(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                            }
                        }
                        val search = query.trim()
                        val filtered = measured.filter { entry ->
                            (!measuredOnly || entry.total != null) &&
                                (entry.label.contains(search, ignoreCase = true) ||
                                    entry.apps.any { it.info.packageName.contains(search, ignoreCase = true) })
                        }
                        if (filtered.isEmpty()) item { Text(stringResource(R.string.no_app_found)) }
                         items(filtered, key = { it.key }) { entry ->
                             androidx.compose.material3.Surface(onClick = { select(entry.key) }, shape = RoundedCornerShape(14.dp),
                                 color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                 ListItem(headlineContent = { Text(entry.label) },
                                     colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                     leadingContent = { AppIcon(entry.apps.first()) },
                                     trailingContent = { Text(formatUsage(entry.total), style = MaterialTheme.typography.titleSmall) })
                             }
                        }
                    }
                }
            } else {
                item {
                    when {
                        detail == "media" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (snapshot == null) LoadingSkeleton(rows = 2, chart = true)
                            else MediaCard(snapshot.media)
                            if (Build.VERSION.SDK_INT >= 26 && !allowed) UsageAccessCard()
                            FolderStorageCard(refreshKey)
                        }
                        snapshot == null -> LoadingSkeleton(rows = 2, chart = true)
                        volume != null -> VolumeCard(volume, volume.name ?: stringResource(R.string.storage_internal))
                        else -> StateCard(stringResource(title), stringResource(R.string.usage_unavailable),
                            stringResource(R.string.retry)) { retry++ }
                    }
                }
            }
        } }
    }
}

@Composable
private fun FolderStorageCard(refreshKey: Int) {
    val context = LocalContext.current
    val repository = remember(context) { FolderStorageRepository(context.applicationContext) }
    var folder by remember(repository) { mutableStateOf(repository.current()) }
    var pickFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { uri ->
            pickFailed = !repository.select(uri)
            if (!pickFailed) {
                folder = uri
                retry++
            }
        }
    }
    val current = folder
    val measurement by key(current, refreshKey, retry) { produceState<FolderScan>(FolderScan.Loading) {
        if (current != null) value = FolderScan.Done(withContext(Dispatchers.IO) { repository.measure(current) })
    } }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.storage_selected_folder), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.storage_selected_folder_note), style = MaterialTheme.typography.bodyMedium)
            val result = measurement
            if (current != null) when (result) {
                FolderScan.Loading -> LoadingSkeleton(rows = 1)
                is FolderScan.Done -> {
                    StatRow(stringResource(R.string.storage_documents), formatUsage(result.space?.documents))
                    StatRow(stringResource(R.string.storage_other), formatUsage(result.space?.other))
                    if (result.space == null) TextButton(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                }
            }
            if (pickFailed) Text(stringResource(R.string.storage_folder_access_error))
            TextButton(onClick = {
                pickFailed = runCatching {
                    picker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY, true))
                }.isFailure
            }) { Text(stringResource(R.string.storage_choose_folder)) }
            if (current != null) TextButton(onClick = { repository.clear(); folder = null; pickFailed = false }) {
                Text(stringResource(R.string.storage_disconnect_folder))
            }
        }
    }
}

private sealed interface FolderScan {
    data object Loading : FolderScan
    data class Done(val space: FolderStorage?) : FolderScan
}

@Composable
private fun VolumeCard(volume: VolumeSpace, title: String) {
    val fraction = (volume.used.toDouble() / volume.total).toFloat()
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val percent = NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(fraction.toDouble())
                if (volume.name == null) PhoneStorage(fraction, percent)
                else StorageRing(fraction, percent, stringResource(R.string.storage_used))
            }
            StatRow(stringResource(R.string.storage_available), formatUsage(volume.available))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatRow(stringResource(R.string.storage_used), formatUsage(volume.used))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatRow(stringResource(R.string.storage_capacity), formatUsage(volume.total))
        }
    }
}

@Composable
private fun PhoneStorage(fraction: Float, percent: String) {
    val frame = RoundedCornerShape(22.dp)
    Box(Modifier.padding(vertical = 12.dp).size(width = 112.dp, height = 162.dp)
        .border(2.dp, MaterialTheme.colorScheme.outline, frame).padding(7.dp)
        .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        if (fraction > 0f) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fraction.coerceIn(0f, 1f))
            .background(MaterialTheme.colorScheme.primaryContainer))
        Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(width = 24.dp, height = 3.dp)
            .background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(percent, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.storage_used), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun MediaCard(media: SharedMedia?) {
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf(R.string.storage_images, R.string.storage_videos, R.string.storage_audio)
    val icons = listOf(R.drawable.ic_media_storage, R.drawable.ic_video, R.drawable.ic_audio)
    val quantities = listOf(media?.images, media?.videos, media?.audio)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.storage_categories), style = MaterialTheme.typography.titleLarge)
            val subtotal = quantities.filterNotNull().sum()
            if (subtotal > 0L) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    StorageRing(((quantities[selectedIndex] ?: 0L).toDouble() / subtotal).toFloat(),
                        formatUsage(quantities[selectedIndex]), stringResource(labels[selectedIndex]))
                }
            }
            labels.forEachIndexed { index, label ->
                ListItem(
                    modifier = if (subtotal > 0L) Modifier.selectable(selectedIndex == index,
                        onClick = { selectedIndex = index }) else Modifier,
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    leadingContent = { Icon(painterResource(icons[index]), null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(stringResource(label)) },
                    trailingContent = { Text(formatUsage(quantities[index])) }
                )
            }
        }
    }
}

@Composable
private fun AppSpaceDetails(app: AppSpace) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            AppIcon(app.apps.first())
            Text(app.label, style = MaterialTheme.typography.titleLarge)
            Text(formatUsage(app.total), style = MaterialTheme.typography.headlineMedium)
            StatRow(stringResource(R.string.storage_code), formatUsage(app.code))
            StatRow(stringResource(R.string.storage_data), formatUsage(app.data))
            StatRow(stringResource(R.string.storage_cache), formatUsage(app.cache))
            if (app.apps.size > 1) Text(stringResource(R.string.shared_uid_note))
            app.apps.forEach { entry ->
                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", entry.info.packageName, null))
                    if (runCatching { context.startActivity(intent) }.isFailure) {
                        android.widget.Toast.makeText(context, R.string.usage_unavailable, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.storage_app_settings, entry.label)) }
            }
        }
    }
}
