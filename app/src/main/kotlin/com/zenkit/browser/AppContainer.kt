package com.zenkit.browser

import android.content.Context
import com.zenkit.browser.data.BrowserStore
import com.zenkit.browser.data.DataStoreBrowserStore
import com.zenkit.browser.data.Downloader
import com.zenkit.browser.data.SystemDownloader
import com.zenkit.browser.web.AndroidWebController
import com.zenkit.browser.web.BrowserWebController

/** 手动依赖容器：应用级单例，与 flashlight 等 ZenKit 应用保持一致的组装方式。 */
class AppContainer(appContext: Context) {
    private val context: Context = appContext.applicationContext

    val browserStore: BrowserStore by lazy { DataStoreBrowserStore(context) }

    val webController: BrowserWebController by lazy { AndroidWebController(context) }

    val downloader: Downloader by lazy { SystemDownloader(context) }
}
