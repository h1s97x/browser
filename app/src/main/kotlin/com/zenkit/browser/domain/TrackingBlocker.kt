package com.zenkit.browser.domain

/** 拦截类别：广告、统计脚本、跟踪器、社交组件。 */
enum class BlockCategory {
    ADVERTISING,
    ANALYTICS,
    TRACKING,
    SOCIAL,
}

/** 一组拦截计数：总数与按类别细分。 */
data class BlockSummary(
    val count: Int = 0,
    val byCategory: Map<BlockCategory, Int> = emptyMap(),
) {
    fun plus(category: BlockCategory): BlockSummary = BlockSummary(
        count = count + 1,
        byCategory = byCategory + (category to (byCategory[category] ?: 0) + 1),
    )
}

/** 某个站点（页面主机）累计拦截的请求数，用于隐私面板按站点展示。 */
data class SiteBlockCount(
    val host: String,
    val count: Int,
)

/** 隐私拦截的本地持久化数据：用户放行（不拦截）的站点集合与累计拦截总数。 */
data class PrivacyStorage(
    val allowedSites: Set<String> = emptySet(),
    val totalBlocked: Long = 0L,
)

/**
 * 广告 / 统计 / 跟踪 / 社交组件拦截规则（纯 Kotlin 主机后缀黑名单）。
 *
 * 仅拦截第三方子资源：请求主机与页面主机相同（第一方）时不拦截；
 * 用户可对站点放行（[allowedSites] 含请求主机或页面主机时不拦截）。
 * 规则为内置静态列表，不联网更新、不上报任何数据。
 */
object TrackingBlocker {
    private val rules: Map<String, BlockCategory> = mapOf(
        // 广告联盟与广告投放
        "doubleclick.net" to BlockCategory.ADVERTISING,
        "googlesyndication.com" to BlockCategory.ADVERTISING,
        "googleadservices.com" to BlockCategory.ADVERTISING,
        "adservice.google.com" to BlockCategory.ADVERTISING,
        "adnxs.com" to BlockCategory.ADVERTISING,
        "criteo.com" to BlockCategory.ADVERTISING,
        "criteo.net" to BlockCategory.ADVERTISING,
        "taboola.com" to BlockCategory.ADVERTISING,
        "outbrain.com" to BlockCategory.ADVERTISING,
        "pubmatic.com" to BlockCategory.ADVERTISING,
        "rubiconproject.com" to BlockCategory.ADVERTISING,
        "openx.net" to BlockCategory.ADVERTISING,
        "amazon-adsystem.com" to BlockCategory.ADVERTISING,
        "moatads.com" to BlockCategory.ADVERTISING,
        "2mdn.net" to BlockCategory.ADVERTISING,
        "adsafeprotected.com" to BlockCategory.ADVERTISING,
        "adform.net" to BlockCategory.ADVERTISING,
        "smartadserver.com" to BlockCategory.ADVERTISING,
        "casalemedia.com" to BlockCategory.ADVERTISING,
        "contextweb.com" to BlockCategory.ADVERTISING,
        "indexww.com" to BlockCategory.ADVERTISING,
        "sharethrough.com" to BlockCategory.ADVERTISING,
        "teads.tv" to BlockCategory.ADVERTISING,
        "yieldmo.com" to BlockCategory.ADVERTISING,
        "lijit.com" to BlockCategory.ADVERTISING,
        "pos.baidu.com" to BlockCategory.ADVERTISING,
        "cpro.baidu.com" to BlockCategory.ADVERTISING,
        "tanx.com" to BlockCategory.ADVERTISING,
        "alimama.com" to BlockCategory.ADVERTISING,
        "gdt.qq.com" to BlockCategory.ADVERTISING,
        "mediav.com" to BlockCategory.ADVERTISING,
        "admaster.com.cn" to BlockCategory.ADVERTISING,
        // 统计与分析脚本
        "google-analytics.com" to BlockCategory.ANALYTICS,
        "googletagmanager.com" to BlockCategory.ANALYTICS,
        "hotjar.com" to BlockCategory.ANALYTICS,
        "hotjar.io" to BlockCategory.ANALYTICS,
        "mixpanel.com" to BlockCategory.ANALYTICS,
        "segment.io" to BlockCategory.ANALYTICS,
        "amplitude.com" to BlockCategory.ANALYTICS,
        "scorecardresearch.com" to BlockCategory.ANALYTICS,
        "chartbeat.com" to BlockCategory.ANALYTICS,
        "chartbeat.net" to BlockCategory.ANALYTICS,
        "quantserve.com" to BlockCategory.ANALYTICS,
        "cnzz.com" to BlockCategory.ANALYTICS,
        "umeng.com" to BlockCategory.ANALYTICS,
        "umengcloud.com" to BlockCategory.ANALYTICS,
        "hm.baidu.com" to BlockCategory.ANALYTICS,
        "growingio.com" to BlockCategory.ANALYTICS,
        "clarity.ms" to BlockCategory.ANALYTICS,
        "mc.yandex.ru" to BlockCategory.ANALYTICS,
        "miaozhen.com" to BlockCategory.ANALYTICS,
        // 跨站跟踪器 / 数据交换
        "facebook.net" to BlockCategory.TRACKING,
        "demdex.net" to BlockCategory.TRACKING,
        "bluekai.com" to BlockCategory.TRACKING,
        "krxd.net" to BlockCategory.TRACKING,
        "imrworldwide.com" to BlockCategory.TRACKING,
        "everesttech.net" to BlockCategory.TRACKING,
        "mathtag.com" to BlockCategory.TRACKING,
        "agkn.com" to BlockCategory.TRACKING,
        "bidr.io" to BlockCategory.TRACKING,
        "adsrvr.org" to BlockCategory.TRACKING,
        "tapad.com" to BlockCategory.TRACKING,
        "exelator.com" to BlockCategory.TRACKING,
        "owneriq.net" to BlockCategory.TRACKING,
        // 社交分享 / 嵌入组件
        "platform.twitter.com" to BlockCategory.SOCIAL,
        "syndication.twitter.com" to BlockCategory.SOCIAL,
        "sharethis.com" to BlockCategory.SOCIAL,
        "addthis.com" to BlockCategory.SOCIAL,
        "addtoany.com" to BlockCategory.SOCIAL,
    )

    /** 按主机后缀匹配拦截类别（`a.b.example.com` 命中 `example.com`）；未命中返回 null。 */
    fun categoryOf(host: String): BlockCategory? {
        val normalized = host.lowercase().trim('.')
        if (normalized.isEmpty()) return null
        rules[normalized]?.let { return it }
        return rules.entries.firstOrNull { (domain, _) -> normalized.endsWith(".$domain") }?.value
    }

    /**
     * 判断是否应拦截该子资源请求：返回拦截类别，null 表示放行。
     * [pageUrl] 为当前页面主帧地址（可为 null）；第一方请求与已放行站点不拦截。
     */
    fun shouldBlock(
        requestUrl: String,
        pageUrl: String?,
        enabled: Boolean,
        allowedSites: Set<String>,
    ): BlockCategory? {
        if (!enabled) return null
        val host = WebUrls.hostOf(requestUrl) ?: return null
        val category = categoryOf(host) ?: return null
        val pageHost = WebUrls.hostOf(pageUrl)
        if (pageHost != null && host == pageHost) return null
        if (host in allowedSites) return null
        if (pageHost != null && pageHost in allowedSites) return null
        return category
    }
}
