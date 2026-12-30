package com.zenkit.browser.ui

import com.zenkit.browser.R
import com.zenkit.browser.domain.BlockCategory
import com.zenkit.browser.domain.BrowserFontSize
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.domain.HttpsPolicy
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.ThemeMode
import com.zenkit.browser.session.ReaderBackground
import com.zenkit.browser.session.ReaderLineSpacing

/** 领域枚举到中文文案资源的映射，UI 与提示共用。 */
fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

fun SearchEngine.labelRes(): Int = when (this) {
    SearchEngine.BAIDU -> R.string.engine_baidu
    SearchEngine.BING -> R.string.engine_bing
    SearchEngine.GOOGLE -> R.string.engine_google
    SearchEngine.SOGOU -> R.string.engine_sogou
}

fun BrowserFontSize.labelRes(): Int = when (this) {
    BrowserFontSize.SMALL -> R.string.font_small
    BrowserFontSize.NORMAL -> R.string.font_standard
    BrowserFontSize.LARGE -> R.string.font_large
    BrowserFontSize.HUGE -> R.string.font_xlarge
}

fun DownloadStatus.labelRes(): Int = when (this) {
    DownloadStatus.PENDING -> R.string.download_status_pending
    DownloadStatus.RUNNING -> R.string.download_status_running
    DownloadStatus.PAUSED -> R.string.download_status_paused
    DownloadStatus.SUCCESSFUL -> R.string.download_status_successful
    DownloadStatus.FAILED -> R.string.download_status_failed
    DownloadStatus.UNKNOWN -> R.string.download_status_unknown
}

fun BlockCategory.labelRes(): Int = when (this) {
    BlockCategory.ADVERTISING -> R.string.privacy_category_advertising
    BlockCategory.ANALYTICS -> R.string.privacy_category_analytics
    BlockCategory.TRACKING -> R.string.privacy_category_tracking
    BlockCategory.SOCIAL -> R.string.privacy_category_social
}

fun ReaderBackground.labelRes(): Int = when (this) {
    ReaderBackground.LIGHT -> R.string.reader_bg_light
    ReaderBackground.PAPER -> R.string.reader_bg_paper
    ReaderBackground.DARK -> R.string.reader_bg_dark
}

fun ReaderLineSpacing.labelRes(): Int = when (this) {
    ReaderLineSpacing.COMPACT -> R.string.reader_spacing_compact
    ReaderLineSpacing.NORMAL -> R.string.reader_spacing_normal
    ReaderLineSpacing.RELAXED -> R.string.reader_spacing_relaxed
}

fun HttpsPolicy.labelRes(): Int = when (this) {
    HttpsPolicy.OFF -> R.string.https_off
    HttpsPolicy.PREFER -> R.string.https_prefer
    HttpsPolicy.ONLY -> R.string.https_only
}

/** 下载大小展示：1.2 MB / 512 KB 等。 */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = 1024.0
    return when {
        bytes < kb -> "$bytes B"
        bytes < kb * kb -> "%.1f KB".format(bytes / kb)
        bytes < kb * kb * kb -> "%.1f MB".format(bytes / (kb * kb))
        else -> "%.2f GB".format(bytes / (kb * kb * kb))
    }
}
