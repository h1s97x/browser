package com.zenkit.browser.domain

/** 已关闭但可恢复的标签页快照（普通会话持久化保存，重启应用后仍可恢复）。 */
data class RecentlyClosedTab(
    val id: String,
    val url: String,
    val title: String,
    val closedAt: Long,
) {
    val displayTitle: String
        get() = title.ifBlank { url }
}
