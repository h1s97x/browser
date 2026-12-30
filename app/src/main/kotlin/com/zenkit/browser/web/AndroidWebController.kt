package com.zenkit.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.zenkit.browser.domain.CookieSnapshot
import com.zenkit.browser.domain.CookieSnapshotEntry
import com.zenkit.browser.domain.ExternalLinkRequest
import com.zenkit.browser.domain.InlineDownloads
import com.zenkit.browser.domain.NavigationGuard
import com.zenkit.browser.domain.PagePermissionDecision
import com.zenkit.browser.domain.PagePermissionRequest
import com.zenkit.browser.domain.PagePermissionType
import com.zenkit.browser.domain.PagePermissions
import com.zenkit.browser.domain.SslProblem
import com.zenkit.browser.domain.SslWarning
import com.zenkit.browser.domain.TrackingBlocker
import com.zenkit.browser.domain.WebUrls
import com.zenkit.browser.session.JsDialogRequest
import com.zenkit.browser.session.JsDialogType
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 基于系统 WebView 的控制实现：每个标签页一个 WebView，惰性创建、按需挂载到 Compose 容器。
 *
 * `target=_blank` 与 `window.open` 通过 [WebChromeClient.onCreateWindow] 截获目标地址，
 * 交给上层在新标签页中打开，当前页面保持不变；`alert` / `confirm` / `prompt`
 * 通过 [WebChromeClient.onJsAlert] 等回调交给应用内对话框处理。
 */
class AndroidWebController(context: Context) : BrowserWebController {

    private val appContext = context.applicationContext
    private val incognitoPrefs = appContext.getSharedPreferences("browser_incognito", Context.MODE_PRIVATE)
    private var incognitoCookieSnapshot: String? = null
    private val webViews = LinkedHashMap<String, WebView>()
    private var textZoomPercent = 100
    private var jsDialogSeq = 0L
    private val pendingJsDialogs = mutableMapOf<String, PendingJsDialog>()
    private var fileChooser: BrowserFileChooser? = null
    private var fileChooserSeq = 0L
    private var pendingFileRequest: PendingFileRequest? = null
    private var permissionSeq = 0L
    private val pendingPermissions = mutableMapOf<String, PendingPermission>()
    private var blobRequestSeq = 0L
    private val pendingBlobRequests = mutableMapOf<String, PendingBlobRequest>()
    private var sslSeq = 0L
    private val pendingSslWarnings = mutableMapOf<String, PendingSslWarning>()
    private var externalLinkSeq = 0L
    private val pendingExternalLinks = mutableMapOf<String, PendingExternalLink>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var blockingEnabled = true

    @Volatile
    private var blockingAllowedSites: Set<String> = emptySet()

    @Volatile
    private var externalLinkConfirmation = false

    /** 各标签页当前主帧地址：shouldInterceptRequest 在后台线程调用，不能读 WebView.url，用此映射代替。 */
    private val currentMainUrls = ConcurrentHashMap<String, String>()

    private data class PendingJsDialog(val tabId: String, val result: JsResult)
    private data class PendingSslWarning(
        val tabId: String,
        val url: String,
        val description: String,
        val handler: SslErrorHandler,
    )

    private data class PendingExternalLink(val tabId: String, val url: String)
    private data class PendingFileRequest(val id: Long, val callback: ValueCallback<Array<Uri>>)
    private data class PendingPermission(
        val tabId: String,
        val allow: () -> Unit,
        val deny: () -> Unit,
    )

    private class PendingBlobRequest(
        val tabId: String,
        val contentDisposition: String?,
        val fallbackMimeType: String?,
        val buffer: ByteArrayOutputStream = ByteArrayOutputStream(),
        var mimeType: String? = null,
        var timeout: Runnable? = null,
    )

    override var listener: BrowserWebListener? = null

    override fun setTextZoom(percent: Int) {
        textZoomPercent = percent.coerceIn(50, 200)
        webViews.values.forEach { it.settings.textZoom = textZoomPercent }
    }

    override fun setBlockingPolicy(enabled: Boolean, allowedSites: Set<String>) {
        blockingEnabled = enabled
        blockingAllowedSites = allowedSites
    }

    override fun setExternalLinkConfirmation(enabled: Boolean) {
        externalLinkConfirmation = enabled
    }

    override fun loadUrl(tabId: String, url: String): Boolean {
        val webView = obtainWebView(tabId) ?: return false
        currentMainUrls[tabId] = url
        webView.loadUrl(url)
        return true
    }

    override fun goBack(tabId: String): Boolean {
        val webView = webViews[tabId] ?: return false
        if (!webView.canGoBack()) return false
        webView.goBack()
        return true
    }

    override fun goForward(tabId: String): Boolean {
        val webView = webViews[tabId] ?: return false
        if (!webView.canGoForward()) return false
        webView.goForward()
        return true
    }

    override fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    override fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    override fun canGoBack(tabId: String): Boolean = webViews[tabId]?.canGoBack() ?: false

    override fun canGoForward(tabId: String): Boolean = webViews[tabId]?.canGoForward() ?: false

    override fun cookieFor(url: String): String? = try {
        CookieManager.getInstance().getCookie(url)
    } catch (_: Throwable) {
        null
    }

    override fun destroyTab(tabId: String) {
        cancelJsDialogs(tabId)
        cancelPermissionsForTab(tabId)
        cancelBlobRequestsForTab(tabId)
        cancelSslWarningsForTab(tabId)
        cancelExternalLinksForTab(tabId)
        currentMainUrls.remove(tabId)
        val webView = webViews.remove(tabId) ?: return
        (webView.parent as? ViewGroup)?.removeView(webView)
        try {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            webView.removeAllViews()
            webView.destroy()
        } catch (_: Throwable) {
            // 忽略销毁过程中的异常，避免退出时崩溃
        }
    }

    override fun destroyAll() {
        cancelAllJsDialogs()
        cancelPendingFileRequest()
        cancelAllPermissions()
        cancelAllBlobRequests()
        cancelAllSslWarnings()
        webViews.keys.toList().forEach { destroyTab(it) }
    }

    override fun fetchBlobDownload(
        tabId: String,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
    ): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) return false
        val webView = webViews[tabId] ?: return false
        val requestId = "blob-${++blobRequestSeq}"
        val pending = PendingBlobRequest(tabId, contentDisposition, mimeType)
        val timeout = Runnable { finishBlobFailed(requestId, BLOB_TIMEOUT_MESSAGE) }
        pending.timeout = timeout
        pendingBlobRequests[requestId] = pending
        mainHandler.postDelayed(timeout, BLOB_TIMEOUT_MS)
        return try {
            webView.evaluateJavascript(buildBlobFetchScript(requestId, url), null)
            true
        } catch (_: Throwable) {
            mainHandler.removeCallbacks(timeout)
            pendingBlobRequests.remove(requestId)
            false
        }
    }

    override fun requestReaderExtraction(tabId: String): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) return false
        val webView = webViews[tabId] ?: return false
        return try {
            webView.evaluateJavascript(buildReaderExtractionScript()) { result ->
                if (webViews.containsKey(tabId)) listener?.onReaderExtracted(tabId, result)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * 阅读模式提取脚本：克隆 body 后剔除导航 / 脚本等噪声，按段落文本量给容器打分
     * （article / main 加权、链接密度过高降权），选出最佳容器后按页面顺序收集
     * 标题 / 段落 / 引用 / 列表项，输出 `K.<encodeURIComponent(text)>` 逗号串；正文过短返回 null。
     */
    private fun buildReaderExtractionScript(): String = """
        (function(){
          try {
            var body = document.body;
            if (!body) { return null; }
            var clone = body.cloneNode(true);
            var junk = clone.querySelectorAll(
              'script,style,noscript,nav,aside,footer,header,form,iframe,svg,button,input,select,textarea,' +
              '[role=navigation],[role=banner],[role=contentinfo],[aria-hidden=true]'
            );
            for (var i = 0; i < junk.length; i++) { junk[i].parentNode.removeChild(junk[i]); }
            function score(el){
              var s = 0;
              var ps = el.querySelectorAll('p');
              for (var j = 0; j < ps.length; j++) {
                var t = (ps[j].textContent || '').trim();
                if (t.length > 40) { s += t.length; }
              }
              var text = (el.textContent || '').length || 1;
              var links = el.querySelectorAll('a');
              var linkText = 0;
              for (var k = 0; k < links.length; k++) { linkText += (links[k].textContent || '').length; }
              if (linkText / text > 0.5) { s = s * 0.3; }
              return s;
            }
            var candidates = clone.querySelectorAll('article,main,[role=main],div,section');
            var best = null;
            var bestScore = 0;
            for (var c = 0; c < candidates.length; c++) {
              var el = candidates[c];
              var s = score(el);
              if (el.tagName === 'ARTICLE' || el.tagName === 'MAIN') { s *= 1.5; }
              if (s > bestScore) { bestScore = s; best = el; }
            }
            var root = best || clone;
            var records = [];
            var title = (document.title || '').trim();
            if (title) { records.push('T.' + encodeURIComponent(title)); }
            var nodes = root.querySelectorAll('h1,h2,h3,h4,p,blockquote,li,pre');
            var seen = {};
            var total = 0;
            for (var n = 0; n < nodes.length && records.length < 601; n++) {
              var node = nodes[n];
              var text = (node.textContent || '').replace(/\s+/g, ' ').trim();
              if (!text || seen[text]) { continue; }
              seen[text] = 1;
              var tag = node.tagName;
              var kind = 'P';
              if (tag === 'H1' || tag === 'H2' || tag === 'H3' || tag === 'H4') { kind = 'H'; }
              else if (tag === 'BLOCKQUOTE') { kind = 'Q'; }
              else if (tag === 'LI') { kind = 'L'; }
              records.push(kind + '.' + encodeURIComponent(text));
              total += text.length;
            }
            if (total < 120) { return null; }
            return records.join(',');
          } catch (e) { return null; }
        })()
    """.trimIndent()

    /** 读取 blob 的脚本：fetch -> blob -> 按 256 KB 切片 FileReader.readAsDataURL -> 桥接回传 base64 分片。 */
    private fun buildBlobFetchScript(requestId: String, url: String): String {
        val rid = JSONObject.quote(requestId)
        val target = JSONObject.quote(url)
        val maxBytes = InlineDownloads.MAX_BYTES
        return """
            (function(){
              var rid = $rid;
              var bridge = window.ZenKitDownloadBridge;
              if (!bridge) { return; }
              fetch($target).then(function(res){ return res.blob(); }).then(function(blob){
                if (blob.size > $maxBytes) { bridge.onBlobFailed(rid, 'TOO_LARGE'); return; }
                bridge.onBlobMeta(rid, blob.type || "", blob.size);
                var chunk = 262144;
                var offset = 0;
                function next(){
                  if (offset >= blob.size) { bridge.onBlobDone(rid); return; }
                  var end = Math.min(offset + chunk, blob.size);
                  var reader = new FileReader();
                  reader.onload = function(){
                    var data = String(reader.result);
                    var idx = data.indexOf(',');
                    bridge.onBlobChunk(rid, idx >= 0 ? data.substring(idx + 1) : data);
                    offset = end;
                    next();
                  };
                  reader.onerror = function(){ bridge.onBlobFailed(rid, 'BLOB_READ_ERROR'); };
                  reader.readAsDataURL(blob.slice(offset, end));
                }
                next();
              }).catch(function(e){
                bridge.onBlobFailed(rid, (e && e.message) ? String(e.message) : 'BLOB_READ_ERROR');
              });
            })();
        """.trimIndent()
    }

    /** 暴露给网页脚本的下载桥（仅用于把当前页面里 blob: 内容分片传回原生侧）。 */
    private inner class DownloadBridge {
        @JavascriptInterface
        fun onBlobMeta(rid: String?, mime: String?, size: Double) {
            mainHandler.post {
                val id = rid ?: return@post
                val pending = pendingBlobRequests[id] ?: return@post
                pending.mimeType = mime
                if (size > InlineDownloads.MAX_BYTES) finishBlobFailed(id, InlineDownloads.TOO_LARGE_MESSAGE)
            }
        }

        @JavascriptInterface
        fun onBlobChunk(rid: String?, base64: String?) {
            mainHandler.post {
                val id = rid ?: return@post
                val pending = pendingBlobRequests[id] ?: return@post
                val decoded = try {
                    Base64.decode(base64.orEmpty(), Base64.DEFAULT)
                } catch (_: IllegalArgumentException) {
                    finishBlobFailed(id, BLOB_READ_ERROR_MESSAGE)
                    return@post
                }
                if (pending.buffer.size() + decoded.size > InlineDownloads.MAX_BYTES) {
                    finishBlobFailed(id, InlineDownloads.TOO_LARGE_MESSAGE)
                    return@post
                }
                pending.buffer.write(decoded)
            }
        }

        @JavascriptInterface
        fun onBlobDone(rid: String?) {
            mainHandler.post {
                val id = rid ?: return@post
                val pending = pendingBlobRequests.remove(id) ?: return@post
                pending.timeout?.let { mainHandler.removeCallbacks(it) }
                val mime = pending.mimeType?.takeIf { it.isNotBlank() } ?: pending.fallbackMimeType
                listener?.onBlobDownloadReady(
                    pending.tabId,
                    id,
                    mime,
                    pending.contentDisposition,
                    pending.buffer.toByteArray(),
                )
            }
        }

        @JavascriptInterface
        fun onBlobFailed(rid: String?, reason: String?) {
            mainHandler.post {
                val id = rid ?: return@post
                finishBlobFailed(id, mapBlobFailure(reason))
            }
        }
    }

    private fun mapBlobFailure(reason: String?): String = when (reason) {
        TOO_LARGE_TOKEN -> InlineDownloads.TOO_LARGE_MESSAGE
        BLOB_READ_ERROR_TOKEN, null, "" -> BLOB_READ_ERROR_MESSAGE
        else -> "读取 blob 内容失败：$reason"
    }

    private fun finishBlobFailed(requestId: String, message: String) {
        val pending = pendingBlobRequests.remove(requestId) ?: return
        pending.timeout?.let { mainHandler.removeCallbacks(it) }
        listener?.onBlobDownloadFailed(pending.tabId, requestId, message)
    }

    private fun cancelBlobRequestsForTab(tabId: String) {
        val ids = pendingBlobRequests.filterValues { it.tabId == tabId }.keys.toList()
        ids.forEach { id ->
            pendingBlobRequests.remove(id)?.timeout?.let { mainHandler.removeCallbacks(it) }
        }
    }

    private fun cancelAllBlobRequests() {
        pendingBlobRequests.values.forEach { pending ->
            pending.timeout?.let { mainHandler.removeCallbacks(it) }
        }
        pendingBlobRequests.clear()
    }

    override fun resolvePermissionRequest(tabId: String, requestId: String, allow: Boolean) {
        val pending = pendingPermissions[requestId] ?: return
        if (pending.tabId != tabId) return
        pendingPermissions.remove(requestId)
        runCatching { if (allow) pending.allow() else pending.deny() }
    }

    override fun resolveSslWarning(tabId: String, requestId: String, proceed: Boolean) {
        val pending = pendingSslWarnings[requestId] ?: return
        if (pending.tabId != tabId) return
        pendingSslWarnings.remove(requestId)
        if (proceed) {
            runCatching { pending.handler.proceed() }
        } else {
            runCatching { pending.handler.cancel() }
            listener?.onMainFrameError(tabId, pending.url, "SSL 证书错误：${pending.description}，已停止加载")
        }
    }

    override fun resolveExternalLink(tabId: String, requestId: String, proceed: Boolean) {
        val pending = pendingExternalLinks[requestId] ?: return
        if (pending.tabId != tabId) return
        pendingExternalLinks.remove(requestId)
        // 程序化 loadUrl 不会再触发 shouldOverrideUrlLoading，确认后直接加载即可
        if (proceed) loadUrl(tabId, pending.url)
    }

    private fun cancelSslWarningsForTab(tabId: String) {
        val ids = pendingSslWarnings.filterValues { it.tabId == tabId }.keys.toList()
        ids.forEach { id ->
            pendingSslWarnings.remove(id)?.let { pending -> runCatching { pending.handler.cancel() } }
        }
    }

    private fun cancelAllSslWarnings() {
        pendingSslWarnings.values.forEach { pending -> runCatching { pending.handler.cancel() } }
        pendingSslWarnings.clear()
    }

    private fun cancelExternalLinksForTab(tabId: String) {
        val ids = pendingExternalLinks.filterValues { it.tabId == tabId }.keys.toList()
        ids.forEach { id -> pendingExternalLinks.remove(id) }
    }

    private fun enqueuePermission(
        tabId: String,
        origin: String,
        types: List<PagePermissionType>,
        allow: () -> Unit,
        deny: () -> Unit,
    ) {
        val currentListener = listener
        if (currentListener == null) {
            runCatching { deny() }
            return
        }
        val requestId = "perm-${++permissionSeq}"
        pendingPermissions[requestId] = PendingPermission(tabId, allow, deny)
        currentListener.onPermissionRequested(
            tabId,
            PagePermissionRequest(id = requestId, tabId = tabId, origin = origin, types = types),
        )
    }

    private fun cancelPermissionsForTab(tabId: String) {
        val ids = pendingPermissions.filterValues { it.tabId == tabId }.keys.toList()
        ids.forEach { id ->
            pendingPermissions.remove(id)?.let { pending -> runCatching { pending.deny() } }
        }
        if (ids.isNotEmpty()) listener?.onPermissionRequestCancelled(tabId)
    }

    private fun cancelAllPermissions() {
        val pendings = pendingPermissions.values.toList()
        pendingPermissions.clear()
        pendings.forEach { pending -> runCatching { pending.deny() } }
    }

    override fun setFileChooser(chooser: BrowserFileChooser?) {
        if (fileChooser !== chooser) {
            // 选择器被替换/移除时，未完成的请求回传 null，避免网页 input 一直等待
            cancelPendingFileRequest()
        }
        fileChooser = chooser
    }

    private fun cancelPendingFileRequest() {
        val pending = pendingFileRequest ?: return
        pendingFileRequest = null
        runCatching { pending.callback.onReceiveValue(null) }
    }

    override fun resolveJsDialog(tabId: String, requestId: String, confirm: Boolean, input: String?) {
        val pending = pendingJsDialogs[requestId] ?: return
        if (pending.tabId != tabId) return
        pendingJsDialogs.remove(requestId)
        try {
            val result = pending.result
            if (confirm) {
                if (result is JsPromptResult) result.confirm(input.orEmpty()) else result.confirm()
            } else {
                result.cancel()
            }
        } catch (_: Throwable) {
            // 页面已销毁等情况忽略
        }
    }

    private fun cancelJsDialogs(tabId: String) {
        val ids = pendingJsDialogs.filterValues { it.tabId == tabId }.keys.toList()
        ids.forEach { id ->
            pendingJsDialogs.remove(id)?.let { pending ->
                runCatching { pending.result.cancel() }
            }
        }
    }

    private fun cancelAllJsDialogs() {
        val pendings = pendingJsDialogs.values.toList()
        pendingJsDialogs.clear()
        pendings.forEach { pending -> runCatching { pending.result.cancel() } }
    }

    override fun attachTo(tabId: String, container: ViewGroup) {
        val webView = webViews[tabId]
        if (webView == null) {
            container.removeAllViews()
            return
        }
        if (webView.parent === container) return
        (webView.parent as? ViewGroup)?.removeView(webView)
        container.removeAllViews()
        container.addView(
            webView,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    override fun detachFrom(container: ViewGroup) {
        container.removeAllViews()
    }

    override fun findAll(tabId: String, query: String) {
        val webView = webViews[tabId] ?: return
        if (query.isEmpty()) {
            webView.clearMatches()
            return
        }
        webView.findAllAsync(query)
    }

    override fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    override fun clearFind(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    override fun clearBrowsingData() {
        clearWebData()
    }

    override fun startIncognitoSession(candidateUrls: List<String>) {
        try {
            val cookies = CookieManager.getInstance()
            val entries = candidateUrls.mapNotNull { url ->
                val raw = runCatching { cookies.getCookie(url) }.getOrNull()
                if (raw.isNullOrBlank()) null else CookieSnapshotEntry(url, raw)
            }
            val encoded = CookieSnapshot.encode(entries)
            incognitoCookieSnapshot = encoded
            incognitoPrefs.edit()
                .putBoolean(KEY_INCOGNITO_ACTIVE, true)
                .putString(KEY_INCOGNITO_SNAPSHOT, encoded)
                .apply()
        } catch (_: Throwable) {
            // 快照失败也要继续清空，保证无痕会话不与普通会话混用数据
        }
        clearWebData()
    }

    override fun stopIncognitoSession() {
        val snapshot = incognitoCookieSnapshot ?: incognitoPrefs.getString(KEY_INCOGNITO_SNAPSHOT, null)
        incognitoCookieSnapshot = null
        incognitoPrefs.edit()
            .remove(KEY_INCOGNITO_ACTIVE)
            .remove(KEY_INCOGNITO_SNAPSHOT)
            .apply()
        clearWebDataThen { restoreCookies(CookieSnapshot.decode(snapshot)) }
    }

    override fun recoverIncognitoSessionIfNeeded() {
        if (!incognitoPrefs.getBoolean(KEY_INCOGNITO_ACTIVE, false)) return
        val snapshot = incognitoPrefs.getString(KEY_INCOGNITO_SNAPSHOT, null)
        incognitoCookieSnapshot = null
        incognitoPrefs.edit()
            .remove(KEY_INCOGNITO_ACTIVE)
            .remove(KEY_INCOGNITO_SNAPSHOT)
            .apply()
        clearWebDataThen { restoreCookies(CookieSnapshot.decode(snapshot)) }
    }

    /** 写回普通会话的 Cookie 快照：逐条按 `name=value` 写回（Path / Expires 等属性无法还原，尽力而为）。 */
    private fun restoreCookies(entries: List<CookieSnapshotEntry>) {
        if (entries.isEmpty()) return
        try {
            val cookies = CookieManager.getInstance()
            entries.forEach { entry ->
                CookieSnapshot.splitCookiePairs(entry.cookie).forEach { pair ->
                    runCatching { cookies.setCookie(entry.url, pair) }
                }
            }
            runCatching { cookies.flush() }
        } catch (_: Throwable) {
            // 恢复失败不崩溃，普通站点最多需要重新登录
        }
    }

    /** 清空缓存、Cookie 与网站本地存储；全部清理完成（Cookie 为异步操作）后调用 [onDone]。 */
    private fun clearWebDataThen(onDone: () -> Unit) {
        val once = AtomicBoolean(false)
        val finish = {
            if (once.compareAndSet(false, true)) onDone()
        }
        try {
            clearWebData(cookiesDone = finish)
        } catch (_: Throwable) {
            finish()
        }
    }

    private fun clearWebData(cookiesDone: (() -> Unit)? = null) {
        try {
            webViews.values.forEach { view ->
                runCatching {
                    view.clearCache(true)
                    view.clearHistory()
                    view.clearFormData()
                }
            }
            if (webViews.isEmpty()) {
                // 还没有打开过网页时也清理一次磁盘缓存
                val probe = runCatching { WebView(appContext) }.getOrNull()
                if (probe != null) {
                    try {
                        runCatching { probe.clearCache(true) }
                    } finally {
                        runCatching { probe.destroy() }
                    }
                }
            }
            val cookies = CookieManager.getInstance()
            if (cookiesDone == null) {
                cookies.removeAllCookies(null)
                cookies.flush()
            } else {
                val once = AtomicBoolean(false)
                val finish = {
                    if (once.compareAndSet(false, true)) cookiesDone()
                }
                try {
                    cookies.removeAllCookies { finish() }
                    cookies.flush()
                } catch (_: Throwable) {
                    finish()
                }
            }
            WebStorage.getInstance().deleteAllData()
        } catch (_: Throwable) {
            // 清理失败不崩溃，保持当前页面可用
            cookiesDone?.invoke()
        }
    }

    private fun obtainWebView(tabId: String): WebView? {
        webViews[tabId]?.let { return it }
        if (Looper.myLooper() != Looper.getMainLooper()) return null
        val webView = try {
            WebView(appContext)
        } catch (_: Throwable) {
            // 设备缺少可用的系统 WebView
            return null
        }
        configure(webView, tabId)
        webViews[tabId] = webView
        return webView
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    @Suppress("DEPRECATION")
    private fun configure(webView: WebView, tabId: String) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            // 允许页面用 target=_blank / window.open 请求新窗口，由 onCreateWindow 转成新标签页
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            setGeolocationEnabled(true)
            // 安全基线：HTTPS 页面一律禁止加载 http 明文子资源（混合内容）
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            textZoom = textZoomPercent
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                return handleNavigation(tabId, request.url?.toString().orEmpty())
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean =
                handleNavigation(tabId, url)

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (url.isNotBlank() && url != "about:blank") currentMainUrls[tabId] = url
                listener?.onPageStarted(tabId, url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url.isNotBlank() && url != "about:blank") currentMainUrls[tabId] = url
                listener?.onPageFinished(tabId, url, view.canGoBack(), view.canGoForward())
            }

            /** 子资源拦截：HTTPS 页面的 http 明文请求直接拦截；命中广告 / 跟踪黑名单的第三方请求返回空响应并计数。 */
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (request.isForMainFrame) return null
                val url = request.url?.toString().orEmpty()
                val pageUrl = currentMainUrls[tabId]
                if (pageUrl != null && pageUrl.startsWith("https://") && url.startsWith("http://")) {
                    val host = WebUrls.hostOf(url).orEmpty()
                    mainHandler.post { listener?.onMixedContentBlocked(tabId, url, host) }
                    return emptyResourceResponse()
                }
                val category = TrackingBlocker.shouldBlock(url, pageUrl, blockingEnabled, blockingAllowedSites)
                    ?: return null
                val host = WebUrls.hostOf(url).orEmpty()
                val pageHost = WebUrls.hostOf(pageUrl).orEmpty()
                mainHandler.post { listener?.onTrackerBlocked(tabId, url, host, pageHost, category) }
                return emptyResourceResponse()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                listener?.onMainFrameError(tabId, request.url?.toString().orEmpty(), mapError(error))
            }

            /** 证书错误交给上层展示明确警告；无监听者时直接取消，绝不自动继续。 */
            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                val currentListener = listener
                if (currentListener == null) {
                    handler.cancel()
                    return
                }
                val url = error.url ?: view.url.orEmpty()
                val problem = SslProblem.fromCode(error.primaryError)
                val requestId = "ssl-${++sslSeq}"
                pendingSslWarnings[requestId] = PendingSslWarning(tabId, url, problem.description, handler)
                currentListener.onSslWarningRequested(
                    tabId,
                    SslWarning(
                        id = requestId,
                        tabId = tabId,
                        url = url,
                        host = WebUrls.hostOf(url).orEmpty(),
                        problem = problem,
                    ),
                )
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                listener?.onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) listener?.onReceivedTitle(tabId, title)
            }

            override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
                enqueueJsDialog(tabId, JsDialogType.ALERT, message.orEmpty(), "", result)

            override fun onJsConfirm(view: WebView, url: String?, message: String?, result: JsResult): Boolean =
                enqueueJsDialog(tabId, JsDialogType.CONFIRM, message.orEmpty(), "", result)

            override fun onJsPrompt(
                view: WebView,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult,
            ): Boolean = enqueueJsDialog(tabId, JsDialogType.PROMPT, message.orEmpty(), defaultValue.orEmpty(), result)

            /** 暂存 WebView 的 JS 结果并通知上层弹窗；无监听者时直接取消，避免阻塞页面脚本。 */
            private fun enqueueJsDialog(
                tabId: String,
                type: JsDialogType,
                message: String,
                defaultValue: String,
                result: JsResult,
            ): Boolean {
                val currentListener = listener
                if (currentListener == null) {
                    runCatching { result.cancel() }
                    return true
                }
                val requestId = "js-${++jsDialogSeq}"
                pendingJsDialogs[requestId] = PendingJsDialog(tabId, result)
                currentListener.onJsDialogRequested(
                    tabId,
                    JsDialogRequest(
                        id = requestId,
                        tabId = tabId,
                        type = type,
                        message = message,
                        defaultValue = defaultValue,
                    ),
                )
                return true
            }

            override fun onShowFileChooser(
                view: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                val requestId = ++fileChooserSeq
                cancelPendingFileRequest()
                val chooser = fileChooser
                if (chooser == null) {
                    runCatching { filePathCallback.onReceiveValue(null) }
                    return true
                }
                pendingFileRequest = PendingFileRequest(requestId, filePathCallback)
                chooser.launch(fileChooserParams) { uris ->
                    val pending = pendingFileRequest
                    if (pending == null || pending.id != requestId) return@launch
                    pendingFileRequest = null
                    runCatching {
                        pending.callback.onReceiveValue(uris?.takeIf { it.isNotEmpty() }?.toTypedArray())
                    }
                }
                return true
            }

            /** 网页请求摄像头 / 麦克风等权限：受保护媒体直接允许，不支持的拒绝，其余弹窗询问用户。 */
            override fun onPermissionRequest(request: PermissionRequest) {
                val resources = request.resources?.toList().orEmpty()
                val allow: () -> Unit = { runCatching { request.grant(request.resources) } }
                val deny: () -> Unit = { runCatching { request.deny() } }
                when (val decision = PagePermissions.classify(resources)) {
                    is PagePermissionDecision.AutoAllow -> allow()
                    is PagePermissionDecision.AutoDeny -> deny()
                    is PagePermissionDecision.Prompt -> enqueuePermission(
                        tabId = tabId,
                        origin = PagePermissions.originLabel(request.origin?.toString().orEmpty()),
                        types = decision.types,
                        allow = allow,
                        deny = deny,
                    )
                }
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?,
            ) {
                if (origin.isNullOrBlank() || callback == null) return
                enqueuePermission(
                    tabId = tabId,
                    origin = PagePermissions.originLabel(origin),
                    types = listOf(PagePermissionType.LOCATION),
                    allow = {
                        runCatching { callback.invoke(origin, true, false) }
                        Unit
                    },
                    deny = {
                        runCatching { callback.invoke(origin, false, false) }
                        Unit
                    },
                )
            }

            override fun onGeolocationPermissionsHidePrompt() {
                cancelPermissionsForTab(tabId)
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message,
            ): Boolean {
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val probe = try {
                    WebView(view.context)
                } catch (_: Throwable) {
                    return false
                }
                val consumed = AtomicBoolean(false)
                fun deliver(rawUrl: String) {
                    val url = rawUrl.trim()
                    if (url.isEmpty() || !consumed.compareAndSet(false, true)) return
                    if (isAllowedNavigation(url)) {
                        listener?.onNewWindowRequested(tabId, url)
                    } else {
                        listener?.onBlockedScheme(tabId, url)
                    }
                    probe.post {
                        runCatching {
                            probe.stopLoading()
                            probe.webViewClient = WebViewClient()
                            probe.destroy()
                        }
                    }
                }
                probe.settings.javaScriptEnabled = true
                probe.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return true
                        deliver(request.url?.toString().orEmpty())
                        return true
                    }

                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(v: WebView, url: String): Boolean {
                        deliver(url)
                        return true
                    }

                    override fun onPageStarted(v: WebView, url: String, favicon: android.graphics.Bitmap?) {
                        // 兜底：部分场景下初始地址不经过 shouldOverrideUrlLoading
                        if (url.isNotBlank() && url != "about:blank") deliver(url)
                    }
                }
                transport.webView = probe
                resultMsg.sendToTarget()
                return true
            }
        }
        // 页面里的下载链接（含 download 属性 / Content-Disposition 附件）交给 ViewModel 入队系统 DownloadManager
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            listener?.onDownloadRequested(tabId, url, userAgent, contentDisposition, mimeType)
        }
        // 仅暴露只读分片回传桥给脚本，用于读取页面内 blob: 链接的字节内容
        webView.addJavascriptInterface(DownloadBridge(), JS_BRIDGE_NAME)
        // 页内查找：findAllAsync 完成或 findNext 切换后回调当前序号与匹配总数
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            listener?.onFindResult(tabId, activeMatchOrdinal, numberOfMatches)
        }
    }

    /** 返回 true 表示拦截该导航。 */
    private fun handleNavigation(tabId: String, url: String): Boolean {
        if (!isAllowedNavigation(url)) {
            listener?.onBlockedScheme(tabId, url)
            return true
        }
        val currentListener = listener
        if (externalLinkConfirmation && currentListener != null &&
            NavigationGuard.isExternalLink(currentMainUrls[tabId], url)
        ) {
            val requestId = "ext-${++externalLinkSeq}"
            pendingExternalLinks[requestId] = PendingExternalLink(tabId, url)
            currentListener.onExternalLinkRequested(
                tabId,
                ExternalLinkRequest(
                    id = requestId,
                    tabId = tabId,
                    url = url,
                    fromHost = WebUrls.hostOf(currentMainUrls[tabId]).orEmpty(),
                    toHost = WebUrls.hostOf(url).orEmpty(),
                ),
            )
            return true
        }
        return false
    }

    /** 拦截请求时返回的空响应（204 无内容）。 */
    private fun emptyResourceResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        204,
        "No Content",
        emptyMap(),
        ByteArrayInputStream(ByteArray(0)),
    )

    private fun isAllowedNavigation(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("about:") || lower.startsWith("data:") || lower.startsWith("blob:") ||
            lower.startsWith("file:///android_asset/")
    }

    private fun mapError(error: WebResourceError): String {
        val fallback = error.description?.toString()?.takeIf { it.isNotBlank() }
        return when (error.errorCode) {
            WebViewClient.ERROR_HOST_LOOKUP -> "无法解析服务器地址（域名不存在或网络不可用）"
            WebViewClient.ERROR_CONNECT -> "无法连接到服务器"
            WebViewClient.ERROR_TIMEOUT -> "连接超时"
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "SSL 握手失败"
            WebViewClient.ERROR_BAD_URL -> "网址格式不正确"
            WebViewClient.ERROR_UNSUPPORTED_SCHEME -> "不支持的链接协议"
            WebViewClient.ERROR_REDIRECT_LOOP -> "重定向次数过多"
            WebViewClient.ERROR_IO -> "网络读写错误"
            WebViewClient.ERROR_PROXY_AUTHENTICATION -> "代理认证失败"
            WebViewClient.ERROR_UNKNOWN -> fallback ?: "未知错误"
            else -> fallback ?: "加载失败"
        }
    }

    private companion object {
        const val KEY_INCOGNITO_ACTIVE = "incognito_active"
        const val KEY_INCOGNITO_SNAPSHOT = "normal_cookie_snapshot"
        const val JS_BRIDGE_NAME = "ZenKitDownloadBridge"
        const val TOO_LARGE_TOKEN = "TOO_LARGE"
        const val BLOB_READ_ERROR_TOKEN = "BLOB_READ_ERROR"
        const val BLOB_READ_ERROR_MESSAGE = "无法读取 blob 链接内容"
        const val BLOB_TIMEOUT_MESSAGE = "读取 blob 内容超时"
        const val BLOB_TIMEOUT_MS = 30_000L
    }
}
