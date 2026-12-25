package com.thekami.datamanager.ui.tv

import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.thekami.datamanager.R
import com.thekami.datamanager.Links
import com.thekami.datamanager.openLink
import com.thekami.datamanager.data.AppUsage
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.data.dailyRanges
import com.thekami.datamanager.ui.apps.loadedAppIcon
import com.thekami.datamanager.data.InstalledApp
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.label
import com.thekami.datamanager.ui.openUsageAccess
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private enum class Page(val label: Int, val icon: Int) {
    OVERVIEW(R.string.nav_overview, R.drawable.ic_dashboard), APPS(R.string.nav_apps, R.drawable.ic_android_head),
    HISTORY(R.string.nav_history, R.drawable.ic_history), STORAGE(R.string.nav_storage, R.drawable.ic_storage),
    ABOUT(R.string.settings_legal, R.drawable.ic_link)
}

private val TvColors = darkColorScheme(
    background = Color(0xFF10191C), onBackground = Color(0xFFEAF3F2),
    surface = Color(0xFF1A292D), onSurface = Color(0xFFEAF3F2),
    surfaceVariant = Color(0xFF26393D), onSurfaceVariant = Color(0xFFB9CFD0),
    primary = Color(0xFFA1E6DB), onPrimary = Color(0xFF073A34),
    primaryContainer = Color(0xFF22483F), onPrimaryContainer = Color(0xFFC5F3E9)
)

private data class TvData(
    val usage: NetworkUsage? = null,
    val apps: List<AppUsage>? = null,
    val history: List<Pair<Long, NetworkUsage>> = emptyList(),
    val volumes: List<VolumeSpace> = emptyList()
)

@Composable
fun TvDashboard(refreshKey: Int) {
    val activity = LocalContext.current
    val windowWidth = LocalConfiguration.current.screenWidthDp
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.DEFAULT, locale) }
    val sidePadding = (windowWidth * 0.045f).coerceIn(16f, 48f).dp
    val railWidth = (windowWidth * 0.21f).coerceIn(144f, 224f).dp
    val context = activity.applicationContext
    val capabilities = remember(context) { Capabilities(context) }
    val network = remember(context) { NetStatsRepository(context, capabilities) }
    val storage = remember(context) { StorageRepository(context) }
    val apps = remember(context) { AppUsageRepository(context, network) }
    val cellular = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) }
    val allowed = remember(refreshKey) { capabilities.hasUsageAccess() }
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
    var selectedUid by rememberSaveable { mutableStateOf<Int?>(null) }
    var retry by rememberSaveable { mutableStateOf(0) }
    var settingsUnavailable by remember(refreshKey) { mutableStateOf(false) }
    val focus = remember { Page.entries.associateWith { FocusRequester() } }
    val detailBack = remember { FocusRequester() }
    val appListState = rememberLazyListState()
    val data by key(page, period, refreshKey, retry) {
        produceState<TvData?>(null) {
            value = withContext(Dispatchers.IO) {
                when {
                    page == Page.ABOUT -> TvData()
                    page == Page.STORAGE -> TvData(volumes = listOfNotNull(storage.internalSpace()) + storage.removableSpace())
                    !allowed -> TvData()
                    page == Page.OVERVIEW -> TvData(usage = network.usage(period))
                    page == Page.APPS -> TvData(apps = apps.usage(period)?.mapNotNull { entry ->
                        entry.usage.tvTotal(cellular)?.let { entry to it }
                    }?.sortedByDescending { it.second }?.map { it.first })
                    else -> TvData(history = dailyRanges(7, System.currentTimeMillis()).map {
                        ensureActive()
                        it.start to network.usage(it)
                    }.asReversed())
                }
            }
        }
    }
    val snapshot = data
    val selectedApp = snapshot?.apps?.firstOrNull { it.uid == selectedUid }
    fun backToApps() {
        selectedUid = null
        focus.getValue(Page.APPS).requestFocus()
    }
    BackHandler(page != Page.OVERVIEW) {
        if (selectedUid != null) backToApps() else {
            page = Page.OVERVIEW
            focus.getValue(Page.OVERVIEW).requestFocus()
        }
    }
    LaunchedEffect(Unit) { if (selectedUid == null) focus.getValue(page).requestFocus() }

    MaterialTheme(colorScheme = TvColors) {
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = sidePadding, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(Modifier.width(railWidth).fillMaxHeight(), shape = MaterialTheme.shapes.large) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(painterResource(R.drawable.ic_launcher), null, Modifier.size(28.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                }
                Page.entries.forEach { item ->
                    TvAction(active = item == page, modifier = Modifier.fillMaxWidth().focusRequester(focus.getValue(item)),
                        onClick = { if (item != page) { selectedUid = null; page = item } }) {
                        Icon(painterResource(item.icon), null, Modifier.size(20.dp))
                        Text(stringResource(item.label), Modifier.padding(start = 10.dp))
                    }
                }
            }
            }
            key(page, selectedUid != null) {
                val listState = if (page == Page.APPS && selectedUid == null) appListState else rememberLazyListState()
                LazyColumn(Modifier.weight(1f).wrapContentWidth(Alignment.Start).widthIn(max = 860.dp).fillMaxWidth(),
                    state = listState, contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text(stringResource(if (selectedUid != null) R.string.app_details else page.label), color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.headlineMedium) }
                    if (page == Page.APPS && selectedUid != null) item(key = "app_detail_back") {
                        TvAction(modifier = Modifier.focusRequester(detailBack), onClick = ::backToApps) {
                            Text(stringResource(R.string.back))
                        }
                        LaunchedEffect(Unit) { detailBack.requestFocus() }
                    }
                    if (allowed && selectedUid == null && (page == Page.OVERVIEW || page == Page.APPS)) item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            UsagePeriod.entries.forEach { choice ->
                                TvAction(active = period == choice, onClick = { period = choice }) { Text(stringResource(choice.label)) }
                            }
                        }
                    }
                    when {
                        page == Page.ABOUT -> item {
                            TvPanel(stringResource(R.string.official_domain)) {
                                TvAction(onClick = { activity.openLink(Links.PRIVACY_POLICY) }) { Text(stringResource(R.string.privacy_policy)) }
                                TvAction(onClick = { activity.openLink(Links.TERMS_OF_SERVICE) }) { Text(stringResource(R.string.terms_of_service)) }
                                TvAction(onClick = { activity.openLink(Links.WEBSITE) }) { Text(stringResource(R.string.official_website)) }
                            }
                        }
                        !allowed && page != Page.STORAGE -> item {
                            TvPanel(stringResource(R.string.usage_access_title)) {
                                Text(stringResource(R.string.usage_access_explanation))
                                TvAction(onClick = { settingsUnavailable = !activity.openUsageAccess() }) {
                                    Text(stringResource(R.string.open_settings))
                                }
                                if (settingsUnavailable) Text(stringResource(R.string.usage_settings_unavailable))
                            }
                        }
                        snapshot == null -> item { TvPanel(stringResource(R.string.loading_measurements)) {} }
                        page == Page.OVERVIEW -> item {
                            val usage = snapshot.usage
                            if (usage.tvTotal(cellular) == null) TvPanel(stringResource(R.string.no_usage_title)) {
                                TvAction(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                            } else TvOverview(usage, cellular, period)
                        }
                        page == Page.HISTORY -> {
                            item { TvHistoryOverview(snapshot.history.map { it.second.tvTotal(cellular) }.asReversed()) }
                            items(snapshot.history, key = { it.first }) { (date, usage) ->
                            TvPanel(dateFormat.format(Date(date)), focusable = true) {
                                TvMetric(R.string.usage_reported, usage.tvTotal(cellular))
                            }
                        }
                        }
                        page == Page.STORAGE -> if (snapshot.volumes.isEmpty()) {
                            item { TvPanel(stringResource(R.string.usage_unavailable)) {
                                TvAction(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                            } }
                        } else items(snapshot.volumes, key = { it.id }) { volume ->
                            TvVolumeCard(volume)
                        }
                        else -> {
                            val entries = snapshot.apps
                            if (selectedUid != null) item {
                                if (selectedApp == null) Text(stringResource(R.string.no_app_found))
                                else TvPanel(selectedApp.label) {
                                    TvAppLogo(selectedApp.apps.first())
                                    TvMetrics(selectedApp.usage, cellular)
                                }
                            }
                            else if (entries.isNullOrEmpty()) item { TvPanel(stringResource(R.string.no_app_usage)) {
                                TvAction(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                            } }
                            else items(entries, key = { it.uid }) { entry ->
                                TvAction(modifier = Modifier.fillMaxWidth(), onClick = { selectedUid = entry.uid }) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        TvAppLogo(entry.apps.first())
                                        Text(entry.label, Modifier.weight(1f), maxLines = 1)
                                        Text(formatUsage(entry.usage.tvTotal(cellular)), style = MaterialTheme.typography.titleMedium)
                                        Icon(painterResource(R.drawable.ic_chevron_forward), null, Modifier.size(18.dp))
                                    }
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
private fun TvAction(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Button(onClick = onClick, modifier = modifier,
        colors = ButtonDefaults.colors(
            containerColor = if (active) colors.primaryContainer else colors.surfaceVariant,
            contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
            focusedContainerColor = if (active) colors.primaryContainer else colors.surfaceVariant,
            focusedContentColor = colors.onSurface
        ),
        scale = ButtonDefaults.scale(focusedScale = 1f),
        glow = ButtonDefaults.glow(),
        border = ButtonDefaults.border(focusedBorder = Border(BorderStroke(2.dp, colors.primary), shape = androidx.compose.foundation.shape.CircleShape)),
        content = content
    )
}

@Composable
private fun TvAppLogo(app: InstalledApp) {
    val icon = loadedAppIcon(app)
    val modifier = Modifier.size(38.dp)
    if (icon == null) Icon(painterResource(R.drawable.ic_android_head), null, modifier.padding(5.dp))
    else Image(icon, null, modifier)
}

@Composable
private fun TvOverview(usage: NetworkUsage?, cellular: Boolean, period: UsagePeriod) {
    val totalLabel = when {
        !cellular -> R.string.usage_wifi
        usage?.isComplete == true -> R.string.usage_total
        else -> R.string.usage_reported
    }
    TvPanel(stringResource(period.label)) {
        Text(formatUsage(usage.tvTotal(cellular)), style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary)
        Text(stringResource(totalLabel), style = MaterialTheme.typography.bodyMedium)
    }
    androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
    TvPanel(stringResource(R.string.usage_breakdown)) { TvMetrics(usage, cellular) }
}

@Composable
private fun TvVolumeCard(volume: VolumeSpace) {
    val used = (volume.used.toDouble() / volume.total).toFloat().coerceIn(0f, 1f)
    val percent = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(used.toDouble())
    val colors = MaterialTheme.colorScheme
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(99.dp)
    TvPanel(volume.name ?: stringResource(R.string.storage_internal), focusable = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val icon = if (volume.id == "internal") R.drawable.ic_phone_storage else R.drawable.ic_sd_storage
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = colors.primary)
            Text(stringResource(R.string.storage_free_summary, formatUsage(volume.available)),
                style = MaterialTheme.typography.headlineSmall, color = colors.primary)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).background(colors.surfaceVariant, shape)) {
            Box(Modifier.fillMaxWidth(used).fillMaxHeight().background(colors.primary, shape))
        }
        Text(stringResource(R.string.widget_used_percent, percent), style = MaterialTheme.typography.labelMedium)
        TvMetric(R.string.storage_used, volume.used)
        TvMetric(R.string.storage_capacity, volume.total)
    }
}

@Composable
private fun TvHistoryOverview(values: List<Long?>) {
    val accent = MaterialTheme.colorScheme.primary
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val peak = values.filterNotNull().maxOrNull()
    TvPanel(stringResource(R.string.usage_last_seven_days)) {
        if (peak == null) Text(stringResource(R.string.history_no_records)) else {
            Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                val space = size.width / values.size
                val barWidth = (space * 0.42f).coerceAtMost(34.dp.toPx())
                values.forEachIndexed { index, bytes ->
                    if (bytes != null) {
                        val center = space * ((if (rtl) values.lastIndex - index else index) + 0.5f)
                        val bar = ((bytes.toDouble() / peak.coerceAtLeast(1L)).toFloat() * size.height).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(accent, Offset(center - barWidth / 2, size.height - bar), Size(barWidth, bar), CornerRadius(3.dp.toPx()))
                    }
                }
            }
        }
    }
}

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
