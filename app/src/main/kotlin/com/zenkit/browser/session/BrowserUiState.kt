package com.zenkit.browser.session

import com.zenkit.browser.domain.BlockSummary
import com.zenkit.browser.domain.Bookmark
import com.zenkit.browser.domain.BookmarkOps
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.domain.DefaultShortcuts
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.ExternalLinkRequest
import com.zenkit.browser.domain.HistoryEntry
import com.zenkit.browser.domain.PagePermissionRequest
import com.zenkit.browser.domain.RecentlyClosedTab
import com.zenkit.browser.domain.Shortcut
import com.zenkit.browser.domain.SiteBlockCount
import com.zenkit.browser.domain.SslWarning

/** 隐私拦截面板数据：本次会话计数、累计总数（本地持久化）、按站点计数与放行集合。 */
data class PrivacyStats(
    val session: BlockSummary = BlockSummary(),
    val total: Long = 0L,
    val sites: List<SiteBlockCount> = emptyList(),
    val allowedSites: Set<String> = emptySet(),
)

/** 待用户确认的下载请求（展示用；下载参数由会话层暂存）。 */
data class DownloadPrompt(
    val id: String,
    val tabId: String,
    val url: String,
    val fileName: String,
    val host: String,
)

/** 浏览器主界面的完整状态。 */
data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val currentTabId: String = "",
    val settings: BrowserSettings = BrowserSettings(),
    val shortcuts: List<Shortcut> = DefaultShortcuts.items,
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val incognito: Boolean = false,
    val downloads: List<DownloadItem> = emptyList(),
    val downloadsLoaded: Boolean = false,
    val loaded: Boolean = false,
    /** 当前等待用户回答的网页 JS 弹窗（alert / confirm / prompt）。 */
    val jsDialog: JsDialogRequest? = null,
    /** 当前等待用户选择的网页权限请求（摄像头 / 麦克风 / 定位等）。 */
    val permissionRequest: PagePermissionRequest? = null,
    /** 页内查找栏状态。 */
    val findInPage: FindInPageState = FindInPageState(),
    /** 最近关闭的标签页：最新在前，普通会话持久化保存；无痕模式下不记录，进入或退出无痕时清空。 */
    val recentlyClosed: List<RecentlyClosedTab> = emptyList(),
    /** 隐私拦截统计（会话计数仅内存，累计总数与放行站点持久化）。 */
    val privacy: PrivacyStats = PrivacyStats(),
    /** 阅读模式：非 null 时以干净排版覆盖当前标签页内容。 */
    val reader: ReaderState? = null,
    /** 当前等待用户确认的 SSL 证书警告；未确认前加载保持挂起。 */
    val sslWarning: SslWarning? = null,
    /** 当前等待用户确认的跨站外链跳转。 */
    val externalLink: ExternalLinkRequest? = null,
    /** 当前等待用户确认的下载请求。 */
    val downloadPrompt: DownloadPrompt? = null,
) {
    val currentTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == currentTabId } ?: tabs.firstOrNull()

    val isCurrentBookmarked: Boolean
        get() = currentTab?.let { !it.isHome && BookmarkOps.contains(bookmarks, it.url) } ?: false
}
