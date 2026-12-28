package com.zenkit.browser.domain

/** 网页字号档位，映射为 WebView 的 textZoom 百分比。 */
enum class BrowserFontSize(val percent: Int) {
    SMALL(85),
    NORMAL(100),
    LARGE(115),
    HUGE(130),
    ;

    companion object {
        fun fromPercent(percent: Int): BrowserFontSize =
            entries.firstOrNull { it.percent == percent } ?: NORMAL
    }
}
