package com.zenkit.browser.web

import android.view.ViewGroup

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

    /** 销毁标签页的 WebView（停止加载、清空回退栈）。 */
    fun destroyTab(tabId: String)
    fun destroyAll()

    /** 将标签页 WebView 挂载到 Compose 容器（用于显示当前标签页）。 */
    fun attachTo(tabId: String, container: ViewGroup)

    /** 将容器内 WebView 摘除但保留页面状态（返回内置主页时使用）。 */
    fun detachFrom(container: ViewGroup)
}
