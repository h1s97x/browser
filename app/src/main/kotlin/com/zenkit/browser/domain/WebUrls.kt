package com.zenkit.browser.domain

/** URL 主机名解析等公共工具（纯 Kotlin，便于 JVM 单测）。 */
object WebUrls {
    /**
     * 提取 `http://` / `https://` URL 的主机名（小写、去端口与用户信息）；
     * 非 http(s) 链接或无主机时返回 null。
     */
    fun hostOf(url: String?): String? {
        val raw = url?.trim().orEmpty()
        val lower = raw.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        val authority = raw.substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('@')
        val host = authority.substringBefore(':').lowercase().trim('.')
        return host.ifEmpty { null }
    }
}
