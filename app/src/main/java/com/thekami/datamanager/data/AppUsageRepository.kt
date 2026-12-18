package com.thekami.datamanager.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import java.text.Collator

data class AppUsage(val uid: Int, val apps: List<InstalledApp>, val usage: NetworkUsage) {
    val label: String get() = apps.joinToString(" / ") { it.label }
}

data class InstalledApp(val info: ApplicationInfo, val label: String, val launcher: ResolveInfo? = null)

class AppUsageRepository(private val context: Context, private val stats: NetStatsRepository) {
    /** Returns null when Android could not supply any per-UID measurements. */
    fun usage(period: UsagePeriod): List<AppUsage>? {
        val totals = stats.appUsage(period)
        if (!totals.available) return null
        return installedLauncherApps(context)
            .groupBy { it.info.uid }
            .map { (uid, apps) -> AppUsage(uid, apps, totals.forUid(uid)) }
    }
}

internal fun installedLauncherApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val collator = Collator.getInstance()
    val tv = (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val activities = (if (tv) {
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)
    } else emptyList()) + pm.queryIntentActivities(launcher, 0)
    return activities
        .mapNotNull { activity -> activity.activityInfo?.applicationInfo?.let { info ->
            InstalledApp(info, info.loadLabel(pm).toString(), activity.takeIf { tv })
        } }
        .distinctBy { it.info.packageName }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
}
