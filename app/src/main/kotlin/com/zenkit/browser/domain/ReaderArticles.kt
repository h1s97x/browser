package com.zenkit.browser.domain

/** 阅读模式正文块类型：标题、段落、引用、列表项。 */
enum class ReaderBlockType {
    HEADING,
    PARAGRAPH,
    QUOTE,
    LIST_ITEM,
}

/** 阅读模式的一个正文块。 */
data class ReaderBlock(
    val type: ReaderBlockType,
    val text: String,
)

/** 提取出的文章：标题、来源地址与按页面顺序排列的正文块。 */
data class ReaderArticle(
    val title: String,
    val sourceUrl: String,
    val blocks: List<ReaderBlock>,
)

/**
 * 阅读模式正文提取结果的解码器（纯 Kotlin，便于单测）。
 *
 * 页面脚本回传的载荷格式：若干记录以 `,` 连接，每条记录为 `K.<encodeURIComponent(text)>`，
 * K 取值 T（标题）/ H（小标题）/ P（段落）/ Q（引用）/ L（列表项）。
 * `encodeURIComponent` 会把 `,` 转义为 `%2C`，因此按 `,` 切分是安全的。
 * `evaluateJavascript` 的结果本身是 JSON 字符串字面量（带引号与转义），需先还原。
 */
object ReaderArticles {
    /** 正文总字数低于该值视为提取失败（避免把导航 / 碎片页当文章）。 */
    const val MIN_TEXT_LENGTH = 120

    /** 最多保留的正文块数，防止超大页面拖垮排版。 */
    const val MAX_BLOCKS = 600

    /**
     * 解码脚本回传结果；提取失败（空结果、非字符串、正文过短）返回 null，
     * 上层据此优雅回退到原页面。标题缺失时依次回退 [fallbackTitle]、来源主机。
     */
    fun decodeResult(jsonResult: String?, fallbackTitle: String, sourceUrl: String): ReaderArticle? {
        val payload = unescapeJsonString(jsonResult ?: return null) ?: return null
        if (payload.isBlank()) return null
        var title: String? = null
        val blocks = mutableListOf<ReaderBlock>()
        var textLength = 0
        for (record in payload.split(',')) {
            if (record.length < 3 || record[1] != '.') continue
            val text = InlineDownloads.percentDecode(record.substring(2)).toString(Charsets.UTF_8).trim()
            if (text.isEmpty()) continue
            when (record[0]) {
                'T' -> if (title == null) title = text
                'H', 'P', 'Q', 'L' -> {
                    if (blocks.size >= MAX_BLOCKS) break
                    val type = when (record[0]) {
                        'H' -> ReaderBlockType.HEADING
                        'Q' -> ReaderBlockType.QUOTE
                        'L' -> ReaderBlockType.LIST_ITEM
                        else -> ReaderBlockType.PARAGRAPH
                    }
                    blocks += ReaderBlock(type, text)
                    textLength += text.length
                }
            }
        }
        if (blocks.isEmpty() || textLength < MIN_TEXT_LENGTH) return null
        val finalTitle = title?.takeIf { it.isNotBlank() }
            ?: fallbackTitle.ifBlank { WebUrls.hostOf(sourceUrl) ?: sourceUrl }
        return ReaderArticle(finalTitle, sourceUrl, blocks)
    }

    /** 还原 JSON 字符串字面量；非字符串（如 `null`、数字）或格式非法返回 null。 */
    private fun unescapeJsonString(raw: String): String? {
        if (raw.length < 2 || raw.first() != '"' || raw.last() != '"') return null
        val sb = StringBuilder(raw.length)
        val end = raw.length - 1
        var i = 1
        while (i < end) {
            val c = raw[i]
            if (c != '\\') {
                sb.append(c)
                i++
                continue
            }
            i++
            if (i >= end) return null
            when (val e = raw[i]) {
                '"', '\\', '/' -> sb.append(e)
                'b' -> sb.append('\b')
                'f' -> sb.append('\u000C')
                'n' -> sb.append('\n')
                'r' -> sb.append('\r')
                't' -> sb.append('\t')
                'u' -> {
                    if (i + 5 > end) return null
                    val code = raw.substring(i + 1, i + 5).toIntOrNull(16) ?: return null
                    sb.append(code.toChar())
                    i += 4
                }
                else -> return null
            }
            i++
        }
        return sb.toString()
    }
}
