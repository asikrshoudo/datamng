package com.thekami.datamanager.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.Links
import com.thekami.datamanager.R
import com.thekami.datamanager.data.UpdateChecker
import com.thekami.datamanager.data.UpdateInfo
import com.thekami.datamanager.data.UpdateResult
import com.thekami.datamanager.openLink
import com.thekami.datamanager.ui.ListMaxWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fromPlay = remember { UpdateChecker.installedFromPlay(context) }
    var status by remember { mutableStateOf<String?>(null) }
    var available by remember { mutableStateOf<UpdateInfo?>(null) }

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
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Updates")
            ListItem(
                headlineContent = { Text("Version") },
                supportingContent = { Text(UpdateChecker.currentVersionName(context)) }
            )
            if (fromPlay) {
                ListItem(
                    headlineContent = { Text("Updates") },
                    supportingContent = { Text("Managed by Google Play") }
                )
            } else {
                val s = status
                ListItem(
                    modifier = Modifier.clickable {
                        status = "Checking..."
                        available = null
                        scope.launch {
                            when (val r = withContext(Dispatchers.IO) {
                                UpdateChecker.checkGitHub(context)
                            }) {
                                is UpdateResult.Available -> {
                                    available = r.info
                                    status = "Version ${r.info.versionName} is available"
                                }
                                UpdateResult.UpToDate -> status = "You are on the latest version"
                                UpdateResult.Failed -> status = "Could not check. Check your connection."
                            }
                        }
                    },
                    headlineContent = { Text("Check for updates") },
                    supportingContent = if (s != null) ({ Text(s) }) else null
                )
                available?.let { info ->
                    ListItem(
                        modifier = Modifier.clickable { context.openLink(info.url) },
                        headlineContent = { Text("Download v${info.versionName}") },
                        supportingContent = { Text("Opens the GitHub release page") }
                    )
                }
            }

            if (community.isNotEmpty()) {
                SectionHeader("Community")
                community.forEach { (name, url) ->
                    ListItem(
                        modifier = Modifier.clickable { context.openLink(url) },
                        headlineContent = { Text(name) }
                    )
                }
            }

            if (Links.DONATE.isNotBlank()) {
                SectionHeader("Support")
                ListItem(
                    modifier = Modifier.clickable { context.openLink(Links.DONATE) },
                    headlineContent = { Text("Donate") },
                    supportingContent = { Text("Support development") }
                )
            }

            SectionHeader("About")
            ListItem(
                modifier = Modifier.clickable { context.openLink(Links.GITHUB) },
                headlineContent = { Text("Source code") },
                supportingContent = { Text("GitHub") }
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 4.dp)
    )
}
