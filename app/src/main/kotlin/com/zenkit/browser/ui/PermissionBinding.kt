package com.zenkit.browser.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.browser.R
import com.zenkit.browser.domain.PagePermissionRequest
import com.zenkit.browser.domain.PagePermissionType
import com.zenkit.browser.ui.components.BrowserHaptic
import com.zenkit.browser.ui.components.rememberBrowserHaptics
import com.zenkit.browser.ui.theme.BrowserDesign
import com.zenkit.browser.ui.theme.BrowserPillShape

/**
 * 网页权限请求（摄像头 / 麦克风 / 定位等）的应用内弹窗绑定。
 *
 * 用户点「允许」后先按权限类型向系统申请运行时权限（CAMERA / RECORD_AUDIO / 位置），
 * 系统授权成功后回传允许；系统弹窗被拒绝或取消时回传拒绝并提示。
 */
@Composable
fun BindWebPermissionPrompt(
    request: PagePermissionRequest?,
    onRespond: (allow: Boolean, systemDenied: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var pendingTypes by remember { mutableStateOf<List<PagePermissionType>>(emptyList()) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val types = pendingTypes
        pendingTypes = emptyList()
        val granted = types.isNotEmpty() && types.all { type -> isTypeGranted(type, result) }
        onRespond(granted, !granted)
    }
    val current = request ?: return
    PagePermissionDialog(
        request = current,
        onDeny = { onRespond(false, false) },
        onAllow = {
            val missing = requiredSystemPermissions(current.types)
                .filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            if (missing.isEmpty()) {
                onRespond(true, false)
            } else {
                pendingTypes = current.types
                try {
                    launcher.launch(missing.toTypedArray())
                } catch (_: Exception) {
                    pendingTypes = emptyList()
                    onRespond(false, true)
                }
            }
        },
    )
}

/** 按权限类型计算需要向系统申请的运行时权限。 */
internal fun requiredSystemPermissions(types: List<PagePermissionType>): List<String> = buildList {
    types.forEach { type ->
        when (type) {
            PagePermissionType.CAMERA -> add(Manifest.permission.CAMERA)
            PagePermissionType.MICROPHONE -> add(Manifest.permission.RECORD_AUDIO)
            PagePermissionType.LOCATION -> {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            PagePermissionType.OTHER -> Unit
        }
    }
}.distinct()

/** 单类权限是否已由系统授予：定位允许精确或大致任一即可。 */
internal fun isTypeGranted(type: PagePermissionType, result: Map<String, Boolean>): Boolean = when (type) {
    PagePermissionType.CAMERA -> result[Manifest.permission.CAMERA] == true
    PagePermissionType.MICROPHONE -> result[Manifest.permission.RECORD_AUDIO] == true
    PagePermissionType.LOCATION ->
        result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    PagePermissionType.OTHER -> true
}

@Composable
private fun PagePermissionDialog(
    request: PagePermissionRequest,
    onDeny: () -> Unit,
    onAllow: () -> Unit,
) {
    val palette = BrowserDesign.palette
    val haptics = rememberBrowserHaptics()
    val typeLabels = request.types.distinct().map { permissionLabel(it) }.joinToString("、")
    AlertDialog(
        onDismissRequest = {
            haptics(BrowserHaptic.REJECT)
            onDeny()
        },
        containerColor = palette.card,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.permission_request_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.permission_request_message, request.origin, typeLabels),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.permission_request_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics(BrowserHaptic.CONFIRM)
                    onAllow()
                },
                shape = BrowserPillShape,
            ) {
                Text(text = stringResource(R.string.permission_allow))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics(BrowserHaptic.REJECT)
                    onDeny()
                },
                shape = BrowserPillShape,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.mutedText),
            ) {
                Text(text = stringResource(R.string.permission_deny))
            }
        },
    )
}

@Composable
private fun permissionLabel(type: PagePermissionType): String = stringResource(
    when (type) {
        PagePermissionType.CAMERA -> R.string.permission_type_camera
        PagePermissionType.MICROPHONE -> R.string.permission_type_microphone
        PagePermissionType.LOCATION -> R.string.permission_type_location
        PagePermissionType.OTHER -> R.string.permission_type_other
    },
)
