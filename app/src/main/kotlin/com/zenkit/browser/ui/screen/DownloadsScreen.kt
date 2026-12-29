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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.BrowserSkeletonList
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.DownloadGlyph
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.RefreshGlyph
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.formatBytes
import com.zenkit.browser.ui.labelRes
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape

/** 下载页：展示系统 DownloadManager 中的本应用任务，可刷新、打开已完成文件、移除记录。 */
@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpen: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onBack: () -> Unit,
) {
    LaunchedEffect(Unit) { onRefresh() }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.downloads_title),
            subtitle = if (downloads.isNotEmpty()) stringResource(R.string.list_count, downloads.size) else null,
            onBack = onBack,
            trailing = {
                CircleIconButton(
                    label = stringResource(R.string.action_refresh),
                    onClick = onRefresh,
                    icon = { RefreshGlyph(Modifier.size(18.dp), tint = it) },
                )
            },
        )

        when {
            downloads.isEmpty() && loading -> BrowserSkeletonList()

            downloads.isEmpty() -> EmptyState(
                title = stringResource(R.string.downloads_empty_title),
                description = stringResource(R.string.downloads_empty_desc),
                glyph = { tint -> DownloadGlyph(Modifier.size(28.dp), tint = tint) },
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                itemsIndexed(downloads, key = { _, it -> it.id }) { index, item ->
                    Reveal(
                        delayMs = BrowserMotion.staggerDelayMs(index),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DownloadRow(
                            item = item,
                            onOpen = { onOpen(item.id) },
                            onRemove = { onRemove(item.id) },
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val status = item.downloadStatus
    val progress = item.progress
    val canOpen = status == DownloadStatus.SUCCESSFUL
    val interaction = remember { MutableInteractionSource() }
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = BrowserMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
        label = "downloadProgress",
    )
    val badgeColor = when (status) {
        DownloadStatus.FAILED -> palette.danger
        DownloadStatus.SUCCESSFUL -> palette.success
        else -> MaterialTheme.colorScheme.primary
    }
    val badgeContainer = when (status) {
        DownloadStatus.FAILED -> palette.dangerSoft
        DownloadStatus.SUCCESSFUL -> palette.successSoft
        else -> palette.innerTile
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserCardShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                enabled = canOpen,
                pressedScale = 0.985f,
                haptic = BrowserHaptic.CLICK,
                role = Role.Button,
                onClickLabel = if (canOpen) stringResource(R.string.download_open) else null,
                onClick = onOpen,
            )
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeContainer),
                contentAlignment = Alignment.Center,
            ) {
                DownloadGlyph(Modifier.size(18.dp), tint = badgeColor)
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(text = stringResource(status.labelRes()), container = badgeContainer, content = badgeColor)
                    val sizeText = downloadSizeText(item)
                    if (sizeText != null) {
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText,
                        )
                    }
                }
            }
        }
        if (progress != null) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(BrowserPillShape),
                color = if (status == DownloadStatus.SUCCESSFUL) palette.success else MaterialTheme.colorScheme.primary,
                trackColor = palette.innerTile,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            if (canOpen) {
                TextButton(onClick = onOpen) {
                    Text(text = stringResource(R.string.download_open))
                }
            }
            TextButton(onClick = onRemove) {
                Text(
                    text = stringResource(R.string.download_remove),
                    color = palette.mutedText,
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(BrowserPillShape)
            .background(container)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
        )
    }
}

private fun downloadSizeText(item: DownloadItem): String? = when {
    item.totalBytes > 0 -> formatBytes(item.totalBytes)
    item.bytesDownloaded > 0 -> formatBytes(item.bytesDownloaded)
    else -> null
}
