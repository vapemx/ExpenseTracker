package com.expensetracker.feature.dashboard

import com.expensetracker.domain.model.TimePeriod
import com.expensetracker.domain.model.toEpochMillisRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DashboardLogicTest {

    @Test
    fun testToEpochMillisRange_Week() {
        val (start, end) = TimePeriod.Week.toEpochMillisRange()
        assertTrue(start < end)
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        assertEquals(java.time.DayOfWeek.MONDAY, startDate.dayOfWeek)
        assertEquals(java.time.DayOfWeek.SUNDAY, endDate.dayOfWeek)
    }

    @Test
    fun testToEpochMillisRange_Month() {
        val (start, end) = TimePeriod.Month.toEpochMillisRange()
        assertTrue(start < end)
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        assertEquals(1, startDate.dayOfMonth)
    }

    @Test
    fun testToEpochMillisRange_Custom() {
        val customStart = 1000L
        val customEnd = 2000L
        val (start, end) = TimePeriod.Custom(customStart, customEnd).toEpochMillisRange()
        assertEquals(customStart, start)
        assertEquals(customEnd, end)
    }

    @Test
    fun testCalculateBudgetPeriodRange_Monthly() {
        val now = System.currentTimeMillis()
        val (start, end) = calculateBudgetPeriodRange(now, "MONTHLY")
        assertTrue(start < end)
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val today = LocalDate.now(zone)
        assertEquals(today.month, startDate.month)
        assertEquals(1, startDate.dayOfMonth)
    }

    @Test
    fun testCalculateBudgetPeriodRange_Weekly() {
        val now = System.currentTimeMillis()
        val (start, end) = calculateBudgetPeriodRange(now, "WEEKLY")
        assertTrue(start < end)
        val zone = ZoneId.systemDefault()
        val startDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
        assertEquals(6, java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate))
    }
}
