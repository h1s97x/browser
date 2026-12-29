package com.zenkit.browser.ui.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.HistoryEntry
import com.zenkit.browser.domain.HistoryOps
import com.zenkit.browser.domain.HistoryTime
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.BrowserSkeletonList
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.ConfirmDialog
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.HistoryGlyph
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SearchField
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.TrashGlyph
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 历史记录页：按天分组、本地搜索、单条删除、清空（带确认）；加载中显示流光骨架。 */
@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    loading: Boolean,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = BrowserDesign.palette
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    // 以列表变化为基准取“现在”，避免每次重组都刷新分组标签。
    val now = remember(history) { System.currentTimeMillis() }
    val filtered = remember(history, query) { HistoryOps.search(history, query) }
    val groups = remember(filtered, now) {
        filtered.groupBy { HistoryTime.labelFor(it.visitedAt, now) }
    }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.history_title),
            subtitle = if (history.isNotEmpty()) stringResource(R.string.list_count, history.size) else null,
            onBack = onBack,
            trailing = {
                if (history.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(
                            text = stringResource(R.string.history_clear),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
        )
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.history_search_hint),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.size(12.dp))

        when {
            history.isEmpty() && loading -> BrowserSkeletonList()

            history.isEmpty() -> EmptyState(
                title = stringResource(R.string.history_empty_title),
                description = stringResource(R.string.history_empty_desc),
                glyph = { tint -> HistoryGlyph(Modifier.size(28.dp), tint = tint) },
            )

            filtered.isEmpty() -> EmptyState(
                title = stringResource(R.string.search_no_result_title),
                description = stringResource(R.string.search_no_result_desc),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                var rowIndex = 0
                groups.forEach { (label, entries) ->
                    item(key = "header-$label") {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.mutedText,
                            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 8.dp),
                        )
                    }
                    itemsIndexed(entries, key = { _, it -> it.id }) { _, entry ->
                        Reveal(
                            delayMs = BrowserMotion.staggerDelayMs(rowIndex),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            HistoryRow(
                                entry = entry,
                                onOpen = { onOpen(entry.url) },
                                onRemove = { onRemove(entry.id) },
                            )
                        }
                        rowIndex += 1
                        Spacer(Modifier.size(8.dp))
                    }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.history_clear_confirm_title),
            text = stringResource(R.string.history_clear_confirm_text),
            confirmLabel = stringResource(R.string.history_clear),
            onConfirm = {
                confirmClear = false
                onClear()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

private val TimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatVisitTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(TimeFormatter)

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val time = remember(entry.visitedAt) { formatVisitTime(entry.visitedAt) }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BrowserCardShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.985f,
                haptic = BrowserHaptic.CLICK,
                role = Role.Button,
                onClickLabel = entry.title,
                onClick = onOpen,
            )
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(palette.innerTile),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = time,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.url,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CircleIconButton(
            label = stringResource(R.string.history_delete_desc),
            onClick = onRemove,
            size = 36.dp,
            containerColor = palette.card,
            icon = { TrashGlyph(Modifier.size(16.dp), tint = it) },
        )
    }
}
