package com.zenkit.browser.session

import com.zenkit.browser.domain.BlockSummary

/** 主帧加载失败信息。 */
data class BrowserError(
    val url: String,
    val description: String,
)

/**
 * 单个标签页的界面状态。
 *
 * `url` 为空表示内置主页（常用站点快捷入口，不显示 WebView）。
 */
data class BrowserTab(
    val id: String,
    val url: String = "",
    val title: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val error: BrowserError? = null,
    /** 当前页面已拦截的广告 / 跟踪等子资源计数（新导航时清零）。 */
    val blocked: BlockSummary = BlockSummary(),
    /** 当前页面已拦截的 http 明文子资源（混合内容）计数（新导航时清零）。 */
    val mixedContentBlocked: Int = 0,
) {
    val isHome: Boolean get() = url.isEmpty()

    /** 标签列表与标题栏展示用名称。 */
    val displayTitle: String
        get() = when {
            isHome -> "主页"
            error != null -> "无法打开网页"
            title.isNotBlank() -> title
            else -> url
        }
}
