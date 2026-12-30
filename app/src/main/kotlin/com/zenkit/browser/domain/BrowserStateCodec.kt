package com.zenkit.browser.domain

/**
 * 书签 / 历史 / 快捷入口 / 标签页的 DataStore 字符串编解码。
 *
 * 格式：首行版本号 `v1`，其后每行一条记录，字段用 `|` 分隔；
 * 字段内的 `%`、`|`、换行、回车分别转义为 `%25`、`%7C`、`%0A`、`%0D`。
 * 遇到未知版本或损坏的行直接忽略，保证升级与异常数据下不崩溃。
 */
object BrowserStateCodec {
    private const val VERSION = "v1"
    private const val SEPARATOR = "|"

    fun encodeShortcuts(items: List<Shortcut>): String =
        encode(items.map { listOf(it.id, it.title, it.url) })

    fun decodeShortcuts(raw: String?): List<Shortcut> =
        parse(raw, 3).mapNotNull { f ->
            if (f[0].isBlank() || f[2].isBlank()) null else Shortcut(id = f[0], title = f[1], url = f[2])
        }

    fun encodeBookmarks(items: List<Bookmark>): String =
        encode(items.map { listOf(it.id, it.title, it.url, it.createdAt.toString()) })

    fun decodeBookmarks(raw: String?): List<Bookmark> =
        parse(raw, 4).mapNotNull { f ->
            val createdAt = f[3].toLongOrNull()
            if (f[0].isBlank() || f[2].isBlank() || createdAt == null) {
                null
            } else {
                Bookmark(id = f[0], title = f[1], url = f[2], createdAt = createdAt)
            }
        }

    fun encodeHistory(items: List<HistoryEntry>): String =
        encode(items.map { listOf(it.id, it.title, it.url, it.visitedAt.toString()) })

    fun decodeHistory(raw: String?): List<HistoryEntry> =
        parse(raw, 4).mapNotNull { f ->
            val visitedAt = f[3].toLongOrNull()
            if (f[0].isBlank() || f[2].isBlank() || visitedAt == null) {
                null
            } else {
                HistoryEntry(id = f[0], title = f[1], url = f[2], visitedAt = visitedAt)
            }
        }

    /** 标签页快照：每行 `url|title`；url 为空表示内置主页。 */
    fun encodeTabs(items: List<SavedTab>): String =
        encode(items.map { listOf(it.url, it.title) })

    fun decodeTabs(raw: String?): List<SavedTab> =
        parse(raw, 2).map { f -> SavedTab(url = f[0], title = f[1]) }

    /** 最近关闭标签：每行 `id|url|title|closedAt`；地址为空或时间非法的行忽略。 */
    fun encodeRecentlyClosed(items: List<RecentlyClosedTab>): String =
        encode(items.map { listOf(it.id, it.url, it.title, it.closedAt.toString()) })

    fun decodeRecentlyClosed(raw: String?): List<RecentlyClosedTab> =
        parse(raw, 4).mapNotNull { f ->
            val closedAt = f[3].toLongOrNull()
            if (f[0].isBlank() || f[1].isBlank() || closedAt == null) {
                null
            } else {
                RecentlyClosedTab(id = f[0], url = f[1], title = f[2], closedAt = closedAt)
            }
        }

    private fun encode(lines: List<List<String>>): String =
        (listOf(VERSION) + lines.map { fields -> fields.joinToString(SEPARATOR) { escape(it) } })
            .joinToString("\n")

    private fun parse(raw: String?, fieldCount: Int): List<List<String>> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.split('\n').map { it.trimEnd('\r') }
        if (lines.firstOrNull()?.trim() != VERSION) return emptyList()
        return lines.drop(1).mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val fields = line.split(SEPARATOR).map { unescape(it) }
            if (fields.size != fieldCount) null else fields
        }
    }

    internal fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '%' -> append("%25")
                '|' -> append("%7C")
                '\n' -> append("%0A")
                '\r' -> append("%0D")
                else -> append(ch)
            }
        }
    }

    internal fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val decoded = when (value.substring(i + 1, i + 3).uppercase()) {
                    "25" -> '%'
                    "7C" -> '|'
                    "0A" -> '\n'
                    "0D" -> '\r'
                    else -> null
                }
                if (decoded != null) {
                    append(decoded)
                    i += 3
                    continue
                }
            }
            append(ch)
            i++
        }
    }
}
