package com.thekami.datamanager.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.Links
import com.thekami.datamanager.R
import com.thekami.datamanager.data.Distribution
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.openLink
import com.thekami.datamanager.openPlayListing
import com.thekami.datamanager.ui.DataManagerMark
import com.thekami.datamanager.ui.DashboardTopBar
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.ui.theme.AppFont
import com.thekami.datamanager.ui.theme.AppTheme
import com.thekami.datamanager.ui.theme.LocalAppearance
import com.thekami.datamanager.ui.theme.LocalChangeAppearance
import com.thekami.datamanager.widget.WidgetPreferences
import com.thekami.datamanager.widget.WidgetPalette
import com.thekami.datamanager.widget.WidgetSize
import com.thekami.datamanager.widget.UsageWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(refreshKey: Int, playUpdate: Boolean?, githubUpdate: UpdateResult?,
    onGitHubUpdate: (UpdateResult) -> Unit, onShowReleaseNotes: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val distribution = remember(context) { Distribution.detect(context) }
    var showWidgets by rememberSaveable { mutableStateOf(false) }
    var widgetId by rememberSaveable { mutableStateOf<Int?>(null) }
    val widgetRevision by UsageWidget.changes.collectAsState()
    val activeWidgets = remember(context, refreshKey, widgetRevision) { UsageWidget.activeWidgets(context) }
    val widgetsVisible = showWidgets && activeWidgets.isNotEmpty()
    val currentWidget = widgetId?.let(activeWidgets::get)
    val overviewScroll = rememberScrollState()
    val widgetScroll = rememberScrollState()
    val widgetDetailScroll = androidx.compose.runtime.key(widgetId) { rememberScrollState() }
    fun backFromWidgets() {
        if (currentWidget != null) widgetId = null else showWidgets = false
    }
    BackHandler(enabled = widgetsVisible) { backFromWidgets() }
    LaunchedEffect(activeWidgets) {
        if (widgetId?.let { it !in activeWidgets } == true) widgetId = null
        if (activeWidgets.isEmpty()) showWidgets = false
    }

    Scaffold(topBar = {
        DashboardTopBar(
            title = stringResource(currentWidget?.label ?: if (widgetsVisible) R.string.settings_widgets else R.string.settings),
            navigationIcon = {
                IconButton(onClick = { if (widgetsVisible) backFromWidgets() else onBack() }) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).wrapContentWidth().widthIn(max = ListMaxWidth)
                .fillMaxWidth().verticalScroll(when {
                    currentWidget != null -> widgetDetailScroll
                    widgetsVisible -> widgetScroll
                    else -> overviewScroll
                })
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (widgetsVisible) {
                val editingId = widgetId
                if (editingId != null && currentWidget != null) {
                    InstanceWidgetSettings(editingId, currentWidget, refreshKey)
                } else SettingsGroup(R.string.widget_active_instances) {
                    activeWidgets.entries.sortedWith(compareBy({ it.value.ordinal }, { it.key })).forEachIndexed { index, entry ->
                        if (index > 0) SettingsDivider()
                        val label = stringResource(entry.value.label)
                        SettingsRow(stringResource(R.string.widget_instance, label, entry.key), icon = R.drawable.ic_dashboard,
                            chevron = true) { widgetId = entry.key }
                    }
                }
            } else {
                UpdateSettings(distribution, playUpdate, githubUpdate, onGitHubUpdate, onShowReleaseNotes)
                AppearanceSettings()
                if (activeWidgets.isNotEmpty()) SettingsGroup(R.string.settings_home_screen) {
                    SettingsRow(stringResource(R.string.settings_widgets), stringResource(R.string.settings_widgets_note),
                        R.drawable.ic_dashboard, chevron = true) { showWidgets = true }
                }
                CommunityLinks()
                LegalSettings()
                if (distribution != Distribution.UNKNOWN) DistributionLinks(distribution)
            }
        }
    }
}

@Composable
private fun LegalSettings() {
    val context = LocalContext.current
    SettingsGroup(R.string.settings_legal) {
        SettingsRow(stringResource(R.string.privacy_policy), icon = R.drawable.ic_link) {
            context.openLink(Links.PRIVACY_POLICY)
        }
        SettingsDivider()
        SettingsRow(stringResource(R.string.terms_of_service), icon = R.drawable.ic_link) {
            context.openLink(Links.TERMS_OF_SERVICE)
        }
        SettingsDivider()
        SettingsRow(stringResource(R.string.official_website), stringResource(R.string.official_domain), R.drawable.ic_link) {
            context.openLink(Links.WEBSITE)
        }
    }
}

@Composable
private fun AppearanceSettings() {
    val appearance = LocalAppearance.current
    val change = LocalChangeAppearance.current
    SettingsGroup(R.string.appearance) {
        AppearancePicker(R.string.appearance_font, appearance.font, AppFont.entries, { it.label }) {
            change(appearance.copy(font = it))
        }
        SettingsDivider()
        AppearancePicker(R.string.appearance_theme, appearance.theme, AppTheme.entries, { it.label }) {
            change(appearance.copy(theme = it))
        }
        SettingsDivider()
        SettingsToggle(R.string.appearance_extra_animations, appearance.extraAnimations) {
            change(appearance.copy(extraAnimations = it))
        }
    }
}

@Composable
private fun UpdateSettings(distribution: Distribution, playUpdate: Boolean?, response: UpdateResult?,
    onGitHubUpdate: (UpdateResult) -> Unit, onShowReleaseNotes: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    SettingsGroup(R.string.settings_app_updates) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_version)) },
            supportingContent = { Text(UpdateChecker.currentVersionName(context)) },
            leadingContent = { DataManagerMark() },
            colors = settingsColors()
        )
        if (distribution == Distribution.PLAY) {
            SettingsDivider()
            SettingsRow(stringResource(R.string.settings_updates), stringResource(when (playUpdate) {
                true -> R.string.play_update_available
                false -> R.string.update_current
                null -> R.string.play_update_managed
            }), R.drawable.ic_update, onClick = if (playUpdate == true) ({ context.openPlayListing() }) else null)
        } else if (distribution == Distribution.GITHUB) {
            val status = if (checking) stringResource(R.string.update_checking) else when (response) {
                is UpdateResult.Available -> stringResource(R.string.update_found, response.info.versionName)
                UpdateResult.UpToDate -> stringResource(R.string.update_current)
                UpdateResult.Failed.CONNECTION -> stringResource(R.string.update_connection_error)
                UpdateResult.Failed.RATE_LIMITED -> stringResource(R.string.update_rate_limited)
                UpdateResult.Failed.UNAVAILABLE -> stringResource(R.string.update_service_error)
                null -> null
            }
            SettingsDivider()
            SettingsRow(stringResource(R.string.check_version), status, R.drawable.ic_update, enabled = !checking) {
                checking = true
                scope.launch {
                    try {
                        onGitHubUpdate(withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(context) })
                    } finally {
                        checking = false
                    }
                }
            }
            if (!checking && response is UpdateResult.Available) {
                SettingsDivider()
                SettingsRow(stringResource(R.string.settings_download, response.info.versionName), icon = R.drawable.ic_link) {
                    context.openLink(response.info.url)
                }
            } else if (!checking && response is UpdateResult.Failed) {
                SettingsDivider()
                SettingsRow(stringResource(R.string.open_latest_release), icon = R.drawable.ic_link) {
                    context.openLink(Links.GITHUB_LATEST_RELEASE)
                }
            }
        } else {
            SettingsDivider()
            SettingsRow(stringResource(R.string.settings_updates), stringResource(R.string.update_unknown_source),
                R.drawable.ic_update)
        }
        SettingsDivider()
        SettingsRow(stringResource(R.string.whats_new), icon = R.drawable.ic_history,
            chevron = true, onClick = onShowReleaseNotes)
    }
}

@Composable
private fun DistributionLinks(distribution: Distribution) {
    val context = LocalContext.current
    SettingsGroup(R.string.settings_links) {
        if (distribution == Distribution.PLAY) {
            SettingsRow(stringResource(R.string.rate_play), icon = R.drawable.ic_star) {
                context.openPlayListing()
            }
        } else {
            SettingsRow(stringResource(R.string.github_source), icon = R.drawable.ic_link) { context.openLink(Links.GITHUB) }
            SettingsDivider()
            SettingsRow(stringResource(R.string.github_star), icon = R.drawable.ic_star) { context.openLink(Links.GITHUB) }
        }
    }
}

@Composable
private fun CommunityLinks() {
    val context = LocalContext.current
    val links = listOf(R.string.community_discord to Links.DISCORD, R.string.community_instagram to Links.INSTAGRAM,
        R.string.community_facebook to Links.FACEBOOK, R.string.settings_donate to Links.DONATE).filter { it.second.isNotBlank() }
    if (links.isEmpty()) return
    SettingsGroup(R.string.settings_community) {
        links.forEachIndexed { index, (name, url) ->
            if (index > 0) SettingsDivider()
            SettingsRow(stringResource(name), icon = R.drawable.ic_link) { context.openLink(url) }
        }
    }
}

@Composable
private fun InstanceWidgetSettings(id: Int, size: WidgetSize, refreshKey: Int) {
    val context = LocalContext.current.applicationContext
    var preferences by remember(context, id) { mutableStateOf(WidgetPreferences.load(context, id)) }
    val sdAvailable by produceState(false, context, refreshKey, size) {
        if (size == WidgetSize.LARGE) value = withContext(Dispatchers.IO) {
            runCatching { StorageRepository(context).removableSpace().isNotEmpty() }.getOrDefault(false)
        }
    }
    fun update(next: WidgetPreferences) {
        preferences = next
        next.save(context, id)
    }
    SettingsGroup(R.string.appearance) {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            AppearancePicker(R.string.widget_color, preferences.palette, WidgetPalette.entries, { it.label }) {
                update(preferences.copy(palette = it))
            }
            SettingsDivider()
        }
        SettingsToggle(R.string.widget_branded_icon, preferences.brandedIcon) { update(preferences.copy(brandedIcon = it)) }
        SettingsDivider()
        SettingsToggle(R.string.widget_larger_text, preferences.largeText) { update(preferences.copy(largeText = it)) }
        SettingsDivider()
        SettingsToggle(R.string.widget_bold_text, preferences.boldText) { update(preferences.copy(boldText = it)) }
    }
    if (size == WidgetSize.LARGE) SettingsGroup(R.string.widget_settings_title) {
        SettingsToggle(R.string.widget_settings_chart, preferences.chart) { update(preferences.copy(chart = it)) }
        SettingsDivider()
        SettingsToggle(R.string.widget_settings_storage, preferences.storage) { update(preferences.copy(storage = it)) }
    }
    if (size == WidgetSize.LARGE && preferences.storage) SettingsGroup(R.string.settings_storage_rows) {
        SettingsToggle(R.string.widget_settings_internal, preferences.internal) { update(preferences.copy(internal = it)) }
        if (sdAvailable) {
            SettingsDivider()
            SettingsToggle(R.string.widget_settings_sd, preferences.sd) { update(preferences.copy(sd = it)) }
        }
    }
}

@Composable
private fun SettingsToggle(label: Int, checked: Boolean, onToggle: (Boolean) -> Unit) {
    ListItem(
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onToggle),
        colors = settingsColors(),
        headlineContent = { Text(stringResource(label)) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) }
    )
}

@Composable
private fun <T> AppearancePicker(title: Int, selected: T, options: List<T>, label: (T) -> Int, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ListItem(colors = settingsColors(), modifier = Modifier.clickable { open = true },
            headlineContent = { Text(stringResource(title)) }, supportingContent = { Text(stringResource(label(selected))) },
            trailingContent = { Icon(painterResource(R.drawable.ic_expand), null) })
        DropdownMenu(open, { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(label(option))) }, onClick = { open = false; onChange(option) })
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, summary: String? = null, icon: Int? = null, chevron: Boolean = false,
    enabled: Boolean = true, onClick: (() -> Unit)? = null) {
    ListItem(
        modifier = if (onClick == null) Modifier else Modifier.clickable(enabled = enabled, onClick = onClick),
        colors = settingsColors(),
        headlineContent = { Text(title) },
        supportingContent = if (summary != null) ({ Text(summary) }) else null,
        leadingContent = if (icon != null) ({ Icon(painterResource(icon), null) }) else null,
        trailingContent = if (chevron) ({ Icon(painterResource(R.drawable.ic_chevron_forward), null) }) else null
    )
}

@Composable
private fun SettingsGroup(label: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), Modifier.padding(start = 12.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) { content() }
    }
}

@Composable
private fun SettingsDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp))

@Composable
private fun settingsColors() = ListItemDefaults.colors(containerColor = Color.Transparent)
