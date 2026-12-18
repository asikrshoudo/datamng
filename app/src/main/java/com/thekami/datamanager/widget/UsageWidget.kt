package com.thekami.datamanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.thekami.datamanager.MainActivity
import com.thekami.datamanager.R
import com.thekami.datamanager.data.AppUsageRepository
import com.thekami.datamanager.data.Capabilities
import com.thekami.datamanager.data.NetStatsRepository
import com.thekami.datamanager.data.StorageRepository
import com.thekami.datamanager.data.UsagePeriod
import java.util.concurrent.Executors

class UsageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context, manager, intArrayOf(id))

    private fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        executor.execute {
            try {
                val caps = Capabilities(context)
                val access = caps.hasUsageAccess()
                val stats = NetStatsRepository(context, caps)
                val sizes = ids.associateWith { manager.getAppWidgetOptions(it).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) }
                val usage = if (access) stats.usage(UsagePeriod.TODAY) else null
                val storage = if (sizes.values.any { it >= MEDIUM }) StorageRepository(context).internalSpace() else null
                val top = if (access && sizes.values.any { it >= LARGE }) {
                    AppUsageRepository(context, stats).usage(UsagePeriod.TODAY)
                        ?.maxByOrNull { it.usage.reported?.total ?: 0L }
                        ?.takeIf { (it.usage.reported?.total ?: 0L) > 0L }
                } else null
                val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                fun format(bytes: Long?) = bytes?.let { Formatter.formatShortFileSize(context, it) }
                    ?: context.getString(R.string.usage_unavailable)
                sizes.forEach { (id, height) ->
                    val views = RemoteViews(context.packageName, R.layout.widget_usage)
                    views.setOnClickPendingIntent(R.id.widget_root, open)
                    views.setTextViewText(R.id.widget_label, context.getString(
                        if (usage?.isComplete == true) R.string.widget_today else R.string.widget_reported))
                    views.setTextViewText(R.id.widget_total, if (access) format(usage?.reported?.total)
                        else context.getString(R.string.usage_access_title))
                    views.setViewVisibility(R.id.widget_networks, if (height >= MEDIUM) View.VISIBLE else View.GONE)
                    views.setTextViewText(R.id.widget_networks, context.getString(
                        if (usage?.mobileIsDefaultSubscriptionOnly == true) R.string.widget_network_default else R.string.widget_network,
                        format(usage?.wifi?.total), format(usage?.mobile?.total)))
                    views.setViewVisibility(R.id.widget_storage, if (height >= MEDIUM) View.VISIBLE else View.GONE)
                    views.setTextViewText(R.id.widget_storage, context.getString(R.string.widget_storage,
                        format(storage?.used), format(storage?.available)))
                    views.setViewVisibility(R.id.widget_top, if (height >= LARGE) View.VISIBLE else View.GONE)
                    views.setTextViewText(R.id.widget_top, context.getString(R.string.widget_top,
                        top?.label ?: context.getString(R.string.usage_unavailable)))
                    manager.updateAppWidget(id, views)
                }
            } catch (e: RuntimeException) {
                Log.w("UsageWidget", "Unable to refresh usage widget", e)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        private const val MEDIUM = 112
        private const val LARGE = 164
        private val executor = Executors.newSingleThreadExecutor()

        fun requestUpdate(context: Context) {
            val component = ComponentName(context, UsageWidget::class.java)
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                context.sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setComponent(component).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
            }
        }
    }
}
