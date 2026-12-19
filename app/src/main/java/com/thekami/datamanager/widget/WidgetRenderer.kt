package com.thekami.datamanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.format.DateFormat
import android.text.format.Formatter
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.thekami.datamanager.R
import com.thekami.datamanager.data.VolumeSpace
import com.thekami.datamanager.ui.theme.AppTheme
import com.thekami.datamanager.ui.theme.appColorScheme
import java.text.NumberFormat
import java.util.Date

internal class WidgetRenderer(
    private val context: Context,
    private val prefs: WidgetPreferences,
    private val data: WidgetData,
    private val open: PendingIntent,
    private val refresh: PendingIntent,
    private val refreshing: Boolean,
    private val history: PendingIntent,
    private val storage: PendingIntent
) {
    private val theme = if (prefs.palette == WidgetPalette.WALLPAPER) AppTheme.WALLPAPER else AppTheme.OCEAN
    private val day by lazy { appColorScheme(context, false, theme) }
    private val night by lazy { appColorScheme(context, true, theme) }
    private val colors get() = if ((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES) night else day
    private val hostTint = Build.VERSION.SDK_INT >= 31
    private val locale get() = context.resources.configuration.locales[0]
    private val rtl get() = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private fun ink(role: androidx.compose.ui.graphics.Color) = if (hostTint) Color.WHITE else role.toArgb()
    private val track get() = if (hostTint) 0x40FFFFFF else colors.outlineVariant.toArgb()
    private val graph by lazy { data.history?.takeIf { values -> values.any { it != null } }
        ?.let { WidgetGraphics.chart(it, ink(colors.primary), track, rtl) } }
    private val internalRing by lazy { data.internal?.let { WidgetGraphics.ring(fraction(it), ink(colors.primary), track) } }
    private val sdRing by lazy { data.sd?.let { WidgetGraphics.ring(fraction(it), ink(colors.tertiary), track) } }
    private val legacyMark by lazy {
        Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also { bitmap ->
            context.getDrawable(R.drawable.ic_dm_monochrome)?.mutate()?.let { mark ->
                mark.setTint(colors.primary.toArgb())
                mark.setBounds(-8, -8, 56, 56)
                mark.draw(Canvas(bitmap))
            }
        }
    }

    @Suppress("DEPRECATION")
    fun views(size: WidgetSize, options: Bundle): RemoteViews {
        val font = context.resources.configuration.fontScale.coerceAtLeast(1f)
        fun fit(width: Float, height: Float) = WidgetLayout.fit(size, width, height, font)
        if (Build.VERSION.SDK_INT >= 31) {
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
                .filter { it.width > 0 && it.height > 0 }.distinct()
                .sortedBy { it.width * it.height }.take(16)
            if (sizes.isNotEmpty()) return RemoteViews(sizes.associateWith { create(fit(it.width, it.height)) })
        }
        fun option(key: String, fallback: Int) = options.getInt(key).takeIf { it > 0 } ?: fallback
        val portrait = fit(option(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, size.width).toFloat(),
            option(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, size.height).toFloat())
        val landscape = fit(option(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, size.width).toFloat(),
            option(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, size.height).toFloat())
        return if (portrait == landscape) create(portrait) else RemoteViews(create(landscape), create(portrait))
    }

    private fun create(profile: WidgetLayout): RemoteViews {
        val size = profile.content
        val timestamp = size == WidgetSize.LARGE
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
        val boost = if (!prefs.largeText) 0f else if (profile.tight) 1f else 2f
        val totalSize = when (size) {
            WidgetSize.SMALL -> if (profile.tight) 16f else 20f
            else -> if (profile.tight) 22f else 28f
        }
        views.value(R.id.widget_total, format(reported?.total), totalSize + boost)
        val totalDescription = reported?.let { format(it.total) } ?: context.getString(R.string.usage_unavailable)
        views.setContentDescription(R.id.widget_total, context.getString(R.string.widget_total_description,
            totalDescription, context.getString(label)))
        views.setTextViewText(R.id.widget_label, context.getString(if (size == WidgetSize.SMALL && profile.tight) R.string.usage_today else label))
        if (size == WidgetSize.SMALL && profile.tight && reported != null && today?.isComplete != true) {
            views.setTextViewText(R.id.widget_label, context.getString(R.string.widget_partial_short))
        }
        if (prefs.brandedIcon) views.setImageViewResource(R.id.widget_brand, R.drawable.ic_launcher)
        else if (Build.VERSION.SDK_INT < 31) views.setImageViewBitmap(R.id.widget_brand, legacyMark)
        if (size == WidgetSize.SMALL) views.visible(R.id.widget_brand, profile.brand)
        if (Build.VERSION.SDK_INT >= 31) applyPalette(views, size)
        if (size != WidgetSize.SMALL) {
            views.value(R.id.widget_wifi, format(today?.wifi?.total), (if (profile.tight) 13f else 15f) + boost)
            views.value(R.id.widget_mobile, format(today?.mobile?.total), (if (profile.tight) 13f else 15f) + boost)
            views.setContentDescription(R.id.widget_wifi, dataDescription(today?.wifi?.total))
            views.setContentDescription(R.id.widget_mobile, dataDescription(today?.mobile?.total))
            val mobileLabel = if (today?.mobileIsDefaultSubscriptionOnly == true && today.mobile != null) {
                R.string.usage_mobile_default
            } else R.string.usage_mobile
            views.setTextViewText(R.id.widget_mobile_label, context.getString(mobileLabel))
            views.visible(R.id.widget_timestamp, timestamp && !profile.tight && data.measuredAt != null)
            data.measuredAt?.takeIf { timestamp }?.let {
                val time = DateFormat.getTimeFormat(context).format(Date(it))
                views.setTextViewText(R.id.widget_timestamp, context.getString(R.string.widget_updated, time))
            }
        }
        if (size == WidgetSize.LARGE) populateLarge(views, profile)
        return views
    }

    private fun populateLarge(views: RemoteViews, profile: WidgetLayout) {
        views.setOnClickPendingIntent(R.id.widget_chart_section, history)
        views.setOnClickPendingIntent(R.id.widget_storage_section, storage)
        views.visible(R.id.widget_chart_section, prefs.chart && profile.chart)
        if (prefs.chart && profile.chart) {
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
        val showInternal = profile.storage && prefs.storage && prefs.internal
        val showSd = profile.storage && prefs.storage && prefs.sd && data.sd != null
        views.visible(R.id.widget_storage_section, showInternal || showSd)
        views.visible(R.id.widget_internal_row, showInternal)
        views.visible(R.id.widget_sd_row, showSd)
        if (showInternal) storageRow(views, data.internal, internalRing, R.id.widget_internal_free,
            R.id.widget_internal_ring, R.id.widget_internal_percent)
        if (showSd) storageRow(views, data.sd, sdRing, R.id.widget_sd_free, R.id.widget_sd_ring, R.id.widget_sd_percent)
        views.setTextViewText(R.id.widget_sd_label, data.sd?.name ?: context.getString(R.string.widget_sd_card))
    }

    private fun storageRow(views: RemoteViews, volume: VolumeSpace?, ring: Bitmap?, valueId: Int, ringId: Int, percentId: Int) {
        views.setTextViewText(valueId, volume?.let { context.getString(R.string.storage_free_summary, format(it.available)) }
            ?: context.getString(R.string.usage_unavailable))
        views.visible(ringId, ring != null)
        views.visible(percentId, ring != null)
        if (ring != null && volume != null) {
            views.setImageViewBitmap(ringId, ring)
            val percentage = NumberFormat.getPercentInstance(locale).format(fraction(volume).toDouble())
            views.setTextViewText(percentId, percentage)
            views.setContentDescription(percentId, context.getString(R.string.widget_used_percent, percentage))
        }
    }

    private fun fraction(volume: VolumeSpace): Float = (volume.used.toDouble() / volume.total).toFloat()

    private fun RemoteViews.value(id: Int, value: String, size: Float) {
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size)
        setTextViewText(id, if (prefs.boldText) SpannableString(value).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        } else value)
    }

    @androidx.annotation.RequiresApi(31)
    private fun applyPalette(views: RemoteViews, size: WidgetSize) {
        fun text(id: Int, role: (ColorScheme) -> androidx.compose.ui.graphics.Color) =
            views.setColorInt(id, "setTextColor", role(day).toArgb(), role(night).toArgb())
        fun tint(id: Int, method: String, role: (ColorScheme) -> androidx.compose.ui.graphics.Color) =
            views.setColorStateList(id, method, ColorStateList.valueOf(role(day).toArgb()), ColorStateList.valueOf(role(night).toArgb()))
        tint(R.id.widget_root, "setBackgroundTintList") { it.surfaceContainerLow }
        tint(R.id.widget_refresh, "setBackgroundTintList") { it.primaryContainer }
        tint(R.id.widget_refresh, "setImageTintList") { it.onPrimaryContainer }
        if (!prefs.brandedIcon) tint(R.id.widget_brand, "setImageTintList") { it.primary }
        text(R.id.widget_label) { it.onSurfaceVariant }
        text(R.id.widget_total) { it.onSurface }
        if (size != WidgetSize.SMALL) {
            tint(R.id.widget_wifi_panel, "setBackgroundTintList") { it.secondaryContainer }
            tint(R.id.widget_mobile_panel, "setBackgroundTintList") { it.secondaryContainer }
            listOf(R.id.widget_wifi, R.id.widget_wifi_label, R.id.widget_mobile, R.id.widget_mobile_label).forEach { id ->
                text(id) { it.onSecondaryContainer }
            }
            text(R.id.widget_timestamp) { it.onSurfaceVariant }
        }
        if (size == WidgetSize.LARGE) {
            listOf(R.id.widget_chart_label, R.id.widget_chart_empty, R.id.widget_storage_label, R.id.widget_internal_label, R.id.widget_sd_label).forEach { id ->
                text(id) { it.onSurfaceVariant }
            }
            listOf(R.id.widget_internal_free, R.id.widget_sd_free, R.id.widget_internal_percent, R.id.widget_sd_percent).forEach { id ->
                text(id) { it.onSurface }
            }
            tint(R.id.widget_internal_icon, "setImageTintList") { it.primary }
            tint(R.id.widget_sd_icon, "setImageTintList") { it.tertiary }
            tint(R.id.widget_chart, "setImageTintList") { it.primary }
            tint(R.id.widget_internal_ring, "setImageTintList") { it.primary }
            tint(R.id.widget_sd_ring, "setImageTintList") { it.tertiary }
        }
    }

    private fun format(bytes: Long?): String = bytes?.let { Formatter.formatShortFileSize(context, it) }
        ?: context.getString(R.string.widget_no_value)

    private fun dataDescription(bytes: Long?): String = bytes?.let { format(it) } ?: context.getString(R.string.usage_unavailable)

    private fun RemoteViews.visible(id: Int, shown: Boolean, hidden: Int = View.GONE) =
        setViewVisibility(id, if (shown) View.VISIBLE else hidden)
}
