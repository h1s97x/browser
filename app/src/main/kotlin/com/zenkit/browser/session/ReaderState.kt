package com.zenkit.browser.session

import com.zenkit.browser.domain.ReaderArticle
import com.zenkit.browser.domain.ReaderBackground
import com.zenkit.browser.domain.ReaderLineSpacing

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
