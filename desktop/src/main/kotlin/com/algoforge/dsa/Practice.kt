package com.algoforge.dsa

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

internal fun Exercise.matches(q: String) = title.contains(q, true) || group.contains(q, true) ||
    topic.contains(q, true) || q.trimStart('#').toIntOrNull() == number

@Composable internal fun Exercise.tint() = when (level) { "Easy" -> Mint; "Medium" -> Yellow; else -> Coral }
internal fun String.pretty() = lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
internal fun ProblemRow(
    vm: AlgoViewModel,
    nav: NavHostController,
    p: Exercise,
    review: Boolean = false,
    sequence: List<Exercise>,
    recommendationReason: String? = null,
) {
    val context = LocalContext.current
    val status = vm.statusOf(p.problemId)
    val saved = vm.bookmarks.any { it.problemId == p.problemId }
    val planned = vm.revisions.find { it.problemId == p.problemId && it.active }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Paper)
            .border(1.dp, Outline.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .clickable {
                nav.currentBackStackEntry?.savedStateHandle?.set("sequence", sequence.map { it.number }.toIntArray())
                nav.navigate("problem/${p.id}?review=$review")
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (status == "SOLVED") {
            Icon(Icons.Outlined.CheckCircle, "Solved", Modifier.size(18.dp), tint = Palette.success)
        } else {
            Text(
                p.number.toString().padStart(3, '0'),
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(p.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = listOfNotNull(
                recommendationReason,
                p.group.takeIf { recommendationReason == null },
                vm.manualStatus(p.problemId)?.takeIf { it == "ATTEMPTING" || it == "REVISIT" }?.pretty(),
                if (planned != null) planned.plannedAt?.let { DateFormat.getDateInstance().format(Date(it)) } ?: "Planned" else null,
                if (review && vm.notes.any { it.problemId == p.problemId && it.text.isNotBlank() }) "Notes" else null,
            )
            if (details.isNotEmpty()) Meta(details.joinToString(" · "))
        }
        Chip(p.level, p.tint())
        IconButton({ vm.bookmark(p.problemId, !saved) }, Modifier.size(28.dp)) {
            Icon(
                if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                if (saved) "Remove bookmark" else "Bookmark",
                Modifier.size(16.dp),
                tint = if (saved) Ink else Muted,
            )
        }
        IconButton({ context.external(p.leetcode) }, Modifier.size(28.dp)) {
            Icon(Icons.Outlined.Code, "Open on LeetCode", Modifier.size(16.dp), tint = Muted)
        }
    }
}

@Composable
internal fun Pick(hint: String, value: String, choices: List<String>, allowClear: Boolean = true, change: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (value.isBlank()) Paper else SelectionFill)
                .border(1.dp, Outline.copy(alpha = if (value.isBlank()) 0.35f else 0.7f), RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                value.ifBlank { hint },
                color = if (value.isBlank()) Ink else AccentInk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp), tint = if (value.isBlank()) Muted else AccentInk)
        }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 380.dp).background(Cream)) {
            (if (allowClear) listOf("") + choices else choices).forEach { v ->
                DropdownMenuItem(
                    text = { Text(v.ifBlank { hint }, fontSize = 13.sp, fontWeight = if (value == v) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { expanded = false; change(v) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Browse(vm: AlgoViewModel, nav: NavHostController, review: Boolean = false, pendingOnly: Boolean = false) {
    var q by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    val saved = vm.bookmarks.map { it.problemId }.toSet()
    val notes = vm.notes.filter { it.text.isNotBlank() }.map { it.problemId }.toSet()
    val planned = vm.revisions.filter { it.active }.map { it.problemId }.toSet()
    val history = vm.attempts.filter { it.source == "REVISION" }
    val ids = if (pendingOnly) {
        pendingIds(vm.revisions, vm.progress.filter { it.status == "REVISIT" }.map { it.problemId }, System.currentTimeMillis())
    } else {
        saved + notes + planned + vm.progress.filter { it.status == "REVISIT" }.map { it.problemId }
    }
    val all = vm.course.problems
    val list = all.filter { p ->
        val id = p.problemId
        val s = vm.statusOf(id)
        (!review || id in ids) && p.matches(q.trim()) &&
            (topic.isEmpty() || p.topic == topic) && (level.isEmpty() || level == p.level) &&
            (group.isEmpty() || p.group == group) && when (status) {
                "" -> true
                "Attempting", "Revisit" -> vm.manualStatus(id)?.pretty() == status
                "Unsolved" -> s != "SOLVED"
                "Saved" -> id in saved
                "Notes" -> id in notes
                "Planned" -> id in planned
                else -> s.pretty() == status
            }
    }
    val filtered = listOf(q, topic, level, status, group).any { it.isNotEmpty() }
    val state = rememberLazyListState()
    var lastFilter by rememberSaveable { mutableStateOf(listOf(q, topic, level, status, group).joinToString()) }
    val filter = listOf(q, topic, level, status, group).joinToString()
    LaunchedEffect(filter) { if (filter != lastFilter) { state.scrollToItem(0); lastFilter = filter } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = FeedPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (pendingOnly) RoundAction(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { nav.popBackStack() }
                    Title(if (pendingOnly) "Pending revisions" else if (review) "Review" else "Problems", 22, Modifier.weight(1f))
                    if (!review) Chip("C++17", Mint)
                    if (!review && list.isNotEmpty()) {
                        ForgeButton("Random", {
                            nav.currentBackStackEntry?.savedStateHandle?.set("sequence", list.map { it.number }.toIntArray())
                            nav.navigate("problem/${list.random().id}")
                        }, Yellow)
                    }
                }
            }
            if (review && !pendingOnly) item {
                val solvedTotal = all.count { vm.statusOf(it.problemId) == "SOLVED" }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ForgeCard(Yellow, Modifier.weight(1f).clickable { nav.navigate("flashcards") }) {
                        Label("Flashcards")
                        Spacer(Modifier.height(4.dp))
                        Title(if (solvedTotal == 0) "0 unlocked" else "$solvedTotal solved", 16)
                        Meta("Recall optimal C++17")
                    }
                    ForgeCard(Mint, Modifier.weight(1f).clickable { nav.navigate("pending") }) {
                        Label("Due now")
                        Spacer(Modifier.height(4.dp))
                        Title("${vm.dueProblems().size} ready", 16)
                        Meta("Adaptive recall queue")
                    }
                    ForgeCard(Paper, Modifier.weight(1f).clickable { nav.navigate("savedReading") }) {
                        Label("Reading notes")
                        Spacer(Modifier.height(4.dp))
                        Title("${vm.readingTools.savedCount} saved", 16)
                        Meta("Highlights & bookmarks")
                    }
                }
            }
            if (review && ids.isEmpty()) item {
                ForgeCard(Lavender) {
                    Title(if (pendingOnly) "All caught up" else "No problems saved yet", 17)
                    Spacer(Modifier.height(4.dp))
                    if (!pendingOnly) Meta("Bookmark a problem, write a note or plan a revision to keep it here.")
                    Spacer(Modifier.height(10.dp))
                    ForgeButton("Browse problems", {
                        nav.navigate("problems") { popUpTo("today") { saveState = true }; restoreState = true }
                    })
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.widthIn(min = 240.dp, max = 380.dp).weight(1f, fill = false)) {
                                SearchBox(q, "Search #, title, or pattern") { q = it }
                            }
                            Pick("Topic", topic, all.map { it.topic }.distinct()) { topic = it; group = "" }
                            Pick("Level", level, listOf("Easy", "Medium", "Hard")) { level = it }
                            Pick("Status", status, listOf("Unsolved", "Solved", "Not started", "Attempting", "Revisit", "Saved", "Notes", "Planned")) { status = it }
                            if (topic.isNotBlank()) Pick("Pattern", group, all.filter { it.topic == topic }.map { it.group }.distinct()) { group = it }
                            if (filtered) TextButton({ q = ""; topic = ""; level = ""; status = ""; group = "" }) {
                                Text("Clear", fontSize = 12.5.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Meta("${list.size} problem" + if (list.size == 1) "" else "s", Modifier.weight(1f))
                            if (!review && !filtered) Meta("${all.count { vm.statusOf(it.problemId) == "SOLVED" }} / ${all.size} solved")
                        }
                    }
                }
                if (list.isEmpty()) item { Meta("No matches. Try a different search or clear the filters.") }
                if (review) {
                    items(list, key = { it.id }) { ProblemRow(vm, nav, it, true, list) }
                } else {
                    itemsIndexed(list, key = { _, it -> it.id }) { i, p ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (list.getOrNull(i - 1)?.topic != p.topic) {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Lavender.copy(alpha = 0.7f))
                                        .clickable { nav.topic(vm, p.topic) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(p.topic, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text("Open section →", color = Muted, fontSize = 12.sp)
                                }
                            }
                            ProblemRow(vm, nav, p, sequence = list)
                        }
                    }
                }
            }
            if (review && !pendingOnly && history.isNotEmpty() && !filtered) {
                item { Title("Revision history", 17, Modifier.padding(top = 8.dp)) }
                items(history) { attempt ->
                    all.find { it.problemId == attempt.problemId }?.let { p ->
                        ListLink(
                            p.title,
                            "${attempt.outcome.pretty()} · ${DateFormat.getDateInstance().format(Date(attempt.at))}",
                            Icons.Outlined.History,
                            Lavender,
                        ) { nav.navigate("problem/${p.id}?review=true") }
                    }
                }
            }
        }
        val scrolled by remember { derivedStateOf { state.firstVisibleItemIndex > 2 } }
        val scope = rememberCoroutineScope()
        if (scrolled) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            RoundAction(Icons.Outlined.VerticalAlignTop, "Back to top", Yellow) { scope.launch { state.scrollToItem(0) } }
        }
    }
}

internal fun progressSets(vm: AlgoViewModel, breakdown: String): List<Triple<String, List<Exercise>, String?>> = when (breakdown) {
    "Phase" -> vm.phases.filter { it.number < 8 }.map { phase ->
        Triple(phase.name, vm.course.problems.filter { it.phase == phase.id }, null)
    }
    "Pattern" -> vm.patterns.map { pattern ->
        val keys = vm.patterns.filter { it.parentId == pattern.id }.map { it.id } + pattern.id
        Triple(pattern.name, vm.course.problems.filter { it.pattern in keys }, pattern.id)
    }
    else -> listOf("Easy", "Medium", "Hard").map { level ->
        Triple(level, vm.course.problems.filter { it.level == level }, null)
    }
}

@Composable
internal fun ProfileProgressSummary(vm: AlgoViewModel) {
    val solved = vm.solvedCount(vm.placements)
    val attempted = vm.progress.count { it.status != "NOT_STARTED" }
    val recorded = vm.attempts.size
    ForgeCard(if (AppStyle == ForgeStyle.CLASSIC) Pink else Paper) {
        Label("YOUR PROBLEMSET")
        Row(verticalAlignment = Alignment.Bottom) {
            Title("$solved", 24, Modifier.padding(top = 4.dp))
            Meta(" / ${vm.placements.size} solved", Modifier.padding(start = 6.dp, bottom = 2.dp))
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(solved, vm.placements.size, if (AppStyle == ForgeStyle.STUDIO) Palette.success else Mint)
        Spacer(Modifier.height(8.dp))
        Meta("$attempted attempted locally · $recorded recorded ${if (recorded == 1) "attempt" else "attempts"}")
    }
}

@Composable
internal fun ProfilePracticeHistory(vm: AlgoViewModel, nav: NavHostController) {
    ForgeCard(Paper) {
        Title("Practice history", 16)
        listOf(
            "Independent solves" to vm.attempts.count { it.outcome == "SOLVED" && it.independentlySolved && !it.solutionViewed && !it.hintUsed },
            "Revision attempts" to vm.attempts.count { it.source == "REVISION" },
            "Bookmarked problems" to vm.bookmarks.size,
        ).forEach { (label, n) ->
            Row(Modifier.padding(top = 6.dp)) {
                Text(label, Modifier.weight(1f), fontSize = 13.sp)
                Text("$n", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (vm.questions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            ListLink(
                "Pattern challenge",
                "${vm.challengeAttempts.count { it.correct }} of ${vm.challengeAttempts.size} correct",
                Icons.Outlined.Bolt,
                Coral,
            ) { nav.navigate("challenge") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Backup(vm: AlgoViewModel) {
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }
    if (restoreUri != null) DesktopModalDialog(onDismissRequest = { restoreUri = null }, title = "Restore backup?") {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Title("Restore backup?", 18)
            Meta("Attempts will be merged. Matching progress, notes, bookmarks and revisions may be replaced. Full backups also replace reading data, sessions and settings.")
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton({ restoreUri = null }) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                ForgeButton("Restore", { restoreUri?.let(vm::restoreBackup); restoreUri = null }, Yellow)
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ForgeButton("Export backup", { export.launch("algoforge-backup.json") }, Yellow)
        ForgeButton("Restore backup", { restore.launch(arrayOf("application/json")) }, Paper)
    }
    vm.backupMessage?.let { Meta(it, Modifier.padding(top = 6.dp)) }
}
