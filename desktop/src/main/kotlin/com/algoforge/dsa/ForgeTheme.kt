package com.algoforge.dsa

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

internal data class ForgeColors(
    val ink: Color, val cream: Color, val paper: Color, val muted: Color,
    val mint: Color, val yellow: Color, val lavender: Color, val coral: Color, val pink: Color,
    val outline: Color, val shadow: Color, val success: Color, val inlineCode: Color,
    val track: Color = inlineCode,
    val surfaceHigh: Color = paper,
    val cta: Color = yellow,
    val ctaInk: Color = ink,
    val heroBg: Color = mint,
    val heroInk: Color = ink,
    val heroMuted: Color = muted,
    val secondaryBg: Color = lavender,
    val secondaryInk: Color = ink,
    val tertiaryBg: Color = coral,
    val tertiaryInk: Color = ink,
    val navBg: Color = cream,
    val navIndicator: Color = yellow,
    val navActiveInk: Color = ink,
    val dotMint: Color = Color(0xFF36A77C),
    val dotYellow: Color = Color(0xFFE8B414),
    val dotCoral: Color = Color(0xFFE07A5F),
    val dotLavender: Color = Color(0xFF9E84DB),
)

internal val DayColors = ForgeColors(
    ink = Color(0xFF131313), cream = Color(0xFFFFF5E1), paper = Color.White, muted = Color(0xFF5A554F),
    mint = Color(0xFFAAEBCC), yellow = Color(0xFFFFD33C), lavender = Color(0xFFC8B8FF),
    coral = Color(0xFFFFB19C), pink = Color(0xFFFE9ECE),
    outline = Color(0xFF131313), shadow = Color(0xFF131313), success = Color(0xFF176745),
    inlineCode = Color(0xFFEDE0C4), track = Color.White, surfaceHigh = Color.White,
    cta = Color(0xFFFFD33C), ctaInk = Color(0xFF131313),
    heroBg = Color(0xFFAAEBCC), heroInk = Color(0xFF131313), heroMuted = Color(0xFF3B4D45),
    secondaryBg = Color(0xFFC8B8FF), secondaryInk = Color(0xFF131313),
    tertiaryBg = Color(0xFFFFD33C), tertiaryInk = Color(0xFF131313),
    navBg = Color.White, navIndicator = Color(0xFFFFD33C), navActiveInk = Color(0xFF131313),
)

internal val NightColors = ForgeColors(
    ink = Color(0xFFFFF6E6), cream = Color(0xFF15151B), paper = Color(0xFF25252F), muted = Color(0xFFDEDADE),
    mint = Color(0xFF16463D), yellow = Color(0xFF614515), lavender = Color(0xFF443568),
    coral = Color(0xFF63362F), pink = Color(0xFF5B304B),
    outline = Color(0xFF898694), shadow = Color(0xFF050509), success = Color(0xFF78E6B1),
    inlineCode = Color(0xFF393949), track = Color(0xFF353542), surfaceHigh = Color(0xFF2F2F3C),
    cta = Color(0xFFFFD33C), ctaInk = Color(0xFF131313),
    heroBg = Color(0xFF16463D), heroInk = Color(0xFFFFF6E6), heroMuted = Color(0xFFCFE6DD),
    secondaryBg = Color(0xFF443568), secondaryInk = Color(0xFFFFF6E6),
    tertiaryBg = Color(0xFF614515), tertiaryInk = Color(0xFFFFF6E6),
    navBg = Color(0xFF25252F), navIndicator = Color(0xFFFFD33C), navActiveInk = Color(0xFF131313),
)

internal val StudioDayColors = ForgeColors(
    ink = Color(0xFF151519), cream = Color(0xFFFAF7F0), paper = Color(0xFFFFFFFF), muted = Color(0xFF66625B),
    mint = Color(0xFFDDF3E8), yellow = Color(0xFFFFD33C), lavender = Color(0xFFEDE7FF),
    coral = Color(0xFFFFE5DD), pink = Color(0xFFFCE3EF),
    outline = Color(0xFFE5DFD3), shadow = Color(0xFFD5CEC0), success = Color(0xFF127A54),
    inlineCode = Color(0xFFEFECE3), track = Color(0xFFE8E3D8), surfaceHigh = Color(0xFFF2EEE4),
    cta = Color(0xFF151519), ctaInk = Color(0xFFFAF7F0),
    heroBg = Color(0xFFFFFFFF), heroInk = Color(0xFF151519), heroMuted = Color(0xFF66625B),
    secondaryBg = Color(0xFFEDE7FF), secondaryInk = Color(0xFF151519),
    tertiaryBg = Color(0xFFDDF3E8), tertiaryInk = Color(0xFF151519),
    navBg = Color(0xFFFAF7F0), navIndicator = Color(0xFF127A54), navActiveInk = Color(0xFF151519),
    dotMint = Color(0xFF1D8C63), dotYellow = Color(0xFFD49A00), dotCoral = Color(0xFFD45B3E), dotLavender = Color(0xFF7B61C7),
)

internal val StudioNightColors = ForgeColors(
    ink = Color(0xFFFFF6E6), cream = Color(0xFF131319), paper = Color(0xFF1C1C24), muted = Color(0xFF9E9DA8),
    mint = Color(0xFF1F362D), yellow = Color(0xFFFFD33C), lavender = Color(0xFF2B2540),
    coral = Color(0xFF3E2623), pink = Color(0xFF3B2435),
    outline = Color(0xFF2B2B37), shadow = Color(0xFF07070B), success = Color(0xFFAAEBCC),
    inlineCode = Color(0xFF252530), track = Color(0xFF272733), surfaceHigh = Color(0xFF23232E),
    cta = Color(0xFFFFD33C), ctaInk = Color(0xFF141418),
    heroBg = Color(0xFF1C1C24), heroInk = Color(0xFFFFF6E6), heroMuted = Color(0xFF9E9DA8),
    secondaryBg = Color(0xFF2B2540), secondaryInk = Color(0xFFE7DFFF),
    tertiaryBg = Color(0xFF1F362D), tertiaryInk = Color(0xFFAAEBCC),
    navBg = Color(0xFF131319), navIndicator = Color(0xFFAAEBCC), navActiveInk = Color(0xFFFFD33C),
    dotMint = Color(0xFF68D6A7), dotYellow = Color(0xFFFFD33C), dotCoral = Color(0xFFFF9A82), dotLavender = Color(0xFFC8B8FF),
)

internal val PixelDayColors = ForgeColors(
    ink = Color(0xFF1D1B20), cream = Color(0xFFFDF7FF), paper = Color(0xFFF3EDF7), muted = Color(0xFF5F5B66),
    mint = Color(0xFFD5EEDB), yellow = Color(0xFFEADDFF), lavender = Color(0xFFFFD8E4),
    coral = Color(0xFFFFDFD3), pink = Color(0xFFF3E6FA),
    outline = Color(0xFFCAC4D0), shadow = Color(0xFF000000), success = Color(0xFF216D4E),
    inlineCode = Color(0xFFECE6F0), track = Color(0xFFE6E0EC), surfaceHigh = Color(0xFFECE6F0),
    cta = Color(0xFF6750A4), ctaInk = Color(0xFFFFFFFF),
    heroBg = Color(0xFFEADDFF), heroInk = Color(0xFF21005D), heroMuted = Color(0xFF4F378B),
    secondaryBg = Color(0xFFD5EEDB), secondaryInk = Color(0xFF0B3525),
    tertiaryBg = Color(0xFFFFD8E4), tertiaryInk = Color(0xFF3E001D),
    navBg = Color(0xFFF3EDF7), navIndicator = Color(0xFFE8DEF8), navActiveInk = Color(0xFF1D192B),
    dotMint = Color(0xFF2B7A5A), dotYellow = Color(0xFF6750A4), dotCoral = Color(0xFFB35036), dotLavender = Color(0xFF9C4166),
)

internal val PixelNightColors = ForgeColors(
    ink = Color(0xFFE6E0E9), cream = Color(0xFF141218), paper = Color(0xFF211F26), muted = Color(0xFFCAC4D0),
    mint = Color(0xFF1F3B2F), yellow = Color(0xFF4F378B), lavender = Color(0xFF4E2B3E),
    coral = Color(0xFF4F2E26), pink = Color(0xFF373142),
    outline = Color(0xFF49454F), shadow = Color(0xFF08070B), success = Color(0xFF8CD9B3),
    inlineCode = Color(0xFF2B2930), track = Color(0xFF332F3B), surfaceHigh = Color(0xFF2B2930),
    cta = Color(0xFFD0BCFF), ctaInk = Color(0xFF381E72),
    heroBg = Color(0xFF4F378B), heroInk = Color(0xFFEADDFF), heroMuted = Color(0xFFD6C8FF),
    secondaryBg = Color(0xFF1F3B2F), secondaryInk = Color(0xFFC5F0D9),
    tertiaryBg = Color(0xFF4E2B3E), tertiaryInk = Color(0xFFFFD8E4),
    navBg = Color(0xFF1E1C22), navIndicator = Color(0xFF4A4458), navActiveInk = Color(0xFFE8DEF8),
    dotMint = Color(0xFF8CD9B3), dotYellow = Color(0xFFD0BCFF), dotCoral = Color(0xFFFFB59D), dotLavender = Color(0xFFFFB1C8),
)

private val LocalForge = staticCompositionLocalOf { DayColors }
private val LocalDark = staticCompositionLocalOf { false }
internal enum class ForgeStyle { CLASSIC, STUDIO, PIXEL }
private val LocalForgeStyle = staticCompositionLocalOf { ForgeStyle.CLASSIC }
internal val AppStyle @Composable get() = LocalForgeStyle.current
internal val Palette @Composable get() = LocalForge.current
internal val Night @Composable get() = LocalDark.current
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
internal val Swatches @Composable get() = listOf(Lavender, Yellow, Coral, Mint, Pink, Lavender, Yellow, Coral, Mint)
internal val themeChoices = listOf("Light", "Dark", "System")
internal val styleChoices = listOf("Classic", "Studio", "Pixel")

internal val AccentInk @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> DayColors.ink
    ForgeStyle.STUDIO -> Color(0xFF141418)
    ForgeStyle.PIXEL -> Palette.navActiveInk
}
internal val SelectionFill @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> DayColors.yellow
    ForgeStyle.STUDIO -> StudioNightColors.yellow
    ForgeStyle.PIXEL -> Palette.navIndicator
}
internal val DisplayFamily @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> Display
    ForgeStyle.STUDIO -> DesktopStudioDisplayFont
    ForgeStyle.PIXEL -> FontFamily.SansSerif
}
internal val HomeActionBg @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> DayColors.ink
    else -> Palette.cta
}
internal val HomeActionText @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> DayColors.paper
    else -> Palette.ctaInk
}
internal val HomeActionEyebrow @Composable get() = when (AppStyle) {
    ForgeStyle.CLASSIC -> DayColors.yellow
    ForgeStyle.STUDIO -> Palette.success
    ForgeStyle.PIXEL -> Palette.heroMuted
}

@Composable internal fun ForgeTheme(mode: String, styleName: String, content: @Composable () -> Unit) {
    val dark = if (mode == "System") isSystemInDarkTheme() else mode == "Dark"
    val style = when (styleName) {
        "Studio" -> ForgeStyle.STUDIO
        "Pixel" -> ForgeStyle.PIXEL
        else -> ForgeStyle.CLASSIC
    }
    val colors = when (style) {
        ForgeStyle.CLASSIC -> if (dark) NightColors else DayColors
        ForgeStyle.STUDIO -> if (dark) StudioNightColors else StudioDayColors
        ForgeStyle.PIXEL -> if (dark) PixelNightColors else PixelDayColors
    }
    val scheme = if (dark) darkColorScheme(
        primary = if (style == ForgeStyle.PIXEL) colors.cta else if (style == ForgeStyle.STUDIO) StudioNightColors.yellow else DayColors.yellow,
        onPrimary = if (style == ForgeStyle.PIXEL) colors.ctaInk else DayColors.ink,
        background = colors.cream, onBackground = colors.ink,
        surface = colors.paper, onSurface = colors.ink,
        onSurfaceVariant = colors.muted,
        primaryContainer = colors.heroBg, onPrimaryContainer = colors.heroInk,
        secondaryContainer = colors.navIndicator, onSecondaryContainer = colors.navActiveInk,
        tertiaryContainer = colors.tertiaryBg, onTertiaryContainer = colors.tertiaryInk,
        outline = colors.outline, outlineVariant = colors.outline,
    ) else lightColorScheme(
        primary = if (style == ForgeStyle.PIXEL) colors.cta else colors.ink,
        onPrimary = if (style == ForgeStyle.PIXEL) colors.ctaInk else colors.cream,
        background = colors.cream, onBackground = colors.ink,
        surface = colors.paper, onSurface = colors.ink,
        onSurfaceVariant = colors.muted,
        primaryContainer = colors.heroBg, onPrimaryContainer = colors.heroInk,
        secondaryContainer = colors.navIndicator, onSecondaryContainer = colors.navActiveInk,
        tertiaryContainer = colors.tertiaryBg, onTertiaryContainer = colors.tertiaryInk,
        outline = colors.outline, outlineVariant = colors.outline,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalForge provides colors,
            LocalDark provides dark,
            LocalForgeStyle provides style,
            LocalContentColor provides colors.ink,
            content = content,
        )
    }
}

@Composable internal fun ForgeLogo(sizeDp: Int = 42) {
    val shape = RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 14.dp else if (AppStyle == ForgeStyle.STUDIO) 10.dp else 12.dp)
    val modifier = if (AppStyle == ForgeStyle.CLASSIC) {
        Modifier.size(sizeDp.dp).plate(DayColors.yellow, 12).scale(1.22f)
    } else {
        Modifier.size(sizeDp.dp).clip(shape).scale(1.18f)
    }
    Surface(
        modifier = Modifier.size(sizeDp.dp),
        shape = shape,
        color = if (AppStyle == ForgeStyle.CLASSIC) Color.Transparent else DayColors.yellow,
    ) {
        Image(
            painterResource(R.drawable.forge_mark),
            contentDescription = null,
            modifier = modifier,
        )
    }
}
