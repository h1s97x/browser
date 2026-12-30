package com.zenkit.browser.domain

/** 阅读模式背景配色（浅色 / 纸张 / 深色，深色主题下各界面自动取对应暗色变体）。 */
enum class ReaderBackground(val key: String) {
    LIGHT("light"),
    PAPER("paper"),
    DARK("dark"),
    ;

    companion object {
        fun fromKey(key: String?): ReaderBackground = entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

/** 阅读模式行距档位。 */
enum class ReaderLineSpacing(val key: String, val factor: Float) {
    COMPACT("compact", 1.45f),
    NORMAL("normal", 1.7f),
    RELAXED("relaxed", 2.0f),
    ;

    companion object {
        fun fromKey(key: String?): ReaderLineSpacing = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}
