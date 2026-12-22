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
        .map { it.problemId }.toSet() + revisit.filter { id -> plans.none { it.problemId==id && (!it.active || (it.plannedAt!=null && it.plannedAt>now)) } }

internal fun suggestions(all: List<Exercise>, topic: String?, exclude: Set<String>, status: (String) -> String) =
    all.filter { it.problemId !in exclude && status(it.problemId) in listOf("NOT_STARTED","ATTEMPTING") }
        .sortedWith(compareBy<Exercise> { status(it.problemId) != "ATTEMPTING" }
            .thenBy { it.topic != topic }.thenBy { it.phase }.thenBy { it.level != "Easy" }
            .thenBy { it.level == "Hard" }.thenBy { it.number }).take(3)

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
    val recommendations = vm.currentPicks()
    val daily = recommendations.firstOrNull()?.problem ?: all[dailyIndex(today, all.size)]
    val done = vm.attempts.any { it.problemId == daily.problemId && it.outcome == "SOLVED" && date(it.at) == today }
    val pending = pendingIds(vm.revisions, vm.progress.filter { it.status=="REVISIT" }.map { it.problemId }, now)
    val due = all.filter { it.problemId in pending }
    val recent = vm.recent
    val id = recent.substringAfter('/')
    val quiz = if (recent.startsWith("topicReview/")) vm.course.topics.find { it.name == Uri.decode(id) } else null
    val topic = vm.course.readings[id]?.topic ?: vm.course.exercises[id]?.topic ?: quiz?.name
    val picks = recommendations.drop(1)
    val last = vm.course.title(recent) ?: quiz?.let { "${it.name} quiz" }
    val continueStudy = { nav.continueStudy(vm) }
    if(AppStyle==ForgeStyle.STUDIO) {
        StudioToday(vm,nav,today,utc,calendar,activity,last,continueStudy,daily,done,due,picks)
        return
    }
    if(AppStyle==ForgeStyle.PIXEL) {
        PixelToday(vm,nav,today,utc,calendar,activity,last,continueStudy,daily,done,due,picks)
        return
    }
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
                RoundAction(Icons.Outlined.Settings,"Settings") { nav.navigate("settings") }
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
                Row(Modifier.fillMaxWidth().plate(HomeActionBg,14).clickable(onClick=continueStudy).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (last==null) "GET STARTED" else "CONTINUE",color=HomeActionEyebrow,fontWeight=FontWeight.Black,fontSize=11.sp)
                        Text(last ?: "Explore the study path",color=HomeActionText,fontWeight=FontWeight.Bold)
                    }
                    Icon(Icons.Outlined.ArrowForward,null,tint=HomeActionText)
                }
            }
        }
        item { HomeSessionEntry(vm,nav) }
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
        items(picks) { pick ->
            ProblemRow(vm,nav,pick.problem,sequence=picks.map { it.problem },recommendationReason=pick.reason)
        }
    }
}

@Composable private fun StudioToday(vm: AlgoViewModel,nav: NavHostController,today: LocalDate,utc: LocalDate,
    calendar: SubmissionCalendar?,activity: Map<LocalDate,Int>,last: String?,continueStudy: () -> Unit,
    daily: Exercise,done: Boolean,due: List<Exercise>,picks: List<LearningPick>) {
    val date = if (calendar == null) today else utc
    val days = calendar?.counts?.keys ?: activity.keys
    val streakDays = streak(date, days)
    val session = vm.learning.session
    val totalSteps = session?.steps?.size?.coerceAtLeast(1) ?: 2
    val doneSteps = session?.completed?.size ?: 0
    val nextSession = session?.next
    val recent = vm.recent
    val recentId = recent.substringAfter('/')
    val recentTopic = vm.course.readings[recentId]?.topic ?: vm.course.exercises[recentId]?.topic
        ?: if (recent.startsWith("topicReview/")) android.net.Uri.decode(recentId) else null
    val heroHeading = (recentTopic ?: "Foundations").trim()
    val words = heroHeading.split(' ').filter { it.isNotBlank() }
    val firstLine = if (words.size >= 2) words.dropLast(1).joinToString(" ") else heroHeading
    val accentWord = if (words.size >= 2) words.last() + "." else "."
    val streakPillBg = if (Night) Color(0xFF1F362D) else Color(0xFFDDF3E8)
    val streakPillFg = Palette.success
    val openDaily = {
        nav.currentBackStackEntry?.savedStateHandle?.remove<IntArray>("sequence")
        nav.navigate("problem/${daily.id}")
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)) {
        // Minimal brand header matching B · Studio prototype
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                ForgeLogo(30)
                Spacer(Modifier.width(10.dp))
                Text("AlgoForge", color = Ink, fontFamily = DisplayFamily, fontWeight = FontWeight.Bold,
                    fontSize = 18.sp, letterSpacing = (-0.4).sp, modifier = Modifier.weight(1f))
                RoundAction(Icons.Outlined.Search, "Search the course") { nav.navigate("search") }
                RoundAction(Icons.Outlined.Settings, "Settings") { nav.navigate("settings") }
            }
            Spacer(Modifier.height(18.dp))
        }
        // Eyebrow + compact Mint streak pill + expressive split display title
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Label("YOUR WORKSPACE", Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(100.dp)).background(streakPillBg)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Outlined.LocalFireDepartment, null, Modifier.size(13.dp), tint = streakPillFg)
                    Text(dayCount(streakDays), color = streakPillFg, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    append(firstLine)
                    if (words.size >= 2) append("\n")
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Palette.success))
                    append(accentWord)
                    pop()
                },
                color = Ink, fontFamily = DisplayFamily, fontWeight = FontWeight.Bold,
                fontSize = 38.sp, lineHeight = 41.sp, letterSpacing = (-1.4).sp
            )
            Spacer(Modifier.height(20.dp))
            // Thin segmented session track
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (session != null) "SESSION · $doneSteps OF $totalSteps" else today.format(DateTimeFormatter.ofPattern("EEE, MMM d")).uppercase(),
                    color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text(if (session != null) "~${session.minutes} min" else "${picks.size + 1} queued",
                    color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(totalSteps.coerceAtMost(4)) { idx ->
                    val filled = if (session != null) idx < doneSteps || (idx == doneSteps) else idx == 0
                    val color = when {
                        session != null && idx < doneSteps -> Palette.success
                        filled -> Palette.success.copy(alpha = if (Night) 0.55f else 0.7f)
                        else -> Palette.track
                    }
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(color))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        // Open Up Next block (NO boxed card soup!)
        item {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(6.dp).background(Palette.success, androidx.compose.foundation.shape.CircleShape))
                    Text(if (last == null) "START HERE" else "UP NEXT · CONTINUE",
                        color = Palette.success, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(last ?: "Explore the study path", color = Ink, fontFamily = DisplayFamily,
                    fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 29.sp, letterSpacing = (-0.6).sp)
                Spacer(Modifier.height(5.dp))
                Meta(if (last == null) "Pick your first lesson to begin." else "Your reading position is saved.")
                Spacer(Modifier.height(18.dp))
                // Signature Forge Yellow primary CTA (obsidian ink) matching B · Studio
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Palette.cta).clickable(onClick = continueStudy)
                    .heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (last == null) "Explore lessons" else "Continue learning",
                        color = Palette.ctaInk, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ArrowForward, null, Modifier.size(19.dp), tint = Palette.ctaInk)
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .clickable { vm.startLearningSession { nav.navigate("session") { launchSingleTop = true } } }
                    .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (nextSession != null) "01  Resume session · ${nextSession.title}" else "01  Start guided session",
                        color = Muted, fontSize = 12.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text("→", color = Palette.success, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Outline)
            }
        }
        // Daily challenge & reviews as clean hairline rows
        item {
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("For your next attempt", color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("All problems →", color = Muted, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                        nav.navigate("problems") { popUpTo("today") { saveState = true }; launchSingleTop = true; restoreState = true }
                    }.padding(horizontal = 4.dp, vertical = 2.dp))
            }
            Spacer(Modifier.height(6.dp))
            StudioProblemRow(
                title = daily.title,
                meta = "${if (done) "Done · " else "Daily · "}${daily.level} · ${daily.topic}",
                dotColor = if (done) Palette.dotMint else Palette.dotYellow,
                open = openDaily
            )
            if (due.isNotEmpty()) {
                HorizontalDivider(color = Outline)
                StudioProblemRow(
                    title = "${due.size} review${if (due.size == 1) "" else "s"} ready",
                    meta = "Scheduled recall from your recent attempts",
                    dotColor = Palette.dotLavender,
                    open = { nav.navigate("pending") }
                )
            }
        }
        items(picks.take(3)) { pick ->
            HorizontalDivider(color = Outline)
            StudioProblemRow(
                title = pick.problem.title,
                meta = "${pick.problem.level} · ${pick.reason}",
                dotColor = when (pick.problem.level) { "Easy" -> Palette.dotMint; "Medium" -> Palette.dotYellow; else -> Palette.dotCoral },
                open = { nav.navigate("problem/${pick.problem.id}") }
            )
        }
    }
}

@Composable private fun StudioProblemRow(title: String, meta: String, dotColor: androidx.compose.ui.graphics.Color, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(7.dp).background(dotColor, androidx.compose.foundation.shape.CircleShape))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
            Text(meta, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Icon(Icons.Outlined.ArrowForward, null, Modifier.size(16.dp), tint = Muted)
    }
}

@Composable private fun PixelToday(vm: AlgoViewModel,nav: NavHostController,today: LocalDate,utc: LocalDate,
    calendar: SubmissionCalendar?,activity: Map<LocalDate,Int>,last: String?,continueStudy: () -> Unit,
    daily: Exercise,done: Boolean,due: List<Exercise>,picks: List<LearningPick>) {
    val date = if (calendar == null) today else utc
    val days = calendar?.counts?.keys ?: activity.keys
    val current = streak(date, days)
    val nextSession = vm.learning.session?.next
    val openDaily = {
        nav.currentBackStackEntry?.savedStateHandle?.remove<IntArray>("sequence")
        nav.navigate("problem/${daily.id}")
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Authentic Pixel header with tonal circular icon buttons (no wireframe rings!)
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                        color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("AlgoForge", color = Ink, fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp)
                }
                RoundAction(Icons.Outlined.Search, "Search the course") { nav.navigate("search") }
                RoundAction(Icons.Outlined.Settings, "Settings") { nav.navigate("settings") }
            }
        }
        // Expressive M3 tonal Hero Card (28dp radius, ZERO border, high-contrast primaryContainer/onPrimaryContainer)
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Palette.heroBg).padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (last == null) "Start learning" else "Continue learning",
                        color = Palette.heroMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(100.dp)).background(Cream.copy(alpha = if (Night) 0.28f else 0.72f))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.LocalFireDepartment, null, Modifier.size(15.dp), tint = Palette.heroInk)
                        Text(dayCount(current), color = Palette.heroInk, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
                Text(last ?: "Explore the study path", color = Palette.heroInk,
                    fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Text(if (last == null) "Choose your first chapter and practice set." else "Resume right where you left off.",
                    color = Palette.heroMuted, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Palette.cta).clickable(onClick = continueStudy)
                    .heightIn(min = 52.dp).padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text(if (last == null) "Explore lessons" else "Continue",
                        color = Palette.ctaInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.ArrowForward, null, Modifier.size(18.dp), tint = Palette.ctaInk)
                }
            }
        }
        // Signature Pixel 2-column Bento Tiles (zero borders!)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Palette.tertiaryBg)
                    .clickable { vm.startLearningSession { nav.navigate("session") { launchSingleTop = true } } }
                    .padding(16.dp).heightIn(min = 128.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                        .background(Cream.copy(alpha = if (Night) 0.24f else 0.7f)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(22.dp), tint = Palette.tertiaryInk)
                    }
                    Column(Modifier.padding(top = 12.dp)) {
                        Text(if (nextSession == null) "Guided session" else "Resume session",
                            color = Palette.tertiaryInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp)
                        Text(nextSession?.title ?: "Lesson + practice",
                            color = Palette.tertiaryInk.copy(alpha = 0.78f), fontSize = 12.sp, lineHeight = 16.sp,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp))
                    }
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Palette.secondaryBg)
                    .clickable(onClick = openDaily)
                    .padding(16.dp).heightIn(min = 128.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                        .background(Cream.copy(alpha = if (Night) 0.24f else 0.7f)),
                        contentAlignment = Alignment.Center) {
                        Icon(if (done) Icons.Outlined.Check else Icons.Outlined.Bolt, null, Modifier.size(21.dp), tint = Palette.secondaryInk)
                    }
                    Column(Modifier.padding(top = 12.dp)) {
                        Text(if (done) "Challenge done" else "Daily challenge",
                            color = Palette.secondaryInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp)
                        Text("${daily.level} · ${daily.title}",
                            color = Palette.secondaryInk.copy(alpha = 0.78f), fontSize = 12.sp, lineHeight = 16.sp,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
        // Signature Pixel M3 Expressive grouped tonal list (24dp outer / 6dp inner corners, 2dp gap, NO borders!)
        if (due.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Paper)
                .clickable { nav.navigate("pending") }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Palette.surfaceHigh),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Replay, null, Modifier.size(21.dp), tint = Palette.cta)
                }
                Column(Modifier.weight(1f)) {
                    Text("Reviews ready", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Meta("${due.size} problem${if (due.size == 1) "" else "s"} due for recall")
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = Muted)
            }
        }
        val shown = picks.take(3)
        if (shown.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Up next", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text("See all", color = Palette.cta, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                        nav.navigate("problems") { popUpTo("today") { saveState = true }; launchSingleTop = true; restoreState = true }
                    }.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                shown.forEachIndexed { idx, pick ->
                    val topR = if (idx == 0) 24.dp else 6.dp
                    val botR = if (idx == shown.lastIndex) 24.dp else 6.dp
                    val shape = RoundedCornerShape(topStart = topR, topEnd = topR, bottomStart = botR, bottomEnd = botR)
                    val dotBg = when (pick.problem.level) {
                        "Easy" -> Palette.secondaryBg; "Medium" -> Palette.heroBg; else -> Palette.coral
                    }
                    val dotFg = when (pick.problem.level) {
                        "Easy" -> Palette.secondaryInk; "Medium" -> Palette.heroInk; else -> Ink
                    }
                    Row(Modifier.fillMaxWidth().clip(shape).background(Paper)
                        .clickable { nav.navigate("problem/${pick.problem.id}") }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.clip(RoundedCornerShape(100.dp)).background(dotBg).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                Text(pick.problem.level, color = dotFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(pick.problem.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
                            Meta(pick.reason)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp), tint = Muted)
                    }
                }
            }
        }
    }
}

@Composable private fun HomeSessionEntry(vm: AlgoViewModel,nav: NavHostController) {
    val next=vm.learning.session?.next
    ListLink(if(next==null) "Guided session" else "Resume session",
        next?.title ?: "A short chapter, problem and review",
        Icons.Outlined.PlayCircle,Mint) {
        vm.startLearningSession { nav.navigate("session") { launchSingleTop=true } }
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

@Composable internal fun RecommendationRow(p: Exercise, reason: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().plate(Paper,16,3).clickable(onClick=open).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Chip(p.level,p.tint())
            Title(p.title,16)
            Meta(reason)
        }
        Icon(Icons.Outlined.ChevronRight,null,tint=Ink)
    }
}

internal fun learningKind(kind: String) = when(kind) { "lesson" -> "Learn"; "review" -> "Recall"; else -> "Practise" }
