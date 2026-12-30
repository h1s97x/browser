package com.zenkit.browser.domain

/**
 * 浏览器设置。
 *
 * @param homepage 主页地址；为空表示使用内置主页（常用站点快捷入口）。
 * @param fontScalePercent 网页字号百分比，见 [BrowserFontSize]。
 * @param blockingEnabled 广告 / 统计 / 跟踪 / 社交组件拦截总开关。
 * @param httpsPolicy HTTPS 访问策略：关闭 / 优先（失败回退）/ 仅 HTTPS。
 * @param confirmExternalLinks 跨站外链跳转前是否需要用户确认。
 * @param confirmDownloads 下载开始前是否需要用户确认。
 * @param readerFontIndex 阅读模式正文字号下标（默认 1）。
 * @param readerBackground 阅读模式背景配色。
 * @param readerLineSpacing 阅读模式行距档位。
 */
data class BrowserSettings(
    val homepage: String = "",
    val searchEngine: SearchEngine = SearchEngine.BAIDU,
    val fontScalePercent: Int = BrowserFontSize.NORMAL.percent,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val blockingEnabled: Boolean = true,
    val httpsPolicy: HttpsPolicy = HttpsPolicy.OFF,
    val confirmExternalLinks: Boolean = false,
    val confirmDownloads: Boolean = false,
    val readerFontIndex: Int = 1,
    val readerBackground: ReaderBackground = ReaderBackground.LIGHT,
    val readerLineSpacing: ReaderLineSpacing = ReaderLineSpacing.NORMAL,
)
