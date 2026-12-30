package com.zenkit.browser.data

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.zenkit.browser.domain.BrowserStateCodec
import com.zenkit.browser.domain.DownloadFinished
import com.zenkit.browser.domain.DownloadItem
import com.zenkit.browser.domain.DownloadStatus
import com.zenkit.browser.domain.DownloadUrls
import com.zenkit.browser.domain.InlineDownloads
import java.io.File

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

    /**
     * 保存内联下载（`data:` / `blob:`）的字节内容到本机「下载」目录；
     * 成功返回记录 ID（负数，与系统下载 ID 区分），失败返回 null。
     */
    fun saveInline(fileName: String, mimeType: String, bytes: ByteArray): Long? = null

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
        val items = mutableListOf<DownloadItem>()
        val ids = trackedIds()
        if (ids.isNotEmpty()) {
            val cursor = try {
                manager.query(DownloadManager.Query().setFilterById(*ids.toLongArray()))
            } catch (_: Exception) {
                null
            }
            cursor?.use { c ->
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
        }
        localRecords().forEach { record ->
            items += DownloadItem(
                id = record.id,
                fileName = record.fileName,
                url = record.uri,
                status = DownloadStatus.SUCCESSFUL.systemValue,
                bytesDownloaded = record.size,
                totalBytes = record.size,
                localUri = record.uri,
            )
        }
        return items.sortedByDescending { it.id }
    }

    override fun remove(id: Long) {
        if (id < 0L) {
            val record = localRecords().firstOrNull { it.id == id } ?: return
            deleteLocalFile(record)
            saveLocalRecords(localRecords().filterNot { it.id == id })
            return
        }
        try {
            manager.remove(id)
        } catch (_: Exception) {
            // 系统已清理该记录，忽略
        }
        forgetId(id)
    }

    override fun open(id: Long): Boolean {
        if (id < 0L) return openLocalFile(id)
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

    override fun saveInline(fileName: String, mimeType: String, bytes: ByteArray): Long? {
        val safeMime = InlineDownloads.normalizeMime(mimeType)
        val safeName = InlineDownloads.sanitizeFileName(fileName)
            ?: InlineDownloads.guessFileName(null, safeMime)
        return try {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToMediaStore(safeName, safeMime, bytes)
            } else {
                saveToAppDownloads(safeName, bytes)
            } ?: return null
            val record = LocalDownloadRecord(
                id = nextLocalDownloadId(),
                fileName = safeName,
                mimeType = safeMime,
                uri = uri.toString(),
                size = bytes.size.toLong(),
            )
            saveLocalRecords(localRecords() + record)
            record.id
        } catch (_: Exception) {
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(name: String, mime: String, bytes: ByteArray): Uri? {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            val stream = resolver.openOutputStream(uri) ?: throw IllegalStateException("无法打开输出流")
            stream.use { it.write(bytes) }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    /** Android 8–9（API 26–28）没有免存储权限的公共下载目录写入，保存到应用专属目录并通过 FileProvider 分享。 */
    private fun saveToAppDownloads(name: String, bytes: ByteArray): Uri? {
        val dir = downloadsDir()
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = uniqueFile(dir, name)
        target.writeBytes(bytes)
        val authority = "${appContext.packageName}.fileprovider"
        return FileProvider.getUriForFile(appContext, authority, target)
    }

    private fun downloadsDir(): File =
        appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(appContext.filesDir, "downloads")

    private fun uniqueFile(dir: File, name: String): File {
        val first = File(dir, name)
        if (!first.exists()) return first
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = File(dir, "$base ($index)$ext")
            if (!candidate.exists()) return candidate
            index++
        }
    }

    private fun openLocalFile(id: Long): Boolean {
        val record = localRecords().firstOrNull { it.id == id } ?: return false
        val uri = Uri.parse(record.uri)
        val mime = record.mimeType.ifBlank { null } ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(record.fileName.substringAfterLast('.', "").lowercase())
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

    private fun deleteLocalFile(record: LocalDownloadRecord) {
        val uri = Uri.parse(record.uri)
        val deleted = runCatching {
            if (appContext.contentResolver.delete(uri, null, null) > 0) true else false
        }.getOrDefault(false)
        if (deleted) return
        val dir = downloadsDir()
        runCatching {
            File(dir, record.fileName).delete()
            // 同名冲突时保存为 “name (1).ext”，按前缀清理兜底
            val dot = record.fileName.lastIndexOf('.')
            val base = if (dot > 0) record.fileName.substring(0, dot) else record.fileName
            dir.listFiles()?.filter { it.name.startsWith("$base (") }?.forEach { it.delete() }
        }
    }

    private fun localRecords(): List<LocalDownloadRecord> {
        val raw = tracker.getString(KEY_LOCAL_RECORDS, null) ?: return emptyList()
        val lines = raw.split('\n').map { it.trimEnd('\r') }
        if (lines.firstOrNull() != RECORD_VERSION) return emptyList()
        return lines.drop(1).mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val fields = line.split('|').map { BrowserStateCodec.unescape(it) }
            if (fields.size != 5) return@mapNotNull null
            val id = fields[0].toLongOrNull() ?: return@mapNotNull null
            LocalDownloadRecord(id, fields[1], fields[2], fields[3], fields[4].toLongOrNull() ?: 0L)
        }
    }

    private fun saveLocalRecords(records: List<LocalDownloadRecord>) {
        val lines = records.map { record ->
            listOf(
                record.id.toString(),
                record.fileName,
                record.mimeType,
                record.uri,
                record.size.toString(),
            ).joinToString("|") { BrowserStateCodec.escape(it) }
        }
        val encoded = (listOf(RECORD_VERSION) + lines).joinToString("\n")
        tracker.edit().putString(KEY_LOCAL_RECORDS, encoded).apply()
    }

    private fun nextLocalDownloadId(): Long {
        val seq = tracker.getInt(KEY_LOCAL_SEQ, 0) + 1
        tracker.edit().putInt(KEY_LOCAL_SEQ, seq).apply()
        return -seq.toLong()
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

    private data class LocalDownloadRecord(
        val id: Long,
        val fileName: String,
        val mimeType: String,
        val uri: String,
        val size: Long,
    )

    private companion object {
        const val KEY_IDS = "enqueued_ids"
        const val KEY_LOCAL_RECORDS = "local_records"
        const val KEY_LOCAL_SEQ = "local_seq"
        const val RECORD_VERSION = "v1"
    }
}
