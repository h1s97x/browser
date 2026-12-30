package com.zenkit.browser.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.zenkit.browser.ui.components.EditGlyph
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.PageHeader
import com.zenkit.browser.ui.components.PlusGlyph
import com.zenkit.browser.ui.components.Reveal
import com.zenkit.browser.ui.components.SearchField
import com.zenkit.browser.ui.components.SubPageContainer
import com.zenkit.browser.ui.components.TrashGlyph
import com.zenkit.browser.ui.components.clickableWithFeedback
import com.zenkit.browser.ui.components.rememberBrowserHaptics
import com.zenkit.browser.ui.readBookmarkHtml
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape
import com.zenkit.browser.ui.theme.BrowserSmallShape
import com.zenkit.browser.ui.writeBookmarkHtml
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 书签页：本地搜索、手动新增 / 编辑、点击打开、单条删除，以及标准 HTML 书签文件的导入 / 导出；数据加载中显示流光骨架。 */
@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    loading: Boolean,
    onOpen: (String) -> Unit,
    onAdd: (String, String) -> Boolean,
    onUpdate: (String, String, String) -> Boolean,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
    onExportRequest: () -> String?,
    onExportFinished: (Boolean, Int) -> Unit,
    onImportText: (String) -> Unit,
    onImportFailed: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val filtered = remember(bookmarks, query) { BookmarkOps.search(bookmarks, query) }
    val context = LocalContext.current
    // 导出内容在拉起系统「保存文件」选择器前暂存，用户选定位置后再写入
    var pendingExport by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        val pending = pendingExport
        pendingExport = null
        if (uri != null && pending != null) {
            onExportFinished(writeBookmarkHtml(context, uri, pending.first), pending.second)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val html = readBookmarkHtml(context, uri)
            if (html == null) onImportFailed() else onImportText(html)
        }
    }

    SubPageContainer {
        PageHeader(
            title = stringResource(R.string.bookmarks_title),
            subtitle = if (bookmarks.isNotEmpty()) stringResource(R.string.list_count, bookmarks.size) else null,
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(
                        label = stringResource(R.string.bookmark_editor_add_title),
                        onClick = {
                            editingId = null
                            editorOpen = true
                        },
                        size = 36.dp,
                        containerColor = BrowserDesign.palette.card,
                        icon = { PlusGlyph(Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) },
                    )
                    Spacer(Modifier.size(4.dp))
                    TextButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("text/html", "application/xhtml+xml", "text/plain", "*/*"),
                            )
                        },
                    ) {
                        Text(text = stringResource(R.string.bookmarks_import))
                    }
                    TextButton(
                        onClick = {
                            val html = onExportRequest()
                            if (html != null) {
                                pendingExport = html to bookmarks.size
                                val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                                try {
                                    exportLauncher.launch("bookmarks-$date.html")
                                } catch (_: Exception) {
                                    pendingExport = null
                                    onExportFinished(false, 0)
                                }
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.bookmarks_export))
                    }
                }
            },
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
                            onEdit = {
                                editingId = bookmark.id
                                editorOpen = true
                            },
                            onRemove = { onRemove(bookmark.id) },
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                }
            }
        }
    }

    if (editorOpen) {
        val target = editingId?.let { id -> bookmarks.firstOrNull { it.id == id } }
        BookmarkEditorDialog(
            title = stringResource(
                if (target == null) R.string.bookmark_editor_add_title else R.string.bookmark_editor_edit_title,
            ),
            initialTitle = target?.title.orEmpty(),
            initialUrl = target?.url.orEmpty(),
            confirmLabel = stringResource(if (target == null) R.string.action_add else R.string.action_save),
            onConfirm = { title, url ->
                if (target == null) onAdd(title, url) else onUpdate(target.id, title, url)
            },
            onDismiss = { editorOpen = false },
        )
    }
}

@Composable
private fun BookmarkEditorDialog(
    title: String,
    initialTitle: String,
    initialUrl: String,
    confirmLabel: String,
    onConfirm: (String, String) -> Boolean,
    onDismiss: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptics = rememberBrowserHaptics()
    var name by rememberSaveable(initialTitle, initialUrl) { mutableStateOf(initialTitle) }
    var url by rememberSaveable(initialTitle, initialUrl) { mutableStateOf(initialUrl) }
    val submit = { if (onConfirm(name, url)) onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.bookmark_editor_title_label)) },
                    placeholder = { Text(stringResource(R.string.bookmark_editor_title_hint), color = palette.mutedText) },
                    singleLine = true,
                    shape = BrowserSmallShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.bookmark_editor_url_label)) },
                    placeholder = { Text(stringResource(R.string.bookmark_editor_url_hint), color = palette.mutedText) },
                    singleLine = true,
                    shape = BrowserSmallShape,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics(BrowserHaptic.CLICK)
                    submit()
                },
                shape = BrowserPillShape,
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = BrowserPillShape,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.mutedText),
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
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
            label = stringResource(R.string.bookmark_edit_desc),
            onClick = onEdit,
            size = 36.dp,
            containerColor = palette.card,
            icon = { EditGlyph(Modifier.size(16.dp), tint = it) },
        )
        Spacer(Modifier.size(4.dp))
        CircleIconButton(
            label = stringResource(R.string.bookmark_delete_desc),
            onClick = onRemove,
            size = 36.dp,
            containerColor = palette.card,
            icon = { TrashGlyph(Modifier.size(16.dp), tint = it) },
        )
    }
}
