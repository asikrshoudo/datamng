package com.thekami.datamanager.data

import android.annotation.SuppressLint
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.telephony.TelephonyManager
import java.util.Calendar

data class Usage(val download: Long, val upload: Long) {
    val total: Long get() = download + upload
}

/** A null value means the device cannot report it, so the UI hides it. */
data class TodayUsage(val wifi: Usage?, val mobile: Usage?)

class NetStatsRepository(
    private val context: Context,
    private val capabilities: Capabilities
) {
    private val manager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager

    fun today(): TodayUsage {
        val end = System.currentTimeMillis()
        val start = startOfToday()
        return TodayUsage(
            wifi = query(ConnectivityManager.TYPE_WIFI, null, start, end),
            mobile = mobile(start, end)
        )
    }

    private fun mobile(start: Long, end: Long): Usage? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
            query(ConnectivityManager.TYPE_MOBILE, null, start, end)
        capabilities.hasPhoneState() ->
            subscriberId()?.let { query(ConnectivityManager.TYPE_MOBILE, it, start, end) }
        else -> null
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun subscriberId(): String? = try {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        tm.subscriberId
    } catch (e: SecurityException) {
        null
    }

    private fun query(type: Int, subscriberId: String?, start: Long, end: Long): Usage? = try {
        val bucket = manager.querySummaryForDevice(type, subscriberId, start, end)
        Usage(download = bucket.rxBytes, upload = bucket.txBytes)
    } catch (e: Exception) {
        null
    }

    private fun startOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
