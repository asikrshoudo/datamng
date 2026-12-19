package com.thekami.datamanager.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thekami.datamanager.R
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.dailyRanges
import com.thekami.datamanager.ui.StateCard
import com.thekami.datamanager.ui.DashboardTopBar
import com.thekami.datamanager.ui.ListMaxWidth
import com.thekami.datamanager.ui.LoadingSkeleton
import com.thekami.datamanager.ui.StatRow
import com.thekami.datamanager.ui.UsageAccessCard
import com.thekami.datamanager.ui.formatUsage
import com.thekami.datamanager.ui.charts.UsagePoint
import com.thekami.datamanager.ui.charts.UsageTrend
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private data class Day(val start: Long, val usage: NetworkUsage)

private enum class Network(val label: Int) {
    ALL(R.string.usage_reported), WIFI(R.string.usage_wifi), MOBILE(R.string.usage_mobile);

    fun bytes(usage: NetworkUsage): Long? = when (this) {
        ALL -> usage.reported?.total
        WIFI -> usage.wifi?.total
        MOBILE -> usage.mobile?.total
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(refreshKey: Int, details: Boolean, showDetails: (Boolean) -> Unit) {
    val context = LocalContext.current.applicationContext
    val capabilities = remember(context) { Capabilities(context) }
    val stats = remember(context) { NetStatsRepository(context, capabilities) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    var retry by remember { mutableIntStateOf(0) }
    var network by rememberSaveable { mutableStateOf(Network.ALL) }
    val allowed = remember(refreshKey, retry) { capabilities.hasUsageAccess() }
    fun labelFor(choice: Network) = if (choice == Network.MOBILE && capabilities.needsPhoneStateForMobile) {
        R.string.usage_mobile_default
    } else choice.label
    val history by produceState<List<Day>?>(null, Triple(days, refreshKey, retry)) {
        value = null
        if (allowed) value = withContext(Dispatchers.IO) {
            dailyRanges(days, System.currentTimeMillis()).map { range ->
                ensureActive()
                Day(range.start, stats.usage(range))
            }
        }
    }
    val records = history
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }
    val overviewList = rememberLazyListState()
    val detailsList = rememberLazyListState()
    Scaffold(topBar = { DashboardTopBar(
        title = stringResource(if (details) R.string.history_day_details else R.string.nav_history),
        navigationIcon = {
            if (details) IconButton(onClick = { showDetails(false) }) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
        }
    ) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).wrapContentWidth().widthIn(max = ListMaxWidth).fillMaxWidth(),
            state = if (details) detailsList else overviewList,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!allowed) item { UsageAccessCard() } else if (details) {
                if (records == null) item { LoadingSkeleton(rows = 4) }
                else {
                    item { Text(stringResource(labelFor(network)), style = MaterialTheme.typography.titleMedium) }
                    items(records.asReversed(), key = { it.start }) { day ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                HistoryDayRow(day, dateFormat, network)
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(stringResource(R.string.history_daily), style = MaterialTheme.typography.titleLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(days == 7, { days = 7 }, { Text(stringResource(R.string.usage_last_seven_days)) }, shape = RoundedCornerShape(14.dp))
                                FilterChip(days == 30, { days = 30 }, { Text(stringResource(R.string.usage_last_thirty_days)) }, shape = RoundedCornerShape(14.dp))
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Network.entries.forEach { choice ->
                                    FilterChip(network == choice, { network = choice }, { Text(stringResource(labelFor(choice))) })
                                }
                            }
                        }
                    }
                }
                when {
                    records == null -> item { LoadingSkeleton(rows = 2, chart = true) }
                    records.none { network.bytes(it.usage) != null } -> item {
                        StateCard(stringResource(R.string.no_usage_title), stringResource(R.string.history_no_records),
                            stringResource(R.string.retry)) { retry++ }
                    }
                    else -> {
                        item {
                            UsageTrend(
                                records.map { UsagePoint(dateFormat.format(Date(it.start)), network.bytes(it.usage)) },
                                stringResource(labelFor(network))
                            )
                        }
                        item {
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    Text(stringResource(R.string.history_day_details), style = MaterialTheme.typography.titleMedium)
                                     val visible = records.asReversed().take(3)
                                    visible.forEachIndexed { index, day ->
                                        if (index > 0) HorizontalDivider()
                                         HistoryDayRow(day, dateFormat, network)
                                    }
                                     if (records.size > 3) TextButton(onClick = { showDetails(true) }) {
                                         Text(stringResource(R.string.history_show_all, records.size))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDayRow(day: Day, dateFormat: DateFormat, network: Network) {
    val bytes = network.bytes(day.usage)
    val value = formatUsage(bytes)
    StatRow(dateFormat.format(Date(day.start)), if (bytes != null && network == Network.ALL && !day.usage.isComplete) {
        stringResource(R.string.history_partial_value, value)
    } else value)
}
