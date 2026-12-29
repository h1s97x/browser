package com.zenkit.browser.domain

/** 下载状态，[systemValue] 与系统 DownloadManager 的状态常量一一对应。 */
enum class DownloadStatus(val systemValue: Int) {
    PENDING(1),
    RUNNING(2),
    PAUSED(4),
    SUCCESSFUL(8),
    FAILED(16),
    UNKNOWN(0),
    ;

    companion object {
        fun fromSystemStatus(value: Int): DownloadStatus =
            entries.firstOrNull { it.systemValue == value } ?: UNKNOWN
    }
}

/** 单条下载记录（由系统 DownloadManager 查询结果映射而来）。 */
data class DownloadItem(
    val id: Long,
    val fileName: String,
    val url: String,
    val status: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val localUri: String?,
) {
    val downloadStatus: DownloadStatus get() = DownloadStatus.fromSystemStatus(status)

    /** 仅下载中且总大小已知时返回 0..1 的进度。 */
    val progress: Float?
        get() = if (downloadStatus == DownloadStatus.RUNNING && totalBytes > 0) {
            (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
        } else {
            null
        }
}

/** 下载结束通知：系统下载 ID、文件名与是否成功，用于在应用内提示。 */
data class DownloadFinished(
    val id: Long,
    val fileName: String,
    val successful: Boolean,
)

/** 判断链接能否交给系统 DownloadManager 下载。 */
object DownloadUrls {
    fun isSupported(url: String?): Boolean {
        val lower = url?.trim()?.lowercase() ?: return false
        return lower.startsWith("http://") || lower.startsWith("https://")
    }
}
