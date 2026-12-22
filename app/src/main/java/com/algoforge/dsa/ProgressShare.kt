package com.algoforge.dsa

import android.content.Context
import android.content.Intent
import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal suspend fun shareProgressCard(
    context: Context,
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
    isLeetCode: Boolean
) = withContext(Dispatchers.IO) {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    val bg = palette.cream.toArgb()
    val card = palette.paper.toArgb()
    val ink = palette.ink.toArgb()
    val muted = palette.muted.toArgb()
    val accent = if (style == ForgeStyle.CLASSIC) DayColors.yellow.toArgb() else palette.cta.toArgb()
    val success = palette.success.toArgb()
    val track = palette.track.toArgb()
    val outline = palette.outline.toArgb()

    // Background
    c.drawColor(bg)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val text = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }

    // Outer card shell
    val cardRect = RectF(64f, 64f, w - 64f, h - 64f)
    val radius = when (style) { ForgeStyle.CLASSIC -> 44f; ForgeStyle.STUDIO -> 28f; ForgeStyle.PIXEL -> 56f }
    if (style == ForgeStyle.CLASSIC) {
        paint.color = palette.shadow.toArgb()
        c.drawRoundRect(RectF(cardRect.left + 12f, cardRect.top + 14f, cardRect.right + 12f, cardRect.bottom + 14f), radius, radius, paint)
    }
    paint.color = card
    c.drawRoundRect(cardRect, radius, radius, paint)
    if (style != ForgeStyle.PIXEL) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (style == ForgeStyle.CLASSIC) 6f else 2f
        paint.color = outline
        c.drawRoundRect(cardRect, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    // Brand logo badge + AlgoForge title
    val logoRect = RectF(128f, 128f, 224f, 224f)
    paint.color = DayColors.yellow.toArgb()
    c.drawRoundRect(logoRect, 24f, 24f, paint)
    if (style == ForgeStyle.CLASSIC) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; paint.color = DayColors.ink.toArgb()
        c.drawRoundRect(logoRect, 24f, 24f, paint); paint.style = Paint.Style.FILL
    }
    ContextCompat.getDrawable(context, R.drawable.forge_mark)?.let { d ->
        d.setBounds(118, 118, 234, 234)
        c.save()
        val p = Path().apply { addRoundRect(logoRect, 24f, 24f, Path.Direction.CW) }
        c.clipPath(p)
        d.draw(c)
        c.restore()
    }

    text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    text.textSize = 46f
    text.color = ink
    c.drawText("AlgoForge", 252f, 178f, text)
    text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    text.textSize = 26f
    text.color = muted
    val dateStr = today.format(DateTimeFormatter.ofPattern("MMMM d, yyyy"))
    val byline = when {
        username == null -> "DSA Study Progress  ·  $dateStr"
        displayName.isBlank() || displayName == username -> "@$username"
        else -> "$displayName  ·  @$username"
    }
    val fitted = android.text.TextUtils.ellipsize(byline, text, w - 380f, android.text.TextUtils.TruncateAt.END)
    c.drawText(fitted.toString(), 252f, 218f, text)

    // Hero solved panel
    val heroRect = RectF(128f, 286f, w - 128f, 594f)
    val heroFill = when (style) {
        ForgeStyle.CLASSIC -> DayColors.mint.toArgb()
        ForgeStyle.STUDIO -> if (dark) Color.parseColor("#1F362D") else Color.parseColor("#DDF3E8")
        ForgeStyle.PIXEL -> palette.heroBg.toArgb()
    }
    val heroFg = when (style) {
        ForgeStyle.CLASSIC -> DayColors.ink.toArgb()
        ForgeStyle.STUDIO -> if (dark) Color.parseColor("#FFF6E6") else Color.parseColor("#151519")
        ForgeStyle.PIXEL -> palette.heroInk.toArgb()
    }
    val heroSub = when (style) {
        ForgeStyle.CLASSIC -> Color.parseColor("#2E4A3E")
        ForgeStyle.STUDIO -> palette.success.toArgb()
        ForgeStyle.PIXEL -> palette.heroMuted.toArgb()
    }
    paint.color = heroFill
    c.drawRoundRect(heroRect, if (style == ForgeStyle.PIXEL) 44f else 28f, if (style == ForgeStyle.PIXEL) 44f else 28f, paint)
    if (style == ForgeStyle.CLASSIC) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = DayColors.ink.toArgb()
        c.drawRoundRect(heroRect, 28f, 28f, paint); paint.style = Paint.Style.FILL
    }

    text.color = heroSub
    text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    text.textSize = 24f
    c.drawText("PROBLEMS SOLVED", 176f, 356f, text)

    text.color = heroFg
    text.textSize = 128f
    c.drawText("$solved", 172f, 492f, text)
    val numW = text.measureText("$solved")
    text.color = heroSub
    text.textSize = 44f
    text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    c.drawText(" / $total", 176f + numW, 492f, text)

    // Progress bar inside hero
    val barBg = RectF(176f, 526f, w - 176f, 550f)
    paint.color = if (style == ForgeStyle.CLASSIC) Color.WHITE else Color.argb(if (dark) 70 else 110, 0, 0, 0)
    c.drawRoundRect(barBg, 12f, 12f, paint)
    val frac = if (total == 0) 0f else (solved.toFloat() / total).coerceIn(0f, 1f)
    if (frac > 0f) {
        paint.color = if (style == ForgeStyle.CLASSIC) DayColors.ink.toArgb() else if (style == ForgeStyle.STUDIO) palette.success.toArgb() else accent
        c.drawRoundRect(RectF(barBg.left, barBg.top, barBg.left + maxOf(24f, barBg.width() * frac), barBg.bottom), 12f, 12f, paint)
    }

    // Two stat tiles: Streak & Weekly goal
    val gap = 28f
    val tileW = (w - 256f - gap) / 2f
    val leftTile = RectF(128f, 628f, 128f + tileW, 792f)
    val rightTile = RectF(128f + tileW + gap, 628f, w - 128f, 792f)
    val tileTint = palette.surfaceHigh.toArgb()
    for ((r, label, value) in listOf(
        Triple(leftTile, if (isLeetCode) "LEETCODE STREAK" else "STUDY STREAK", "$streakDays ${if (streakDays == 1) "day" else "days"}"),
        Triple(rightTile, "WEEKLY GOAL", "$weeklyDone / $weeklyGoal ${if (weeklyGoal == 1) "day" else "days"}")
    )) {
        paint.color = tileTint
        c.drawRoundRect(r, if (style == ForgeStyle.PIXEL) 36f else 22f, if (style == ForgeStyle.PIXEL) 36f else 22f, paint)
        if (style == ForgeStyle.CLASSIC) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; paint.color = outline
            c.drawRoundRect(r, 22f, 22f, paint); paint.style = Paint.Style.FILL
        }
        text.color = muted; text.textSize = 21f; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText(label, r.left + 34f, r.top + 56f, text)
        text.color = ink; text.textSize = 54f
        c.drawText(value, r.left + 34f, r.top + 126f, text)
    }

    // Difficulty breakdown strip
    val diffY = 850f
    text.color = muted; text.textSize = 22f; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    c.drawText("EASY $easy    ·    MEDIUM $medium    ·    HARD $hard", 128f, diffY, text)

    // 16-week mini heatmap
    val gridTitleY = 924f
    text.color = ink; text.textSize = 30f; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    c.drawText(if (isLeetCode) "LeetCode activity (16 weeks)" else "Study activity (16 weeks)", 128f, gridTitleY, text)

    val start = today.with(DayOfWeek.MONDAY).minusWeeks(15)
    val cols = 16
    val cellGap = 8f
    val cellSize = ((w - 256f) - cellGap * (cols - 1)) / cols
    val cellHeight = 30f
    val gridTop = 948f
    val emptyCol = if (style == ForgeStyle.CLASSIC) Color.parseColor(if (dark) "#393942" else "#ECEBE6") else track
    val levels = listOf(
        emptyCol,
        androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(emptyCol), androidx.compose.ui.graphics.Color(success), 0.36f).toArgb(),
        androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(emptyCol), androidx.compose.ui.graphics.Color(success), 0.60f).toArgb(),
        androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(emptyCol), androidx.compose.ui.graphics.Color(success), 0.82f).toArgb(),
        success
    )
    for (wk in 0 until cols) {
        for (dy in 0 until 7) {
            val d = start.plusWeeks(wk.toLong()).plusDays(dy.toLong())
            if (d > today) continue
            val n = counts[d] ?: 0
            paint.color = levels[n.coerceAtMost(4)]
            val x = 128f + wk * (cellSize + cellGap)
            val y = gridTop + dy * (cellHeight + cellGap)
            c.drawRoundRect(RectF(x, y, x + cellSize, y + cellHeight), 8f, 8f, paint)
        }
    }

    // Footer
    text.color = muted; text.textSize = 23f; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    c.drawText("AlgoForge  ·  Offline DSA & C++17 Practice", 128f, h - 104f, text)

    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "algoforge-progress.png")
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        // createChooser copies URI grants from ClipData before EXTRA_STREAM is unpacked.
        clipData = android.content.ClipData.newRawUri("AlgoForge progress", uri)
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My AlgoForge progress: $solved/$total problems solved · $streakDays-day streak")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    withContext(Dispatchers.Main) {
        context.startActivity(Intent.createChooser(intent, "Share progress card"))
    }
}
