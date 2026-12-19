package com.thekami.datamanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.thekami.datamanager.MainActivity
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.NetworkUsage
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UsagePeriod
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.data.dailyRanges
import java.util.TimeZone
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class WidgetData(
    val today: NetworkUsage? = null,
    val history: List<Long?>? = null,
    val internal: VolumeSpace? = null,
    val sd: VolumeSpace? = null,
    val measuredAt: Long? = null
)

open class UsageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        changed()
        enqueue(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        enqueue(context, only = id)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetPreferences.remove(context, appWidgetIds)
        changed()
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        WidgetPreferences.restore(context, oldWidgetIds, newWidgetIds)
        changed()
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            REFRESH -> {
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) enqueue(context, manual = id)
            }
            RELOAD -> enqueue(context, only = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID).takeUnless { it == AppWidgetManager.INVALID_APPWIDGET_ID })
            Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_REMOVED,
            Intent.ACTION_MEDIA_BAD_REMOVAL -> enqueue(context, storageChanged = true)
            Intent.ACTION_LOCALE_CHANGED -> enqueue(context)
            else -> super.onReceive(context, intent)
        }
    }

    private fun enqueue(context: Context, manual: Int? = null, only: Int? = null, storageChanged: Boolean = false) {
        val started = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (manual != null && (running || started - lastManual < MANUAL_INTERVAL)) return
            if (running) {
                queued = if (only == null || queued?.all == true) Targets(all = true, storageChanged = storageChanged || queued?.storageChanged == true)
                    else Targets(ids = queued?.ids.orEmpty() + only)
                return
            }
            running = true
            if (manual != null) lastManual = started
        }
        val pending = goAsync()
        val app = context.applicationContext
        worker.execute {
            try {
                val deadline = started + WORK_BUDGET
                render(app, manual, only?.let { setOf(it) }, deadline, storageChanged)
                while (true) {
                    val next = synchronized(lock) {
                        val work = queued
                        queued = null
                        if (work == null) running = false
                        work
                    } ?: break
                    if (SystemClock.elapsedRealtime() >= deadline) {
                        // Release this broadcast's pending result before accepting another read.
                        synchronized(lock) { running = false; queued = null }
                        if (next.storageChanged) cache = null
                        requestUpdate(app)
                        break
                    }
                    render(app, null, next.ids.takeUnless { next.all }, deadline, next.storageChanged)
                }
            } catch (e: RuntimeException) {
                Log.w("UsageWidget", "Unable to refresh widgets", e)
                synchronized(lock) { running = false; queued = null }
            } finally {
                pending?.finish()
            }
        }
    }

    private fun render(context: Context, manual: Int?, only: Set<Int>?, deadline: Long, storageChanged: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val targets = activeWidgets(context)
        if (targets.isEmpty() || (manual != null && manual !in targets)) return
        val renderTargets = if (only == null) targets else targets.filterKeys { it in only }
        if (renderTargets.isEmpty()) return
        val large = targets.filterValues { it == WidgetSize.LARGE }.keys.map { WidgetPreferences.load(context, it) }
        val caps = Capabilities(context)
        val allowed = caps.hasUsageAccess()
        val now = System.currentTimeMillis()
        val today = UsagePeriod.TODAY.range(now)
        val elapsed = SystemClock.elapsedRealtime()
        val request = Request(today.start, TimeZone.getDefault().id, allowed, allowed && large.any { it.chart },
            large.any { it.storage && it.internal }, large.any { it.storage && it.sd })
        val previous = cache?.takeIf { it.request.day == request.day && it.request.zone == request.zone && it.request.allowed == allowed }
        if (manual != null) publish(context, manager, targets.filterKeys { it == manual }, previous?.data ?: WidgetData(), true)

        val fresh = previous?.takeIf { manual == null && elapsed - it.elapsed < CACHE_INTERVAL }
        val data = try {
            if (fresh != null && fresh.request == request && !storageChanged) fresh.data else {
                val storage = StorageRepository(context)
                val internal = if (request.internal) runCatching { storage.internalSpace() }.getOrNull() else null
                val sd = if (request.sd) runCatching { storage.removableSpace().firstOrNull() }.getOrNull() else null
                val stats = if (allowed) runCatching { NetStatsRepository(context, caps) }.getOrNull() else null
                val usage = if (today.start < today.end) stats?.usage(today) else null
                val history = if (request.chart) fresh?.data?.history ?: run {
                    val values = dailyRanges(7, now).map { range ->
                        val day = if (range.start == today.start) usage
                        else if (SystemClock.elapsedRealtime() < deadline) stats?.usage(range) else null
                        day?.takeIf { it.isComplete }?.reported?.total
                    }
                    // At the exact start of a day, dailyRanges omits the zero-length window.
                    if (values.size < 7) values + List(7 - values.size) { null } else values
                } else null
                WidgetData(usage, history, internal, sd, now.takeIf { usage?.reported != null || internal != null || sd != null })
                    .also { cache = Cache(request, elapsed, it) }
            }
        } catch (e: RuntimeException) {
            Log.w("UsageWidget", "Measurements unavailable", e)
            (previous?.data ?: WidgetData()).let { if (storageChanged) it.copy(sd = null) else it }
        }
        publish(context, manager, renderTargets, data, refreshing = false)
    }

    private fun publish(context: Context, manager: AppWidgetManager, targets: Map<Int, WidgetSize>,
        data: WidgetData, refreshing: Boolean) {
        fun open(action: String) = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS)
        val overview = open(MainActivity.WIDGET_OVERVIEW)
        val history = open(MainActivity.WIDGET_HISTORY)
        val storage = open(MainActivity.WIDGET_STORAGE)
        targets.forEach { (id, size) ->
            try {
                val refresh = PendingIntent.getBroadcast(context, id, Intent(context, UsageWidget::class.java).setAction(REFRESH)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), FLAGS)
                val renderer = WidgetRenderer(context, WidgetPreferences.load(context, id), data, overview,
                    refresh, refreshing, history, storage)
                manager.updateAppWidget(id, renderer.views(size, manager.getAppWidgetOptions(id)))
            } catch (e: RuntimeException) {
                Log.w("UsageWidget", "Unable to update widget $id", e)
            }
        }
    }

    private data class Request(val day: Long, val zone: String, val allowed: Boolean, val chart: Boolean,
        val internal: Boolean, val sd: Boolean)
    private data class Cache(val request: Request, val elapsed: Long, val data: WidgetData)
    private data class Targets(val all: Boolean = false, val ids: Set<Int> = emptySet(), val storageChanged: Boolean = false)

    companion object {
        private const val REFRESH = "com.thekami.datamanager.widget.REFRESH"
        private const val RELOAD = "com.thekami.datamanager.widget.RELOAD"
        private val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private const val MANUAL_INTERVAL = 15_000L
        private const val CACHE_INTERVAL = 30_000L
        private const val WORK_BUDGET = 6_000L
        private val lock = Any()
        private val worker = Executors.newSingleThreadExecutor()
        private var running = false
        private var queued: Targets? = null
        private var lastManual = -MANUAL_INTERVAL
        private var cache: Cache? = null // Worker thread only.
        private val providers = listOf(
            UsageWidget::class.java to WidgetSize.SMALL,
            MediumUsageWidget::class.java to WidgetSize.MEDIUM,
            LargeUsageWidget::class.java to WidgetSize.LARGE
        )

        private val revisions = MutableStateFlow(0)
        internal val changes = revisions.asStateFlow()
        private fun changed() = revisions.update { it + 1 }

        internal fun activeWidgets(context: Context): Map<Int, WidgetSize> {
            val manager = AppWidgetManager.getInstance(context)
            return providers.flatMap { (provider, preset) ->
                manager.getAppWidgetIds(ComponentName(context, provider)).map { it to preset }
            }.toMap()
        }

        internal fun requestUpdate(context: Context, id: Int? = null) {
            val active = activeWidgets(context)
            if (active.isNotEmpty() && (id == null || id in active)) {
                val intent = Intent(context, UsageWidget::class.java).setAction(RELOAD)
                if (id != null) intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                context.sendBroadcast(intent)
            }
        }
    }
}

class MediumUsageWidget : UsageWidget()
class LargeUsageWidget : UsageWidget()
