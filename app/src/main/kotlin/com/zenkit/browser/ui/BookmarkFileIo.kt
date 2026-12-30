package com.zenkit.browser.ui

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream

/** 导入书签 HTML 文件的大小上限（5 MB），避免恶意或超大文件占用内存。 */
const val MAX_BOOKMARK_FILE_BYTES = 5 * 1024 * 1024

/**
 * 通过 SAF `content://` URI 读取书签 HTML 文件，按 UTF-8 解码并去掉 BOM。
 * 读取失败、流为空或超过 [MAX_BOOKMARK_FILE_BYTES] 时返回 null。
 */
fun readBookmarkHtml(context: Context, uri: Uri): String? = runCatching {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    input.use { stream ->
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(chunk)
            if (read < 0) break
            total += read
            if (total > MAX_BOOKMARK_FILE_BYTES) return null
            output.write(chunk, 0, read)
        }
        output.toByteArray().toString(Charsets.UTF_8).removePrefix("\uFEFF")
    }
}.getOrNull()

/** 通过 SAF `content://` URI 写入书签 HTML 文件（UTF-8）；成功返回 true。 */
fun writeBookmarkHtml(context: Context, uri: Uri, html: String): Boolean = runCatching {
    val output = openTruncating(context, uri) ?: return false
    output.use { stream ->
        stream.write(html.toByteArray(Charsets.UTF_8))
        stream.flush()
    }
    true
}.getOrDefault(false)

private fun openTruncating(context: Context, uri: Uri) =
    runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
        ?: context.contentResolver.openOutputStream(uri, "w")
