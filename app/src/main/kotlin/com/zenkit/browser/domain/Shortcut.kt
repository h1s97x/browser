package com.zenkit.browser.domain

/** 主页快捷入口。 */
data class Shortcut(
    val id: String,
    val title: String,
    val url: String,
)

/** 首次启动时的默认快捷入口。 */
object DefaultShortcuts {
    val items: List<Shortcut> = listOf(
        Shortcut("baidu", "百度", "https://www.baidu.com"),
        Shortcut("bing", "必应", "https://cn.bing.com"),
        Shortcut("bilibili", "哔哩哔哩", "https://www.bilibili.com"),
        Shortcut("zhihu", "知乎", "https://www.zhihu.com"),
        Shortcut("weibo", "微博", "https://m.weibo.cn"),
        Shortcut("github", "GitHub", "https://github.com"),
        Shortcut("douban", "豆瓣", "https://www.douban.com"),
        Shortcut("taobao", "淘宝", "https://www.taobao.com"),
    )
}
