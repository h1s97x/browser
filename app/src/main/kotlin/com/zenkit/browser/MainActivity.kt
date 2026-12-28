package com.zenkit.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zenkit.browser.session.BrowserViewModel
import com.zenkit.browser.ui.BrowserApp

class MainActivity : ComponentActivity() {
    private val container get() = (application as BrowserApplication).container

    private val viewModel: BrowserViewModel by viewModels {
        BrowserViewModel.factory(container.browserStore, container.webController, container.downloader)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BrowserApp(viewModel = viewModel, webController = container.webController)
        }
    }
}
