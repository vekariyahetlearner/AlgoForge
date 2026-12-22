package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

internal fun Exercise.matches(q: String) = title.contains(q, true) || group.contains(q, true) ||
    topic.contains(q,true) || q.trimStart('#').toIntOrNull() == number
@Composable internal fun Exercise.tint() = when (level) { "Easy" -> Mint; "Medium" -> Yellow; else -> Coral }
internal fun String.pretty() = lowercase().replace('_',' ').replaceFirstChar { it.uppercase() }

@Composable internal fun ProblemRow(vm: AlgoViewModel, nav: NavHostController, p: Exercise, review: Boolean = false,
                                    sequence: List<Exercise>, recommendationReason: String? = null) {
    val status = vm.statusOf(p.problemId)
    val saved = vm.bookmarks.any { it.problemId == p.problemId }
    val planned = vm.revisions.find { it.problemId == p.problemId && it.active }
    Row(Modifier.fillMaxWidth().plate(Paper,16,3).clickable {
        nav.currentBackStackEntry?.savedStateHandle?.set("sequence",sequence.map { it.number }.toIntArray())
        nav.navigate("problem/${p.id}?review=$review")
    }
        .padding(start = 14.dp, top = 13.dp, bottom = 13.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Meta("#${p.number}")
                Chip(p.level, p.tint())
                if (saved) Icon(Icons.Outlined.Bookmark, "Saved", Modifier.size(17.dp))
                if (status=="SOLVED") Icon(Icons.Outlined.CheckCircle, "Solved", Modifier.size(19.dp), tint=Palette.success)
            }
            Title(p.title,16)
            recommendationReason?.let { Meta(it) }
            val details = listOfNotNull(vm.manualStatus(p.problemId)?.takeIf { it=="ATTEMPTING" || it=="REVISIT" }?.pretty(),
                if (planned != null) planned.plannedAt?.let { DateFormat.getDateInstance().format(Date(it)) } ?: "Planned" else null,
                if (review && vm.notes.any { it.problemId == p.problemId && it.text.isNotBlank() }) "Notes" else null)
            if (details.isNotEmpty()) Meta(details.joinToString("  •  "))
        }
        Icon(Icons.Outlined.ChevronRight,null)
    }
}

@Composable internal fun Pick(hint: String, value: String, choices: List<String>, allowClear: Boolean = true, change: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.heightIn(min = 48.dp).clickable { expanded = true }, verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.plate(if (value.isBlank()) Paper else Yellow, 12).padding(horizontal=10.dp, vertical=7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(value.ifBlank { hint }, Modifier.weight(1f,fill=false), fontWeight=FontWeight.Bold, fontSize=13.sp, lineHeight=18.sp)
                Icon(Icons.Outlined.ArrowDropDown,null,Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded, { expanded=false }, Modifier.heightIn(max=410.dp).background(Cream)) {
            (if (allowClear) listOf("")+choices else choices).forEach { v ->
                DropdownMenuItem(text={ Text(v.ifBlank { hint }, fontWeight=if (value==v) FontWeight.Black else FontWeight.Normal) },
                    onClick={ expanded=false; change(v) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Browse(vm: AlgoViewModel, nav: NavHostController, review: Boolean = false, pendingOnly: Boolean = false) {
    var q by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    val saved = vm.bookmarks.map { it.problemId }.toSet()
    val notes = vm.notes.filter { it.text.isNotBlank() }.map { it.problemId }.toSet()
    val planned = vm.revisions.filter { it.active }.map { it.problemId }.toSet()
    val history = vm.attempts.filter { it.source == "REVISION" }
    val ids = if (pendingOnly) pendingIds(vm.revisions, vm.progress.filter { it.status=="REVISIT" }.map { it.problemId }, System.currentTimeMillis()) else saved + notes + planned + vm.progress.filter { it.status=="REVISIT" }.map { it.problemId }
    val all = vm.course.problems
    val list = all.filter { p ->
        val id = p.problemId
        val s = vm.statusOf(id)
        (!review || id in ids) && p.matches(q.trim()) &&
            (topic.isEmpty() || p.topic==topic) && (level.isEmpty() || level==p.level) &&
            (group.isEmpty() || p.group==group) && when (status) {
                "" -> true
                "Attempting", "Revisit" -> vm.manualStatus(id)?.pretty()==status
                "Unsolved" -> s!="SOLVED"
                "Saved" -> id in saved
                "Notes" -> id in notes
                "Planned" -> id in planned
                else -> s.pretty()==status
            }
    }
    val filtered = listOf(q,topic,level,status,group).any { it.isNotEmpty() }
    val state = rememberLazyListState()
    var lastFilter by rememberSaveable { mutableStateOf(listOf(q,topic,level,status,group).joinToString()) }
    val filter = listOf(q,topic,level,status,group).joinToString()
    LaunchedEffect(filter) { if (filter!=lastFilter) { state.scrollToItem(0); lastFilter=filter } }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding=FeedPadding,
        verticalArrangement=Arrangement.spacedBy(if (review) 13.dp else 8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pendingOnly) RoundAction(Icons.Outlined.ArrowBack,"Back") { nav.popBackStack() }
                Title(if (pendingOnly) "Pending revisions" else if (review) "Review" else "Problems", modifier=Modifier.weight(1f))
                if (!review) {
                    Chip("C++17",Mint)
                    Spacer(Modifier.width(7.dp))
                }
                if (!review && list.isNotEmpty()) RoundAction(Icons.Outlined.Shuffle, "Random matching problem", Yellow) {
                    nav.currentBackStackEntry?.savedStateHandle?.set("sequence",list.map { it.number }.toIntArray())
                    nav.navigate("problem/${list.random().id}")
                }
            }
        }
        if (review && !pendingOnly) item {
            val solvedTotal = all.count { vm.statusOf(it.problemId) == "SOLVED" }
            ListLink("Solved flashcards",
                if (solvedTotal == 0) "Solve a problem to unlock optimal C++17 cards"
                else "$solvedTotal solved · Swipe & reveal optimal solution",
                Icons.Outlined.Style, Yellow) { nav.navigate("flashcards") }
        }
        if (review && !pendingOnly) item {
            ListLink("Ready to recall", "${vm.dueProblems().size} due · Short adaptive sessions",
                Icons.Outlined.Replay, Mint) { nav.navigate("pending") }
        }
        if (review && !pendingOnly) item {
            ListLink("Saved reading", "${vm.readingTools.savedCount} highlights, notes and animations",
                Icons.Outlined.AutoStories, Mint) { nav.navigate("savedReading") }
        }
        if (review && ids.isEmpty()) item {
            ForgeCard(Lavender) {
                Icon(Icons.Outlined.Bookmarks, null, Modifier.size(36.dp))
                Title(if (pendingOnly) "All caught up" else "No problems saved yet", 21, Modifier.padding(vertical=10.dp))
                if (!pendingOnly) Text("Bookmark a problem, write a note or plan a revision to keep it here.")
                Spacer(Modifier.height(14.dp))
                ForgeButton("Browse problems", { nav.navigate("problems") { popUpTo("today") { saveState=true }; restoreState=true } })
            }
        } else {
            item {
                SearchBox(q, "Search by number, title or pattern") { q=it }
                FlowRow(Modifier.fillMaxWidth().padding(top=6.dp), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Pick("Topic",topic,all.map { it.topic }.distinct()) { topic=it; group="" }
                    Pick("Level",level,listOf("Easy","Medium","Hard")) { level=it }
                    Pick("Status",status,listOf("Unsolved","Solved","Not started","Attempting","Revisit","Saved","Notes","Planned")) { status=it }
                    if (topic.isNotBlank()) Pick("Pattern",group,all.filter { it.topic==topic }.map { it.group }.distinct()) { group=it }
                }
                Row(Modifier.fillMaxWidth().heightIn(min=36.dp), verticalAlignment=Alignment.CenterVertically) {
                    Meta("${list.size} problem" + if (list.size==1) "" else "s", Modifier.weight(1f))
                    if (!review && !filtered) Meta("${all.count { vm.statusOf(it.problemId)=="SOLVED" }} solved")
                    if (filtered) TextButton({ q=""; topic=""; level=""; status=""; group="" }) { Text("Clear filters") }
                }
            }
            if (list.isEmpty()) item { Meta("No matches. Try a different search or clear the filters.") }
            if (review) items(list,key={it.id}) { ProblemRow(vm,nav,it,true,list) }
            else itemsIndexed(list,key={ _,it -> it.id }) { i,p ->
                Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    if (list.getOrNull(i-1)?.topic!=p.topic) {
                        Row(Modifier.fillMaxWidth().plate(Lavender,14,3).clickable { nav.topic(vm,p.topic) }
                            .padding(horizontal=13.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(p.topic,Modifier.weight(1f),color=Ink,fontWeight=FontWeight.Bold,fontSize=15.sp,lineHeight=21.sp)
                            Icon(Icons.Outlined.MenuBook,"Open section",Modifier.size(19.dp),tint=Ink)
                        }
                    }
                    Row(Modifier.fillMaxWidth().plate(Paper,14,2).clickable {
                        nav.currentBackStackEntry?.savedStateHandle?.set("sequence",list.map { it.number }.toIntArray())
                        nav.navigate("problem/${p.id}")
                    }.heightIn(min=55.dp).padding(horizontal=12.dp,vertical=9.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        if (vm.statusOf(p.problemId)=="SOLVED")
                            Icon(Icons.Outlined.CheckCircle,"Solved",Modifier.width(32.dp),tint=Palette.success)
                        else Text(p.number.toString().padStart(3,'0'),color=Muted,fontFamily=FontFamily.Monospace,
                            fontSize=12.sp,fontWeight=FontWeight.Bold)
                        Text(p.title,Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=16.sp,lineHeight=21.sp)
                        if (p.problemId in saved) Icon(Icons.Outlined.Bookmark,"Saved",Modifier.size(17.dp))
                        Chip(p.level,p.tint())
                    }
                }
            }
        }
        if (review && !pendingOnly && history.isNotEmpty() && !filtered) {
            item { Title("Revision history",21) }
            items(history) { attempt ->
                all.find { it.problemId == attempt.problemId }?.let { p ->
                    ListLink(p.title, "${attempt.outcome.pretty()}  •  ${DateFormat.getDateInstance().format(Date(attempt.at))}",
                        Icons.Outlined.History, Lavender) { nav.navigate("problem/${p.id}?review=true") }
                }
            }
        }
    }
    val scrolled by remember { derivedStateOf { state.firstVisibleItemIndex>1 } }
    val scope = rememberCoroutineScope()
    if (scrolled) Box(Modifier.align(Alignment.BottomEnd).padding(14.dp)) {
        RoundAction(Icons.Outlined.VerticalAlignTop,"Back to filters",Yellow) { scope.launch { state.scrollToItem(0) } }
    }
    }
}

internal fun progressSets(vm: AlgoViewModel, breakdown: String): List<Triple<String,List<Exercise>,String?>> = when (breakdown) {
    "Phase" -> vm.phases.filter { it.number<8 }.map { phase ->
        Triple(phase.name,vm.course.problems.filter { it.phase==phase.id },null)
    }
    "Pattern" -> vm.patterns.map { pattern ->
        val keys = vm.patterns.filter { it.parentId==pattern.id }.map { it.id } + pattern.id
        Triple(pattern.name,vm.course.problems.filter { it.pattern in keys },pattern.id)
    }
    else -> listOf("Easy","Medium","Hard").map { level ->
        Triple(level,vm.course.problems.filter { it.level==level },null)
    }
}

@Composable internal fun ProfileProgressSummary(vm: AlgoViewModel) {
    val solved = vm.solvedCount(vm.placements)
    val attempted = vm.progress.count { it.status != "NOT_STARTED" }
    val recorded = vm.attempts.size
    ForgeCard(if (AppStyle == ForgeStyle.CLASSIC) Pink else Paper) {
        Label("YOUR PROBLEMSET")
        Row(verticalAlignment = Alignment.Bottom) {
            Title("$solved", 38, Modifier.padding(top = 6.dp))
            Meta(" / ${vm.placements.size} solved", Modifier.padding(start = 6.dp, bottom = 5.dp))
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(solved, vm.placements.size, if (AppStyle == ForgeStyle.STUDIO) Palette.success else Mint)
        Spacer(Modifier.height(10.dp))
        Meta("$attempted attempted locally · $recorded recorded ${if (recorded == 1) "attempt" else "attempts"}")
    }
}

@Composable internal fun ProfilePracticeHistory(vm: AlgoViewModel,nav: NavHostController) {
    ForgeCard(Paper) {
        Title("Practice history",19)
        listOf("Independent solves" to vm.attempts.count { it.outcome=="SOLVED" && it.independentlySolved && !it.solutionViewed && !it.hintUsed },
            "Revision attempts" to vm.attempts.count { it.source=="REVISION" },
            "Bookmarked problems" to vm.bookmarks.size).forEach { (label,n) ->
            Row(Modifier.padding(top=8.dp)) { Text(label,Modifier.weight(1f)); Text("$n",fontWeight=FontWeight.Bold) }
        }
        if (vm.questions.isNotEmpty()) ListLink("Pattern challenge",
            "${vm.challengeAttempts.count { it.correct }} of ${vm.challengeAttempts.size} correct",
            Icons.Outlined.Bolt, Coral) { nav.navigate("challenge") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Backup(vm: AlgoViewModel) {
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    if (restoreUri != null) AlertDialog(onDismissRequest = { restoreUri = null }, title = { Text("Restore backup?") },
        text = { Text("Attempts will be merged. Matching progress, notes, bookmarks and revisions may be replaced. Full backups also replace reading data, sessions and settings, including reminders.") },
        confirmButton = { TextButton({ restoreUri?.let(vm::restoreBackup); restoreUri = null }) { Text("Restore") } },
        dismissButton = { TextButton({ restoreUri = null }) { Text("Cancel") } })
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        ForgeButton("Export backup", { export.launch("algoforge-backup.json") }, Yellow)
        ForgeButton("Restore", { restore.launch(arrayOf("application/json")) }, Paper)
    }
    vm.backupMessage?.let { Meta(it) }
}
