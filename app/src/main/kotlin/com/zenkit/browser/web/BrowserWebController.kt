package com.zenkit.browser.web

import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import com.zenkit.browser.domain.BlockCategory
import com.zenkit.browser.domain.ExternalLinkRequest
import com.zenkit.browser.domain.PagePermissionRequest
import com.zenkit.browser.domain.SslWarning
import com.zenkit.browser.session.JsDialogRequest

/** WebView 事件回调（均在主线程触发）。 */
interface BrowserWebListener {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onReceivedTitle(tabId: String, title: String)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onMainFrameError(tabId: String, url: String, description: String)
    fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    )

    fun onBlockedScheme(tabId: String, url: String)

    /** 页面请求在新窗口打开链接（`target=_blank` / `window.open`），由上层决定新建标签页。 */
    fun onNewWindowRequested(tabId: String, url: String)

    /** 页面调用 `alert` / `confirm` / `prompt`；由上层展示对话框后调用 [BrowserWebController.resolveJsDialog]。 */
    fun onJsDialogRequested(tabId: String, request: JsDialogRequest) {}

    /** 页内查找结果：`activeMatchIndex` 为 1 基的当前匹配序号（0 表示无匹配），`matchesCount` 为匹配总数。 */
    fun onFindResult(tabId: String, activeMatchIndex: Int, matchesCount: Int) {}

    /**
     * 网页请求权限（摄像头 / 麦克风 / 定位等）；由上层弹窗询问后调用
     * [BrowserWebController.resolvePermissionRequest]。每个请求必须先被允许或拒绝。
     */
    fun onPermissionRequested(tabId: String, request: PagePermissionRequest) {}

    /** 网页或 WebView 主动取消了挂起的权限请求（如定位提示被隐藏）；上层应收起对应弹窗。 */
    fun onPermissionRequestCancelled(tabId: String) {}

    /** 网页 `blob:` 链接内容经脚本桥接完整读回后回调（主线程），由上层按内联下载保存。 */
    fun onBlobDownloadReady(
        tabId: String,
        requestId: String,
        mimeType: String?,
        contentDisposition: String?,
        bytes: ByteArray,
    ) {}

    /** 网页 `blob:` 链接内容读取失败或超时；[message] 可直接用于提示用户。 */
    fun onBlobDownloadFailed(tabId: String, requestId: String, message: String) {}

    /** 第三方广告 / 统计 / 跟踪 / 社交子资源被拦截（主线程回调），用于隐私面板计数。 */
    fun onTrackerBlocked(
        tabId: String,
        requestUrl: String,
        host: String,
        pageHost: String,
        category: BlockCategory,
    ) {}

    /**
     * 阅读模式正文提取脚本执行完成（主线程回调）；[payload] 为编码后的正文记录串，
     * 提取失败或页面不可用时为 null / "null"，由上层解码并决定回退。
     */
    fun onReaderExtracted(tabId: String, payload: String?) {}

    /**
     * 主帧遇到 SSL 证书错误；由上层展示明确警告后调用 [BrowserWebController.resolveSslWarning]。
     * 未回传选择前加载保持挂起，绝不自动继续。
     */
    fun onSslWarningRequested(tabId: String, warning: SslWarning) {}

    /**
     * 开启外链确认后，跨站主帧跳转被暂存；由上层确认后调用 [BrowserWebController.resolveExternalLink]。
     */
    fun onExternalLinkRequested(tabId: String, request: ExternalLinkRequest) {}

    /** HTTPS 页面中的 http 明文子资源被拦截（主线程回调），用于混合内容提示。 */
    fun onMixedContentBlocked(tabId: String, requestUrl: String, host: String) {}
}

/** 网页 `<input type="file">` 文件选择器抽象：由界面层用系统文件选择器实现。 */
fun interface BrowserFileChooser {
    /**
     * 发起文件选择；完成后通过 [onResult] 回传选中的 URI 列表（取消或失败传 null）。
     * 回调必须在主线程调用，且只会对最近一次请求生效。
     */
    fun launch(params: WebChromeClient.FileChooserParams, onResult: (List<Uri>?) -> Unit)
}

/** 标签页 WebView 控制抽象，便于在 ViewModel 单测中替换为假实现。 */
interface BrowserWebController {
    var listener: BrowserWebListener?

    /** 为标签页创建（如需要）并加载 URL；返回 false 表示系统 WebView 不可用。 */
    fun loadUrl(tabId: String, url: String): Boolean

    fun goBack(tabId: String): Boolean
    fun goForward(tabId: String): Boolean
    fun reload(tabId: String)
    fun stopLoading(tabId: String)
    fun canGoBack(tabId: String): Boolean = false
    fun canGoForward(tabId: String): Boolean = false
    fun cookieFor(url: String): String? = null

    /** 设置所有标签页网页字号百分比。 */
    fun setTextZoom(percent: Int)

    /** 设置广告 / 跟踪拦截策略：[enabled] 为总开关，[allowedSites] 为用户放行的站点主机集合。 */
    fun setBlockingPolicy(enabled: Boolean, allowedSites: Set<String>) = Unit

    /** 销毁标签页的 WebView（停止加载、清空回退栈）。 */
    fun destroyTab(tabId: String)
    fun destroyAll()

    /** 将标签页 WebView 挂载到 Compose 容器（用于显示当前标签页）。 */
    fun attachTo(tabId: String, container: ViewGroup)

    /** 将容器内 WebView 摘除但保留页面状态（返回内置主页时使用）。 */
    fun detachFrom(container: ViewGroup)

    /**
     * 回传 JS 弹窗的用户选择：`confirm = false` 表示取消；
     * `prompt` 确认时 `input` 为输入文本（可为 null，按空串处理）。未知 [requestId] 直接忽略。
     */
    fun resolveJsDialog(tabId: String, requestId: String, confirm: Boolean, input: String? = null) = Unit

    /** 设置网页文件选择实现；传 null 表示取消后续上传请求。 */
    fun setFileChooser(chooser: BrowserFileChooser?) = Unit

    /** 在标签页中异步查找 [query] 并高亮全部匹配；结果通过 [BrowserWebListener.onFindResult] 回调。 */
    fun findAll(tabId: String, query: String) = Unit

    /** 跳到下一个（[forward] 为 true）或上一个匹配。 */
    fun findNext(tabId: String, forward: Boolean) = Unit

    /** 清除标签页中的查找高亮。 */
    fun clearFind(tabId: String) = Unit

    /** 清除网页缓存、Cookie 与网站本地存储（不影响书签、历史与应用设置）。 */
    fun clearBrowsingData() = Unit

    /**
     * 进入无痕会话：快照 [candidateUrls] 对应站点的普通 Cookie（内存 + 私有存储，便于异常退出后恢复），
     * 随后清空全局 Cookie、缓存与网站本地存储，使无痕浏览从干净状态开始。
     */
    fun startIncognitoSession(candidateUrls: List<String>) = Unit

    /** 退出无痕会话：清空无痕期间的 Cookie、缓存与本地存储，并写回进入前保存的普通 Cookie 快照。 */
    fun stopIncognitoSession() = Unit

    /** 应用启动时调用：若上次停留在无痕会话（进程被回收等），清理残留无痕数据并恢复普通 Cookie 快照。 */
    fun recoverIncognitoSessionIfNeeded() = Unit

    /** 回传网页权限请求的用户选择：`allow = true` 允许，`false` 拒绝；未知 [requestId] 直接忽略。 */
    fun resolvePermissionRequest(tabId: String, requestId: String, allow: Boolean) = Unit

    /**
     * 读取标签页页面内创建的 `blob:` 链接内容（blob 仅存在于页面上下文中，需通过脚本分片读回）。
     * 返回 false 表示无法发起（标签页已关闭 / 非主线程 / 无可用 WebView），上层可直接提示失败；
     * 发起成功后通过 [BrowserWebListener.onBlobDownloadReady] 或 [BrowserWebListener.onBlobDownloadFailed] 回调结果。
     */
    fun fetchBlobDownload(
        tabId: String,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
    ): Boolean = false

    /**
     * 在标签页中执行阅读模式正文提取脚本；返回 false 表示无法发起（标签页不存在 / 非主线程）。
     * 结果通过 [BrowserWebListener.onReaderExtracted] 回调，不改动页面本身。
     */
    fun requestReaderExtraction(tabId: String): Boolean = false

    /** 设置跨站外链跳转是否需要用户确认（默认关闭，直接跳转）。 */
    fun setExternalLinkConfirmation(enabled: Boolean) = Unit

    /** 回传证书错误警告的用户选择：`proceed = true` 继续加载（风险自担），`false` 取消并报错。 */
    fun resolveSslWarning(tabId: String, requestId: String, proceed: Boolean) = Unit

    /** 回传外链跳转的用户选择：`proceed = true` 继续跳转，`false` 停留在当前页。 */
    fun resolveExternalLink(tabId: String, requestId: String, proceed: Boolean) = Unit
}
