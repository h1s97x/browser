package com.zenkit.browser.domain

/**
 * 把网页 `<input type="file" accept="...">` 的 accept 列表转换为系统文件选择器可用的 MIME 类型。
 * 纯函数，便于单测；无法识别或未限制时回退为通配 MIME（任意类型）。
 */
object UploadMimeTypes {

    private val EXTENSION_MIME = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "heic" to "image/heic",
        "svg" to "image/svg+xml",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "3gp" to "video/3gpp",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "m4a" to "audio/mp4",
        "flac" to "audio/flac",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "zip" to "application/zip",
        "html" to "text/html",
        "htm" to "text/html",
        "xml" to "application/xml",
    )

    /** 返回 `选择的 type to EXTRA_MIME_TYPES 额外过滤列表`。 */
    fun resolve(acceptTypes: List<String>?): Pair<String, List<String>> {
        val raw = acceptTypes.orEmpty()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        if (raw.isEmpty() || raw.any { it == "*/*" || it == "*" }) return "*/*" to emptyList()
        val mimes = LinkedHashSet<String>()
        for (entry in raw) {
            when {
                entry.contains('/') -> mimes += entry
                entry.startsWith(".") -> EXTENSION_MIME[entry.drop(1)]?.let { mimes += it }
                else -> EXTENSION_MIME[entry]?.let { mimes += it }
            }
        }
        if (mimes.isEmpty()) return "*/*" to emptyList()
        if (mimes.size == 1) return mimes.first() to emptyList()
        return "*/*" to mimes.toList()
    }
}
