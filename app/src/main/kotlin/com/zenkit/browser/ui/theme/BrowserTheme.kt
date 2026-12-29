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

/** ZenKit v2 圆角体系：主卡片 22dp、列表行 18dp、底部弹层顶 28dp、控件 16dp、菜单 20dp。 */
object BrowserShapes {
    val Card = RoundedCornerShape(22.dp)
    val CardSmall = RoundedCornerShape(18.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Menu = RoundedCornerShape(20.dp)
    val Control = RoundedCornerShape(16.dp)
    val Large = RoundedCornerShape(30.dp)
    val Pill = RoundedCornerShape(999.dp)
}

val BrowserCardShape = BrowserShapes.Card
val BrowserRowShape = BrowserShapes.CardSmall
val BrowserSmallShape = BrowserShapes.Control
val BrowserLargeShape = BrowserShapes.Large
val BrowserSheetShape = BrowserShapes.Sheet
val BrowserMenuShape = BrowserShapes.Menu
val BrowserPillShape = BrowserShapes.Pill

/** Material 3 色板之外的浏览器语义色（深浅同源，一一对应）。 */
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
    val accent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val success: Color,
    val successSoft: Color,
    val hairline: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val badgeStart: Color,
    val badgeEnd: Color,
    val navContainer: Color,
    val navBorder: Color,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B5FE6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E5FF),
    onPrimaryContainer = Color(0xFF14174D),
    inversePrimary = Color(0xFFB9BCFF),
    secondary = Color(0xFF6E73EA),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E5FF),
    onSecondaryContainer = Color(0xFF14174D),
    tertiary = Color(0xFF2F7BD6),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCEBFF),
    onTertiaryContainer = Color(0xFF0E3A6B),
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF121418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121418),
    surfaceVariant = Color(0xFFF1F3F8),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceTint = Color.Transparent,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE4E7EF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Color(0xFFF4F6FA),
    surfaceContainerHigh = Color(0xFFEEF0F6),
    surfaceContainerHighest = Color(0xFFE7EAF1),
    outline = Color(0xFFC9CDD8),
    outlineVariant = Color(0xFFE8EAF0),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8E8),
    onErrorContainer = Color(0xFF7A1114),
    inverseSurface = Color(0xFF1B1E26),
    inverseOnSurface = Color(0xFFF2F3F7),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BA0FF),
    onPrimary = Color(0xFF13164A),
    primaryContainer = Color(0xFF262A6B),
    onPrimaryContainer = Color(0xFFE0E2FF),
    inversePrimary = Color(0xFF4A4ED0),
    secondary = Color(0xFF8B90F5),
    onSecondary = Color(0xFF13164A),
    secondaryContainer = Color(0xFF2C3060),
    onSecondaryContainer = Color(0xFFE0E2FF),
    tertiary = Color(0xFF7FB4FF),
    onTertiary = Color(0xFF0A2B4F),
    tertiaryContainer = Color(0xFF153A63),
    onTertiaryContainer = Color(0xFFCFE3FF),
    background = Color(0xFF0D0F14),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF171A21),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF222630),
    onSurfaceVariant = Color(0xFF9AA1AE),
    surfaceTint = Color.Transparent,
    surfaceBright = Color(0xFF2A2F3B),
    surfaceDim = Color(0xFF0D0F14),
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = Color(0xFF13161C),
    surfaceContainer = Color(0xFF171A21),
    surfaceContainerHigh = Color(0xFF1E222C),
    surfaceContainerHighest = Color(0xFF262B36),
    outline = Color(0xFF3A4050),
    outlineVariant = Color(0xFF262B36),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
    errorContainer = Color(0xFF4A1D20),
    onErrorContainer = Color(0xFFFFDADB),
    inverseSurface = Color(0xFFE6E8EF),
    inverseOnSurface = Color(0xFF171A21),
    scrim = Color(0xFF000000),
)

private val LightPalette = BrowserPalette(
    isDark = false,
    backgroundTop = Color(0xFFF7F8FB),
    backgroundBottom = Color(0xFFE9ECF4),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0x12121418),
    mutedText = Color(0xFF6E7480),
    divider = Color(0xFFEDEFF3),
    innerTile = Color(0xFFF1F3F8),
    incognitoContainer = Color(0xFFECE9FF),
    incognitoContent = Color(0xFF3F3FA8),
    addressField = Color(0xFFFFFFFF),
    accent = Color(0xFF5B5FE6),
    accentSoft = Color(0xFFE4E5FF),
    onAccentSoft = Color(0xFF14174D),
    danger = Color(0xFFE5484D),
    dangerSoft = Color(0xFFFCE8E8),
    success = Color(0xFF1F9D55),
    successSoft = Color(0xFFE3F5EA),
    hairline = Color(0x12121418),
    shimmerBase = Color(0xFFE6E8EE),
    shimmerHighlight = Color(0xFFF8F9FC),
    badgeStart = Color(0xFFE9EAFF),
    badgeEnd = Color(0xFFD6D8FF),
    navContainer = Color(0xFFFFFFFF),
    navBorder = Color(0x12121418),
)

private val DarkPalette = BrowserPalette(
    isDark = true,
    backgroundTop = Color(0xFF12141B),
    backgroundBottom = Color(0xFF07080B),
    card = Color(0xFF181B23),
    cardBorder = Color(0xFF262B36),
    mutedText = Color(0xFF9AA1AE),
    divider = Color(0xFF232833),
    innerTile = Color(0xFF222630),
    incognitoContainer = Color(0xFF2E2554),
    incognitoContent = Color(0xFFD8CCFF),
    addressField = Color(0xFF181B23),
    accent = Color(0xFF9BA0FF),
    accentSoft = Color(0xFF262A6B),
    onAccentSoft = Color(0xFFE0E2FF),
    danger = Color(0xFFFF6B6F),
    dangerSoft = Color(0xFF3D2224),
    success = Color(0xFF5DD08A),
    successSoft = Color(0xFF1D3A2A),
    hairline = Color(0xFF262B36),
    shimmerBase = Color(0xFF232732),
    shimmerHighlight = Color(0xFF2F3442),
    badgeStart = Color(0xFF2E3378),
    badgeEnd = Color(0xFF23275C),
    navContainer = Color(0xFF181B23),
    navBorder = Color(0xFF262B36),
)

private val BrowserTypography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

private val BrowserMaterialShapes = Shapes(
    small = BrowserShapes.Control,
    medium = BrowserShapes.CardSmall,
    large = BrowserShapes.Card,
    extraLarge = BrowserShapes.Large,
)

/** 应用主题：靛蓝主色 + 晴空蓝辅助色 + 柔和灰蓝底色 + 大圆角卡片，深色模式同源切换。 */
@Composable
fun BrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalBrowserPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = BrowserMaterialShapes,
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
