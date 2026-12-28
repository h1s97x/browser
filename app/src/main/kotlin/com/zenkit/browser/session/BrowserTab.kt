package com.zenkit.browser.session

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
