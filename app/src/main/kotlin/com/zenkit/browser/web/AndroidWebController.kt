package com.zenkit.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 基于系统 WebView 的控制实现：每个标签页一个 WebView，惰性创建、按需挂载到 Compose 容器。
 *
 * `target=_blank` 与 `window.open` 通过 [WebChromeClient.onCreateWindow] 截获目标地址，
 * 交给上层在新标签页中打开，当前页面保持不变。
 */
class AndroidWebController(context: Context) : BrowserWebController {

    private val appContext = context.applicationContext
    private val webViews = LinkedHashMap<String, WebView>()
    private var textZoomPercent = 100

    override var listener: BrowserWebListener? = null

    override fun setTextZoom(percent: Int) {
        textZoomPercent = percent.coerceIn(50, 200)
        webViews.values.forEach { it.settings.textZoom = textZoomPercent }
    }

    override fun loadUrl(tabId: String, url: String): Boolean {
        val webView = obtainWebView(tabId) ?: return false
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
        webViews.keys.toList().forEach { destroyTab(it) }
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

    @SuppressLint("SetJavaScriptEnabled")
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
                listener?.onPageStarted(tabId, url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                listener?.onPageFinished(tabId, url, view.canGoBack(), view.canGoForward())
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                listener?.onMainFrameError(tabId, request.url?.toString().orEmpty(), mapError(error))
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                listener?.onMainFrameError(tabId, error.url ?: view.url.orEmpty(), "SSL 证书错误")
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                listener?.onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) listener?.onReceivedTitle(tabId, title)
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
    }

    /** 返回 true 表示拦截该导航。 */
    private fun handleNavigation(tabId: String, url: String): Boolean {
        if (isAllowedNavigation(url)) return false
        listener?.onBlockedScheme(tabId, url)
        return true
    }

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
}
