package com.zenkit.browser.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.browser.data.BrowserStore
import com.zenkit.browser.data.BrowserStoreState
import com.zenkit.browser.data.Downloader
import com.zenkit.browser.domain.AddressResolver
import com.zenkit.browser.domain.BlockCategory
import com.zenkit.browser.domain.BlockSummary
import com.zenkit.browser.domain.BookmarkHtml
import com.zenkit.browser.domain.BookmarkOps
import com.zenkit.browser.domain.BrowserFontSize
import com.zenkit.browser.domain.CookieSnapshot
import com.zenkit.browser.domain.DataUrlParser
import com.zenkit.browser.domain.DownloadFinished
import com.zenkit.browser.domain.DownloadUrlKind
import com.zenkit.browser.domain.DownloadUrls
import com.zenkit.browser.domain.ExternalLinkRequest
import com.zenkit.browser.domain.HistoryOps
import com.zenkit.browser.domain.HttpsPolicy
import com.zenkit.browser.domain.InlineDownload
import com.zenkit.browser.domain.InlineDownloads
import com.zenkit.browser.domain.NavigationGuard
import com.zenkit.browser.domain.PagePermissionRequest
import com.zenkit.browser.domain.ReaderArticles
import com.zenkit.browser.domain.ReaderBackground
import com.zenkit.browser.domain.ReaderLineSpacing
import com.zenkit.browser.domain.RecentlyClosedTab
import com.zenkit.browser.domain.SavedTab
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.ShortcutOps
import com.zenkit.browser.domain.SiteBlockCount
import com.zenkit.browser.domain.SslWarning
import com.zenkit.browser.domain.ThemeMode
import com.zenkit.browser.domain.WebUrls
import com.zenkit.browser.web.BrowserWebController
import com.zenkit.browser.web.BrowserWebListener
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 浏览器会话状态管理：标签页、导航、书签/历史/快捷入口/设置/下载/无痕模式。
 * 通过 [BrowserWebListener] 接收 WebView 回调，所有操作均委托给可替换的抽象接口。
 */
class BrowserViewModel(
    private val store: BrowserStore,
    private val webController: BrowserWebController,
    private val downloader: Downloader,
    private val idGen: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel(), BrowserWebListener {

    private val firstTab = BrowserTab(id = idGen())
    private val _uiState = MutableStateFlow(
        BrowserUiState(tabs = listOf(firstTab), currentTabId = firstTab.id),
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    /** 已发生主帧错误的标签：随后到达的 onPageFinished 不能清除错误，也不能写历史。 */
    private val failedTabs = mutableSetOf<String>()
    private var appliedTextZoom: Int? = null
    private var appliedBlocking: Pair<Boolean, Set<String>>? = null
    private var appliedExternalLinkConfirmation: Boolean? = null
    private var initialHomepageApplied = false

    /** HTTPS 优先升级前的原始 http 地址：tabId -> 原地址；非 SSL 失败时回退一次，仅内存保存。 */
    private val httpsUpgrades = mutableMapOf<String, String>()

    /** 本次会话已回退到 http 的主机：不再重复升级，避免每次导航都先失败一遍。 */
    private val httpFallbackHosts = mutableSetOf<String>()

    /** 等待用户确认的下载参数：promptId -> 请求参数。 */
    private val pendingDownloads = mutableMapOf<String, PendingDownload>()
    private var downloadPromptSeq = 0L

    private data class PendingDownload(
        val tabId: String,
        val url: String,
        val userAgent: String?,
        val contentDisposition: String?,
        val mimeType: String?,
    )

    /** 首次从本地快照恢复标签页后置位，之后不再恢复。 */
    private var tabsRestored = false

    /** 数据加载完成前用户已操作过标签页：迟到的旧快照不再覆盖当前会话。 */
    private var tabsTouched = false

    /** 首次从本地快照恢复最近关闭列表后置位，之后不再恢复。 */
    private var recentlyClosedRestored = false

    /** 数据加载完成前用户已改动最近关闭列表：迟到的旧快照不再覆盖。 */
    private var recentlyClosedTouched = false

    /** 从快照恢复、尚未创建 WebView 的标签页：首次切换到该标签时再加载。 */
    private val pendingTabLoads = mutableSetOf<String>()

    /** 进入无痕前的普通会话标签页快照：退出无痕时恢复（无痕期间不写本地标签快照）。 */
    private var normalTabsBackup: List<SavedTab> = emptyList()
    private var normalTabIndexBackup = 0

    init {
        // 若上次进程在无痕会话中被回收，先清理残留无痕数据并恢复普通 Cookie 快照
        webController.recoverIncognitoSessionIfNeeded()
        webController.listener = this
        downloader.setOnDownloadFinished { finished -> onDownloadFinished(finished) }
        store.state
            .onEach { snapshot -> applySnapshot(snapshot) }
            .launchIn(viewModelScope)
    }

    private fun applySnapshot(snapshot: BrowserStoreState) {
        _uiState.update { state ->
            state.copy(
                settings = snapshot.settings,
                shortcuts = snapshot.shortcuts,
                bookmarks = snapshot.bookmarks,
                history = snapshot.history,
                loaded = snapshot.loaded,
                privacy = state.privacy.copy(
                    total = snapshot.privacy.totalBlocked,
                    allowedSites = snapshot.privacy.allowedSites,
                ),
            )
        }
        val zoom = snapshot.settings.fontScalePercent
        if (appliedTextZoom != zoom) {
            appliedTextZoom = zoom
            webController.setTextZoom(zoom)
        }
        val blocking = snapshot.settings.blockingEnabled to snapshot.privacy.allowedSites
        if (appliedBlocking != blocking) {
            appliedBlocking = blocking
            webController.setBlockingPolicy(blocking.first, blocking.second)
        }
        val externalConfirm = snapshot.settings.confirmExternalLinks
        if (appliedExternalLinkConfirmation != externalConfirm) {
            appliedExternalLinkConfirmation = externalConfirm
            webController.setExternalLinkConfirmation(externalConfirm)
        }
        if (snapshot.loaded && !tabsRestored) {
            tabsRestored = true
            val restored = snapshot.tabs.take(MAX_TABS)
            if (!tabsTouched && restored.isNotEmpty()) {
                // 从上次会话恢复标签页，不再自动加载主页
                initialHomepageApplied = true
                restoreTabs(restored, snapshot.currentTabIndex)
            }
        }
        if (snapshot.loaded && !recentlyClosedRestored) {
            recentlyClosedRestored = true
            if (!recentlyClosedTouched && !_uiState.value.incognito && snapshot.recentlyClosed.isNotEmpty()) {
                val restoredRecent = snapshot.recentlyClosed.take(MAX_RECENTLY_CLOSED)
                _uiState.update { it.copy(recentlyClosed = restoredRecent) }
            }
        }
        if (snapshot.loaded && !initialHomepageApplied) {
            initialHomepageApplied = true
            val state = _uiState.value
            val tab = state.currentTab
            if (snapshot.settings.homepage.isNotBlank() && state.tabs.size == 1 &&
                tab != null && tab.isHome && !tab.isLoading
            ) {
                loadInTab(tab.id, snapshot.settings.homepage)
            }
        }
    }

    /** 用本地快照替换当前标签页：选中标签立即加载，其余标签首次切换时再加载。 */
    private fun restoreTabs(saved: List<SavedTab>, currentIndex: Int) {
        val tabs = saved.map { BrowserTab(id = idGen(), url = it.url.trim(), title = it.title) }
        if (tabs.isEmpty()) return
        val index = currentIndex.coerceIn(0, tabs.lastIndex)
        val current = tabs[index]
        pendingTabLoads.clear()
        tabs.forEach { tab -> if (!tab.isHome) pendingTabLoads += tab.id }
        _uiState.update { it.copy(tabs = tabs, currentTabId = current.id) }
        if (!current.isHome) {
            loadInTab(current.id, current.url, persist = false)
        }
    }

    // ---------- 地址栏与导航 ----------

    fun onAddressSubmit(raw: String) {
        val url = AddressResolver.resolveUrl(raw, _uiState.value.settings.searchEngine) ?: return
        navigateCurrentTab(url)
    }

    fun navigateCurrentTab(url: String) {
        val tab = _uiState.value.currentTab ?: return
        loadInTab(tab.id, url)
    }

    private fun loadInTab(tabId: String, rawUrl: String, persist: Boolean = true, skipUpgrade: Boolean = false) {
        var url = rawUrl.trim()
        if (url.isEmpty()) return
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        clearSecurityPromptsFor(tabId)
        url = applyHttpsPolicy(tabId, url, skipUpgrade) ?: return
        if (_uiState.value.currentTabId == tabId) dismissFind()
        clearReaderFor(tabId)
        pendingTabLoads.remove(tabId)
        failedTabs.remove(tabId)
        if (!webController.loadUrl(tabId, url)) {
            emitMessage("无法加载网页：系统 WebView 不可用")
            return
        }
        tabsTouched = true
        updateTab(tabId) {
            it.copy(
                url = url,
                title = if (it.isHome) "" else it.title,
                isLoading = true,
                progress = 0,
                error = null,
                blocked = BlockSummary(),
                mixedContentBlocked = 0,
            )
        }
        if (persist) persistTabs()
    }

    /** 按 HTTPS 策略处理待加载地址：仅 HTTPS 阻止 http；优先模式升级并记录回退地址。返回 null 表示已阻止。 */
    private fun applyHttpsPolicy(tabId: String, url: String, skipUpgrade: Boolean): String? {
        if (!url.startsWith("http://", ignoreCase = true)) {
            httpsUpgrades.remove(tabId)
            return url
        }
        when (_uiState.value.settings.httpsPolicy) {
            HttpsPolicy.ONLY -> {
                emitMessage("已开启仅 HTTPS：已阻止不加密的 http 链接")
                return null
            }

            HttpsPolicy.PREFER -> {
                val host = WebUrls.hostOf(url)
                if (!skipUpgrade && host != null && host !in httpFallbackHosts) {
                    httpsUpgrades[tabId] = url
                    return NavigationGuard.upgradeToHttps(url)
                }
            }

            HttpsPolicy.OFF -> Unit
        }
        httpsUpgrades.remove(tabId)
        return url
    }

    fun goBack(): Boolean {
        val tab = _uiState.value.currentTab ?: return false
        return webController.goBack(tab.id)
    }

    fun goForward(): Boolean {
        val tab = _uiState.value.currentTab ?: return false
        return webController.goForward(tab.id)
    }

    fun reload() {
        val tab = _uiState.value.currentTab ?: return
        if (tab.isHome) return
        val error = tab.error
        if (error != null && error.url.isNotBlank()) {
            loadInTab(tab.id, error.url)
            return
        }
        failedTabs.remove(tab.id)
        updateTab(tab.id) { it.copy(isLoading = true, error = null) }
        webController.reload(tab.id)
    }

    fun stopLoading() {
        val tab = _uiState.value.currentTab ?: return
        webController.stopLoading(tab.id)
        updateTab(tab.id) { it.copy(isLoading = false) }
    }

    fun goHome() {
        val tab = _uiState.value.currentTab ?: return
        dismissFind()
        clearReaderFor(tab.id)
        clearSecurityPromptsFor(tab.id)
        tabsTouched = true
        pendingTabLoads.remove(tab.id)
        webController.destroyTab(tab.id)
        failedTabs.remove(tab.id)
        if (_uiState.value.jsDialog?.tabId == tab.id) _uiState.update { it.copy(jsDialog = null) }
        if (_uiState.value.permissionRequest?.tabId == tab.id) {
            _uiState.update { it.copy(permissionRequest = null) }
        }
        updateTab(tab.id) { BrowserTab(id = it.id) }
        maybeLoadHomepage(tab.id)
        persistTabs()
    }

    private fun maybeLoadHomepage(tabId: String) {
        val homepage = _uiState.value.settings.homepage
        if (homepage.isNotBlank()) loadInTab(tabId, homepage)
    }

    // ---------- WebView 回调 ----------

    override fun onPageStarted(tabId: String, url: String) {
        failedTabs.remove(tabId)
        clearReaderFor(tabId)
        val target = if (url == "about:blank") null else url
        updateTab(tabId) { tab ->
            tab.copy(
                url = target ?: tab.url,
                isLoading = true,
                error = null,
                blocked = BlockSummary(),
                mixedContentBlocked = 0,
            )
        }
    }

    override fun onProgressChanged(tabId: String, progress: Int) {
        updateTab(tabId) { it.copy(progress = progress.coerceIn(0, 100)) }
    }

    override fun onReceivedTitle(tabId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        updateTab(tabId) { it.copy(title = clean) }
        persistTabs()
    }

    override fun onPageFinished(tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) {
        val failed = tabId in failedTabs
        val target = if (url.isBlank() || url == "about:blank") null else url
        updateTab(tabId) { tab ->
            tab.copy(
                url = if (failed) tab.url else (target ?: tab.url),
                isLoading = false,
                progress = 100,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                error = if (failed) tab.error else null,
            )
        }
        persistTabs()
        if (failed) return
        val state = _uiState.value
        if (state.incognito) return
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        val finalUrl = tab.url
        if (!HistoryOps.isRecordable(finalUrl)) return
        val now = clock()
        val title = tab.title
        viewModelScope.launch {
            store.updateHistory { list -> HistoryOps.record(list, finalUrl, title, now, idGen) }
        }
    }

    override fun onMainFrameError(tabId: String, url: String, description: String) {
        // HTTPS 优先：升级后的地址因非 SSL 原因失败时，回退到原 http 地址再试一次（仅内存记录）
        val original = httpsUpgrades.remove(tabId)
        if (original != null && _uiState.value.settings.httpsPolicy == HttpsPolicy.PREFER &&
            !description.contains("SSL")
        ) {
            WebUrls.hostOf(original)?.let { httpFallbackHosts += it }
            emitMessage("HTTPS 连接失败，已回退到 http 加载")
            loadInTab(tabId, original, skipUpgrade = true)
            return
        }
        failedTabs.add(tabId)
        clearReaderFor(tabId)
        val current = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        val errorUrl = url.ifBlank { current.url }
        updateTab(tabId) { tab ->
            tab.copy(
                url = errorUrl,
                title = "",
                isLoading = false,
                error = BrowserError(url = errorUrl, description = description),
                canGoBack = webController.canGoBack(tabId),
                canGoForward = webController.canGoForward(tabId),
            )
        }
        if (_uiState.value.currentTabId == tabId) dismissFind()
        persistTabs()
    }

    override fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val settings = _uiState.value.settings
        if (DownloadUrls.kind(url) == DownloadUrlKind.HTTP &&
            settings.httpsPolicy == HttpsPolicy.ONLY &&
            url.startsWith("http://", ignoreCase = true)
        ) {
            emitMessage("已开启仅 HTTPS：已阻止不加密的 http 下载")
            return
        }
        if (settings.confirmDownloads && DownloadUrls.kind(url) != DownloadUrlKind.UNSUPPORTED) {
            val state = _uiState.value
            if (state.tabs.none { it.id == tabId }) return
            if (state.downloadPrompt != null) {
                emitMessage("已有下载等待确认，请先处理")
                return
            }
            val id = "dl-${++downloadPromptSeq}"
            pendingDownloads[id] = PendingDownload(tabId, url, userAgent, contentDisposition, mimeType)
            val prompt = DownloadPrompt(
                id = id,
                tabId = tabId,
                url = url,
                fileName = InlineDownloads.guessFileName(
                    contentDisposition,
                    InlineDownloads.normalizeMime(mimeType),
                ),
                host = WebUrls.hostOf(url).orEmpty(),
            )
            _uiState.update { it.copy(downloadPrompt = prompt) }
            return
        }
        startDownload(tabId, url, userAgent, contentDisposition, mimeType)
    }

    private fun startDownload(
        tabId: String,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        when (DownloadUrls.kind(url)) {
            DownloadUrlKind.HTTP -> enqueueHttpDownload(url, userAgent, contentDisposition, mimeType)
            DownloadUrlKind.DATA -> saveDataUrlDownload(url, contentDisposition, mimeType)
            DownloadUrlKind.BLOB -> {
                // blob: 内容只存在于页面上下文，先由 WebView 脚本桥分片读回，完成后再回调保存
                if (!webController.fetchBlobDownload(tabId, url, contentDisposition, mimeType)) {
                    emitMessage("下载失败：无法读取 blob 链接内容")
                }
            }
            DownloadUrlKind.UNSUPPORTED -> emitMessage("暂不支持下载此类型链接（仅支持 http/https/data/blob）")
        }
    }

    private fun enqueueHttpDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        val cookie = webController.cookieFor(url)
        val id = downloader.enqueue(url, userAgent, cookie, contentDisposition, mimeType)
        if (id == null) {
            emitMessage("下载失败：无法创建下载任务")
            return
        }
        refreshDownloads()
        emitMessage("已添加到下载列表")
    }

    private fun saveDataUrlDownload(url: String, contentDisposition: String?, mimeType: String?) {
        when (val parsed = DataUrlParser.parse(url, contentDisposition, mimeType)) {
            is DataUrlParser.Result.Ok -> saveInlineDownload(parsed.download)
            is DataUrlParser.Result.Error -> emitMessage("下载失败：${parsed.message}")
        }
    }

    private fun saveInlineDownload(download: InlineDownload) {
        val id = try {
            downloader.saveInline(download.fileName, download.mimeType, download.bytes)
        } catch (_: Exception) {
            null
        }
        if (id == null) {
            emitMessage("下载失败：无法保存文件")
            return
        }
        refreshDownloads()
        emitMessage("已保存到下载：${download.fileName}")
    }

    override fun onBlobDownloadReady(
        tabId: String,
        requestId: String,
        mimeType: String?,
        contentDisposition: String?,
        bytes: ByteArray,
    ) {
        if (_uiState.value.tabs.none { it.id == tabId }) return
        val mime = InlineDownloads.normalizeMime(mimeType)
        val fileName = InlineDownloads.guessFileName(contentDisposition, mime)
        saveInlineDownload(InlineDownload(fileName, mime, bytes))
    }

    override fun onBlobDownloadFailed(tabId: String, requestId: String, message: String) {
        emitMessage("下载失败：$message")
    }

    override fun onBlockedScheme(tabId: String, url: String) {
        val shown = if (url.length > 60) url.take(60) + "…" else url
        emitMessage("不支持打开该类型的链接：$shown")
    }

    override fun onNewWindowRequested(tabId: String, url: String) {
        openInNewTab(url)
    }

    override fun onJsDialogRequested(tabId: String, request: JsDialogRequest) {
        val state = _uiState.value
        // 标签页已不在或已有弹窗等待回答时，直接取消新弹窗，避免页面脚本一直挂起
        if (state.tabs.none { it.id == tabId } || state.jsDialog != null) {
            webController.resolveJsDialog(tabId, request.id, confirm = false)
            return
        }
        _uiState.update { it.copy(jsDialog = request) }
    }

    /** 回答当前网页 JS 弹窗；[input] 仅 prompt 确认时使用，取消时忽略。 */
    fun respondJsDialog(confirm: Boolean, input: String? = null) {
        val dialog = _uiState.value.jsDialog ?: return
        _uiState.update { it.copy(jsDialog = null) }
        webController.resolveJsDialog(dialog.tabId, dialog.id, confirm, input)
    }

    override fun onPermissionRequested(tabId: String, request: PagePermissionRequest) {
        val state = _uiState.value
        // 标签页已不在或已有请求等待选择时，直接拒绝新请求，避免页面一直等待
        if (state.tabs.none { it.id == tabId } || state.permissionRequest != null) {
            webController.resolvePermissionRequest(tabId, request.id, allow = false)
            return
        }
        _uiState.update { it.copy(permissionRequest = request) }
    }

    override fun onPermissionRequestCancelled(tabId: String) {
        if (_uiState.value.permissionRequest?.tabId == tabId) {
            _uiState.update { it.copy(permissionRequest = null) }
        }
    }

    /**
     * 回答当前网页权限请求：`allow = true` 允许、`false` 拒绝；
     * [systemDenied] 表示用户在系统权限弹窗中拒绝，此时额外提示并拒绝网页请求。
     */
    fun respondPermission(allow: Boolean, systemDenied: Boolean = false) {
        val request = _uiState.value.permissionRequest ?: return
        _uiState.update { it.copy(permissionRequest = null) }
        webController.resolvePermissionRequest(request.tabId, request.id, allow && !systemDenied)
        if (systemDenied) emitMessage("未获得系统权限，已拒绝网页请求")
    }

    // ---------- 隐私拦截 ----------

    override fun onTrackerBlocked(
        tabId: String,
        requestUrl: String,
        host: String,
        pageHost: String,
        category: BlockCategory,
    ) {
        val state = _uiState.value
        if (state.tabs.none { it.id == tabId }) return
        val siteKey = pageHost.ifBlank { host }
        updateTab(tabId) { it.copy(blocked = it.blocked.plus(category)) }
        _uiState.update { s ->
            val sites = if (siteKey.isEmpty()) {
                s.privacy.sites
            } else {
                val exists = s.privacy.sites.any { it.host == siteKey }
                val updated = if (exists) {
                    s.privacy.sites.map { if (it.host == siteKey) it.copy(count = it.count + 1) else it }
                } else {
                    s.privacy.sites + SiteBlockCount(siteKey, 1)
                }
                updated.sortedWith(compareByDescending<SiteBlockCount> { it.count }.thenBy { it.host })
                    .take(MAX_PRIVACY_SITES)
            }
            s.copy(
                privacy = s.privacy.copy(
                    session = s.privacy.session.plus(category),
                    // 无痕模式下的拦截不计入本地累计统计
                    total = if (s.incognito) s.privacy.total else s.privacy.total + 1,
                    sites = sites,
                ),
            )
        }
        if (!state.incognito) {
            viewModelScope.launch {
                store.updatePrivacy { it.copy(totalBlocked = it.totalBlocked + 1) }
            }
        }
    }

    /** 广告 / 跟踪拦截总开关。 */
    fun setBlockingEnabled(enabled: Boolean) {
        if (_uiState.value.settings.blockingEnabled == enabled) return
        _uiState.update { it.copy(settings = it.settings.copy(blockingEnabled = enabled)) }
        applyBlockingPolicy()
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(blockingEnabled = enabled) }
        }
        emitMessage(if (enabled) "已开启广告与跟踪拦截" else "已关闭广告与跟踪拦截")
    }

    /** 切换某站点的拦截：放行后该站点页面的第三方跟踪请求不再拦截（刷新页面后生效）。 */
    fun toggleSiteBlocking(host: String) {
        val key = host.lowercase().trim('.')
        if (key.isEmpty()) return
        val allowed = key in _uiState.value.privacy.allowedSites
        val next = if (allowed) {
            _uiState.value.privacy.allowedSites - key
        } else {
            _uiState.value.privacy.allowedSites + key
        }
        _uiState.update { it.copy(privacy = it.privacy.copy(allowedSites = next)) }
        applyBlockingPolicy()
        viewModelScope.launch {
            store.updatePrivacy { it.copy(allowedSites = next) }
        }
        emitMessage(if (allowed) "已恢复拦截 $key 的跟踪请求" else "已放行 $key：刷新页面后生效")
    }

    /** 清零累计拦截统计（不影响本次会话计数与放行站点）。 */
    fun clearPrivacyStats() {
        _uiState.update { it.copy(privacy = it.privacy.copy(total = 0)) }
        viewModelScope.launch {
            store.updatePrivacy { it.copy(totalBlocked = 0L) }
        }
        emitMessage("已清零累计拦截统计")
    }

    private fun applyBlockingPolicy() {
        val state = _uiState.value
        val policy = state.settings.blockingEnabled to state.privacy.allowedSites
        appliedBlocking = policy
        webController.setBlockingPolicy(policy.first, policy.second)
    }

    // ---------- 安全基线 ----------

    override fun onSslWarningRequested(tabId: String, warning: SslWarning) {
        // 证书问题不做 http 回退：回退等于绕过加密，必须交给用户决定
        httpsUpgrades.remove(tabId)
        val state = _uiState.value
        if (state.tabs.none { it.id == tabId } || state.sslWarning != null) {
            webController.resolveSslWarning(tabId, warning.id, proceed = false)
            return
        }
        _uiState.update { it.copy(sslWarning = warning) }
    }

    /** 回答证书警告：`proceed = true` 忽略警告继续加载（风险自担），`false` 取消并显示错误页。 */
    fun respondSslWarning(proceed: Boolean) {
        val warning = _uiState.value.sslWarning ?: return
        _uiState.update { it.copy(sslWarning = null) }
        webController.resolveSslWarning(warning.tabId, warning.id, proceed)
        if (proceed) emitMessage("已忽略证书警告继续加载，请注意风险")
    }

    override fun onExternalLinkRequested(tabId: String, request: ExternalLinkRequest) {
        val state = _uiState.value
        if (state.tabs.none { it.id == tabId } || state.externalLink != null) {
            webController.resolveExternalLink(tabId, request.id, proceed = false)
            return
        }
        _uiState.update { it.copy(externalLink = request) }
    }

    /** 回答外链跳转确认：`proceed = true` 继续跳转，`false` 停留在当前页。 */
    fun respondExternalLink(proceed: Boolean) {
        val request = _uiState.value.externalLink ?: return
        _uiState.update { it.copy(externalLink = null) }
        webController.resolveExternalLink(request.tabId, request.id, proceed)
    }

    override fun onMixedContentBlocked(tabId: String, requestUrl: String, host: String) {
        if (_uiState.value.tabs.none { it.id == tabId }) return
        updateTab(tabId) { it.copy(mixedContentBlocked = it.mixedContentBlocked + 1) }
    }

    /** 回答下载确认：`proceed = true` 按原请求参数开始下载，`false` 取消。 */
    fun respondDownloadPrompt(proceed: Boolean) {
        val prompt = _uiState.value.downloadPrompt ?: return
        _uiState.update { it.copy(downloadPrompt = null) }
        val pending = pendingDownloads.remove(prompt.id) ?: return
        if (!proceed) {
            emitMessage("已取消下载")
            return
        }
        if (_uiState.value.tabs.none { it.id == pending.tabId }) return
        startDownload(pending.tabId, pending.url, pending.userAgent, pending.contentDisposition, pending.mimeType)
    }

    /** 设置 HTTPS 访问策略（持久化）。 */
    fun setHttpsPolicy(policy: HttpsPolicy) {
        if (_uiState.value.settings.httpsPolicy == policy) return
        _uiState.update { it.copy(settings = it.settings.copy(httpsPolicy = policy)) }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(httpsPolicy = policy) }
        }
        emitMessage(
            when (policy) {
                HttpsPolicy.OFF -> "已关闭 HTTPS 优先"
                HttpsPolicy.PREFER -> "已开启 HTTPS 优先：连接失败时回退 http"
                HttpsPolicy.ONLY -> "已开启仅 HTTPS：阻止不加密的链接与下载"
            },
        )
    }

    /** 跨站外链跳转确认开关（持久化）。 */
    fun setConfirmExternalLinks(enabled: Boolean) {
        if (_uiState.value.settings.confirmExternalLinks == enabled) return
        _uiState.update { it.copy(settings = it.settings.copy(confirmExternalLinks = enabled)) }
        applyExternalLinkConfirmation()
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(confirmExternalLinks = enabled) }
        }
        emitMessage(if (enabled) "已开启外链跳转确认" else "已关闭外链跳转确认")
    }

    /** 下载确认开关（持久化）。 */
    fun setConfirmDownloads(enabled: Boolean) {
        if (_uiState.value.settings.confirmDownloads == enabled) return
        _uiState.update { it.copy(settings = it.settings.copy(confirmDownloads = enabled)) }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(confirmDownloads = enabled) }
        }
        emitMessage(if (enabled) "已开启下载确认" else "已关闭下载确认")
    }

    private fun applyExternalLinkConfirmation() {
        val enabled = _uiState.value.settings.confirmExternalLinks
        appliedExternalLinkConfirmation = enabled
        webController.setExternalLinkConfirmation(enabled)
    }

    /** 标签页离开当前页面 / 被关闭时，收起并丢弃该标签的安全确认与升级记录。 */
    private fun clearSecurityPromptsFor(tabId: String) {
        httpsUpgrades.remove(tabId)
        val state = _uiState.value
        if (state.sslWarning?.tabId == tabId) _uiState.update { it.copy(sslWarning = null) }
        if (state.externalLink?.tabId == tabId) _uiState.update { it.copy(externalLink = null) }
        val prompt = state.downloadPrompt
        if (prompt?.tabId == tabId) {
            pendingDownloads.remove(prompt.id)
            _uiState.update { it.copy(downloadPrompt = null) }
        }
    }

    // ---------- 阅读模式 ----------

    /** 请求提取当前页面正文；提取结果经 [onReaderExtracted] 回调后才进入阅读模式。 */
    fun enterReaderMode() {
        val tab = _uiState.value.currentTab ?: return
        if (tab.isHome || tab.error != null) return
        if (!webController.requestReaderExtraction(tab.id)) {
            emitMessage(READER_FALLBACK_MESSAGE)
        }
    }

    override fun onReaderExtracted(tabId: String, payload: String?) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        val article = ReaderArticles.decodeResult(payload, tab.title, tab.url)
        if (article == null) {
            if (state.currentTabId == tabId) emitMessage(READER_FALLBACK_MESSAGE)
            return
        }
        // 同一标签页重新提取时保留本次调好的排版；否则沿用已保存的排版偏好
        val previous = state.reader?.takeIf { it.tabId == tabId }
        val settings = state.settings
        _uiState.update {
            it.copy(
                reader = ReaderState(
                    tabId = tabId,
                    article = article,
                    fontIndex = previous?.fontIndex
                        ?: settings.readerFontIndex.coerceIn(0, ReaderState.FONT_SIZES.lastIndex),
                    background = previous?.background ?: settings.readerBackground,
                    lineSpacing = previous?.lineSpacing ?: settings.readerLineSpacing,
                ),
            )
        }
    }

    /** 退出阅读模式，回到原网页（页面本身从未被改动）。 */
    fun exitReaderMode() {
        _uiState.update { it.copy(reader = null) }
    }

    /** 调整正文字号：[delta] 为档位数（+1 放大 / -1 缩小），越界自动收敛，并保存为默认排版。 */
    fun adjustReaderFont(delta: Int) {
        val reader = _uiState.value.reader ?: return
        val next = (reader.fontIndex + delta).coerceIn(0, ReaderState.FONT_SIZES.lastIndex)
        if (next == reader.fontIndex) return
        _uiState.update { it.copy(reader = it.reader?.copy(fontIndex = next)) }
        persistReaderStyle(fontIndex = next)
    }

    /** 切换阅读背景并保存为默认排版。 */
    fun setReaderBackground(background: ReaderBackground) {
        val reader = _uiState.value.reader ?: return
        if (reader.background == background) return
        _uiState.update { it.copy(reader = it.reader?.copy(background = background)) }
        persistReaderStyle(background = background)
    }

    /** 切换阅读行距并保存为默认排版。 */
    fun setReaderLineSpacing(spacing: ReaderLineSpacing) {
        val reader = _uiState.value.reader ?: return
        if (reader.lineSpacing == spacing) return
        _uiState.update { it.copy(reader = it.reader?.copy(lineSpacing = spacing)) }
        persistReaderStyle(lineSpacing = spacing)
    }

    /** 把阅读模式排版偏好写入设置并持久化，下次进入阅读模式或重启后沿用。 */
    private fun persistReaderStyle(
        fontIndex: Int? = null,
        background: ReaderBackground? = null,
        lineSpacing: ReaderLineSpacing? = null,
    ) {
        val current = _uiState.value.settings
        val next = current.copy(
            readerFontIndex = fontIndex ?: current.readerFontIndex,
            readerBackground = background ?: current.readerBackground,
            readerLineSpacing = lineSpacing ?: current.readerLineSpacing,
        )
        _uiState.update { it.copy(settings = next) }
        viewModelScope.launch {
            store.updateSettings { settings ->
                settings.copy(
                    readerFontIndex = next.readerFontIndex,
                    readerBackground = next.readerBackground,
                    readerLineSpacing = next.readerLineSpacing,
                )
            }
        }
    }

    private fun clearReaderFor(tabId: String) {
        if (_uiState.value.reader?.tabId == tabId) _uiState.update { it.copy(reader = null) }
    }

    // ---------- 页内查找 ----------

    /** 打开页内查找栏；内置主页没有网页内容，调用无效。 */
    fun openFind() {
        val tab = _uiState.value.currentTab ?: return
        if (tab.isHome) return
        val current = _uiState.value.findInPage
        _uiState.update { it.copy(findInPage = FindInPageState(visible = true, query = current.query)) }
        if (current.query.isNotEmpty()) webController.findAll(tab.id, current.query)
    }

    /** 更新查找关键词：非空时立即在当前页面异步查找，空串时清除高亮。 */
    fun updateFindQuery(query: String) {
        val state = _uiState.value
        val tab = state.currentTab ?: return
        if (!state.findInPage.visible) return
        _uiState.update {
            it.copy(findInPage = it.findInPage.copy(query = query, matches = 0, activeMatch = 0))
        }
        if (query.isEmpty()) {
            webController.clearFind(tab.id)
        } else {
            webController.findAll(tab.id, query)
        }
    }

    /** 跳到下一个（[forward] 为 true）或上一个匹配；未输入关键词或查找栏未打开时忽略。 */
    fun findNext(forward: Boolean = true) {
        val state = _uiState.value
        val tab = state.currentTab ?: return
        if (!state.findInPage.visible || state.findInPage.query.isEmpty()) return
        webController.findNext(tab.id, forward)
    }

    /** 关闭查找栏并清除页面高亮与关键词。 */
    fun closeFind() {
        dismissFind()
    }

    override fun onFindResult(tabId: String, activeMatchIndex: Int, matchesCount: Int) {
        val state = _uiState.value
        if (tabId != state.currentTab?.id || !state.findInPage.visible) return
        _uiState.update {
            it.copy(
                findInPage = it.findInPage.copy(
                    matches = matchesCount.coerceAtLeast(0),
                    activeMatch = activeMatchIndex.coerceAtLeast(0),
                ),
            )
        }
    }

    /** 收起查找栏并清除当前标签页的查找高亮；没有查找状态时什么也不做。 */
    private fun dismissFind() {
        val state = _uiState.value
        val find = state.findInPage
        if (!find.visible && find.query.isEmpty() && find.matches == 0 && find.activeMatch == 0) return
        val tab = state.currentTab
        if (tab != null && !tab.isHome) webController.clearFind(tab.id)
        _uiState.update {
            it.copy(findInPage = it.findInPage.copy(visible = false, query = "", matches = 0, activeMatch = 0))
        }
    }

    // ---------- 标签页 ----------

    /** 在新标签页打开链接并切换过去；达到标签上限时提示并返回 false。 */
    fun openInNewTab(url: String): Boolean {
        val target = url.trim()
        if (target.isEmpty()) return false
        val state = _uiState.value
        if (state.tabs.size >= MAX_TABS) {
            emitMessage("最多只能打开 $MAX_TABS 个标签页")
            return false
        }
        val tab = BrowserTab(id = idGen())
        dismissFind()
        tabsTouched = true
        _uiState.update { it.copy(tabs = it.tabs + tab, currentTabId = tab.id, reader = null) }
        loadInTab(tab.id, target)
        persistTabs()
        return true
    }

    fun newTab() {
        val state = _uiState.value
        if (state.tabs.size >= MAX_TABS) {
            emitMessage("最多只能打开 $MAX_TABS 个标签页")
            return
        }
        val tab = BrowserTab(id = idGen())
        dismissFind()
        tabsTouched = true
        _uiState.update { it.copy(tabs = it.tabs + tab, currentTabId = tab.id, reader = null) }
        maybeLoadHomepage(tab.id)
        persistTabs()
    }

    fun switchTab(tabId: String) {
        val state = _uiState.value
        val tab = state.tabs.firstOrNull { it.id == tabId } ?: return
        dismissFind()
        if (state.reader != null && state.reader.tabId != tabId) {
            _uiState.update { it.copy(reader = null) }
        }
        tabsTouched = true
        _uiState.update { it.copy(currentTabId = tabId) }
        // 从本地快照恢复但尚未加载的标签页，首次切换过来时再加载
        if (pendingTabLoads.remove(tabId) && !tab.isHome) {
            loadInTab(tabId, tab.url)
        }
        persistTabs()
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        val index = state.tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return
        val closedTab = state.tabs[index]
        dismissFind()
        clearReaderFor(tabId)
        clearSecurityPromptsFor(tabId)
        tabsTouched = true
        pendingTabLoads.remove(tabId)
        webController.destroyTab(tabId)
        failedTabs.remove(tabId)
        if (state.jsDialog?.tabId == tabId) _uiState.update { it.copy(jsDialog = null) }
        if (state.permissionRequest?.tabId == tabId) _uiState.update { it.copy(permissionRequest = null) }
        val recent = recordClosedTab(state, closedTab)
        val remaining = state.tabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(id = idGen())
            _uiState.update { it.copy(tabs = listOf(fresh), currentTabId = fresh.id, recentlyClosed = recent) }
            maybeLoadHomepage(fresh.id)
            persistTabs()
            persistRecentlyClosed()
            return
        }
        val newCurrentId = if (state.currentTabId == tabId) {
            remaining[(index - 1).coerceAtLeast(0)].id
        } else {
            state.currentTabId
        }
        _uiState.update { it.copy(tabs = remaining, currentTabId = newCurrentId, recentlyClosed = recent) }
        // 关闭当前标签后切到的新标签若是快照恢复、尚未加载的标签，立即加载，避免空白页
        if (pendingTabLoads.remove(newCurrentId)) {
            val next = remaining.firstOrNull { it.id == newCurrentId }
            if (next != null && !next.isHome) loadInTab(newCurrentId, next.url)
        }
        persistTabs()
        persistRecentlyClosed()
    }

    /** 普通会话关闭有地址的网页标签时记入最近关闭列表（最新在前）；无痕模式不记录，最多保留 [MAX_RECENTLY_CLOSED] 条。 */
    private fun recordClosedTab(state: BrowserUiState, tab: BrowserTab): List<RecentlyClosedTab> {
        if (state.incognito || tab.isHome || tab.url.isBlank()) return state.recentlyClosed
        val entry = RecentlyClosedTab(id = idGen(), url = tab.url, title = tab.title, closedAt = clock())
        recentlyClosedTouched = true
        return (listOf(entry) + state.recentlyClosed).take(MAX_RECENTLY_CLOSED)
    }

    /** 从最近关闭列表恢复标签页并切换过去；达到标签上限时提示并保留条目。 */
    fun restoreClosedTab(id: String): Boolean {
        val state = _uiState.value
        val entry = state.recentlyClosed.firstOrNull { it.id == id } ?: return false
        if (state.incognito) return false
        if (state.tabs.size >= MAX_TABS) {
            emitMessage("最多只能打开 $MAX_TABS 个标签页")
            return false
        }
        val tab = BrowserTab(id = idGen())
        dismissFind()
        tabsTouched = true
        recentlyClosedTouched = true
        _uiState.update {
            it.copy(
                tabs = it.tabs + tab,
                currentTabId = tab.id,
                recentlyClosed = it.recentlyClosed.filterNot { item -> item.id == id },
                reader = null,
            )
        }
        loadInTab(tab.id, entry.url)
        persistTabs()
        persistRecentlyClosed()
        return true
    }

    // ---------- 书签 ----------

    fun toggleBookmark() {
        val tab = _uiState.value.currentTab ?: return
        if (tab.isHome || tab.url.isBlank()) {
            emitMessage("当前页面无法加入书签")
            return
        }
        val url = tab.url
        val existing = _uiState.value.bookmarks.firstOrNull { it.url == url }
        if (existing != null) {
            removeBookmark(existing.id)
            return
        }
        val title = tab.title.ifBlank { url }
        val now = clock()
        viewModelScope.launch {
            store.updateBookmarks { list -> BookmarkOps.add(list, title, url, now, idGen) }
        }
        emitMessage("已添加书签")
    }

    /** 手动新增书签（标题留空时回退为网址）；网址无效返回 false，已存在同一网址时更新标题。 */
    fun addBookmark(title: String, rawUrl: String): Boolean {
        val url = normalizeWebUrl(rawUrl) ?: run {
            emitMessage("网址无效，请输入完整网址（如 https://example.com）")
            return false
        }
        val existing = _uiState.value.bookmarks.firstOrNull { it.url == url }
        val now = clock()
        viewModelScope.launch {
            store.updateBookmarks { list -> BookmarkOps.add(list, title, url, now, idGen) }
        }
        emitMessage(if (existing != null) "已更新书签" else "已添加书签")
        return true
    }

    /** 编辑已有书签的标题与网址；网址无效或书签不存在返回 false。 */
    fun updateBookmark(id: String, title: String, rawUrl: String): Boolean {
        val url = normalizeWebUrl(rawUrl) ?: run {
            emitMessage("网址无效，请输入完整网址（如 https://example.com）")
            return false
        }
        if (_uiState.value.bookmarks.none { it.id == id }) {
            emitMessage("书签不存在")
            return false
        }
        viewModelScope.launch {
            store.updateBookmarks { list -> BookmarkOps.update(list, id, title, url) }
        }
        emitMessage("已保存修改")
        return true
    }

    fun removeBookmark(id: String) {
        viewModelScope.launch {
            store.updateBookmarks { list -> BookmarkOps.remove(list, id) }
        }
        emitMessage("已删除书签")
    }

    /** 生成标准 HTML 书签文件内容（Netscape 格式）；没有书签时提示并返回 null。 */
    fun exportBookmarksHtml(): String? {
        val list = _uiState.value.bookmarks
        if (list.isEmpty()) {
            emitMessage("还没有书签可导出")
            return null
        }
        return BookmarkHtml.render(list)
    }

    /** 报告导出结果：写入成功提示数量，失败提示重试。 */
    fun onBookmarksExported(success: Boolean, count: Int) {
        if (success) {
            emitMessage("已导出 $count 个书签")
        } else {
            emitMessage("导出失败，请重试")
        }
    }

    /**
     * 解析并合并标准 HTML 书签文件：导入项排在现有书签之前，重复 URL 更新标题并计入「更新」，
     * 无效或重复链接计入「跳过」。没有可导入条目时提示并返回 false。
     */
    fun importBookmarksHtml(html: String): Boolean {
        val parsed = BookmarkHtml.parse(html)
        if (parsed.entries.isEmpty()) {
            val message = if (parsed.skipped > 0) {
                "未找到可导入的书签（已跳过 ${parsed.skipped} 条无效链接）"
            } else {
                "未找到可导入的书签"
            }
            emitMessage(message)
            return false
        }
        viewModelScope.launch {
            var added = 0
            var updated = 0
            store.updateBookmarks { list ->
                val merged = BookmarkHtml.merge(list, parsed.entries, clock(), idGen)
                added = merged.added
                updated = merged.updated
                merged.bookmarks
            }
            val message = buildString {
                append("已导入书签：新增 $added 项，更新 $updated 项")
                if (parsed.skipped > 0) append("，跳过 ${parsed.skipped} 项")
            }
            emitMessage(message)
        }
        return true
    }

    /** 读取或写入书签文件失败时的统一提示。 */
    fun onBookmarkImportFailed() {
        emitMessage("导入失败，请检查文件后重试")
    }

    // ---------- 历史记录 ----------

    fun removeHistory(id: String) {
        viewModelScope.launch {
            store.updateHistory { list -> HistoryOps.remove(list, id) }
        }
        emitMessage("已删除该条历史记录")
    }

    fun clearHistory() {
        viewModelScope.launch {
            store.updateHistory { HistoryOps.clear() }
        }
        emitMessage("已清空历史记录")
    }

    // ---------- 无痕模式 ----------

    fun toggleIncognito() = setIncognito(!_uiState.value.incognito)

    /**
     * 切换无痕模式。WebView 的 Cookie / 缓存 / 本地存储是应用级单例，
     * 因此采用「独立无痕会话」：进入时快照普通 Cookie 后清空全局数据并换一整套全新标签，
     * 退出时清空无痕数据并写回普通 Cookie 与普通标签页，保证两边互不串数据。
     */
    fun setIncognito(enabled: Boolean) {
        if (_uiState.value.incognito == enabled) return
        if (enabled) enterIncognito() else exitIncognito()
    }

    private fun enterIncognito() {
        val state = _uiState.value
        normalTabsBackup = state.tabs.map { SavedTab(url = it.url, title = it.title) }
        normalTabIndexBackup = state.tabs.indexOfFirst { it.id == state.currentTabId }.coerceAtLeast(0)
        webController.startIncognitoSession(incognitoCandidateUrls(state))
        // 销毁普通会话的 WebView，无痕会话从一个全新的主页标签开始
        state.tabs.forEach { webController.destroyTab(it.id) }
        failedTabs.clear()
        pendingTabLoads.clear()
        httpsUpgrades.clear()
        httpFallbackHosts.clear()
        pendingDownloads.clear()
        val fresh = BrowserTab(id = idGen())
        _uiState.update {
            it.copy(
                incognito = true,
                tabs = listOf(fresh),
                currentTabId = fresh.id,
                jsDialog = null,
                permissionRequest = null,
                findInPage = FindInPageState(),
                recentlyClosed = emptyList(),
                reader = null,
                sslWarning = null,
                externalLink = null,
                downloadPrompt = null,
            )
        }
        tabsTouched = true
        initialHomepageApplied = true
        recentlyClosedTouched = true
        // 进入无痕时同时清空持久化的最近关闭列表，避免退出无痕或重启后残留
        viewModelScope.launch {
            store.updateRecentlyClosed(emptyList())
        }
        emitMessage("已开启无痕模式：已隔离 Cookie、缓存与本地存储")
    }

    private fun exitIncognito() {
        val state = _uiState.value
        val backup = normalTabsBackup.ifEmpty { listOf(SavedTab(url = "", title = "")) }
        val index = normalTabIndexBackup.coerceIn(0, backup.lastIndex)
        // 先清理无痕数据并恢复普通 Cookie 快照（此时无痕页面仍在，可一并清理其磁盘缓存）
        webController.stopIncognitoSession()
        state.tabs.forEach { webController.destroyTab(it.id) }
        failedTabs.clear()
        pendingTabLoads.clear()
        httpsUpgrades.clear()
        httpFallbackHosts.clear()
        pendingDownloads.clear()
        normalTabsBackup = emptyList()
        normalTabIndexBackup = 0
        val tabs = backup.map { BrowserTab(id = idGen(), url = it.url.trim(), title = it.title) }
        val current = tabs[index]
        tabs.forEach { tab -> if (!tab.isHome) pendingTabLoads += tab.id }
        _uiState.update {
            it.copy(
                incognito = false,
                tabs = tabs,
                currentTabId = current.id,
                jsDialog = null,
                permissionRequest = null,
                findInPage = FindInPageState(),
                recentlyClosed = emptyList(),
                reader = null,
                sslWarning = null,
                externalLink = null,
                downloadPrompt = null,
            )
        }
        if (!current.isHome) {
            loadInTab(current.id, current.url, persist = false)
        }
        recentlyClosedTouched = true
        persistTabs()
        persistRecentlyClosed()
        emitMessage("已关闭无痕模式：已恢复普通会话数据")
    }

    /** 进入无痕前收集需要快照 Cookie 的站点来源：当前标签、历史、书签、快捷入口与主页。 */
    private fun incognitoCandidateUrls(state: BrowserUiState): List<String> =
        CookieSnapshot.cookieUrls(
            buildList {
                addAll(state.tabs.map { it.url })
                addAll(state.history.map { it.url })
                addAll(state.bookmarks.map { it.url })
                addAll(state.shortcuts.map { it.url })
                add(state.settings.homepage)
            },
        ).take(MAX_COOKIE_SNAPSHOT_SITES)

    // ---------- 设置 ----------

    fun setHomepage(raw: String): Boolean {
        val input = raw.trim()
        val normalized = if (input.isEmpty()) "" else AddressResolver.normalizeHomepageUrl(input)
        if (normalized == null) {
            emitMessage("主页地址无效，请输入完整网址（如 https://example.com）")
            return false
        }
        _uiState.update { it.copy(settings = it.settings.copy(homepage = normalized)) }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(homepage = normalized) }
        }
        emitMessage(if (normalized.isEmpty()) "已恢复内置主页" else "已保存主页")
        return true
    }

    fun setSearchEngine(engine: SearchEngine) {
        _uiState.update { it.copy(settings = it.settings.copy(searchEngine = engine)) }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(searchEngine = engine) }
        }
    }

    fun setFontSize(size: BrowserFontSize) {
        _uiState.update { it.copy(settings = it.settings.copy(fontScalePercent = size.percent)) }
        if (appliedTextZoom != size.percent) {
            appliedTextZoom = size.percent
            webController.setTextZoom(size.percent)
        }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(fontScalePercent = size.percent) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(settings = it.settings.copy(themeMode = mode)) }
        viewModelScope.launch {
            store.updateSettings { settings -> settings.copy(themeMode = mode) }
        }
    }

    /** 清除网页缓存、Cookie 与网站本地存储；书签、历史与设置保持不变。 */
    fun clearBrowsingData() {
        webController.clearBrowsingData()
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { tab ->
                    if (tab.isHome) tab else tab.copy(canGoBack = false, canGoForward = false)
                },
            )
        }
        emitMessage("已清除缓存与 Cookie")
    }

    // ---------- 主页快捷入口 ----------

    /** 把当前网页添加为主页快捷入口；主页 / 空白页 / 非 http(s) 页面或达到上限时提示并返回 false。 */
    fun addCurrentPageToShortcut(): Boolean {
        val tab = _uiState.value.currentTab ?: return false
        if (tab.isHome || tab.url.isBlank()) {
            emitMessage("当前页面无法添加到快捷入口")
            return false
        }
        val url = normalizeWebUrl(tab.url) ?: run {
            emitMessage("当前页面无法添加到快捷入口")
            return false
        }
        if (!ShortcutOps.canAdd(_uiState.value.shortcuts, url)) {
            emitMessage("最多只能添加 ${ShortcutOps.MAX_SHORTCUTS} 个快捷入口")
            return false
        }
        val title = tab.title.ifBlank { url }
        val exists = _uiState.value.shortcuts.any { it.url == url }
        viewModelScope.launch {
            store.updateShortcuts { list -> ShortcutOps.add(list, title, url, idGen) }
        }
        emitMessage(if (exists) "已更新快捷入口" else "已添加快捷入口")
        return true
    }

    fun addShortcut(title: String, rawUrl: String): Boolean {
        val url = normalizeWebUrl(rawUrl) ?: run {
            emitMessage("网址无效，请输入完整网址（如 https://example.com）")
            return false
        }
        if (!ShortcutOps.canAdd(_uiState.value.shortcuts, url)) {
            emitMessage("最多只能添加 ${ShortcutOps.MAX_SHORTCUTS} 个快捷入口")
            return false
        }
        viewModelScope.launch {
            store.updateShortcuts { list -> ShortcutOps.add(list, title, url, idGen) }
        }
        emitMessage("已添加快捷入口")
        return true
    }

    fun updateShortcut(id: String, title: String, rawUrl: String): Boolean {
        val url = normalizeWebUrl(rawUrl) ?: run {
            emitMessage("网址无效，请输入完整网址（如 https://example.com）")
            return false
        }
        viewModelScope.launch {
            store.updateShortcuts { list -> ShortcutOps.update(list, id, title, url) }
        }
        emitMessage("已保存修改")
        return true
    }

    fun removeShortcut(id: String) {
        viewModelScope.launch {
            store.updateShortcuts { list -> ShortcutOps.remove(list, id) }
        }
        emitMessage("已删除快捷入口")
    }

    fun resetShortcuts() {
        viewModelScope.launch {
            store.updateShortcuts { ShortcutOps.reset() }
        }
        emitMessage("已恢复默认快捷入口")
    }

    /** 拖拽排序快捷入口：[fromIndex] 为原下标，[toIndex] 为目标下标（移动后所在位置）。 */
    fun moveShortcut(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        if (fromIndex !in _uiState.value.shortcuts.indices) return
        if (toIndex !in _uiState.value.shortcuts.indices) return
        viewModelScope.launch {
            store.updateShortcuts { list -> ShortcutOps.move(list, fromIndex, toIndex) }
        }
    }

    private fun normalizeWebUrl(raw: String): String? =
        AddressResolver.normalizeHomepageUrl(raw)?.takeIf {
            it.startsWith("http://") || it.startsWith("https://")
        }

    // ---------- 下载 ----------

    fun refreshDownloads() {
        val items = try {
            downloader.list()
        } catch (_: Exception) {
            emptyList()
        }
        _uiState.update { it.copy(downloads = items, downloadsLoaded = true) }
    }

    fun removeDownload(id: Long) {
        downloader.remove(id)
        refreshDownloads()
        emitMessage("已移除下载记录")
    }

    fun openDownload(id: Long) {
        if (!downloader.open(id)) {
            emitMessage("无法打开该文件（可能尚未下载完成）")
        }
    }

    /** 系统 DownloadManager 回调下载结束：刷新下载列表并在应用内提示成功或失败。 */
    private fun onDownloadFinished(finished: DownloadFinished) {
        refreshDownloads()
        val name = finished.fileName.ifBlank { "文件" }
        emitMessage(if (finished.successful) "下载完成：$name" else "下载失败：$name")
    }

    // ---------- 生命周期 ----------

    private fun emitMessage(text: String) {
        messageChannel.trySend(text)
    }

    /** 把当前标签页列表与选中下标写入本地快照；数据未加载或无痕模式下不写入。 */
    private fun persistTabs() {
        val state = _uiState.value
        if (!state.loaded || state.incognito) return
        val saved = state.tabs.map { SavedTab(url = it.url, title = it.title) }
        val index = state.tabs.indexOfFirst { it.id == state.currentTabId }.coerceAtLeast(0)
        viewModelScope.launch {
            store.updateTabs(saved, index)
        }
    }

    /** 把最近关闭列表写入本地快照；数据未加载或无痕模式下不写入。 */
    private fun persistRecentlyClosed() {
        val state = _uiState.value
        if (!state.loaded || state.incognito) return
        val items = state.recentlyClosed.take(MAX_RECENTLY_CLOSED)
        viewModelScope.launch {
            store.updateRecentlyClosed(items)
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            if (state.tabs.none { it.id == tabId }) {
                state
            } else {
                state.copy(tabs = state.tabs.map { if (it.id == tabId) transform(it) else it })
            }
        }
    }

    override fun onCleared() {
        webController.listener = null
        webController.destroyAll()
        downloader.setOnDownloadFinished(null)
        super.onCleared()
    }

    companion object {
        const val MAX_TABS = 20

        /** 最近关闭列表最多保留的条数。 */
        const val MAX_RECENTLY_CLOSED = 10

        /** 进入无痕会话时最多快照的站点数量，避免历史过多时启动耗时。 */
        private const val MAX_COOKIE_SNAPSHOT_SITES = 100

        /** 隐私面板按站点展示的最大条数。 */
        private const val MAX_PRIVACY_SITES = 50

        /** 阅读模式提取失败时的回退提示。 */
        private const val READER_FALLBACK_MESSAGE = "未能提取正文，已保持原页面"

        /** 供 MainActivity 通过 viewModels 委托创建实例（与其它 ZenKit 应用一致的写法）。 */
        fun factory(
            store: BrowserStore,
            webController: BrowserWebController,
            downloader: Downloader,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { BrowserViewModel(store, webController, downloader) }
        }
    }
}
