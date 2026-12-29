package com.zenkit.browser.domain

/**
 * 本地持久化的标签页快照。
 * 只保存地址与标题；回退栈、滚动位置与表单状态不跨进程保存。
 * [url] 为空表示内置主页。
 */
data class SavedTab(
    val url: String = "",
    val title: String = "",
)
