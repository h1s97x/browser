package com.zenkit.browser.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.sin

/**
 * 手写 Canvas 图标（24dp 网格、圆头描边），沿用 flashlight 的做法，
 * 不引入 material-icons 扩展包，颜色统一由 tint 控制。
 */

@Composable
fun BackGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(14.5f * u, 5f * u)
            lineTo(7.5f * u, 12f * u)
            lineTo(14.5f * u, 19f * u)
        }
        drawPath(path, tint, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ForwardGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(9.5f * u, 5f * u)
            lineTo(16.5f * u, 12f * u)
            lineTo(9.5f * u, 19f * u)
        }
        drawPath(path, tint, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CloseGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 2f * u
        drawLine(tint, Offset(6.5f * u, 6.5f * u), Offset(17.5f * u, 17.5f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(17.5f * u, 6.5f * u), Offset(6.5f * u, 17.5f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun PlusGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 2f * u
        drawLine(tint, Offset(12f * u, 5f * u), Offset(12f * u, 19f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(5f * u, 12f * u), Offset(19f * u, 12f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun StopGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        drawRoundRect(
            color = tint,
            topLeft = Offset(7f * u, 7f * u),
            size = Size(10f * u, 10f * u),
            cornerRadius = CornerRadius(2.2f * u, 2.2f * u),
        )
    }
}

@Composable
fun RefreshGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        drawArc(
            color = tint,
            startAngle = 45f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(5f * u, 5f * u),
            size = Size(14f * u, 14f * u),
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        drawLine(tint, Offset(13.2f * u, 6.2f * u), Offset(17f * u, 7f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(17f * u, 7f * u), Offset(16.2f * u, 10.8f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun HomeGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val roof = Path().apply {
            moveTo(3.6f * u, 11.6f * u)
            lineTo(12f * u, 4.4f * u)
            lineTo(20.4f * u, 11.6f * u)
        }
        drawPath(roof, tint, style = stroke)
        val body = Path().apply {
            moveTo(6f * u, 10.4f * u)
            lineTo(6f * u, 19.2f * u)
            lineTo(18f * u, 19.2f * u)
            lineTo(18f * u, 10.4f * u)
        }
        drawPath(body, tint, style = stroke)
        val door = Path().apply {
            moveTo(10.2f * u, 19.2f * u)
            lineTo(10.2f * u, 14.6f * u)
            lineTo(13.8f * u, 14.6f * u)
            lineTo(13.8f * u, 19.2f * u)
        }
        drawPath(door, tint, style = stroke)
    }
}

@Composable
fun MenuGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 2f * u
        drawLine(tint, Offset(4.5f * u, 6.8f * u), Offset(19.5f * u, 6.8f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(4.5f * u, 12f * u), Offset(19.5f * u, 12f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(4.5f * u, 17.2f * u), Offset(19.5f * u, 17.2f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun TabsGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(9f * u, 3.8f * u),
            size = Size(11f * u, 12.2f * u),
            cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(4f * u, 8f * u),
            size = Size(11f * u, 12.2f * u),
            cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            style = stroke,
        )
    }
}

@Composable
fun StarGlyph(
    filled: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val cx = 12f * u
        val cy = 12.4f * u
        val outer = 8.8f * u
        val inner = 4f * u
        val star = Path()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = Math.toRadians((-90 + i * 36).toDouble())
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        if (filled) {
            drawPath(star, tint)
        } else {
            drawPath(star, tint, style = Stroke(width = 1.8f * u, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun IncognitoGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.8f * u
        val eye = Path().apply {
            moveTo(2.8f * u, 12f * u)
            cubicTo(5.5f * u, 7.9f * u, 8.6f * u, 6.3f * u, 12f * u, 6.3f * u)
            cubicTo(15.4f * u, 6.3f * u, 18.5f * u, 7.9f * u, 21.2f * u, 12f * u)
            cubicTo(18.5f * u, 16.1f * u, 15.4f * u, 17.7f * u, 12f * u, 17.7f * u)
            cubicTo(8.6f * u, 17.7f * u, 5.5f * u, 16.1f * u, 2.8f * u, 12f * u)
            close()
        }
        drawPath(eye, tint, style = Stroke(width = sw, join = StrokeJoin.Round))
        drawCircle(tint, radius = 2.6f * u, center = Offset(12f * u, 12f * u), style = Stroke(sw))
        drawLine(tint, Offset(4.8f * u, 4.4f * u), Offset(19.2f * u, 19.6f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun SearchGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        drawCircle(tint, radius = 6f * u, center = Offset(10.5f * u, 10.5f * u), style = Stroke(sw))
        drawLine(tint, Offset(15f * u, 15f * u), Offset(19.5f * u, 19.5f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun DownloadGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(12f * u, 4f * u), Offset(12f * u, 15f * u), sw, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(7.6f * u, 10.8f * u)
            lineTo(12f * u, 15.2f * u)
            lineTo(16.4f * u, 10.8f * u)
        }
        drawPath(arrow, tint, style = stroke)
        val tray = Path().apply {
            moveTo(5f * u, 16.4f * u)
            lineTo(5f * u, 19.6f * u)
            lineTo(19f * u, 19.6f * u)
            lineTo(19f * u, 16.4f * u)
        }
        drawPath(tray, tint, style = stroke)
    }
}

@Composable
fun HistoryGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.8f * u
        drawCircle(tint, radius = 7.8f * u, center = Offset(12f * u, 12f * u), style = Stroke(sw))
        drawLine(tint, Offset(12f * u, 7.8f * u), Offset(12f * u, 12f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(12f * u, 12f * u), Offset(15.4f * u, 13.9f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun BookmarkGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val ribbon = Path().apply {
            moveTo(6.8f * u, 4.4f * u)
            lineTo(17.2f * u, 4.4f * u)
            lineTo(17.2f * u, 20f * u)
            lineTo(12f * u, 15.9f * u)
            lineTo(6.8f * u, 20f * u)
            close()
        }
        drawPath(ribbon, tint, style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SettingsGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        drawLine(tint, Offset(3.5f * u, 8f * u), Offset(6.4f * u, 8f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(11.6f * u, 8f * u), Offset(20.5f * u, 8f * u), sw, StrokeCap.Round)
        drawCircle(tint, radius = 2.5f * u, center = Offset(9f * u, 8f * u), style = Stroke(sw))
        drawLine(tint, Offset(3.5f * u, 16f * u), Offset(12.4f * u, 16f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(17.6f * u, 16f * u), Offset(20.5f * u, 16f * u), sw, StrokeCap.Round)
        drawCircle(tint, radius = 2.5f * u, center = Offset(15f * u, 16f * u), style = Stroke(sw))
    }
}

@Composable
fun TrashGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.8f * u
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(tint, Offset(4.6f * u, 7f * u), Offset(19.4f * u, 7f * u), sw, StrokeCap.Round)
        val handle = Path().apply {
            moveTo(9.4f * u, 7f * u)
            lineTo(9.4f * u, 4.8f * u)
            lineTo(14.6f * u, 4.8f * u)
            lineTo(14.6f * u, 7f * u)
        }
        drawPath(handle, tint, style = stroke)
        val body = Path().apply {
            moveTo(6.4f * u, 7f * u)
            lineTo(7.4f * u, 19.6f * u)
            lineTo(16.6f * u, 19.6f * u)
            lineTo(17.6f * u, 7f * u)
        }
        drawPath(body, tint, style = stroke)
        drawLine(tint, Offset(10.2f * u, 10.6f * u), Offset(10.2f * u, 16.6f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(13.8f * u, 10.6f * u), Offset(13.8f * u, 16.6f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun EditGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val pencil = Path().apply {
            moveTo(4.6f * u, 19.4f * u)
            lineTo(5.6f * u, 15f * u)
            lineTo(15.4f * u, 5.2f * u)
            lineTo(18.8f * u, 8.6f * u)
            lineTo(9f * u, 18.4f * u)
            close()
        }
        drawPath(pencil, tint, style = stroke)
        drawLine(tint, Offset(13.4f * u, 7.2f * u), Offset(16.8f * u, 10.6f * u), 1.8f * u, StrokeCap.Round)
    }
}

@Composable
fun WarningGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        val triangle = Path().apply {
            moveTo(12f * u, 4.2f * u)
            lineTo(20.4f * u, 19f * u)
            lineTo(3.6f * u, 19f * u)
            close()
        }
        drawPath(triangle, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(12f * u, 9.2f * u), Offset(12f * u, 13.8f * u), sw, StrokeCap.Round)
        drawCircle(tint, radius = 1.05f * u, center = Offset(12f * u, 16.4f * u))
    }
}

@Composable
fun GlobeGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.8f * u
        drawCircle(tint, radius = 8f * u, center = Offset(12f * u, 12f * u), style = Stroke(sw))
        val meridian = Path().apply {
            moveTo(12f * u, 4f * u)
            cubicTo(7.4f * u, 7.8f * u, 7.4f * u, 16.2f * u, 12f * u, 20f * u)
            cubicTo(16.6f * u, 16.2f * u, 16.6f * u, 7.8f * u, 12f * u, 4f * u)
        }
        drawPath(meridian, tint, style = Stroke(sw))
        drawLine(tint, Offset(4f * u, 12f * u), Offset(20f * u, 12f * u), sw, StrokeCap.Round)
    }
}

@Composable
fun ShieldGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        val shield = Path().apply {
            moveTo(12f * u, 3.4f * u)
            lineTo(19.4f * u, 6.2f * u)
            lineTo(19.4f * u, 11.4f * u)
            cubicTo(19.4f * u, 16.2f * u, 16.4f * u, 19.4f * u, 12f * u, 20.8f * u)
            cubicTo(7.6f * u, 19.4f * u, 4.6f * u, 16.2f * u, 4.6f * u, 11.4f * u)
            lineTo(4.6f * u, 6.2f * u)
            close()
        }
        drawPath(shield, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val check = Path().apply {
            moveTo(8.8f * u, 11.8f * u)
            lineTo(11.2f * u, 14.2f * u)
            lineTo(15.4f * u, 9.6f * u)
        }
        drawPath(check, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ReaderGlyph(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val sw = 1.9f * u
        drawLine(tint, Offset(5f * u, 6.5f * u), Offset(19f * u, 6.5f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(5f * u, 11f * u), Offset(19f * u, 11f * u), sw, StrokeCap.Round)
        drawLine(tint, Offset(5f * u, 15.5f * u), Offset(14f * u, 15.5f * u), sw, StrokeCap.Round)
    }
}
