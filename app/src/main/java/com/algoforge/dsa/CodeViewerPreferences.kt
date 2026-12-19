package com.algoforge.dsa

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class CodeFramePadding(val label: String, val dpValue: Int) {
    NONE("None", 0),
    COMPACT("Compact", 10),
    STANDARD("Standard", 16),
    ROOMY("Roomy", 22),
}

enum class CodeWindowChrome(val label: String) {
    MAC_DOTS("Window Dots"),
    MINIMAL("Minimal Bar"),
}

data class CodeViewerSettings(
    val themeId: String = "candy",
    val isDark: Boolean = true,
    val showLineNumbers: Boolean = true,
    val lineHighlightingEnabled: Boolean = true,
    val showFrameBackground: Boolean = false,
    val padding: CodeFramePadding = CodeFramePadding.COMPACT,
    val chrome: CodeWindowChrome = CodeWindowChrome.MAC_DOTS,
    val fontSizeSp: Float = 13f,
) {
    val theme: RayCodeTheme get() = RayCodeThemes.byId(themeId)
    val palette: RaySyntaxPalette get() = theme.palette(isDark)
}

private val Context.codeViewerDataStore: DataStore<Preferences> by preferencesDataStore(name = "code_viewer_prefs")

class CodeViewerPrefsStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val IS_DARK = booleanPreferencesKey("is_dark")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val LINE_HIGHLIGHT = booleanPreferencesKey("line_highlight_enabled")
        val SHOW_FRAME_BG = booleanPreferencesKey("show_frame_background")
        val PADDING = stringPreferencesKey("frame_padding")
        val CHROME = stringPreferencesKey("window_chrome")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
    }

    val settings: Flow<CodeViewerSettings> = context.codeViewerDataStore.data.map { prefs ->
        CodeViewerSettings(
            themeId = prefs[Keys.THEME_ID] ?: "candy",
            isDark = prefs[Keys.IS_DARK] ?: true,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            lineHighlightingEnabled = prefs[Keys.LINE_HIGHLIGHT] ?: true,
            showFrameBackground = prefs[Keys.SHOW_FRAME_BG] ?: false,
            padding = prefs[Keys.PADDING]?.let { name -> CodeFramePadding.entries.firstOrNull { it.name == name } }
                ?: CodeFramePadding.COMPACT,
            chrome = prefs[Keys.CHROME]?.let { name -> CodeWindowChrome.entries.firstOrNull { it.name == name } }
                ?: CodeWindowChrome.MAC_DOTS,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 13f).coerceIn(11f, 18f),
        )
    }

    suspend fun update(transform: (CodeViewerSettings) -> CodeViewerSettings) {
        context.codeViewerDataStore.edit { prefs ->
            val current = CodeViewerSettings(
                themeId = prefs[Keys.THEME_ID] ?: "candy",
                isDark = prefs[Keys.IS_DARK] ?: true,
                showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
                lineHighlightingEnabled = prefs[Keys.LINE_HIGHLIGHT] ?: true,
                showFrameBackground = prefs[Keys.SHOW_FRAME_BG] ?: false,
                padding = prefs[Keys.PADDING]?.let { name -> CodeFramePadding.entries.firstOrNull { it.name == name } }
                    ?: CodeFramePadding.COMPACT,
                chrome = prefs[Keys.CHROME]?.let { name -> CodeWindowChrome.entries.firstOrNull { it.name == name } }
                    ?: CodeWindowChrome.MAC_DOTS,
                fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 13f).coerceIn(11f, 18f),
            )
            val next = transform(current)
            prefs[Keys.THEME_ID] = next.themeId
            prefs[Keys.IS_DARK] = next.isDark
            prefs[Keys.SHOW_LINE_NUMBERS] = next.showLineNumbers
            prefs[Keys.LINE_HIGHLIGHT] = next.lineHighlightingEnabled
            prefs[Keys.SHOW_FRAME_BG] = next.showFrameBackground
            prefs[Keys.PADDING] = next.padding.name
            prefs[Keys.CHROME] = next.chrome.name
            prefs[Keys.FONT_SIZE_SP] = next.fontSizeSp.coerceIn(11f, 18f)
        }
    }
}
