package com.zenkit.browser.domain

import java.io.ByteArrayOutputStream
import java.util.Base64

/** 一条由网页内容直接生成（`data:` / `blob:`）的待保存文件。 */
class InlineDownload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
)

/** `data:` / `blob:` 内联下载的公共常量与文件名推断（纯 Kotlin，便于 JVM 单测）。 */
object InlineDownloads {
    /** 单次内联下载允许的最大字节数（内容需整体读入内存）。 */
    const val MAX_BYTES: Int = 32 * 1024 * 1024
    const val TOO_LARGE_MESSAGE = "文件过大，暂不支持保存超过 32 MB 的文件"
    const val PARSE_ERROR_MESSAGE = "无法解析 data: 链接"

    private val MIME_EXTENSIONS = mapOf(
        "text/plain" to "txt",
        "text/html" to "html",
        "text/css" to "css",
        "text/csv" to "csv",
        "text/javascript" to "js",
        "application/javascript" to "js",
        "application/json" to "json",
        "application/xml" to "xml",
        "text/xml" to "xml",
        "application/pdf" to "pdf",
        "application/zip" to "zip",
        "application/octet-stream" to "bin",
        "image/png" to "png",
        "image/jpeg" to "jpg",
        "image/gif" to "gif",
        "image/webp" to "webp",
        "image/svg+xml" to "svg",
        "image/bmp" to "bmp",
        "audio/mpeg" to "mp3",
        "audio/mp4" to "m4a",
        "audio/ogg" to "ogg",
        "audio/wav" to "wav",
        "audio/webm" to "weba",
        "video/mp4" to "mp4",
        "video/webm" to "webm",
    )

    /** 规范化 MIME：去掉参数并转小写；非法时回退到 [fallback]。 */
    fun normalizeMime(raw: String?, fallback: String = "application/octet-stream"): String {
        val mime = raw.orEmpty().trim().substringBefore(';').trim().lowercase()
        return if (mime.contains('/') && !mime.startsWith('/') && !mime.endsWith('/')) mime else fallback
    }

    /** 按 MIME 推断扩展名，未知类型返回 `bin`。 */
    fun extensionFor(mime: String?): String =
        MIME_EXTENSIONS[normalizeMime(mime)] ?: "bin"

    /** 清洗文件名：去除路径与不可见控制字符，限制长度；空名或 `.` / `..` 返回 null。 */
    fun sanitizeFileName(raw: String?): String? {
        val cleaned = raw.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .filter { it >= ' ' && it != '\u007f' }
            .trim()
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") return null
        return if (cleaned.length > 80) cleaned.take(80) else cleaned
    }

    /** 从 `Content-Disposition` 中解析文件名（优先 `filename*`，其次 quoted / 普通 `filename=`）。 */
    fun parseContentDispositionFileName(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val extended = Regex("filename\\*\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE)
            .find(disposition)?.groupValues?.get(1)?.trim()?.trim('"')
        if (!extended.isNullOrEmpty()) {
            val parts = extended.split('\'')
            val encoded = if (parts.size >= 3) parts.drop(2).joinToString("'") else extended
            val decoded = percentDecode(encoded).toString(Charsets.UTF_8)
            sanitizeFileName(decoded)?.let { return it }
        }
        val quoted = Regex("filename\\s*=\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE)
            .find(disposition)?.groupValues?.get(1)
        sanitizeFileName(quoted)?.let { return it }
        val plain = Regex("filename\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE)
            .find(disposition)?.groupValues?.get(1)?.trim()?.trim('"')
        return sanitizeFileName(plain)
    }

    /** 推断保存文件名：优先 Content-Disposition，否则 `download.<mime 扩展名>`。 */
    fun guessFileName(contentDisposition: String?, mimeType: String?): String =
        sanitizeFileName(parseContentDispositionFileName(contentDisposition))
            ?: "download.${extensionFor(mimeType)}"

    /** 百分号解码为原始字节；非法转义序列按字面字节保留，`+` 不转空格。 */
    fun percentDecode(input: String): ByteArray {
        val src = input.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream(src.size)
        var i = 0
        while (i < src.size) {
            val b = src[i].toInt() and 0xff
            if (b == '%'.code && i + 2 < src.size) {
                val hi = hexValue(src[i + 1].toInt() and 0xff)
                val lo = hexValue(src[i + 2].toInt() and 0xff)
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            out.write(b)
            i++
        }
        return out.toByteArray()
    }

    private fun hexValue(c: Int): Int = when (c) {
        in '0'.code..'9'.code -> c - '0'.code
        in 'a'.code..'f'.code -> c - 'a'.code + 10
        in 'A'.code..'F'.code -> c - 'A'.code + 10
        else -> -1
    }
}

/**
 * RFC 2397 `data:` 链接解析器：支持 `;base64` 与非 base64 的百分号编码载荷，
 * 输出推断后的文件名、MIME 与原始字节；解析失败或超过 [InlineDownloads.MAX_BYTES] 返回错误提示。
 */
object DataUrlParser {
    sealed interface Result {
        data class Ok(val download: InlineDownload) : Result
        data class Error(val message: String) : Result
    }

    fun parse(
        url: String,
        contentDisposition: String? = null,
        fallbackMimeType: String? = null,
        maxBytes: Int = InlineDownloads.MAX_BYTES,
    ): Result {
        val trimmed = url.trim()
        if (!trimmed.startsWith("data:", ignoreCase = true)) {
            return Result.Error(InlineDownloads.PARSE_ERROR_MESSAGE)
        }
        val comma = trimmed.indexOf(',')
        if (comma < 0) return Result.Error(InlineDownloads.PARSE_ERROR_MESSAGE)
        val header = trimmed.substring("data:".length, comma)
        val payload = trimmed.substring(comma + 1)

        var isBase64 = false
        var headerMime = ""
        header.split(';').forEachIndexed { index, part ->
            val token = part.trim()
            when {
                token.equals("base64", ignoreCase = true) -> isBase64 = true
                index == 0 && token.contains('/') -> headerMime = token.lowercase()
            }
        }
        val mime = when {
            headerMime.isNotEmpty() -> headerMime
            !fallbackMimeType.isNullOrBlank() -> InlineDownloads.normalizeMime(fallbackMimeType, "text/plain")
            else -> "text/plain"
        }

        if (isBase64 && payload.length.toLong() > (maxBytes.toLong() * 4 / 3) + 8) {
            return Result.Error(InlineDownloads.TOO_LARGE_MESSAGE)
        }
        val bytes = try {
            val decoded = InlineDownloads.percentDecode(payload)
            if (isBase64) {
                val compact = String(decoded, Charsets.US_ASCII).filterNot { it.isWhitespace() }
                Base64.getDecoder().decode(compact)
            } else {
                decoded
            }
        } catch (_: IllegalArgumentException) {
            return Result.Error(InlineDownloads.PARSE_ERROR_MESSAGE)
        }
        if (bytes.size > maxBytes) {
            return Result.Error(InlineDownloads.TOO_LARGE_MESSAGE)
        }
        val fileName = InlineDownloads.guessFileName(contentDisposition, mime)
        return Result.Ok(InlineDownload(fileName = fileName, mimeType = mime, bytes = bytes))
    }
}
