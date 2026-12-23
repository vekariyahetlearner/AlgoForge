package com.algoforge.dsa

import android.content.Context
import android.widget.DesktopToastHost
import androidx.activity.compose.chooseFile
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.imageio.ImageIO

internal suspend fun shareProgressCard(
    @Suppress("UNUSED_PARAMETER") context: Context,
    palette: ForgeColors,
    style: ForgeStyle,
    dark: Boolean,
    displayName: String,
    username: String?,
    solved: Int,
    total: Int,
    easy: Int,
    medium: Int,
    hard: Int,
    streakDays: Int,
    weeklyDone: Int,
    weeklyGoal: Int,
    today: LocalDate,
    counts: Map<LocalDate, Int>,
    isLeetCode: Boolean,
) = withContext(Dispatchers.IO) {
    val w = 1080
    val h = 1350
    val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
    val g: Graphics2D = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

    fun awt(argb: Int) = Color(argb, true)
    fun awt(color: androidx.compose.ui.graphics.Color) = Color(color.toArgb(), true)

    val bg = awt(palette.cream)
    val card = awt(palette.paper)
    val ink = awt(palette.ink)
    val muted = awt(palette.muted)
    val accent = if (style == ForgeStyle.CLASSIC) awt(DayColors.yellow) else awt(palette.cta)
    val success = awt(palette.success)
    val track = awt(palette.track)
    val outline = awt(palette.outline)

    g.color = bg
    g.fillRect(0, 0, w, h)

    val radius = when (style) { ForgeStyle.CLASSIC -> 44.0; ForgeStyle.STUDIO -> 28.0; ForgeStyle.PIXEL -> 56.0 }
    val cardRect = RoundRectangle2D.Double(64.0, 64.0, w - 128.0, h - 128.0, radius * 2, radius * 2)
    if (style == ForgeStyle.CLASSIC) {
        g.color = awt(palette.shadow)
        g.fill(RoundRectangle2D.Double(76.0, 78.0, w - 128.0, h - 128.0, radius * 2, radius * 2))
    }
    g.color = card
    g.fill(cardRect)
    if (style != ForgeStyle.PIXEL) {
        g.stroke = BasicStroke(if (style == ForgeStyle.CLASSIC) 6f else 2f)
        g.color = outline
        g.draw(cardRect)
    }

    // Logo
    val logoRect = RoundRectangle2D.Double(128.0, 128.0, 96.0, 96.0, 48.0, 48.0)
    val logoImg = runCatching {
        Thread.currentThread().contextClassLoader.getResourceAsStream("brand/algoforge.png")?.use { ImageIO.read(it) }
    }.getOrNull()
    if (logoImg != null) {
        val prevClip = g.clip
        g.clip(logoRect)
        g.drawImage(logoImg, 128, 128, 96, 96, null)
        g.clip = prevClip
    } else {
        g.color = awt(DayColors.yellow)
        g.fill(logoRect)
    }
    if (style == ForgeStyle.CLASSIC) {
        g.stroke = BasicStroke(4f)
        g.color = awt(DayColors.ink)
        g.draw(logoRect)
    }

    g.color = ink
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 46)
    g.drawString("AlgoForge", 252, 178)
    g.color = muted
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 26)
    val dateStr = today.format(DateTimeFormatter.ofPattern("MMMM d, yyyy"))
    val byline = when {
        username == null -> "DSA Study Progress  ·  $dateStr"
        displayName.isBlank() || displayName == username -> "@$username"
        else -> "$displayName  ·  @$username"
    }
    g.drawString(byline.take(54), 252, 218)

    // Hero solved panel
    val heroArc = if (style == ForgeStyle.PIXEL) 88.0 else 56.0
    val heroRect = RoundRectangle2D.Double(128.0, 286.0, w - 256.0, 308.0, heroArc, heroArc)
    g.color = when (style) {
        ForgeStyle.CLASSIC -> awt(DayColors.mint)
        ForgeStyle.STUDIO -> if (dark) Color(0x1F, 0x36, 0x2D) else Color(0xDD, 0xF3, 0xE8)
        ForgeStyle.PIXEL -> awt(palette.heroBg)
    }
    g.fill(heroRect)
    if (style == ForgeStyle.CLASSIC) {
        g.stroke = BasicStroke(5f)
        g.color = awt(DayColors.ink)
        g.draw(heroRect)
    }
    val heroFg = when (style) {
        ForgeStyle.CLASSIC -> awt(DayColors.ink)
        ForgeStyle.STUDIO -> if (dark) Color(0xFF, 0xF6, 0xE6) else Color(0x15, 0x15, 0x19)
        ForgeStyle.PIXEL -> awt(palette.heroInk)
    }
    val heroSub = when (style) {
        ForgeStyle.CLASSIC -> Color(0x2E, 0x4A, 0x3E)
        ForgeStyle.STUDIO -> success
        ForgeStyle.PIXEL -> awt(palette.heroMuted)
    }

    g.color = heroSub
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 24)
    g.drawString("PROBLEMS SOLVED", 176, 356)
    g.color = heroFg
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 128)
    g.drawString("$solved", 172, 492)
    val numW = g.fontMetrics.stringWidth("$solved")
    g.color = heroSub
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 44)
    g.drawString(" / $total", 176 + numW, 492)

    // Progress bar
    val barW = w - 352.0
    g.color = if (style == ForgeStyle.CLASSIC) Color.WHITE else Color(0, 0, 0, if (dark) 70 else 110)
    g.fill(RoundRectangle2D.Double(176.0, 526.0, barW, 24.0, 24.0, 24.0))
    val frac = if (total == 0) 0f else (solved.toFloat() / total).coerceIn(0f, 1f)
    if (frac > 0f) {
        g.color = if (style == ForgeStyle.CLASSIC) awt(DayColors.ink) else if (style == ForgeStyle.STUDIO) success else accent
        g.fill(RoundRectangle2D.Double(176.0, 526.0, maxOf(24.0, barW * frac), 24.0, 24.0, 24.0))
    }

    // Two stat tiles
    val gap = 28.0
    val tileW = (w - 256.0 - gap) / 2.0
    val tileArc = if (style == ForgeStyle.PIXEL) 72.0 else 44.0
    val tiles = listOf(
        Triple(128.0, if (isLeetCode) "LEETCODE STREAK" else "STUDY STREAK", "$streakDays ${if (streakDays == 1) "day" else "days"}"),
        Triple(128.0 + tileW + gap, "WEEKLY GOAL", "$weeklyDone / $weeklyGoal ${if (weeklyGoal == 1) "day" else "days"}"),
    )
    for ((x, label, value) in tiles) {
        val r = RoundRectangle2D.Double(x, 628.0, tileW, 164.0, tileArc, tileArc)
        g.color = awt(palette.surfaceHigh)
        g.fill(r)
        if (style == ForgeStyle.CLASSIC) {
            g.stroke = BasicStroke(4f)
            g.color = outline
            g.draw(r)
        }
        g.color = muted
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 21)
        g.drawString(label, x.toInt() + 34, 684)
        g.color = ink
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 54)
        g.drawString(value, x.toInt() + 34, 754)
    }

    // Difficulty strip
    g.color = muted
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 22)
    g.drawString("EASY $easy    ·    MEDIUM $medium    ·    HARD $hard", 128, 850)

    // 16-week heatmap
    g.color = ink
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 30)
    g.drawString(if (isLeetCode) "LeetCode activity (16 weeks)" else "Study activity (16 weeks)", 128, 924)
    val start = today.with(DayOfWeek.MONDAY).minusWeeks(15)
    val cols = 16
    val cellGap = 8.0
    val cellSize = ((w - 256.0) - cellGap * (cols - 1)) / cols
    val cellHeight = 30.0
    val gridTop = 948.0
    val emptyCompose = if (style == ForgeStyle.CLASSIC) androidx.compose.ui.graphics.Color(if (dark) 0xFF393942 else 0xFFECEBE6) else palette.track
    val levels = listOf(
        awt(emptyCompose),
        awt(lerp(emptyCompose, palette.success, 0.36f)),
        awt(lerp(emptyCompose, palette.success, 0.60f)),
        awt(lerp(emptyCompose, palette.success, 0.82f)),
        awt(palette.success),
    )
    for (wk in 0 until cols) {
        for (dy in 0 until 7) {
            val d = start.plusWeeks(wk.toLong()).plusDays(dy.toLong())
            if (d > today) continue
            val n = counts[d] ?: 0
            g.color = levels[n.coerceAtMost(4)]
            val x = 128.0 + wk * (cellSize + cellGap)
            val y = gridTop + dy * (cellHeight + cellGap)
            g.fill(RoundRectangle2D.Double(x, y, cellSize, cellHeight, 16.0, 16.0))
        }
    }

    // Footer
    g.color = muted
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 23)
    g.drawString("AlgoForge  ·  Offline DSA & C++17 Practice", 128, h - 104)
    g.dispose()

    val chosen = chooseFile(save = true, defaultName = "algoforge-progress.png") ?: return@withContext
    val outFile = if (chosen.extension.equals("png", ignoreCase = true)) chosen else File(chosen.parentFile, "${chosen.name}.png")
    outFile.parentFile?.mkdirs()
    ImageIO.write(img, "png", outFile)
    DesktopToastHost.show("Saved progress card to ${outFile.name}")
}
