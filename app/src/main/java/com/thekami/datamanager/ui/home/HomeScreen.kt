package com.thekami.datamanager.ui.home

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.openLink
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.AdaptivePanels
import com.thekami.datamanager.ui.AppSamples
import com.thekami.datamanager.ui.ContentMaxWidth
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.UsageRows
import com.thekami.datamanager.ui.apps.AppIcon
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface HomeState {
    data object Loading : HomeState
    data object NeedsAccess : HomeState
    data class Ready(val usage: NetworkUsage) : HomeState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    refreshKey: Int,
    update: UpdateInfo?,
    period: UsagePeriod,
    onPeriodSelected: (UsagePeriod) -> Unit,
    appSamples: AppSamples,
    onPhonePermissionChanged: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApp: (Int) -> Unit
) {
    val context = LocalContext.current
    val capabilities = remember { Capabilities(context) }
    val repository = remember { NetStatsRepository(context, capabilities) }

    var permissionTick by remember { mutableIntStateOf(0) }
    val phoneStateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissionTick++; onPhonePermissionChanged() }

    var state by remember(period) { mutableStateOf<HomeState>(HomeState.Loading) }

    LaunchedEffect(period, refreshKey, permissionTick) {
        state = if (!capabilities.hasUsageAccess()) {
            HomeState.NeedsAccess
        } else {
            HomeState.Ready(withContext(Dispatchers.IO) { repository.usage(period) })
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_overview)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.settings)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (state != HomeState.NeedsAccess) {
                PeriodPicker(period, onPeriodSelected)
                Spacer(Modifier.height(12.dp))
            }

            when (val s = state) {
                HomeState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                HomeState.NeedsAccess -> UsageAccessCard()

                is HomeState.Ready -> {
                    if (s.usage.reported == null) {
                        StateCard(stringResource(R.string.no_usage_title), stringResource(R.string.no_device_usage),
                            stringResource(R.string.retry)) { permissionTick++ }
                    } else AdaptivePanels(
                        first = { modifier ->
                            Column(modifier) {
                                UsageSummary(s.usage, period)
                                TopApps(appSamples, onOpenApp)
                            }
                        },
                        second = { modifier -> Column(modifier) {
                            UsageBreakdown(s.usage)
                            ShareUsage(s.usage, period)
                        } }
                    )
                    if (s.usage.mobile == null && capabilities.needsPhoneStateForMobile &&
                        !capabilities.hasPhoneState()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                        }) { Text(stringResource(R.string.show_mobile_data)) }
                    }
                }
            }
            if (update != null) {
                Spacer(Modifier.height(20.dp))
                UpdateCard(update) { context.openLink(update.url) }
            }
        }
        }
    }
}

@Composable
private fun TopApps(samples: AppSamples, onOpenApp: (Int) -> Unit) {
    val apps = remember(samples) {
        (samples as? AppSamples.Ready)?.apps.orEmpty()
            .filter { (it.usage.reported?.total ?: 0L) > 0L }
            .sortedByDescending { it.usage.reported?.total }.take(3)
    }
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.top_visible_apps), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    if (apps.isEmpty()) {
        if (samples == AppSamples.Loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        else Text(stringResource(R.string.no_top_apps), style = MaterialTheme.typography.bodyMedium)
    } else Card(Modifier.fillMaxWidth()) {
        apps.forEachIndexed { index, app ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.apps.first())
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.titleMedium)
                    Text(formatUsage(app.usage.reported?.total), style = MaterialTheme.typography.bodyMedium)
                    if (!app.usage.isComplete) Text(stringResource(R.string.usage_reported), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { onOpenApp(app.uid) }) { Text(stringResource(R.string.app_view)) }
            }
        }
    }
}

@Composable
internal fun PeriodPicker(selected: UsagePeriod, onPeriodSelected: (UsagePeriod) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        UsagePeriod.entries.forEach { period ->
            FilterChip(
                selected = period == selected,
                onClick = { onPeriodSelected(period) },
                shape = RoundedCornerShape(14.dp),
                label = { Text(stringResource(period.label), maxLines = 1) }
            )
        }
    }
}

@Composable
private fun UsageSummary(usage: NetworkUsage, period: UsagePeriod) {
    val reported = usage.reported
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(period.label), style = MaterialTheme.typography.labelLarge)
            val title = if (usage.isComplete) R.string.usage_total else R.string.usage_reported
            Text(formatUsage(reported?.total), style = MaterialTheme.typography.displayMedium)
            Text(stringResource(title), style = MaterialTheme.typography.bodyMedium)
            val wifi = usage.wifi?.total
            val mobile = usage.mobile?.total
            if (wifi != null && mobile != null && wifi + mobile > 0L) {
                val share = (wifi.toDouble() / (wifi + mobile)).toFloat()
                LinearProgressIndicator(
                    progress = { share },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                )
                val percent = java.text.NumberFormat.getPercentInstance().format(share.toDouble())
                Text(stringResource(R.string.wifi_share, percent), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun UsageBreakdown(usage: NetworkUsage) {
    Text(stringResource(R.string.usage_breakdown), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            UsageRows(usage)
        }
    }
    if (!usage.isComplete) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.usage_partial_note), style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.usage_history_note), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ShareUsage(usage: NetworkUsage, period: UsagePeriod) {
    val context = LocalContext.current
    val mobileLabel = if (usage.mobileIsDefaultSubscriptionOnly) R.string.usage_mobile_default else R.string.usage_mobile
    val lines = listOf(
        stringResource(period.label),
        stringResource(R.string.usage_share_line, stringResource(if (usage.isComplete) R.string.usage_total else R.string.usage_reported), formatUsage(usage.reported?.total)),
        stringResource(R.string.usage_share_line, stringResource(R.string.usage_wifi), formatUsage(usage.wifi?.total)),
        stringResource(R.string.usage_share_line, stringResource(mobileLabel), formatUsage(usage.mobile?.total))
    )
    TextButton(onClick = {
        val report = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
        context.startActivity(Intent.createChooser(report, null))
    }) { Text(stringResource(R.string.share_usage)) }
}

@Composable
private fun UpdateCard(update: UpdateInfo, onDownload: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_available), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.update_version, update.versionName),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(onClick = onDownload) { Text(stringResource(R.string.update_download)) }
        }
    }
}
