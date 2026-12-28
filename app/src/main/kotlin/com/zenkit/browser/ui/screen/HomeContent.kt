package com.zenkit.browser.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.Shortcut
import com.zenkit.browser.ui.components.BrowserCard
import com.zenkit.browser.ui.components.CloseGlyph
import com.zenkit.browser.ui.components.EmptyState
import com.zenkit.browser.ui.components.ForwardGlyph
import com.zenkit.browser.ui.components.GlobeGlyph
import com.zenkit.browser.ui.components.PlusGlyph
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserSmallShape

/** 内置离线说明页（assets/about.html），断网时也能验证 WebView 加载与 JS。 */
const val ABOUT_PAGE_URL = "file:///android_asset/about.html"

/**
 * 主页：常用站点快捷入口（可编辑 / 增删 / 恢复默认）+ 内置离线说明页入口。
 */
@Composable
fun HomeContent(
    shortcuts: List<Shortcut>,
    onOpenUrl: (String) -> Unit,
    onAddShortcut: (String, String) -> Boolean,
    onUpdateShortcut: (id: String, title: String, url: String) -> Boolean,
    onRemoveShortcut: (String) -> Unit,
    onResetShortcuts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    var editing by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingShortcutId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                )
            }
            if (shortcuts.isNotEmpty()) {
                TextButton(onClick = { editing = !editing }) {
                    Text(
                        text = stringResource(if (editing) R.string.home_done else R.string.home_edit),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        if (shortcuts.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.home_empty_title),
                description = stringResource(R.string.home_empty_desc),
                actionLabel = stringResource(R.string.home_reset),
                onAction = onResetShortcuts,
            )
        }

        val tiles: List<Shortcut?> = shortcuts + listOf(null)
        tiles.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { shortcut ->
                    if (shortcut == null) {
                        AddShortcutTile(
                            modifier = Modifier.weight(1f),
                            onClick = { showAddDialog = true },
                        )
                    } else {
                        ShortcutTile(
                            shortcut = shortcut,
                            editing = editing,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (editing) editingShortcutId = shortcut.id else onOpenUrl(shortcut.url)
                            },
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (editing && shortcuts.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onResetShortcuts) {
                    Text(text = stringResource(R.string.home_reset), color = palette.mutedText)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        BrowserCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BrowserCardShape)
                .clickable { onOpenUrl(ABOUT_PAGE_URL) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.incognitoContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    GlobeGlyph(Modifier.size(22.dp), tint = palette.incognitoContent)
                }
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_offline_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_offline_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                    )
                }
                ForwardGlyph(Modifier.size(16.dp), tint = palette.mutedText)
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAddDialog) {
        ShortcutDialog(
            title = stringResource(R.string.shortcut_add_title),
            initialTitle = "",
            initialUrl = "",
            confirmLabel = stringResource(R.string.action_add),
            onConfirm = { title, url -> onAddShortcut(title, url) },
            onDismiss = { showAddDialog = false },
        )
    }

    val editingShortcut = editingShortcutId?.let { id -> shortcuts.firstOrNull { it.id == id } }
    if (editingShortcut != null) {
        ShortcutDialog(
            title = stringResource(R.string.shortcut_edit_title),
            initialTitle = editingShortcut.title,
            initialUrl = editingShortcut.url,
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { title, url -> onUpdateShortcut(editingShortcut.id, title, url) },
            onDismiss = { editingShortcutId = null },
            onDelete = {
                onRemoveShortcut(editingShortcut.id)
                editingShortcutId = null
            },
        )
    }
}

private val TileColors = listOf(
    Color(0xFF5B5FE6),
    Color(0xFF2F80ED),
    Color(0xFF16A3A3),
    Color(0xFF2EAD6B),
    Color(0xFFE08A2E),
    Color(0xFFE0556B),
    Color(0xFF9B59D0),
    Color(0xFF3B6FD4),
)

/** 按网址稳定取色，保证同一快捷入口刷新后颜色不变。 */
private fun tileColor(key: String): Color {
    val index = ((key.hashCode() % TileColors.size) + TileColors.size) % TileColors.size
    return TileColors[index]
}

@Composable
private fun ShortcutTile(
    shortcut: Shortcut,
    editing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !editing) 0.94f else 1f, label = "shortcutScale")
    Column(
        modifier = modifier
            .scale(scale)
            .clip(BrowserSmallShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = shortcut.title,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(BrowserSmallShape)
                .background(tileColor(shortcut.url)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = shortcut.title.trim().take(1).ifEmpty { shortcut.url.take(1).uppercase() },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            if (editing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center,
                ) {
                    CloseGlyph(Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onError)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = shortcut.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (editing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (editing) {
            Text(
                text = stringResource(R.string.action_edit),
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedText,
            )
        }
    }
}

@Composable
private fun AddShortcutTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "addShortcutScale")
    Column(
        modifier = modifier
            .scale(scale)
            .clip(BrowserSmallShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = stringResource(R.string.home_add_shortcut),
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(BrowserSmallShape)
                .background(palette.innerTile)
                .border(1.dp, palette.cardBorder, BrowserSmallShape),
            contentAlignment = Alignment.Center,
        ) {
            PlusGlyph(Modifier.size(22.dp), tint = palette.mutedText)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_add_shortcut),
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 新增 / 编辑快捷入口的双输入框对话框，校验失败时保持打开。 */
@Composable
private fun ShortcutDialog(
    title: String,
    initialTitle: String,
    initialUrl: String,
    confirmLabel: String,
    onConfirm: (String, String) -> Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val palette = BrowserDesign.palette
    var name by rememberSaveable(initialTitle, initialUrl) { mutableStateOf(initialTitle) }
    var url by rememberSaveable(initialTitle, initialUrl) { mutableStateOf(initialUrl) }
    val submit = { if (onConfirm(name, url)) onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = BrowserCardShape,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.shortcut_title_label)) },
                    placeholder = { Text(stringResource(R.string.shortcut_title_hint), color = palette.mutedText) },
                    singleLine = true,
                    shape = BrowserSmallShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.shortcut_url_label)) },
                    placeholder = { Text(stringResource(R.string.shortcut_url_hint), color = palette.mutedText) },
                    singleLine = true,
                    shape = BrowserSmallShape,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }) { Text(confirmLabel) }
        },
        dismissButton = {
            if (onDelete != null) {
                TextButton(onClick = {
                    onDelete()
                    onDismiss()
                }) {
                    Text(text = stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_cancel), color = palette.mutedText)
                }
            }
        },
    )
}
