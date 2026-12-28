package com.zenkit.browser.domain

/** 书签。 */
data class Bookmark(
    val id: String,
    val title: String,
    val url: String,
    val createdAt: Long,
)
