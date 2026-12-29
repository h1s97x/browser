package com.zenkit.browser.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.zenkit.browser.domain.UploadMimeTypes
import com.zenkit.browser.web.BrowserFileChooser
import com.zenkit.browser.web.BrowserWebController

/**
 * 把系统文件选择器（SAF `ACTION_GET_CONTENT`）绑定到 WebView 的 `<input type="file">`。
 *
 * 通过 SAF 选取文件不需要存储权限；用户取消或返回后自动把结果（或 null）回传给 WebView。
 * 离开主界面时自动解绑并取消未完成的请求。
 */
@Composable
fun BindWebFileChooser(webController: BrowserWebController) {
    val pending = remember { mutableStateOf<((List<Uri>?) -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = pending.value
        pending.value = null
        callback?.invoke(collectChosenUris(result.resultCode, result.data))
    }
    DisposableEffect(webController) {
        val chooser = BrowserFileChooser { params, onResult ->
            // 同一时间只允许一个选择请求：旧的请求先取消
            pending.value?.invoke(null)
            pending.value = onResult
            val intent = buildFileChooserIntent(
                acceptTypes = params.acceptTypes?.toList().orEmpty(),
                allowMultiple = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE,
            )
            try {
                launcher.launch(intent)
            } catch (_: Exception) {
                // 无可用文件选择器或界面不在前台：按取消处理
                pending.value = null
                onResult(null)
            }
        }
        webController.setFileChooser(chooser)
        onDispose {
            webController.setFileChooser(null)
            pending.value?.invoke(null)
            pending.value = null
        }
    }
}

/** 从 SAF 返回结果中取出选中的 URI（兼容单选 `data` 与多选 `clipData`）。 */
private fun collectChosenUris(resultCode: Int, data: Intent?): List<Uri>? {
    if (resultCode != Activity.RESULT_OK || data == null) return null
    val uris = mutableListOf<Uri>()
    val clip = data.clipData
    if (clip != null) {
        for (i in 0 until clip.itemCount) {
            clip.getItemAt(i)?.uri?.let { uris += it }
        }
    } else {
        data.data?.let { uris += it }
    }
    return uris.takeIf { it.isNotEmpty() }
}

/** 根据网页 `<input accept / multiple>` 构造 `ACTION_GET_CONTENT` 选择意图。 */
private fun buildFileChooserIntent(acceptTypes: List<String>, allowMultiple: Boolean): Intent {
    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        if (allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
    }
    val (mime, extraMimes) = UploadMimeTypes.resolve(acceptTypes)
    intent.type = mime
    if (extraMimes.isNotEmpty()) {
        intent.putExtra(Intent.EXTRA_MIME_TYPES, extraMimes.toTypedArray())
    }
    return intent
}
