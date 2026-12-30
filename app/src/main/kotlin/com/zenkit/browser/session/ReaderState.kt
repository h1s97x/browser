package com.zenkit.browser.session

import com.zenkit.browser.domain.ReaderArticle

/** 阅读模式背景配色（浅色 / 纸张 / 深色，深色主题下各界面自动取对应暗色变体）。 */
enum class ReaderBackground {
    LIGHT,
    PAPER,
    DARK,
}

/** 阅读模式行距档位。 */
enum class ReaderLineSpacing(val factor: Float) {
    COMPACT(1.45f),
    NORMAL(1.7f),
    RELAXED(2.0f),
}

/**
 * 阅读模式状态：绑定到某个标签页的一次提取结果与排版偏好。
 * 仅内存保存；导航、切换 / 关闭标签、进出无痕时清空。
 */
data class ReaderState(
    val tabId: String,
    val article: ReaderArticle,
    val fontIndex: Int = 1,
    val background: ReaderBackground = ReaderBackground.LIGHT,
    val lineSpacing: ReaderLineSpacing = ReaderLineSpacing.NORMAL,
) {
    companion object {
        /** 可选正文字号（sp），[fontIndex] 为该表下标。 */
        val FONT_SIZES = listOf(15, 17, 19, 22, 25)
    }
}
