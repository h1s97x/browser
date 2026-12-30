package com.zenkit.browser.ui.screen

import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zenkit.browser.R
import com.zenkit.browser.domain.AddressResolver
import com.zenkit.browser.domain.AddressSuggestion
import com.zenkit.browser.domain.AddressSuggestions
import com.zenkit.browser.domain.RecentlyClosedTab
import com.zenkit.browser.domain.SuggestionSource
import com.zenkit.browser.session.BrowserError
import com.zenkit.browser.session.BrowserTab
import com.zenkit.browser.session.BrowserUiState
import com.zenkit.browser.session.BrowserViewModel
import com.zenkit.browser.session.JsDialogRequest
import com.zenkit.browser.session.JsDialogType
import com.zenkit.browser.ui.components.BackGlyph
import com.zenkit.browser.ui.components.BookmarkGlyph
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.CloseGlyph
import com.zenkit.browser.ui.components.ConfirmDialog
import com.zenkit.browser.ui.components.DownloadGlyph
import com.zenkit.browser.ui.components.ForwardGlyph
import com.zenkit.browser.ui.components.GlobeGlyph
import com.zenkit.browser.ui.components.HistoryGlyph
import com.zenkit.browser.ui.components.HomeGlyph
import com.zenkit.browser.ui.components.IncognitoGlyph
import com.zenkit.browser.ui.components.MenuGlyph
import com.zenkit.browser.ui.components.PlusGlyph
import com.zenkit.browser.ui.components.ReaderGlyph
import com.zenkit.browser.ui.components.RefreshGlyph
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SearchGlyph
import com.zenkit.browser.ui.components.SettingsGlyph
import com.zenkit.browser.ui.components.ShieldGlyph
import com.zenkit.browser.ui.components.StarGlyph
import com.zenkit.browser.ui.components.StopGlyph
import com.zenkit.browser.ui.components.TabsGlyph
import com.zenkit.browser.ui.components.WarningGlyph
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.components.rememberBrowserHaptics
import com.zenkit.browser.ui.components.rememberShimmerBrush
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserMenuShape
import com.zenkit.browser.ui.theme.BrowserPillShape
import com.zenkit.browser.ui.theme.BrowserRowShape
import com.zenkit.browser.ui.theme.BrowserSheetShape
import com.zenkit.browser.ui.theme.BrowserSmallShape
import com.zenkit.browser.web.BrowserWebController

/**
 * 浏览器主界面：地址栏 + 菜单、可选的网页进度与无痕横幅、
 * 主页 / WebView 内容区（含首次加载骨架）、底部工具栏，以及标签页底部弹层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainBrowserScreen(
    state: BrowserUiState,
    viewModel: BrowserViewModel,
    webController: BrowserWebController,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val focusManager = LocalFocusManager.current
    val tab = state.currentTab
    val loading = tab?.isLoading == true
    val rawProgress = ((tab?.progress ?: 0).coerceIn(0, 100)) / 100f
    val progressValue by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = BrowserMotion.FAST_MS),
        label = "pageProgress",
    )

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var tabsSheetOpen by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf(tab?.url.orEmpty()) }
    var addressFocused by remember { mutableStateOf(false) }

    // 地址栏未聚焦时始终跟随当前标签页 URL（导航完成、切换标签、返回主页）。
    LaunchedEffect(tab?.id, tab?.url, addressFocused) {
        if (!addressFocused) address = tab?.url.orEmpty()
    }

    val submitAddress = {
        val raw = address.trim()
        if (raw.isNotEmpty()) {
            val resolved = AddressResolver.resolveUrl(raw, state.settings.searchEngine)
            if (resolved != null) {
                address = resolved
                viewModel.navigateCurrentTab(resolved)
                focusManager.clearFocus()
            }
        }
    }

    // 地址栏聚焦且有输入时，从书签与历史中给出联想建议（网址 / 标题匹配，书签优先）。
    val suggestions = remember(address, addressFocused, state.bookmarks, state.history) {
        if (addressFocused) {
            AddressSuggestions.suggest(address, state.bookmarks, state.history)
        } else {
            emptyList()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            // ---------- 顶部：菜单 + 地址栏 ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    CircleIconButton(
                        label = stringResource(R.string.menu_desc),
                        onClick = { menuOpen = true },
                        icon = { MenuGlyph(Modifier.size(20.dp), tint = it) },
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = palette.card,
                        shape = BrowserMenuShape,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_bookmarks)) },
                            leadingIcon = {
                                BookmarkGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                menuOpen = false
                                onOpenBookmarks()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_history)) },
                            leadingIcon = {
                                HistoryGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                menuOpen = false
                                onOpenHistory()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_downloads)) },
                            leadingIcon = {
                                DownloadGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                menuOpen = false
                                onOpenDownloads()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_privacy)) },
                            leadingIcon = {
                                ShieldGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                menuOpen = false
                                onOpenPrivacy()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_reader)) },
                            leadingIcon = {
                                ReaderGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            enabled = tab != null && !tab.isHome && tab.error == null,
                            onClick = {
                                menuOpen = false
                                focusManager.clearFocus()
                                viewModel.enterReaderMode()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_add_shortcut)) },
                            leadingIcon = {
                                HomeGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            enabled = tab != null && !tab.isHome && tab.error == null && tab.url.isNotBlank(),
                            onClick = {
                                menuOpen = false
                                focusManager.clearFocus()
                                viewModel.addCurrentPageToShortcut()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_find_in_page)) },
                            leadingIcon = {
                                SearchGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            enabled = tab != null && !tab.isHome,
                            onClick = {
                                menuOpen = false
                                focusManager.clearFocus()
                                viewModel.openFind()
                            },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = palette.divider,
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (state.incognito) R.string.menu_incognito_off else R.string.menu_incognito_on,
                                    ),
                                )
                            },
                            leadingIcon = {
                                IncognitoGlyph(Modifier.size(18.dp), tint = palette.incognitoContent)
                            },
                            onClick = {
                                menuOpen = false
                                viewModel.toggleIncognito()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_settings)) },
                            leadingIcon = {
                                SettingsGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                menuOpen = false
                                onOpenSettings()
                            },
                        )
                    }
                }
                Spacer(Modifier.size(10.dp))
                AddressBar(
                    value = address,
                    onValueChange = { address = it },
                    focused = addressFocused,
                    onFocusChanged = { addressFocused = it },
                    onSubmit = submitAddress,
                    onStop = { viewModel.stopLoading() },
                    onReload = { viewModel.reload() },
                    isLoading = loading,
                    canReload = tab != null && !tab.isHome,
                    modifier = Modifier.weight(1f),
                )
            }

            // ---------- 加载进度 ----------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            ) {
                LoadingProgressBar(visible = loading, progress = progressValue)
            }

            // ---------- 无痕横幅 ----------
            AnimatedVisibility(
                visible = state.incognito,
                enter = fadeIn() + expandVertically(animationSpec = BrowserMotion.spatialSpring()),
                exit = fadeOut() + shrinkVertically(animationSpec = BrowserMotion.spatialSpring()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        .clip(BrowserPillShape)
                        .background(palette.incognitoContainer)
                        .border(1.dp, palette.hairline, BrowserPillShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IncognitoGlyph(Modifier.size(16.dp), tint = palette.incognitoContent)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.incognito_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.incognitoContent,
                    )
                }
            }

            // ---------- 页内查找栏 ----------
            AnimatedVisibility(
                visible = state.findInPage.visible && tab != null && !tab.isHome,
                enter = fadeIn() + expandVertically(animationSpec = BrowserMotion.spatialSpring()),
                exit = fadeOut() + shrinkVertically(animationSpec = BrowserMotion.spatialSpring()),
            ) {
                FindInPageBar(
                    query = state.findInPage.query,
                    matches = state.findInPage.matches,
                    activeMatch = state.findInPage.activeMatch,
                    onQueryChange = { viewModel.updateFindQuery(it) },
                    onNext = { viewModel.findNext(true) },
                    onPrevious = { viewModel.findNext(false) },
                    onClose = {
                        focusManager.clearFocus()
                        viewModel.closeFind()
                    },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp),
                )
            }

            // ---------- 内容区：主页或 WebView ----------
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                val current = tab
                if (current != null) {
                    if (current.isHome) {
                        HomeContent(
                            shortcuts = state.shortcuts,
                            onOpenUrl = { url ->
                                focusManager.clearFocus()
                                viewModel.navigateCurrentTab(url)
                            },
                            onAddShortcut = { title, url -> viewModel.addShortcut(title, url) },
                            onUpdateShortcut = { id, title, url -> viewModel.updateShortcut(id, title, url) },
                            onRemoveShortcut = { id -> viewModel.removeShortcut(id) },
                            onResetShortcuts = { viewModel.resetShortcuts() },
                            onMoveShortcut = { from, to -> viewModel.moveShortcut(from, to) },
                        )
                    } else {
                        val reader = state.reader?.takeIf { it.tabId == current.id }
                        if (reader != null) {
                            ReaderOverlay(
                                reader = reader,
                                darkTheme = palette.isDark,
                                onExit = { viewModel.exitReaderMode() },
                                onAdjustFont = { viewModel.adjustReaderFont(it) },
                                onSetBackground = { viewModel.setReaderBackground(it) },
                                onSetLineSpacing = { viewModel.setReaderLineSpacing(it) },
                            )
                        } else {
                            androidx.compose.runtime.key(current.id) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { context -> FrameLayout(context) },
                                    update = { container -> webController.attachTo(current.id, container) },
                                )
                            }
                            // 首次加载 / 新导航尚未出内容时的骨架占位，进度超过阈值后淡出露出网页
                            PageLoadingOverlay(visible = current.isLoading && current.progress < 30)
                            val error = current.error
                            if (error != null) {
                                ErrorOverlay(
                                    error = error,
                                    onRetry = { viewModel.reload() },
                                    onGoHome = { viewModel.goHome() },
                                )
                            }
                            // 混合内容提示：HTTPS 页面拦截了 http 明文子资源时给出轻量横幅
                            MixedContentBanner(
                                visible = current.mixedContentBlocked > 0 && error == null,
                                count = current.mixedContentBlocked,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }
                    }
                }
                // 地址栏联想下拉：覆盖在内容区顶部，点击即导航并收起键盘
                if (addressFocused && suggestions.isNotEmpty()) {
                    AddressSuggestionPanel(
                        suggestions = suggestions,
                        onPick = { suggestion ->
                            address = suggestion.url
                            viewModel.navigateCurrentTab(suggestion.url)
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }

            // ---------- 底部工具栏 ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(BrowserCardShape)
                    .background(palette.navContainer)
                    .border(1.dp, palette.navBorder, BrowserCardShape)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolbarItem(
                    label = stringResource(R.string.nav_back),
                    enabled = tab?.canGoBack == true,
                    onClick = { viewModel.goBack() },
                ) { tint -> BackGlyph(Modifier.size(20.dp), tint = tint) }
                ToolbarItem(
                    label = stringResource(R.string.nav_forward),
                    enabled = tab?.canGoForward == true,
                    onClick = { viewModel.goForward() },
                ) { tint -> ForwardGlyph(Modifier.size(20.dp), tint = tint) }
                ToolbarItem(
                    label = stringResource(R.string.nav_home),
                    enabled = tab != null && !tab.isHome,
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.goHome()
                    },
                ) { tint -> HomeGlyph(Modifier.size(20.dp), tint = tint) }
                val bookmarked = state.isCurrentBookmarked
                ToolbarItem(
                    label = stringResource(
                        if (bookmarked) R.string.bookmark_remove else R.string.bookmark_add,
                    ),
                    enabled = tab != null && !tab.isHome,
                    onClick = { viewModel.toggleBookmark() },
                ) { tint ->
                    StarGlyph(
                        filled = bookmarked,
                        modifier = Modifier.size(20.dp),
                        tint = if (bookmarked) MaterialTheme.colorScheme.primary else tint,
                    )
                }
                ToolbarItem(
                    label = stringResource(R.string.tabs_with_count, state.tabs.size),
                    onClick = { tabsSheetOpen = true },
                ) { tint -> TabsGlyph(Modifier.size(20.dp), tint = tint) }
            }
        }
    }

    // ---------- 标签页底部弹层 ----------
    if (tabsSheetOpen) {
        val sheetHaptics = rememberBrowserHaptics()
        ModalBottomSheet(
            onDismissRequest = { tabsSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.card,
            shape = BrowserSheetShape,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 12.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(BrowserPillShape)
                        .background(palette.innerTile),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tabs_title, state.tabs.size),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            sheetHaptics(BrowserHaptic.CLICK)
                            focusManager.clearFocus()
                            viewModel.newTab()
                            tabsSheetOpen = false
                        },
                        shape = BrowserPillShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        PlusGlyph(Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.tabs_new),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.tabs, key = { _, it -> it.id }) { index, item ->
                        Reveal(delayMs = BrowserMotion.staggerDelayMs(index)) {
                            TabRowItem(
                                tab = item,
                                selected = item.id == state.currentTabId,
                                onSelect = {
                                    focusManager.clearFocus()
                                    viewModel.switchTab(item.id)
                                    tabsSheetOpen = false
                                },
                                onClose = { viewModel.closeTab(item.id) },
                            )
                        }
                    }
                    if (state.recentlyClosed.isNotEmpty()) {
                        item(key = "recently-closed-header") {
                            Text(
                                text = stringResource(R.string.tabs_recently_closed, state.recentlyClosed.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.mutedText,
                                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(state.recentlyClosed, key = { "closed-${it.id}" }) { item ->
                            ClosedTabRow(
                                tab = item,
                                onRestore = {
                                    sheetHaptics(BrowserHaptic.CLICK)
                                    focusManager.clearFocus()
                                    if (viewModel.restoreClosedTab(item.id)) {
                                        tabsSheetOpen = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------- 网页 JS 弹窗（alert / confirm / prompt） ----------
    state.jsDialog?.let { dialog ->
        JsDialogOverlay(
            dialog = dialog,
            onConfirm = { input -> viewModel.respondJsDialog(confirm = true, input = input) },
            onDismiss = { viewModel.respondJsDialog(confirm = false) },
        )
    }

    // ---------- 证书安全警告：未确认前加载保持挂起 ----------
    state.sslWarning?.let { warning ->
        ConfirmDialog(
            title = stringResource(R.string.ssl_warning_title),
            text = stringResource(
                R.string.ssl_warning_text,
                warning.host.ifBlank { warning.url },
                warning.problem.description,
            ),
            confirmLabel = stringResource(R.string.ssl_warning_proceed),
            onConfirm = { viewModel.respondSslWarning(proceed = true) },
            onDismiss = { viewModel.respondSslWarning(proceed = false) },
        )
    }

    // ---------- 跨站外链跳转确认 ----------
    state.externalLink?.let { request ->
        ConfirmDialog(
            title = stringResource(R.string.external_link_title),
            text = stringResource(R.string.external_link_text, request.fromHost, request.toHost),
            confirmLabel = stringResource(R.string.external_link_proceed),
            onConfirm = { viewModel.respondExternalLink(proceed = true) },
            onDismiss = { viewModel.respondExternalLink(proceed = false) },
            destructive = false,
        )
    }

    // ---------- 下载确认 ----------
    state.downloadPrompt?.let { prompt ->
        val text = if (prompt.host.isNotBlank()) {
            stringResource(R.string.download_confirm_text, prompt.fileName) + "\n" +
                stringResource(R.string.download_confirm_from, prompt.host)
        } else {
            stringResource(R.string.download_confirm_text, prompt.fileName)
        }
        ConfirmDialog(
            title = stringResource(R.string.download_confirm_title),
            text = text,
            confirmLabel = stringResource(R.string.download_confirm_proceed),
            onConfirm = { viewModel.respondDownloadPrompt(proceed = true) },
            onDismiss = { viewModel.respondDownloadPrompt(proceed = false) },
            destructive = false,
        )
    }
}

/** 应用内网页弹窗：alert 只有确定；confirm 询问是否确认；prompt 附带单行输入框。 */
@Composable
private fun JsDialogOverlay(
    dialog: JsDialogRequest,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptics = rememberBrowserHaptics()
    var input by remember(dialog.id) { mutableStateOf(dialog.defaultValue) }
    val titleRes = when (dialog.type) {
        JsDialogType.ALERT -> R.string.js_alert_title
        JsDialogType.CONFIRM -> R.string.js_confirm_title
        JsDialogType.PROMPT -> R.string.js_prompt_title
    }
    AlertDialog(
        onDismissRequest = {
            haptics(BrowserHaptic.REJECT)
            onDismiss()
        },
        containerColor = palette.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column {
                if (dialog.message.isNotBlank()) {
                    Text(
                        text = dialog.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                    )
                }
                if (dialog.type == JsDialogType.PROMPT) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        shape = BrowserSmallShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics(BrowserHaptic.CONFIRM)
                    onConfirm(if (dialog.type == JsDialogType.PROMPT) input else null)
                },
                shape = BrowserPillShape,
            ) {
                Text(text = stringResource(R.string.action_ok))
            }
        },
        dismissButton = if (dialog.type == JsDialogType.ALERT) {
            null
        } else {
            {
                TextButton(
                    onClick = {
                        haptics(BrowserHaptic.REJECT)
                        onDismiss()
                    },
                    shape = BrowserPillShape,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.mutedText),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

/** 页内查找栏：关键词输入、匹配计数（当前/总数）与上一个 / 下一个 / 关闭按钮。 */
@Composable
private fun FindInPageBar(
    query: String,
    matches: Int,
    activeMatch: Int,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrowserPillShape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserPillShape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(Modifier.size(16.dp), tint = palette.mutedText)
        Spacer(Modifier.size(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.find_in_page_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = if (matches > 0) {
                    stringResource(R.string.find_in_page_count, activeMatch, matches)
                } else {
                    stringResource(R.string.find_in_page_no_match)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (matches > 0) palette.mutedText else palette.danger,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        CircleIconButton(
            label = stringResource(R.string.find_in_page_previous),
            onClick = onPrevious,
            enabled = matches > 0,
            size = 34.dp,
            containerColor = Color.Transparent,
            contentColor = palette.mutedText,
            bordered = false,
            icon = { BackGlyph(Modifier.size(16.dp).rotate(90f), tint = it) },
        )
        CircleIconButton(
            label = stringResource(R.string.find_in_page_next),
            onClick = onNext,
            enabled = matches > 0,
            size = 34.dp,
            containerColor = Color.Transparent,
            contentColor = palette.mutedText,
            bordered = false,
            icon = { ForwardGlyph(Modifier.size(16.dp).rotate(90f), tint = it) },
        )
        CircleIconButton(
            label = stringResource(R.string.find_in_page_close),
            onClick = onClose,
            size = 34.dp,
            containerColor = Color.Transparent,
            contentColor = palette.mutedText,
            bordered = false,
            icon = { CloseGlyph(Modifier.size(14.dp), tint = it) },
        )
    }
}

/** 顶部 2dp 网页加载进度条，按当前进度平滑推进，加载结束时淡出。 */
@Composable
private fun LoadingProgressBar(visible: Boolean, progress: Float) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(BrowserMotion.FAST_MS)),
        exit = fadeOut(tween(BrowserMotion.MEDIUM_MS)),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.Transparent,
        )
    }
}

/** 网页首次加载骨架层：进度超过阈值后淡出露出 WebView。 */
@Composable
private fun PageLoadingOverlay(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(BrowserMotion.MEDIUM_MS)),
        exit = fadeOut(tween(BrowserMotion.MEDIUM_MS)),
    ) {
        LoadingPlaceholder(modifier = Modifier.fillMaxSize())
    }
}

/** 混合内容轻量横幅：HTTPS 页面拦截了 http 明文子资源时提示数量。 */
@Composable
private fun MixedContentBanner(visible: Boolean, count: Int, modifier: Modifier = Modifier) {
    val palette = BrowserDesign.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(BrowserPillShape)
                .background(palette.dangerSoft)
                .border(1.dp, palette.hairline, BrowserPillShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WarningGlyph(Modifier.size(14.dp), tint = palette.danger)
            Spacer(Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.mixed_content_banner, count),
                style = MaterialTheme.typography.labelMedium,
                color = palette.danger,
            )
        }
    }
}

/** 网页加载骨架：卡片轮廓 + 标题 / 段落流光条 + 加载指示。 */
@Composable
private fun LoadingPlaceholder(modifier: Modifier = Modifier) {
    val palette = BrowserDesign.palette
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BrowserCardShape)
                .background(palette.card)
                .border(1.dp, palette.cardBorder, BrowserCardShape)
                .padding(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(20.dp)
                    .background(brush, RoundedCornerShape(7.dp)),
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(12.dp)
                    .background(brush, RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.height(20.dp))
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index == 2) 0.68f else 1f)
                        .height(11.dp)
                        .background(brush, RoundedCornerShape(5.dp)),
                )
                if (index < 2) Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.page_loading),
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText,
            )
        }
    }
}

@Composable
private fun AddressSuggestionPanel(
    suggestions: List<AddressSuggestion>,
    onPick: (AddressSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .clip(BrowserMenuShape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserMenuShape)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
    ) {
        suggestions.forEach { suggestion ->
            AddressSuggestionRow(suggestion = suggestion, onPick = onPick)
        }
    }
}

@Composable
private fun AddressSuggestionRow(
    suggestion: AddressSuggestion,
    onPick: (AddressSuggestion) -> Unit,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    val isBookmark = suggestion.source == SuggestionSource.BOOKMARK
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickableWithFeedback(
                interactionSource = interaction,
                role = Role.Button,
                onClick = { onPick(suggestion) },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isBookmark) {
            StarGlyph(
                filled = true,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            HistoryGlyph(Modifier.size(16.dp), tint = palette.mutedText)
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = suggestion.url,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AddressBar(
    value: String,
    onValueChange: (String) -> Unit,
    focused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onStop: () -> Unit,
    onReload: () -> Unit,
    isLoading: Boolean,
    canReload: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else palette.cardBorder,
        label = "addressBorder",
    )
    val container by animateColorAsState(
        targetValue = palette.addressField,
        label = "addressContainer",
    )
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(BrowserPillShape)
            .background(container)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = BrowserPillShape,
            )
            .padding(start = 14.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(
            modifier = Modifier.size(17.dp),
            tint = if (focused) MaterialTheme.colorScheme.primary else palette.mutedText,
        )
        Spacer(Modifier.size(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.address_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .onFocusChanged { onFocusChanged(it.isFocused) },
            )
        }
        when {
            isLoading -> CircleIconButton(
                label = stringResource(R.string.address_stop_desc),
                onClick = onStop,
                size = 36.dp,
                containerColor = Color.Transparent,
                contentColor = palette.mutedText,
                bordered = false,
                icon = { StopGlyph(Modifier.size(16.dp), tint = it) },
            )

            focused && value.isNotEmpty() -> CircleIconButton(
                label = stringResource(R.string.clear_address_desc),
                onClick = { onValueChange("") },
                size = 36.dp,
                containerColor = Color.Transparent,
                contentColor = palette.mutedText,
                bordered = false,
                icon = { CloseGlyph(Modifier.size(14.dp), tint = it) },
            )

            canReload -> CircleIconButton(
                label = stringResource(R.string.action_refresh),
                onClick = onReload,
                size = 36.dp,
                containerColor = Color.Transparent,
                contentColor = palette.mutedText,
                bordered = false,
                icon = { RefreshGlyph(Modifier.size(16.dp), tint = it) },
            )
        }
    }
}

@Composable
private fun RowScope.ToolbarItem(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val palette = BrowserDesign.palette
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        palette.mutedText.copy(alpha = 0.42f)
    }
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(BrowserSmallShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                enabled = enabled,
                pressedScale = 0.9f,
                haptic = BrowserHaptic.TICK,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(contentColor)
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TabRowItem(
    tab: BrowserTab,
    selected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else palette.innerTile,
        label = "tabRowContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        } else {
            palette.hairline
        },
        label = "tabRowBorder",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserRowShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.98f,
                haptic = BrowserHaptic.TICK,
                role = Role.Tab,
                onClickLabel = tab.displayTitle,
                onClick = onSelect,
            )
            .background(container)
            .border(1.dp, borderColor, BrowserRowShape)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else palette.card,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val iconTint = if (selected) MaterialTheme.colorScheme.onPrimary else palette.mutedText
            if (tab.isHome) {
                HomeGlyph(Modifier.size(16.dp), tint = iconTint)
            } else {
                GlobeGlyph(Modifier.size(16.dp), tint = iconTint)
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!tab.isHome) {
                Text(
                    text = tab.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        CircleIconButton(
            label = stringResource(R.string.tabs_close_desc),
            onClick = onClose,
            size = 34.dp,
            containerColor = Color.Transparent,
            contentColor = palette.mutedText,
            bordered = false,
            icon = { CloseGlyph(Modifier.size(14.dp), tint = it) },
        )
    }
}

/** 最近关闭的标签页行：点击整行或右侧「恢复」会在新标签页重新打开该网页。 */
@Composable
private fun ClosedTabRow(
    tab: RecentlyClosedTab,
    onRestore: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserRowShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.98f,
                haptic = BrowserHaptic.TICK,
                role = Role.Button,
                onClickLabel = stringResource(R.string.tabs_restore_desc),
                onClick = onRestore,
            )
            .background(palette.innerTile)
            .border(1.dp, palette.hairline, BrowserRowShape)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.card),
            contentAlignment = Alignment.Center,
        ) {
            HistoryGlyph(Modifier.size(16.dp), tint = palette.mutedText)
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tab.url,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.tabs_restore),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptics = rememberBrowserHaptics()
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(error.description, error.url) {
        entrance.snapTo(0f)
        entrance.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)),
            )
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    alpha = entrance.value
                    val scale = 0.84f + 0.16f * entrance.value
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.dangerSoft, palette.danger.copy(alpha = 0.16f))))
                .border(1.dp, palette.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            WarningGlyph(Modifier.size(34.dp), tint = palette.danger)
        }
        Spacer(Modifier.height(18.dp))
        Reveal(delayMs = 60) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.error_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = error.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            haptics(BrowserHaptic.CLICK)
                            onGoHome()
                        },
                        shape = BrowserPillShape,
                    ) {
                        Text(text = stringResource(R.string.error_go_home))
                    }
                    Button(
                        onClick = {
                            haptics(BrowserHaptic.CLICK)
                            onRetry()
                        },
                        shape = BrowserPillShape,
                    ) {
                        Text(text = stringResource(R.string.error_retry))
                    }
                }
            }
        }
    }
}
