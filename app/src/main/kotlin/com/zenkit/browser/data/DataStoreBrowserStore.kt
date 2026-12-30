package com.zenkit.browser.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenkit.browser.domain.Bookmark
import com.zenkit.browser.domain.BrowserSettings
import com.zenkit.browser.domain.BrowserStateCodec
import com.zenkit.browser.domain.DefaultShortcuts
import com.zenkit.browser.domain.HistoryEntry
import com.zenkit.browser.domain.HttpsPolicy
import com.zenkit.browser.domain.PrivacyStorage
import com.zenkit.browser.domain.ReaderBackground
import com.zenkit.browser.domain.ReaderLineSpacing
import com.zenkit.browser.domain.RecentlyClosedTab
import com.zenkit.browser.domain.SavedTab
import com.zenkit.browser.domain.SearchEngine
import com.zenkit.browser.domain.Shortcut
import com.zenkit.browser.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.browserPreferences by preferencesDataStore(name = "browser_prefs")

/** 基于 DataStore Preferences 的本地存储；所有写入经 read-modify-write 在 edit 事务内完成。 */
class DataStoreBrowserStore(context: Context) : BrowserStore {

    private val appContext = context.applicationContext

    override val state: Flow<BrowserStoreState> = appContext.browserPreferences.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toStoreState() }

    override suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        appContext.browserPreferences.edit { prefs ->
            val next = transform(prefs.toStoreState().settings)
            prefs[Keys.HOMEPAGE] = next.homepage
            prefs[Keys.SEARCH_ENGINE] = next.searchEngine.key
            prefs[Keys.FONT_SCALE] = next.fontScalePercent
            prefs[Keys.THEME_MODE] = next.themeMode.key
            prefs[Keys.BLOCKING_ENABLED] = next.blockingEnabled
            prefs[Keys.HTTPS_POLICY] = next.httpsPolicy.key
            prefs[Keys.CONFIRM_EXTERNAL_LINKS] = next.confirmExternalLinks
            prefs[Keys.CONFIRM_DOWNLOADS] = next.confirmDownloads
            prefs[Keys.READER_FONT_INDEX] = next.readerFontIndex
            prefs[Keys.READER_BACKGROUND] = next.readerBackground.key
            prefs[Keys.READER_LINE_SPACING] = next.readerLineSpacing.key
        }
    }

    override suspend fun updateShortcuts(transform: (List<Shortcut>) -> List<Shortcut>) {
        appContext.browserPreferences.edit { prefs ->
            val current = prefs.readShortcuts()
            prefs[Keys.SHORTCUTS] = BrowserStateCodec.encodeShortcuts(transform(current))
        }
    }

    override suspend fun updateBookmarks(transform: (List<Bookmark>) -> List<Bookmark>) {
        appContext.browserPreferences.edit { prefs ->
            val current = BrowserStateCodec.decodeBookmarks(prefs[Keys.BOOKMARKS])
            prefs[Keys.BOOKMARKS] = BrowserStateCodec.encodeBookmarks(transform(current))
        }
    }

    override suspend fun updateHistory(transform: (List<HistoryEntry>) -> List<HistoryEntry>) {
        appContext.browserPreferences.edit { prefs ->
            val current = BrowserStateCodec.decodeHistory(prefs[Keys.HISTORY])
            prefs[Keys.HISTORY] = BrowserStateCodec.encodeHistory(transform(current))
        }
    }

    override suspend fun updateTabs(tabs: List<SavedTab>, currentIndex: Int) {
        appContext.browserPreferences.edit { prefs ->
            prefs[Keys.TABS] = BrowserStateCodec.encodeTabs(tabs)
            prefs[Keys.TABS_CURRENT_INDEX] = currentIndex.coerceAtLeast(0)
        }
    }

    override suspend fun updateRecentlyClosed(items: List<RecentlyClosedTab>) {
        appContext.browserPreferences.edit { prefs ->
            prefs[Keys.RECENTLY_CLOSED] = BrowserStateCodec.encodeRecentlyClosed(items)
        }
    }

    override suspend fun updatePrivacy(transform: (PrivacyStorage) -> PrivacyStorage) {
        appContext.browserPreferences.edit { prefs ->
            val next = transform(prefs.readPrivacy())
            prefs[Keys.PRIVACY_ALLOWED_SITES] = next.allowedSites.sorted().joinToString("\n")
            prefs[Keys.PRIVACY_TOTAL_BLOCKED] = next.totalBlocked.coerceAtLeast(0L)
        }
    }

    private fun Preferences.readPrivacy(): PrivacyStorage = PrivacyStorage(
        allowedSites = this[Keys.PRIVACY_ALLOWED_SITES].orEmpty()
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet(),
        totalBlocked = this[Keys.PRIVACY_TOTAL_BLOCKED] ?: 0L,
    )

    private fun Preferences.readShortcuts(): List<Shortcut> =
        this[Keys.SHORTCUTS]?.let { BrowserStateCodec.decodeShortcuts(it) } ?: DefaultShortcuts.items

    private fun Preferences.toStoreState(): BrowserStoreState = BrowserStoreState(
        settings = BrowserSettings(
            homepage = this[Keys.HOMEPAGE] ?: "",
            searchEngine = SearchEngine.fromKey(this[Keys.SEARCH_ENGINE]),
            fontScalePercent = this[Keys.FONT_SCALE] ?: BrowserSettings().fontScalePercent,
            themeMode = ThemeMode.fromKey(this[Keys.THEME_MODE]),
            blockingEnabled = this[Keys.BLOCKING_ENABLED] ?: true,
            httpsPolicy = HttpsPolicy.fromKey(this[Keys.HTTPS_POLICY]),
            confirmExternalLinks = this[Keys.CONFIRM_EXTERNAL_LINKS] ?: false,
            confirmDownloads = this[Keys.CONFIRM_DOWNLOADS] ?: false,
            readerFontIndex = this[Keys.READER_FONT_INDEX] ?: 1,
            readerBackground = ReaderBackground.fromKey(this[Keys.READER_BACKGROUND]),
            readerLineSpacing = ReaderLineSpacing.fromKey(this[Keys.READER_LINE_SPACING]),
        ),
        shortcuts = readShortcuts(),
        bookmarks = BrowserStateCodec.decodeBookmarks(this[Keys.BOOKMARKS]),
        history = BrowserStateCodec.decodeHistory(this[Keys.HISTORY]),
        tabs = BrowserStateCodec.decodeTabs(this[Keys.TABS]),
        currentTabIndex = this[Keys.TABS_CURRENT_INDEX] ?: 0,
        recentlyClosed = BrowserStateCodec.decodeRecentlyClosed(this[Keys.RECENTLY_CLOSED]),
        privacy = readPrivacy(),
        loaded = true,
    )

    private object Keys {
        val HOMEPAGE = stringPreferencesKey("settings_homepage")
        val SEARCH_ENGINE = stringPreferencesKey("settings_search_engine")
        val FONT_SCALE = intPreferencesKey("settings_font_scale")
        val THEME_MODE = stringPreferencesKey("settings_theme_mode")
        val SHORTCUTS = stringPreferencesKey("shortcuts")
        val BOOKMARKS = stringPreferencesKey("bookmarks")
        val HISTORY = stringPreferencesKey("history")
        val TABS = stringPreferencesKey("tabs")
        val TABS_CURRENT_INDEX = intPreferencesKey("tabs_current_index")
        val RECENTLY_CLOSED = stringPreferencesKey("recently_closed")
        val BLOCKING_ENABLED = booleanPreferencesKey("settings_blocking_enabled")
        val HTTPS_POLICY = stringPreferencesKey("settings_https_policy")
        val CONFIRM_EXTERNAL_LINKS = booleanPreferencesKey("settings_confirm_external_links")
        val CONFIRM_DOWNLOADS = booleanPreferencesKey("settings_confirm_downloads")
        val READER_FONT_INDEX = intPreferencesKey("settings_reader_font_index")
        val READER_BACKGROUND = stringPreferencesKey("settings_reader_background")
        val READER_LINE_SPACING = stringPreferencesKey("settings_reader_line_spacing")
        val PRIVACY_ALLOWED_SITES = stringPreferencesKey("privacy_allowed_sites")
        val PRIVACY_TOTAL_BLOCKED = longPreferencesKey("privacy_total_blocked")
    }
}
