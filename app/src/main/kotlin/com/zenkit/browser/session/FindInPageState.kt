package com.zenkit.browser.session

/**
 * 页内查找状态。
 * [matches] 为当前页面匹配总数；[activeMatch] 为 1 基的当前匹配序号，0 表示无匹配。
 */
data class FindInPageState(
    val visible: Boolean = false,
    val query: String = "",
    val matches: Int = 0,
    val activeMatch: Int = 0,
)
