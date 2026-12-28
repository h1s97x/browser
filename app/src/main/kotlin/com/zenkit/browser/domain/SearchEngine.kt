package com.zenkit.browser.domain

import java.net.URLEncoder

/** 搜索引擎，[queryTemplate] 中的 `%s` 会被 URL 编码后的关键词替换。 */
enum class SearchEngine(val key: String, val queryTemplate: String) {
    BAIDU("baidu", "https://www.baidu.com/s?wd=%s"),
    BING("bing", "https://cn.bing.com/search?q=%s"),
    GOOGLE("google", "https://www.google.com/search?q=%s"),
    SOGOU("sogou", "https://www.sogou.com/web?query=%s"),
    ;

    fun buildQueryUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return queryTemplate.replace("%s", encoded)
    }

    companion object {
        fun fromKey(key: String?): SearchEngine = entries.firstOrNull { it.key == key } ?: BAIDU
    }
}
