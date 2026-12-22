package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun OnboardingScreen(
    vm: AlgoViewModel,
    onFinish: (destination: String) -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top bar with logo + step dots + Skip
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ForgeLogo(36)
            Spacer(Modifier.width(10.dp))
            Text("AlgoForge", color = Ink, fontFamily = DisplayFamily, fontWeight = FontWeight.Bold,
                fontSize = 19.sp, modifier = Modifier.weight(1f))
            TextButton({ vm.completeOnboarding(); onFinish("today") }) {
                Text("Skip", color = Muted, fontWeight = FontWeight.SemiBold)
            }
        }
        // Step progress pills
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { i ->
                Box(
                    Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step) (if (AppStyle == ForgeStyle.PIXEL) Palette.cta else if (AppStyle == ForgeStyle.STUDIO) Palette.success else DayColors.ink) else Palette.track)
                )
            }
        }
        if (step == 0) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("STEP 1 OF 2 · MAKE IT YOURS")
                Title("Pick your workspace", 32)
                Meta("Switch anytime in Settings. Every theme remembers its own light or dark mode.")
            }
            // Live miniature theme preview reacting instantly as user switches!
            OnboardingThemePreview()
            // Swatch theme cards
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("Classic", listOf(DayColors.cream, DayColors.mint, DayColors.yellow), "Classic"),
                    Triple("Studio", listOf(StudioNightColors.cream, StudioNightColors.success, StudioNightColors.yellow), "Studio"),
                    Triple("Pixel", listOf(PixelDayColors.cream, PixelDayColors.heroBg, PixelDayColors.cta), "Pixel")
                ).forEach { (name, swatches, key) ->
                    val selected = vm.appStyle == key
                    val shape = RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 18.dp else 13.dp)
                    val bg = when {
                        selected && AppStyle == ForgeStyle.PIXEL -> Palette.navIndicator
                        selected && AppStyle == ForgeStyle.CLASSIC -> Yellow
                        AppStyle == ForgeStyle.CLASSIC -> Paper
                        else -> Palette.surfaceHigh
                    }
                    Column(
                        Modifier.weight(1f).clip(shape).background(bg)
                            .then(
                                if (selected && AppStyle != ForgeStyle.PIXEL)
                                    Modifier.border(2.dp, if (AppStyle == ForgeStyle.CLASSIC) Outline else Palette.success, shape)
                                else if (AppStyle == ForgeStyle.STUDIO) Modifier.border(1.dp, Outline, shape)
                                else if (AppStyle == ForgeStyle.CLASSIC) Modifier.border(1.5.dp, Outline, shape)
                                else Modifier
                            )
                            .clickable { vm.chooseAppStyle(key) }
                            .padding(vertical = 15.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            swatches.forEach { c ->
                                Box(Modifier.size(15.dp).clip(CircleShape).background(c)
                                    .border(0.6.dp, Outline.copy(alpha = 0.4f), CircleShape))
                            }
                        }
                        Text(name, color = if (selected && AppStyle == ForgeStyle.PIXEL) Palette.navActiveInk
                            else if (selected && AppStyle == ForgeStyle.CLASSIC) DayColors.ink else Ink,
                            fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Meta("Color mode")
                Choices(themeChoices, vm.appearance, vm::setTheme)
            }
            Spacer(Modifier.weight(1f))
            ForgeButton("Continue", { step = 1 }, fullWidth = true)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("STEP 2 OF 2 · SET YOUR PACE")
                Title("Build a habit that sticks", 31)
                Meta("110 offline lessons, 186 animated walkthroughs, and 600 C++17 problems are ready on your phone.")
            }
            ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Paper) {
                val fg = if (AppStyle == ForgeStyle.PIXEL) Palette.heroInk else Ink
                val sub = if (AppStyle == ForgeStyle.PIXEL) Palette.heroMuted else Muted
                Text("Weekly study goal", color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                Text("Pick how many days a week you want to study. You can change this anytime.", color = sub, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..7).forEach { d ->
                        val active = vm.weeklyGoal == d
                        val pillBg = when {
                            active && AppStyle == ForgeStyle.PIXEL -> Palette.cta
                            active -> SelectionFill
                            AppStyle == ForgeStyle.PIXEL -> Cream.copy(alpha = if (Night) 0.25f else 0.7f)
                            else -> Palette.surfaceHigh
                        }
                        val pillFg = when {
                            active && AppStyle == ForgeStyle.PIXEL -> Palette.ctaInk
                            active -> AccentInk
                            else -> fg
                        }
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 14.dp else 10.dp))
                                .background(pillBg).clickable { vm.changeGoal(d) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$d", color = pillFg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("${vm.weeklyGoal} ${if (vm.weeklyGoal == 1) "day" else "days"} per week",
                    color = sub, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label("WHERE TO START")
                OnboardingOption("Start a guided session", "One short chapter + matching C++ problem (~15 min)", Icons.Outlined.PlayCircle, Mint) {
                    vm.completeOnboarding(); onFinish("session")
                }
                OnboardingOption("Browse the study path", "Explore all 8 phases and 186 animations", Icons.Outlined.Map, Lavender) {
                    vm.completeOnboarding(); onFinish("roadmap")
                }
                OnboardingOption("Go to Today dashboard", "See daily challenge and track your streak", Icons.Outlined.Home, Yellow) {
                    vm.completeOnboarding(); onFinish("today")
                }
            }
            TextButton({ step = 0 }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("← Back to theme", color = Muted)
            }
        }
    }
}

@Composable private fun OnboardingThemePreview() {
    val bg = when (AppStyle) {
        ForgeStyle.CLASSIC -> Mint
        ForgeStyle.STUDIO -> Paper
        ForgeStyle.PIXEL -> Palette.heroBg
    }
    val fg = when (AppStyle) {
        ForgeStyle.CLASSIC -> DayColors.ink
        ForgeStyle.STUDIO -> Ink
        ForgeStyle.PIXEL -> Palette.heroInk
    }
    val sub = when (AppStyle) {
        ForgeStyle.CLASSIC -> DayColors.heroMuted
        ForgeStyle.STUDIO -> Muted
        ForgeStyle.PIXEL -> Palette.heroMuted
    }
    ForgeCard(bg) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (AppStyle == ForgeStyle.CLASSIC) DayColors.ink else Palette.success))
            Text("PREVIEW · ${vmStyleLabel(AppStyle)}", color = sub, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text("5 days", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Sliding Window", color = fg, fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text("Read the intuition, step through the animation, then code it in C++17.", color = sub, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 24.dp else 11.dp))
            .background(if (AppStyle == ForgeStyle.CLASSIC) DayColors.ink else Palette.cta)
            .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Continue learning", color = if (AppStyle == ForgeStyle.CLASSIC) DayColors.paper else Palette.ctaInk,
                fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ArrowForward, null, Modifier.size(16.dp),
                tint = if (AppStyle == ForgeStyle.CLASSIC) DayColors.paper else Palette.ctaInk)
        }
    }
}

private fun vmStyleLabel(style: ForgeStyle) = when (style) {
    ForgeStyle.CLASSIC -> "CLASSIC"
    ForgeStyle.STUDIO -> "STUDIO"
    ForgeStyle.PIXEL -> "PIXEL"
}

@Composable private fun OnboardingOption(
    title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color, onClick: () -> Unit
) {
    ForgeCard(Paper, Modifier.clickable(onClick = onClick)) {
        ListLink(title, subtitle, icon, tint, onClick)
    }
}
