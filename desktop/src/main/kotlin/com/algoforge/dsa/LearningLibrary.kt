package com.algoforge.dsa

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun Context.external(url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    val uri = Uri.parse(url)
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show()
        return
    }
    (applicationContext as AlgoForgeApplication).leetCode.onLinkOpened(uri)
}

internal data class Chapter(val name: String, val start: Int, val end: Int)

internal fun chapters(blocks: List<Block>): List<Chapter> {
    val heads = blocks.indices.filter { blocks[it].type == "section" }
    val starts = (listOf(0) + heads).distinct()
    return starts.mapIndexed { i, start ->
        val name = if (blocks[start].type == "section") blocks[start].text else "Overview"
        Chapter(name, start, starts.getOrElse(i + 1) { blocks.size })
    }
}

@Composable
internal fun Reader(
    vm: AlgoViewModel,
    nav: NavHostController,
    playerBounds: DpSize,
    lesson: Reading,
    openAt: Int? = null,
) {
    val blocks = lessonBlocks(lesson.id) ?: return Loading()
    val chapters = remember(blocks) { chapters(blocks) }
    val context = LocalContext.current
    val app = context.applicationContext as? AlgoForgeApplication
    val initial = remember(lesson.id, openAt) { (openAt ?: (vm.position(lesson) - 1)).coerceIn(0, blocks.lastIndex) }
    val tools = vm.readingTools
    var settings by rememberSaveable { mutableStateOf(false) }
    val offset = remember(lesson.id, openAt) { if (openAt == null) vm.readingOffset(lesson.id) else 0 }
    var contents by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val topic = vm.course.topics.first { it.name == lesson.topic }
    val next = topic.lessons.getOrNull(topic.lessons.indexOf(lesson) + 1)
    LaunchedEffect(lesson.id) { vm.opened("article/${lesson.id}") }

    val list = rememberSaveable(lesson.id, saver = LazyListState.Saver) {
        LazyListState(initial, offset)
    }

    fun savePosition() {
        vm.rememberPosition(lesson.id, 1 + list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
    }
    LaunchedEffect(list) {
        snapshotFlow {
            if (list.isScrollInProgress) null else list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
        }.collect { if (it != null) savePosition() }
    }
    DisposableEffect(list) { onDispose { savePosition() } }

    val remaining = remember(blocks) {
        val words = IntArray(blocks.size + 1)
        val word = Regex("""\S+""")
        for (i in blocks.indices.reversed()) {
            val block = blocks[i]
            val body = when (block.type) {
                "figure", "link" -> block.label
                "table" -> block.rows.flatten().joinToString(" ")
                else -> block.text
            }
            words[i] = words[i + 1] + word.findAll(body).count()
        }
        words
    }

    val currentSection by remember(list, chapters) {
        derivedStateOf {
            val idx = list.firstVisibleItemIndex.coerceIn(blocks.indices)
            chapters.indexOfLast { it.start <= idx }.coerceAtLeast(0)
        }
    }

    val progress by remember(list) {
        derivedStateOf {
            val layout = list.layoutInfo
            val bottom = layout.visibleItemsInfo.lastOrNull()
            val index = (bottom?.index ?: 0).coerceIn(blocks.indices)
            val fraction = if (bottom == null) 0f else
                ((layout.viewportEndOffset - bottom.offset).toFloat() / bottom.size.coerceAtLeast(1)).coerceIn(0f, 1f)
            val left = remaining[index] - ((remaining[index] - remaining[index + 1]) * fraction).toInt()
            val percent = if (remaining[0] == 0) 0 else ((remaining[0] - left) * 100 / remaining[0])
            percent to remainingMinutes(left)
        }
    }

    fun jump(index: Int) {
        scope.launch { list.animateScrollToItem(index.coerceIn(blocks.indices)) }
        contents = false
    }

    var activeDeck by remember { mutableStateOf<String?>(null) }
    if (settings) ReadingSettings(tools) { settings = false }
    if (contents) ChapterMenu(chapters, blocks, currentSection, lesson.id, tools, { contents = false }, ::jump)

    val chapterEnds = remember(chapters) {
        chapters.associateBy { (it.end - 1).coerceAtLeast(it.start) }
    }
    val chapterByStart = remember(chapters) {
        chapters.withIndex().associate { (idx, ch) -> ch.start to (idx to ch) }
    }
    val activeChapter = chapters[currentSection]
    val completedChapters = chapters.count { "${lesson.id}/${it.start}" in tools.completedAt }

    Column(Modifier.fillMaxSize()) {
        // Clean single-row desktop lesson toolbar (no duplicate back button; TopBar handles Back & Home)
        Row(
            Modifier.fillMaxWidth().background(Palette.navBg.copy(alpha = 0.4f))
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Label("Lesson ${vm.course.lessons.indexOf(lesson) + 1} · ${lesson.topic} · $completedChapters/${chapters.size} chapters")
                Text(
                    lesson.title,
                    fontSize = 15.sp,
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ForgeButton("YouTube", {
                app?.browser?.openYouTubeSearch("${lesson.title} ${activeChapter.name} algorithm")
            }, Paper)
            AskButton(beforeOpen = { activeDeck = null }) {
                lessonHelp(lesson, activeChapter.name, blocks, list.firstVisibleItemIndex.coerceIn(blocks.indices))
            }
            RoundAction(Icons.Outlined.TextFields, "Reading settings") { settings = true }
            RoundAction(Icons.AutoMirrored.Outlined.FormatListBulleted, "Find in lesson", Yellow) { contents = true }
        }
        Box(
            Modifier.fillMaxWidth().height(3.dp).background(Palette.track),
        ) {
            LinearProgressIndicator(
                progress = { progress.first / 100f },
                modifier = Modifier.fillMaxSize(),
                color = when (AppStyle) {
                    ForgeStyle.CLASSIC -> DayColors.mint
                    ForgeStyle.STUDIO -> Palette.success
                    ForgeStyle.PIXEL -> Palette.cta
                },
                trackColor = Palette.track,
                drawStopIndicator = {},
            )
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val showToc = maxWidth >= 700.dp
            val showInspector = maxWidth >= 1080.dp

            Row(Modifier.fillMaxSize()) {
                // Left Table of Contents sidebar (full chapter list always visible on desktop!)
                if (showToc) {
                    LessonTocSidebar(
                        chapters = chapters,
                        currentSection = currentSection,
                        lessonId = lesson.id,
                        tools = tools,
                        onJump = ::jump,
                    )
                    VerticalDivider(color = Outline.copy(alpha = 0.22f))
                }

                // Center full-lesson continuous scroll
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        Modifier.widthIn(max = 840.dp).fillMaxSize(),
                        list,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                    ) {
                        itemsIndexed(blocks, key = { i, _ -> i }, contentType = { _, b -> b.type }) { i, b ->
                            if (i == 0) {
                                val demos = lesson.players.size
                                val est = remainingMinutes(remaining[0])
                                ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Mint) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Label(if (demos > 0) "$est min read · ${chapters.size} chapters · $demos demos" else "$est min read · ${chapters.size} chapters")
                                            Spacer(Modifier.height(4.dp))
                                            Title(lesson.title, 22)
                                        }
                                        Chip("${progress.first}% read", Paper)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Meta("Click any paragraph to highlight sentences or add a note.")
                                }
                                Spacer(Modifier.height(16.dp))
                            }

                            chapterByStart[i]?.let { (chapIdx, ch) ->
                                if (chapIdx > 0) {
                                    HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 14.dp), color = Outline.copy(alpha = 0.22f))
                                }
                                if (b.type == "section") {
                                    Row(
                                        Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Chip("Chapter ${chapIdx + 1}", Mint)
                                        Title(ch.name, 20, Modifier.weight(1f))
                                    }
                                }
                            }

                            Box(
                                Modifier.fillMaxWidth().padding(
                                    bottom = when (b.type) {
                                        "section" -> 0.dp
                                        "heading" -> 8.dp
                                        "point" -> 8.dp
                                        else -> 14.dp
                                    },
                                ),
                            ) {
                                when (b.type) {
                                    "section" -> Unit
                                    "deck" -> Deck(
                                        b, playerBounds, tools, ReadingMark(lesson.id, i, "animation"),
                                        !settings && !contents && activeDeck == b.label,
                                    ) { activeDeck = it }
                                    "link" -> StudyLink(
                                        vm.course.title(b.text) ?: b.label,
                                        "",
                                        if (b.text.startsWith("article/")) Icons.AutoMirrored.Outlined.MenuBook else Icons.Outlined.Code,
                                    ) {
                                        if (b.text.startsWith("https:") || b.text.startsWith("http:")) context.external(b.text) else nav.navigate(b.text)
                                    }
                                    else -> StudyBlock(b, tools, ReadingMark(lesson.id, i, "note"), lesson.title)
                                }
                            }

                            chapterEnds[i]?.let { ch ->
                                val chId = "${lesson.id}/${ch.start}"
                                val chComplete = chId in tools.completedAt
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (chComplete) Mint.copy(alpha = 0.65f) else Paper)
                                        .border(1.dp, Outline.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        .clickable { vm.completeLearningChapter(lesson, ch.start, ch.name) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        if (chComplete) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        null,
                                        Modifier.size(17.dp),
                                        tint = if (chComplete) Palette.success else Muted,
                                    )
                                    Text(
                                        if (chComplete) "Completed: ${ch.name}" else "Mark \"${ch.name}\" complete",
                                        color = Ink,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (i == blocks.lastIndex) {
                                Spacer(Modifier.height(14.dp))
                                TopicReviewLink(topic, nav)
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (topic.problems.isNotEmpty()) {
                                        ForgeButton("Practice ${topic.name} (${topic.problems.size})", {
                                            nav.topic(vm, topic.name)
                                        }, Paper)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (next != null) {
                                        ForgeButton("Next lesson: ${next.title} →", {
                                            nav.navigate("article/${next.id}") {
                                                popUpTo(nav.currentDestination!!.id) { inclusive = true }
                                            }
                                        }, Yellow)
                                    }
                                }
                                Spacer(Modifier.height(24.dp))
                            }
                        }
                    }
                }

                // Right Lesson Context Inspector (shown on wide monitors when split browser is closed!)
                if (showInspector) {
                    VerticalDivider(color = Outline.copy(alpha = 0.22f))
                    LessonInspectorSidebar(
                        lesson = lesson,
                        chapters = chapters,
                        completedChapters = completedChapters,
                        progressPct = progress.first,
                        minutesLeft = progress.second,
                        tools = tools,
                        next = next,
                        onJump = ::jump,
                        onOpenNext = {
                            if (next != null) nav.navigate("article/${next.id}") {
                                popUpTo(nav.currentDestination!!.id) { inclusive = true }
                            } else nav.topic(vm, topic.name)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonTocSidebar(
    chapters: List<Chapter>,
    currentSection: Int,
    lessonId: String,
    tools: ReadingTools,
    onJump: (Int) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val shown = remember(chapters, filter) {
        chapters.withIndex().filter { (_, ch) ->
            filter.isBlank() || ch.name.contains(filter.trim(), ignoreCase = true)
        }
    }
    Column(
        Modifier.width(248.dp).fillMaxHeight().background(Palette.navBg.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("Contents (${chapters.size})")
            SearchBox(filter, "Filter chapters…") { filter = it }
        }
        HorizontalDivider(color = Outline.copy(alpha = 0.2f))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(shown, key = { (_, ch) -> ch.start }) { (idx, ch) ->
                val active = idx == currentSection
                val done = "$lessonId/${ch.start}" in tools.completedAt
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) SelectionFill else Color.Transparent)
                        .clickable { onJump(ch.start) }
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (done) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            "Done",
                            Modifier.size(14.dp),
                            tint = if (active) AccentInk else Palette.success,
                        )
                    } else {
                        Text(
                            "${idx + 1}.",
                            color = if (active) AccentInk else Muted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        ch.name,
                        color = if (active) AccentInk else Ink,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonInspectorSidebar(
    lesson: Reading,
    chapters: List<Chapter>,
    completedChapters: Int,
    progressPct: Int,
    minutesLeft: Int,
    tools: ReadingTools,
    next: Reading?,
    onJump: (Int) -> Unit,
    onOpenNext: () -> Unit,
) {
    val savedMarks = tools.saved.entries.filter { it.key.lesson == lesson.id }
    LazyColumn(
        Modifier.width(276.dp).fillMaxHeight().background(Palette.navBg.copy(alpha = 0.4f)),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ForgeCard(Paper) {
                Label("Lesson progress")
                Spacer(Modifier.height(4.dp))
                Title("$progressPct% complete", 17)
                Meta("$completedChapters of ${chapters.size} chapters · ${if (minutesLeft == 0) "Finished" else "~$minutesLeft min left"}")
                Spacer(Modifier.height(8.dp))
                ProgressBar(completedChapters, chapters.size.coerceAtLeast(1), Mint)
            }
        }
        if (lesson.players.isNotEmpty()) {
            item {
                ForgeCard(Paper) {
                    Label("Interactive demos (${lesson.players.size})")
                    Spacer(Modifier.height(6.dp))
                    lesson.players.forEach { demo ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .clickable { onJump(demo.block) }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(Icons.Outlined.Slideshow, null, Modifier.size(15.dp), tint = Palette.success)
                            Text(demo.title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Chip("${demo.frames}", Cream)
                        }
                    }
                }
            }
        }
        item {
            ForgeCard(Paper) {
                Label("Notes & highlights (${savedMarks.size})")
                Spacer(Modifier.height(6.dp))
                if (savedMarks.isEmpty()) {
                    Meta("Click any paragraph in the lesson to highlight sentences or save a personal note.")
                } else {
                    savedMarks.take(8).forEach { (mark, value) ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .clickable { onJump(mark.block) }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                        ) {
                            Text(mark.kind.replaceFirstChar { it.uppercase() }, color = Palette.success, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(value, color = Ink, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item {
            ForgeButton(
                if (next != null) "Next: ${next.title} →" else "Practice this topic →",
                onOpenNext,
                Yellow,
                fullWidth = true,
            )
        }
    }
}

@Composable
private fun ChapterMenu(
    chapters: List<Chapter>,
    blocks: List<Block>,
    current: Int,
    lessonId: String,
    tools: ReadingTools,
    close: () -> Unit,
    jump: (Int) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val hits = remember(search) {
        blocks.indices.filter { index ->
            val b = blocks[index]
            index == 0 || b.type == "section" || b.type == "deck" || (search.isNotBlank() && b.type in listOf("text", "point", "heading", "link"))
        }.mapNotNull { index ->
            val b = blocks[index]
            val name = when {
                b.type == "section" || b.type == "deck" -> b.text
                index == 0 && search.isBlank() -> "Overview"
                b.type == "link" -> b.label
                else -> b.text.replace("**", "").replace("`", "")
            }
            if (name.contains(search.trim(), true)) index to name else null
        }
    }
    DesktopModalDialog(onDismissRequest = close, title = "Find in Lesson") {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Title("Contents & Search", 18, Modifier.weight(1f))
                RoundAction(Icons.Outlined.Close, "Close", click = close)
            }
            Spacer(Modifier.height(8.dp))
            SearchBox(search, "Find in this lesson") { search = it }
            Spacer(Modifier.height(8.dp))
            if (hits.isEmpty()) Text("No matches", Modifier.padding(16.dp), color = Muted)
            key(search) {
                LazyColumn(state = rememberLazyListState(if (search.isNotEmpty()) 0 else hits.indexOfFirst { it.first == chapters[current].start }.coerceAtLeast(0))) {
                    items(hits) { (index, name) ->
                        val deck = blocks[index].type == "deck"
                        Row(
                            Modifier.fillMaxWidth().clickable { jump(index) }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if ("$lessonId/$index" in tools.completedAt) Icon(Icons.Outlined.CheckCircle, "Chapter complete", Modifier.size(16.dp), tint = Ink)
                            if (deck) Icon(Icons.Outlined.Slideshow, "Demo", Modifier.size(16.dp), tint = Ink)
                            Text(
                                name,
                                modifier = if (index == chapters[current].start) Modifier.background(Yellow) else Modifier,
                                color = if (index == chapters[current].start) DayColors.ink else Ink,
                                fontSize = 13.5.sp,
                                fontWeight = if (deck) FontWeight.Normal else FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider(color = Ink.copy(alpha = 0.16f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ink) }
}

private val emphasis = Regex("\\*\\*([^*]+)\\*\\*")
private fun richText(text: String, palette: ForgeColors) = buildAnnotatedString {
    fun inline(value: String) = buildInlineCodeAnnotatedString(value, palette.inlineCode, palette.ink)
    var start = 0
    for (m in emphasis.findAll(text)) {
        append(inline(text.substring(start, m.range.first)))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(inline(m.groupValues[1])) }
        start = m.range.last + 1
    }
    append(inline(text.substring(start)))
}

@Composable
internal fun StudyBlock(b: Block, tools: ReadingTools? = null, note: ReadingMark? = null, lessonTitle: String = "") {
    val size = tools?.fontSize ?: DEFAULT_READING_SIZE
    val gap = tools?.spacing ?: DEFAULT_READING_GAP
    val bodyStyle = lessonBodyStyle(size.coerceAtMost(19), gap.coerceAtMost(10))
    when (b.type) {
        "section" -> Title(b.text, 19, Modifier.padding(top = 10.dp))
        "heading" -> LessonHeading(b.text, size.coerceAtMost(18), Modifier.padding(top = 8.dp))
        "snippet" -> Snippet(b)
        "table" -> StudyTable(b.rows, size, gap)
        "figure" -> Graphic(b.text, b.label)
        "cost" -> Column(Modifier.fillMaxWidth().plate(if (b.text.startsWith("Time")) Mint else Lavender, 10, 2).padding(12.dp)) {
            Label(b.text.substringBefore(':'))
            Text(b.text.substringAfter(':').trim(), Modifier.padding(top = 5.dp), color = Ink, style = bodyStyle)
        }
        else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (b.type == "point") {
                if (b.label.isBlank()) Box(Modifier.width(18.dp), contentAlignment = Alignment.TopCenter) {
                    Text("•", color = Muted, style = bodyStyle)
                } else Box(
                    Modifier.widthIn(min = 24.dp).heightIn(min = 24.dp).plate(Yellow, 7).padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(b.label, color = DayColors.ink, style = bodyStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
                }
            }
            val palette = Palette
            val text = remember(b.text, palette) { richText(b.text, palette) }
            if (tools != null && note != null) ReadingParagraph(text, tools, note, lessonTitle, Modifier.weight(1f))
            else Box(Modifier.weight(1f)) {
                SelectionContainer { Text(text, color = Ink, style = bodyStyle) }
            }
        }
    }
}

@Composable
private fun StudyTable(rows: List<List<String>>, size: Int, gap: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth().plate(Paper)) {
        val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val cellWidth = maxOf((if (columns <= 3) 112 else 152).dp * (size / DEFAULT_READING_SIZE.toFloat()), maxWidth / columns)
        val palette = Palette
        val cellStyle = lessonBodyStyle((size - 2).coerceAtLeast(13), (gap - 3).coerceAtLeast(4)).copy(fontFeatureSettings = "tnum")
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            rows.forEachIndexed { i, row ->
                Row(Modifier.height(IntrinsicSize.Min).background(if (i == 0) Mint else Paper)) {
                    row.forEach { cell ->
                        Text(
                            remember(cell, palette) { richText(cell, palette) },
                            Modifier.width(cellWidth).fillMaxHeight().border(0.5.dp, Outline).padding(10.dp),
                            color = Ink,
                            style = cellStyle,
                            fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Snippet(b: Block) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    Column(Modifier.fillMaxWidth().plate(DayColors.ink).padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(b.label.ifBlank { "Example" }, Modifier.weight(1f), color = DayColors.mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            IconButton(copyAction(b.label, b.text, "Example") { copied = true }) {
                Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, "Copy", Modifier.size(17.dp), tint = DayColors.paper)
            }
        }
        SelectionContainer {
            Text(
                b.text,
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace,
                color = DayColors.paper,
            )
        }
    }
}

@Composable
private fun Graphic(file: String, description: String) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val bitmap = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("art/$file.webp").use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }
    }.value
    if (bitmap == null) { Spacer(Modifier.fillMaxWidth().aspectRatio(2f)); return }
    Box(Modifier.fillMaxWidth().plate(DayColors.ink, 10).clickable(onClickLabel = "Enlarge diagram") { expanded = true }) {
        Image(bitmap, description, Modifier.fillMaxWidth().heightIn(max = 420.dp).aspectRatio(bitmap.width.toFloat() / bitmap.height), contentScale = ContentScale.Fit)
    }
    if (expanded) DesktopModalDialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false), title = description.ifBlank { "Diagram" }) {
        var zoom by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val transform = rememberTransformableState { scale, pan, _ ->
            zoom = (zoom * scale).coerceIn(1f, 8f)
            offset = if (zoom == 1f) Offset.Zero else offset + pan
        }
        Box(Modifier.fillMaxSize().background(DayColors.ink)) {
            Image(
                bitmap, description,
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom; scaleY = zoom; translationX = offset.x; translationY = offset.y
                }.transformable(transform),
            )
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundAction(Icons.Outlined.ZoomIn, "Zoom in") { zoom = (zoom * 1.5f).coerceAtMost(8f) }
                RoundAction(Icons.Outlined.ZoomOutMap, "Fit image") { zoom = 1f; offset = Offset.Zero }
                RoundAction(Icons.Outlined.Close, "Close", Yellow) { expanded = false }
            }
        }
    }
}
