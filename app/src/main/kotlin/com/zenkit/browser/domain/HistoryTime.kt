package com.zenkit.browser.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 历史记录按天分组的时间工具。 */
object HistoryTime {

    fun dayKey(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    /** 分组标题：今天 / 昨天 / M月d日（同年）/ yyyy年M月d日（跨年）。 */
    fun labelFor(
        epochMillis: Long,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val date = dayKey(epochMillis, zone)
        val today = dayKey(nowMillis, zone)
        return when {
            date == today -> "今天"
            date == today.minusDays(1) -> "昨天"
            date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
            else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
        }
    }
}
