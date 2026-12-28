package com.zenkit.browser.domain

/** 地址栏输入的解析结果。 */
sealed interface AddressInput {
    data class Url(val url: String) : AddressInput
    data class Search(val query: String) : AddressInput
}

/**
 * 地址栏输入解析（纯 Kotlin，便于 JVM 单测）。
 *
 * 规则：
 * - 空白输入返回 null；
 * - 含空白 → 搜索；
 * - 已带 http/https/file/content/about 协议 → 直接当 URL；
 * - 无协议但像主机（localhost、IPv4/IPv6、带点的域名，可带端口/路径）→ 补 `http://`；
 * - 其余 → 用当前搜索引擎搜索。
 */
object AddressResolver {
    private val WHITESPACE = Regex("\\s+")
    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    private val IPV6_REGEX = Regex("^\\[[0-9a-fA-F:]+]$")

    fun resolve(raw: String, engine: SearchEngine): AddressInput? {
        val input = raw.trim()
        if (input.isEmpty()) return null
        if (input.any { it.isWhitespace() }) {
            return AddressInput.Search(input.replace(WHITESPACE, " "))
        }
        val lower = input.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("file://") || lower.startsWith("content://") ||
            lower.startsWith("about:")
        ) {
            return AddressInput.Url(input)
        }
        if (looksLikeHost(input)) return AddressInput.Url("http://$input")
        return AddressInput.Search(input)
    }

    fun resolveUrl(raw: String, engine: SearchEngine): String? =
        when (val result = resolve(raw, engine)) {
            is AddressInput.Url -> result.url
            is AddressInput.Search -> engine.buildQueryUrl(result.query)
            null -> null
        }

    /** 设置页主页地址规范化：非法返回 null；未写协议时补 `http://`。 */
    fun normalizeHomepageUrl(raw: String): String? {
        val input = raw.trim()
        if (input.isEmpty()) return null
        if (input.any { it.isWhitespace() }) return null
        val lower = input.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("file://") || lower.startsWith("about:")
        ) {
            return input
        }
        if (looksLikeHost(input)) return "http://$input"
        return null
    }

    /** 判断无协议输入是否像一个主机（localhost / IPv4 / IPv6 / 域名），可带端口、路径、查询串。 */
    fun looksLikeHost(input: String): Boolean {
        val authority = input.takeWhile { it != '/' && it != '?' && it != '#' }
        if (authority.isEmpty()) return false
        val hostPort = authority.substringAfterLast('@')
        if (hostPort.isEmpty()) return false
        val host: String
        val port: String?
        if (hostPort.startsWith("[")) {
            val end = hostPort.indexOf(']')
            if (end <= 0) return false
            host = hostPort.substring(0, end + 1)
            val rest = hostPort.substring(end + 1)
            port = when {
                rest.startsWith(":") -> rest.substring(1)
                rest.isEmpty() -> null
                else -> return false
            }
        } else {
            val colon = hostPort.indexOf(':')
            if (colon >= 0) {
                if (hostPort.indexOf(':', colon + 1) >= 0) return false
                host = hostPort.substring(0, colon)
                port = hostPort.substring(colon + 1)
            } else {
                host = hostPort
                port = null
            }
        }
        if (!isValidPort(port)) return false
        if (host.equals("localhost", ignoreCase = true)) return true
        if (IPV6_REGEX.matches(host)) return true
        if (IPV4_REGEX.matches(host)) {
            return host.split('.').all { it.toInt() in 0..255 }
        }
        return isValidDomain(host)
    }

    private fun isValidPort(port: String?): Boolean {
        if (port == null) return true
        if (port.isEmpty() || port.length > 5 || !port.all { it.isDigit() }) return false
        return port.toInt() in 1..65535
    }

    private fun isValidDomain(host: String): Boolean {
        if (host.isEmpty() || SCHEME_REGEX.containsMatchIn(host)) return false
        val labels = host.split('.')
        if (labels.size < 2) return false
        for (label in labels) {
            if (label.isEmpty() || label.length > 63) return false
            if (label.startsWith('-') || label.endsWith('-')) return false
            if (!label.all { it.isLetterOrDigit() || it == '-' }) return false
        }
        val tld = labels.last()
        if (tld.length < 2) return false
        return tld.startsWith("xn--", ignoreCase = true) || tld.all { it.isLetter() }
    }
}
