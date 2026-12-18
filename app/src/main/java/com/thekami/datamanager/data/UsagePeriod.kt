package com.thekami.datamanager.data

import java.util.Calendar
import java.util.TimeZone

enum class UsagePeriod(private val daysBack: Int) {
    TODAY(0),
    YESTERDAY(1),
    LAST_SEVEN_DAYS(6),
    THIS_MONTH(0);

    internal fun range(now: Long, timeZone: TimeZone = TimeZone.getDefault()): UsageRange {
        val start = localMidnight(now, -daysBack, timeZone, firstOfMonth = this == THIS_MONTH)

        return UsageRange(
            start = start,
            end = if (this == YESTERDAY) localMidnight(now, 0, timeZone) else now
        )
    }
}

internal data class UsageRange(val start: Long, val end: Long)

internal fun dailyRanges(days: Int, now: Long): List<UsageRange> {
    val zone = TimeZone.getDefault()
    val boundaries = (days - 1 downTo 0).map { localMidnight(now, -it, zone) } + now
    return boundaries.zipWithNext { start, end -> UsageRange(start, end) }.filter { it.start < it.end }
}

private fun localMidnight(now: Long, offset: Int, zone: TimeZone, firstOfMonth: Boolean = false): Long =
    Calendar.getInstance(zone).apply {
        timeInMillis = now
        if (firstOfMonth) set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.DAY_OF_MONTH, offset)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
