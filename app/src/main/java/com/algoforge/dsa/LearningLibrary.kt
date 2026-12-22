package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun Context.external(url: String) {
    if (!url.startsWith("https://")) return
    val uri = Uri.parse(url)
    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show()
        return
    }
    (applicationContext as AlgoForgeApplication).leetCode.onLinkOpened(uri)
}

internal data class Chapter(val name: String,val start: Int,val end: Int)

internal fun chapters(blocks: List<Block>): List<Chapter> {
    val heads = blocks.indices.filter { blocks[it].type=="section" }
    val starts = (listOf(0) + heads).distinct()
    return starts.mapIndexed { i,start ->
        val name = if (blocks[start].type=="section") blocks[start].text else "Overview"
        Chapter(name,start,starts.getOrElse(i+1) { blocks.size })
    }
}

@Composable internal fun Reader(vm: AlgoViewModel, nav: NavHostController, playerBounds: DpSize, lesson: Reading, openAt: Int? = null) {
    val blocks = lessonBlocks(lesson.id) ?: return Loading()
    val chapters = remember(blocks) { chapters(blocks) }
    val context = LocalContext.current
    val initial = remember { (openAt ?: (vm.position(lesson)-1)).coerceIn(0,blocks.lastIndex) }
    val tools = vm.readingTools
    var settings by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableIntStateOf(if (openAt == null) vm.readingOffset(lesson.id) else 0) }
    var section by rememberSaveable { mutableIntStateOf(chapters.indexOfLast { it.start<=initial }) }
    var anchor by rememberSaveable { mutableIntStateOf(initial) }
    var contents by rememberSaveable { mutableStateOf(false) }
    val chapter = chapters[section]
    val scope = rememberCoroutineScope()
    val topic = vm.course.topics.first { it.name==lesson.topic }
    val next = topic.lessons.getOrNull(topic.lessons.indexOf(lesson)+1)
    LaunchedEffect(lesson.id) { vm.opened("article/${lesson.id}") }
    val list = rememberSaveable(section, saver=LazyListState.Saver) {
        LazyListState((anchor-chapter.start).coerceAtLeast(0), offset)
    }
    val chapterId = "${lesson.id}/${chapter.start}"
    val complete = chapterId in tools.completedAt
    fun savePosition() {
        vm.rememberPosition(lesson.id, 1 + chapter.start + list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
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
    val progress by remember(list) {
        derivedStateOf {
            val layout = list.layoutInfo
            val bottom = layout.visibleItemsInfo.lastOrNull()
            val index = (chapter.start + (bottom?.index ?: 0)).coerceIn(blocks.indices)
            val fraction = if (bottom == null) 0f else
                ((layout.viewportEndOffset - bottom.offset).toFloat() / bottom.size.coerceAtLeast(1)).coerceIn(0f, 1f)
            val left = remaining[index] - ((remaining[index] - remaining[index + 1]) * fraction).toInt()
            val percent = if (remaining[0] == 0) 0 else ((remaining[0] - left) * 100 / remaining[0])
            percent to remainingMinutes(left)
        }
    }
    fun jump(index: Int) {
        val target = chapters.indexOfLast { it.start<=index }
        offset=0
        anchor=index
        if (target==section) scope.launch { list.scrollToItem(index-chapter.start) }
        else section=target
        contents=false
    }
    var activeDeck by remember { mutableStateOf<String?>(null) }
    if (settings) ReadingSettings(tools) { settings=false }
    if (contents) ChapterMenu(chapters,blocks,section,lesson.id,tools,{ contents=false },::jump)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),
            verticalAlignment=Alignment.CenterVertically) {
            RoundAction(Icons.Outlined.ArrowBack,"Back") { nav.popBackStack() }
            Column(Modifier.weight(1f).clickable { contents=true }.padding(horizontal=8.dp)) {
                Label("Lesson ${vm.course.lessons.indexOf(lesson)+1}   /   ${section+1} of ${chapters.size}")
                Text(lesson.title,fontSize=15.sp,lineHeight=20.sp,color=Ink,
                    fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            AskButton(beforeOpen={ activeDeck=null }) {
                val visible = blocks.subList(chapter.start,chapter.end)
                lessonHelp(lesson,chapter.name,visible,list.firstVisibleItemIndex.coerceIn(visible.indices))
            }
            RoundAction(Icons.Outlined.TextFields,"Reading settings") { settings=true }
            RoundAction(Icons.Outlined.FormatListBulleted,"Search contents",Yellow) { contents=true }
        }
        Box(Modifier.padding(horizontal=18.dp).fillMaxWidth().height(if(AppStyle==ForgeStyle.STUDIO) 5.dp else 10.dp)
            .clip(RoundedCornerShape(8.dp)).background(Palette.track)) {
            LinearProgressIndicator(progress={ progress.first / 100f },
                modifier=Modifier.fillMaxSize(),
                color=when(AppStyle) { ForgeStyle.CLASSIC -> DayColors.mint; ForgeStyle.STUDIO -> Palette.success; ForgeStyle.PIXEL -> Palette.cta },
                trackColor=Palette.track,drawStopIndicator={})
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=4.dp),
            horizontalArrangement=Arrangement.SpaceBetween) {
            Meta("${progress.first}% of lesson")
            Meta(if (progress.second == 0) "End of lesson" else "~${progress.second} min left")
        }
        val visible=blocks.subList(chapter.start,chapter.end)
        LazyColumn(Modifier.weight(1f).widthIn(max=720.dp).fillMaxWidth().align(Alignment.CenterHorizontally),list,
            contentPadding=PaddingValues(20.dp,20.dp,20.dp,28.dp)) {
            itemsIndexed(visible,key={ i,_ -> chapter.start+i },contentType={ _,b -> b.type }) { i,b ->
                if (i==0) {
                    val words = remaining[chapter.start] - remaining[chapter.end]
                    val demos=visible.count { it.type=="deck" }
                    val estimate = "${maxOf(1,(words+199)/200)} min read"
                    Column(Modifier.fillMaxWidth().plate(if(AppStyle==ForgeStyle.PIXEL) Palette.heroBg else Mint,18,4).padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Text((if (demos>0) "$estimate   •   $demos demo"+if (demos==1) "" else "s" else estimate).let { if(AppStyle==ForgeStyle.PIXEL) it else it.uppercase() },
                            color=if(AppStyle==ForgeStyle.PIXEL) Palette.heroMuted else Muted, fontSize=11.sp, fontWeight=FontWeight.Bold, letterSpacing=1.sp)
                        Text(if (chapter.start==0 && b.type!="section") lesson.title else chapter.name,
                            color=if(AppStyle==ForgeStyle.PIXEL) Palette.heroInk else Ink,
                            fontFamily=DisplayFamily, fontWeight=FontWeight.Bold,
                            fontSize=maxOf(24,tools.fontSize+7).sp, lineHeight=(maxOf(24,tools.fontSize+7)+5).sp)
                    }
                    if (chapter.start == 0) Meta("Tap a paragraph to highlight or add a note.", Modifier.padding(top=12.dp))
                    Spacer(Modifier.height(20.dp))
                }
                Box(Modifier.fillMaxWidth().padding(bottom=when (b.type) {
                    "section" -> 0.dp
                    "heading" -> 10.dp
                    "point" -> 10.dp
                    else -> 18.dp
                })) {
                when (b.type) {
                    "section" -> Unit
                    "deck" -> Deck(b, playerBounds, tools, ReadingMark(lesson.id, chapter.start+i, "animation"),
                        !settings && !contents && activeDeck==b.label) { activeDeck=it }
                    "link" -> StudyLink(vm.course.title(b.text) ?: b.label,"",
                        if (b.text.startsWith("article/")) Icons.Outlined.MenuBook else Icons.Outlined.Code) {
                        if (b.text.startsWith("https:")) context.external(b.text) else nav.navigate(b.text)
                    }
                    else -> StudyBlock(b, tools, ReadingMark(lesson.id, chapter.start+i, "note"),lesson.title)
                }
                }
                // Keep the footer in the last block so every scroll anchor maps to course content.
                if (i == visible.lastIndex) {
                    Column(Modifier.padding(top=18.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth().plate(when {
                                complete -> Mint
                                AppStyle == ForgeStyle.STUDIO -> Palette.cta
                                AppStyle == ForgeStyle.PIXEL -> Palette.surfaceHigh
                                else -> Yellow
                            }, 16, 3)
                            .clickable { vm.completeLearningChapter(lesson,chapter.start,chapter.name) }.padding(14.dp),
                            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            val tColor = when {
                                complete -> if(AppStyle==ForgeStyle.PIXEL) Palette.secondaryInk else Ink
                                AppStyle == ForgeStyle.STUDIO -> Palette.ctaInk
                                else -> Ink
                            }
                            Icon(if (complete) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint=tColor)
                            Text(if (complete) "Chapter complete · Undo" else "Mark chapter complete",
                                color=tColor, fontWeight=FontWeight.Bold)
                        }
                        if (section==chapters.lastIndex) {
                            TopicReviewLink(topic, nav)
                            if (topic.problems.isNotEmpty()) StudyLink("Practice ${topic.name}","${topic.problems.size} problems",
                                Icons.Outlined.Code) { nav.topic(vm,topic.name) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical=9.dp,horizontal=16.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            if (section>0) RoundAction(Icons.Outlined.ChevronLeft,"Previous section") { jump(chapters[section-1].start) }
            val following=chapters.getOrNull(section+1)
            Row(Modifier.weight(1f).plate(when(AppStyle) { ForgeStyle.CLASSIC -> Yellow; else -> Palette.cta },16,4).clickable {
                when {
                    following!=null -> jump(following.start)
                    next!=null -> nav.navigate("article/${next.id}") { popUpTo(nav.currentDestination!!.id) { inclusive=true } }
                    else -> nav.topic(vm,topic.name)
                }
            }.heightIn(min=52.dp).padding(horizontal=14.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                val fg = if(AppStyle==ForgeStyle.CLASSIC) Ink else Palette.ctaInk
                Column(Modifier.weight(1f)) {
                    Text(when { following!=null -> "Next section"; next!=null -> "Next lesson"; else -> "Finish lesson" }.uppercase(),
                        color=fg.copy(alpha=0.78f), fontSize=10.sp, fontWeight=FontWeight.Bold, letterSpacing=1.sp)
                    Text(following?.name ?: next?.title ?: topic.name,fontSize=14.sp,lineHeight=20.sp,fontWeight=FontWeight.Bold,
                        color=fg,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                Icon(Icons.Outlined.ArrowForward,null,tint=fg)
            }
        }
    }
}

@Composable private fun ChapterMenu(chapters: List<Chapter>, blocks: List<Block>, current: Int,
                                     lessonId: String, tools: ReadingTools,
                                     close: () -> Unit, jump: (Int) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val hits = remember(search) {
        blocks.indices.filter { index ->
            val b=blocks[index]
            index==0 || b.type=="section" || b.type=="deck" || (search.isNotBlank() && b.type in listOf("text","point","heading","link"))
        }.mapNotNull { index ->
            val b=blocks[index]
            val name = when {
                b.type=="section" || b.type=="deck" -> b.text
                index==0 && search.isBlank() -> "Overview"
                b.type=="link" -> b.label
                else -> b.text.replace("**","").replace("`","")
            }
            if (name.contains(search.trim(),true)) index to name else null
        }
    }
    Dialog(close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.padding(17.dp).widthIn(max=570.dp).fillMaxWidth().fillMaxHeight(0.86f)
            .plate(Cream,20,5).padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Title("Contents",22,Modifier.weight(1f))
                RoundAction(Icons.Outlined.Close,"Close",click=close)
            }
            OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),singleLine=true,
                placeholder={ Text("Find in this lesson",color=Muted) },
                leadingIcon={ Icon(Icons.Outlined.Search,null,tint=Muted) },
                colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Ink,unfocusedTextColor=Ink,
                    focusedBorderColor=Ink,unfocusedBorderColor=Ink.copy(alpha=0.24f),cursorColor=Ink))
            if (hits.isEmpty()) Text("No matches",Modifier.padding(16.dp),color=Muted)
            key(search) {
                LazyColumn(state=rememberLazyListState(if (search.isNotEmpty()) 0 else hits.indexOfFirst { it.first==chapters[current].start }.coerceAtLeast(0))) {
                    items(hits) { (index,name) ->
                        val deck=blocks[index].type=="deck"
                        Row(Modifier.fillMaxWidth().clickable { jump(index) }.padding(vertical=14.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            if ("$lessonId/$index" in tools.completedAt) Icon(Icons.Outlined.CheckCircle,"Chapter complete",tint=Ink)
                            if (deck) Icon(Icons.Outlined.Slideshow,"Demo",tint=Ink)
                            Text(name, modifier=if (index==chapters[current].start) Modifier.background(Yellow) else Modifier, color=Ink,
                                fontWeight=if (deck) FontWeight.Normal else FontWeight.Bold,maxLines=3,overflow=TextOverflow.Ellipsis)
                        }
                        HorizontalDivider(color=Ink.copy(alpha=0.24f))
                    }
                }
            }
        }
    }
}

@Composable internal fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment=Alignment.Center) { CircularProgressIndicator(color=Ink) }
}

private val emphasis = Regex("\\*\\*([^*]+)\\*\\*")
private fun richText(text: String, palette: ForgeColors) = buildAnnotatedString {
    fun inline(value: String) = buildInlineCodeAnnotatedString(value,palette.inlineCode,palette.ink)
    var start=0
    for (m in emphasis.findAll(text)) {
        append(inline(text.substring(start, m.range.first)))
        withStyle(SpanStyle(fontWeight=FontWeight.Bold)) { append(inline(m.groupValues[1])) }
        start=m.range.last+1
    }
    append(inline(text.substring(start)))
}

@Composable internal fun StudyBlock(b: Block, tools: ReadingTools? = null, note: ReadingMark? = null, lessonTitle: String = "") {
    val size = tools?.fontSize ?: DEFAULT_READING_SIZE
    val gap = tools?.spacing ?: DEFAULT_READING_GAP
    val bodyStyle = lessonBodyStyle(size, gap)
    when (b.type) {
        "section" -> Title(b.text,23,Modifier.padding(top=12.dp))
        "heading" -> LessonHeading(b.text,size,Modifier.padding(top=10.dp))
        "snippet" -> Snippet(b)
        "table" -> StudyTable(b.rows,size,gap)
        "figure" -> Graphic(b.text,b.label)
        "cost" -> Column(Modifier.fillMaxWidth().plate(if (b.text.startsWith("Time")) Mint else Lavender,16,3).padding(14.dp)) {
            Label(b.text.substringBefore(':'))
            Text(b.text.substringAfter(':').trim(),Modifier.padding(top=7.dp),color=Ink,style=bodyStyle)
        }
        else -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            if (b.type=="point") {
                if (b.label.isBlank()) Box(Modifier.width(22.dp),contentAlignment=Alignment.TopCenter) {
                    Text("•",color=Muted,style=bodyStyle)
                }
                else Box(Modifier.widthIn(min=28.dp).heightIn(min=28.dp).plate(Yellow,9).padding(horizontal=5.dp,vertical=1.dp),
                    contentAlignment=Alignment.Center) {
                    Text(b.label,color=Ink,style=bodyStyle.copy(fontWeight=FontWeight.SemiBold))
                }
            }
            val palette = Palette
            val text = remember(b.text,palette) { richText(b.text,palette) }
            if (tools != null && note != null) ReadingParagraph(text, tools, note,lessonTitle,Modifier.weight(1f))
            else Box(Modifier.weight(1f)) {
                SelectionContainer { Text(text, color=Ink, style=bodyStyle) }
            }
        }
    }
}

@Composable private fun StudyTable(rows: List<List<String>>, size: Int, gap: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth().plate(Paper)) {
        val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val cellWidth = maxOf((if (columns <= 3) 112 else 152).dp * (size / DEFAULT_READING_SIZE.toFloat()), maxWidth / columns)
        val palette = Palette
        val cellStyle = lessonBodyStyle((size-1).coerceAtLeast(14),(gap-2).coerceAtLeast(5)).copy(fontFeatureSettings="tnum")
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            rows.forEachIndexed { i,row ->
                Row(Modifier.height(IntrinsicSize.Min).background(if (i==0) Mint else Paper)) {
                    row.forEach { cell ->
                        Text(remember(cell,palette) { richText(cell,palette) },
                            Modifier.width(cellWidth).fillMaxHeight().border(0.5.dp,Outline).padding(12.dp),
                            color=Ink,style=cellStyle,fontWeight=if (i==0) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable private fun Snippet(b: Block) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied=false } }
    Column(Modifier.fillMaxWidth().plate(DayColors.ink).padding(horizontal=14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(b.label.ifBlank { "Example" },Modifier.weight(1f),color=DayColors.mint,fontWeight=FontWeight.Bold)
            IconButton(copyAction(b.label,b.text,"Example") { copied=true }) {
                Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,"Copy",tint=DayColors.paper)
            }
        }
        SelectionContainer {
            Text(b.text,Modifier.horizontalScroll(rememberScrollState()).padding(bottom=16.dp),
                fontSize=14.sp,lineHeight=22.sp,fontFamily=FontFamily.Monospace,color=DayColors.paper)
        }
    }
}

@Composable private fun Graphic(file: String, description: String) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val bitmap = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,file) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("art/$file.webp").use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }
    }.value
    if (bitmap == null) { Spacer(Modifier.fillMaxWidth().aspectRatio(2f)); return }
    Box(Modifier.fillMaxWidth().plate(DayColors.ink,14).clickable(onClickLabel="Enlarge diagram") { expanded=true }) {
        Image(bitmap,description,Modifier.fillMaxWidth().heightIn(max=420.dp).aspectRatio(bitmap.width.toFloat()/bitmap.height),contentScale=ContentScale.Fit)
    }
    if (expanded) Dialog({ expanded=false },properties=DialogProperties(usePlatformDefaultWidth=false)) {
        var zoom by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val transform = rememberTransformableState { scale,pan,_ ->
            zoom = (zoom*scale).coerceIn(1f,8f)
            offset = if (zoom==1f) Offset.Zero else offset+pan
        }
        Box(Modifier.fillMaxSize().background(DayColors.ink)) {
            Image(bitmap,description,Modifier.fillMaxSize().graphicsLayer {
                scaleX=zoom; scaleY=zoom; translationX=offset.x; translationY=offset.y
            }.transformable(transform))
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                RoundAction(Icons.Outlined.ZoomIn,"Zoom in") { zoom=(zoom*1.5f).coerceAtMost(8f) }
                RoundAction(Icons.Outlined.ZoomOutMap,"Fit image") { zoom=1f; offset=Offset.Zero }
                RoundAction(Icons.Outlined.Close,"Close",Yellow) { expanded=false }
            }
        }
    }
}
