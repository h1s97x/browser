package com.zenkit.browser.data

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.zenkit.browser.domain.DownloadFinished
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.domain.DownloadUrls

/** 下载能力抽象，便于在 ViewModel 单测中替换为假实现。 */
interface Downloader {
    /** 入队下载，成功返回系统下载 ID；不支持或失败返回 null。 */
    fun enqueue(
        url: String,
        userAgent: String?,
        cookie: String?,
        contentDisposition: String?,
        mimeType: String?,
    ): Long?

    /** 按入队时间倒序返回本应用发起过的下载。 */
    fun list(): List<DownloadItem>

    /** 取消/移除下载记录。 */
    fun remove(id: Long)

    /** 用系统查看器打开已完成的文件，返回是否成功发起。 */
    fun open(id: Long): Boolean

    /** 本应用发起的下载结束（成功或失败）时回调；传 null 取消监听。 */
    fun setOnDownloadFinished(listener: ((DownloadFinished) -> Unit)?) = Unit
}

/**
 * 基于系统 DownloadManager 的下载实现：文件保存到公共「下载」目录，
 * 仅跟踪本应用入队的下载 ID（记录在私有 SharedPreferences）。
 */
class SystemDownloader(context: Context) : Downloader {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val tracker = appContext.getSharedPreferences("browser_downloads", Context.MODE_PRIVATE)
    private var finishListener: ((DownloadFinished) -> Unit)? = null

    /** 应用级单例随进程存活，只注册一次，不注销。 */
    private val completeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val listener = finishListener ?: return
            notifyFinished(listener, intent)
        }
    }

    init {
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(completeReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(completeReceiver, filter)
            }
        } catch (_: Exception) {
            // 注册失败只会失去应用内完成提示，不影响系统下载与系统通知
        }
    }

    override fun setOnDownloadFinished(listener: ((DownloadFinished) -> Unit)?) {
        finishListener = listener
    }

    /** 只对本应用入队过的下载回调，读取文件名与最终状态后交给监听者。 */
    private fun notifyFinished(listener: (DownloadFinished) -> Unit, intent: Intent) {
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (id <= 0L || id !in trackedIds()) return
        val cursor = try {
            manager.query(DownloadManager.Query().setFilterById(id))
        } catch (_: Exception) {
            return
        }
        var fileName = ""
        var successful = false
        cursor.use { c ->
            if (!c.moveToFirst()) return
            fileName = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)).orEmpty()
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            successful = status == DownloadManager.STATUS_SUCCESSFUL
        }
        listener(DownloadFinished(id = id, fileName = fileName, successful = successful))
    }

    override fun enqueue(
        url: String,
        userAgent: String?,
        cookie: String?,
        contentDisposition: String?,
        mimeType: String?,
    ): Long? {
        val target = url.trim()
        if (!DownloadUrls.isSupported(target)) return null
        return try {
            val request = DownloadManager.Request(Uri.parse(target))
            val fileName = URLUtil.guessFileName(target, contentDisposition, mimeType)
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            request.setAllowedOverMetered(true)
            request.setAllowedOverRoaming(false)
            if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
            if (!cookie.isNullOrBlank()) request.addRequestHeader("Cookie", cookie)
            if (!mimeType.isNullOrBlank()) request.setMimeType(mimeType)
            val id = manager.enqueue(request)
            rememberId(id)
            id
        } catch (_: Exception) {
            null
        }
    }

    override fun list(): List<DownloadItem> {
        val ids = trackedIds()
        if (ids.isEmpty()) return emptyList()
        val items = mutableListOf<DownloadItem>()
        val cursor = try {
            manager.query(DownloadManager.Query().setFilterById(*ids.toLongArray()))
        } catch (_: Exception) {
            return emptyList()
        }
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                val fileName = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: ""
                val url = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) ?: ""
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val downloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val localUri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                items += DownloadItem(
                    id = id,
                    fileName = fileName,
                    url = url,
                    status = status,
                    bytesDownloaded = downloaded,
                    totalBytes = total,
                    localUri = localUri,
                )
            }
        }
        return items.sortedByDescending { it.id }
    }

    override fun remove(id: Long) {
        try {
            manager.remove(id)
        } catch (_: Exception) {
            // 系统已清理该记录，忽略
        }
        forgetId(id)
    }

    override fun open(id: Long): Boolean {
        val cursor = try {
            manager.query(DownloadManager.Query().setFilterById(id))
        } catch (_: Exception) {
            return false
        }
        val mime: String?
        val status: Int
        cursor.use { c ->
            if (!c.moveToFirst()) return false
            val mimeIndex = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val rawMime = if (mimeIndex >= 0) c.getString(mimeIndex) else null
            val title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)).orEmpty()
            mime = rawMime ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(title.substringAfterLast('.', "").lowercase())
            status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        }
        if (status != DownloadStatus.SUCCESSFUL.systemValue) return false
        // Android 7+ 禁止向其他应用暴露 file:// URI；改用系统下载提供者的 content:// URI 并授予临时读权限
        val uri = try {
            manager.getUriForDownloadedFile(id)
        } catch (_: Exception) {
            null
        } ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime ?: "*/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun rememberId(id: Long) {
        val ids = trackedIds() + id
        tracker.edit().putString(KEY_IDS, ids.joinToString(",")).apply()
    }

    private fun forgetId(id: Long) {
        val ids = trackedIds() - id
        tracker.edit().putString(KEY_IDS, ids.joinToString(",")).apply()
    }

    private fun trackedIds(): List<Long> =
        tracker.getString(KEY_IDS, "")
            .orEmpty()
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }

    private companion object {
        const val KEY_IDS = "enqueued_ids"
    }
}
