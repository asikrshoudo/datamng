package com.thekami.datamanager.data

import java.util.Calendar
import java.util.TimeZone

enum class UsagePeriod(private val daysBack: Int) {
    TODAY(0),
    YESTERDAY(1),
    LAST_SEVEN_DAYS(6);

    internal fun range(now: Long, timeZone: TimeZone = TimeZone.getDefault()): UsageRange {
        fun startOfDay(offset: Int): Long = Calendar.getInstance(timeZone).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_MONTH, offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return UsageRange(
            start = startOfDay(-daysBack),
            end = if (this == YESTERDAY) startOfDay(0) else now
        )
    }
}

internal data class UsageRange(val start: Long, val end: Long)
