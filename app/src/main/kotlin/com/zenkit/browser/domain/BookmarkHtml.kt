package com.zenkit.browser.domain

/**
 * 标准 HTML 书签文件（Netscape Bookmark File Format，`<!DOCTYPE NETSCAPE-Bookmark-file-1>`）的
 * 生成、解析与合并。主流桌面浏览器（Chrome / Edge / Firefox / Safari）均支持导入导出该格式。
 */
object BookmarkHtml {

    /** 从 HTML 文件中解析出的单条书签；[addDateMillis] 来自 `ADD_DATE`（秒转毫秒），缺失时为 null。 */
    data class Entry(val title: String, val url: String, val addDateMillis: Long?)

    /** 解析结果：[entries] 为有效书签，[skipped] 为被忽略的无效或重复链接数量。 */
    data class Parsed(val entries: List<Entry>, val skipped: Int)

    /** 合并结果：[bookmarks] 为合并后的完整列表，[added] 为新增数量，[updated] 为更新数量。 */
    data class MergeResult(val bookmarks: List<Bookmark>, val added: Int, val updated: Int)

    private const val HEADER = "<!DOCTYPE NETSCAPE-Bookmark-file-1>"
    private val anchorRegex = Regex("(?is)<a\\b([^>]*)>(.*?)</a\\s*>")
    private val attrRegex = Regex("(?is)([a-z][a-z0-9_-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val entityRegex = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);")
    private val whitespaceRegex = Regex("[\\r\\n\\t]+")

    /** 生成可直接被其他浏览器导入的标准 HTML 书签文件内容。 */
    fun render(bookmarks: List<Bookmark>): String = buildString {
        appendLine(HEADER)
        appendLine("<!-- This is an automatically generated file.")
        appendLine("     It will be read and overwritten.")
        appendLine("     DO NOT EDIT! -->")
        appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        appendLine("<TITLE>Bookmarks</TITLE>")
        appendLine("<H1>Bookmarks</H1>")
        appendLine("<DL><p>")
        bookmarks.forEach { bookmark ->
            val url = bookmark.url.trim()
            if (url.isEmpty()) return@forEach
            val title = escape(bookmark.title.trim().ifEmpty { url })
            val addDate = (bookmark.createdAt / 1000L).coerceAtLeast(0L)
            appendLine("    <DT><A HREF=\"${escape(url)}\" ADD_DATE=\"$addDate\">$title</A>")
        }
        appendLine("</DL><p>")
    }

    /**
     * 解析 HTML 书签内容：支持嵌套文件夹（无序列表与 `H3` 分组均忽略）、属性任意顺序、
     * 单引号 / 双引号 / 无引号属性值与常见 HTML 实体。仅保留 `http://` / `https://` / `file://`
     * 链接；`javascript:`、`place:`、空链接等无效项计入 [Parsed.skipped]；重复 URL 只保留首次出现。
     */
    fun parse(html: String): Parsed {
        val entries = mutableListOf<Entry>()
        val seen = mutableSetOf<String>()
        var skipped = 0
        anchorRegex.findAll(html).forEach { match ->
            val attrs = parseAttributes(match.groupValues[1])
            val url = unescape(attrs["href"].orEmpty()).trim()
            if (!isSupportedUrl(url) || !seen.add(url)) {
                skipped++
                return@forEach
            }
            val rawTitle = unescape(match.groupValues[2]).replace(whitespaceRegex, " ").trim()
            val title = rawTitle.ifEmpty { url }
            val addDate = attrs["add_date"]?.trim()?.toLongOrNull()?.takeIf { it > 0L }?.times(1000L)
            entries += Entry(title = title, url = url, addDateMillis = addDate)
        }
        return Parsed(entries = entries, skipped = skipped)
    }

    /**
     * 把解析出的条目合并进现有书签：导入项保持文件中的先后顺序并排在现有书签之前；
     * 已存在的 URL 更新标题并保留原创建时间（计入 [MergeResult.updated]）；新 URL 计入 [MergeResult.added]。
     */
    fun merge(
        existing: List<Bookmark>,
        entries: List<Entry>,
        now: Long,
        idGen: () -> String,
    ): MergeResult {
        var list = existing
        var added = 0
        var updated = 0
        // 逆序依次插入到最前，使最终顺序与文件中的顺序一致
        entries.asReversed().forEach { entry ->
            val exists = BookmarkOps.contains(list, entry.url)
            val createdAt = entry.addDateMillis?.takeIf { it > 0L } ?: now
            list = BookmarkOps.add(list, entry.title, entry.url, createdAt, idGen)
            if (exists) updated++ else added++
        }
        return MergeResult(bookmarks = list, added = added, updated = updated)
    }

    private fun parseAttributes(raw: String): Map<String, String> {
        val attrs = mutableMapOf<String, String>()
        attrRegex.findAll(raw).forEach { match ->
            val name = match.groupValues[1].lowercase()
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            if (name.isNotEmpty() && name !in attrs) attrs[name] = value
        }
        return attrs
    }

    private fun isSupportedUrl(url: String): Boolean {
        if (url.isEmpty() || url.any { it.isWhitespace() }) return false
        val lower = url.lowercase()
        return lower.startsWith("http://") && url.length > "http://".length ||
            lower.startsWith("https://") && url.length > "https://".length ||
            lower.startsWith("file://") && url.length > "file://".length
    }

    private fun escape(text: String): String = buildString(text.length) {
        text.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(ch)
            }
        }
    }

    private fun unescape(text: String): String = entityRegex.replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x", ignoreCase = true) -> decodeCodePoint(body.drop(2).toIntOrNull(16), match.value)
            body.startsWith("#") -> decodeCodePoint(body.drop(1).toIntOrNull(), match.value)

            else -> when (body.lowercase()) {
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "quot" -> "\""
                "apos" -> "'"
                "nbsp" -> " "
                else -> match.value
            }
        }
    }

    private fun decodeCodePoint(code: Int?, fallback: String): String =
        if (code != null && code in 0..0xFFFF) Char(code).toString() else fallback
}
