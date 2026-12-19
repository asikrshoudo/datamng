package com.thekami.datamanager.ui.storage

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.ui.ContentMaxWidth
import com.thekami.datamanager.ui.formatUsage

@Composable
internal fun StorageHome(
    snapshot: Spaces?,
    listedApps: Int?,
    modifier: Modifier = Modifier,
    openDetail: (String) -> Unit,
    openApps: () -> Unit
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize().padding(horizontal = 16.dp)) {
            val wide = maxWidth >= 620.dp
            val gap = 12.dp
            // When everything fits, the scroll range is zero; short windows or larger text can still reach every card.
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(gap)) {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        InternalStorageCard(snapshot?.internal, snapshot == null, Modifier.weight(1f)) { openDetail("internal") }
                        StorageTiles(listedApps, snapshot, openApps, { openDetail("media") }, Modifier.weight(1f))
                    }
                } else {
                    InternalStorageCard(snapshot?.internal, snapshot == null, Modifier.fillMaxWidth()) { openDetail("internal") }
                    StorageTiles(listedApps, snapshot, openApps, { openDetail("media") }, Modifier.fillMaxWidth())
                }
                snapshot?.removable?.forEach { drive ->
                    RemovableStorageCard(drive) { openDetail(drive.id) }
                }
            }
        }
    }
}

@Composable
private fun InternalStorageCard(volume: VolumeSpace?, loading: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onOpen, modifier = modifier, shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_phone_storage), null)
                Text(stringResource(R.string.storage_internal), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                StorageArrow()
            }
            when {
                volume != null -> {
                    Text(stringResource(R.string.storage_free_summary, formatUsage(volume.available)),
                        style = MaterialTheme.typography.headlineMedium)
                    LinearProgressIndicator(progress = { (volume.used.toDouble() / volume.total).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp), color = colors.onPrimaryContainer,
                        trackColor = colors.onPrimaryContainer.copy(alpha = 0.18f))
                    Text(stringResource(R.string.storage_used_of_capacity, formatUsage(volume.used), formatUsage(volume.total)),
                        style = MaterialTheme.typography.bodyMedium)
                }
                loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                else -> Text(stringResource(R.string.usage_unavailable), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StorageTiles(listedApps: Int?, snapshot: Spaces?, openApps: () -> Unit, openMedia: () -> Unit, modifier: Modifier) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StorageTile(R.string.storage_apps, R.drawable.ic_android_head,
            listedApps?.let { pluralStringResource(R.plurals.storage_listed_apps, it, it) },
            Modifier.weight(1f).fillMaxHeight(), openApps)
        StorageTile(R.string.storage_categories, R.drawable.ic_media_storage,
            snapshot?.media?.let { formatUsage(it.images + it.videos + it.audio) },
            Modifier.weight(1f).fillMaxHeight(), openMedia)
    }
}

@Composable
private fun StorageTile(title: Int, @DrawableRes icon: Int, value: String?, modifier: Modifier, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onOpen, modifier = modifier, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(colors.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(20.dp), tint = colors.onSecondaryContainer)
                }
                StorageArrow()
            }
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun RemovableStorageCard(volume: VolumeSpace, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_sd_storage), null, tint = colors.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(volume.name ?: stringResource(R.string.storage_removable), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.storage_free_summary, formatUsage(volume.available)), style = MaterialTheme.typography.bodyMedium)
            }
            StorageArrow()
        }
    }
}

@Composable
private fun StorageArrow() {
    Icon(painterResource(R.drawable.ic_chevron_forward), null, Modifier.size(20.dp))
}
