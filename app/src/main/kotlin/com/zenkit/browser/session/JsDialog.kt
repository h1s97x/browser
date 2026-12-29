package com.zenkit.browser.session

/** 网页 JavaScript 弹窗类型。 */
enum class JsDialogType { ALERT, CONFIRM, PROMPT }

/**
 * 网页通过 `alert` / `confirm` / `prompt` 弹出的对话框请求。
 * 由 WebView 控制器创建，界面回答后通过 [BrowserViewModel.respondJsDialog] 回传结果。
 */
data class JsDialogRequest(
    val id: String,
    val tabId: String,
    val type: JsDialogType,
    val message: String,
    val defaultValue: String = "",
)
