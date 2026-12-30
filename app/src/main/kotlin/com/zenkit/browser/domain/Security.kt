package com.zenkit.browser.domain

/** HTTPS 访问策略：关闭 / 优先（失败可回退）/ 仅 HTTPS。 */
enum class HttpsPolicy(val key: String) {
    OFF("off"),
    PREFER("prefer"),
    ONLY("only"),
    ;

    companion object {
        fun fromKey(key: String?): HttpsPolicy = entries.firstOrNull { it.key == key } ?: OFF
    }
}

/** SSL 证书问题类型，与 Android SslError 的 primaryError 编码一一对应。 */
enum class SslProblem(val description: String) {
    NOT_YET_VALID("证书尚未生效"),
    EXPIRED("证书已过期"),
    HOST_MISMATCH("证书与站点域名不符"),
    UNTRUSTED("证书颁发机构不受信任"),
    DATE_INVALID("证书日期无效"),
    INVALID("证书无效"),
    ;

    companion object {
        /** 依据 android.net.http.SslError 常量编码解析，未知编码按「证书无效」处理。 */
        fun fromCode(code: Int): SslProblem = when (code) {
            0 -> NOT_YET_VALID
            1 -> EXPIRED
            2 -> HOST_MISMATCH
            3 -> UNTRUSTED
            4 -> DATE_INVALID
            else -> INVALID
        }
    }
}

/** 待用户确认的证书错误警告；未确认前绝不自动继续加载。 */
data class SslWarning(
    val id: String,
    val tabId: String,
    val url: String,
    val host: String,
    val problem: SslProblem,
)

/** 待用户确认的跨站外链跳转请求。 */
data class ExternalLinkRequest(
    val id: String,
    val tabId: String,
    val url: String,
    val fromHost: String,
    val toHost: String,
)

/** 导航安全判定：外链识别与 HTTPS 升级。 */
object NavigationGuard {
    /** 仅当当前页与目标均为 http/https 且主机不同才视为外链；无当前页（如新标签）不算。 */
    fun isExternalLink(currentUrl: String?, targetUrl: String): Boolean {
        val from = WebUrls.hostOf(currentUrl) ?: return false
        val to = WebUrls.hostOf(targetUrl) ?: return false
        return from != to
    }

    /** http:// 前缀升级为 https://，其余原样返回。 */
    fun upgradeToHttps(url: String): String = if (url.startsWith("http://", ignoreCase = true)) {
        "https://" + url.substring("http://".length)
    } else {
        url
    }
}
