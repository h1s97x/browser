package com.zenkit.browser.session

/** 已关闭但可恢复的标签页快照（仅保存在内存，重启应用后清空）。 */
data class RecentlyClosedTab(
    val id: String,
    val url: String,
    val title: String,
    val closedAt: Long,
) {
    val displayTitle: String
        get() = title.ifBlank { url }
}
