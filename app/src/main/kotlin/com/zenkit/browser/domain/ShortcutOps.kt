package com.zenkit.browser.domain

/** 主页快捷入口的纯函数操作。 */
object ShortcutOps {
    const val MAX_SHORTCUTS = 24

    fun canAdd(list: List<Shortcut>, url: String): Boolean {
        val cleanUrl = url.trim()
        return list.size < MAX_SHORTCUTS || list.any { it.url == cleanUrl }
    }

    fun add(
        list: List<Shortcut>,
        title: String,
        url: String,
        idGen: () -> String,
    ): List<Shortcut> {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return list
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        val existing = list.firstOrNull { it.url == cleanUrl }
        if (existing != null) {
            return list.map { if (it.id == existing.id) it.copy(title = cleanTitle) else it }
        }
        if (list.size >= MAX_SHORTCUTS) return list
        return list + Shortcut(idGen(), cleanTitle, cleanUrl)
    }

    fun update(list: List<Shortcut>, id: String, title: String, url: String): List<Shortcut> {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return list
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        return list.map {
            if (it.id == id) it.copy(title = cleanTitle, url = cleanUrl) else it
        }
    }

    fun remove(list: List<Shortcut>, id: String): List<Shortcut> = list.filterNot { it.id == id }

    /** 把 [fromIndex] 处的快捷入口移动到 [toIndex]；下标越界或相同时原样返回。 */
    fun move(list: List<Shortcut>, fromIndex: Int, toIndex: Int): List<Shortcut> {
        if (fromIndex == toIndex) return list
        if (fromIndex !in list.indices || toIndex !in list.indices) return list
        val moved = list.toMutableList()
        val item = moved.removeAt(fromIndex)
        moved.add(toIndex, item)
        return moved
    }

    fun reset(): List<Shortcut> = DefaultShortcuts.items
}
