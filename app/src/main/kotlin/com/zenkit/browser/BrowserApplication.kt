package com.zenkit.browser

import android.app.Application

class BrowserApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
