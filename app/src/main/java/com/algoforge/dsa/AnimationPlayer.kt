package com.algoforge.dsa

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable internal fun DemoLink(course: Course, nav: NavHostController, demo: Demo) {
    ListLink(demo.title, course.readings.getValue(demo.lessonId).title,
        Icons.Outlined.Slideshow, Mint) { nav.navigate("animation/${demo.lessonId}/${demo.block}") }
}

@Composable internal fun AnimationLibrary(course: Course, nav: NavHostController) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(query,course) {
        val term = query.trim()
        course.lessons.mapNotNull { lesson ->
            val demos = lesson.players.filter {
                it.title.contains(term,true) || lesson.title.contains(term,true) || lesson.topic.contains(term,true)
            }
            if (demos.isEmpty()) null else lesson to demos
        }
    }
    val list = rememberLazyListState()
    var lastQuery by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (lastQuery != query) list.scrollToItem(0)
        lastQuery = query
    }
    Column {
        TopLine(nav, "Animations")
        Box(Modifier.padding(horizontal=Gutter)) {
            SearchBox(query, "Find an animation or lesson") { query=it }
        }
        LazyColumn(Modifier.fillMaxSize(),list,contentPadding=FeedPadding,
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                if (matches.isEmpty()) Meta("No matches. Try another title or topic.")
                else {
                    val count = matches.sumOf { it.second.size }
                    Meta("$count " + (if (count==1) "animation" else "animations") +
                        " in ${matches.size} " + (if (matches.size==1) "lesson" else "lessons"))
                }
            }
            matches.forEach { (lesson,demos) ->
                item(key=lesson.id) {
                    Title(lesson.title,19,Modifier.padding(top=6.dp))
                }
                items(demos,key={ "${it.lessonId}/${it.block}" }) { demo ->
                    Row(Modifier.fillMaxWidth().plate(Paper,15,3)
                        .clickable { nav.navigate("animation/${demo.lessonId}/${demo.block}") }
                        .padding(12.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.PlayArrow,null,Modifier.size(38.dp).plate(Yellow,19).padding(7.dp))
                        Text(demo.title,Modifier.weight(1f),fontWeight=FontWeight.Bold)
                        Chip("${demo.frames} slides",Mint)
                    }
                }
            }
        }
    }
}

private enum class Pace(val label: String, val millis: Long) {
    Slow("Slow",2500L), Normal("Normal",1350L), Fast("Fast",650L)
}

private data class Slide(val index: Int, val bitmap: ImageBitmap)

@Composable internal fun Deck(b: Block, playerBounds: DpSize, tools: ReadingTools, bookmark: ReadingMark, playing: Boolean, activate: (String?) -> Unit) {
    val last = b.captions.lastIndex
    var target by remember(b.label) { mutableIntStateOf(tools.frame(b.label).coerceIn(0, last)) }
    var speed by rememberSaveable { mutableStateOf(Pace.Normal) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val assets = LocalContext.current.assets
    // Keep the last complete frame and its own caption visible until decoding finishes.
    val slide by produceState<Slide?>(null, b.label, target) {
        val frame = target
        val file = "art/s${b.label.toInt()+frame}.webp"
        value = withContext(Dispatchers.IO) {
            assets.open(file).use { Slide(frame, BitmapFactory.decodeStream(it).asImageBitmap()) }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val active by rememberUpdatedState(playing)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && active) activate(null)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (active) activate(null)
        }
    }
    LaunchedEffect(playing, target, speed, slide) {
        if (playing && slide?.index == target) {
            if (target == last) activate(null)
            else {
                delay(speed.millis)
                target++
            }
        }
    }
    fun seek(frame: Int) {
        activate(null)
        target=frame.coerceIn(0,last)
    }
    fun toggle() {
        if (!playing && target==last) target=0
        activate(if (playing) null else b.label)
    }
    LaunchedEffect(slide?.index) {
        slide?.let { tools.rememberFrame(b.label, it.index) }
    }
    val index = slide?.index ?: target
    val caption = b.captions[index]
    val controls = @Composable {
        PlaybackControls(target,last,playing,speed,::seek,::toggle) { speed=it }
    }
    val heading = @Composable {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Title(b.text,18,Modifier.weight(1f))
            Chip("${index+b.firstStep} / ${last+b.firstStep}",Mint)
            RoundAction(if (expanded) Icons.Outlined.Close else Icons.Outlined.OpenInFull,
                if (expanded) "Close full screen" else "Full screen", if (expanded) Yellow else Paper) {
                expanded=!expanded
            }
        }
    }
    Column(Modifier.fillMaxWidth().plate(Paper,18,4)) {
        Box(Modifier.padding(start=14.dp,end=8.dp,top=7.dp,bottom=7.dp)) { heading() }
        Box(Modifier.fillMaxWidth().background(DayColors.ink).clickable(onClickLabel="View full screen") { expanded=true }
            .padding(6.dp), contentAlignment=Alignment.Center) {
            val bitmap = slide?.bitmap
            if (bitmap==null) Box(Modifier.fillMaxWidth().heightIn(max=380.dp).aspectRatio(b.aspect))
            else Image(bitmap, caption, Modifier.fillMaxWidth().heightIn(max=380.dp)
                .aspectRatio(b.aspect))
        }
        Column(Modifier.padding(horizontal=13.dp).padding(top=12.dp,bottom=9.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(caption,fontSize=15.sp,lineHeight=21.sp,color=Ink,modifier=Modifier.weight(1f).heightIn(min=42.dp))
                AskButton(beforeOpen={ activate(null) }) {
                    HelpContext(b.text, "Animation step ${index+b.firstStep} of ${last+b.firstStep}\n" +
                        b.captions.subList((index-2).coerceAtLeast(0),index+1).joinToString("\n"))
                }
                val saved = tools[bookmark] != null
                RoundAction(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    if (saved) "Remove animation bookmark" else "Bookmark animation", if (saved) Yellow else Paper) {
                    tools.save(bookmark, if (saved) null else b.text)
                }
            }
            if (!expanded) controls() else Spacer(Modifier.height(96.dp))
        }
    }
    if (expanded) Dialog({ expanded=false }, properties=DialogProperties(usePlatformDefaultWidth=false)) {
        var focus by remember { mutableStateOf(false) }
        // Android 15 may report the entire display to a dialog, including its cutout.
        // Keep the controls inside the same safe area as the underlying reader.
        BoxWithConstraints(Modifier.size(playerBounds).background(if (focus) DayColors.ink else Cream)) {
            val landscape = maxWidth>maxHeight && maxWidth>=580.dp
            val panel = @Composable {
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    heading()
                    Text(caption,Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()),
                        color=Ink,fontSize=15.sp,lineHeight=21.sp)
                    controls()
                }
            }
            if (focus) {
                ZoomSlide(slide?.bitmap,caption,Modifier.fillMaxSize()) { focus=false }
                RoundAction(Icons.Outlined.FullscreenExit,"Show controls",Yellow) { focus=false }
            } else if (landscape) {
                Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
                    ZoomSlide(slide?.bitmap,caption,Modifier.weight(1f).fillMaxHeight()) { focus=true }
                    Box(Modifier.width(310.dp)) { panel() }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal=14.dp,vertical=8.dp)) { heading() }
                    ZoomSlide(slide?.bitmap,caption,Modifier.weight(1f).fillMaxWidth(), Cream) { focus=true }
                    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=7.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Outlined.ZoomIn,null,Modifier.size(19.dp),tint=Muted)
                        Meta("Pinch to zoom  ·  Tap the slide to hide controls")
                    }
                    Column(Modifier.fillMaxWidth().padding(12.dp).plate(Paper,18,4).padding(12.dp)) {
                        Text(caption,Modifier.heightIn(max=this@BoxWithConstraints.maxHeight*0.22f).verticalScroll(rememberScrollState()),
                            color=Ink,lineHeight=23.sp)
                        controls()
                    }
                }
            }
        }
    }
}

@Composable private fun ZoomSlide(image: ImageBitmap?, caption: String, modifier: Modifier, background: androidx.compose.ui.graphics.Color = DayColors.ink, toggle: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { scale,pan,_ ->
        zoom=(zoom*scale).coerceIn(1f,8f)
        offset=if (zoom==1f) Offset.Zero else offset+pan
    }
    Box(modifier.background(background).graphicsLayer { clip=true }.transformable(transform)
        .pointerInput(Unit) {
            detectTapGestures(onTap={ toggle() },onDoubleTap={
                offset=Offset.Zero
                zoom=if (zoom>1f) 1f else 2f
            })
        }) {
        if (image!=null) Image(image,caption,Modifier.fillMaxSize().graphicsLayer {
            scaleX=zoom; scaleY=zoom; translationX=offset.x; translationY=offset.y
        })
    }
}

@Composable private fun PlaybackControls(index: Int, last: Int, playing: Boolean, pace: Pace,
                                         seek: (Int) -> Unit, toggle: () -> Unit, changePace: (Pace) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column {
        Slider(index.toFloat(), { seek(it.roundToInt()) }, Modifier.fillMaxWidth()
            .semantics { contentDescription="Slide position" }, valueRange=0f..last.toFloat(),
            steps=if (last<=24) last-1 else 0, colors=SliderDefaults.colors(thumbColor=Ink, activeTrackColor=DayColors.yellow,
                inactiveTrackColor=Cream,activeTickColor=DayColors.ink,inactiveTickColor=Muted))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
            verticalAlignment=Alignment.CenterVertically) {
            IconButton({ seek(0) },Modifier.size(40.dp),enabled=index>0 || playing) {
                Icon(Icons.Outlined.RestartAlt,"Reset")
            }
            IconButton({ seek(index-1) },Modifier.size(40.dp),enabled=index>0) {
                Icon(Icons.Outlined.SkipPrevious,"Previous slide")
            }
            RoundAction(when { playing -> Icons.Outlined.Pause; index==last -> Icons.Outlined.Replay
                else -> Icons.Outlined.PlayArrow },
                when { playing -> "Pause"; index==last -> "Replay"; else -> "Play" },Yellow,toggle)
            IconButton({ seek(index+1) },Modifier.size(40.dp),enabled=index<last) {
                Icon(Icons.Outlined.SkipNext,"Next slide")
            }
            Box {
                Box(Modifier.heightIn(min=44.dp).clickable(onClickLabel="Playback speed") { menu=true },
                    contentAlignment=Alignment.Center) {
                    Text(pace.label,Modifier.plate(Lavender,11).padding(horizontal=9.dp,vertical=7.dp),
                        color=Ink,fontWeight=FontWeight.Bold,fontSize=13.sp,lineHeight=18.sp)
                }
                DropdownMenu(menu,{ menu=false },Modifier.background(Paper)) {
                    Pace.entries.forEach { option ->
                        DropdownMenuItem(text={ Text(option.label,color=Ink) },
                            modifier=Modifier.background(if (pace==option) Yellow else Paper),
                            onClick={ changePace(option); menu=false })
                    }
                }
            }
        }
    }
}
