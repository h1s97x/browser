package com.zenkit.browser.domain

/** 地址栏联想建议的来源。 */
enum class SuggestionSource { BOOKMARK, HISTORY }

/** 地址栏输入联想的一条建议：标题、地址与来源（书签或历史）。 */
data class AddressSuggestion(
    val title: String,
    val url: String,
    val source: SuggestionSource,
)

/**
 * 地址栏输入联想：从书签与历史记录中按标题 / 网址做不区分大小写的匹配，
 * 按相关度排序（网址精确匹配 > 网址前缀 > 标题前缀 > 网址包含 > 标题包含），
 * 同一网址只保留一条（书签优先）；同分时书签在前，再按原有顺序；结果数量受 limit 限制。
 */
object AddressSuggestions {

    const val DEFAULT_LIMIT = 6

    fun suggest(
        query: String,
        bookmarks: List<Bookmark>,
        history: List<HistoryEntry>,
        limit: Int = DEFAULT_LIMIT,
    ): List<AddressSuggestion> {
        val q = query.trim().lowercase()
        if (q.isEmpty() || limit <= 0) return emptyList()
        val best = LinkedHashMap<String, Ranked>()
        bookmarks.forEachIndexed { index, bookmark ->
            val score = score(q, bookmark.title, bookmark.url) ?: return@forEachIndexed
            if (bookmark.url !in best) {
                best[bookmark.url] = Ranked(
                    suggestion = AddressSuggestion(
                        title = displayTitle(bookmark.title, bookmark.url),
                        url = bookmark.url,
                        source = SuggestionSource.BOOKMARK,
                    ),
                    score = score,
                    index = index,
                )
            }
        }
        history.forEachIndexed { index, entry ->
            if (entry.url in best) return@forEachIndexed
            val score = score(q, entry.title, entry.url) ?: return@forEachIndexed
            best[entry.url] = Ranked(
                suggestion = AddressSuggestion(
                    title = displayTitle(entry.title, entry.url),
                    url = entry.url,
                    source = SuggestionSource.HISTORY,
                ),
                score = score,
                index = index,
            )
        }
        return best.values
            .sortedWith(compareBy<Ranked> { it.score }.thenBy { it.order }.thenBy { it.index })
            .take(limit)
            .map { it.suggestion }
    }

    private data class Ranked(val suggestion: AddressSuggestion, val score: Int, val index: Int) {
        val order: Int get() = if (suggestion.source == SuggestionSource.BOOKMARK) 0 else 1
    }

    private fun displayTitle(title: String, url: String): String = title.ifBlank { url }

    private fun score(query: String, title: String, url: String): Int? {
        val lowerUrl = url.lowercase()
        val bareUrl = stripScheme(lowerUrl)
        val lowerTitle = title.lowercase()
        return when {
            lowerUrl == query || bareUrl == query -> 0
            lowerUrl.startsWith(query) || bareUrl.startsWith(query) -> 1
            lowerTitle.startsWith(query) -> 2
            lowerUrl.contains(query) -> 3
            lowerTitle.contains(query) -> 4
            else -> null
        }
    }

    private fun stripScheme(lowerUrl: String): String = when {
        lowerUrl.startsWith("https://") -> lowerUrl.removePrefix("https://")
        lowerUrl.startsWith("http://") -> lowerUrl.removePrefix("http://")
        lowerUrl.startsWith("file://") -> lowerUrl.removePrefix("file://")
        else -> lowerUrl
    }
}
