package com.zenkit.browser.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.DownloadGlyph
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.RefreshGlyph
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.formatBytes
import com.zenkit.browser.ui.labelRes
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape

/** 下载页：展示系统 DownloadManager 中的本应用任务，可刷新、打开已完成文件、移除记录。 */
@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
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

        if (downloads.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.downloads_empty_title),
                description = stringResource(R.string.downloads_empty_desc),
                glyph = { tint -> DownloadGlyph(Modifier.size(28.dp), tint = tint) },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                items(downloads, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onOpen = { onOpen(item.id) },
                        onRemove = { onRemove(item.id) },
                    )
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserCardShape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.innerTile),
                contentAlignment = Alignment.Center,
            ) {
                DownloadGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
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
                Text(
                    text = downloadSummary(item),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (status) {
                        DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                        DownloadStatus.SUCCESSFUL -> MaterialTheme.colorScheme.primary
                        else -> palette.mutedText
                    },
                )
            }
        }
        if (progress != null) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(BrowserPillShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = palette.innerTile,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            if (status == DownloadStatus.SUCCESSFUL) {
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
private fun downloadSummary(item: DownloadItem): String {
    val statusLabel = stringResource(item.downloadStatus.labelRes())
    val sizeText = when {
        item.totalBytes > 0 -> formatBytes(item.totalBytes)
        item.bytesDownloaded > 0 -> formatBytes(item.bytesDownloaded)
        else -> null
    }
    return if (sizeText != null) "$statusLabel · $sizeText" else statusLabel
}
