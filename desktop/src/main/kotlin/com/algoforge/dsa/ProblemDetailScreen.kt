package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay

internal data class Approach(val title: String, val blocks: List<Block>) {
    val code = blocks.filter { it.type == "solution" }
    val costs = blocks.filter { it.type == "cost" }
    val steps = blocks.filter { it.type == "point" && it.label.isNotEmpty() }
    val explanation = blocks.filter {
        it.type !in setOf("solution", "cost") && it !in steps &&
            !(it.type == "heading" && it.text in setOf("Intuition", "Algorithm", "Example Walkthrough"))
    }
}

internal fun List<Block>.approaches(): List<Approach> {
    val starts = indices.filter { this[it].type == "section" && this[it].text.startsWith("Approach") }
    return starts.mapIndexed { i, start ->
        Approach(this[start].text, subList(start + 1, starts.getOrElse(i + 1) { size }).filter { it.type != "problem" })
    }
}

internal fun List<Approach>.preferredCodeIndex(): Int {
    val optimal = indexOfLast { it.code.isNotEmpty() && it.title.contains("Optimal", ignoreCase = true) }
    return if (optimal >= 0) optimal else indexOfLast { it.code.isNotEmpty() }
}

@Composable
internal fun ProblemDetailScreen(vm: AlgoViewModel, nav: NavHostController, p: Exercise, review: Boolean, resume: Boolean = false) {
    val blocks = lessonBlocks(p.id) ?: return Loading()
    val statement = requireNotNull(blocks.last().statement)
    val approaches = remember(blocks) { blocks.approaches() }
    val prefs = vm.sessions
    val id = p.id
    val tabs = listOf("Problem", "Walkthrough", "Code", "Notes")
    val initial = remember(id) { if (resume) problemTab(prefs.getString("$id/tab", null)) else null }
    val method = remember(id) { if (resume) prefs.getInt("$id/method", -1) else -1 }
    var selected by rememberSaveable { mutableIntStateOf(method.takeIf { it in approaches.indices } ?: approaches.preferredCodeIndex()) }
    var current by rememberSaveable { mutableStateOf(initial ?: "Problem") }
    var showStatus by rememberSaveable { mutableStateOf(false) }
    var viewed by rememberSaveable { mutableStateOf(resume && prefs.getBoolean("$id/viewed", false)) }
    var hinted by rememberSaveable { mutableStateOf(resume && prefs.getBoolean("$id/hinted", false)) }
    var example by rememberSaveable(id) {
        mutableIntStateOf(if (resume) prefs.getInt("$id/example", 0).coerceIn(statement.examples.indices) else 0)
    }
    var hints by rememberSaveable(id) {
        mutableStateOf(if (resume) prefs.getString("$id/hints", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() } else emptyList<Int>())
    }
    val holder = rememberSaveableStateHolder()
    val context = LocalContext.current
    val app = context.applicationContext as? AlgoForgeApplication
    LaunchedEffect(p.id) { vm.opened("problem/${p.id}") }
    if (showStatus) LogAttempt(vm, p, review, viewed, hinted) { showStatus = false }
    val approach = approaches[selected]

    fun switch(tab: String) {
        if (tab == "Code" && approach.code.isEmpty()) selected = approaches.preferredCodeIndex()
        if (tab in listOf("Walkthrough", "Code")) viewed = true
        current = tab
    }

    LaunchedEffect(current, selected, viewed, hinted, example, hints) {
        prefs.edit().putString("$id/tab", current).putInt("$id/method", selected)
            .putBoolean("$id/review", review).putBoolean("$id/viewed", viewed)
            .putBoolean("$id/hinted", hinted).putInt("$id/example", example)
            .putString("$id/hints", hints.joinToString(",")).apply()
    }

    Column(Modifier.fillMaxSize()) {
        ProblemBar(
            vm = vm, nav = nav, p = p, review = review,
            help = {
                hinted = true
                val m = approach.takeIf { it.code.isNotEmpty() } ?: approaches[approaches.preferredCodeIndex()]
                problemHelp(p, statement, m, example)
            },
            openYouTube = { app?.browser?.openYouTubeSearch("${p.title} LeetCode explanation") },
            log = { showStatus = true },
        )
        HorizontalDivider(color = Outline.copy(alpha = 0.2f))

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val splitWorkspace = maxWidth >= 780.dp
            if (splitWorkspace) {
                // Two-column PC problem workspace: Statement + Notes (left) | Approaches + Walkthrough + Code (right)
                Row(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.weight(0.47f).fillMaxHeight(),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { ProblemHeaderBlock(vm, p) }
                        item {
                            ForgeCard(Paper) {
                                Label("Statement")
                                Spacer(Modifier.height(6.dp))
                                StudyBlock(Block("text", statement.intro))
                            }
                        }
                        item { ExamplePanel(p, statement.examples, example) { example = it } }
                        item {
                            Title("Constraints", 16)
                            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                statement.constraints.forEach { StudyBlock(Block("point", it)) }
                            }
                        }
                        if (statement.followUp.isNotBlank()) item {
                            Label("Follow-up")
                            StudyBlock(Block("text", statement.followUp))
                        }
                        item { Title("Hints", 16) }
                        itemsIndexed(statement.hints) { i, hint ->
                            StudyDisclosure("Hint ${i + 1}", hint, i in hints) {
                                hinted = true
                                hints = if (i in hints) hints - i else hints + i
                            }
                        }
                        item {
                            Notes(vm, p)
                            Spacer(Modifier.height(8.dp))
                            StudyLink(p.topic, "Open section lessons", Icons.Outlined.MenuBook) { nav.topic(vm, p.topic) }
                        }
                    }
                    VerticalDivider(color = Outline.copy(alpha = 0.25f))
                    var rightTab by rememberSaveable { mutableStateOf("Code & Walkthrough") }
                    Column(Modifier.weight(0.53f).fillMaxHeight()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                MethodPicker(approaches, selected, rightTab == "Code only") { selected = it }
                            }
                            Box(Modifier.width(240.dp)) {
                                Choices(listOf("Code & Walkthrough", "Code only"), rightTab) {
                                    rightTab = it
                                    viewed = true
                                }
                            }
                        }
                        LazyColumn(
                            Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(approach.code) { code ->
                                CompositionLocalProvider(LocalContentColor provides Ink) {
                                    RayCodeViewer(code.text, "solution.cpp", vm.codeSettings, vm::updateCodeSettings)
                                }
                            }
                            items(approach.costs) { StudyBlock(it) }
                            if (rightTab != "Code only") {
                                item { Label("Intuition") }
                                items(approach.explanation) { StudyBlock(it) }
                                if (approach.steps.isNotEmpty()) item { Label("Walkthrough · ${approach.steps.size} steps") }
                                if (p.number == 1 && selected == 1) item { RunningCounter() }
                                itemsIndexed(approach.steps) { i, step -> StepRow(i + 1, step.text) }
                            }
                            item {
                                var extra by rememberSaveable { mutableStateOf(false) }
                                val versions = vm.solutions.filter { it.problemId == p.problemId && it.code.isNotBlank() }
                                if (versions.isNotEmpty()) {
                                    StudyLink("Library versions", "Additional C++ drafts", if (extra) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore) { extra = !extra }
                                    if (extra) CompositionLocalProvider(LocalContentColor provides Ink) {
                                        versions.forEach { version ->
                                            RayCodeViewer(version.code, "solution.cpp", vm.codeSettings, vm::updateCodeSettings, "v${version.version} · ${version.status.pretty()}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Compact tabbed workspace (when right-side split browser is open)
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Choices(tabs, current, ::switch)
                    }
                    val methodTab = current in listOf("Walkthrough", "Code")
                    val stateKey = if (methodTab) "$current-$selected" else current
                    holder.SaveableStateProvider(stateKey) {
                        val list = rememberLazyListState()
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            state = list,
                            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item { ProblemHeaderBlock(vm, p) }
                            if (methodTab) item { MethodPicker(approaches, selected, current == "Code") { selected = it } }
                            when (current) {
                                "Problem" -> {
                                    item {
                                        ForgeCard(Paper) {
                                            Label("The problem")
                                            Spacer(Modifier.height(6.dp))
                                            StudyBlock(Block("text", statement.intro))
                                        }
                                    }
                                    item { ExamplePanel(p, statement.examples, example) { example = it } }
                                    item {
                                        Title("Constraints", 16)
                                        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            statement.constraints.forEach { StudyBlock(Block("point", it)) }
                                        }
                                    }
                                    if (statement.followUp.isNotBlank()) item {
                                        Label("Follow-up")
                                        StudyBlock(Block("text", statement.followUp))
                                    }
                                    item { Title("Hints", 16) }
                                    itemsIndexed(statement.hints) { i, hint ->
                                        StudyDisclosure("Hint ${i + 1}", hint, i in hints) {
                                            hinted = true
                                            hints = if (i in hints) hints - i else hints + i
                                        }
                                    }
                                    item { StudyLink(p.topic, "Lessons and practice", Icons.Outlined.MenuBook) { nav.topic(vm, p.topic) } }
                                }
                                "Walkthrough" -> {
                                    item { Label("Intuition") }
                                    items(approach.explanation) { StudyBlock(it) }
                                    if (approach.steps.isNotEmpty()) item { LessonHeading("Step by step") }
                                    if (p.number == 1 && selected == 1) item { RunningCounter() }
                                    itemsIndexed(approach.steps) { i, step -> StepRow(i + 1, step.text) }
                                    items(approach.costs) { StudyBlock(it) }
                                }
                                "Code" -> {
                                    items(approach.code) { code ->
                                        CompositionLocalProvider(LocalContentColor provides Ink) {
                                            RayCodeViewer(code.text, "solution.cpp", vm.codeSettings, vm::updateCodeSettings)
                                        }
                                    }
                                    items(approach.costs) { StudyBlock(it) }
                                }
                                "Notes" -> {
                                    item { Notes(vm, p) }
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
private fun ProblemHeaderBlock(vm: AlgoViewModel, p: Exercise) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(p.level, p.tint())
            Text(p.group, Modifier.weight(1f), fontSize = 12.5.sp, color = Muted, fontWeight = FontWeight.Medium)
            if (p.leetCodeSlug in vm.leetCode.solvedSlugs) Chip("Accepted on LeetCode", Mint)
        }
        Title(p.title, 22)
        val evidence = recallEvidence(vm.attempts.filter { it.problemId == p.problemId })
        if (evidence.label != "Not assessed") Meta("Practice · ${evidence.label}")
    }
}

@Composable
private fun ProblemBar(
    vm: AlgoViewModel,
    nav: NavHostController,
    p: Exercise,
    review: Boolean,
    help: () -> HelpContext,
    openYouTube: () -> Unit,
    log: () -> Unit,
) {
    val saved = vm.bookmarks.any { it.problemId == p.problemId }
    val status = vm.statusOf(p.problemId)
    val context = LocalContext.current
    val numbers = remember(p.id) {
        nav.previousBackStackEntry?.savedStateHandle?.get<IntArray>("sequence")?.takeIf { p.number in it }
            ?: if (review) intArrayOf(p.number) else IntArray(vm.course.problems.size) { it + 1 }
    }
    LaunchedEffect(p.id) { vm.sessions.edit().putString("${p.id}/sequence", numbers.joinToString(",")).apply() }
    val index = numbers.indexOf(p.number)
    fun move(delta: Int) {
        val number = numbers.getOrNull(index + delta) ?: return
        val dest = vm.course.problems[number - 1]
        nav.navigate("problem/${dest.id}?review=$review") {
            popUpTo(nav.currentDestination!!.id) { inclusive = true }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (numbers.size > 1) IconButton({ move(-1) }, enabled = index > 0, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Outlined.ChevronLeft, "Previous", tint = if (index > 0) Ink else Ink.copy(alpha = 0.24f))
        }
        Text("#${p.number}", fontFamily = FontFamily.Monospace, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        if (numbers.size > 1) IconButton({ move(1) }, enabled = index < numbers.lastIndex, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Outlined.ChevronRight, "Next", tint = if (index < numbers.lastIndex) Ink else Ink.copy(alpha = 0.24f))
        }
        Spacer(Modifier.weight(1f))
        ForgeButton("Solve on LeetCode", { context.external(p.leetcode) }, Paper)
        ForgeButton("YouTube", openYouTube, Paper)
        AskButton(build = help)
        RoundAction(
            if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            if (saved) "Remove bookmark" else "Bookmark",
            if (saved) Lavender else Paper,
        ) { vm.bookmark(p.problemId, !saved) }
        ForgeButton(
            if (status == "NOT_STARTED") if (review) "Review" else "Log solve" else status.pretty(),
            log,
            if (status == "SOLVED") Mint else Yellow,
        )
    }
}

@Composable
private fun MethodPicker(methods: List<Approach>, selected: Int, codeOnly: Boolean, change: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val available = methods.indices.filter { !codeOnly || methods[it].code.isNotEmpty() }
    Box {
        Row(
            Modifier.fillMaxWidth().plate(Lavender, 10, 2).clickable(enabled = available.size > 1) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Label(if (methods[selected].code.isEmpty()) "Pitfall" else "Approach ${selected + 1} of ${methods.size}")
                Text(methods[selected].title.substringAfter(": "), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (available.size > 1) Icon(Icons.Outlined.UnfoldMore, "Choose approach", Modifier.size(18.dp), tint = Ink)
        }
        DropdownMenu(expanded, { expanded = false }, Modifier.background(Paper)) {
            available.forEach { i ->
                DropdownMenuItem(
                    modifier = Modifier.background(if (i == selected) Yellow else Paper),
                    text = { Text(methods[i].title, color = Ink, fontSize = 13.sp) },
                    onClick = { expanded = false; change(i) },
                )
            }
        }
    }
}

@Composable
private fun StepRow(index: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.padding(top = 4.dp).size(26.dp).plate(Yellow, 13),
            contentAlignment = Alignment.Center,
        ) {
            Text("$index", color = Ink, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        Box(Modifier.weight(1f).plate(Paper, 10, 1).padding(11.dp)) { StudyBlock(Block("text", text)) }
    }
}

@Composable
private fun RunningCounter() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val nums = listOf(1, 1, 0, 1, 1, 1)
    var best = 0
    var run = 0
    nums.take(step).forEach { run = if (it == 0) 0 else run + 1; best = maxOf(run, best) }
    ForgeCard(Mint) {
        Title("Running counter", 16)
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            nums.forEachIndexed { i, v ->
                Box(
                    Modifier.weight(1f).plate(when { i == step - 1 -> Yellow; i < step && v == 1 -> Lavender; else -> Paper }, 7)
                        .heightIn(min = 32.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("$v", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            }
        }
        Text("Current run $run • Longest run $best", color = Ink, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        ForgeButton(if (step == nums.size) "Reset" else "Next step", { step = (step + 1) % (nums.size + 1) })
    }
}

@Composable
private fun Notes(vm: AlgoViewModel, p: Exercise) {
    val stored = vm.notes.firstOrNull { it.problemId == p.problemId }?.text.orEmpty()
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val text = draft ?: stored
    val latest by rememberUpdatedState(stored)
    DisposableEffect(p.id) {
        onDispose { draft?.takeIf { it != latest }?.let { vm.saveNote(p.problemId, it) } }
    }
    LaunchedEffect(draft) {
        if (draft != null && text != stored) { delay(400); vm.saveNote(p.problemId, text) }
    }
    Column {
        OutlinedTextField(
            text, { draft = it }, Modifier.fillMaxWidth(), minLines = 5,
            label = { Text("My notes", fontSize = 13.sp) },
            placeholder = { Text("Write down an edge case or idea…", fontSize = 13.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.5.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Paper, unfocusedContainerColor = Paper,
                focusedTextColor = Ink, unfocusedTextColor = Ink,
                focusedBorderColor = Ink, unfocusedBorderColor = Outline.copy(alpha = 0.5f),
                cursorColor = Ink, focusedLabelColor = Ink, unfocusedLabelColor = Muted,
            ),
            shape = RoundedCornerShape(10.dp),
        )
        Text(if (stored != text) "Saving…" else "Saved locally", Modifier.padding(top = 4.dp), color = Muted, fontSize = 11.5.sp)
    }
}

@Composable
private fun LogAttempt(vm: AlgoViewModel, p: Exercise, review: Boolean, viewed: Boolean, hinted: Boolean, close: () -> Unit) {
    val planned = vm.revisions.any { it.active && it.problemId == p.problemId }
    DesktopModalDialog(onDismissRequest = close, title = if (review) "Log Review" else "Log Attempt") {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Title(if (review) "Log review" else "Log attempt", 18)
            Meta(p.title)
            fun log(status: String, solo: Boolean = false) {
                vm.updateStatus(p.problemId, status, if (review) "REVISION" else "PRACTICE", solo, viewed || status == "SOLVED" && !solo && !hinted, hintUsed = hinted)
                close()
            }
            if (!viewed && !hinted) ListLink("Solved independently", null, Icons.Outlined.Check, Mint) { log("SOLVED", true) }
            ListLink("Solved with help", null, Icons.Outlined.CheckCircle, Mint) { log("SOLVED") }
            if (viewed || hinted) Meta("You used a hint or viewed a solution during this attempt.")
            ListLink("Still trying", null, Icons.Outlined.Schedule, Yellow) { log("ATTEMPTING") }
            ListLink("Revisit", null, Icons.Outlined.Replay, Coral) { log("REVISIT") }
            HorizontalDivider()
            ListLink(if (planned) "Pause revision" else "Review tomorrow", "Keep your practice status", Icons.Outlined.Event, Lavender) {
                vm.planRevision(p.problemId, !planned, if (planned) null else System.currentTimeMillis() + LEARNING_DAY)
                close()
            }
            if (vm.statusOf(p.problemId) != "NOT_STARTED") TextButton({ log("NOT_STARTED") }) { Text("Reset status") }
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
