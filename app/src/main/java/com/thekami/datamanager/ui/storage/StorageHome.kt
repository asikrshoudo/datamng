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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.thekami.datamanager.R
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.ui.ContentMaxWidth
import com.thekami.datamanager.ui.formatUsage

@Composable
internal fun StorageHome(
    snapshot: Spaces?,
    appBytes: Long?,
    modifier: Modifier = Modifier,
    openDetail: (String) -> Unit,
    openApps: () -> Unit
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize().padding(horizontal = 16.dp)) {
            val wide = maxWidth >= 620.dp
            val gap = 12.dp
            val colors = MaterialTheme.colorScheme
            val drives: @Composable (Modifier) -> Unit = { driveModifier ->
                Column(driveModifier, verticalArrangement = Arrangement.spacedBy(gap)) {
                    VolumeOverviewCard(snapshot?.internal, stringResource(R.string.storage_internal), R.drawable.ic_phone_storage,
                        snapshot == null, colors.primaryContainer, colors.onPrimaryContainer) { openDetail("internal") }
                    snapshot?.removable?.forEach { drive ->
                        VolumeOverviewCard(drive, drive.name ?: stringResource(R.string.storage_removable), R.drawable.ic_sd_storage,
                            false, colors.secondaryContainer, colors.onSecondaryContainer) { openDetail(drive.id) }
                    }
                }
            }
            // When everything fits, the scroll range is zero; short windows or larger text can still reach every card.
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(gap)) {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        drives(Modifier.weight(1f))
                        StorageTiles(appBytes, snapshot, openApps, { openDetail("media") }, Modifier.weight(1f))
                    }
                } else {
                    drives(Modifier.fillMaxWidth())
                    StorageTiles(appBytes, snapshot, openApps, { openDetail("media") }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun VolumeOverviewCard(volume: VolumeSpace?, title: String, @DrawableRes icon: Int, loading: Boolean,
    container: Color, content: Color, onOpen: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).background(content.copy(alpha = 0.10f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(20.dp))
                }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                StorageArrow()
            }
            when {
                volume != null -> {
                    Text(stringResource(R.string.storage_free_summary, formatUsage(volume.available)),
                        style = MaterialTheme.typography.headlineMedium)
                    LinearProgressIndicator(progress = { (volume.used.toDouble() / volume.total).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp), color = content,
                        trackColor = content.copy(alpha = 0.18f))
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
private fun StorageTiles(appBytes: Long?, snapshot: Spaces?, openApps: () -> Unit, openMedia: () -> Unit, modifier: Modifier) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StorageTile(R.string.storage_apps, R.drawable.ic_android_head, Modifier.weight(1f).fillMaxHeight(), openApps) {
            Text(formatUsage(appBytes), style = MaterialTheme.typography.titleMedium)
            if (appBytes != null) Text(stringResource(R.string.storage_measured_apps), style = MaterialTheme.typography.bodyMedium)
        }
        StorageTile(R.string.storage_files, R.drawable.ic_media_storage, Modifier.weight(1f).fillMaxHeight(), openMedia) {
            val media = snapshot?.media
            listOf(R.string.storage_images to media?.images, R.string.storage_videos to media?.videos,
                R.string.storage_audio to media?.audio).forEach { (label, bytes) ->
                Text(stringResource(R.string.storage_category_size, stringResource(label), formatUsage(bytes)),
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StorageTile(title: Int, @DrawableRes icon: Int, modifier: Modifier, onOpen: () -> Unit,
    content: @Composable () -> Unit) {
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
            content()
        }
    }
}

@Composable
private fun StorageArrow() {
    Icon(painterResource(R.drawable.ic_chevron_forward), null, Modifier.size(20.dp))
}
