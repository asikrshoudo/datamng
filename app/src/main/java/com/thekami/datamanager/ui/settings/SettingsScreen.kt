package com.thekami.datamanager.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.Links
import com.thekami.datamanager.R
import com.thekami.datamanager.data.Distribution
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.openLink
import com.thekami.datamanager.openPlayListing
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.ui.theme.AppFont
import com.thekami.datamanager.ui.theme.AppTheme
import com.thekami.datamanager.ui.theme.LocalAppearance
import com.thekami.datamanager.ui.theme.LocalChangeAppearance
import com.thekami.datamanager.widget.WidgetPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(refreshKey: Int, playUpdate: Boolean?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val distribution = remember(context) { Distribution.detect(context) }
    val fromGitHub = distribution == Distribution.GITHUB
    val appearance = LocalAppearance.current
    val changeAppearance = LocalChangeAppearance.current
    var result by remember { mutableStateOf<UpdateResult?>(null) }
    var checking by remember { mutableStateOf(false) }

    val community = listOf(
        "Discord" to Links.DISCORD,
        "Instagram" to Links.INSTAGRAM,
        "Facebook" to Links.FACEBOOK
    ).filter { it.second.isNotBlank() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .wrapContentWidth()
                .widthIn(max = ListMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                SectionHeader(stringResource(R.string.appearance))
                AppearancePicker(R.string.appearance_font, appearance.font, AppFont.entries, { it.label }) {
                    changeAppearance(appearance.copy(font = it))
                }
                AppearancePicker(R.string.appearance_theme, appearance.theme, AppTheme.entries, { it.label }) {
                    changeAppearance(appearance.copy(theme = it))
                }
                ListItem(colors = settingsColors(), headlineContent = { Text(stringResource(R.string.nav_floating)) },
                    supportingContent = { Text(stringResource(R.string.nav_floating_note)) },
                    trailingContent = { Switch(appearance.floatingNav, { changeAppearance(appearance.copy(floatingNav = it)) }) })
            }
            LargeWidgetSettings(refreshKey)
            Card(Modifier.fillMaxWidth()) {
            SectionHeader("Updates")
            ListItem(
                colors = settingsColors(),
                leadingContent = { Icon(painterResource(R.drawable.ic_launcher), null, tint = androidx.compose.ui.graphics.Color.Unspecified) },
                headlineContent = { Text("Version") },
                supportingContent = { Text(UpdateChecker.currentVersionName(context)) }
            )
            if (distribution == Distribution.PLAY) {
                ListItem(
                    colors = settingsColors(),
                    headlineContent = { Text("Updates") },
                    supportingContent = { Text(stringResource(when (playUpdate) {
                        true -> R.string.play_update_available
                        false -> R.string.update_current
                        null -> R.string.play_update_managed
                    })) },
                    modifier = if (playUpdate == true) Modifier.clickable { context.openPlayListing() } else Modifier
                )
            } else if (fromGitHub) {
                val response = result
                val status = if (checking) stringResource(R.string.update_checking) else when (response) {
                    is UpdateResult.Available -> stringResource(R.string.update_found, response.info.versionName)
                    UpdateResult.UpToDate -> stringResource(R.string.update_current)
                    UpdateResult.Failed.CONNECTION -> stringResource(R.string.update_connection_error)
                    UpdateResult.Failed.RATE_LIMITED -> stringResource(R.string.update_rate_limited)
                    UpdateResult.Failed.UNAVAILABLE -> stringResource(R.string.update_service_error)
                    null -> null
                }
                ListItem(
                    colors = settingsColors(),
                    leadingContent = { Icon(painterResource(R.drawable.ic_update), null) },
                    modifier = Modifier.clickable(enabled = !checking) {
                        checking = true
                        scope.launch {
                            try {
                                result = withContext(Dispatchers.IO) { UpdateChecker.checkGitHub(context) }
                            } finally {
                                checking = false
                            }
                        }
                    },
                    headlineContent = { Text(stringResource(R.string.check_version)) },
                    supportingContent = if (status != null) ({ Text(status) }) else null
                )
                (response as? UpdateResult.Available)?.info?.takeUnless { checking }?.let { info ->
                    ListItem(
                        colors = settingsColors(),
                        modifier = Modifier.clickable { context.openLink(info.url) },
                        headlineContent = { Text("Download v${info.versionName}") },
                        supportingContent = { Text("Opens the GitHub release page") }
                    )
                }
                if (!checking && response is UpdateResult.Failed) ListItem(
                    colors = settingsColors(),
                    leadingContent = { Icon(painterResource(R.drawable.ic_link), null) },
                    modifier = Modifier.clickable { context.openLink(Links.GITHUB_LATEST_RELEASE) },
                    headlineContent = { Text(stringResource(R.string.open_latest_release)) }
                )
            }
            }

            if (fromGitHub && community.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                SectionHeader("Community")
                community.forEach { (name, url) ->
                    ListItem(
                        colors = settingsColors(),
                        modifier = Modifier.clickable { context.openLink(url) },
                        headlineContent = { Text(name) }
                    )
                }
                }
            }

            if (fromGitHub && Links.DONATE.isNotBlank()) {
                SectionHeader("Support")
                ListItem(
                    modifier = Modifier.clickable { context.openLink(Links.DONATE) },
                    headlineContent = { Text("Donate") },
                    supportingContent = { Text("Support development") }
                )
            }

            if (distribution != Distribution.UNKNOWN) Card(Modifier.fillMaxWidth()) {
                SectionHeader("About")
                if (distribution == Distribution.PLAY) {
                ListItem(
                    colors = settingsColors(),
                    leadingContent = { Icon(painterResource(R.drawable.ic_star), null) },
                    modifier = Modifier.clickable { context.openPlayListing() },
                    headlineContent = { Text(stringResource(R.string.rate_play)) },
                    supportingContent = { Text(stringResource(R.string.rate_play_note)) }
                )
                } else {
            ListItem(
                colors = settingsColors(),
                leadingContent = { Icon(painterResource(R.drawable.ic_link), null) },
                modifier = Modifier.clickable { context.openLink(Links.GITHUB) },
                headlineContent = { Text(stringResource(R.string.github_source)) },
                supportingContent = { Text("GitHub") }
            )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                ListItem(
                    colors = settingsColors(),
                    leadingContent = { Icon(painterResource(R.drawable.ic_star), null) },
                    modifier = Modifier.clickable { context.openLink(Links.GITHUB) },
                    headlineContent = { Text(stringResource(R.string.github_star)) }
                )
                }
            }
        }
    }
}

@Composable
private fun LargeWidgetSettings(refreshKey: Int) {
    val context = LocalContext.current.applicationContext
    var preferences by remember(context) { mutableStateOf(WidgetPreferences.load(context)) }
    val sdAvailable by produceState(false, context, refreshKey) {
        value = withContext(Dispatchers.IO) {
            runCatching { StorageRepository(context).removableSpace().isNotEmpty() }.getOrDefault(false)
        }
    }
    fun update(next: WidgetPreferences) {
        preferences = next
        next.save(context)
    }
    Card(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.widget_settings_title))
        WidgetToggle(R.string.widget_settings_chart, preferences.chart) { update(preferences.copy(chart = it)) }
        WidgetToggle(R.string.widget_settings_storage, preferences.storage) { update(preferences.copy(storage = it)) }
        WidgetToggle(R.string.widget_settings_internal, preferences.internal, preferences.storage) {
            update(preferences.copy(internal = it))
        }
        if (sdAvailable) WidgetToggle(R.string.widget_settings_sd, preferences.sd, preferences.storage) {
            update(preferences.copy(sd = it))
        }
    }
}

@Composable
private fun WidgetToggle(label: Int, checked: Boolean, enabled: Boolean = true, onToggle: (Boolean) -> Unit) {
    ListItem(
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onToggle),
        colors = settingsColors(),
        headlineContent = { Text(stringResource(label)) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) }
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
            options.forEach { option -> DropdownMenuItem(text = { Text(stringResource(label(option))) },
                onClick = { open = false; onChange(option) }) }
        }
    }
}

@Composable
private fun settingsColors() = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 4.dp)
    )
}
