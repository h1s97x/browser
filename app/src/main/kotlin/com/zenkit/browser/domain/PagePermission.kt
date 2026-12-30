package com.zenkit.browser.domain

/** 网页可向用户申请的权限类型。 */
enum class PagePermissionType {
    CAMERA,
    MICROPHONE,
    LOCATION,
    OTHER,
}

/** 一次网页权限请求：`origin` 为请求来源站点，`types` 为申请的权限列表。 */
data class PagePermissionRequest(
    val id: String,
    val tabId: String,
    val origin: String,
    val types: List<PagePermissionType>,
)

/** 对 WebView `PermissionRequest.resources` 的处理结论。 */
sealed interface PagePermissionDecision {
    /** 需要弹窗询问用户，携带需申请的权限类型（去重、保持固定顺序）。 */
    data class Prompt(val types: List<PagePermissionType>) : PagePermissionDecision

    /** 无需询问直接允许（仅受保护媒体播放 DRM）。 */
    data object AutoAllow : PagePermissionDecision

    /** 应用不支持的权限，直接拒绝。 */
    data object AutoDeny : PagePermissionDecision
}

/**
 * 网页权限资源分类（纯 Kotlin，便于 JVM 单测）。
 * 资源常量取自 `android.webkit.PermissionRequest.RESOURCE_*` 的字符串值。
 */
object PagePermissions {
    const val RESOURCE_VIDEO_CAPTURE = "android.webkit.resource.VIDEO_CAPTURE"
    const val RESOURCE_AUDIO_CAPTURE = "android.webkit.resource.AUDIO_CAPTURE"
    const val RESOURCE_PROTECTED_MEDIA_ID = "android.webkit.resource.PROTECTED_MEDIA_ID"
    const val RESOURCE_MIDI_SYSEX = "android.webkit.resource.MIDI_SYSEX"

    fun classify(resources: List<String>): PagePermissionDecision {
        val set = resources.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (set.isEmpty()) return PagePermissionDecision.AutoDeny
        val promptTypes = buildList {
            if (RESOURCE_VIDEO_CAPTURE in set) add(PagePermissionType.CAMERA)
            if (RESOURCE_AUDIO_CAPTURE in set) add(PagePermissionType.MICROPHONE)
        }
        if (promptTypes.isNotEmpty()) return PagePermissionDecision.Prompt(promptTypes)
        if (set == setOf(RESOURCE_PROTECTED_MEDIA_ID)) return PagePermissionDecision.AutoAllow
        return PagePermissionDecision.AutoDeny
    }

    /** 把原始地址归一化为 `scheme://host[:port]` 作为来源展示；无法识别时原样返回。 */
    fun originLabel(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return rawUrl
        return CookieSnapshot.cookieUrls(listOf(trimmed)).firstOrNull() ?: trimmed
    }
}
