package com.zenkit.browser.domain

/** 书签列表的纯函数操作，最新添加/更新的排在最前。 */
object BookmarkOps {

    fun add(
        list: List<Bookmark>,
        title: String,
        url: String,
        now: Long,
        idGen: () -> String,
    ): List<Bookmark> {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return list
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        val existing = list.firstOrNull { it.url == cleanUrl }
        return if (existing != null) {
            listOf(existing.copy(title = cleanTitle)) + list.filter { it.id != existing.id }
        } else {
            listOf(Bookmark(idGen(), cleanTitle, cleanUrl, now)) + list
        }
    }

    fun remove(list: List<Bookmark>, id: String): List<Bookmark> = list.filterNot { it.id == id }

    fun contains(list: List<Bookmark>, url: String): Boolean = list.any { it.url == url.trim() }

    fun search(list: List<Bookmark>, query: String): List<Bookmark> {
        val q = query.trim()
        if (q.isEmpty()) return list
        return list.filter { it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true) }
    }
}
