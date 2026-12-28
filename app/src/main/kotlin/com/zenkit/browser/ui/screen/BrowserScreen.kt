package com.zenkit.browser.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.FrameLayout
import com.zenkit.browser.R
import com.zenkit.browser.domain.AddressResolver
import com.zenkit.browser.session.BrowserError
import com.zenkit.browser.session.BrowserTab
import com.zenkit.browser.session.BrowserUiState
import com.zenkit.browser.session.BrowserViewModel
import com.zenkit.browser.ui.components.BackGlyph
import com.zenkit.browser.ui.components.BookmarkGlyph
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.CloseGlyph
import com.zenkit.browser.ui.components.DownloadGlyph
import com.zenkit.browser.ui.components.ForwardGlyph
import com.zenkit.browser.ui.components.GlobeGlyph
import com.zenkit.browser.ui.components.HistoryGlyph
import com.zenkit.browser.ui.components.HomeGlyph
import com.zenkit.browser.ui.components.IncognitoGlyph
import com.zenkit.browser.ui.components.MenuGlyph
import com.zenkit.browser.ui.components.PlusGlyph
import com.zenkit.browser.ui.components.RefreshGlyph
import com.zenkit.browser.ui.components.SearchGlyph
import com.zenkit.browser.ui.components.SettingsGlyph
import com.zenkit.browser.ui.components.StarGlyph
import com.zenkit.browser.ui.components.StopGlyph
import com.zenkit.browser.ui.components.TabsGlyph
import com.zenkit.browser.ui.components.WarningGlyph
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape
import com.zenkit.browser.ui.theme.BrowserSmallShape
import com.zenkit.browser.web.BrowserWebController

/**
 * 浏览器主界面：地址栏 + 菜单、可选的网页进度与无痕横幅、
 * 主页 / WebView 内容区、底部工具栏，以及标签页底部弹层。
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
    onOpenSettings: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val focusManager = LocalFocusManager.current
    val tab = state.currentTab
    val loading = tab?.isLoading == true
    val progressValue = ((tab?.progress ?: 0).coerceIn(0, 100)) / 100f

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
                        shape = BrowserCardShape,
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
                if (loading) {
                    LinearProgressIndicator(
                        progress = { progressValue },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent,
                    )
                }
            }

            // ---------- 无痕横幅 ----------
            AnimatedVisibility(
                visible = state.incognito,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        .clip(BrowserPillShape)
                        .background(palette.incognitoContainer)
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
                        )
                    } else {
                        androidx.compose.runtime.key(current.id) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { context -> FrameLayout(context) },
                                update = { container -> webController.attachTo(current.id, container) },
                            )
                        }
                        val error = current.error
                        if (error != null) {
                            ErrorOverlay(
                                error = error,
                                onRetry = { viewModel.reload() },
                                onGoHome = { viewModel.goHome() },
                            )
                        }
                    }
                }
            }

            // ---------- 底部工具栏 ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(BrowserCardShape)
                    .background(palette.card)
                    .border(1.dp, palette.cardBorder, BrowserCardShape)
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
        ModalBottomSheet(
            onDismissRequest = { tabsSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tabs_title, state.tabs.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.newTab()
                            tabsSheetOpen = false
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlusGlyph(Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.tabs_new),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.tabs, key = { it.id }) { item ->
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
            }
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
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(BrowserPillShape)
            .background(palette.addressField)
            .border(
                width = 1.dp,
                color = if (focused) MaterialTheme.colorScheme.primary else palette.cardBorder,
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
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.9f else 1f, label = "toolbarItemScale")
    Column(
        modifier = Modifier
            .weight(1f)
            .scale(scale)
            .clip(BrowserSmallShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserSmallShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else palette.innerTile,
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    Color.Transparent
                },
                shape = BrowserSmallShape,
            )
            .clickable(onClickLabel = tab.displayTitle, onClick = onSelect)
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

@Composable
private fun ErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
) {
    val palette = BrowserDesign.palette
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
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            WarningGlyph(Modifier.size(32.dp), tint = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(18.dp))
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
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onGoHome, shape = BrowserPillShape) {
                Text(text = stringResource(R.string.error_go_home))
            }
            Button(onClick = onRetry, shape = BrowserPillShape) {
                Text(text = stringResource(R.string.error_retry))
            }
        }
    }
}
