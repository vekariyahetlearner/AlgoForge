package com.algoforge.dsa

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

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

private val codeSettingsFlows = ConcurrentHashMap<String, MutableStateFlow<CodeViewerSettings>>()

class CodeViewerPrefsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("code_viewer_prefs", Context.MODE_PRIVATE)
    private val state = codeSettingsFlows.getOrPut(context.dataDir.absolutePath) {
        MutableStateFlow(read())
    }

    private fun read(): CodeViewerSettings = CodeViewerSettings(
        themeId = prefs.getString("theme_id", "candy") ?: "candy",
        isDark = prefs.getBoolean("is_dark", true),
        showLineNumbers = prefs.getBoolean("show_line_numbers", true),
        lineHighlightingEnabled = prefs.getBoolean("line_highlight_enabled", true),
        showFrameBackground = prefs.getBoolean("show_frame_background", false),
        padding = prefs.getString("frame_padding", null)?.let { name -> CodeFramePadding.entries.firstOrNull { it.name == name } }
            ?: CodeFramePadding.COMPACT,
        chrome = prefs.getString("window_chrome", null)?.let { name -> CodeWindowChrome.entries.firstOrNull { it.name == name } }
            ?: CodeWindowChrome.MAC_DOTS,
        fontSizeSp = prefs.getFloat("font_size_sp", 13f).coerceIn(11f, 18f),
    )

    val settings: Flow<CodeViewerSettings> = state

    suspend fun update(transform: (CodeViewerSettings) -> CodeViewerSettings) {
        val next = transform(read())
        val clampedFont = next.fontSizeSp.coerceIn(11f, 18f)
        prefs.edit()
            .putString("theme_id", next.themeId)
            .putBoolean("is_dark", next.isDark)
            .putBoolean("show_line_numbers", next.showLineNumbers)
            .putBoolean("line_highlight_enabled", next.lineHighlightingEnabled)
            .putBoolean("show_frame_background", next.showFrameBackground)
            .putString("frame_padding", next.padding.name)
            .putString("window_chrome", next.chrome.name)
            .putFloat("font_size_sp", clampedFont)
            .apply()
        state.value = next.copy(fontSizeSp = clampedFont)
    }
}
