package com.zenkit.browser.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.browser.BuildConfig
import com.zenkit.browser.domain.ThemeMode
import com.zenkit.browser.session.BrowserViewModel
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.screen.BookmarksScreen
import com.zenkit.browser.ui.screen.DownloadsScreen
import com.zenkit.browser.ui.screen.HistoryScreen
import com.zenkit.browser.ui.screen.MainBrowserScreen
import com.zenkit.browser.ui.screen.PrivacyScreen
import com.zenkit.browser.ui.screen.SettingsScreen
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserTheme
import com.zenkit.browser.web.BrowserWebController
import kotlinx.coroutines.launch

/** 应用内页面路由：主浏览器界面 + 管理 / 设置子页。 */
enum class BrowserRoute { MAIN, BOOKMARKS, HISTORY, DOWNLOADS, PRIVACY, SETTINGS }

/**
 * 浏览器根界面：主题解析、页面切换动效、全局 Snackbar 提示与系统返回键处理。
 */
@Composable
fun BrowserApp(
    viewModel: BrowserViewModel,
    webController: BrowserWebController,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var route by rememberSaveable { mutableStateOf(BrowserRoute.MAIN) }

    // 网页 <input type="file"> 统一走系统文件选择器（SAF），无需存储权限
    BindWebFileChooser(webController)
    // 网页权限请求（摄像头 / 麦克风 / 定位等）弹窗由用户选择，再按需向系统申请运行时权限
    BindWebPermissionPrompt(
        request = state.permissionRequest,
        onRespond = { allow, systemDenied -> viewModel.respondPermission(allow, systemDenied) },
    )

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (state.settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // 状态栏 / 导航栏图标随深浅主题切换。
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    // 系统返回键：子页 → 主界面；阅读模式 → 原网页；网页可后退 → 后退；否则回到主页。
    val currentTab = state.currentTab
    BackHandler(
        enabled = route != BrowserRoute.MAIN ||
            state.reader != null ||
            (currentTab != null && (currentTab.canGoBack || !currentTab.isHome)),
    ) {
        when {
            route != BrowserRoute.MAIN -> route = BrowserRoute.MAIN
            state.reader != null -> viewModel.exitReaderMode()
            currentTab?.canGoBack == true -> viewModel.goBack()
            else -> viewModel.goHome()
        }
    }

    BrowserTheme(darkTheme = darkTheme) {
        val palette = BrowserDesign.palette
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = route,
                transitionSpec = {
                    val enterSpec = tween<Float>(BrowserMotion.MEDIUM_MS, easing = FastOutSlowInEasing)
                    val slideInSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        BrowserMotion.MEDIUM_MS,
                        easing = FastOutSlowInEasing,
                    )
                    val slideOutSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        BrowserMotion.MEDIUM_MS,
                        easing = FastOutSlowInEasing,
                    )
                    if (targetState != BrowserRoute.MAIN) {
                        // 子页自右推入，主界面轻微左移淡出
                        (slideInHorizontally(slideInSpec) { it / 4 } + fadeIn(enterSpec)) togetherWith
                            (
                                slideOutHorizontally(slideOutSpec) { -it / 12 } +
                                    fadeOut(tween(BrowserMotion.FAST_MS))
                                )
                    } else {
                        // 返回主界面：子页向右滑出，主界面自左淡入
                        (slideInHorizontally(slideInSpec) { -it / 12 } + fadeIn(enterSpec)) togetherWith
                            (
                                slideOutHorizontally(slideOutSpec) { it / 4 } +
                                    fadeOut(tween(BrowserMotion.FAST_MS))
                                )
                    }
                },
                label = "browserRoute",
            ) { target ->
                when (target) {
                    BrowserRoute.MAIN -> MainBrowserScreen(
                        state = state,
                        viewModel = viewModel,
                        webController = webController,
                        onOpenBookmarks = { route = BrowserRoute.BOOKMARKS },
                        onOpenHistory = { route = BrowserRoute.HISTORY },
                        onOpenDownloads = { route = BrowserRoute.DOWNLOADS },
                        onOpenPrivacy = { route = BrowserRoute.PRIVACY },
                        onOpenSettings = { route = BrowserRoute.SETTINGS },
                    )

                    BrowserRoute.BOOKMARKS -> BookmarksScreen(
                        bookmarks = state.bookmarks,
                        loading = !state.loaded,
                        onOpen = { url ->
                            route = BrowserRoute.MAIN
                            viewModel.navigateCurrentTab(url)
                        },
                        onAdd = { title, url -> viewModel.addBookmark(title, url) },
                        onUpdate = { id, title, url -> viewModel.updateBookmark(id, title, url) },
                        onRemove = { id -> viewModel.removeBookmark(id) },
                        onBack = { route = BrowserRoute.MAIN },
                        onExportRequest = { viewModel.exportBookmarksHtml() },
                        onExportFinished = { success, count -> viewModel.onBookmarksExported(success, count) },
                        onImportText = { html -> viewModel.importBookmarksHtml(html) },
                        onImportFailed = { viewModel.onBookmarkImportFailed() },
                    )

                    BrowserRoute.HISTORY -> HistoryScreen(
                        history = state.history,
                        loading = !state.loaded,
                        onOpen = { url ->
                            route = BrowserRoute.MAIN
                            viewModel.navigateCurrentTab(url)
                        },
                        onRemove = { id -> viewModel.removeHistory(id) },
                        onClear = { viewModel.clearHistory() },
                        onBack = { route = BrowserRoute.MAIN },
                    )

                    BrowserRoute.DOWNLOADS -> DownloadsScreen(
                        downloads = state.downloads,
                        loading = !state.downloadsLoaded,
                        onRefresh = { viewModel.refreshDownloads() },
                        onOpen = { id -> viewModel.openDownload(id) },
                        onRemove = { id -> viewModel.removeDownload(id) },
                        onBack = { route = BrowserRoute.MAIN },
                    )

                    BrowserRoute.PRIVACY -> PrivacyScreen(
                        settings = state.settings,
                        currentTab = state.currentTab,
                        privacy = state.privacy,
                        onBack = { route = BrowserRoute.MAIN },
                        onSetBlockingEnabled = { enabled -> viewModel.setBlockingEnabled(enabled) },
                        onToggleSite = { host -> viewModel.toggleSiteBlocking(host) },
                        onClearTotal = { viewModel.clearPrivacyStats() },
                    )

                    BrowserRoute.SETTINGS -> SettingsScreen(
                        settings = state.settings,
                        incognito = state.incognito,
                        versionName = BuildConfig.VERSION_NAME,
                        onBack = { route = BrowserRoute.MAIN },
                        onSetHomepage = { value -> viewModel.setHomepage(value) },
                        onSetSearchEngine = { engine -> viewModel.setSearchEngine(engine) },
                        onSetFontSize = { size -> viewModel.setFontSize(size) },
                        onSetThemeMode = { mode -> viewModel.setThemeMode(mode) },
                        onSetIncognito = { enabled -> viewModel.setIncognito(enabled) },
                        onSetBlockingEnabled = { enabled -> viewModel.setBlockingEnabled(enabled) },
                        onSetHttpsPolicy = { policy -> viewModel.setHttpsPolicy(policy) },
                        onSetConfirmExternalLinks = { enabled -> viewModel.setConfirmExternalLinks(enabled) },
                        onSetConfirmDownloads = { enabled -> viewModel.setConfirmDownloads(enabled) },
                        onClearBrowsingData = { viewModel.clearBrowsingData() },
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (route == BrowserRoute.MAIN) 82.dp else 12.dp,
                    ),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = if (palette.isDark) {
                        palette.innerTile
                    } else {
                        MaterialTheme.colorScheme.inverseSurface
                    },
                    contentColor = if (palette.isDark) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.inverseOnSurface
                    },
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
