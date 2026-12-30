package com.zenkit.browser.ui.screen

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.BlockCategory
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.session.BrowserTab
import com.zenkit.browser.session.PrivacyStats
import com.zenkit.browser.ui.components.BrowserCard
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.ConfirmDialog
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SectionLabel
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.rememberBrowserHaptics
import com.zenkit.browser.ui.labelRes
import com.zenkit.browser.ui.theme.BrowserDesign

/**
 * 隐私拦截面板：总开关、当前页面拦截明细（按类别）、
 * 本次会话 / 累计统计（可清零）与按站点计数及放行开关。
 */
@Composable
fun PrivacyScreen(
    settings: BrowserSettings,
    currentTab: BrowserTab?,
    privacy: PrivacyStats,
    onBack: () -> Unit,
    onSetBlockingEnabled: (Boolean) -> Unit,
    onToggleSite: (String) -> Unit,
    onClearTotal: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptic = rememberBrowserHaptics()
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.privacy_title),
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        ) {
            // ---------- 总开关 ----------
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(0)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.privacy_master_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.privacy_master_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText,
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
                    }
                }
            }

            // ---------- 当前页面 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.privacy_page_title)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(1)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        if (currentTab == null || currentTab.isHome) {
                            Text(
                                text = stringResource(R.string.privacy_page_home),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                            )
                        } else if (currentTab.blocked.count == 0) {
                            Text(
                                text = stringResource(R.string.privacy_page_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.list_count, currentTab.blocked.count),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(10.dp))
                            BlockCategory.entries.forEach { category ->
                                val count = currentTab.blocked.byCategory[category] ?: 0
                                if (count > 0) {
                                    CategoryRow(label = stringResource(category.labelRes()), count = count)
                                }
                            }
                        }
                    }
                }
            }

            // ---------- 会话 / 累计 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item {
                Reveal(delayMs = BrowserMotion.staggerDelayMs(2)) {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatColumn(
                                title = stringResource(R.string.privacy_session_title),
                                value = privacy.session.count.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            StatColumn(
                                title = stringResource(R.string.privacy_total_title),
                                value = privacy.total.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { showClearDialog = true }) {
                                Text(stringResource(R.string.privacy_clear_total))
                            }
                        }
                    }
                }
            }

            // ---------- 按站点 ----------
            item { Spacer(Modifier.height(16.dp)) }
            item { SectionLabel(stringResource(R.string.privacy_sites_title)) }
            if (privacy.sites.isEmpty()) {
                item {
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.privacy_sites_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText,
                        )
                    }
                }
            } else {
                items(privacy.sites, key = { it.host }) { site ->
                    BrowserCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = site.host,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.list_count, site.count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText,
                                )
                            }
                            Spacer(Modifier.size(12.dp))
                            Switch(
                                checked = settings.blockingEnabled && site.host !in privacy.allowedSites,
                                onCheckedChange = {
                                    haptic(BrowserHaptic.TICK)
                                    onToggleSite(site.host)
                                },
                                enabled = settings.blockingEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }

    if (showClearDialog) {
        ConfirmDialog(
            title = stringResource(R.string.privacy_clear_total_confirm_title),
            text = stringResource(R.string.privacy_clear_total_confirm_text),
            confirmLabel = stringResource(R.string.privacy_clear_total),
            onConfirm = {
                showClearDialog = false
                haptic(BrowserHaptic.CONFIRM)
                onClearTotal()
            },
            onDismiss = { showClearDialog = false },
        )
    }
}

@Composable
private fun CategoryRow(label: String, count: Int) {
    val palette = BrowserDesign.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
        )
    }
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 6.dp),
        thickness = 1.dp,
        color = palette.divider,
    )
}

@Composable
private fun StatColumn(title: String, value: String, modifier: Modifier = Modifier) {
    val palette = BrowserDesign.palette
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
        )
    }
}
