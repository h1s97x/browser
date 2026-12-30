package com.zenkit.browser.data

import com.zenkit.browser.domain.Bookmark
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.domain.DefaultShortcuts
import com.zenkit.browser.domain.HistoryEntry
import com.zenkit.browser.domain.PrivacyStorage
import com.zenkit.browser.domain.SavedTab
import com.zenkit.browser.domain.Shortcut
import kotlinx.coroutines.flow.Flow

/** 本地持久化的完整快照。[loaded] 为 false 表示尚未从磁盘读出。 */
data class BrowserStoreState(
    val settings: BrowserSettings = BrowserSettings(),
    val shortcuts: List<Shortcut> = DefaultShortcuts.items,
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val tabs: List<SavedTab> = emptyList(),
    val currentTabIndex: Int = 0,
    val privacy: PrivacyStorage = PrivacyStorage(),
    val loaded: Boolean = false,
)

/** 浏览器本地数据仓库（设置、快捷入口、书签、历史、标签页快照）。 */
interface BrowserStore {
    val state: Flow<BrowserStoreState>

    suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings)
    suspend fun updateShortcuts(transform: (List<Shortcut>) -> List<Shortcut>)
    suspend fun updateBookmarks(transform: (List<Bookmark>) -> List<Bookmark>)
    suspend fun updateHistory(transform: (List<HistoryEntry>) -> List<HistoryEntry>)

    /** 保存当前标签页列表与选中下标（用于下次启动恢复）。 */
    suspend fun updateTabs(tabs: List<SavedTab>, currentIndex: Int)

    /** 更新隐私拦截持久化数据（放行站点集合与累计拦截总数）。 */
    suspend fun updatePrivacy(transform: (PrivacyStorage) -> PrivacyStorage)
}
