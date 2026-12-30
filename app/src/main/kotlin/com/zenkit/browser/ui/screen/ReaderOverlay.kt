package com.zenkit.browser.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.browser.R
import com.zenkit.browser.domain.ReaderBlockType
import com.zenkit.browser.domain.WebUrls
import com.zenkit.browser.session.ReaderBackground
import com.zenkit.browser.session.ReaderLineSpacing
import com.zenkit.browser.session.ReaderState
import com.zenkit.browser.ui.components.BackGlyph
import com.zenkit.browser.ui.labelRes

/** 阅读模式独立配色：背景 / 正文 / 次要文字 / 强调 / 分隔线，深色主题下浅色与纸张背景取暗色变体。 */
private class ReaderColors(
    val background: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val divider: Color,
)

private fun readerColors(background: ReaderBackground, darkTheme: Boolean): ReaderColors = when (background) {
    ReaderBackground.LIGHT -> if (darkTheme) {
        ReaderColors(Color(0xFF1F2430), Color(0xFFD8DBE2), Color(0xFF8B93A3), Color(0xFF8FA8D8), Color(0xFF323A4A))
    } else {
        ReaderColors(Color(0xFFFAFAF8), Color(0xFF23262B), Color(0xFF6B7280), Color(0xFF3D5A99), Color(0xFFE3E2DC))
    }

    ReaderBackground.PAPER -> if (darkTheme) {
        ReaderColors(Color(0xFF3D3428), Color(0xFFE8DFC8), Color(0xFFB0A58C), Color(0xFFD8B878), Color(0xFF55493A))
    } else {
        ReaderColors(Color(0xFFF5EEDC), Color(0xFF3D3428), Color(0xFF8A7B62), Color(0xFF8A6D3B), Color(0xFFE0D5BC))
    }

    ReaderBackground.DARK -> ReaderColors(
        Color(0xFF14161C),
        Color(0xFFE6E8EF),
        Color(0xFF9AA0AE),
        Color(0xFF8FA8D8),
        Color(0xFF2A2E38),
    )
}

/**
 * 阅读模式覆盖层：以干净排版展示提取出的正文（原网页未被改动），
 * 顶部退出，底部提供字号、行距与背景调节。
 */
@Composable
fun ReaderOverlay(
    reader: ReaderState,
    darkTheme: Boolean,
    onExit: () -> Unit,
    onAdjustFont: (Int) -> Unit,
    onSetBackground: (ReaderBackground) -> Unit,
    onSetLineSpacing: (ReaderLineSpacing) -> Unit,
) {
    val rp = readerColors(reader.background, darkTheme)
    val fontSize = ReaderState.FONT_SIZES[reader.fontIndex.coerceIn(0, ReaderState.FONT_SIZES.lastIndex)]
    val lineHeight = (fontSize * reader.lineSpacing.factor).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(rp.background),
    ) {
        // ---------- 顶部：退出 + 标题 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onExit) {
                BackGlyph(Modifier.size(16.dp), tint = rp.text)
                Spacer(Modifier.size(4.dp))
                Text(
                    text = stringResource(R.string.reader_exit),
                    style = MaterialTheme.typography.labelLarge,
                    color = rp.text,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(
                    R.string.reader_source,
                    WebUrls.hostOf(reader.article.sourceUrl) ?: reader.article.sourceUrl,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = rp.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(rp.divider))

        // ---------- 正文 ----------
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = reader.article.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = rp.text,
            )
            Spacer(Modifier.height(16.dp))
            reader.article.blocks.forEach { block ->
                when (block.type) {
                    ReaderBlockType.HEADING -> Text(
                        text = block.text,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (fontSize + 3).sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = rp.text,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    )

                    ReaderBlockType.PARAGRAPH -> Text(
                        text = block.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = fontSize.sp,
                            lineHeight = lineHeight,
                        ),
                        color = rp.text,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )

                    ReaderBlockType.QUOTE -> Row(modifier = Modifier.padding(vertical = 8.dp)) {
                        Box(
                            Modifier
                                .width(3.dp)
                                .height((fontSize * 1.5).dp)
                                .background(rp.accent),
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = block.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSize.sp,
                                lineHeight = lineHeight,
                                fontStyle = FontStyle.Italic,
                            ),
                            color = rp.muted,
                        )
                    }

                    ReaderBlockType.LIST_ITEM -> Row(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = fontSize.sp),
                            color = rp.accent,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = block.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSize.sp,
                                lineHeight = lineHeight,
                            ),
                            color = rp.text,
                        )
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        // ---------- 底部：字号 / 行距 / 背景 ----------
        Box(Modifier.fillMaxWidth().height(1.dp).background(rp.divider))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { onAdjustFont(-1) },
                enabled = reader.fontIndex > 0,
            ) {
                Text(
                    text = stringResource(R.string.reader_font_smaller),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (reader.fontIndex > 0) rp.text else rp.muted,
                )
            }
            TextButton(
                onClick = { onAdjustFont(1) },
                enabled = reader.fontIndex < ReaderState.FONT_SIZES.lastIndex,
            ) {
                Text(
                    text = stringResource(R.string.reader_font_larger),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (reader.fontIndex < ReaderState.FONT_SIZES.lastIndex) rp.text else rp.muted,
                )
            }
            Spacer(Modifier.weight(1f))
            val spacings = ReaderLineSpacing.entries
            TextButton(
                onClick = {
                    val next = spacings[(spacings.indexOf(reader.lineSpacing) + 1) % spacings.size]
                    onSetLineSpacing(next)
                },
            ) {
                Text(
                    text = stringResource(R.string.reader_line_spacing) + "·" +
                        stringResource(reader.lineSpacing.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    color = rp.text,
                )
            }
            val backgrounds = ReaderBackground.entries
            TextButton(
                onClick = {
                    val next = backgrounds[(backgrounds.indexOf(reader.background) + 1) % backgrounds.size]
                    onSetBackground(next)
                },
            ) {
                Text(
                    text = stringResource(R.string.reader_background) + "·" +
                        stringResource(reader.background.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    color = rp.text,
                )
            }
        }
    }
}
