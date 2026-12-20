package com.algoforge.dsa

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

internal data class ForgeColors(
    val ink: Color, val cream: Color, val paper: Color, val muted: Color,
    val mint: Color, val yellow: Color, val lavender: Color, val coral: Color, val pink: Color,
    val outline: Color, val shadow: Color, val success: Color, val inlineCode: Color
)

internal val DayColors = ForgeColors(
    Color(0xFF131313),Color(0xFFFFF5E1),Color.White,Color(0xFF5A554F),
    Color(0xFFAAEBCC),Color(0xFFFFD33C),Color(0xFFC8B8FF),Color(0xFFFFB19C),Color(0xFFFE9ECE),
    Color(0xFF131313),Color(0xFF131313),Color(0xFF176745),Color(0xFFEDE0C4)
)
internal val NightColors = ForgeColors(
    Color(0xFFFFF6E6),Color(0xFF15151B),Color(0xFF25252F),Color(0xFFDEDADE),
    Color(0xFF16463D),Color(0xFF614515),Color(0xFF443568),Color(0xFF63362F),Color(0xFF5B304B),
    Color(0xFF898694),Color(0xFF050509),Color(0xFF78E6B1),Color(0xFF393949)
)
private val LocalForge = staticCompositionLocalOf { DayColors }
internal val Palette @Composable get() = LocalForge.current
internal val Night @Composable get() = Palette == NightColors
internal val Ink @Composable get() = Palette.ink
internal val Muted @Composable get() = Palette.muted
internal val Cream @Composable get() = Palette.cream
internal val Paper @Composable get() = Palette.paper
internal val Mint @Composable get() = Palette.mint
internal val Yellow @Composable get() = Palette.yellow
internal val Lavender @Composable get() = Palette.lavender
internal val Coral @Composable get() = Palette.coral
internal val Pink @Composable get() = Palette.pink
internal val Outline @Composable get() = Palette.outline
internal val Shadow @Composable get() = Palette.shadow
internal val Swatches @Composable get() = listOf(Lavender,Yellow,Coral,Mint,Pink,Lavender,Yellow,Coral,Mint)
internal val themeChoices = listOf("Light","Dark","System")

@Composable internal fun ForgeTheme(mode: String, content: @Composable () -> Unit) {
    val dark = if (mode=="System") isSystemInDarkTheme() else mode=="Dark"
    val colors = if (dark) NightColors else DayColors
    val scheme = if (dark) darkColorScheme(
        primary=DayColors.yellow,onPrimary=DayColors.ink,background=colors.cream,onBackground=colors.ink,
        surface=colors.cream,onSurface=colors.ink,onSurfaceVariant=colors.muted,
        secondaryContainer=colors.yellow,onSecondaryContainer=colors.ink,outline=colors.outline
    ) else lightColorScheme(primary=colors.ink,onPrimary=colors.cream,background=colors.cream,
        onBackground=colors.ink,surface=colors.cream,onSurface=colors.ink,secondaryContainer=colors.yellow)
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window,view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme=scheme) {
        CompositionLocalProvider(LocalForge provides colors, LocalContentColor provides colors.ink, content=content)
    }
}

@Composable internal fun ForgeLogo() {
    Image(
        painterResource(R.drawable.forge_mark),
        contentDescription = null,
        modifier = Modifier.size(42.dp).plate(DayColors.yellow, 12).scale(1.22f)
    )
}
