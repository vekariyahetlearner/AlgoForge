package com.algoforge.dsa

import androidx.compose.ui.window.Dialog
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import kotlinx.coroutines.delay



internal data class Approach(val title: String, val blocks: List<Block>) {
    val code = blocks.filter { it.type=="solution" }
    val costs = blocks.filter { it.type=="cost" }
    val steps = blocks.filter { it.type=="point" && it.label.isNotEmpty() }
    val explanation = blocks.filter { it.type !in setOf("solution","cost") && it !in steps &&
        !(it.type=="heading" && it.text in setOf("Intuition","Algorithm","Example Walkthrough")) }
}

internal fun List<Block>.approaches(): List<Approach> {
    val starts = indices.filter { this[it].type=="section" && this[it].text.startsWith("Approach") }
    return starts.mapIndexed { i, start ->
        Approach(this[start].text,subList(start+1,starts.getOrElse(i+1) { size }).filter { it.type!="problem" })
    }
}

// Some lessons finish with an alternative after the author's optimal solution.
internal fun List<Approach>.preferredCodeIndex(): Int {
    val optimal = indexOfLast { it.code.isNotEmpty() && it.title.contains("Optimal", ignoreCase = true) }
    return if (optimal >= 0) optimal else indexOfLast { it.code.isNotEmpty() }
}

@Composable internal fun ProblemDetailScreen(vm: AlgoViewModel, nav: NavHostController, p: Exercise, review: Boolean, resume: Boolean = false) {
    val blocks = lessonBlocks(p.id) ?: return Loading()
    val statement = requireNotNull(blocks.last().statement)
    val approaches = remember(blocks) { blocks.approaches() }
    val prefs = vm.sessions
    val id = p.id
    val tabs = listOf("Problem","Walkthrough","Code")
    val initial = remember(id) { if (resume) problemTab(prefs.getString("$id/tab", null)) else null }
    val method = remember(id) { if (resume) prefs.getInt("$id/method",-1) else -1 }
    var selected by rememberSaveable { mutableIntStateOf(method.takeIf { it in approaches.indices }
        ?: approaches.preferredCodeIndex()) }
    var current by rememberSaveable { mutableStateOf(initial ?: "Problem") }
    var showNotes by rememberSaveable { mutableStateOf(resume && prefs.getString("$id/tab",null)=="Notes") }
    var showStatus by rememberSaveable { mutableStateOf(false) }
    var viewed by rememberSaveable { mutableStateOf(resume && prefs.getBoolean("$id/viewed",false)) }
    var hinted by rememberSaveable { mutableStateOf(resume && prefs.getBoolean("$id/hinted",false)) }
    var example by rememberSaveable(id) {
        mutableIntStateOf(if (resume) prefs.getInt("$id/example",0).coerceIn(statement.examples.indices) else 0)
    }
    var hints by rememberSaveable(id) {
        mutableStateOf(if (resume) prefs.getString("$id/hints","").orEmpty().split(',').mapNotNull { it.toIntOrNull() } else emptyList<Int>())
    }
    val holder = rememberSaveableStateHolder()
    val context = LocalContext.current
    LaunchedEffect(p.id) { vm.opened("problem/${p.id}") }
    if (showStatus) LogAttempt(vm,p,review,viewed,hinted) { showStatus=false }
    if (showNotes) ProblemNotesSheet(vm,p) { showNotes=false }
    val approach = approaches[selected]
    fun switch(tab: String) {
        if (tab=="Code" && approach.code.isEmpty()) selected=approaches.preferredCodeIndex()
        if (tab in listOf("Walkthrough","Code")) viewed=true
        current=tab
    }
    Column(Modifier.fillMaxSize()) {
        ProblemBar(vm,nav,p,review, {
            hinted=true
            val method = approach.takeIf { it.code.isNotEmpty() } ?: approaches[approaches.preferredCodeIndex()]
            problemHelp(p,statement,method,example)
        }) { showStatus=true }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { StudyTabs(tabs,current,::switch) }
            IconButton({ showNotes=true },Modifier.padding(end=12.dp)) {
                Icon(Icons.Outlined.EditNote,"My problem notes",tint=Ink)
            }
        }
        val methodTab = current in listOf("Walkthrough","Code")
        val stateKey = if (methodTab) "$current-$selected" else current
        LaunchedEffect(current,selected,viewed,hinted,example,hints) {
            prefs.edit().putString("$id/tab",current).putInt("$id/method",selected)
                .putBoolean("$id/review",review).putBoolean("$id/viewed",viewed)
                .putBoolean("$id/hinted",hinted).putInt("$id/example",example)
                .putString("$id/hints",hints.joinToString(",")).apply()
        }
        holder.SaveableStateProvider(stateKey) {
            val restore = initial == current && (!methodTab || method == selected)
            val key = "$id/$stateKey"
            val oldTab=prefs.getString("$id/tab",null)
            val oldKey=if (current=="Code") "$id/C++-$selected" else "$id/Explain-$selected"
            val legacy=oldTab in setOf("C++","Explain") && !prefs.contains("$key/item")
            val scrollKey=if(legacy) oldKey else key
            val list = rememberLazyListState(if (restore) prefs.getInt("$scrollKey/item",0) else 0,
                if (restore) prefs.getInt("$scrollKey/offset",0) else 0)
            fun saveScroll() {
                prefs.edit().putInt("$key/item",list.firstVisibleItemIndex)
                    .putInt("$key/offset",list.firstVisibleItemScrollOffset).apply()
            }
            LaunchedEffect(list) {
                snapshotFlow { if (list.isScrollInProgress) null else list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
                    .collect { if (it != null) saveScroll() }
            }
            DisposableEffect(list) { onDispose { saveScroll() } }
            LazyColumn(Modifier.fillMaxSize(),state=list,contentPadding=PaddingValues(18.dp,19.dp,18.dp,36.dp),
                verticalArrangement=Arrangement.spacedBy(16.dp)) {
                item {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        Chip(p.level,p.tint())
                        Text(p.group,Modifier.weight(1f),fontSize=13.sp,lineHeight=18.sp,color=Muted,fontWeight=FontWeight.Medium)
                    }
                    if (p.leetCodeSlug in vm.leetCode.solvedSlugs) Chip("Accepted on LeetCode", Mint)
                    Title(p.title,26,Modifier.padding(top=9.dp))
                    val evidence=recallEvidence(vm.attempts.filter { it.problemId==p.problemId })
                    if (evidence.label!="Not assessed") Meta("Practice · ${evidence.label}",Modifier.padding(top=8.dp))
                }
                if (methodTab) item {
                    MethodPicker(approaches,selected,current=="Code") { selected=it }
                }
                when (current) {
                    "Problem" -> {
                        item {
                            Column(Modifier.fillMaxWidth().plate(Paper,19,4).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Label("The problem")
                                StudyBlock(Block("text",statement.intro))
                            }
                        }
                        item { ExamplePanel(p,statement.examples,example) { example=it } }
                        item {
                            Title("Constraints",19)
                            Column(Modifier.padding(top=10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                statement.constraints.forEach { StudyBlock(Block("point",it)) }
                            }
                        }
                        if (statement.followUp.isNotBlank()) item {
                            Label("Follow-up")
                            StudyBlock(Block("text",statement.followUp))
                        }
                        item { Title("Hints",19) }
                        itemsIndexed(statement.hints) { i,hint ->
                            StudyDisclosure("Hint ${i+1}",hint,i in hints) {
                                hinted=true
                                hints=if (i in hints) hints-i else hints+i
                            }
                        }
                        item {
                            ForgeButton("Solve on LeetCode ↗",{context.external(p.leetcode)},fullWidth=true)
                            StudyLink(p.topic,"Lessons and practice",Icons.Outlined.MenuBook) { nav.topic(vm,p.topic) }
                        }
                    }
                    "Walkthrough" -> {
                        item { Label("Intuition") }
                        items(approach.explanation) { StudyBlock(it) }
                        item {
                            var show by rememberSaveable { mutableStateOf(false) }
                            StudyLink("Understanding the problem","Reasoning and key constraints",
                                if (show) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore) { show=!show }
                            if (show) Column(verticalArrangement=FeedGap) {
                                blocks.drop(1).takeWhile { it.type!="section" }.forEach { StudyBlock(it) }
                            }
                        }
                        if (approach.steps.isNotEmpty()) item { LessonHeading("Step by step") }
                        if (p.number==1 && selected==1) item { RunningCounter() }
                        item { Label("Walkthrough  /  ${approach.steps.size} steps") }
                        itemsIndexed(approach.steps) { i,step ->
                            StepRow(i+1,step.text)
                        }
                        items(approach.costs) { StudyBlock(it) }
                        if (approach.code.isNotEmpty()) item {
                            StudyLink("View C++ solution",approach.title.substringAfter(": "),Icons.Outlined.Code) { switch("Code") }
                        }
                    }
                    "Code" -> {
                        items(approach.code) { code ->
                            CompositionLocalProvider(LocalContentColor provides Ink) {
                                RayCodeViewer(code.text,"solution.cpp",vm.codeSettings,vm::updateCodeSettings)
                            }
                        }
                        items(approach.costs) { StudyBlock(it) }
                        item {
                            var extra by rememberSaveable { mutableStateOf(false) }
                            val versions = vm.solutions.filter { it.problemId==p.problemId && it.code.isNotBlank() }
                            if (versions.isNotEmpty()) {
                                StudyLink("Library versions","Additional C++ drafts",if (extra) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore) { extra=!extra }
                                if (extra) CompositionLocalProvider(LocalContentColor provides Ink) {
                                    versions.forEach { version ->
                                        RayCodeViewer(version.code,"solution.cpp",vm.codeSettings,vm::updateCodeSettings,
                                            "v${version.version} · ${version.status.pretty()}")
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

@Composable private fun ProblemBar(vm: AlgoViewModel,nav: NavHostController,p: Exercise,review: Boolean,help: () -> HelpContext,log: () -> Unit) {
    val saved = vm.bookmarks.any { it.problemId==p.problemId }
    val status = vm.statusOf(p.problemId)
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val numbers = remember(p.id) {
        nav.previousBackStackEntry?.savedStateHandle?.get<IntArray>("sequence")?.takeIf { p.number in it }
            ?: if (review) intArrayOf(p.number) else IntArray(vm.course.problems.size) { it+1 }
    }
    LaunchedEffect(p.id) { vm.sessions.edit().putString("${p.id}/sequence", numbers.joinToString(",")).apply() }
    val index = numbers.indexOf(p.number)
    fun move(delta: Int) {
        val number=numbers.getOrNull(index+delta) ?: return
        val dest=vm.course.problems[number-1]
        nav.navigate("problem/${dest.id}?review=$review") {
            popUpTo(nav.currentDestination!!.id) { inclusive=true }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp),
        verticalAlignment=Alignment.CenterVertically) {
        RoundAction(Icons.Outlined.ArrowBack,"Back") { nav.popBackStack() }
        Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
            val showArrows = numbers.size>1
            if (showArrows) IconButton({ move(-1) },enabled=index>0,modifier=Modifier.size(37.dp)) {
                Icon(Icons.Outlined.ChevronLeft,"Previous problem",tint=if (index>0) Ink else Ink.copy(alpha=0.24f))
            }
            val small = LocalConfiguration.current.screenWidthDp < 345 || LocalDensity.current.fontScale > 1.4f
            Text(if (small) p.number.toString() else "#${p.number}",fontFamily=FontFamily.Monospace,
                color=Ink,fontSize=if (small) 12.sp else 14.sp,
                fontWeight=FontWeight.Bold,maxLines=1,modifier=Modifier.weight(1f,fill=false))
            if (showArrows) IconButton({ move(1) },enabled=index<numbers.lastIndex,modifier=Modifier.size(37.dp)) {
                Icon(Icons.Outlined.ChevronRight,"Next problem",tint=if (index<numbers.lastIndex) Ink else Ink.copy(alpha=0.24f))
            }
        }
        AskButton(build=help)
        RoundAction(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            if (saved) "Remove bookmark" else "Bookmark",if (saved) Lavender else Paper) { vm.bookmark(p.problemId,!saved) }
        if (LocalDensity.current.fontScale>1.2f || LocalConfiguration.current.screenWidthDp<435) {
            RoundAction(Icons.Outlined.TaskAlt,"Log attempt, ${status.pretty()}", if (status=="SOLVED") Mint else Yellow,log)
        } else {
            Text(if (status=="NOT_STARTED") if (review) "Review" else "Log solve" else status.pretty(),
                Modifier.plate(if (status=="SOLVED") Mint else Yellow,12,2)
                    .clickable(onClick=log).padding(horizontal=9.dp,vertical=10.dp),color=Ink,fontWeight=FontWeight.Bold,fontSize=13.sp,lineHeight=18.sp)
        }
        Box {
            IconButton({menu=true},Modifier.size(36.dp)) { Icon(Icons.Outlined.MoreVert,"Problem options") }
            DropdownMenu(menu,{menu=false}) {
                DropdownMenuItem(text={Text("Section lessons")},onClick={ menu=false; nav.topic(vm,p.topic) })
                DropdownMenuItem(text={Text("LeetCode ↗")},onClick={ menu=false; context.external(p.leetcode) })
            }
        }
    }
}

@Composable private fun MethodPicker(methods: List<Approach>, selected: Int, codeOnly: Boolean, change: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val available = methods.indices.filter { !codeOnly || methods[it].code.isNotEmpty() }
    Box {
        Row(Modifier.fillMaxWidth().plate(Lavender,16,3).clickable(enabled=available.size>1) { expanded=true }
            .padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Label(if (methods[selected].code.isEmpty()) "Pitfall" else "Approach ${selected+1} of ${methods.size}")
                Text(methods[selected].title.substringAfter(": "),color=Ink,fontWeight=FontWeight.Bold)
            }
            if (available.size>1) Icon(Icons.Outlined.UnfoldMore,"Choose approach",tint=Ink)
        }
        DropdownMenu(expanded,{expanded=false},Modifier.background(Paper)) {
            available.forEach { i ->
                DropdownMenuItem(modifier=Modifier.background(if (i==selected) Yellow else Paper), text={ Text(methods[i].title,color=Ink) },
                    onClick={ expanded=false; change(i) })
            }
        }
    }
}

@Composable private fun StepRow(index: Int, text: String) {
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top) {
        Box(Modifier.padding(top=8.dp).sizeIn(minWidth=33.dp,minHeight=33.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .plate(Yellow,17),contentAlignment=Alignment.Center) {
            Text("$index",color=Ink,fontWeight=FontWeight.Black,fontFamily=FontFamily.Monospace)
        }
        Box(Modifier.weight(1f).plate(Paper,14,3).padding(13.dp)) { StudyBlock(Block("text",text)) }
    }
}

@Composable private fun RunningCounter() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val nums = listOf(1,1,0,1,1,1)
    var best=0
    var run=0
    nums.take(step).forEach { run=if (it==0) 0 else run+1; best=maxOf(run,best) }
    ForgeCard(Mint) {
        Title("Running counter",19)
        Row(Modifier.padding(vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            nums.forEachIndexed { i,v ->
                Box(Modifier.weight(1f).plate(when { i==step-1 -> Yellow; i<step && v==1 -> Lavender; else -> Paper },9)
                    .heightIn(min=38.dp),contentAlignment=Alignment.Center) { Text("$v",color=Ink,fontWeight=FontWeight.Bold) }
            }
        }
        Text("Current run  $run    •    Longest run  $best",color=Ink)
        Spacer(Modifier.height(12.dp))
        ForgeButton(if (step==nums.size) "Reset" else "Next step", { step=(step+1)%(nums.size+1) })
    }
}

@Composable private fun Notes(vm: AlgoViewModel, p: Exercise) {
    val stored = vm.notes.firstOrNull { it.problemId==p.problemId }?.text.orEmpty()
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val text = draft ?: stored
    val latest by rememberUpdatedState(stored)
    DisposableEffect(p.id) {
        onDispose { draft?.takeIf { it!=latest }?.let { vm.saveNote(p.problemId,it) } }
    }
    LaunchedEffect(draft) {
        if (draft!=null && text!=stored) { delay(400); vm.saveNote(p.problemId,text) }
    }
    Column {
        OutlinedTextField(text,{draft=it},Modifier.fillMaxWidth(), minLines=7,
            label={ Text("My notes") },placeholder={ Text("Write down an edge case or an idea…") },
            colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=Paper,unfocusedContainerColor=Paper,focusedTextColor=Ink,unfocusedTextColor=Ink,focusedBorderColor=Ink,unfocusedBorderColor=Ink,cursorColor=Ink,focusedLabelColor=Ink,unfocusedLabelColor=Muted,focusedPlaceholderColor=Muted),
            shape=RoundedCornerShape(16.dp))
        Text(if (stored!=text) "Saving…" else "Saved automatically on this device",Modifier.padding(top=6.dp),color=Muted,fontSize=13.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ProblemNotesSheet(vm: AlgoViewModel,p: Exercise,close: () -> Unit) {
    ModalBottomSheet(onDismissRequest=close,containerColor=Cream,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=28.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Title("Problem notes",22,Modifier.weight(1f))
                IconButton(close) { Icon(Icons.Outlined.Close,"Close notes",tint=Ink) }
            }
            Meta(p.title)
            Notes(vm,p)
        }
    }
}

@Composable private fun LogAttempt(vm: AlgoViewModel, p: Exercise, review: Boolean, viewed: Boolean, hinted: Boolean, close: () -> Unit) {
    val planned = vm.revisions.any { it.active && it.problemId==p.problemId }
    Dialog(close) {
        Column(Modifier.fillMaxWidth().plate(Cream,20,4).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Title(if (review) "Log review" else "Log attempt",22)
            Meta(p.title)
            fun log(status: String, solo: Boolean=false) {
                vm.updateStatus(p.problemId,status,if (review) "REVISION" else "PRACTICE",solo,viewed || status=="SOLVED" && !solo && !hinted, hintUsed=hinted)
                close()
            }
            if (!viewed && !hinted) ListLink("Solved independently",null,Icons.Outlined.Check,Mint) { log("SOLVED",true) }
            ListLink("Solved with help",null,Icons.Outlined.CheckCircle,Mint) { log("SOLVED") }
            if (viewed || hinted) Meta("You used a hint or viewed a solution during this attempt.")
            ListLink("Still trying",null,Icons.Outlined.Schedule,Yellow) { log("ATTEMPTING") }
            ListLink("Revisit",null,Icons.Outlined.Replay,Coral) { log("REVISIT") }
            Meta("Recorded attempts schedule recall checks automatically when enabled in Settings.")
            HorizontalDivider()
            ListLink(if (planned) "Pause revision" else "Review tomorrow","Keep your practice status",Icons.Outlined.Event,Lavender) {
                vm.planRevision(p.problemId,!planned,if(planned) null else System.currentTimeMillis()+LEARNING_DAY); close()
            }
            if (vm.statusOf(p.problemId)!="NOT_STARTED") TextButton({ log("NOT_STARTED") }) { Text("Reset status") }
            TextButton(close) { Text("Cancel") }
        }
    }
}

internal fun buildInlineCodeAnnotatedString(
    text: String,
    codeBg: Color = DayColors.inlineCode,
    foreground: Color = DayColors.ink,
): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        val open = text.indexOf('`', index)
        if (open < 0) {
            append(text.substring(index))
            break
        }
        val close = text.indexOf('`', open + 1)
        if (close < 0) {
            append(text.substring(index))
            break
        }
        if (open > index) append(text.substring(index, open))
        val start = length
        append(text.substring(open + 1, close))
        addStyle(
            SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, background = codeBg, color = foreground),
            start, length,
        )
        index = close + 1
    }
}
