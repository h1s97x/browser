package com.zenkit.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.ui.theme.BrowserCardShape
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape
import com.zenkit.browser.ui.theme.BrowserSmallShape

/** 通用大圆角卡片：卡片底色 + 1dp 发丝描边（去阴影的 tonal 分层）。 */
@Composable
fun BrowserCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = BrowserDesign.palette
    Column(
        modifier = modifier
            .clip(BrowserCardShape)
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(18.dp),
        content = content,
    )
}

/** 可点击的大圆角卡片：按下有弹性回弹、水波纹与触感。 */
@Composable
fun BrowserClickableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(BrowserCardShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.98f,
                haptic = BrowserHaptic.CLICK,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            .background(palette.card)
            .border(1.dp, palette.cardBorder, BrowserCardShape)
            .padding(18.dp),
        content = content,
    )
}

/**
 * 子页面容器（书签 / 历史 / 下载 / 设置）：铺满主题渐变底色，
 * 并避让状态栏与底部手势导航条，保证深色模式下不会露出系统浅色窗口底。
 */
@Composable
fun SubPageContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = BrowserDesign.palette
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding(),
        content = content,
    )
}

/** 分组小标题。 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = BrowserDesign.palette.mutedText,
        modifier = modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

/** 圆形图标按钮：按下弹性缩放 + 水波纹 + 触感。 */
@Composable
fun CircleIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    bordered: Boolean = true,
    icon: @Composable (Color) -> Unit,
) {
    val palette = BrowserDesign.palette
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                enabled = enabled,
                pressedScale = 0.88f,
                haptic = BrowserHaptic.CLICK,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .background(if (enabled) containerColor else palette.innerTile)
            .border(
                1.dp,
                if (bordered) palette.cardBorder else Color.Transparent,
                CircleShape,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        icon(if (enabled) contentColor else palette.mutedText)
    }
}

/** 胶囊分段选择器：等宽分段 + 选中色块平滑过渡 + 按压回弹。 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrowserPillShape)
            .background(palette.innerTile)
            .border(1.dp, palette.hairline, BrowserPillShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val background by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = tween(durationMillis = BrowserMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                label = "segmentBackground",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else palette.mutedText,
                animationSpec = tween(durationMillis = BrowserMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                label = "segmentContent",
            )
            val interaction = remember(index) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(BrowserPillShape)
                    .clickableWithFeedback(
                        interactionSource = interaction,
                        pressedScale = 0.94f,
                        haptic = BrowserHaptic.TICK,
                        role = Role.RadioButton,
                        onClickLabel = option,
                        onClick = {
                            if (index != selectedIndex) onSelect(index)
                        },
                    )
                    .background(background)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 空状态占位：渐变圆形徽标（淡入缩放）+ 标题 + 说明 + 可选按钮。 */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    glyph: @Composable (Color) -> Unit = { tint -> GlobeGlyph(Modifier.size(30.dp), tint = tint) },
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = BrowserDesign.palette
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer {
                    alpha = entrance.value
                    val scale = 0.84f + 0.16f * entrance.value
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.badgeStart, palette.badgeEnd)))
                .border(1.dp, palette.hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            glyph(palette.accent)
        }
        Spacer(Modifier.height(16.dp))
        Reveal(delayMs = 60) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(18.dp))
                    val haptics = rememberBrowserHaptics()
                    Button(
                        onClick = {
                            haptics(BrowserHaptic.CLICK)
                            onAction()
                        },
                        shape = BrowserPillShape,
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

/** 确认对话框：28dp 圆角 + 语义徽标 + 胶囊按钮 + 触感。 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = stringResource(R.string.action_cancel),
    destructive: Boolean = true,
) {
    val palette = BrowserDesign.palette
    val haptics = rememberBrowserHaptics()
    val accent = if (destructive) palette.danger else palette.accent
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (destructive) palette.dangerSoft else palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                WarningGlyph(Modifier.size(24.dp), tint = accent)
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics(if (destructive) BrowserHaptic.REJECT else BrowserHaptic.CONFIRM)
                    onConfirm()
                },
                shape = BrowserPillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) palette.danger else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = BrowserPillShape) {
                Text(text = dismissLabel, color = palette.mutedText)
            }
        },
    )
}

/** 子页面顶部栏：返回圆钮 + 大标题（可带副标题）+ 右侧操作。 */
@Composable
fun PageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    val palette = BrowserDesign.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            label = stringResource(R.string.action_back),
            onClick = onBack,
            icon = { BackGlyph(Modifier.size(18.dp), tint = it) },
        )
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                )
            }
        }
        trailing()
    }
}

/** 胶囊搜索框：用于书签 / 历史记录的本地筛选，聚焦时描边变为强调色。 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val palette = BrowserDesign.palette
    val clearLabel = stringResource(R.string.action_clear)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else palette.cardBorder,
        label = "searchFieldBorder",
    )
    val container by animateColorAsState(
        targetValue = if (focused) palette.addressField else palette.card,
        label = "searchFieldContainer",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrowserPillShape)
            .background(container)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, BrowserPillShape)
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(
            Modifier.size(18.dp),
            tint = if (focused) MaterialTheme.colorScheme.primary else palette.mutedText,
        )
        Spacer(Modifier.size(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                interactionSource = interaction,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            )
        }
        if (value.isNotEmpty()) {
            val clearInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickableWithFeedback(
                        interactionSource = clearInteraction,
                        pressedScale = 0.86f,
                        haptic = BrowserHaptic.TICK,
                        role = Role.Button,
                        onClickLabel = clearLabel,
                        onClick = { onValueChange("") },
                    )
                    .background(palette.innerTile)
                    .semantics { contentDescription = clearLabel },
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(Modifier.size(12.dp), tint = palette.mutedText)
            }
        }
    }
}

/**
 * 单输入框对话框：onConfirm 返回 true 时关闭，返回 false 保持打开（由调用方给出错误提示）。
 */
@Composable
fun TextInputDialog(
    title: String,
    confirmLabel: String,
    initialValue: String,
    fieldLabel: String,
    placeholder: String,
    onConfirm: (String) -> Boolean,
    onDismiss: () -> Unit,
    keyboardType: KeyboardType = KeyboardType.Uri,
    imeAction: ImeAction = ImeAction.Done,
    supportingText: String? = null,
    neutralButton: (@Composable () -> Unit)? = null,
) {
    val palette = BrowserDesign.palette
    var value by rememberSaveable(initialValue) { mutableStateOf(initialValue) }
    val submit = { if (onConfirm(value)) onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(fieldLabel) },
                placeholder = { Text(placeholder, color = palette.mutedText) },
                singleLine = true,
                shape = BrowserSmallShape,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                supportingText = supportingText?.let { hint -> { Text(hint) } },
            )
        },
        confirmButton = {
            Button(onClick = { submit() }, shape = BrowserPillShape) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (neutralButton != null) neutralButton()
                TextButton(onClick = onDismiss, shape = BrowserPillShape) {
                    Text(text = stringResource(R.string.action_cancel), color = palette.mutedText)
                }
            }
        },
    )
}
