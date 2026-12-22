package com.algoforge.dsa

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RayCodeViewer(
    code: String,
    fileName: String,
    settings: CodeViewerSettings,
    onUpdateSettings: ((CodeViewerSettings) -> CodeViewerSettings) -> Unit,
    versionLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    var copied by remember(code) { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExpanded by remember { mutableStateOf(false) }
    var highlightedLines by remember(code) { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    val lineCount = remember(code) { code.lineSequence().count() }
    val inlineHeight = (LocalConfiguration.current.screenHeightDp * 0.48f).dp.coerceIn(160.dp, 420.dp)
    val copyCode = copyAction("C++",code,fileName) { copied = true }

    fun toggleLineHighlight(lineNumber: Int) {
        if (!settings.lineHighlightingEnabled) return
        highlightedLines = if (lineNumber in highlightedLines) {
            highlightedLines - lineNumber
        } else {
            highlightedLines + lineNumber
        }
    }

    Column(modifier.fillMaxWidth().plate(Paper,19,4)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=4.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Chip(versionLabel ?: "C++17",Mint)
                Text("$lineCount lines",color=Muted,fontSize=12.sp,lineHeight=16.sp)
            }
            RoundAction(Icons.Outlined.Tune,"Code settings",Lavender) { showSettings=true }
            RoundAction(Icons.Outlined.OpenInFull,"Expand code") { showExpanded=true }
            RoundAction(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                if (copied) "Copied" else "Copy C++",if (copied) Mint else Yellow,copyCode)
        }
        RayCodeWindowCanvas(
            code = code, totalLineCount = lineCount, fileName = fileName,
            settings = settings, highlightedLines = highlightedLines,
            onToggleHighlight = ::toggleLineHighlight, verticalScrollable = true,
            inlineHeight = inlineHeight,
        )
        if (highlightedLines.isNotEmpty()) {
            TextButton({ highlightedLines = emptySet() }, Modifier.align(Alignment.End)) {
                Text("Clear highlights", color = Ink)
            }
        }
    }

    if (showExpanded) {
        RayCodeExpandedDialog(
            code = code,
            fileName = fileName,
            settings = settings,
            highlightedLines = highlightedLines,
            copied = copied,
            onToggleHighlight = ::toggleLineHighlight,
            onClearHighlights = { highlightedLines = emptySet() },
            onToggleDarkMode = { onUpdateSettings { it.copy(isDark = !it.isDark) } },
            onDecreaseFont = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(11f)) } },
            onIncreaseFont = { onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(18f)) } },
            onOpenSettings = { showSettings = true },
            onCopy = copyCode,
            onDismiss = { showExpanded = false },
        )
    }

    if (showSettings) {
        RayCodeSettingsDialog(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onDismiss = { showSettings = false },
        )
    }
}

// A long solution owns the gesture through both edges, including any remaining fling.
// Keep horizontal input available to the code scroller and short snippets transparent.
internal object CodeScrollBoundary : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        Offset(0f, available.y)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
        Velocity(0f, available.y)
}

// Draw on the viewport so the indicators stay pinned while code and line numbers move.
private fun Modifier.scrollIndicators(vertical: ScrollState, horizontal: ScrollState, color: Color) =
    drawWithContent {
        drawContent()
        fun thumb(state: ScrollState, upright: Boolean) {
            val max = state.maxValue
            if (max <= 0 || max == Int.MAX_VALUE || state.viewportSize <= 0) return
            val viewport = state.viewportSize.toFloat()
            val inset = 6.dp.toPx()
            val track = viewport - 2 * inset
            if (track <= 0) return
            val length = (track * viewport / (viewport + max)).coerceIn(minOf(22.dp.toPx(), track), track)
            val pos = inset + (track - length) * state.value / max
            val start = if (upright) Offset(size.width - 4.dp.toPx(), pos)
                else Offset(size.width - viewport + pos, size.height - 4.dp.toPx())
            val end = start + if (upright) Offset(0f, length) else Offset(length, 0f)
            drawLine(color.copy(alpha = if (state.isScrollInProgress) 0.62f else 0.30f),
                start, end, 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        thumb(vertical, true)
        thumb(horizontal, false)
    }

@Composable
private fun RayCodeWindowCanvas(
    code: String,
    totalLineCount: Int,
    fileName: String,
    settings: CodeViewerSettings,
    highlightedLines: Set<Int>,
    onToggleHighlight: (Int) -> Unit,
    verticalScrollable: Boolean,
    modifier: Modifier = Modifier,
    inlineHeight: androidx.compose.ui.unit.Dp? = null,
) {
    val theme = settings.theme
    val palette = settings.palette
    val frameStart = if (!settings.isDark && theme.lightFrameStart != null) theme.lightFrameStart else theme.gradientStart
    val frameEnd = if (!settings.isDark && theme.lightFrameEnd != null) theme.lightFrameEnd else theme.gradientEnd
    val framePadding = if (settings.showFrameBackground) settings.padding.dpValue.dp else 0.dp
    val windowRadius = if (settings.showFrameBackground && settings.padding != CodeFramePadding.NONE) 14.dp else 0.dp

    val highlightedText = remember(code, palette) {
        highlightCpp17(code, palette)
    }

    val codeFontSize = settings.fontSizeSp.sp
    val codeLineHeight = (settings.fontSizeSp * 1.55f).sp
    val codeTextStyle = TextStyle(
        color = palette.foreground,
        fontFamily = FontFamily.Monospace,
        fontSize = codeFontSize,
        lineHeight = codeLineHeight,
    )

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    var clippedBottom by remember(code, inlineHeight) { mutableIntStateOf(0) }
    var textLayout by remember(code, settings.fontSizeSp) { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val linesInCode = remember(code) { code.lines() }
    val digitCount = remember(totalLineCount) { maxOf(2, totalLineCount.toString().length) }
    val gutterWidth = ((digitCount * 9) + 18).dp

    Box(
        modifier
            .fillMaxWidth()
            .then(
                if (settings.showFrameBackground) {
                    Modifier.background(Brush.linearGradient(listOf(frameStart, frameEnd)))
                } else {
                    Modifier.background(palette.windowBackground)
                }
            )
    ) {
        // Subtle Ray.so frame pattern accents (dot grid for Ice, hairline tech grid for Vercel/Tailwind/Stripe)
        if (settings.showFrameBackground && settings.padding != CodeFramePadding.NONE) {
            when (theme.frameStyle) {
                RayFrameStyle.DOT_GRID -> {
                    val dotColor = if (settings.isDark) Color(0x1EFFFFFF) else Color(0x20000000)
                    Canvas(Modifier.matchParentSize()) {
                        val step = 16.dp.toPx()
                        var x = step / 2f
                        while (x < size.width) {
                            var y = step / 2f
                            while (y < size.height) {
                                drawCircle(dotColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
                                y += step
                            }
                            x += step
                        }
                    }
                }
                RayFrameStyle.TECH_GRID -> {
                    val gridColor = if (settings.isDark) Color(0x18FFFFFF) else Color(0x16000000)
                    Canvas(Modifier.matchParentSize()) {
                        val inset = 8.dp.toPx()
                        drawLine(gridColor, Offset(0f, inset), Offset(size.width, inset), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(0f, size.height - inset), Offset(size.width, size.height - inset), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(inset, 0f), Offset(inset, size.height), strokeWidth = 1.dp.toPx())
                        drawLine(gridColor, Offset(size.width - inset, 0f), Offset(size.width - inset, size.height), strokeWidth = 1.dp.toPx())
                    }
                }
                else -> Unit
            }
        }

        // Ray.so Code Window
        Column(
            Modifier
                .fillMaxWidth()
                .padding(framePadding)
                .then(
                    if (windowRadius > 0.dp) {
                        Modifier
                            .border(1.dp, palette.windowBorder, RoundedCornerShape(windowRadius))
                            .clip(RoundedCornerShape(windowRadius))
                    } else {
                        Modifier
                    }
                )
                .background(palette.windowBackground)
        ) {
            if (settings.showFrameBackground || (verticalScrollable && inlineHeight == null)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(palette.windowHeaderBackground)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (settings.chrome == CodeWindowChrome.MAC_DOTS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            repeat(3) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(palette.windowControlDot)
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.width(4.dp))
                    }

                    Text(
                        fileName,
                        color = palette.titleColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        "C++17",
                        color = palette.titleColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.windowBorder))
            }

            // Code body (pinned line-number gutter + horizontally scrollable selectable highlighted code)
            Row(
                Modifier.fillMaxWidth()
                    .then(if (inlineHeight != null) Modifier.heightIn(max = inlineHeight) else Modifier)
                    .scrollIndicators(vScroll, hScroll, palette.foreground)
                    .then(if (inlineHeight != null && vScroll.maxValue > 0)
                        Modifier.nestedScroll(CodeScrollBoundary).onGloballyPositioned { bounds ->
                            // A tall problem heading can leave the bottom of this viewport offscreen.
                            // Give the last line enough travel without shifting the surrounding list.
                            val bottom = bounds.positionInWindow().y + bounds.size.height
                            clippedBottom = (bottom - bounds.boundsInWindow().bottom).toInt()
                                .coerceIn(0, bounds.size.height)
                        } else Modifier)
                    .then(if (verticalScrollable) Modifier.verticalScroll(vScroll) else Modifier)
                    .padding(bottom = with(density) { clippedBottom.toDp() })
            ) {
                if (settings.showLineNumbers) {
                    val layout = textLayout
                    if (layout != null && layout.lineCount >= linesInCode.size) {
                        val totalHeightDp = with(density) { layout.size.height.toDp() }
                        Box(
                            Modifier
                                .width(gutterWidth)
                                .padding(vertical = 12.dp)
                                .height(totalHeightDp)
                        ) {
                            for (idx in linesInCode.indices) {
                                val lineNumber = idx + 1
                                val isHighlighted = lineNumber in highlightedLines
                                val topDp = with(density) { layout.getLineTop(idx).toDp() }
                                val heightDp = with(density) { (layout.getLineBottom(idx) - layout.getLineTop(idx)).toDp() }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .offset(y = topDp)
                                        .height(heightDp)
                                        .then(
                                            if (isHighlighted) Modifier.background(palette.highlightBg)
                                            else Modifier
                                        )
                                        .clickable(enabled = settings.lineHighlightingEnabled) {
                                            onToggleHighlight(lineNumber)
                                        }
                                        .padding(end = 10.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text(
                                        "$lineNumber",
                                        color = if (isHighlighted) palette.highlightBorder else palette.lineNumberColor,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = (settings.fontSizeSp - 1f).coerceAtLeast(10f).sp,
                                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            Modifier
                                .width(gutterWidth)
                                .padding(vertical = 12.dp),
                        ) {
                            for (idx in linesInCode.indices) {
                                val lineNumber = idx + 1
                                Text(
                                    "$lineNumber",
                                    color = palette.lineNumberColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = (settings.fontSizeSp - 1f).coerceAtLeast(10f).sp,
                                    lineHeight = codeLineHeight,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = settings.lineHighlightingEnabled) {
                                            onToggleHighlight(lineNumber)
                                        }
                                        .padding(end = 10.dp),
                                )
                            }
                        }
                    }

                    val dividerHeight = if (layout != null) {
                        with(density) { layout.size.height.toDp() } + 24.dp
                    } else {
                        ((linesInCode.size * settings.fontSizeSp * 1.55f) + 24f).dp
                    }
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(dividerHeight)
                            .background(palette.windowBorder)
                    )
                }

                Box(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                        .padding(vertical = 12.dp)
                        .drawBehind {
                            val layout = textLayout ?: return@drawBehind
                            val barWidth = 3.dp.toPx()
                            for (lineNum in highlightedLines) {
                                val idx = lineNum - 1
                                if (idx in 0 until layout.lineCount) {
                                    val top = layout.getLineTop(idx)
                                    val bottom = layout.getLineBottom(idx)
                                    drawRect(
                                        color = palette.highlightBg,
                                        topLeft = Offset(0f, top),
                                        size = Size(size.width, bottom - top),
                                    )
                                    drawRect(
                                        color = palette.highlightBorder,
                                        topLeft = Offset(0f, top),
                                        size = Size(barWidth, bottom - top),
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 14.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = highlightedText,
                            style = codeTextStyle,
                            softWrap = false,
                            onTextLayout = { textLayout = it },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RayCodeExpandedDialog(
    code: String,
    fileName: String,
    settings: CodeViewerSettings,
    highlightedLines: Set<Int>,
    copied: Boolean,
    onToggleHighlight: (Int) -> Unit,
    onClearHighlights: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onOpenSettings: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 42.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(5.dp, 6.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Shadow)
                )
                Column(
                    Modifier
                        .fillMaxSize()
                        .border(2.5.dp, Outline, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Cream)
                ) {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(fileName, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${settings.theme.name} • ${if (settings.isDark) "Dark" else "Light"} • ${settings.fontSizeSp.toInt()}sp", color = Ink.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FontStepButton("A-", settings.fontSizeSp > 11f, onDecreaseFont)
                        FontStepButton("A+", settings.fontSizeSp < 18f, onIncreaseFont)
                        SmallToolbarIconButton(
                            icon = if (settings.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            description = "Toggle dark or light code theme",
                            background = Paper,
                            onClick = onToggleDarkMode,
                        )
                        SmallToolbarIconButton(
                            icon = Icons.Outlined.Tune,
                            description = "Open code theme settings",
                            background = Lavender,
                            onClick = onOpenSettings,
                        )
                        SmallToolbarPill(
                            label = if (copied) "Copied" else "Copy",
                            icon = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            background = if (copied) Mint else Yellow,
                            onClick = onCopy,
                        )
                        SmallToolbarIconButton(
                            icon = Icons.Outlined.Close,
                            description = "Close expanded viewer",
                            background = Coral,
                            onClick = onDismiss,
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(Shadow))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    RayCodeWindowCanvas(
                        code = code,
                        totalLineCount = code.lines().size,
                        fileName = fileName,
                        settings = settings,
                        highlightedLines = highlightedLines,
                        onToggleHighlight = onToggleHighlight,
                        verticalScrollable = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                    if (highlightedLines.isNotEmpty()) {
                        Box(Modifier.fillMaxWidth().height(1.5.dp).background(Shadow))
                        Row(
                            Modifier.fillMaxWidth().background(Paper).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${highlightedLines.size} highlighted line(s)", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            SmallToolbarPill("Clear highlights", Icons.Outlined.Close, Coral, onClearHighlights)
                        }
                    }
                }
            }
        }
    }
}

private const val SETTINGS_PREVIEW_SNIPPET = """// Optimal linear scan
int maxRun(vector<int>& nums) {
    int current = 0, best = 0;
    for (int x : nums) {
        current = (x == 1) ? current + 1 : 0;
        best = max(best, current);
    }
    return best;
}"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RayCodeSettingsDialog(
    settings: CodeViewerSettings,
    onUpdateSettings: ((CodeViewerSettings) -> CodeViewerSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 42.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(5.dp, 6.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Shadow)
                )
                Column(
                    Modifier
                        .fillMaxSize()
                        .border(2.5.dp, Outline, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Cream)
                ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Yellow)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("CODE VIEWER DESIGN", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("Ray.so Themes & Settings", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                    ForgeButton("Done", onDismiss, Paper)
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(Shadow))

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Live preview
                    Text("LIVE PREVIEW", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .border(2.dp, Ink, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        RayCodeWindowCanvas(
                            code = SETTINGS_PREVIEW_SNIPPET,
                            totalLineCount = 9,
                            fileName = "preview.cpp",
                            settings = settings,
                            highlightedLines = if (settings.lineHighlightingEnabled) setOf(5) else emptySet(),
                            onToggleHighlight = {},
                            verticalScrollable = false,
                        )
                    }

                    // Dark / Light appearance toggle
                    ForgeCard(Paper) {
                        Text("APPEARANCE MODE", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModeToggleOption(
                                label = "Dark Theme",
                                icon = Icons.Outlined.DarkMode,
                                selected = settings.isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { onUpdateSettings { it.copy(isDark = true) } },
                            )
                            ModeToggleOption(
                                label = "Light Theme",
                                icon = Icons.Outlined.LightMode,
                                selected = !settings.isDark,
                                modifier = Modifier.weight(1f),
                                onClick = { onUpdateSettings { it.copy(isDark = false) } },
                            )
                        }
                    }

                    // Theme selection grouped by Ray.so categories
                    RayThemeCategory.entries.forEach { category ->
                        val themesInCategory = RayCodeThemes.all.filter { it.category == category }
                        ForgeCard(Paper) {
                            Text(
                                "${category.label.uppercase()} (${themesInCategory.size})",
                                color = Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                themesInCategory.forEach { theme ->
                                    val selected = settings.themeId == theme.id
                                    Row(
                                        Modifier
                                            .border(
                                                width = if (selected) 2.5.dp else 1.5.dp,
                                                color = Ink,
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) Yellow else Cream)
                                            .clickable { onUpdateSettings { it.copy(themeId = theme.id) } }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .size(18.dp)
                                                .border(1.5.dp, Ink, CircleShape)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(theme.swatchColors))
                                        )
                                        Text(
                                            theme.name,
                                            color = Ink,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                                        )
                                        if (selected) {
                                            Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = Ink, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Typography & Layout settings
                    ForgeCard(Paper) {
                        Text("TYPOGRAPHY & EDITOR OPTIONS", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Spacer(Modifier.height(10.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Font size: ${settings.fontSizeSp.toInt()} sp", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FontStepButton("A-", settings.fontSizeSp > 11f) {
                                    onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(11f)) }
                                }
                                FontStepButton("A+", settings.fontSizeSp < 18f) {
                                    onUpdateSettings { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(18f)) }
                                }
                            }
                        }
                        Slider(
                            value = settings.fontSizeSp,
                            onValueChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v.toInt().toFloat().coerceIn(11f, 18f)) } },
                            valueRange = 11f..18f,
                            steps = 6,
                            colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = DayColors.yellow, inactiveTrackColor = Cream),
                        )

                        SettingsSwitchRow(
                            title = "Line numbers",
                            subtitle = "Show fixed line-number gutter on the left",
                            checked = settings.showLineNumbers,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(showLineNumbers = checked) } },
                        )
                        SettingsSwitchRow(
                            title = "Interactive line highlighting",
                            subtitle = "Tap any line number to highlight key lines",
                            checked = settings.lineHighlightingEnabled,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(lineHighlightingEnabled = checked) } },
                        )
                        SettingsSwitchRow(
                            title = "Ray.so backdrop frame",
                            subtitle = "Display the theme gradient canvas around the window",
                            checked = settings.showFrameBackground,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(showFrameBackground = checked) } },
                        )

                        Spacer(Modifier.height(10.dp))
                        Text("Frame padding", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CodeFramePadding.entries.forEach { pad ->
                                val selected = settings.padding == pad
                                Box(
                                    Modifier
                                        .border(1.5.dp, Ink, RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Yellow else Cream)
                                        .clickable { onUpdateSettings { it.copy(padding = pad) } }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(pad.label, color = Ink, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text("Window header", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CodeWindowChrome.entries.forEach { chrome ->
                                val selected = settings.chrome == chrome
                                Box(
                                    Modifier
                                        .border(1.5.dp, Ink, RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Yellow else Cream)
                                        .clickable { onUpdateSettings { it.copy(chrome = chrome) } }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(chrome.label, color = Ink, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun ModeToggleOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 46.dp)
            .border(if (selected) 2.5.dp else 1.5.dp, Ink, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Yellow else Cream)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Ink.copy(alpha = 0.72f), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Mint,
                uncheckedThumbColor = Ink,
                uncheckedTrackColor = Cream,
                uncheckedBorderColor = Ink,
            ),
        )
    }
}

@Composable
private fun SmallToolbarIconButton(
    icon: ImageVector,
    description: String,
    background: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .sizeIn(minWidth = 38.dp, minHeight = 38.dp)
            .border(1.5.dp, Ink, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Ink, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SmallToolbarPill(
    label: String,
    icon: ImageVector,
    background: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .heightIn(min = 38.dp)
            .border(1.5.dp, Ink, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(15.dp))
        Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@Composable
private fun FontStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .sizeIn(minWidth = 34.dp, minHeight = 32.dp)
            .border(1.5.dp, Ink.copy(alpha = if (enabled) 1f else 0.35f), RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) Paper else Cream)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Ink.copy(alpha = if (enabled) 1f else 0.35f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

