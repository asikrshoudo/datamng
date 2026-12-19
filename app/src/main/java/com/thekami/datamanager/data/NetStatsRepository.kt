package com.thekami.datamanager.data

import android.annotation.SuppressLint
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.telephony.TelephonyManager

data class Usage(val download: Long, val upload: Long) {
    val total: Long get() = download + upload
}

/** A null value means Android did not return a usable measurement. */
data class NetworkUsage(
    val wifi: Usage?,
    val mobile: Usage?,
    val mobileIsDefaultSubscriptionOnly: Boolean
) {
    val reported: Usage?
        get() {
            if (wifi == null && mobile == null) return null
            return Usage(
                download = (wifi?.download ?: 0L) + (mobile?.download ?: 0L),
                upload = (wifi?.upload ?: 0L) + (mobile?.upload ?: 0L)
            )
        }

    val isComplete: Boolean
        get() = wifi != null && mobile != null && !mobileIsDefaultSubscriptionOnly
}

class NetStatsRepository(
    private val context: Context,
    private val capabilities: Capabilities
) {
    private val manager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager

    fun usage(period: UsagePeriod): NetworkUsage = usage(period.range(System.currentTimeMillis()))

    internal fun usage(range: UsageRange): NetworkUsage {
        val (start, end) = range
        return NetworkUsage(
            wifi = query(ConnectivityManager.TYPE_WIFI, null, start, end),
            mobile = mobile(start, end),
            mobileIsDefaultSubscriptionOnly = capabilities.needsPhoneStateForMobile
        )
    }

    fun appUsage(period: UsagePeriod): AppNetworkTotals {
        val (start, end) = period.range(System.currentTimeMillis())
        val wifi = queryUids(ConnectivityManager.TYPE_WIFI, null, start, end)
        val mobile = if (!capabilities.needsPhoneStateForMobile) {
            queryUids(ConnectivityManager.TYPE_MOBILE, null, start, end)
        } else {
            subscriberId()?.let { queryUids(ConnectivityManager.TYPE_MOBILE, it, start, end) }
        }
        return AppNetworkTotals(wifi, mobile, capabilities.needsPhoneStateForMobile)
    }

    private fun queryUids(type: Int, subscriberId: String?, start: Long, end: Long): Map<Int, Usage>? =
        try {
            manager.querySummary(type, subscriberId, start, end)?.use { stats ->
                val bucket = NetworkStats.Bucket()
                val totals = mutableMapOf<Int, Usage>()
                while (stats.hasNextBucket() && stats.getNextBucket(bucket)) {
                    val uid = bucket.uid
                    if (uid < 0 || bucket.tag != NetworkStats.Bucket.TAG_NONE || bucket.rxBytes < 0 || bucket.txBytes < 0) continue
                    val previous = totals[uid] ?: Usage(0, 0)
                    totals[uid] = Usage(previous.download + bucket.rxBytes, previous.upload + bucket.txBytes)
                }
                totals
            }
        } catch (_: Exception) {
            null
        }

    private fun mobile(start: Long, end: Long): Usage? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
            query(ConnectivityManager.TYPE_MOBILE, null, start, end)
        capabilities.hasPhoneState() ->
            subscriberId()?.let { query(ConnectivityManager.TYPE_MOBILE, it, start, end) }
        else -> null
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun subscriberId(): String? = if (!capabilities.hasPhoneState()) null else try {
        // Wi-Fi-only devices and some TV builds don't expose a telephony service.
        context.getSystemService(TelephonyManager::class.java)?.subscriberId
    } catch (_: SecurityException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    }

    private fun query(type: Int, subscriberId: String?, start: Long, end: Long): Usage? = try {
        val bucket = manager.querySummaryForDevice(type, subscriberId, start, end)
        if (bucket.rxBytes >= 0L && bucket.txBytes >= 0L) {
            Usage(download = bucket.rxBytes, upload = bucket.txBytes)
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }
}

data class AppNetworkTotals(
    val wifi: Map<Int, Usage>?,
    val mobile: Map<Int, Usage>?,
    val mobileIsDefaultSubscriptionOnly: Boolean
) {
    val available: Boolean get() = wifi != null || mobile != null

    fun forUid(uid: Int): NetworkUsage = NetworkUsage(
        wifi = wifi?.get(uid),
        mobile = mobile?.get(uid),
        mobileIsDefaultSubscriptionOnly = mobileIsDefaultSubscriptionOnly
    )
}
