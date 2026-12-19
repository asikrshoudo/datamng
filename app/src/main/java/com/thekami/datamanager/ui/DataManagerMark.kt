package com.thekami.datamanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R

/** Tint the same bird silhouette Android uses for themed launcher icons, without raster assets. */
@Composable
internal fun DataManagerMark() {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(44.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_dm_monochrome), contentDescription = null,
            modifier = Modifier.size(44.dp), tint = colors.onPrimaryContainer)
    }
}
