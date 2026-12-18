package com.thekami.datamanager.ui.home

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface HomeState {
    data object Loading : HomeState
    data object NeedsAccess : HomeState
    data class Ready(val usage: NetworkUsage) : HomeState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    refreshKey: Int,
    update: UpdateInfo?,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val capabilities = remember { Capabilities(context) }
    val repository = remember { NetStatsRepository(context, capabilities) }

    var permissionTick by remember { mutableIntStateOf(0) }
    val phoneStateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissionTick++ }

    var period by rememberSaveable { mutableStateOf(UsagePeriod.TODAY) }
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
                title = { Text(stringResource(R.string.app_name)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            if (update != null) {
                UpdateCard(update) { context.openLink(update.url) }
                Spacer(Modifier.height(16.dp))
            }

            if (state != HomeState.NeedsAccess) {
                PeriodPicker(period, onPeriodSelected = { period = it })
                Spacer(Modifier.height(8.dp))
            }

            when (val s = state) {
                HomeState.Loading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator() }

                HomeState.NeedsAccess -> Column(Modifier.padding(vertical = 24.dp)) {
                    Text(
                        stringResource(R.string.usage_access_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.usage_access_explanation),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text(stringResource(R.string.open_settings)) }
                }

                is HomeState.Ready -> {
                    UsageSummary(s.usage)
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
        }
    }
}

@Composable
private fun PeriodPicker(selected: UsagePeriod, onPeriodSelected: (UsagePeriod) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        UsagePeriod.entries.forEach { period ->
            val label = when (period) {
                UsagePeriod.TODAY -> R.string.usage_today
                UsagePeriod.YESTERDAY -> R.string.usage_yesterday
                UsagePeriod.LAST_SEVEN_DAYS -> R.string.usage_last_seven_days
            }
            FilterChip(
                selected = period == selected,
                onClick = { onPeriodSelected(period) },
                label = { Text(stringResource(label)) }
            )
        }
    }
}

@Composable
private fun UsageSummary(usage: NetworkUsage) {
    val reported = usage.reported
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(Modifier.padding(24.dp)) {
            val title = if (usage.isComplete) R.string.usage_total else R.string.usage_reported
            Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
            Text(formatUsage(reported?.total), style = MaterialTheme.typography.displaySmall)
        }
    }
    Spacer(Modifier.height(16.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            val mobileLabel = if (usage.mobileIsDefaultSubscriptionOnly && usage.mobile != null) {
                R.string.usage_mobile_default
            } else {
                R.string.usage_mobile
            }
            StatRow(stringResource(R.string.usage_wifi), formatUsage(usage.wifi?.total))
            StatRow(stringResource(mobileLabel), formatUsage(usage.mobile?.total))
            StatRow(stringResource(R.string.usage_download), formatUsage(reported?.download))
            StatRow(stringResource(R.string.usage_upload), formatUsage(reported?.upload))
        }
    }
    if (reported != null && !usage.isComplete) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.usage_partial_note), style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.usage_history_note), style = MaterialTheme.typography.bodySmall)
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
            Column {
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

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun formatUsage(bytes: Long?): String = if (bytes == null) {
    stringResource(R.string.usage_unavailable)
} else {
    Formatter.formatFileSize(LocalContext.current, bytes)
}
