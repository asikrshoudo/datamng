package com.thekami.datamanager.ui.storage

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thekami.datamanager.R
import com.thekami.datamanager.ui.ContentMaxWidth
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.ui.LoadingSkeleton
import com.thekami.datamanager.data.AppSpace
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.SharedMedia
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.StatRow
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.apps.AppIcon
import com.thekami.datamanager.ui.charts.StorageRing
import com.thekami.datamanager.ui.formatUsage
import java.text.NumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Spaces(val internal: VolumeSpace?, val removable: List<VolumeSpace>, val media: SharedMedia?)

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
    val volume = if (detail == "internal") snapshot?.internal else snapshot?.removable?.find { it.id == detail }
    val title = when {
        selected != null -> R.string.app_details
        appsOpen -> R.string.storage_apps
        detail == "internal" -> R.string.storage_internal
        detail == "media" -> R.string.storage_categories
        detail != null -> R.string.storage_removable
        else -> R.string.nav_storage
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(title)) }, navigationIcon = {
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
            StorageHome(snapshot, apps?.firstOrNull { it.total != null }, Modifier.padding(padding),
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
                        snapshot == null -> LoadingSkeleton(rows = 2, chart = true)
                        detail == "media" -> MediaCard(snapshot.media)
                        volume != null -> VolumeCard(volume, volume.name ?: stringResource(R.string.storage_internal))
                        else -> StateCard(stringResource(title), stringResource(R.string.usage_unavailable),
                            stringResource(R.string.retry)) { retry++ }
                    }
                }
            }
        } }
    }
}

private data class StorageLink(val title: String, val summary: String?, val icon: Int, val open: () -> Unit)

@Composable
private fun StorageHome(snapshot: Spaces?, largest: AppSpace?, modifier: Modifier,
    openDetail: (String) -> Unit, openApps: () -> Unit) {
    val links = mutableListOf<StorageLink>()
    val internal = snapshot?.internal
    links += StorageLink(stringResource(R.string.storage_internal), internal?.let {
        stringResource(R.string.storage_free_summary, formatUsage(it.available))
    }, R.drawable.ic_phone_storage) { openDetail("internal") }
    snapshot?.removable?.forEach { sd ->
        links += StorageLink(sd.name ?: stringResource(R.string.storage_removable),
            stringResource(R.string.storage_free_summary, formatUsage(sd.available)), R.drawable.ic_sd_storage) { openDetail(sd.id) }
    }
    links += StorageLink(stringResource(R.string.storage_apps), largest?.let {
        stringResource(R.string.storage_app_preview, it.label, formatUsage(it.total))
    }, R.drawable.ic_android_head, openApps)
    val media = snapshot?.media
    links += StorageLink(stringResource(R.string.storage_categories), media?.let { formatUsage(it.images + it.videos + it.audio) },
        R.drawable.ic_media_storage) { openDetail("media") }

    Box(Modifier.fillMaxSize().then(modifier), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)) {
            val density = LocalDensity.current
            val columns = if (maxWidth >= 600.dp || (maxWidth >= 320.dp && maxHeight < 380.dp && density.fontScale <= 1.3f)) 2 else 1
            val rows = links.chunked(columns)
            val gap = 8.dp
            val rowHeight = maxOf(56.dp, with(density) { 20.sp.toDp() + 16.sp.toDp() + 16.dp })
            val progressHeight = if (snapshot == null) 12.dp else 0.dp
            val fits = rowHeight * rows.size + gap * (rows.size - 1) + progressHeight <= maxHeight
            // Keep the overview fixed on typical screens, but never clip actions in tiny windows or at large text sizes.
            val scroll = if (fits) Modifier else Modifier.verticalScroll(rememberScrollState())
            Column(Modifier.fillMaxWidth().then(scroll), verticalArrangement = Arrangement.spacedBy(gap)) {
                if (snapshot == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { link ->
                            Card(onClick = link.open, modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                                Row(Modifier.fillMaxWidth().heightIn(min = rowHeight).padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(link.icon), null, tint = MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f)) {
                                        Text(link.title, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                        if (link.summary != null) Text(link.summary, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (row.size < columns) Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeCard(volume: VolumeSpace, title: String) {
    val fraction = (volume.used.toDouble() / volume.total).toFloat()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val percent = NumberFormat.getPercentInstance().format(fraction.toDouble())
                if (volume.name == null) PhoneStorage(fraction, percent)
                else StorageRing(fraction, percent, stringResource(R.string.storage_used))
            }
            StatRow(stringResource(R.string.storage_available), formatUsage(volume.available))
            StatRow(stringResource(R.string.storage_used), formatUsage(volume.used))
            StatRow(stringResource(R.string.storage_capacity), formatUsage(volume.total))
            if (volume.name == null) Text(stringResource(R.string.storage_partition_note), style = MaterialTheme.typography.bodySmall)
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
            Text(stringResource(R.string.storage_category_note), style = MaterialTheme.typography.bodySmall)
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
            Text(stringResource(R.string.storage_cache_note), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.shared_uid_note), style = MaterialTheme.typography.bodySmall)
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
