package com.zenkit.browser.domain

/**
 * 浏览器设置。
 *
 * @param homepage 主页地址；为空表示使用内置主页（常用站点快捷入口）。
 * @param fontScalePercent 网页字号百分比，见 [BrowserFontSize]。
 * @param blockingEnabled 广告 / 统计 / 跟踪 / 社交组件拦截总开关。
 */
data class BrowserSettings(
    val homepage: String = "",
    val searchEngine: SearchEngine = SearchEngine.BAIDU,
    val fontScalePercent: Int = BrowserFontSize.NORMAL.percent,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val blockingEnabled: Boolean = true,
)
