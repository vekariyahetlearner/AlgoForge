package com.algoforge.dsa

import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

internal fun streak(today: LocalDate, active: Set<LocalDate>): Int {
    var date = if (today in active) today else today.minusDays(1)
    var count = 0
    while (date in active) {
        count++
        date = date.minusDays(1)
    }
    return count
}

internal fun weeklyDays(today: LocalDate, active: Set<LocalDate>) =
    active.count { it >= today.with(DayOfWeek.MONDAY) && it <= today }

internal fun dailyIndex(today: LocalDate, size: Int) =
    Math.floorMod(today.toEpochDay() * 137L, size.toLong()).toInt()

internal fun pendingIds(plans: List<RevisionPlanEntity>, revisit: List<String>, now: Long) =
    plans.filter { it.active && (it.plannedAt == null || it.plannedAt <= now) }
        .map { it.problemId }.toSet() + revisit.filter { id ->
        plans.none { it.problemId == id && (!it.active || (it.plannedAt != null && it.plannedAt > now)) }
    }

internal fun suggestions(all: List<Exercise>, topic: String?, exclude: Set<String>, status: (String) -> String) =
    all.filter { it.problemId !in exclude && status(it.problemId) in listOf("NOT_STARTED", "ATTEMPTING") }
        .sortedWith(
            compareBy<Exercise> { status(it.problemId) != "ATTEMPTING" }
                .thenBy { it.topic != topic }.thenBy { it.phase }.thenBy { it.level != "Easy" }
                .thenBy { it.level == "Hard" }.thenBy { it.number },
        ).take(3)

internal fun NavHostController.continueStudy(vm: AlgoViewModel) {
    val recent = vm.recent
    val id = recent.substringAfter('/')
    val target = when {
        recent.startsWith("topicReview/") && vm.course.topics.any { it.name == Uri.decode(id) } -> recent
        vm.course.title(recent) == null -> "roadmap"
        recent.startsWith("problem/") -> {
            val review = vm.sessions.getBoolean("$id/review", false)
            val sequence = vm.sessions.getString("$id/sequence", "").orEmpty().split(',')
                .mapNotNull { it.toIntOrNull() }.filter { it in 1..vm.course.problems.size }
            currentBackStackEntry?.savedStateHandle?.set("sequence", sequence.toIntArray())
            "$recent?review=$review&resume=true"
        }
        else -> recent
    }
    navigate(target) { launchSingleTop = true }
}

@Composable
internal fun Today(vm: AlgoViewModel, nav: NavHostController) {
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60000L - value % 60000L)
        }
    }
    val zone = ZoneId.systemDefault()
    fun date(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val today = date(now)
    val utc = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate()
    val calendar = vm.leetCode.profile?.calendar
    val activity = studyActivity(vm, zone)
    val all = vm.course.problems
    val recommendations = vm.currentPicks()
    val daily = recommendations.firstOrNull()?.problem ?: all[dailyIndex(today, all.size)]
    val done = vm.attempts.any { it.problemId == daily.problemId && it.outcome == "SOLVED" && date(it.at) == today }
    val pending = pendingIds(vm.revisions, vm.progress.filter { it.status == "REVISIT" }.map { it.problemId }, now)
    val due = all.filter { it.problemId in pending }
    val recent = vm.recent
    val id = recent.substringAfter('/')
    val quiz = if (recent.startsWith("topicReview/")) vm.course.topics.find { it.name == Uri.decode(id) } else null
    val picks = recommendations.drop(1)
    val last = vm.course.title(recent) ?: quiz?.let { "${it.name} quiz" }
    val continueStudy = { nav.continueStudy(vm) }
    val activeDate = if (calendar == null) today else utc
    val activeDays = calendar?.counts?.keys ?: activity.keys
    val streakDays = streak(activeDate, activeDays)
    val solvedTotal = vm.solvedCount(vm.placements)
    val nextSession = vm.learning.session?.next

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoCol = maxWidth >= 680.dp
        val threeSummary = maxWidth >= 760.dp

        LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
            // Header row
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label(today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")))
                        Title("Today's Workspace", 22)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForgeButton(
                            if (nextSession == null) "Start guided session" else "Resume session",
                            { vm.startLearningSession { nav.navigate("session") { launchSingleTop = true } } },
                            Paper,
                        )
                        ForgeButton(if (last == null) "Explore study path" else "Continue: $last", continueStudy, Yellow)
                    }
                }
            }

            // Summary metric cards (horizontal row on PC)
            item {
                val streakCard: @Composable (Modifier) -> Unit = { mod ->
                    ForgeCard(Mint, mod) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlameBadge()
                            Column(Modifier.weight(1f)) {
                                Label(if (calendar == null) "Study streak" else "LeetCode streak")
                                Title(dayCount(streakDays), 20)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        StreakWeek(activeDate, activeDays)
                    }
                }
                val progressCard: @Composable (Modifier) -> Unit = { mod ->
                    ForgeCard(Paper, mod) {
                        Label("Course progress")
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Title("$solvedTotal", 22)
                            Meta(" / ${vm.placements.size} solved", Modifier.padding(start = 4.dp, bottom = 2.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(solvedTotal, vm.placements.size, Mint)
                        Spacer(Modifier.height(6.dp))
                        val week = weeklyDays(today, activity.keys)
                        Meta("Weekly goal: $week / ${vm.weeklyGoal} days")
                    }
                }
                val dailyCard: @Composable (Modifier) -> Unit = { mod ->
                    val onBrightYellow = !done && (AppStyle == ForgeStyle.CLASSIC || AppStyle == ForgeStyle.STUDIO)
                    val dailyInk = if (onBrightYellow) DayColors.ink else Ink
                    val dailySub = if (onBrightYellow) DayColors.ink.copy(alpha = 0.72f) else Muted
                    ForgeCard(if (done) Mint else Yellow, mod.clickable {
                        nav.currentBackStackEntry?.savedStateHandle?.remove<IntArray>("sequence")
                        nav.navigate("problem/${daily.id}")
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (done) "DAILY CHALLENGE COMPLETE" else "DAILY CODING CHALLENGE"),
                                color = dailySub,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Chip(daily.level, Paper)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            daily.title,
                            color = dailyInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            daily.topic,
                            color = dailySub,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (done) "Review solution →" else "Open challenge →",
                            color = dailyInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                if (threeSummary) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        streakCard(Modifier.weight(1f).fillMaxHeight())
                        progressCard(Modifier.weight(1f).fillMaxHeight())
                        dailyCard(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        streakCard(Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            progressCard(Modifier.weight(1f))
                            dailyCard(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Two-column desktop feed: Recommended Picks (Left) + Revisions & Tools (Right)
            item {
                val leftPane: @Composable (Modifier) -> Unit = { mod ->
                    ForgeCard(Paper, mod) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Title("Recommended next", 17, Modifier.weight(1f))
                            TextButton({ nav.switchTab("problems") }) { Text("All problems →", fontSize = 12.5.sp) }
                        }
                        if (picks.isEmpty()) {
                            Meta("Great work — explore the study path for more topics.")
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                picks.forEach { pick ->
                                    DesktopTodayProblemRow(pick.problem, pick.reason) {
                                        nav.currentBackStackEntry?.savedStateHandle?.set(
                                            "sequence",
                                            picks.map { it.problem.number }.toIntArray(),
                                        )
                                        nav.navigate("problem/${pick.problem.id}")
                                    }
                                }
                            }
                        }
                    }
                }

                val rightPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ForgeCard(Paper) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Title("Pending revisions", 17, Modifier.weight(1f))
                                Chip("${due.size}", Lavender)
                            }
                            Spacer(Modifier.height(6.dp))
                            if (due.isEmpty()) {
                                Meta("You're caught up. Plan a revision from any problem.")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    due.take(3).forEach { p ->
                                        DesktopTodayProblemRow(p, vm.reviewReason(p.problemId)) {
                                            nav.currentBackStackEntry?.savedStateHandle?.set(
                                                "sequence",
                                                due.map { it.number }.toIntArray(),
                                            )
                                            nav.navigate("problem/${p.id}?review=true")
                                        }
                                    }
                                }
                                if (due.size > 3) {
                                    TextButton({ nav.navigate("pending") }) {
                                        Text("See all ${due.size} revisions →", fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                        ForgeCard(Paper) {
                            Title("Quick tools", 16)
                            Spacer(Modifier.height(4.dp))
                            ListLink("Solved flashcards", "Swipe and recall optimal C++17", Icons.Outlined.Style, Yellow) {
                                nav.navigate("flashcards")
                            }
                            ListLink("Animations library", "${vm.course.demos.size} step-by-step visual decks", Icons.Outlined.Slideshow, Mint) {
                                nav.navigate("animations")
                            }
                            ListLink("Pattern challenge", "Train pattern recognition", Icons.Outlined.Bolt, Coral) {
                                nav.navigate("challenge")
                            }
                            ListLink("Saved reading", "${vm.readingTools.savedCount} highlights and notes", Icons.Outlined.Bookmarks, Lavender) {
                                nav.navigate("savedReading")
                            }
                        }
                    }
                }

                if (twoCol) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        leftPane(Modifier.weight(1.15f))
                        rightPane(Modifier.weight(0.85f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        leftPane(Modifier.fillMaxWidth())
                        rightPane(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopTodayProblemRow(p: Exercise, subtitle: String, open: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Cream)
            .border(1.dp, Outline.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .clickable(onClick = open)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Chip(p.level, p.tint())
        Column(Modifier.weight(1f)) {
            Text(p.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Meta(subtitle)
        }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = Muted)
    }
}

@Composable
internal fun studyActivity(vm: AlgoViewModel, zone: ZoneId): Map<LocalDate, Int> {
    fun date(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val completed = vm.readingTools.completedAt.values.toList()
    return remember(vm.attempts, vm.challengeAttempts, completed, vm.quizDays, zone) {
        ((vm.attempts.map { it.at } + vm.challengeAttempts.map { it.at } + completed).map(::date) +
            vm.quizDays.map { LocalDate.parse(it.substringBefore('/')) }).groupingBy { it }.eachCount()
    }
}

@Composable
internal fun RecommendationRow(p: Exercise, reason: String, open: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().plate(Paper, 10, 2).clickable(onClick = open).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Chip(p.level, p.tint())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Title(p.title, 15)
            Meta(reason)
        }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = Ink)
    }
}

internal fun learningKind(kind: String) = when (kind) {
    "lesson" -> "Learn"
    "review" -> "Recall"
    else -> "Practise"
}
