package com.thekami.datamanager.widget

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.text.format.Formatter
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.thekami.datamanager.R
import com.thekami.datamanager.data.VolumeSpace
import java.text.NumberFormat
import java.util.Date

internal class WidgetRenderer(
    private val context: Context,
    private val prefs: WidgetPreferences,
    private val data: WidgetData,
    private val open: PendingIntent,
    private val refresh: PendingIntent,
    private val refreshing: Boolean
) {
    private val variants = mutableMapOf<Pair<WidgetSize, Boolean>, RemoteViews>()
    private val graph by lazy { data.history?.takeIf { values -> values.any { it != null } }?.let(WidgetGraphics::chart) }
    private val internalRing by lazy { data.internal?.let { WidgetGraphics.ring(fraction(it), false) } }
    private val sdRing by lazy { data.sd?.let { WidgetGraphics.ring(fraction(it), true) } }

    fun views(bounds: SizeF): RemoteViews {
        val size = widgetSize(bounds.width, bounds.height)
        val timestamp = size != WidgetSize.SMALL && bounds.width >= 278f
        // The responsive constructor mutates each child with its own size and cache.
        return RemoteViews(variants.getOrPut(size to timestamp) { create(size, timestamp) })
    }

    private fun create(size: WidgetSize, timestamp: Boolean): RemoteViews {
        val layout = when (size) {
            WidgetSize.SMALL -> R.layout.widget_small
            WidgetSize.MEDIUM -> R.layout.widget_medium
            WidgetSize.LARGE -> R.layout.widget_large
        }
        val views = RemoteViews(context.packageName, layout)
        val today = data.today
        val reported = today?.reported
        val label = if (reported != null && today?.isComplete != true) R.string.widget_today_partial else R.string.usage_today
        views.setOnClickPendingIntent(R.id.widget_root, open)
        views.setOnClickPendingIntent(R.id.widget_refresh, refresh)
        views.visible(R.id.widget_refresh, !refreshing, View.INVISIBLE)
        views.visible(R.id.widget_refresh_busy, refreshing)
        views.setTextViewText(R.id.widget_total, format(reported?.total))
        views.setContentDescription(R.id.widget_total, reported?.let { format(it.total) } ?: context.getString(R.string.usage_unavailable))
        views.setTextViewText(R.id.widget_label, context.getString(label))
        if (size != WidgetSize.SMALL) {
            views.setTextViewText(R.id.widget_wifi, format(today?.wifi?.total))
            views.setTextViewText(R.id.widget_mobile, format(today?.mobile?.total))
            views.setContentDescription(R.id.widget_wifi, dataDescription(today?.wifi?.total))
            views.setContentDescription(R.id.widget_mobile, dataDescription(today?.mobile?.total))
            val mobileLabel = if (today?.mobileIsDefaultSubscriptionOnly == true && today.mobile != null) {
                R.string.usage_mobile_default
            } else R.string.usage_mobile
            views.setTextViewText(R.id.widget_mobile_label, context.getString(mobileLabel))
            views.visible(R.id.widget_timestamp, timestamp && data.measuredAt != null)
            data.measuredAt?.takeIf { timestamp }?.let {
                val time = DateFormat.getTimeFormat(context).format(Date(it))
                views.setTextViewText(R.id.widget_timestamp, context.getString(R.string.widget_updated, time))
            }
        }
        if (size == WidgetSize.LARGE) populateLarge(views)
        return views
    }

    private fun populateLarge(views: RemoteViews) {
        views.visible(R.id.widget_chart_section, prefs.chart)
        if (prefs.chart) {
            val chart = graph
            views.visible(R.id.widget_chart, chart != null)
            views.visible(R.id.widget_chart_empty, chart == null)
            if (chart != null) {
                val measured = data.history.orEmpty().count { it != null }
                views.setImageViewBitmap(R.id.widget_chart, chart)
                views.setContentDescription(R.id.widget_chart,
                    context.resources.getQuantityString(R.plurals.widget_history_description, measured, measured))
            }
        }
        val showInternal = prefs.storage && prefs.internal
        val showSd = prefs.storage && prefs.sd && data.sd != null
        views.visible(R.id.widget_storage_section, showInternal || showSd)
        views.visible(R.id.widget_internal_row, showInternal)
        views.visible(R.id.widget_sd_row, showSd)
        if (showInternal) storageRow(views, data.internal, internalRing, R.id.widget_internal_free,
            R.id.widget_internal_ring, R.id.widget_internal_percent)
        if (showSd) storageRow(views, data.sd, sdRing, R.id.widget_sd_free, R.id.widget_sd_ring, R.id.widget_sd_percent)
    }

    private fun storageRow(views: RemoteViews, volume: VolumeSpace?, ring: Bitmap?, valueId: Int, ringId: Int, percentId: Int) {
        views.setTextViewText(valueId, volume?.let { context.getString(R.string.storage_free_summary, format(it.available)) }
            ?: context.getString(R.string.usage_unavailable))
        views.visible(ringId, ring != null)
        views.visible(percentId, ring != null)
        if (ring != null && volume != null) {
            views.setImageViewBitmap(ringId, ring)
            val percentage = NumberFormat.getPercentInstance().format(fraction(volume).toDouble())
            views.setTextViewText(percentId, percentage)
            views.setContentDescription(percentId, context.getString(R.string.widget_used_percent, percentage))
        }
    }

    private fun fraction(volume: VolumeSpace): Float = (volume.used.toDouble() / volume.total).toFloat()

    private fun format(bytes: Long?): String = bytes?.let { Formatter.formatShortFileSize(context, it) }
        ?: context.getString(R.string.widget_no_value)

    private fun dataDescription(bytes: Long?): String = bytes?.let { format(it) } ?: context.getString(R.string.usage_unavailable)

    private fun RemoteViews.visible(id: Int, shown: Boolean, hidden: Int = View.GONE) =
        setViewVisibility(id, if (shown) View.VISIBLE else hidden)
}
