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

    /**
     * 编辑已有书签的标题与网址：保留 id、创建时间与原位置；标题留空时回退为网址；
     * 网址为空或 id 不存在时原样返回；新网址与其他书签重复时合并掉另一条，保证网址唯一。
     */
    fun update(list: List<Bookmark>, id: String, title: String, url: String): List<Bookmark> {
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return list
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return list
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        return list.mapIndexedNotNull { i, item ->
            when {
                i == index -> item.copy(title = cleanTitle, url = cleanUrl)
                item.url == cleanUrl -> null
                else -> item
            }
        }
    }

    fun contains(list: List<Bookmark>, url: String): Boolean = list.any { it.url == url.trim() }

    fun search(list: List<Bookmark>, query: String): List<Bookmark> {
        val q = query.trim()
        if (q.isEmpty()) return list
        return list.filter { it.title.contains(q, ignoreCase = true) || it.url.contains(q, ignoreCase = true) }
    }
}
