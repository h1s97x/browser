package com.zenkit.browser.domain

/** 历史记录的纯函数操作：同一 URL 只保留一条并刷新访问时间，按最近访问倒序，最多 [MAX_ENTRIES] 条。 */
object HistoryOps {
    const val MAX_ENTRIES = 500

    /** 仅记录 http/https 网页，忽略 about:blank、内部主页等。 */
    fun isRecordable(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun record(
        list: List<HistoryEntry>,
        url: String,
        title: String,
        now: Long,
        idGen: () -> String,
        limit: Int = MAX_ENTRIES,
    ): List<HistoryEntry> {
        val cleanUrl = url.trim()
        if (!isRecordable(cleanUrl)) return list
        val existing = list.firstOrNull { it.url == cleanUrl }
        val cleanTitle = title.trim().ifEmpty { existing?.title?.ifEmpty { cleanUrl } ?: cleanUrl }
        val entry = HistoryEntry(
            id = existing?.id ?: idGen(),
            title = cleanTitle,
            url = cleanUrl,
            visitedAt = now,
        )
        return (listOf(entry) + list.filterNot { it.url == cleanUrl }).take(limit)
    }

    fun remove(list: List<HistoryEntry>, id: String): List<HistoryEntry> = list.filterNot { it.id == id }

    fun clear(): List<HistoryEntry> = emptyList()

    fun search(list: List<HistoryEntry>, query: String): List<HistoryEntry> {
        val q = query.trim()
        if (q.isEmpty()) return list
        return list.filter { it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true) }
    }
}
