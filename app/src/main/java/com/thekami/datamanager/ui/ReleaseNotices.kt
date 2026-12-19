package com.thekami.datamanager.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.Distribution
import com.thekami.datamanager.data.UpdateChecker

internal data class UpdateOffer(
    val distribution: Distribution,
    val versionCode: Long,
    val message: String,
    val actionLabel: String,
    val open: () -> Unit
)

@Composable
internal fun ReleaseNotices(offer: UpdateOffer?, showNotes: Boolean, onNotesClosed: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("release_notices", Context.MODE_PRIVATE) }
    val installed = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val currentCode = UpdateChecker.versionCode(installed)
    // Older builds did not record a version. Use package timestamps on that first run only.
    var seenCode by remember(prefs) {
        mutableLongStateOf(prefs.getLong("seen_version", if (installed.lastUpdateTime > installed.firstInstallTime) 0L else currentCode))
    }
    LaunchedEffect(prefs, currentCode) {
        if (seenCode == currentCode) prefs.edit().putLong("seen_version", currentCode).apply()
    }

    if (currentCode > seenCode || showNotes) {
        val notes = if (currentCode == context.resources.getInteger(R.integer.release_notes_version_code).toLong()) {
            stringArrayResource(R.array.release_notes)
        } else emptyArray()
        fun close() {
            seenCode = maxOf(seenCode, currentCode)
            prefs.edit().putLong("seen_version", seenCode).apply()
            onNotesClosed()
        }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text(stringResource(R.string.whats_new_version, installed.versionName.orEmpty())) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (notes.isEmpty()) Text(stringResource(R.string.release_notes_unavailable))
                    else notes.forEach { Text(stringResource(R.string.release_note_bullet, it)) }
                }
            },
            confirmButton = { TextButton(onClick = ::close) { Text(stringResource(android.R.string.ok)) } }
        )
    } else if (offer != null && offer.versionCode > currentCode) {
        val key = "notified_${offer.distribution.name}"
        var notifiedCode by remember(prefs, key) { mutableLongStateOf(prefs.getLong(key, 0L)) }
        if (offer.versionCode > notifiedCode) {
            fun dismiss() {
                notifiedCode = offer.versionCode
                prefs.edit().putLong(key, notifiedCode).apply()
            }
            AlertDialog(
                onDismissRequest = ::dismiss,
                title = { Text(stringResource(R.string.update_dialog_title)) },
                text = { Text(offer.message) },
                dismissButton = { TextButton(onClick = ::dismiss) { Text(stringResource(R.string.update_later)) } },
                confirmButton = {
                    TextButton(onClick = { dismiss(); offer.open() }) { Text(offer.actionLabel) }
                }
            )
        }
    }
}
