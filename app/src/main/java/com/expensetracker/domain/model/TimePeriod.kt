package com.expensetracker.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Time period selection used across Dashboard and Transactions screens. */
sealed class TimePeriod {
    data object Week : TimePeriod()
    data object Month : TimePeriod()
    data object Year : TimePeriod()
    data class Custom(val startMillis: Long, val endMillis: Long) : TimePeriod()
}

/** Returns an inclusive [start, end] epoch-millis range for this [TimePeriod]. */
fun TimePeriod.toEpochMillisRange(): Pair<Long, Long> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val (startDate, endDate) = when (this) {
        TimePeriod.Week -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val end = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            start to end
        }
        TimePeriod.Month -> {
            val start = today.withDayOfMonth(1)
            val end = today.with(TemporalAdjusters.lastDayOfMonth())
            start to end
        }
        TimePeriod.Year -> {
            val start = today.withDayOfYear(1)
            val end = today.with(TemporalAdjusters.lastDayOfYear())
            start to end
        }
        is TimePeriod.Custom -> {
            return startMillis to endMillis
        }
    }
    val startMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
    val endMillis = endDate.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
    return startMillis to endMillis
}
