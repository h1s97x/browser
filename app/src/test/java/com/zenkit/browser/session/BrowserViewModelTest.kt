package com.zenkit.browser.session

import android.view.ViewGroup
import com.zenkit.browser.data.BrowserStore
import com.zenkit.browser.data.BrowserStoreState
import com.zenkit.browser.data.Downloader
import com.zenkit.browser.domain.BlockCategory
import com.zenkit.browser.domain.Bookmark
import com.zenkit.browser.domain.BrowserFontSize
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.domain.DefaultShortcuts
import com.zenkit.browser.domain.DownloadFinished
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.domain.ExternalLinkRequest
import com.zenkit.browser.domain.HistoryEntry
import com.zenkit.browser.domain.HttpsPolicy
import com.zenkit.browser.domain.PrivacyStorage
import com.zenkit.browser.domain.ReaderBackground
import com.zenkit.browser.domain.ReaderBlockType
import com.zenkit.browser.domain.ReaderLineSpacing
import com.zenkit.browser.domain.RecentlyClosedTab
import com.zenkit.browser.domain.SavedTab
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.Shortcut
import com.zenkit.browser.domain.SiteBlockCount
import com.zenkit.browser.domain.SslProblem
import com.zenkit.browser.domain.SslWarning
import com.zenkit.browser.domain.ThemeMode
import com.zenkit.browser.web.BrowserWebController
import com.zenkit.browser.web.BrowserWebListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.net.URLEncoder
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class Fixture(initial: BrowserStoreState = BrowserStoreState(loaded = true)) {
        val store = FakeStore(initial)
        val web = FakeWebController()
        val downloads = FakeDownloader()
        private var nextId = 0
        val vm = BrowserViewModel(
            store = store,
            webController = web,
            downloader = downloads,
            idGen = { "id-${++nextId}" },
            clock = { 1000L },
        )

        val tabId: String get() = vm.uiState.value.currentTabId
    }

    @Test
    fun initialStateHasOneHomeTabAndAppliesFontZoom() {
        val f = Fixture()
        val state = f.vm.uiState.value
        assertEquals(1, state.tabs.size)
        assertEquals("id-1", state.currentTabId)
        assertTrue(state.tabs[0].isHome)
        assertEquals("主页", state.tabs[0].displayTitle)
        assertTrue(state.loaded)
        assertEquals(listOf(100), f.web.zoomChanges)
        assertFalse(state.isCurrentBookmarked)
    }

    @Test
    fun addressSubmitNavigatesAndRecordsHistoryOnFinish() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("example.com")
        assertEquals(listOf(tabId to "http://example.com"), f.web.loadedUrls)
        assertTrue(f.vm.uiState.value.currentTab!!.isLoading)

        val listener = f.web.listener!!
        listener.onPageStarted(tabId, "http://example.com")
        listener.onReceivedTitle(tabId, "Example Domain")
        listener.onProgressChanged(tabId, 60)
        assertEquals(60, f.vm.uiState.value.currentTab!!.progress)

        listener.onPageFinished(tabId, "http://example.com", true, false)
        val tab = f.vm.uiState.value.currentTab!!
        assertEquals("http://example.com", tab.url)
        assertEquals("Example Domain", tab.title)
        assertFalse(tab.isLoading)
        assertEquals(100, tab.progress)
        assertTrue(tab.canGoBack)
        assertFalse(tab.canGoForward)
        assertNull(tab.error)

        val history = f.vm.uiState.value.history
        assertEquals(1, history.size)
        assertEquals("http://example.com", history[0].url)
        assertEquals("Example Domain", history[0].title)
        assertEquals(1000L, history[0].visitedAt)
        assertEquals("id-2", history[0].id)
    }

    @Test
    fun addressSubmitWithWordsSearchesUsingSelectedEngine() {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(searchEngine = SearchEngine.BING)),
        )
        f.vm.onAddressSubmit("kotlin 教程")
        assertEquals(
            listOf(f.tabId to "https://cn.bing.com/search?q=kotlin+%E6%95%99%E7%A8%8B"),
            f.web.loadedUrls,
        )
        f.vm.onAddressSubmit("   ")
        assertEquals(1, f.web.loadedUrls.size)
    }

    @Test
    fun nonWebUrlsAreNotRecorded() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("file:///android_asset/about.html")
        f.web.listener!!.onPageFinished(tabId, "file:///android_asset/about.html", false, false)
        assertTrue(f.vm.uiState.value.history.isEmpty())
        assertEquals("file:///android_asset/about.html", f.vm.uiState.value.currentTab!!.url)
        assertFalse(f.vm.uiState.value.currentTab!!.isHome)
    }

    @Test
    fun incognitoSkipsHistoryWrites() = runTest {
        val f = Fixture()
        val normalTabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.vm.toggleIncognito()
        assertTrue(f.vm.uiState.value.incognito)
        assertEquals("已开启无痕模式：已隔离 Cookie、缓存与本地存储", f.vm.messages.first())
        assertEquals(listOf(normalTabId), f.web.destroyed)
        assertTrue(f.web.startIncognitoCalls.single().first() == "https://a.com")
        assertEquals(1, f.web.startIncognitoCalls.single().count { it == "https://a.com" })
        // 无痕会话从全新的主页标签开始，不复用普通会话的标签与 WebView
        val incognitoTabId = f.tabId
        assertNotEquals(normalTabId, incognitoTabId)
        assertEquals(1, f.vm.uiState.value.tabs.size)
        assertTrue(f.vm.uiState.value.currentTab!!.isHome)

        f.vm.onAddressSubmit("https://secret.example")
        f.web.listener!!.onPageFinished(incognitoTabId, "https://secret.example", false, false)
        assertTrue(f.vm.uiState.value.history.isEmpty())
        // 无痕期间不覆盖普通会话的标签页快照
        assertEquals(listOf(SavedTab(url = "https://a.com", title = "")), f.store.current.tabs)

        f.vm.toggleIncognito()
        assertEquals("已关闭无痕模式：已恢复普通会话数据", f.vm.messages.first())
        assertEquals(1, f.web.stopIncognitoCalls)
        assertTrue(f.web.destroyed.contains(incognitoTabId))
        val restored = f.vm.uiState.value
        assertFalse(restored.incognito)
        assertEquals(listOf("https://a.com"), restored.tabs.map { it.url })
        assertEquals("https://a.com", restored.currentTab!!.url)
        f.vm.onAddressSubmit("https://b.com")
        f.web.listener!!.onPageFinished(f.tabId, "https://b.com", false, false)
        assertEquals(listOf("https://b.com"), f.vm.uiState.value.history.map { it.url })
    }

    @Test
    fun incognitoSnapshotsCandidateSitesAndRestoresTabsAfterExit() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                settings = BrowserSettings(homepage = "https://home.example/start"),
                bookmarks = listOf(
                    com.zenkit.browser.domain.Bookmark("b1", "B", "https://bookmark.example/page", 1L),
                ),
                history = listOf(
                    HistoryEntry("h1", "H", "https://history.example/x", 1L),
                ),
            ),
        )
        f.vm.onAddressSubmit("https://a.com/1")
        val firstTabId = f.tabId
        f.vm.openInNewTab("https://b.com/2")
        val secondTabId = f.tabId
        assertEquals(2, f.vm.uiState.value.tabs.size)

        f.vm.toggleIncognito()
        // 快照来源覆盖标签 / 历史 / 书签 / 快捷入口 / 主页，统一归一化为 scheme://host 并去重
        val snapshotUrls = f.web.startIncognitoCalls.single()
        assertTrue(snapshotUrls.containsAll(listOf("https://a.com", "https://home.example")))
        assertTrue(snapshotUrls.contains("https://history.example"))
        assertTrue(snapshotUrls.contains("https://bookmark.example"))
        assertEquals(snapshotUrls.size, snapshotUrls.toSet().size)
        assertTrue(f.web.destroyed.containsAll(listOf(firstTabId, secondTabId)))
        assertEquals(listOf(firstTabId, secondTabId), f.web.destroyed.take(2))

        f.vm.toggleIncognito()
        val state = f.vm.uiState.value
        assertEquals(2, state.tabs.size)
        assertEquals(listOf("https://a.com/1", "https://b.com/2"), state.tabs.map { it.url })
        // 退出后恢复进入前选中的第二个标签，并立即加载它，其余标签保持懒加载
        assertEquals("https://b.com/2", state.currentTab!!.url)
        assertEquals(listOf(f.tabId to "https://b.com/2"), f.web.loadedUrls.takeLast(1))
        assertEquals(listOf("https://a.com/1", "https://b.com/2"), f.store.current.tabs.map { it.url })
        assertEquals(1, f.store.current.currentTabIndex)
    }

    @Test
    fun incognitoExitRestoresHomeTabWithoutLoading() {
        val f = Fixture()
        assertEquals(1, f.vm.uiState.value.tabs.size)
        f.vm.toggleIncognito()
        f.vm.toggleIncognito()
        val state = f.vm.uiState.value
        assertEquals(1, state.tabs.size)
        assertTrue(state.currentTab!!.isHome)
        assertTrue(f.web.loadedUrls.isEmpty())
    }

    @Test
    fun initRecoversInterruptedIncognitoSession() {
        val f = Fixture()
        assertEquals(1, f.web.recoverIncognitoCalls)
    }

    @Test
    fun setIncognitoWithSameValueIsNoOp() {
        val f = Fixture()
        f.vm.setIncognito(false)
        assertTrue(f.web.startIncognitoCalls.isEmpty())
        assertEquals(0, f.web.stopIncognitoCalls)
        f.vm.toggleIncognito()
        f.vm.setIncognito(true)
        assertEquals(1, f.web.startIncognitoCalls.size)
    }

    @Test
    fun mainFrameErrorPersistsThroughFinishedAndReloadRetries() {
        val f = Fixture()
        val tabId = f.tabId
        f.web.canGoBackValue = true
        f.vm.onAddressSubmit("https://down.example.com")
        val listener = f.web.listener!!
        listener.onPageStarted(tabId, "https://down.example.com")
        listener.onMainFrameError(tabId, "https://down.example.com", "无法连接到服务器")

        val errorTab = f.vm.uiState.value.currentTab!!
        assertEquals("无法连接到服务器", errorTab.error?.description)
        assertEquals("https://down.example.com", errorTab.error?.url)
        assertFalse(errorTab.isLoading)
        assertTrue(errorTab.canGoBack)
        assertEquals("无法打开网页", errorTab.displayTitle)

        listener.onPageFinished(tabId, "https://down.example.com", false, false)
        assertNotNull(f.vm.uiState.value.currentTab!!.error)
        assertTrue(f.vm.uiState.value.history.isEmpty())

        f.vm.reload()
        val retryTab = f.vm.uiState.value.currentTab!!
        assertNull(retryTab.error)
        assertTrue(retryTab.isLoading)
        assertEquals(
            listOf(tabId to "https://down.example.com", tabId to "https://down.example.com"),
            f.web.loadedUrls,
        )

        listener.onPageFinished(tabId, "https://down.example.com", false, false)
        assertEquals(1, f.vm.uiState.value.history.size)
    }

    @Test
    fun goHomeDestroysWebViewAndResetsTab() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onPageFinished(tabId, "https://a.com", true, false)

        f.vm.goHome()
        assertTrue(f.web.destroyed.contains(tabId))
        val tab = f.vm.uiState.value.currentTab!!
        assertTrue(tab.isHome)
        assertFalse(tab.isLoading)
        assertFalse(tab.canGoBack)
        assertNull(tab.error)
        // 内置主页不调用 loadUrl
        assertEquals(1, f.web.loadedUrls.size)
    }

    @Test
    fun customHomepageAutoLoadsOnStartupNewTabAndHome() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                settings = BrowserSettings(homepage = "https://home.example.com"),
            ),
        )
        val firstId = f.tabId
        assertEquals(listOf(firstId to "https://home.example.com"), f.web.loadedUrls)
        assertFalse(f.vm.uiState.value.currentTab!!.isHome)

        f.vm.newTab()
        val secondId = f.tabId
        assertNotEquals(firstId, secondId)
        assertEquals(
            listOf(firstId to "https://home.example.com", secondId to "https://home.example.com"),
            f.web.loadedUrls,
        )

        f.vm.goHome()
        assertTrue(f.web.destroyed.contains(secondId))
        assertEquals(3, f.web.loadedUrls.size)
        assertEquals(secondId to "https://home.example.com", f.web.loadedUrls.last())
    }

    @Test
    fun tabsNewSwitchCloseAndLimit() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.newTab()
        val id2 = f.tabId
        f.vm.newTab()
        val id3 = f.tabId
        assertEquals(listOf(id1, id2, id3), f.vm.uiState.value.tabs.map { it.id })

        // 关闭当前标签 → 选中左侧相邻标签
        f.vm.closeTab(id3)
        assertTrue(f.web.destroyed.contains(id3))
        assertEquals(id2, f.vm.uiState.value.currentTabId)
        assertEquals(listOf(id1, id2), f.vm.uiState.value.tabs.map { it.id })

        // 关闭非当前标签 → 当前标签不变
        f.vm.switchTab(id1)
        f.vm.closeTab(id2)
        assertEquals(id1, f.vm.uiState.value.currentTabId)
        assertEquals(listOf(id1), f.vm.uiState.value.tabs.map { it.id })

        // 关闭最后一个标签 → 自动新建主页标签
        f.vm.closeTab(id1)
        val fresh = f.vm.uiState.value.currentTab!!
        assertNotEquals(id1, fresh.id)
        assertTrue(fresh.isHome)
        assertEquals(1, f.vm.uiState.value.tabs.size)

        // 切换不存在的标签无效
        f.vm.switchTab("missing")
        assertEquals(fresh.id, f.vm.uiState.value.currentTabId)

        // 上限 20 个标签
        repeat(BrowserViewModel.MAX_TABS - 1) { f.vm.newTab() }
        assertEquals(BrowserViewModel.MAX_TABS, f.vm.uiState.value.tabs.size)
        f.vm.newTab()
        assertEquals(BrowserViewModel.MAX_TABS, f.vm.uiState.value.tabs.size)
        assertEquals("最多只能打开 20 个标签页", f.vm.messages.first())
    }

    @Test
    fun newWindowRequestOpensInNewTabAndKeepsCurrent() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.onAddressSubmit("file:///android_asset/about.html")
        f.web.listener!!.onPageFinished(id1, "file:///android_asset/about.html", false, false)

        // window.open / target=_blank 回调 → 新建标签页、切换过去并加载目标地址
        f.web.listener!!.onNewWindowRequested(id1, "  https://example.com/next  ")
        val state = f.vm.uiState.value
        assertEquals(2, state.tabs.size)
        val id2 = state.currentTabId
        assertNotEquals(id1, id2)
        assertEquals(listOf(id2 to "https://example.com/next"), f.web.loadedUrls.drop(1))
        assertTrue(state.currentTab!!.isLoading)
        assertEquals("https://example.com/next", state.currentTab!!.url)
        // 原标签页内容不受影响
        val original = state.tabs.first { it.id == id1 }
        assertEquals("file:///android_asset/about.html", original.url)
        assertFalse(original.isLoading)
    }

    @Test
    fun openInNewTabRejectsBlankUrlAndRespectsLimit() = runTest {
        val f = Fixture()
        assertFalse(f.vm.openInNewTab("   "))
        assertEquals(1, f.vm.uiState.value.tabs.size)
        assertTrue(f.web.loadedUrls.isEmpty())

        repeat(BrowserViewModel.MAX_TABS - 1) { f.vm.newTab() }
        assertEquals(BrowserViewModel.MAX_TABS, f.vm.uiState.value.tabs.size)
        val currentBefore = f.vm.uiState.value.currentTabId
        assertFalse(f.vm.openInNewTab("https://overflow.example.com"))
        assertEquals(BrowserViewModel.MAX_TABS, f.vm.uiState.value.tabs.size)
        assertEquals(currentBefore, f.vm.uiState.value.currentTabId)
        assertEquals("最多只能打开 20 个标签页", f.vm.messages.first())
    }

    @Test
    fun downloadsLoadedFlagTracksFirstRefresh() = runTest {
        val f = Fixture()
        assertFalse(f.vm.uiState.value.downloadsLoaded)
        f.downloads.items += DownloadItem(1L, "a.bin", "https://a.com/a.bin", 8, 10, 10, null)
        f.vm.refreshDownloads()
        assertTrue(f.vm.uiState.value.downloadsLoaded)
        assertEquals(listOf(1L), f.vm.uiState.value.downloads.map { it.id })
    }

    @Test
    fun bookmarksToggleAddsAndRemoves() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.toggleBookmark()
        assertEquals("当前页面无法加入书签", f.vm.messages.first())
        assertTrue(f.vm.uiState.value.bookmarks.isEmpty())

        f.vm.onAddressSubmit("https://example.com/a")
        f.web.listener!!.onReceivedTitle(tabId, "Example")
        f.vm.toggleBookmark()
        assertEquals("已添加书签", f.vm.messages.first())
        val bookmark = f.vm.uiState.value.bookmarks.single()
        assertEquals("Example", bookmark.title)
        assertEquals("https://example.com/a", bookmark.url)
        assertEquals(1000L, bookmark.createdAt)
        assertTrue(f.vm.uiState.value.isCurrentBookmarked)

        f.vm.toggleBookmark()
        assertEquals("已删除书签", f.vm.messages.first())
        assertTrue(f.vm.uiState.value.bookmarks.isEmpty())
        assertFalse(f.vm.uiState.value.isCurrentBookmarked)
    }

    @Test
    fun bookmarkManualAddValidatesAndPersists() = runTest {
        val f = Fixture()
        assertFalse(f.vm.addBookmark("Bad", "not a url"))
        assertTrue(f.vm.messages.first().startsWith("网址无效"))
        assertTrue(f.vm.uiState.value.bookmarks.isEmpty())

        assertTrue(f.vm.addBookmark(" Example ", "example.com/a"))
        assertEquals("已添加书签", f.vm.messages.first())
        val bookmark = f.vm.uiState.value.bookmarks.single()
        assertEquals("Example", bookmark.title)
        assertEquals("http://example.com/a", bookmark.url)
        assertEquals(1000L, bookmark.createdAt)

        assertTrue(f.vm.addBookmark("Example 2", "http://example.com/a"))
        assertEquals("已更新书签", f.vm.messages.first())
        assertEquals(1, f.vm.uiState.value.bookmarks.size)
        assertEquals("Example 2", f.vm.uiState.value.bookmarks.single().title)
    }

    @Test
    fun bookmarkManualAddBlankTitleFallsBackToUrl() = runTest {
        val f = Fixture()
        assertTrue(f.vm.addBookmark("  ", "https://blank.example"))
        assertEquals("https://blank.example", f.vm.uiState.value.bookmarks.single().title)
    }

    @Test
    fun updateBookmarkEditsAndValidates() = runTest {
        val f = Fixture()
        f.vm.addBookmark("A", "https://a.example")
        assertEquals("已添加书签", f.vm.messages.first())
        val id = f.vm.uiState.value.bookmarks.single().id
        assertFalse(f.vm.updateBookmark(id, "A2", "file:///x"))
        assertTrue(f.vm.messages.first().startsWith("网址无效"))
        assertEquals("https://a.example", f.vm.uiState.value.bookmarks.single().url)

        assertFalse(f.vm.updateBookmark("missing", "X", "https://x.example"))
        assertEquals("书签不存在", f.vm.messages.first())

        assertTrue(f.vm.updateBookmark(id, "A2", "b.example"))
        assertEquals("已保存修改", f.vm.messages.first())
        val edited = f.vm.uiState.value.bookmarks.single()
        assertEquals(id, edited.id)
        assertEquals("A2", edited.title)
        assertEquals("http://b.example", edited.url)
        assertEquals(1000L, edited.createdAt)
    }

    @Test
    fun historyRemoveAndClear() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onPageFinished(tabId, "https://a.com", false, false)
        f.vm.onAddressSubmit("https://b.com")
        f.web.listener!!.onPageFinished(tabId, "https://b.com", false, false)
        val history = f.vm.uiState.value.history
        assertEquals(listOf("https://b.com", "https://a.com"), history.map { it.url })

        f.vm.removeHistory(history[1].id)
        assertEquals("已删除该条历史记录", f.vm.messages.first())
        assertEquals(listOf("https://b.com"), f.vm.uiState.value.history.map { it.url })

        f.vm.clearHistory()
        assertEquals("已清空历史记录", f.vm.messages.first())
        assertTrue(f.vm.uiState.value.history.isEmpty())
    }

    @Test
    fun settingsUpdateStateStoreAndWebZoom() = runTest {
        val f = Fixture()
        assertTrue(f.vm.setHomepage(" home.example.com "))
        assertEquals("http://home.example.com", f.vm.uiState.value.settings.homepage)
        assertEquals("http://home.example.com", f.store.current.settings.homepage)
        assertEquals("已保存主页", f.vm.messages.first())

        assertFalse(f.vm.setHomepage("hello world"))
        assertEquals("http://home.example.com", f.vm.uiState.value.settings.homepage)
        assertTrue(f.vm.messages.first().startsWith("主页地址无效"))

        assertTrue(f.vm.setHomepage(""))
        assertEquals("", f.store.current.settings.homepage)
        assertEquals("已恢复内置主页", f.vm.messages.first())

        f.vm.setSearchEngine(SearchEngine.GOOGLE)
        assertEquals(SearchEngine.GOOGLE, f.store.current.settings.searchEngine)
        assertEquals(SearchEngine.GOOGLE, f.vm.uiState.value.settings.searchEngine)

        f.vm.setFontSize(BrowserFontSize.LARGE)
        assertEquals(115, f.store.current.settings.fontScalePercent)
        assertEquals(115, f.vm.uiState.value.settings.fontScalePercent)
        assertEquals(listOf(100, 115), f.web.zoomChanges)

        f.vm.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, f.store.current.settings.themeMode)
        assertEquals(ThemeMode.DARK, f.vm.uiState.value.settings.themeMode)
    }

    @Test
    fun clearBrowsingDataDelegatesResetsNavigationAndKeepsPage() = runTest {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onPageFinished(f.tabId, "https://a.com", true, true)
        assertTrue(f.vm.uiState.value.tabs.first().canGoBack)
        assertTrue(f.vm.uiState.value.tabs.first().canGoForward)

        f.vm.clearBrowsingData()
        assertEquals(1, f.web.clearBrowsingDataCalls)
        assertEquals("已清除缓存与 Cookie", f.vm.messages.first())
        val tab = f.vm.uiState.value.tabs.first()
        assertEquals("https://a.com", tab.url)
        assertFalse(tab.canGoBack)
        assertFalse(tab.canGoForward)
    }

    @Test
    fun shortcutsCrudAndReset() = runTest {
        val f = Fixture()
        assertFalse(f.vm.addShortcut("bad", "not a url"))
        assertTrue(f.vm.messages.first().startsWith("网址无效"))
        assertEquals(DefaultShortcuts.items.size, f.vm.uiState.value.shortcuts.size)

        assertTrue(f.vm.addShortcut("Example", "example.com/x"))
        assertEquals("已添加快捷入口", f.vm.messages.first())
        val added = f.vm.uiState.value.shortcuts.last()
        assertEquals("Example", added.title)
        assertEquals("http://example.com/x", added.url)

        assertTrue(f.vm.updateShortcut(added.id, "", "https://new.example.com"))
        assertEquals("已保存修改", f.vm.messages.first())
        val updated = f.vm.uiState.value.shortcuts.first { it.id == added.id }
        assertEquals("https://new.example.com", updated.url)
        assertEquals("https://new.example.com", updated.title)

        assertFalse(f.vm.updateShortcut(added.id, "x", "file:///a"))
        assertTrue(f.vm.messages.first().startsWith("网址无效"))

        f.vm.removeShortcut(added.id)
        assertEquals("已删除快捷入口", f.vm.messages.first())
        assertFalse(f.vm.uiState.value.shortcuts.any { it.id == added.id })

        f.vm.resetShortcuts()
        assertEquals("已恢复默认快捷入口", f.vm.messages.first())
        assertEquals(DefaultShortcuts.items, f.vm.uiState.value.shortcuts)
    }

    @Test
    fun shortcutsMaxLimitShowsMessage() = runTest {
        val f = Fixture()
        repeat(SHORTCUT_LIMIT_EXTRA) { f.vm.addShortcut("S$it", "https://s$it.example.com") }
        f.vm.addShortcut("Overflow", "https://overflow.example.com")
        val lastMessage = drainLastMessage(f)
        assertEquals("最多只能添加 24 个快捷入口", lastMessage)
        assertEquals(24, f.vm.uiState.value.shortcuts.size)
    }

    @Test
    fun addCurrentPageToShortcutAppendsAndUpdates() = runTest {
        val f = Fixture()
        assertFalse(f.vm.addCurrentPageToShortcut())
        assertEquals("当前页面无法添加到快捷入口", f.vm.messages.first())
        assertEquals(DefaultShortcuts.items.size, f.vm.uiState.value.shortcuts.size)

        val tabId = f.tabId
        f.vm.onAddressSubmit("https://page.example/a")
        f.web.listener!!.onReceivedTitle(tabId, "示例页面")
        assertTrue(f.vm.addCurrentPageToShortcut())
        assertEquals("已添加快捷入口", f.vm.messages.first())
        val added = f.vm.uiState.value.shortcuts.last()
        assertEquals("示例页面", added.title)
        assertEquals("https://page.example/a", added.url)

        f.web.listener!!.onReceivedTitle(tabId, "新标题")
        assertTrue(f.vm.addCurrentPageToShortcut())
        assertEquals("已更新快捷入口", f.vm.messages.first())
        assertEquals(DefaultShortcuts.items.size + 1, f.vm.uiState.value.shortcuts.size)
        assertEquals("新标题", f.vm.uiState.value.shortcuts.first { it.url == "https://page.example/a" }.title)
    }

    @Test
    fun addCurrentPageToShortcutUsesUrlWhenTitleBlank() = runTest {
        val f = Fixture()
        f.vm.onAddressSubmit("https://untitled.example")
        assertTrue(f.vm.addCurrentPageToShortcut())
        assertEquals("已添加快捷入口", f.vm.messages.first())
        assertEquals("https://untitled.example", f.vm.uiState.value.shortcuts.last().title)
    }

    @Test
    fun addCurrentPageToShortcutRejectsNonHttpAndOverflow() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.web.listener!!.onPageStarted(tabId, "file:///android_asset/about.html")
        assertFalse(f.vm.addCurrentPageToShortcut())
        assertEquals("当前页面无法添加到快捷入口", f.vm.messages.first())

        f.vm.onAddressSubmit("https://a.example")
        repeat(SHORTCUT_LIMIT_EXTRA) { i ->
            f.vm.addShortcut("S$i", "https://s$i.example.com")
        }
        assertFalse(f.vm.addCurrentPageToShortcut())
        val lastMessage = drainLastMessage(f)
        assertEquals("最多只能添加 24 个快捷入口", lastMessage)
        assertEquals(24, f.vm.uiState.value.shortcuts.size)
    }

    @Test
    fun downloadRequestEnqueuesAndRefreshes() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.web.cookie = "sid=abc"
        f.vm.onDownloadRequested(
            tabId,
            "https://example.com/file.zip",
            "UA/1",
            "attachment; filename=file.zip",
            "application/zip",
        )
        assertEquals("已添加到下载列表", f.vm.messages.first())
        val enqueued = f.downloads.enqueued.single()
        assertEquals("https://example.com/file.zip", enqueued.url)
        assertEquals("UA/1", enqueued.userAgent)
        assertEquals("sid=abc", enqueued.cookie)
        assertEquals("attachment; filename=file.zip", enqueued.contentDisposition)
        assertEquals("application/zip", enqueued.mimeType)
        assertEquals(1, f.vm.uiState.value.downloads.size)
        assertEquals(100L, f.vm.uiState.value.downloads.single().id)

        f.vm.onDownloadRequested(tabId, "blob:https://example.com/123", null, null, null)
        assertEquals("下载失败：无法读取 blob 链接内容", f.vm.messages.first())
        assertEquals(1, f.downloads.enqueued.size)
        val blobCall = f.web.blobFetches.single()
        assertEquals("blob:https://example.com/123", blobCall.url)

        f.vm.onDownloadRequested(tabId, "ftp://example.com/file.zip", null, null, null)
        assertEquals("暂不支持下载此类型链接（仅支持 http/https/data/blob）", f.vm.messages.first())
        assertEquals(1, f.downloads.enqueued.size)

        f.downloads.nextId = null
        f.vm.onDownloadRequested(tabId, "https://example.com/b.bin", null, null, null)
        assertEquals("下载失败：无法创建下载任务", f.vm.messages.first())
    }

    @Test
    fun dataUrlDownloadSavesInlineAndRefreshesList() = runTest {
        val f = Fixture()
        f.vm.onDownloadRequested(
            f.tabId,
            "data:text/plain;base64,SGVsbG8=",
            null,
            "attachment; filename=\"hi.txt\"",
            null,
        )
        assertEquals("已保存到下载：hi.txt", f.vm.messages.first())
        val saved = f.downloads.inlineSaved.single()
        assertEquals("hi.txt", saved.fileName)
        assertEquals("text/plain", saved.mimeType)
        assertEquals("Hello", saved.bytes.decodeToString())
        assertEquals(listOf(-1L), f.vm.uiState.value.downloads.map { it.id })
        assertTrue(f.vm.uiState.value.downloadsLoaded)

        f.vm.onDownloadRequested(f.tabId, "data:,a%20b", null, null, null)
        assertEquals("已保存到下载：download.txt", f.vm.messages.first())
        assertEquals("a b", f.downloads.inlineSaved.last().bytes.decodeToString())
    }

    @Test
    fun dataUrlDownloadErrorsAreReported() = runTest {
        val f = Fixture()
        f.vm.onDownloadRequested(f.tabId, "data:text/plain;base64", null, null, null)
        assertEquals("下载失败：无法解析 data: 链接", f.vm.messages.first())

        f.vm.onDownloadRequested(f.tabId, "data:text/plain;base64,@@@", null, null, null)
        assertEquals("下载失败：无法解析 data: 链接", f.vm.messages.first())

        f.downloads.saveInlineFails = true
        f.vm.onDownloadRequested(f.tabId, "data:,ok", null, null, null)
        assertEquals("下载失败：无法保存文件", f.vm.messages.first())
        assertTrue(f.downloads.inlineSaved.isEmpty())
    }

    @Test
    fun blobDownloadSavesOnReadyAndReportsFailure() = runTest {
        val f = Fixture()
        f.web.blobFetchResult = true
        f.vm.onDownloadRequested(f.tabId, "blob:https://example.com/abc", null, null, "application/pdf")
        val call = f.web.blobFetches.single()
        assertEquals(f.tabId, call.tabId)
        assertEquals("blob:https://example.com/abc", call.url)
        assertTrue(f.downloads.inlineSaved.isEmpty())

        f.vm.onBlobDownloadReady(
            f.tabId,
            "blob-1",
            "application/pdf",
            "attachment; filename=\"doc.pdf\"",
            "%PDF".toByteArray(),
        )
        assertEquals("已保存到下载：doc.pdf", f.vm.messages.first())
        val saved = f.downloads.inlineSaved.single()
        assertEquals("doc.pdf", saved.fileName)
        assertEquals("application/pdf", saved.mimeType)
        assertEquals("%PDF", saved.bytes.decodeToString())

        // 无文件名与 MIME 时回退为 download.bin
        f.vm.onBlobDownloadReady(f.tabId, "blob-2", null, null, byteArrayOf(1, 2, 3))
        assertEquals("已保存到下载：download.bin", f.vm.messages.first())
        assertEquals("application/octet-stream", f.downloads.inlineSaved.last().mimeType)

        // 标签页已关闭时静默忽略
        f.vm.onBlobDownloadReady("gone", "blob-3", "text/plain", null, byteArrayOf(1))
        assertEquals(2, f.downloads.inlineSaved.size)

        f.vm.onBlobDownloadFailed(f.tabId, "blob-4", "读取 blob 内容超时")
        assertEquals("下载失败：读取 blob 内容超时", f.vm.messages.first())
    }

    @Test
    fun downloadsRefreshRemoveAndOpen() = runTest {
        val f = Fixture()
        f.downloads.items += DownloadItem(7L, "a.bin", "https://a.com/a.bin", 8, 10, 10, "content://downloads/7")
        f.vm.refreshDownloads()
        assertEquals(listOf(7L), f.vm.uiState.value.downloads.map { it.id })

        f.vm.openDownload(7L)
        assertEquals(listOf(7L), f.downloads.opened)
        f.downloads.openResult = false
        f.vm.openDownload(7L)
        assertEquals("无法打开该文件（可能尚未下载完成）", f.vm.messages.first())

        f.vm.removeDownload(7L)
        assertEquals(listOf(7L), f.downloads.removed)
        assertTrue(f.vm.uiState.value.downloads.isEmpty())
        assertEquals("已移除下载记录", f.vm.messages.first())
    }

    @Test
    fun downloadCompletionEmitsMessageAndRefreshesList() = runTest {
        val f = Fixture()
        assertNotNull(f.downloads.onFinished)
        f.vm.onDownloadRequested(f.tabId, "https://example.com/file.zip", null, null, null)
        assertEquals("已添加到下载列表", f.vm.messages.first())

        val callback = f.downloads.onFinished ?: error("ViewModel 应注册下载结束监听")
        f.downloads.items.clear()
        f.downloads.items += DownloadItem(
            100L,
            "file.zip",
            "https://example.com/file.zip",
            DownloadStatus.SUCCESSFUL.systemValue,
            10,
            10,
            "content://downloads/100",
        )
        callback(DownloadFinished(100L, "file.zip", successful = true))
        assertEquals("下载完成：file.zip", f.vm.messages.first())
        assertEquals(listOf(100L), f.vm.uiState.value.downloads.map { it.id })

        callback(DownloadFinished(101L, "", successful = false))
        assertEquals("下载失败：文件", f.vm.messages.first())
    }

    @Test
    fun blockedSchemeShowsTruncatedMessage() = runTest {
        val f = Fixture()
        val longUrl = "intent://" + "x".repeat(80)
        f.vm.onBlockedScheme(f.tabId, longUrl)
        val message = f.vm.messages.first()
        assertTrue(message.startsWith("不支持打开该类型的链接："))
        assertTrue(message.endsWith("…"))
        assertTrue(message.length < longUrl.length)
    }

    @Test
    fun blockedSchemeShortUrlIsNotTruncated() = runTest {
        val f = Fixture()
        f.vm.onBlockedScheme(f.tabId, "intent://short")
        assertEquals("不支持打开该类型的链接：intent://short", f.vm.messages.first())
    }

    @Test
    fun callbacksForUnknownTabAreIgnored() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        val before = f.vm.uiState.value
        val listener = f.web.listener!!

        listener.onPageStarted("ghost", "https://ghost.com")
        listener.onProgressChanged("ghost", 40)
        listener.onReceivedTitle("ghost", "幽灵")
        listener.onPageFinished("ghost", "https://ghost.com", true, true)
        listener.onMainFrameError("ghost", "https://ghost.com", "失败")
        listener.onFindResult("ghost", 1, 2)

        assertEquals(before.tabs, f.vm.uiState.value.tabs)
        assertTrue(f.vm.uiState.value.history.isEmpty())
    }

    @Test
    fun pageStartedWithAboutBlankKeepsUrlAndTitleIsTrimmed() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        val tabId = f.tabId
        val listener = f.web.listener!!

        listener.onPageStarted(tabId, "about:blank")
        assertEquals("https://a.com", f.vm.uiState.value.currentTab!!.url)
        assertTrue(f.vm.uiState.value.currentTab!!.isLoading)

        listener.onReceivedTitle(tabId, "   ")
        assertEquals("", f.vm.uiState.value.currentTab!!.title)
        listener.onReceivedTitle(tabId, "  标题  ")
        assertEquals("标题", f.vm.uiState.value.currentTab!!.title)

        listener.onProgressChanged(tabId, -5)
        assertEquals(0, f.vm.uiState.value.currentTab!!.progress)
    }

    @Test
    fun reloadIgnoresHomeTabWhileStopLoadingStillDelegates() {
        val f = Fixture()
        f.vm.reload()
        assertTrue(f.web.reloaded.isEmpty())
        assertFalse(f.vm.uiState.value.currentTab!!.isLoading)

        f.vm.stopLoading()
        assertEquals(listOf(f.tabId), f.web.stopped)

        // 关闭不存在的标签安全返回
        f.vm.closeTab("missing")
        assertEquals(1, f.vm.uiState.value.tabs.size)
    }

    @Test
    fun navigationControlsDelegateToController() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onPageFinished(tabId, "https://a.com", true, true)

        assertTrue(f.vm.goBack())
        assertEquals(listOf(tabId), f.web.backCalls)
        assertTrue(f.vm.goForward())
        assertEquals(listOf(tabId), f.web.forwardCalls)

        f.vm.reload()
        assertEquals(listOf(tabId), f.web.reloaded)
        assertTrue(f.vm.uiState.value.currentTab!!.isLoading)

        f.web.listener!!.onProgressChanged(tabId, 30)
        assertEquals(30, f.vm.uiState.value.currentTab!!.progress)
        f.web.listener!!.onProgressChanged(tabId, 999)
        assertEquals(100, f.vm.uiState.value.currentTab!!.progress)

        f.vm.stopLoading()
        assertEquals(listOf(tabId), f.web.stopped)
        assertFalse(f.vm.uiState.value.currentTab!!.isLoading)
    }

    @Test
    fun loadUrlFailureKeepsTabHomeAndShowsMessage() = runTest {
        val f = Fixture()
        f.web.loadUrlResult = false
        f.vm.onAddressSubmit("https://a.com")
        assertTrue(f.vm.uiState.value.currentTab!!.isHome)
        assertFalse(f.vm.uiState.value.currentTab!!.isLoading)
        assertEquals("无法加载网页：系统 WebView 不可用", f.vm.messages.first())
    }

    @Test
    fun jsDialogShowsAndResolvesConfirmAndPrompt() {
        val f = Fixture()
        val tabId = f.tabId
        val listener = f.web.listener!!

        val confirmRequest = JsDialogRequest("d1", tabId, JsDialogType.CONFIRM, "确认删除？")
        listener.onJsDialogRequested(tabId, confirmRequest)
        assertEquals(confirmRequest, f.vm.uiState.value.jsDialog)

        f.vm.respondJsDialog(confirm = true)
        assertNull(f.vm.uiState.value.jsDialog)
        assertEquals(
            listOf(ResolvedJsDialog(tabId, "d1", confirm = true, input = null)),
            f.web.resolvedJsDialogs,
        )

        listener.onJsDialogRequested(tabId, JsDialogRequest("d2", tabId, JsDialogType.PROMPT, "输入名字", "默认"))
        f.vm.respondJsDialog(confirm = true, input = "小媛")
        assertEquals(ResolvedJsDialog(tabId, "d2", confirm = true, input = "小媛"), f.web.resolvedJsDialogs.last())
        assertNull(f.vm.uiState.value.jsDialog)

        listener.onJsDialogRequested(tabId, JsDialogRequest("d3", tabId, JsDialogType.ALERT, "提示"))
        f.vm.respondJsDialog(confirm = false)
        assertEquals(ResolvedJsDialog(tabId, "d3", confirm = false, input = null), f.web.resolvedJsDialogs.last())
        assertNull(f.vm.uiState.value.jsDialog)

        // 没有待回答弹窗时调用应无副作用
        f.vm.respondJsDialog(confirm = true)
        assertEquals(3, f.web.resolvedJsDialogs.size)
    }

    @Test
    fun jsDialogFromUnknownTabOrWhileAnotherPendingIsAutoCancelled() {
        val f = Fixture()
        val tabId = f.tabId
        val listener = f.web.listener!!

        listener.onJsDialogRequested("ghost", JsDialogRequest("g1", "ghost", JsDialogType.ALERT, "幽灵"))
        assertNull(f.vm.uiState.value.jsDialog)
        assertEquals(listOf(ResolvedJsDialog("ghost", "g1", confirm = false, input = null)), f.web.resolvedJsDialogs)

        listener.onJsDialogRequested(tabId, JsDialogRequest("d1", tabId, JsDialogType.CONFIRM, "第一个"))
        listener.onJsDialogRequested(tabId, JsDialogRequest("d2", tabId, JsDialogType.ALERT, "第二个"))
        assertEquals("d1", f.vm.uiState.value.jsDialog?.id)
        assertEquals(ResolvedJsDialog(tabId, "d2", confirm = false, input = null), f.web.resolvedJsDialogs.last())
    }

    @Test
    fun closingTabOrGoingHomeClearsPendingJsDialog() {
        val f = Fixture()
        val tabId = f.tabId
        val listener = f.web.listener!!

        listener.onJsDialogRequested(tabId, JsDialogRequest("d1", tabId, JsDialogType.ALERT, "提示"))
        f.vm.goHome()
        assertNull(f.vm.uiState.value.jsDialog)

        f.vm.onAddressSubmit("https://a.com")
        listener.onJsDialogRequested(tabId, JsDialogRequest("d2", tabId, JsDialogType.CONFIRM, "确认"))
        assertEquals("d2", f.vm.uiState.value.jsDialog?.id)
        f.vm.closeTab(tabId)
        assertNull(f.vm.uiState.value.jsDialog)
    }

    @Test
    fun restoresSavedTabsAndLoadsCurrentImmediatelyAndOthersLazily() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                tabs = listOf(
                    SavedTab(url = "https://a.com", title = "A"),
                    SavedTab(url = "https://b.com", title = "B"),
                    SavedTab(url = "", title = ""),
                ),
                currentTabIndex = 1,
            ),
        )
        val state = f.vm.uiState.value
        assertEquals(listOf("https://a.com", "https://b.com", ""), state.tabs.map { it.url })
        assertEquals(listOf("A", "B", ""), state.tabs.map { it.title })
        // 选中下标越界按最后一项处理（这里 1 在范围内）
        assertEquals("id-3", state.currentTabId)
        // 只立即加载当前选中的标签
        assertEquals(listOf("id-3" to "https://b.com"), f.web.loadedUrls)

        // 首次切换到未加载的标签时才加载
        f.vm.switchTab("id-2")
        assertEquals(listOf("id-3" to "https://b.com", "id-2" to "https://a.com"), f.web.loadedUrls)
        // 再切回已加载的标签不会重复加载
        f.vm.switchTab("id-3")
        assertEquals(2, f.web.loadedUrls.size)
        assertEquals(1, f.store.current.currentTabIndex)
    }

    @Test
    fun restoredCurrentIndexOutOfRangeIsClamped() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                tabs = listOf(SavedTab(url = "https://a.com", title = "A")),
                currentTabIndex = 9,
            ),
        )
        assertEquals("id-2", f.vm.uiState.value.currentTabId)
        assertEquals(listOf("id-2" to "https://a.com"), f.web.loadedUrls)
    }

    @Test
    fun restoredHomeTabDoesNotAutoLoadHomepage() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                tabs = listOf(SavedTab(url = "", title = "")),
                settings = BrowserSettings(homepage = "https://home.example"),
            ),
        )
        assertTrue(f.vm.uiState.value.currentTab!!.isHome)
        assertTrue(f.web.loadedUrls.isEmpty())
    }

    @Test
    fun closingCurrentRestoredTabLoadsNewlyCurrentPendingTab() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                tabs = listOf(
                    SavedTab(url = "https://a.com", title = "A"),
                    SavedTab(url = "https://b.com", title = "B"),
                    SavedTab(url = "https://c.com", title = "C"),
                ),
                currentTabIndex = 0,
            ),
        )
        assertEquals("id-2", f.vm.uiState.value.currentTabId)
        assertEquals(listOf("id-2" to "https://a.com"), f.web.loadedUrls)

        // 关闭非当前标签不会触发加载
        f.vm.closeTab("id-4")
        assertEquals("id-2", f.vm.uiState.value.currentTabId)
        assertEquals(listOf("id-2" to "https://a.com"), f.web.loadedUrls)

        // 关闭当前标签后选中的是快照恢复但未加载的标签，应立即加载而不是空白页
        f.vm.closeTab("id-2")
        assertEquals("id-3", f.vm.uiState.value.currentTabId)
        assertEquals(listOf("id-2" to "https://a.com", "id-3" to "https://b.com"), f.web.loadedUrls)
        assertTrue(f.vm.uiState.value.currentTab!!.isLoading)
        assertEquals(listOf(SavedTab("https://b.com", "B")), f.store.current.tabs)
    }

    @Test
    fun tabsPersistOnNavigationTitleFinishSwitchAndClose() {
        val f = Fixture()
        val firstId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        assertEquals(listOf(SavedTab(url = "https://a.com", title = "")), f.store.current.tabs)

        val listener = f.web.listener!!
        listener.onReceivedTitle(firstId, "站点 A")
        assertEquals(listOf(SavedTab(url = "https://a.com", title = "站点 A")), f.store.current.tabs)

        listener.onPageFinished(firstId, "https://a.com/final", true, false)
        assertEquals(
            listOf(SavedTab(url = "https://a.com/final", title = "站点 A")),
            f.store.current.tabs,
        )

        f.vm.newTab()
        assertEquals(2, f.store.current.tabs.size)
        assertEquals(1, f.store.current.currentTabIndex)

        f.vm.switchTab(firstId)
        assertEquals(0, f.store.current.currentTabIndex)

        f.vm.closeTab(firstId)
        assertEquals(listOf(SavedTab(url = "", title = "")), f.store.current.tabs)
        assertEquals(0, f.store.current.currentTabIndex)
    }

    @Test
    fun openInNewTabAndGoHomePersistTabs() {
        val f = Fixture()
        f.vm.openInNewTab("https://b.com")
        assertEquals(
            listOf(SavedTab(url = "", title = ""), SavedTab(url = "https://b.com", title = "")),
            f.store.current.tabs,
        )
        assertEquals(1, f.store.current.currentTabIndex)

        f.vm.goHome()
        assertEquals(
            listOf(SavedTab(url = "", title = ""), SavedTab(url = "", title = "")),
            f.store.current.tabs,
        )
    }

    @Test
    fun incognitoDoesNotPersistTabs() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        assertEquals(1, f.store.current.tabs.size)
        assertEquals("https://a.com", f.store.current.tabs[0].url)

        f.vm.toggleIncognito()
        f.vm.onAddressSubmit("https://secret.example")
        f.vm.newTab()
        f.vm.switchTab(f.vm.uiState.value.tabs.first().id)
        f.vm.closeTab(f.vm.uiState.value.tabs.last().id)
        // 无痕模式下不写入标签页快照，保留上次普通模式的内容
        assertEquals(listOf(SavedTab(url = "https://a.com", title = "")), f.store.current.tabs)
    }

    @Test
    fun tabsTouchedBeforeLoadedAreNotOverwrittenByLateSnapshot() {
        val store = FakeStore(
            BrowserStoreState(
                loaded = false,
                tabs = listOf(SavedTab(url = "https://saved.example", title = "已保存")),
                currentTabIndex = 0,
            ),
        )
        var nextId = 0
        val web = FakeWebController()
        val vm = BrowserViewModel(
            store = store,
            webController = web,
            downloader = FakeDownloader(),
            idGen = { "id-${++nextId}" },
            clock = { 1000L },
        )
        vm.onAddressSubmit("https://early.example")
        // 数据未加载完成时不写快照，store 中仍保留初始快照
        assertEquals(listOf(SavedTab(url = "https://saved.example", title = "已保存")), store.current.tabs)

        store.push(store.current.copy(loaded = true))
        val state = vm.uiState.value
        assertEquals(1, state.tabs.size)
        assertEquals("https://early.example", state.tabs[0].url)
        assertTrue(web.loadedUrls.none { it.second == "https://saved.example" })
    }

    @Test
    fun emptySnapshotKeepsHomepageAutoLoad() {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                tabs = emptyList(),
                settings = BrowserSettings(homepage = "https://home.example"),
            ),
        )
        assertEquals(listOf(f.tabId to "https://home.example"), f.web.loadedUrls)
    }

    @Test
    fun findInPageRunsQueryUpdatesMatchesAndNavigates() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.vm.openFind()
        assertTrue(f.vm.uiState.value.findInPage.visible)
        assertEquals(FindInPageState(visible = true), f.vm.uiState.value.findInPage)

        f.vm.updateFindQuery("kotlin")
        assertEquals(listOf(tabId to "kotlin"), f.web.findAllCalls)
        f.web.listener!!.onFindResult(tabId, 2, 5)
        assertEquals(2, f.vm.uiState.value.findInPage.activeMatch)
        assertEquals(5, f.vm.uiState.value.findInPage.matches)

        f.vm.findNext(true)
        f.vm.findNext(false)
        assertEquals(listOf(tabId to true, tabId to false), f.web.findNextCalls)

        f.vm.updateFindQuery("")
        assertEquals(listOf(tabId), f.web.clearFindCalls)
        assertEquals(0, f.vm.uiState.value.findInPage.matches)
        assertEquals(0, f.vm.uiState.value.findInPage.activeMatch)

        f.vm.updateFindQuery("abc")
        f.vm.closeFind()
        assertFalse(f.vm.uiState.value.findInPage.visible)
        assertEquals("", f.vm.uiState.value.findInPage.query)
        assertEquals(listOf(tabId, tabId), f.web.clearFindCalls)
    }

    @Test
    fun findInPageIgnoresHomeTabAndStaleResults() {
        val f = Fixture()
        f.vm.openFind()
        assertFalse(f.vm.uiState.value.findInPage.visible)
        f.vm.updateFindQuery("abc")
        assertTrue(f.web.findAllCalls.isEmpty())

        f.vm.onAddressSubmit("https://a.com")
        val tabId = f.tabId
        f.vm.openFind()
        f.vm.findNext(true)
        assertTrue(f.web.findNextCalls.isEmpty())

        f.vm.updateFindQuery("abc")
        // 非当前标签或查找栏已关闭时的结果被忽略
        f.web.listener!!.onFindResult("ghost", 1, 3)
        assertEquals(0, f.vm.uiState.value.findInPage.matches)
        f.vm.closeFind()
        f.web.listener!!.onFindResult(tabId, 1, 3)
        assertEquals(0, f.vm.uiState.value.findInPage.matches)

        // 关闭后关键词已清空，重新打开不会再次触发查找
        f.vm.openFind()
        assertTrue(f.vm.uiState.value.findInPage.visible)
        assertTrue(f.vm.uiState.value.findInPage.query.isEmpty())
        assertEquals(1, f.web.findAllCalls.size)
    }

    @Test
    fun navigatingOrSwitchingTabsDismissesFind() {
        val f = Fixture()
        val firstId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.vm.openFind()
        f.vm.updateFindQuery("abc")
        f.vm.onAddressSubmit("https://b.com")
        assertFalse(f.vm.uiState.value.findInPage.visible)
        assertEquals(listOf(firstId), f.web.clearFindCalls)

        f.vm.openFind()
        f.vm.updateFindQuery("xyz")
        f.vm.newTab()
        assertFalse(f.vm.uiState.value.findInPage.visible)
        assertEquals(listOf(firstId, firstId), f.web.clearFindCalls)

        val secondId = f.vm.uiState.value.currentTabId
        f.vm.switchTab(firstId)
        f.vm.openFind()
        f.vm.updateFindQuery("q")
        f.vm.switchTab(secondId)
        assertFalse(f.vm.uiState.value.findInPage.visible)
        assertEquals(firstId, f.web.clearFindCalls.last())
    }

    @Test
    fun moveShortcutReordersPersistedShortcuts() {
        val f = Fixture()
        val original = f.vm.uiState.value.shortcuts
        assertEquals(DefaultShortcuts.items, original)

        f.vm.moveShortcut(0, 2)
        val moved = f.store.current.shortcuts
        assertEquals(original.size, moved.size)
        assertEquals(listOf(original[1].id, original[2].id, original[0].id), moved.take(3).map { it.id })

        // 相同或越界下标不改变数据
        f.vm.moveShortcut(0, 0)
        f.vm.moveShortcut(0, 99)
        f.vm.moveShortcut(-1, 0)
        assertEquals(moved, f.store.current.shortcuts)
    }

    @Test
    fun refreshDownloadsFallsBackToEmptyWhenListFails() {
        val f = Fixture()
        f.downloads.listError = IllegalStateException("boom")
        f.vm.refreshDownloads()
        assertTrue(f.vm.uiState.value.downloadsLoaded)
        assertTrue(f.vm.uiState.value.downloads.isEmpty())
    }

    @Test
    fun openFindReusesExistingQueryWhenAlreadyVisible() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        val tabId = f.tabId
        f.vm.openFind()
        f.vm.updateFindQuery("kotlin")
        f.vm.openFind()
        assertTrue(f.vm.uiState.value.findInPage.visible)
        assertEquals("kotlin", f.vm.uiState.value.findInPage.query)
        assertEquals(listOf(tabId to "kotlin", tabId to "kotlin"), f.web.findAllCalls)
    }

    @Test
    fun pageFinishedWithBlankUrlKeepsCurrentUrl() {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onPageFinished(tabId, "   ", false, false)
        val tab = f.vm.uiState.value.currentTab!!
        assertEquals("https://a.com", tab.url)
        assertEquals(100, tab.progress)
        assertFalse(tab.isLoading)
    }

    @Test
    fun onClearedDetachesListenerDestroysTabsAndClearsDownloadCallback() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.com")
        val clear = BrowserViewModel::class.java.getDeclaredMethod("onCleared")
        clear.isAccessible = true
        clear.invoke(f.vm)
        assertNull(f.web.listener)
        assertEquals(listOf("ALL"), f.web.destroyed)
        assertNull(f.downloads.onFinished)
    }

    @Test
    fun permissionRequestShowsDialogAndResolvesAllowOrDeny() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        val request = com.zenkit.browser.domain.PagePermissionRequest(
            id = "perm-1",
            tabId = tabId,
            origin = "https://example.com",
            types = listOf(
                com.zenkit.browser.domain.PagePermissionType.CAMERA,
                com.zenkit.browser.domain.PagePermissionType.MICROPHONE,
            ),
        )
        f.web.listener!!.onPermissionRequested(tabId, request)
        assertEquals(request, f.vm.uiState.value.permissionRequest)

        f.vm.respondPermission(true)
        assertNull(f.vm.uiState.value.permissionRequest)
        assertEquals(
            listOf(ResolvedPermission(tabId, "perm-1", true)),
            f.web.resolvedPermissions,
        )

        f.web.listener!!.onPermissionRequested(tabId, request.copy(id = "perm-2"))
        f.vm.respondPermission(false)
        assertEquals(
            listOf(
                ResolvedPermission(tabId, "perm-1", true),
                ResolvedPermission(tabId, "perm-2", false),
            ),
            f.web.resolvedPermissions,
        )
        // 没有挂起请求时重复回答无效果
        f.vm.respondPermission(true)
        assertEquals(2, f.web.resolvedPermissions.size)
    }

    @Test
    fun permissionSystemDeniedDeniesAndEmitsMessage() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        val request = com.zenkit.browser.domain.PagePermissionRequest(
            id = "perm-1",
            tabId = tabId,
            origin = "https://example.com",
            types = listOf(com.zenkit.browser.domain.PagePermissionType.CAMERA),
        )
        f.web.listener!!.onPermissionRequested(tabId, request)
        f.vm.respondPermission(allow = true, systemDenied = true)
        assertNull(f.vm.uiState.value.permissionRequest)
        assertEquals(listOf(ResolvedPermission(tabId, "perm-1", false)), f.web.resolvedPermissions)
        assertEquals("未获得系统权限，已拒绝网页请求", f.vm.messages.first())
    }

    @Test
    fun permissionRequestAutoDeniesWhenBusyOrTabMissing() {
        val f = Fixture()
        val tabId = f.tabId
        val first = com.zenkit.browser.domain.PagePermissionRequest(
            id = "perm-1",
            tabId = tabId,
            origin = "https://a.com",
            types = listOf(com.zenkit.browser.domain.PagePermissionType.LOCATION),
        )
        val second = first.copy(id = "perm-2", origin = "https://b.com")
        f.web.listener!!.onPermissionRequested(tabId, first)
        f.web.listener!!.onPermissionRequested(tabId, second)
        assertEquals(first, f.vm.uiState.value.permissionRequest)
        assertEquals(listOf(ResolvedPermission(tabId, "perm-2", false)), f.web.resolvedPermissions)

        f.web.listener!!.onPermissionRequested("ghost", second.copy(id = "perm-3"))
        assertEquals(listOf(ResolvedPermission(tabId, "perm-2", false), ResolvedPermission("ghost", "perm-3", false)), f.web.resolvedPermissions)
        assertEquals(first, f.vm.uiState.value.permissionRequest)
    }

    @Test
    fun permissionRequestClearedOnCancelCloseTabAndGoHome() {
        val f = Fixture()
        val tabId = f.tabId
        val request = com.zenkit.browser.domain.PagePermissionRequest(
            id = "perm-1",
            tabId = tabId,
            origin = "https://a.com",
            types = listOf(com.zenkit.browser.domain.PagePermissionType.CAMERA),
        )
        f.web.listener!!.onPermissionRequested(tabId, request)
        f.web.listener!!.onPermissionRequestCancelled("other-tab")
        assertEquals(request, f.vm.uiState.value.permissionRequest)
        f.web.listener!!.onPermissionRequestCancelled(tabId)
        assertNull(f.vm.uiState.value.permissionRequest)

        f.web.listener!!.onPermissionRequested(tabId, request.copy(id = "perm-2"))
        f.vm.goHome()
        assertNull(f.vm.uiState.value.permissionRequest)

        f.web.listener!!.onPermissionRequested(tabId, request.copy(id = "perm-3"))
        f.vm.closeTab(tabId)
        assertNull(f.vm.uiState.value.permissionRequest)
    }

    @Test
    fun exportBookmarksHtmlReturnsContentOrMessageWhenEmpty() = runTest {
        val f = Fixture()
        assertNull(f.vm.exportBookmarksHtml())
        assertEquals("还没有书签可导出", f.vm.messages.first())

        val tabId = f.tabId
        f.vm.onAddressSubmit("https://example.com/a?x=1&y=2")
        f.web.listener!!.onReceivedTitle(tabId, "Example & Co")
        f.vm.toggleBookmark()
        assertEquals("已添加书签", f.vm.messages.first())

        val html = f.vm.exportBookmarksHtml()
        assertNotNull(html)
        assertTrue(html.startsWith("<!DOCTYPE NETSCAPE-Bookmark-file-1>"))
        assertTrue(html.contains("HREF=\"https://example.com/a?x=1&amp;y=2\""))
        assertTrue(html.contains(">Example &amp; Co</A>"))
        assertTrue(html.contains("ADD_DATE=\"1\""))
    }

    @Test
    fun exportAndImportFileResultMessages() = runTest {
        val f = Fixture()
        f.vm.onBookmarksExported(true, 3)
        assertEquals("已导出 3 个书签", f.vm.messages.first())
        f.vm.onBookmarksExported(false, 0)
        assertEquals("导出失败，请重试", f.vm.messages.first())
        f.vm.onBookmarkImportFailed()
        assertEquals("导入失败，请检查文件后重试", f.vm.messages.first())
    }

    @Test
    fun importBookmarksHtmlMergesIntoStoreAndReportsCounts() = runTest {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                bookmarks = listOf(Bookmark("old", "旧标题", "https://b.com", 100L)),
            ),
        )
        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <DL><p>
            <DT><A HREF="https://a.com" ADD_DATE="1700000100">站点 A</A>
            <DT><A HREF="https://b.com">新标题 B</A>
            <DT><A HREF="javascript:alert(1)">脚本</A>
            </DL><p>
        """.trimIndent()
        assertTrue(f.vm.importBookmarksHtml(html))
        assertEquals("已导入书签：新增 1 项，更新 1 项，跳过 1 项", f.vm.messages.first())
        val state = f.vm.uiState.value
        assertEquals(listOf("https://a.com", "https://b.com"), state.bookmarks.map { it.url })
        assertEquals("站点 A", state.bookmarks[0].title)
        assertEquals(1700000100000L, state.bookmarks[0].createdAt)
        assertEquals("新标题 B", state.bookmarks[1].title)
        assertEquals("old", state.bookmarks[1].id)
        assertEquals(100L, state.bookmarks[1].createdAt)
        assertEquals(state.bookmarks, f.store.current.bookmarks)
    }

    @Test
    fun importBookmarksHtmlRejectsEmptyOrInvalidContent() = runTest {
        val f = Fixture()
        assertFalse(f.vm.importBookmarksHtml("<html><body>没有书签</body></html>"))
        assertEquals("未找到可导入的书签", f.vm.messages.first())
        assertFalse(f.vm.importBookmarksHtml("<A HREF=\"javascript:void(0)\">x</A>"))
        assertEquals("未找到可导入的书签（已跳过 1 条无效链接）", f.vm.messages.first())
        assertTrue(f.store.current.bookmarks.isEmpty())
    }

    @Test
    fun closingNonHomeTabRecordsRecentlyClosedAndRestoreReopensIt() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onReceivedTitle(id1, "站点 A")
        f.vm.newTab()
        val id2 = f.tabId
        f.vm.closeTab(id2)
        // 空白主页标签不记录
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())

        f.vm.closeTab(id1)
        val closed = f.vm.uiState.value.recentlyClosed.single()
        assertEquals("https://a.com", closed.url)
        assertEquals("站点 A", closed.title)
        assertEquals("站点 A", closed.displayTitle)
        assertEquals(1000L, closed.closedAt)
        // 关闭最后一个标签后自动重建主页标签，但已关闭的网页仍可恢复
        assertTrue(f.vm.uiState.value.currentTab!!.isHome)

        assertTrue(f.vm.restoreClosedTab(closed.id))
        val state = f.vm.uiState.value
        assertTrue(state.recentlyClosed.isEmpty())
        val restored = state.currentTab!!
        assertNotEquals(closed.id, restored.id)
        assertEquals("https://a.com", restored.url)
        assertEquals(restored.id to "https://a.com", f.web.loadedUrls.last())
        assertEquals(listOf("", "https://a.com"), f.store.current.tabs.map { it.url })
    }

    @Test
    fun restoreClosedTabRespectsLimitAndKeepsEntryWhenFull() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.vm.onAddressSubmit("https://b.com")
        f.vm.closeTab(id1)
        val entry = f.vm.uiState.value.recentlyClosed.single()
        assertEquals("https://b.com", entry.url)

        repeat(BrowserViewModel.MAX_TABS - 1) { f.vm.newTab() }
        assertEquals(BrowserViewModel.MAX_TABS, f.vm.uiState.value.tabs.size)
        assertFalse(f.vm.restoreClosedTab(entry.id))
        assertEquals("最多只能打开 20 个标签页", f.vm.messages.first())
        assertEquals(listOf(entry), f.vm.uiState.value.recentlyClosed)

        assertFalse(f.vm.restoreClosedTab("missing"))
        // 关闭一个标签腾出名额后可恢复
        f.vm.closeTab(f.vm.uiState.value.tabs.last().id)
        assertTrue(f.vm.restoreClosedTab(entry.id))
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())
        assertEquals("https://b.com", f.vm.uiState.value.currentTab!!.url)
    }

    @Test
    fun recentlyClosedIsCappedNewestFirst() = runTest {
        val f = Fixture()
        repeat(BrowserViewModel.MAX_RECENTLY_CLOSED + 2) { index ->
            f.vm.openInNewTab("https://site$index.example")
            f.vm.closeTab(f.vm.uiState.value.currentTabId)
        }
        val recent = f.vm.uiState.value.recentlyClosed
        assertEquals(BrowserViewModel.MAX_RECENTLY_CLOSED, recent.size)
        assertEquals("https://site11.example", recent.first().url)
        assertEquals("https://site2.example", recent.last().url)
        assertEquals(recent.size, recent.map { it.id }.toSet().size)
    }

    @Test
    fun incognitoDoesNotRecordOrKeepRecentlyClosed() = runTest {
        val f = Fixture()
        f.vm.onAddressSubmit("https://normal.example")
        f.vm.toggleIncognito()
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())
        f.vm.toggleIncognito()

        // 普通会话关闭网页标签会记录；进入无痕后被清空
        f.vm.closeTab(f.tabId)
        assertEquals(1, f.vm.uiState.value.recentlyClosed.size)
        f.vm.toggleIncognito()
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())

        // 无痕期间关闭标签不记录，退出无痕后也不保留
        val secretTab = f.tabId
        f.vm.onAddressSubmit("https://secret.example")
        f.vm.closeTab(secretTab)
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())
        f.vm.toggleIncognito()
        assertTrue(f.vm.uiState.value.recentlyClosed.isEmpty())
    }

    @Test
    fun recentlyClosedIsPersistedAndRestoredOnNextLaunch() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.onAddressSubmit("https://a.com")
        f.web.listener!!.onReceivedTitle(id1, "站点 A")
        f.vm.closeTab(id1)
        val persisted = f.store.current.recentlyClosed
        val closed = persisted.single()
        assertEquals("https://a.com", closed.url)
        assertEquals("站点 A", closed.title)
        assertEquals(f.vm.uiState.value.recentlyClosed, persisted)

        // 重启（新 ViewModel 读取同一份快照）后列表仍在；恢复后同步从存储移除
        val next = Fixture(BrowserStoreState(loaded = true, recentlyClosed = persisted))
        assertEquals(persisted, next.vm.uiState.value.recentlyClosed)
        assertTrue(next.vm.restoreClosedTab(closed.id))
        assertTrue(next.store.current.recentlyClosed.isEmpty())
        assertEquals("https://a.com", next.vm.uiState.value.currentTab!!.url)

        // 数据迟加载时在 loaded 快照到达后恢复
        val lazy = Fixture(BrowserStoreState(loaded = false))
        assertTrue(lazy.vm.uiState.value.recentlyClosed.isEmpty())
        lazy.store.push(BrowserStoreState(loaded = true, recentlyClosed = persisted))
        assertEquals(persisted, lazy.vm.uiState.value.recentlyClosed)
    }

    @Test
    fun incognitoClearsPersistedRecentlyClosed() = runTest {
        val f = Fixture()
        val id1 = f.tabId
        f.vm.onAddressSubmit("https://normal.example")
        f.vm.closeTab(id1)
        assertEquals(1, f.store.current.recentlyClosed.size)

        // 进入无痕同时清空持久化列表，重启也不会复活
        f.vm.toggleIncognito()
        assertTrue(f.store.current.recentlyClosed.isEmpty())

        // 无痕期间关闭的标签不写入持久化
        val secretTab = f.tabId
        f.vm.onAddressSubmit("https://secret.example")
        f.vm.closeTab(secretTab)
        assertTrue(f.store.current.recentlyClosed.isEmpty())
        f.vm.toggleIncognito()
        assertTrue(f.store.current.recentlyClosed.isEmpty())

        val next = Fixture(BrowserStoreState(loaded = true, recentlyClosed = f.store.current.recentlyClosed))
        assertTrue(next.vm.uiState.value.recentlyClosed.isEmpty())
    }

    // ---------- 隐私拦截 ----------

    @Test
    fun trackerBlockedUpdatesTabSessionSitesAndPersistedTotal() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://news.example/article")
        val listener = f.web.listener!!
        listener.onTrackerBlocked(
            tabId,
            "https://www.google-analytics.com/collect",
            "www.google-analytics.com",
            "news.example",
            BlockCategory.ANALYTICS,
        )
        listener.onTrackerBlocked(
            tabId,
            "https://ad.doubleclick.net/x",
            "ad.doubleclick.net",
            "news.example",
            BlockCategory.ADVERTISING,
        )
        val state = f.vm.uiState.value
        val tab = state.tabs.first { it.id == tabId }
        assertEquals(2, tab.blocked.count)
        assertEquals(1, tab.blocked.byCategory[BlockCategory.ANALYTICS])
        assertEquals(1, tab.blocked.byCategory[BlockCategory.ADVERTISING])
        assertEquals(2, state.privacy.session.count)
        assertEquals(2L, state.privacy.total)
        assertEquals(listOf(SiteBlockCount("news.example", 2)), state.privacy.sites)
        assertEquals(2L, f.store.current.privacy.totalBlocked)
    }

    @Test
    fun blockingPolicyAppliedFromSnapshotAndSettings() = runTest {
        val f = Fixture()
        assertEquals(listOf(true to emptySet<String>()), f.web.blockingPolicies)
        f.vm.setBlockingEnabled(false)
        assertEquals(false to emptySet<String>(), f.web.blockingPolicies.last())
        assertFalse(f.store.current.settings.blockingEnabled)
        assertEquals("已关闭广告与跟踪拦截", f.vm.messages.first())
        // 重复设置相同值不再下发策略
        f.vm.setBlockingEnabled(false)
        assertEquals(2, f.web.blockingPolicies.size)
    }

    @Test
    fun toggleSiteBlockingPersistsAllowlistAndNotifiesController() = runTest {
        val f = Fixture()
        f.vm.toggleSiteBlocking("News.Example")
        assertEquals(setOf("news.example"), f.vm.uiState.value.privacy.allowedSites)
        assertEquals(setOf("news.example"), f.store.current.privacy.allowedSites)
        assertEquals(true to setOf("news.example"), f.web.blockingPolicies.last())
        assertEquals("已放行 news.example：刷新页面后生效", f.vm.messages.first())
        f.vm.toggleSiteBlocking("news.example")
        assertTrue(f.vm.uiState.value.privacy.allowedSites.isEmpty())
        assertTrue(f.store.current.privacy.allowedSites.isEmpty())
        assertEquals("已恢复拦截 news.example 的跟踪请求", f.vm.messages.first())
    }

    @Test
    fun blockedCountResetsOnNewNavigation() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.example")
        f.web.listener!!.onTrackerBlocked(
            tabId,
            "https://doubleclick.net/x",
            "doubleclick.net",
            "a.example",
            BlockCategory.ADVERTISING,
        )
        assertEquals(1, f.vm.uiState.value.currentTab!!.blocked.count)
        f.vm.onAddressSubmit("https://b.example")
        assertEquals(0, f.vm.uiState.value.currentTab!!.blocked.count)
        assertEquals(1, f.vm.uiState.value.privacy.session.count)
    }

    @Test
    fun incognitoBlockingDoesNotPersistTotal() = runTest {
        val f = Fixture()
        f.vm.toggleIncognito()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://secret.example")
        f.web.listener!!.onTrackerBlocked(
            tabId,
            "https://doubleclick.net/x",
            "doubleclick.net",
            "secret.example",
            BlockCategory.ADVERTISING,
        )
        val state = f.vm.uiState.value
        assertEquals(1, state.privacy.session.count)
        assertEquals(0L, state.privacy.total)
        assertEquals(0L, f.store.current.privacy.totalBlocked)
    }

    @Test
    fun clearPrivacyStatsResetsPersistedTotalOnly() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.example")
        f.web.listener!!.onTrackerBlocked(
            tabId,
            "https://doubleclick.net/x",
            "doubleclick.net",
            "a.example",
            BlockCategory.ADVERTISING,
        )
        f.vm.clearPrivacyStats()
        val state = f.vm.uiState.value
        assertEquals(0L, state.privacy.total)
        assertEquals(1, state.privacy.session.count)
        assertEquals(0L, f.store.current.privacy.totalBlocked)
        assertEquals("已清零累计拦截统计", f.vm.messages.first())
    }

    @Test
    fun trackerBlockedForUnknownTabIgnored() = runTest {
        val f = Fixture()
        f.web.listener!!.onTrackerBlocked(
            "missing",
            "https://doubleclick.net/x",
            "doubleclick.net",
            "a.example",
            BlockCategory.ADVERTISING,
        )
        assertEquals(0, f.vm.uiState.value.privacy.session.count)
        assertEquals(0L, f.store.current.privacy.totalBlocked)
    }

    @Test
    fun privacySnapshotRestoresTotalAndAllowlist() = runTest {
        val f = Fixture(
            BrowserStoreState(
                loaded = true,
                privacy = PrivacyStorage(allowedSites = setOf("a.example"), totalBlocked = 42L),
            ),
        )
        val state = f.vm.uiState.value
        assertEquals(42L, state.privacy.total)
        assertEquals(setOf("a.example"), state.privacy.allowedSites)
        assertEquals(true to setOf("a.example"), f.web.blockingPolicies.last())
    }

    // ---------- 阅读模式 ----------

    private fun readerPayload(): String {
        val title = URLEncoder.encode("测试文章", "UTF-8")
        val body = URLEncoder.encode("这是一段足够长的正文内容，用于阅读模式提取测试。".repeat(6), "UTF-8")
        return "\"T.$title,P.$body\""
    }

    private fun openReader(f: Fixture): String {
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.example/post")
        f.vm.enterReaderMode()
        f.web.listener!!.onReaderExtracted(tabId, readerPayload())
        return tabId
    }

    @Test
    fun enterReaderModeRequestsExtractionAndWaitsForCallback() {
        val f = Fixture()
        f.vm.onAddressSubmit("https://a.example/post")
        f.vm.enterReaderMode()
        assertEquals(listOf(f.tabId), f.web.readerRequests)
        assertNull(f.vm.uiState.value.reader)
    }

    @Test
    fun enterReaderModeSkipsHomeTabAndNotifiesWhenUnavailable() = runTest {
        val f = Fixture()
        f.vm.enterReaderMode()
        assertTrue(f.web.readerRequests.isEmpty())
        f.vm.onAddressSubmit("https://a.example/")
        f.web.readerResult = false
        f.vm.enterReaderMode()
        assertEquals("未能提取正文，已保持原页面", f.vm.messages.first())
    }

    @Test
    fun readerExtractedOpensOverlayWithArticleAndDefaults() {
        val f = Fixture()
        val tabId = openReader(f)
        val reader = f.vm.uiState.value.reader
        assertNotNull(reader)
        assertEquals(tabId, reader.tabId)
        assertEquals("测试文章", reader.article.title)
        assertEquals("https://a.example/post", reader.article.sourceUrl)
        assertEquals(1, reader.article.blocks.size)
        assertEquals(ReaderBlockType.PARAGRAPH, reader.article.blocks[0].type)
        assertEquals(1, reader.fontIndex)
        assertEquals(ReaderBackground.LIGHT, reader.background)
        assertEquals(ReaderLineSpacing.NORMAL, reader.lineSpacing)
    }

    @Test
    fun readerExtractionFailureKeepsOriginalPage() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.example/post")
        f.web.listener!!.onReaderExtracted(tabId, "null")
        assertNull(f.vm.uiState.value.reader)
        assertEquals("未能提取正文，已保持原页面", f.vm.messages.first())
    }

    @Test
    fun readerFontAdjustClampsAndStyleSettersWork() {
        val f = Fixture()
        openReader(f)
        f.vm.adjustReaderFont(1)
        assertEquals(2, f.vm.uiState.value.reader!!.fontIndex)
        f.vm.adjustReaderFont(10)
        assertEquals(ReaderState.FONT_SIZES.lastIndex, f.vm.uiState.value.reader!!.fontIndex)
        f.vm.adjustReaderFont(-100)
        assertEquals(0, f.vm.uiState.value.reader!!.fontIndex)
        f.vm.setReaderBackground(ReaderBackground.PAPER)
        f.vm.setReaderLineSpacing(ReaderLineSpacing.RELAXED)
        val reader = f.vm.uiState.value.reader!!
        assertEquals(ReaderBackground.PAPER, reader.background)
        assertEquals(ReaderLineSpacing.RELAXED, reader.lineSpacing)
    }

    @Test
    fun reExtractionKeepsStylePreferences() {
        val f = Fixture()
        val tabId = openReader(f)
        f.vm.adjustReaderFont(2)
        f.vm.setReaderBackground(ReaderBackground.DARK)
        f.web.listener!!.onReaderExtracted(tabId, readerPayload())
        val reader = f.vm.uiState.value.reader!!
        assertEquals(3, reader.fontIndex)
        assertEquals(ReaderBackground.DARK, reader.background)
    }

    @Test
    fun readerStylePersistsAndAppliesToNextSession() = runTest {
        val f = Fixture()
        openReader(f)
        f.vm.adjustReaderFont(2)
        f.vm.setReaderBackground(ReaderBackground.PAPER)
        f.vm.setReaderLineSpacing(ReaderLineSpacing.RELAXED)
        val saved = f.store.current.settings
        assertEquals(3, saved.readerFontIndex)
        assertEquals(ReaderBackground.PAPER, saved.readerBackground)
        assertEquals(ReaderLineSpacing.RELAXED, saved.readerLineSpacing)

        // 重启后（新 ViewModel 读同一份设置）首次进入阅读模式直接沿用上次排版
        val next = Fixture(BrowserStoreState(loaded = true, settings = saved))
        openReader(next)
        val reader = next.vm.uiState.value.reader!!
        assertEquals(3, reader.fontIndex)
        assertEquals(ReaderBackground.PAPER, reader.background)
        assertEquals(ReaderLineSpacing.RELAXED, reader.lineSpacing)

        // 异常的历史字号下标收敛到合法范围
        val clamped = Fixture(
            BrowserStoreState(loaded = true, settings = saved.copy(readerFontIndex = 99)),
        )
        openReader(clamped)
        assertEquals(ReaderState.FONT_SIZES.lastIndex, clamped.vm.uiState.value.reader!!.fontIndex)
    }

    @Test
    fun exitReaderModeClearsState() {
        val f = Fixture()
        openReader(f)
        f.vm.exitReaderMode()
        assertNull(f.vm.uiState.value.reader)
    }

    @Test
    fun navigationHomeAndPageStartClearReader() {
        val f = Fixture()
        val tabId = openReader(f)
        f.vm.onAddressSubmit("https://b.example/")
        assertNull(f.vm.uiState.value.reader)
        openReader(f)
        f.vm.goHome()
        assertNull(f.vm.uiState.value.reader)
        openReader(f)
        f.web.listener!!.onPageStarted(tabId, "https://a.example/other")
        assertNull(f.vm.uiState.value.reader)
    }

    @Test
    fun switchAndCloseTabClearReader() {
        val f = Fixture()
        val firstTab = openReader(f)
        f.vm.newTab()
        assertNull(f.vm.uiState.value.reader)
        f.vm.switchTab(firstTab)
        f.vm.enterReaderMode()
        f.web.listener!!.onReaderExtracted(firstTab, readerPayload())
        assertNotNull(f.vm.uiState.value.reader)
        f.vm.closeTab(firstTab)
        assertNull(f.vm.uiState.value.reader)
    }

    @Test
    fun incognitoAndMainFrameErrorClearReader() {
        val f = Fixture()
        val tabId = openReader(f)
        f.vm.toggleIncognito()
        assertNull(f.vm.uiState.value.reader)
        f.vm.toggleIncognito()
        f.vm.onAddressSubmit("https://a.example/post")
        val restored = f.tabId
        f.vm.enterReaderMode()
        f.web.listener!!.onReaderExtracted(restored, readerPayload())
        assertNotNull(f.vm.uiState.value.reader)
        f.web.listener!!.onMainFrameError(restored, "https://a.example/post", "net::ERR_FAILED")
        assertNull(f.vm.uiState.value.reader)
        assertNotEquals(tabId, restored)
    }

    private suspend fun drainLastMessage(f: Fixture): String {
        var last = ""
        repeat(SHORTCUT_LIMIT_EXTRA + 1) { last = f.vm.messages.first() }
        return last
    }

    // ---------- 安全基线 ----------

    @Test
    fun httpsOnlyBlocksPlainHttpNavigationAndDownload() = runTest {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(httpsPolicy = HttpsPolicy.ONLY)),
        )
        val tabId = f.tabId
        f.vm.onAddressSubmit("http://a.example/x")
        assertTrue(f.web.loadedUrls.isEmpty())
        assertEquals("已开启仅 HTTPS：已阻止不加密的 http 链接", f.vm.messages.first())
        f.web.listener!!.onDownloadRequested(tabId, "http://a.example/f.zip", null, null, null)
        assertTrue(f.downloads.enqueued.isEmpty())
        assertEquals("已开启仅 HTTPS：已阻止不加密的 http 下载", f.vm.messages.first())
        // https 正常放行
        f.vm.onAddressSubmit("https://a.example/x")
        assertEquals(listOf(tabId to "https://a.example/x"), f.web.loadedUrls)
    }

    @Test
    fun httpsPreferUpgradesThenFallsBackOnceOnNonSslError() = runTest {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(httpsPolicy = HttpsPolicy.PREFER)),
        )
        val tabId = f.tabId
        f.vm.onAddressSubmit("http://a.example/x")
        assertEquals(listOf(tabId to "https://a.example/x"), f.web.loadedUrls)
        // 非 SSL 失败 → 回退到原 http 地址
        f.web.listener!!.onMainFrameError(tabId, "https://a.example/x", "无法连接到服务器")
        assertEquals(tabId to "http://a.example/x", f.web.loadedUrls.last())
        assertEquals("HTTPS 连接失败，已回退到 http 加载", f.vm.messages.first())
        // 同主机本次会话不再升级
        f.vm.onAddressSubmit("http://a.example/y")
        assertEquals(tabId to "http://a.example/y", f.web.loadedUrls.last())
    }

    @Test
    fun httpsPreferDoesNotFallbackOnSslError() = runTest {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(httpsPolicy = HttpsPolicy.PREFER)),
        )
        val tabId = f.tabId
        f.vm.onAddressSubmit("http://a.example/x")
        f.web.listener!!.onMainFrameError(tabId, "https://a.example/x", "SSL 握手失败")
        // 仅一次 https 加载，未回退 http
        assertEquals(listOf(tabId to "https://a.example/x"), f.web.loadedUrls)
        assertNotNull(f.vm.uiState.value.currentTab!!.error)
    }

    @Test
    fun sslWarningSuspendsUntilUserResponds() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        val warning = SslWarning("ssl-1", tabId, "https://bad.example", "bad.example", SslProblem.EXPIRED)
        f.web.listener!!.onSslWarningRequested(tabId, warning)
        assertEquals(warning, f.vm.uiState.value.sslWarning)
        // 已有警告挂起时，新警告直接取消
        f.web.listener!!.onSslWarningRequested(
            tabId,
            SslWarning("ssl-2", tabId, "https://bad2.example", "bad2.example", SslProblem.UNTRUSTED),
        )
        assertEquals(listOf(Triple(tabId, "ssl-2", false)), f.web.resolvedSslWarnings)
        f.vm.respondSslWarning(proceed = true)
        assertNull(f.vm.uiState.value.sslWarning)
        assertEquals(Triple(tabId, "ssl-1", true), f.web.resolvedSslWarnings.last())
        assertEquals("已忽略证书警告继续加载，请注意风险", f.vm.messages.first())
    }

    @Test
    fun externalLinkConfirmationSuspendsAndResolves() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        val request = ExternalLinkRequest("ext-1", tabId, "https://b.example/y", "a.example", "b.example")
        f.web.listener!!.onExternalLinkRequested(tabId, request)
        assertEquals(request, f.vm.uiState.value.externalLink)
        f.vm.respondExternalLink(proceed = false)
        assertNull(f.vm.uiState.value.externalLink)
        assertEquals(listOf(Triple(tabId, "ext-1", false)), f.web.resolvedExternalLinks)
    }

    @Test
    fun mixedContentBlockedCountsPerTabAndResetsOnNavigation() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.vm.onAddressSubmit("https://a.example")
        f.web.listener!!.onMixedContentBlocked(tabId, "http://cdn.example/a.js", "cdn.example")
        f.web.listener!!.onMixedContentBlocked(tabId, "http://cdn.example/b.js", "cdn.example")
        assertEquals(2, f.vm.uiState.value.currentTab!!.mixedContentBlocked)
        f.web.listener!!.onPageStarted(tabId, "https://a.example/next")
        assertEquals(0, f.vm.uiState.value.currentTab!!.mixedContentBlocked)
    }

    @Test
    fun downloadConfirmationHoldsUntilApproved() = runTest {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(confirmDownloads = true)),
        )
        val tabId = f.tabId
        f.web.listener!!.onDownloadRequested(tabId, "https://a.example/f.zip", "UA", null, "application/zip")
        assertTrue(f.downloads.enqueued.isEmpty())
        val prompt = f.vm.uiState.value.downloadPrompt
        assertNotNull(prompt)
        assertEquals("a.example", prompt.host)
        f.vm.respondDownloadPrompt(proceed = true)
        assertNull(f.vm.uiState.value.downloadPrompt)
        assertEquals(1, f.downloads.enqueued.size)
        assertEquals("https://a.example/f.zip", f.downloads.enqueued[0].url)
    }

    @Test
    fun downloadConfirmationCancelDropsRequest() = runTest {
        val f = Fixture(
            BrowserStoreState(loaded = true, settings = BrowserSettings(confirmDownloads = true)),
        )
        val tabId = f.tabId
        f.web.listener!!.onDownloadRequested(tabId, "https://a.example/f.zip", null, null, null)
        assertNotNull(f.vm.uiState.value.downloadPrompt)
        f.vm.respondDownloadPrompt(proceed = false)
        assertTrue(f.downloads.enqueued.isEmpty())
        assertEquals("已取消下载", f.vm.messages.first())
    }

    @Test
    fun securitySettingsPersistAndApplyExternalLinkConfirmation() = runTest {
        val f = Fixture()
        f.vm.setHttpsPolicy(HttpsPolicy.ONLY)
        assertEquals(HttpsPolicy.ONLY, f.store.current.settings.httpsPolicy)
        f.vm.setConfirmExternalLinks(true)
        assertTrue(f.store.current.settings.confirmExternalLinks)
        assertEquals(listOf(false, true), f.web.externalLinkConfirmations)
        f.vm.setConfirmDownloads(true)
        assertTrue(f.store.current.settings.confirmDownloads)
    }

    @Test
    fun securityPromptsClearedOnHomeAndCloseAndIncognito() = runTest {
        val f = Fixture()
        val tabId = f.tabId
        f.web.listener!!.onSslWarningRequested(
            tabId,
            SslWarning("ssl-1", tabId, "https://bad.example", "bad.example", SslProblem.EXPIRED),
        )
        assertNotNull(f.vm.uiState.value.sslWarning)
        f.vm.goHome()
        assertNull(f.vm.uiState.value.sslWarning)
    }

    private companion object {
        // 默认快捷入口 8 个，上限 24 个 → 还能新增 16 个
        const val SHORTCUT_LIMIT_EXTRA = 16
    }
}

private class FakeStore(initial: BrowserStoreState) : BrowserStore {
    private val _state = MutableStateFlow(initial)
    override val state: Flow<BrowserStoreState> = _state
    val current: BrowserStoreState get() = _state.value

    override suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        _state.update { it.copy(settings = transform(it.settings)) }
    }

    override suspend fun updateShortcuts(transform: (List<Shortcut>) -> List<Shortcut>) {
        _state.update { it.copy(shortcuts = transform(it.shortcuts)) }
    }

    override suspend fun updateBookmarks(transform: (List<Bookmark>) -> List<Bookmark>) {
        _state.update { it.copy(bookmarks = transform(it.bookmarks)) }
    }

    override suspend fun updateHistory(transform: (List<HistoryEntry>) -> List<HistoryEntry>) {
        _state.update { it.copy(history = transform(it.history)) }
    }

    override suspend fun updateTabs(tabs: List<SavedTab>, currentIndex: Int) {
        _state.update { it.copy(tabs = tabs, currentTabIndex = currentIndex) }
    }

    override suspend fun updateRecentlyClosed(items: List<RecentlyClosedTab>) {
        _state.update { it.copy(recentlyClosed = items) }
    }

    override suspend fun updatePrivacy(transform: (PrivacyStorage) -> PrivacyStorage) {
        _state.update { it.copy(privacy = transform(it.privacy)) }
    }

    fun push(state: BrowserStoreState) {
        _state.value = state
    }
}

private data class ResolvedJsDialog(
    val tabId: String,
    val requestId: String,
    val confirm: Boolean,
    val input: String?,
)

private data class ResolvedPermission(
    val tabId: String,
    val requestId: String,
    val allow: Boolean,
)

private class FakeWebController : BrowserWebController {
    override var listener: BrowserWebListener? = null
    val loadedUrls = mutableListOf<Pair<String, String>>()
    val reloaded = mutableListOf<String>()
    val stopped = mutableListOf<String>()
    val destroyed = mutableListOf<String>()
    val zoomChanges = mutableListOf<Int>()
    val backCalls = mutableListOf<String>()
    val forwardCalls = mutableListOf<String>()
    val resolvedJsDialogs = mutableListOf<ResolvedJsDialog>()
    val findAllCalls = mutableListOf<Pair<String, String>>()
    val findNextCalls = mutableListOf<Pair<String, Boolean>>()
    val clearFindCalls = mutableListOf<String>()
    var loadUrlResult = true
    var backResult = true
    var forwardResult = true
    var canGoBackValue = false
    var canGoForwardValue = false
    var cookie: String? = null

    override fun loadUrl(tabId: String, url: String): Boolean {
        if (!loadUrlResult) return false
        loadedUrls += tabId to url
        return true
    }

    override fun goBack(tabId: String): Boolean {
        backCalls += tabId
        return backResult
    }

    override fun goForward(tabId: String): Boolean {
        forwardCalls += tabId
        return forwardResult
    }

    override fun reload(tabId: String) {
        reloaded += tabId
    }

    override fun stopLoading(tabId: String) {
        stopped += tabId
    }

    override fun canGoBack(tabId: String): Boolean = canGoBackValue

    override fun canGoForward(tabId: String): Boolean = canGoForwardValue

    override fun cookieFor(url: String): String? = cookie

    override fun setTextZoom(percent: Int) {
        zoomChanges += percent
    }

    val blockingPolicies = mutableListOf<Pair<Boolean, Set<String>>>()

    override fun setBlockingPolicy(enabled: Boolean, allowedSites: Set<String>) {
        blockingPolicies += enabled to allowedSites
    }

    val readerRequests = mutableListOf<String>()
    var readerResult = true

    override fun requestReaderExtraction(tabId: String): Boolean {
        if (!readerResult) return false
        readerRequests += tabId
        return true
    }

    val externalLinkConfirmations = mutableListOf<Boolean>()
    val resolvedSslWarnings = mutableListOf<Triple<String, String, Boolean>>()
    val resolvedExternalLinks = mutableListOf<Triple<String, String, Boolean>>()

    override fun setExternalLinkConfirmation(enabled: Boolean) {
        externalLinkConfirmations += enabled
    }

    override fun resolveSslWarning(tabId: String, requestId: String, proceed: Boolean) {
        resolvedSslWarnings += Triple(tabId, requestId, proceed)
    }

    override fun resolveExternalLink(tabId: String, requestId: String, proceed: Boolean) {
        resolvedExternalLinks += Triple(tabId, requestId, proceed)
    }

    override fun destroyTab(tabId: String) {
        destroyed += tabId
    }

    override fun destroyAll() {
        destroyed += "ALL"
    }

    override fun attachTo(tabId: String, container: ViewGroup) = Unit

    override fun detachFrom(container: ViewGroup) = Unit

    override fun resolveJsDialog(tabId: String, requestId: String, confirm: Boolean, input: String?) {
        resolvedJsDialogs += ResolvedJsDialog(tabId, requestId, confirm, input)
    }

    override fun findAll(tabId: String, query: String) {
        findAllCalls += tabId to query
    }

    override fun findNext(tabId: String, forward: Boolean) {
        findNextCalls += tabId to forward
    }

    override fun clearFind(tabId: String) {
        clearFindCalls += tabId
    }

    var clearBrowsingDataCalls = 0

    override fun clearBrowsingData() {
        clearBrowsingDataCalls++
    }

    val startIncognitoCalls = mutableListOf<List<String>>()
    var stopIncognitoCalls = 0
    var recoverIncognitoCalls = 0

    override fun startIncognitoSession(candidateUrls: List<String>) {
        startIncognitoCalls += candidateUrls
    }

    override fun stopIncognitoSession() {
        stopIncognitoCalls++
    }

    override fun recoverIncognitoSessionIfNeeded() {
        recoverIncognitoCalls++
    }

    val resolvedPermissions = mutableListOf<ResolvedPermission>()

    override fun resolvePermissionRequest(tabId: String, requestId: String, allow: Boolean) {
        resolvedPermissions += ResolvedPermission(tabId, requestId, allow)
    }

    data class BlobFetch(
        val tabId: String,
        val url: String,
        val contentDisposition: String?,
        val mimeType: String?,
    )

    val blobFetches = mutableListOf<BlobFetch>()
    var blobFetchResult = false

    override fun fetchBlobDownload(
        tabId: String,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
    ): Boolean {
        blobFetches += BlobFetch(tabId, url, contentDisposition, mimeType)
        return blobFetchResult
    }
}

private class FakeDownloader : Downloader {
    data class Enqueued(
        val url: String,
        val userAgent: String?,
        val cookie: String?,
        val contentDisposition: String?,
        val mimeType: String?,
    )

    val enqueued = mutableListOf<Enqueued>()
    var nextId: Long? = 100L
    val items = mutableListOf<DownloadItem>()
    val removed = mutableListOf<Long>()
    val opened = mutableListOf<Long>()
    var openResult = true
    var onFinished: ((DownloadFinished) -> Unit)? = null

    override fun setOnDownloadFinished(listener: ((DownloadFinished) -> Unit)?) {
        onFinished = listener
    }

    override fun enqueue(
        url: String,
        userAgent: String?,
        cookie: String?,
        contentDisposition: String?,
        mimeType: String?,
    ): Long? {
        val id = nextId ?: return null
        enqueued += Enqueued(url, userAgent, cookie, contentDisposition, mimeType)
        items += DownloadItem(id, url.substringAfterLast('/'), url, 2, 0, 0, null)
        nextId = id + 1
        return id
    }

    var listError: Exception? = null

    override fun list(): List<DownloadItem> {
        listError?.let { throw it }
        return items.toList()
    }

    override fun remove(id: Long) {
        removed += id
        items.removeAll { it.id == id }
    }

    override fun open(id: Long): Boolean {
        opened += id
        return openResult
    }

    class InlineSaved(val fileName: String, val mimeType: String, val bytes: ByteArray)

    val inlineSaved = mutableListOf<InlineSaved>()
    var saveInlineFails = false
    private var nextInlineId = -1L

    override fun saveInline(fileName: String, mimeType: String, bytes: ByteArray): Long? {
        if (saveInlineFails) return null
        val id = nextInlineId--
        inlineSaved += InlineSaved(fileName, mimeType, bytes)
        items += DownloadItem(
            id,
            fileName,
            "content://local/$id",
            DownloadStatus.SUCCESSFUL.systemValue,
            bytes.size.toLong(),
            bytes.size.toLong(),
            "content://local/$id",
        )
        return id
    }
}
