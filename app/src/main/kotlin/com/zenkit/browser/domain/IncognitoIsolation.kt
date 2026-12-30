package com.zenkit.browser.domain

/** 一条站点的 Cookie 快照：[url] 为站点地址（`scheme://host[:port]`），[cookie] 为 WebView 返回的原始 Cookie 串。 */
data class CookieSnapshotEntry(
    val url: String,
    val cookie: String,
)

/**
 * 无痕会话的 Cookie 快照与恢复辅助（纯 Kotlin，便于 JVM 单测）。
 *
 * WebView 的 Cookie / 本地存储是应用级全局单例，无法为无痕标签单独分区；
 * 进入无痕时把普通站点的 Cookie 快照保存到私有存储并清空全局数据，
 * 退出（或异常重启恢复）时再清空一次并写回快照，从而让普通与无痕会话互不串数据。
 */
object CookieSnapshot {
    private const val VERSION = "v1"
    private const val SEPARATOR = "|"
    private val SCHEME_AUTHORITY = Regex("^(https?)://([^/?#]+).*$", RegexOption.IGNORE_CASE)
    private val ATTRIBUTE_NAMES = setOf(
        "path",
        "domain",
        "expires",
        "max-age",
        "secure",
        "httponly",
        "samesite",
        "version",
        "comment",
        "priority",
        "partitioned",
    )

    /** 把站点地址列表归一化为 `scheme://host[:port]` 并去重，保留首次出现顺序。 */
    fun cookieUrls(urls: List<String>): List<String> {
        val result = LinkedHashSet<String>()
        for (raw in urls) {
            val match = SCHEME_AUTHORITY.matchEntire(raw.trim()) ?: continue
            val scheme = match.groupValues[1].lowercase()
            val authority = match.groupValues[2].substringAfterLast('@').lowercase()
            if (authority.isEmpty()) continue
            val hostPort = when {
                scheme == "http" && authority.endsWith(":80") -> authority.dropLast(3)
                scheme == "https" && authority.endsWith(":443") -> authority.dropLast(4)
                else -> authority
            }
            if (hostPort.isEmpty() || hostPort.startsWith(":")) continue
            result += "$scheme://$hostPort"
        }
        return result.toList()
    }

    /** 把 `getCookie` 返回的 `name=value; name2=value2` 拆成可单独写回的 Cookie 对，过滤属性项。 */
    fun splitCookiePairs(cookie: String): List<String> =
        cookie.split(';')
            .map { it.trim() }
            .filter { part ->
                val name = part.substringBefore('=', "").trim()
                part.contains('=') && name.isNotEmpty() && !name.startsWith("$") &&
                    name.lowercase() !in ATTRIBUTE_NAMES
            }

    /** 编码为 `v1` 版本的多行文本，字段内的 `%`、`|`、换行与回车做转义。 */
    fun encode(entries: List<CookieSnapshotEntry>): String {
        val lines = entries.map { entry ->
            listOf(entry.url, entry.cookie).joinToString(SEPARATOR) { BrowserStateCodec.escape(it) }
        }
        return (listOf(VERSION) + lines).joinToString("\n")
    }

    /** 解码快照；为空、版本不符或字段缺失时忽略对应行，不抛异常。 */
    fun decode(raw: String?): List<CookieSnapshotEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        val lines = raw.split('\n').map { it.trimEnd('\r') }
        if (lines.firstOrNull()?.trim() != VERSION) return emptyList()
        return lines.drop(1).mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val fields = line.split(SEPARATOR)
            if (fields.size != 2) return@mapNotNull null
            val url = BrowserStateCodec.unescape(fields[0])
            val cookie = BrowserStateCodec.unescape(fields[1])
            if (url.isBlank() || cookie.isBlank()) null else CookieSnapshotEntry(url, cookie)
        }
    }
}
