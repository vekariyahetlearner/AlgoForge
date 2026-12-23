package androidx.compose.ui.platform

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

val LocalContext = staticCompositionLocalOf<Context> {
    error("Desktop LocalContext has not been provided")
}

data class DesktopConfiguration(
    val screenWidthDp: Int = 1180,
    val screenHeightDp: Int = 800,
)

val LocalConfiguration = compositionLocalOf { DesktopConfiguration() }
