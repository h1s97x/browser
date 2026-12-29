package com.zenkit.browser.domain

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryTimeTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun sameDayIsToday() {
        val now = millis(2026, 12, 28, 23, 30)
        assertEquals("今天", HistoryTime.labelFor(millis(2026, 12, 28, 0, 5), now, zone))
        assertEquals("今天", HistoryTime.labelFor(millis(2026, 12, 28, 23, 59), now, zone))
    }

    @Test
    fun previousDayIsYesterday() {
        val now = millis(2026, 12, 28, 0, 10)
        assertEquals("昨天", HistoryTime.labelFor(millis(2026, 12, 27, 23, 50), now, zone))
        assertEquals("昨天", HistoryTime.labelFor(millis(2026, 12, 27, 0, 1), now, zone))
    }

    @Test
    fun sameYearShowsMonthDay() {
        val now = millis(2026, 12, 28)
        assertEquals("12月26日", HistoryTime.labelFor(millis(2026, 12, 26), now, zone))
        assertEquals("1月1日", HistoryTime.labelFor(millis(2026, 1, 1), now, zone))
    }

    @Test
    fun otherYearShowsFullDate() {
        val now = millis(2026, 1, 2)
        assertEquals("2025年12月31日", HistoryTime.labelFor(millis(2025, 12, 31), now, zone))
    }

    @Test
    fun dayBoundaryRespectsZone() {
        // 2026-12-27 23:30 UTC 在上海是 2026-12-28 07:30
        val utcMillis = ZonedDateTime.of(2026, 12, 27, 23, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val nowUtc = ZonedDateTime.of(2026, 12, 28, 1, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals("今天", HistoryTime.labelFor(utcMillis, nowUtc, zone))
        assertEquals("昨天", HistoryTime.labelFor(utcMillis, nowUtc, ZoneId.of("UTC")))
    }

    @Test
    fun yesterdayAcrossYearBoundary() {
        val now = millis(2026, 1, 1, 0, 30)
        assertEquals("昨天", HistoryTime.labelFor(millis(2025, 12, 31, 23, 30), now, zone))
        assertEquals("2025年12月30日", HistoryTime.labelFor(millis(2025, 12, 30, 12), now, zone))
    }

    @Test
    fun futureDatesAreNotTodayOrYesterday() {
        val now = millis(2026, 12, 28)
        assertEquals("12月29日", HistoryTime.labelFor(millis(2026, 12, 29), now, zone))
        assertEquals("2027年1月1日", HistoryTime.labelFor(millis(2027, 1, 1), now, zone))
    }
}
