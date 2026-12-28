package com.zenkit.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitShapes

/** ZenKit 大圆角体系（与 zenkit-common 的卡片 / 胶囊圆角保持一致）。 */
val BrowserCardShape = ZenKitShapes.Card
val BrowserLargeShape = RoundedCornerShape(30.dp)
val BrowserSmallShape = RoundedCornerShape(16.dp)
val BrowserPillShape = ZenKitShapes.Pill

/** Material 3 色板之外的浏览器语义色。 */
@Immutable
data class BrowserPalette(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val card: Color,
    val cardBorder: Color,
    val mutedText: Color,
    val divider: Color,
    val innerTile: Color,
    val incognitoContainer: Color,
    val incognitoContent: Color,
    val addressField: Color,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B5FE6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E5FF),
    onPrimaryContainer = Color(0xFF14174D),
    secondary = Color(0xFF6E73EA),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF121418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121418),
    surfaceVariant = Color(0xFFF1F3F8),
    onSurfaceVariant = Color(0xFF6B7280),
    outline = Color(0xFFDADDE5),
    outlineVariant = Color(0xFFEAECF1),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BA0FF),
    onPrimary = Color(0xFF13164A),
    primaryContainer = Color(0xFF262A6B),
    onPrimaryContainer = Color(0xFFE0E2FF),
    secondary = Color(0xFF8B90F5),
    onSecondary = Color(0xFF13164A),
    background = Color(0xFF0D0F14),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF171A21),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF222630),
    onSurfaceVariant = Color(0xFF9AA1AE),
    outline = Color(0xFF3A4050),
    outlineVariant = Color(0xFF262B36),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
)

private val LightPalette = BrowserPalette(
    isDark = false,
    backgroundTop = Color(0xFFF7F8FB),
    backgroundBottom = Color(0xFFEDEFF5),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0x0F121418),
    mutedText = Color(0xFF6E7480),
    divider = Color(0xFFEDEFF3),
    innerTile = Color(0xFFF1F3F8),
    incognitoContainer = Color(0xFFECE9FF),
    incognitoContent = Color(0xFF3F3FA8),
    addressField = Color(0xFFFFFFFF),
)

private val DarkPalette = BrowserPalette(
    isDark = true,
    backgroundTop = Color(0xFF111319),
    backgroundBottom = Color(0xFF08090C),
    card = Color(0xFF171A21),
    cardBorder = Color(0xFF262B36),
    mutedText = Color(0xFF9AA1AE),
    divider = Color(0xFF232833),
    innerTile = Color(0xFF222630),
    incognitoContainer = Color(0xFF2E2554),
    incognitoContent = Color(0xFFD8CCFF),
    addressField = Color(0xFF171A21),
)

private val BrowserTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

private val BrowserShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = BrowserCardShape,
    extraLarge = BrowserLargeShape,
)

/** 应用主题：靛蓝主色（与占位图标同色）+ 柔和灰蓝底色 + 大圆角卡片，深色模式同源切换。 */
@Composable
fun BrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalBrowserPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = BrowserShapes,
            typography = BrowserTypography,
            content = content,
        )
    }
}

val LocalBrowserPalette = staticCompositionLocalOf { LightPalette }

/** 扩展色入口：`BrowserDesign.palette.incognitoContainer`。 */
object BrowserDesign {
    val palette: BrowserPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalBrowserPalette.current
}
