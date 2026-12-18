package com.thekami.datamanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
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

internal data class WidgetData(
    val today: NetworkUsage? = null,
    val history: List<Long?>? = null,
    val internal: VolumeSpace? = null,
    val sd: VolumeSpace? = null,
    val measuredAt: Long? = null
)

open class UsageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = enqueue(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        enqueue(context)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            REFRESH -> enqueue(context, manual = true)
            RELOAD -> enqueue(context)
            else -> super.onReceive(context, intent)
        }
    }

    private fun enqueue(context: Context, manual: Boolean = false) {
        val started = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (manual && (running || started - lastManual < MANUAL_INTERVAL)) return
            if (running) {
                rerender = true
                return
            }
            running = true
            if (manual) lastManual = started
        }
        val pending = goAsync()
        val app = context.applicationContext
        worker.execute {
            try {
                render(app, manual, started + WORK_BUDGET)
                // A resize or settings change during the read must not leave a stale layout.
                while (synchronized(lock) {
                        if (rerender) {
                            rerender = false
                            true
                        } else {
                            running = false
                            false
                        }
                    }) {
                    render(app, false, started + WORK_BUDGET)
                }
            } catch (e: RuntimeException) {
                Log.w("UsageWidget", "Unable to refresh widgets", e)
                synchronized(lock) { running = false; rerender = false }
            } finally {
                pending?.finish()
            }
        }
    }

    private fun render(context: Context, manual: Boolean, deadline: Long) {
        val manager = AppWidgetManager.getInstance(context)
        val targets = providers.flatMap { (provider, preset) ->
            manager.getAppWidgetIds(ComponentName(context, provider)).map { id ->
                id to WidgetBounds(manager.getAppWidgetOptions(id), preset)
            }
        }.toMap()
        if (targets.isEmpty()) return
        val prefs = WidgetPreferences.load(context)
        val large = targets.values.any { it.hasLarge() }
        val caps = Capabilities(context)
        val allowed = caps.hasUsageAccess()
        val now = System.currentTimeMillis()
        val today = UsagePeriod.TODAY.range(now)
        val elapsed = SystemClock.elapsedRealtime()
        val request = Request(today.start, TimeZone.getDefault().id, allowed, large && prefs.chart && allowed,
            large && prefs.storage && prefs.internal, large && prefs.storage && prefs.sd)
        val previous = cache?.takeIf { it.request.day == request.day && it.request.zone == request.zone && it.request.allowed == allowed }
        if (manual) publish(context, manager, targets, prefs, previous?.data ?: WidgetData(), refreshing = true)

        val fresh = previous?.takeIf { !manual && elapsed - it.elapsed < CACHE_INTERVAL }
        val data = if (fresh != null && fresh.request == request) {
            fresh.data
        } else {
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
        publish(context, manager, targets, WidgetPreferences.load(context), data, refreshing = false)
    }

    private fun publish(context: Context, manager: AppWidgetManager, targets: Map<Int, WidgetBounds>,
        prefs: WidgetPreferences, data: WidgetData, refreshing: Boolean) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), FLAGS)
        val refresh = PendingIntent.getBroadcast(context, 1, Intent(context, UsageWidget::class.java).setAction(REFRESH), FLAGS)
        val renderer = WidgetRenderer(context, prefs, data, open, refresh, refreshing)
        targets.forEach { (id, bounds) ->
            try {
                manager.updateAppWidget(id, bounds.views(renderer))
            } catch (e: RuntimeException) {
                Log.w("UsageWidget", "Unable to update widget $id", e)
            }
        }
    }

    private data class Request(val day: Long, val zone: String, val allowed: Boolean, val chart: Boolean,
        val internal: Boolean, val sd: Boolean)
    private data class Cache(val request: Request, val elapsed: Long, val data: WidgetData)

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
        private var rerender = false
        private var lastManual = -MANUAL_INTERVAL
        private var cache: Cache? = null // Worker thread only.
        private val providers = listOf(
            UsageWidget::class.java to WidgetSize.SMALL,
            MediumUsageWidget::class.java to WidgetSize.MEDIUM,
            LargeUsageWidget::class.java to WidgetSize.LARGE
        )

        fun requestUpdate(context: Context) {
            val component = ComponentName(context, UsageWidget::class.java)
            val manager = AppWidgetManager.getInstance(context)
            if (providers.any { (provider, _) -> manager.getAppWidgetIds(ComponentName(context, provider)).isNotEmpty() }) {
                context.sendBroadcast(Intent(RELOAD).setComponent(component))
            }
        }
    }
}

class MediumUsageWidget : UsageWidget()
class LargeUsageWidget : UsageWidget()

private class WidgetBounds(private val options: Bundle, preset: WidgetSize) {
    private val defaultWidth = if (preset == WidgetSize.SMALL) 110 else 220
    private val defaultHeight = if (preset == WidgetSize.LARGE) 220 else 96
    private fun bound(key: String, fallback: Int) = options.getInt(key).takeIf { it > 0 }?.toFloat() ?: fallback.toFloat()
    val portrait = SizeF(bound(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultWidth),
        bound(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, defaultHeight))
    val landscape = SizeF(bound(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, defaultWidth),
        bound(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultHeight))

    @Suppress("DEPRECATION")
    val sizes = if (Build.VERSION.SDK_INT >= 31) {
        options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
            .filter { it.width > 0 && it.height > 0 }.distinct().take(16)
    } else emptyList()

    fun hasLarge() = sizes.ifEmpty { listOf(portrait, landscape) }.any { widgetSize(it.width, it.height) == WidgetSize.LARGE }

    fun views(renderer: WidgetRenderer): RemoteViews = when {
        Build.VERSION.SDK_INT >= 31 && sizes.isNotEmpty() -> RemoteViews(sizes.associateWith(renderer::views))
        portrait == landscape -> renderer.views(portrait)
        else -> RemoteViews(renderer.views(landscape), renderer.views(portrait))
    }
}
