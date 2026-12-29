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
import com.zenkit.browser.domain.Bookmark
import com.zenkit.browser.domain.BookmarkOps
import com.zenkit.browser.ui.components.BookmarkGlyph
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.BrowserMotion
import com.zenkit.browser.ui.components.BrowserSkeletonList
import com.zenkit.browser.ui.components.CircleIconButton
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SearchField
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.TrashGlyph
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign

/** 书签页：本地搜索、点击打开、单条删除；数据加载中显示流光骨架。 */
@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    loading: Boolean,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(bookmarks, query) { BookmarkOps.search(bookmarks, query) }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.bookmarks_title),
            subtitle = if (bookmarks.isNotEmpty()) stringResource(R.string.list_count, bookmarks.size) else null,
            onBack = onBack,
        )
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.bookmarks_search_hint),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.size(12.dp))

        when {
            bookmarks.isEmpty() && loading -> BrowserSkeletonList()

            bookmarks.isEmpty() -> EmptyState(
                title = stringResource(R.string.bookmarks_empty_title),
                description = stringResource(R.string.bookmarks_empty_desc),
                glyph = { tint -> BookmarkGlyph(Modifier.size(28.dp), tint = tint) },
            )

            filtered.isEmpty() -> EmptyState(
                title = stringResource(R.string.search_no_result_title),
                description = stringResource(R.string.search_no_result_desc),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                itemsIndexed(filtered, key = { _, it -> it.id }) { index, bookmark ->
                    Reveal(
                        delayMs = BrowserMotion.staggerDelayMs(index),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BookmarkRow(
                            bookmark = bookmark,
                            onOpen = { onOpen(bookmark.url) },
                            onRemove = { onRemove(bookmark.id) },
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = BrowserDesign.palette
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
                onClickLabel = bookmark.title,
                onClick = onOpen,
            )
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(palette.innerTile),
            contentAlignment = Alignment.Center,
        ) {
            BookmarkGlyph(Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = bookmark.url,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CircleIconButton(
            label = stringResource(R.string.bookmark_delete_desc),
            onClick = onRemove,
            size = 36.dp,
            containerColor = palette.card,
            icon = { TrashGlyph(Modifier.size(16.dp), tint = it) },
        )
    }
}
