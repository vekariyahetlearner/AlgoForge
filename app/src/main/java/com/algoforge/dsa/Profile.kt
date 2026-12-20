package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.delay

@Composable internal fun AvatarButton(vm: AlgoViewModel, open: () -> Unit) {
    IconButton(open,Modifier.size(48.dp).semantics { contentDescription="Profile" }) {
        LeetCodePhoto(vm.leetCode.profile,41)
    }
}

@Composable internal fun ProfileScreen(vm: AlgoViewModel, nav: NavHostController) {
    val time by produceState(Instant.now()) {
        while (true) { value=Instant.now(); delay(60_000) }
    }
    val zone = ZoneId.systemDefault()
    val today = time.atZone(zone).toLocalDate()
    val utc = time.atZone(ZoneOffset.UTC).toLocalDate()
    val activity = studyActivity(vm,zone)
    val week = weeklyDays(today,activity.keys)
    val lc = vm.leetCode.profile
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,"Profile") { RoundAction(Icons.Outlined.Settings,"Settings",Yellow) { nav.navigate("settings") } }
        LazyColumn(contentPadding=FeedPadding,verticalArrangement=FeedGap) {
            if (lc == null) {
                item { LeetCodeCard(vm,nav) }
            } else {
                item {
                    ForgeCard(Lavender) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                            LeetCodePhoto(lc,66)
                            Column(Modifier.weight(1f)) {
                                val name = lc.identity?.realName.orEmpty()
                                Title(name.ifBlank { lc.username },23)
                                Meta(if (name.isBlank()) "LeetCode" else "@${lc.username} · LeetCode")
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Rank ${lc.identity?.ranking?.let { "#%,d".format(it) } ?: "—"}   ·   Rating ${lc.rating ?: "Unrated"}",
                            fontWeight=FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth().plate(Paper,15).padding(vertical=12.dp)) {
                            listOf(lc.total to "Solved",lc.easy to "Easy",lc.medium to "Medium",lc.hard to "Hard")
                                .forEach { (n,label) ->
                                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                                        Title(n.toString(),19)
                                        Meta(label)
                                    }
                                }
                        }
                    }
                }
                item {
                    ListLink("LeetCode account",if (vm.leetCode.needsLogin) "Sign in to resume sync" else "Sync and matched problems",
                        Icons.Outlined.Sync,Yellow) { nav.navigate("account") }
                }
            }
            item { ProfileActivity(vm,nav,today,utc,activity) }
            item { Label("AlgoForge study") }
            item {
                ForgeCard(Mint) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        FlameBadge()
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Label("Study streak")
                            Title(dayCount(streak(today,activity.keys)),23)
                        }
                        if (week>=vm.weeklyGoal) Chip("Goal met",Yellow)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Weekly goal · $week / ${vm.weeklyGoal} days",fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(week.coerceAtMost(vm.weeklyGoal),vm.weeklyGoal,DayColors.yellow)
                }
            }
        }
    }
}

@Composable internal fun AccountScreen(vm: AlgoViewModel,nav: NavHostController) {
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,"Connected account")
        LazyColumn(contentPadding=FeedPadding) { item { LeetCodeCard(vm,nav) } }
    }
}

@Composable internal fun SettingsScreen(vm: AlgoViewModel,nav: NavHostController) {
    var panel by rememberSaveable { mutableStateOf("") }
    val close = { panel="" }
    when (panel) {
        "reader" -> ReadingSettings(vm.readingTools,close)
        "code" -> RayCodeSettingsDialog(vm.codeSettings,{ vm.updateCodeSettings(it) },close)
    }
    Column(Modifier.fillMaxSize()) {
        TopLine(nav,"Settings")
        LazyColumn(contentPadding=FeedPadding,verticalArrangement=FeedGap) {
            item {
                ForgeCard(Paper) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Icon(if (Night) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,null)
                        Title("Appearance",20)
                    }
                    Spacer(Modifier.height(12.dp))
                    Choices(themeChoices,vm.appearance,vm::setTheme)
                    Meta("System follows your phone’s theme.",Modifier.padding(top=8.dp))
                }
            }
            item {
                Label("Profile & sync",Modifier.padding(bottom=8.dp))
                Column(Modifier.plate(Paper,18,4).padding(horizontal=12.dp,vertical=4.dp)) {
                    ListLink("LeetCode",vm.leetCode.profile?.let { "@${it.username}" } ?: "Connect your account",
                        Icons.Outlined.Sync,Yellow) { nav.navigate("account") }
                }
            }
            item {
                Label("Learning",Modifier.padding(bottom=8.dp))
                Column(Modifier.plate(Paper,18,4).padding(14.dp)) {
                    ReadingStepper("Weekly goal",vm.weeklyGoal,1..7,vm::changeGoal)
                    Meta("Study days per week, starting Monday. Log an attempt, finish a chapter or complete a quiz.")
                    HorizontalDivider(Modifier.padding(top=12.dp))
                    ListLink("Reading","Text size and line spacing",Icons.Outlined.TextFields,Mint) { panel="reader" }
                    HorizontalDivider()
                    ListLink("Code viewer","${vm.codeSettings.theme.name} · ${vm.codeSettings.fontSizeSp.toInt()} sp",
                        Icons.Outlined.Terminal,Coral) { panel="code" }
                }
            }
            item {
                Label("Practice data",Modifier.padding(bottom=8.dp))
                ForgeCard(Paper) {
                    Meta("Back up practice records, problem notes, bookmarks and revisions. Reading and app settings stay on this device.")
                    Spacer(Modifier.height(12.dp))
                    Backup(vm)
                }
                Meta("AlgoForge · ${BuildConfig.VERSION_NAME}",Modifier.padding(top=12.dp))
            }
        }
    }
}

@Composable private fun ProfileActivity(vm: AlgoViewModel, nav: NavHostController, today: LocalDate, utc: LocalDate,
    activity: Map<LocalDate,Int>) {
    val calendar = vm.leetCode.profile?.calendar
    var showStudy by rememberSaveable(vm.leetCode.profile?.username) { mutableStateOf(false) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if (calendar != null) Choices(listOf("LeetCode","Study"),if (showStudy) "Study" else "LeetCode") { showStudy=it=="Study" }
        if (!showStudy && calendar != null) {
            Heatmap(utc,calendar.counts,true)
            if (vm.leetCode.needsLogin) ForgeButton("Sign in to refresh", { nav.navigate("leetcodeSync") },fullWidth=true)
            else vm.leetCode.profile?.let { profile ->
                val stamp = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT)
                Meta(if (vm.leetCode.loading) "Syncing LeetCode…" else "Last synced " + stamp.format(java.util.Date(profile.updated)))
            }
        }
        else Heatmap(today,activity,false)
    }
}

@Composable private fun Heatmap(today: LocalDate, counts: Map<LocalDate,Int>, online: Boolean) {
    val colors = if (Night) listOf(Color(0xFF393942),Color(0xFF20604F),Color(0xFF309573),Color(0xFF5CCFA2),DayColors.mint)
        else listOf(Color(0xFFECEBE6),Mint,Color(0xFF63D19E),Color(0xFF259568),Color(0xFF10563F))
    var selected by remember(today) { mutableStateOf(today) }
    val start = today.with(DayOfWeek.MONDAY).minusWeeks(15)
    ForgeCard(Paper) {
        Title(if (online) "LeetCode activity" else "Study activity",21)
        val visible = counts.filterKeys { it in start..today }
        val unit = if (online) "submissions" else "activities"
        Meta("${visible.values.sum()} $unit · ${visible.size} active days in 16 weeks")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
            repeat(16) { week ->
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    repeat(7) { day ->
                        val date = start.plusWeeks(week.toLong()).plusDays(day.toLong())
                        val n = counts[date] ?: 0
                        val cell = Modifier.fillMaxWidth().aspectRatio(1f)
                        val shape = RoundedCornerShape(3.dp)
                        if (date>today) Spacer(cell) else Box(cell.background(colors[n.coerceAtMost(4)],shape)
                            .then(if (date==selected) Modifier.border(2.dp,Ink,shape) else Modifier)
                            .semantics { contentDescription = "$date, $n activities" }
                            .clickable { selected=date })
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            Meta(selected.format(DateTimeFormatter.ofPattern("MMM d"))+" · "+(counts[selected] ?: 0), Modifier.weight(1f))
            Meta("Less")
            colors.forEach { Spacer(Modifier.size(11.dp).background(it,RoundedCornerShape(2.dp))) }
            Meta("More")
        }
        Meta(if (online) "All submissions, grouped by UTC day." else "Counts attempts, completed chapters and quizzes.",Modifier.padding(top=6.dp))
    }
}
