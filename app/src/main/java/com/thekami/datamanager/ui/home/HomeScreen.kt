package com.thekami.datamanager.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.TodayUsage
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.openLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface HomeState {
    data object Loading : HomeState
    data object NeedsAccess : HomeState
    data class Ready(val usage: TodayUsage) : HomeState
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

    var state by remember { mutableStateOf<HomeState>(HomeState.Loading) }

    LaunchedEffect(refreshKey, permissionTick) {
        state = if (!capabilities.hasUsageAccess()) {
            HomeState.NeedsAccess
        } else {
            HomeState.Ready(withContext(Dispatchers.IO) { repository.today() })
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data Manager") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            if (update != null) {
                UpdateCard(update) { context.openLink(update.url) }
                Spacer(Modifier.height(16.dp))
            }

            when (val s = state) {
                HomeState.Loading -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator() }

                HomeState.NeedsAccess -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Usage access needed", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Data Manager reads network statistics stored on your device. Nothing leaves your phone.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Open settings") }
                }

                is HomeState.Ready -> {
                    val wifi = s.usage.wifi
                    val mobile = s.usage.mobile
                    val download = (wifi?.download ?: 0L) + (mobile?.download ?: 0L)
                    val upload = (wifi?.upload ?: 0L) + (mobile?.upload ?: 0L)

                    Text("Today", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(Modifier.padding(24.dp)) {
                            Text("Total", style = MaterialTheme.typography.labelLarge)
                            Text(
                                format(context, download + upload),
                                style = MaterialTheme.typography.displaySmall
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            if (wifi != null) StatRow("Wi-Fi", format(context, wifi.total))
                            if (mobile != null) StatRow("Mobile data", format(context, mobile.total))
                            StatRow("Download", format(context, download))
                            StatRow("Upload", format(context, upload))
                        }
                    }
                    if (mobile == null && capabilities.needsPhoneStateForMobile &&
                        !capabilities.hasPhoneState()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                        }) { Text("Show mobile data") }
                    }
                }
            }
        }
    }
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
                Text("Update available", style = MaterialTheme.typography.titleSmall)
                Text("v${update.versionName}", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onDownload) { Text("Download") }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

private fun format(context: Context, bytes: Long): String =
    Formatter.formatFileSize(context, bytes)
