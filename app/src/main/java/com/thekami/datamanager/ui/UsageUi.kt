package com.thekami.datamanager.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.UsagePeriod

@Composable
internal fun formatUsage(bytes: Long?): String = if (bytes == null) {
    stringResource(R.string.usage_unavailable)
} else {
    Formatter.formatFileSize(LocalContext.current, bytes)
}

internal val UsagePeriod.label: Int get() = when (this) {
    UsagePeriod.TODAY -> R.string.usage_today
    UsagePeriod.YESTERDAY -> R.string.usage_yesterday
    UsagePeriod.LAST_SEVEN_DAYS -> R.string.usage_last_seven_days
    UsagePeriod.THIS_MONTH -> R.string.usage_month
}

@Composable
internal fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
internal fun UsageRows(usage: NetworkUsage) {
    val reported = usage.reported
    StatRow(stringResource(R.string.usage_wifi), formatUsage(usage.wifi?.total))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    val mobile = if (usage.mobileIsDefaultSubscriptionOnly && usage.mobile != null) {
        R.string.usage_mobile_default
    } else R.string.usage_mobile
    StatRow(stringResource(mobile), formatUsage(usage.mobile?.total))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    StatRow(stringResource(R.string.usage_download), formatUsage(reported?.download))
    StatRow(stringResource(R.string.usage_upload), formatUsage(reported?.upload))
}

@Composable
internal fun StateCard(title: String, message: String, action: String? = null, onAction: () -> Unit = {}) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(message, style = MaterialTheme.typography.bodyMedium)
            if (action != null) Button(onClick = onAction) { Text(action) }
        }
    }
}

internal fun Context.openUsageAccess(): Boolean = try {
    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@Composable
internal fun UsageAccessCard() {
    val context = LocalContext.current
    StateCard(
        stringResource(R.string.usage_access_title),
        stringResource(R.string.usage_access_explanation),
        stringResource(R.string.open_settings)
    ) {
        if (!context.openUsageAccess()) {
            android.widget.Toast.makeText(context, R.string.usage_settings_unavailable, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}
