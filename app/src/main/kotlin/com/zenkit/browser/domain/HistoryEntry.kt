package com.zenkit.browser.domain

/** 历史记录，同一 URL 只保留最近一次访问。 */
data class HistoryEntry(
    val id: String,
    val title: String,
    val url: String,
    val visitedAt: Long,
)
