package com.zenkit.browser.ui.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.browser.R
import com.zenkit.browser.domain.BrowserFontSize
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.domain.HttpsPolicy
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.ThemeMode
import com.zenkit.browser.ui.components.BrowserCard
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.ConfirmDialog
import com.zenkit.browser.ui.components.GlobeGlyph
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SectionLabel
import com.zenkit.browser.ui.components.SegmentedControl
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.TextInputDialog
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.components.rememberBrowserHaptics
import com.zenkit.browser.ui.labelRes
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape
import com.zenkit.browser.ui.theme.BrowserSmallShape

/** 设置页：主页、搜索引擎、网页字号、深色模式、无痕模式与关于信息。 */
@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    incognito: Boolean,
    versionName: String,
    onBack: () -> Unit,
    onSetHomepage: (String) -> Boolean,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetFontSize: (BrowserFontSize) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetIncognito: (Boolean) -> Unit,
    onSetBlockingEnabled: (Boolean) -> Unit,
    onSetHttpsPolicy: (HttpsPolicy) -> Unit,
    onSetConfirmExternalLinks: (Boolean) -> Unit,
    onSetConfirmDownloads: (Boolean) -> Unit,
    onClearBrowsingData: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptic = rememberBrowserHaptics()
    var showHomepageDialog by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.settings_title),
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        ) {
            // ---------- 浏览 ----------
            item { SectionLabel(stringResource(R.string.settings_section_browsing)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(0)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        HomepageRow(
                            homepage = settings.homepage,
                            onClick = { showHomepageDialog = true },
                        )
                        CardDivider()
                        SettingTitle(
                            title = stringResource(R.string.settings_search_engine_title),
                            description = stringResource(R.string.settings_search_engine_desc),
                        )
                        Spacer(Modifier.height(10.dp))
                        val engines = SearchEngine.entries
                        SegmentedControl(
                            options = engines.map { stringResource(it.labelRes()) },
                            selectedIndex = engines.indexOf(settings.searchEngine).coerceAtLeast(0),
                            onSelect = { onSetSearchEngine(engines[it]) },
                        )
                        CardDivider()
                        SettingTitle(
                            title = stringResource(R.string.settings_font_size_title),
                            description = stringResource(R.string.settings_font_size_desc),
                        )
                        Spacer(Modifier.height(10.dp))
                        val sizes = BrowserFontSize.entries
                        val currentIndex = sizes.indexOfFirst { it.percent == settings.fontScalePercent }
                            .let { if (it < 0) sizes.indexOf(BrowserFontSize.NORMAL) else it }
                        SegmentedControl(
                            options = sizes.map { stringResource(it.labelRes()) },
                            selectedIndex = currentIndex,
                            onSelect = { onSetFontSize(sizes[it]) },
                        )
                        Spacer(Modifier.height(10.dp))
                        FontPreview(percent = settings.fontScalePercent)
                    }
                }
            }

            // ---------- 外观 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.settings_section_appearance)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(2)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        SettingTitle(
                            title = stringResource(R.string.settings_theme_title),
                            description = stringResource(R.string.settings_theme_desc),
                        )
                        Spacer(Modifier.height(10.dp))
                        val modes = ThemeMode.entries
                        SegmentedControl(
                            options = modes.map { stringResource(it.labelRes()) },
                            selectedIndex = modes.indexOf(settings.themeMode).coerceAtLeast(0),
                            onSelect = { onSetThemeMode(modes[it]) },
                        )
                    }
                }
            }

            // ---------- 隐私 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.settings_section_privacy)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(4)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                SettingTitle(
                                    title = stringResource(R.string.settings_incognito_title),
                                    description = stringResource(R.string.settings_incognito_desc),
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            Switch(
                                checked = incognito,
                                onCheckedChange = { enabled ->
                                    haptic(if (enabled) BrowserHaptic.CONFIRM else BrowserHaptic.TICK)
                                    onSetIncognito(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                        CardDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                SettingTitle(
                                    title = stringResource(R.string.settings_blocking_title),
                                    description = stringResource(R.string.settings_blocking_desc),
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            Switch(
                                checked = settings.blockingEnabled,
                                onCheckedChange = { enabled ->
                                    haptic(if (enabled) BrowserHaptic.CONFIRM else BrowserHaptic.TICK)
                                    onSetBlockingEnabled(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                        CardDivider()
                        val clearLabel = stringResource(R.string.settings_clear_data_title)
                        val clearInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(BrowserSmallShape)
                                .clickableWithFeedback(
                                    interactionSource = clearInteraction,
                                    pressedScale = 0.985f,
                                    haptic = BrowserHaptic.CLICK,
                                    role = Role.Button,
                                    onClickLabel = clearLabel,
                                    onClick = { showClearDialog = true },
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SettingTitle(
                                    title = clearLabel,
                                    description = stringResource(R.string.settings_clear_data_desc),
                                )
                            }
                            Spacer(Modifier.size(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(BrowserPillShape)
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_clear_data_confirm),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.onAccentSoft,
                                )
                            }
                        }
                    }
                }
            }

            // ---------- 安全 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.settings_section_security)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(6)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        SettingTitle(
                            title = stringResource(R.string.settings_https_title),
                            description = stringResource(R.string.settings_https_desc),
                        )
                        Spacer(Modifier.height(10.dp))
                        val policies = HttpsPolicy.entries
                        SegmentedControl(
                            options = policies.map { stringResource(it.labelRes()) },
                            selectedIndex = policies.indexOf(settings.httpsPolicy).coerceAtLeast(0),
                            onSelect = { onSetHttpsPolicy(policies[it]) },
                        )
                        CardDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                SettingTitle(
                                    title = stringResource(R.string.settings_confirm_external_title),
                                    description = stringResource(R.string.settings_confirm_external_desc),
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            Switch(
                                checked = settings.confirmExternalLinks,
                                onCheckedChange = { enabled ->
                                    haptic(if (enabled) BrowserHaptic.CONFIRM else BrowserHaptic.TICK)
                                    onSetConfirmExternalLinks(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                        CardDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                SettingTitle(
                                    title = stringResource(R.string.settings_confirm_download_title),
                                    description = stringResource(R.string.settings_confirm_download_desc),
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            Switch(
                                checked = settings.confirmDownloads,
                                onCheckedChange = { enabled ->
                                    haptic(if (enabled) BrowserHaptic.CONFIRM else BrowserHaptic.TICK)
                                    onSetConfirmDownloads(enabled)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                }
            }

            // ---------- 关于 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.settings_section_about)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(8)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(palette.badgeStart, palette.badgeEnd)))
                                    .border(1.dp, palette.hairline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                GlobeGlyph(Modifier.size(22.dp), tint = palette.accent)
                            }
                            Spacer(Modifier.size(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.settings_version, versionName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.settings_about_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText,
                        )
                    }
                }
            }
        }
    }

    if (showHomepageDialog) {
        TextInputDialog(
            title = stringResource(R.string.settings_homepage_dialog_title),
            confirmLabel = stringResource(R.string.action_save),
            initialValue = settings.homepage,
            fieldLabel = stringResource(R.string.settings_homepage_title),
            placeholder = "https://example.com",
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Done,
            supportingText = stringResource(R.string.settings_homepage_dialog_hint),
            onConfirm = { value -> onSetHomepage(value) },
            onDismiss = { showHomepageDialog = false },
            neutralButton = if (settings.homepage.isNotBlank()) {
                {
                    TextButton(onClick = {
                        if (onSetHomepage("")) showHomepageDialog = false
                    }) {
                        Text(
                            text = stringResource(R.string.settings_homepage_reset),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            } else {
                null
            },
        )
    }

    if (showClearDialog) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_data_confirm_title),
            text = stringResource(R.string.settings_clear_data_confirm_text),
            confirmLabel = stringResource(R.string.settings_clear_data_confirm),
            onConfirm = {
                showClearDialog = false
                haptic(BrowserHaptic.CONFIRM)
                onClearBrowsingData()
            },
            onDismiss = { showClearDialog = false },
        )
    }
}

@Composable
private fun HomepageRow(homepage: String, onClick: () -> Unit) {
    val palette = BrowserDesign.palette
    val label = stringResource(R.string.settings_homepage_title)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserSmallShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.985f,
                haptic = BrowserHaptic.CLICK,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = homepage.ifBlank { stringResource(R.string.settings_homepage_builtin) },
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .clip(BrowserPillShape)
                .background(palette.accentSoft)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_homepage_change),
                style = MaterialTheme.typography.labelLarge,
                color = palette.onAccentSoft,
            )
        }
    }
}

/** 字号预览：字号随选择平滑变化。 */
@Composable
private fun FontPreview(percent: Int) {
    val palette = BrowserDesign.palette
    val previewScale by animateFloatAsState(
        targetValue = percent / 100f,
        animationSpec = tween(durationMillis = BrowserMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
        label = "fontPreviewScale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserSmallShape)
            .background(palette.innerTile)
            .border(1.dp, palette.hairline, BrowserSmallShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_font_size_preview),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = (14f * previewScale).sp,
                lineHeight = (20f * previewScale).sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 14.dp),
        thickness = 1.dp,
        color = BrowserDesign.palette.divider,
    )
}

@Composable
private fun SettingTitle(title: String, description: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = BrowserDesign.palette.mutedText,
        )
    }
}
