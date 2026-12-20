package com.algoforge.dsa

import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

// 137 is coprime to 600, so every exercise comes up once per cycle.
internal fun dailyIndex(today: LocalDate, size: Int) =
    Math.floorMod(today.toEpochDay() * 137L, size.toLong()).toInt()

internal fun pendingIds(plans: List<RevisionPlanEntity>, revisit: List<String>, now: Long) =
    plans.filter { it.active && (it.plannedAt == null || it.plannedAt <= now) }
        .map { it.problemId }.toSet() + revisit

internal fun suggestions(all: List<Exercise>, topic: String?, exclude: Set<String>, status: (String) -> String) =
    all.filter { it.problemId !in exclude && status(it.problemId) in listOf("NOT_STARTED","ATTEMPTING") }
        .sortedWith(compareBy<Exercise> { status(it.problemId) != "ATTEMPTING" }
            .thenBy { it.topic != topic }.thenBy { it.phase }.thenBy { it.level != "Easy" }
            .thenBy { it.level == "Hard" }.thenBy { it.number }).take(3)

@Composable internal fun Today(vm: AlgoViewModel, nav: NavHostController) {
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
    val activity = studyActivity(vm,zone)
    val all = vm.course.problems
    val daily = all[dailyIndex(today, all.size)]
    val done = vm.attempts.any { it.problemId == daily.problemId && it.outcome == "SOLVED" && date(it.at) == today }
    val pending = pendingIds(vm.revisions, vm.progress.filter { it.status=="REVISIT" }.map { it.problemId }, now)
    val due = all.filter { it.problemId in pending }
    val recent = vm.recent
    val id = recent.substringAfter('/')
    val quiz = if (recent.startsWith("topicReview/")) vm.course.topics.find { it.name == Uri.decode(id) } else null
    val topic = vm.course.readings[id]?.topic ?: vm.course.exercises[id]?.topic ?: quiz?.name
    val picks = suggestions(all, topic, pending + daily.problemId, vm::statusOf)
    val last = vm.course.title(recent) ?: quiz?.let { "${it.name} quiz" }
    LazyColumn(Modifier.fillMaxSize(), contentPadding=FeedPadding, verticalArrangement=FeedGap) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                ForgeLogo()
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Label(today.format(DateTimeFormatter.ofPattern("EEE, MMM d")))
                    Title("AlgoForge",27)
                }
                RoundAction(Icons.Outlined.Search,"Search the course") { nav.navigate("search") }
                AvatarButton(vm) { nav.navigate("profile") }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().plate(Mint,23,5).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                val date = if (calendar == null) today else utc
                val days = calendar?.counts?.keys ?: activity.keys
                val current = streak(date,days)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Label(if (calendar == null) "Study streak" else "LeetCode streak")
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            FlameBadge()
                            Title(dayCount(current), when {
                                current >= 1000 -> 26
                                current >= 100 -> 29
                                current >= 10 -> 32
                                else -> 36
                            })
                        }
                        if (calendar != null) Chip("Best  ·  ${dayCount(calendar.best)}",Yellow)
                        else Meta(if (date in days) "Studied today" else if (current>0) "Study today to keep it going" else "Start with one study day")
                    }
                    if (androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f &&
                        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 390) Mascot()
                }
                StreakWeek(date, days)
                Row(Modifier.fillMaxWidth().plate(DayColors.ink,14).clickable {
                    if (last==null) nav.navigate("roadmap")
                    else if (recent.startsWith("problem/")) {
                        val review = vm.sessions.getBoolean("$id/review",false)
                        nav.currentBackStackEntry?.savedStateHandle?.set("sequence",
                            vm.sessions.getString("$id/sequence","").orEmpty().split(',').mapNotNull { it.toIntOrNull() }.toIntArray())
                        nav.navigate("$recent?review=$review&resume=true")
                    } else nav.navigate(recent)
                }.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (last==null) "GET STARTED" else "CONTINUE",color=DayColors.yellow,fontWeight=FontWeight.Black,fontSize=11.sp)
                        Text(last ?: "Explore the study path",color=DayColors.paper,fontWeight=FontWeight.Bold)
                    }
                    Icon(Icons.Outlined.ArrowForward,null,tint=DayColors.paper)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().plate(if(done) Mint else Yellow,18,4).padding(horizontal=13.dp,vertical=10.dp)) {
                Label(if (done) "Daily challenge complete" else "Daily coding challenge")
                ListLink(daily.title,"${daily.level}  •  ${daily.topic}",if(done) Icons.Outlined.Check else Icons.Outlined.Bolt,Paper) {
                    nav.currentBackStackEntry?.savedStateHandle?.remove<IntArray>("sequence")
                    nav.navigate("problem/${daily.id}")
                }
            }
        }
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Title("Pending revisions",20,Modifier.weight(1f))
                Chip("${due.size}",Lavender)
            }
            if(due.isEmpty()) Meta("You’re caught up. Plan a revision from any problem.")
        }
        items(due.take(2)) { ProblemRow(vm,nav,it,true,due) }
        if (due.size>2) item {
            TextButton({ nav.navigate("pending") }) { Text("See all ${due.size} revisions →") }
        }
        if (picks.isNotEmpty()) item { Title("Today’s picks",22) }
        items(picks) { ProblemRow(vm,nav,it,sequence=picks) }
    }
}

@Composable internal fun studyActivity(vm: AlgoViewModel,zone: ZoneId): Map<LocalDate,Int> {
    fun date(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val completed = vm.readingTools.completedAt.values.toList()
    val activity = remember(vm.attempts, vm.challengeAttempts, completed, vm.quizDays, zone) {
        ((vm.attempts.map { it.at } + vm.challengeAttempts.map { it.at } + completed).map(::date) +
            vm.quizDays.map { LocalDate.parse(it.substringBefore('/')) }).groupingBy { it }.eachCount()
    }
    return activity
}
