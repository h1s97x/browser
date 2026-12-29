package com.zenkit.browser.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserRowShape
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 统一动效令牌：所有页面的时长、弹簧与列表错峰节奏都从这里取。 */
object BrowserMotion {
    const val FAST_MS = 150
    const val MEDIUM_MS = 260
    const val SLOW_MS = 420
    const val EMPHASIZED_MS = 520

    /** 列表错峰入场：每项 26ms，最多错峰 8 项。 */
    const val STAGGER_STEP_MS = 26
    const val STAGGER_MAX_INDEX = 8

    fun <T> spatialSpring(dampingRatio: Float = 0.78f, stiffness: Float = 420f) =
        spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

    val bouncySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** 第 [index] 项的入场延迟毫秒数（错峰）。 */
    fun staggerDelayMs(index: Int): Int =
        index.coerceIn(0, STAGGER_MAX_INDEX) * STAGGER_STEP_MS
}

/** 轻量触感反馈：直接映射系统 HapticFeedbackConstants，设备关闭触感时自动静默。 */
enum class BrowserHaptic { NONE, TICK, CLICK, CONFIRM, REJECT, LONG_PRESS }

@Composable
fun rememberBrowserHaptics(): (BrowserHaptic) -> Unit {
    val view = LocalView.current
    return remember(view) { { kind -> view.performBrowserHaptic(kind) } }
}

private fun View.performBrowserHaptic(kind: BrowserHaptic) {
    val constant = when (kind) {
        BrowserHaptic.NONE -> return
        BrowserHaptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
        BrowserHaptic.CLICK -> HapticFeedbackConstants.CONTEXT_CLICK
        BrowserHaptic.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        BrowserHaptic.REJECT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        BrowserHaptic.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
    }
    runCatching { performHapticFeedback(constant) }
}

/** 按压缩放：驱动自 [interactionSource]，松手时以弹簧回弹。 */
@Composable
fun rememberPressedScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 760f),
        label = "pressedScale",
    )
    return scale
}

/**
 * 可按压表面：水波纹 + 弹性缩放 + 可选触感。
 * 放在 `.clip(shape)` 之后、`.background()` 之前使用，缩放才会连同底色一起作用。
 */
fun Modifier.clickableWithFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    haptic: BrowserHaptic = BrowserHaptic.CLICK,
    role: Role? = null,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val scale = rememberPressedScale(interactionSource, enabled, pressedScale)
    val haptics = rememberBrowserHaptics()
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = {
                haptics(haptic)
                onClick()
            },
        )
}

/**
 * 入场动效：淡入并自下而上归位，布局占位保持不变。
 * [delayMs] 用于列表错峰（见 [BrowserMotion.staggerDelayMs]）。
 */
@Composable
fun Reveal(
    shown: Boolean = true,
    delayMs: Int = 0,
    modifier: Modifier = Modifier,
    slide: Int = 18,
    content: @Composable () -> Unit,
) {
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(slide.toFloat()) }
    LaunchedEffect(shown) {
        if (shown) {
            if (delayMs > 0) delay(delayMs.toLong())
            coroutineScope {
                launch { alpha.animateTo(1f, tween(durationMillis = 300, easing = FastOutSlowInEasing)) }
                launch { offsetY.animateTo(0f, tween(durationMillis = 340, easing = FastOutSlowInEasing)) }
            }
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.value
            translationY = offsetY.value.dp.toPx()
        },
    ) {
        content()
    }
}

/** 流光占位笔刷：列表 / 网页加载骨架用，1300ms 循环扫过。 */
@Composable
fun rememberShimmerBrush(): Brush {
    val palette = BrowserDesign.palette
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -420f,
        targetValue = 1320f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
        label = "shimmerX",
    )
    return Brush.linearGradient(
        colors = listOf(palette.shimmerBase, palette.shimmerHighlight, palette.shimmerBase),
        start = Offset(x, 0f),
        end = Offset(x + 320f, 180f),
    )
}

/** 列表加载骨架：圆角卡片行占位，逐行错峰入场 + 流光扫过。 */
@Composable
fun BrowserSkeletonList(
    modifier: Modifier = Modifier,
    rows: Int = 6,
) {
    val palette = BrowserDesign.palette
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(rows) { index ->
            Reveal(delayMs = BrowserMotion.staggerDelayMs(index)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(BrowserRowShape)
                        .background(palette.card)
                        .border(1.dp, palette.cardBorder, BrowserRowShape)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(brush, CircleShape),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(13.dp)
                                .background(brush, RoundedCornerShape(6.dp)),
                        )
                        Spacer(Modifier.height(9.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(10.dp)
                                .background(brush, RoundedCornerShape(5.dp)),
                        )
                    }
                }
            }
        }
    }
}
