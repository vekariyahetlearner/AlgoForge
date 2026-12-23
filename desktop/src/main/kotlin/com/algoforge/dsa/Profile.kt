package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
internal fun AvatarButton(vm: AlgoViewModel, open: () -> Unit) {
    IconButton(open, Modifier.size(36.dp).semantics { contentDescription = "Profile" }) {
        LeetCodePhoto(vm.leetCode.profile, 32)
    }
}

@Composable
internal fun ProfileScreen(vm: AlgoViewModel, nav: NavHostController) {
    val time by produceState(Instant.now()) {
        while (true) { value = Instant.now(); delay(60_000) }
    }
    val zone = ZoneId.systemDefault()
    val today = time.atZone(zone).toLocalDate()
    val utc = time.atZone(ZoneOffset.UTC).toLocalDate()
    val activity = studyActivity(vm, zone)
    val week = weeklyDays(today, activity.keys)
    val lc = vm.leetCode.profile
    var section by rememberSaveable { mutableStateOf("Overview") }
    var breakdown by rememberSaveable { mutableStateOf("Phase") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val sets = progressSets(vm, breakdown)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoCol = maxWidth >= 700.dp
        LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Label("YOUR SPACE")
                        Title("Profile & Progress", 22)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForgeButton("Settings", { nav.navigate("settings") }, Paper)
                    }
                }
            }
            item {
                Box(Modifier.widthIn(max = 360.dp)) {
                    Choices(listOf("Overview", "Progress"), section) { section = it }
                }
            }
            if (section == "Overview") {
                item {
                    val leftPane: @Composable (Modifier) -> Unit = { mod ->
                        Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (lc == null) ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Paper) {
                                Title("Connect LeetCode", 17)
                                Spacer(Modifier.height(4.dp))
                                Meta("Sign in inside the split browser or use your public username to sync stats, streak, and solved problems.")
                                Spacer(Modifier.height(10.dp))
                                ForgeButton("Connect LeetCode", { nav.navigate("account") }, fullWidth = true)
                            } else ForgeCard(Paper) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LeetCodePhoto(lc, 48)
                                    Column(Modifier.weight(1f)) {
                                        Title(lc.identity?.realName?.ifBlank { lc.username } ?: lc.username, 17)
                                        Meta("@${lc.username} · LeetCode")
                                    }
                                    ForgeButton("Sync & Manage", { nav.navigate("account") }, Yellow)
                                }
                                Spacer(Modifier.height(8.dp))
                                Meta("${lc.total} solved on LeetCode · Rating ${lc.rating ?: "—"}")
                                Meta("Easy ${lc.easy} · Medium ${lc.medium} · Hard ${lc.hard}")
                            }
                            ProfileProgressSummary(vm)
                            val goalTint = if (AppStyle == ForgeStyle.PIXEL) Palette.secondaryBg else Mint
                            Row(
                                Modifier.fillMaxWidth().plate(goalTint, 12, 2).padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FlameBadge()
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${dayCount(streak(today, activity.keys))} study streak", color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Meta("Weekly goal · $week / ${vm.weeklyGoal} ${if (vm.weeklyGoal == 1) "day" else "days"}")
                                }
                                if (week >= vm.weeklyGoal) Icon(Icons.Outlined.CheckCircle, "Goal met", tint = Palette.success)
                            }
                            val context = LocalContext.current
                            val scope = rememberCoroutineScope()
                            val palette = Palette
                            val style = AppStyle
                            val dark = Night
                            var sharing by remember { mutableStateOf(false) }
                            val calendar = lc?.calendar
                            ForgeButton(if (sharing) "Exporting card…" else "Save progress card PNG", {
                                if (!sharing) {
                                    sharing = true
                                    scope.launch {
                                        try {
                                            val easyCount = vm.course.problems.count { it.level == "Easy" && vm.statusOf(it.problemId) == "SOLVED" }
                                            val medCount = vm.course.problems.count { it.level == "Medium" && vm.statusOf(it.problemId) == "SOLVED" }
                                            val hardCount = vm.course.problems.count { it.level == "Hard" && vm.statusOf(it.problemId) == "SOLVED" }
                                            val solvedCount = vm.solvedCount(vm.placements)
                                            val activeDate = if (calendar == null) today else utc
                                            val counts = calendar?.counts ?: activity
                                            val streakDays = streak(activeDate, counts.keys)
                                            shareProgressCard(
                                                context = context, palette = palette, style = style, dark = dark,
                                                displayName = lc?.identity?.realName.orEmpty(),
                                                username = lc?.username,
                                                solved = solvedCount, total = vm.placements.size,
                                                easy = easyCount, medium = medCount, hard = hardCount,
                                                streakDays = streakDays, weeklyDone = week, weeklyGoal = vm.weeklyGoal,
                                                today = activeDate, counts = counts, isLeetCode = calendar != null,
                                            )
                                        } finally { sharing = false }
                                    }
                                }
                            }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
                        }
                    }

                    val rightPane: @Composable (Modifier) -> Unit = { mod ->
                        Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProfileActivity(vm, nav, today, utc, activity)
                        }
                    }

                    if (twoCol) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                            leftPane(Modifier.weight(0.9f))
                            rightPane(Modifier.weight(1.1f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            leftPane(Modifier.fillMaxWidth())
                            rightPane(Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                item {
                    if (twoCol) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) { LearningProgressCard(vm) }
                            Box(Modifier.weight(1f)) { ProfilePracticeHistory(vm, nav) }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LearningProgressCard(vm)
                            ProfilePracticeHistory(vm, nav)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Title("Progress by $breakdown", 17, Modifier.weight(1f))
                        Box(Modifier.width(260.dp)) {
                            Choices(listOf("Phase", "Pattern", "Level"), breakdown) { breakdown = it; showAll = false }
                        }
                    }
                }
                itemsIndexed(sets.take(if (showAll) sets.size else 8)) { i, (name, set, id) ->
                    val count = set.count { vm.statusOf(it.problemId) == "SOLVED" }
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (id != null) Modifier.clickable { nav.navigate("pattern/$id") } else Modifier)
                            .padding(vertical = 3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Meta("$count / ${set.size}")
                        }
                        Spacer(Modifier.height(5.dp))
                        ProgressBar(count, set.size, Swatches[i % Swatches.size])
                    }
                }
                if (sets.size > 8) item {
                    TextButton({ showAll = !showAll }) {
                        Text(if (showAll) "Show less" else "Show all ${sets.size} $breakdown groups")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AccountScreen(vm: AlgoViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as? AlgoForgeApplication
    Column(Modifier.fillMaxSize()) {
        TopLine(nav, "Account Center")
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val twoCol = maxWidth >= 780.dp
            val googleCount = app?.browser?.googleAccounts?.count { it.signedIn } ?: 0
            if (twoCol && app != null) {
                Row(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.weight(0.85f).fillMaxHeight(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
                        item { LeetCodeCard(vm, nav) }
                        item {
                            ForgeCard(Paper) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Title("How Google accounts work here", 16)
                                    Meta("Add multiple Google accounts on the right. Every added Google account stays signed in across restarts so you can pick any of them when signing in to YouTube, ChatGPT, or LeetCode.")
                                    ForgeButton("+ Add Google account", { app.browser.addGoogleAccount() }, Yellow, fullWidth = true)
                                }
                            }
                        }
                    }
                    VerticalDivider(color = Outline.copy(alpha = 0.25f))
                    Box(Modifier.weight(1.15f).fillMaxHeight()) {
                        BrowserAccountCenterPane(app.browser, vm.leetCode)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
                    item { LeetCodeCard(vm, nav) }
                    if (app != null) {
                        item {
                            ForgeCard(Paper) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Title("Google Account Center ($googleCount signed in)", 17)
                                    Meta("Manage multiple Google accounts to sign in and switch seamlessly across LeetCode, ChatGPT, and YouTube.")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ForgeButton("+ Add Google", { app.browser.addGoogleAccount() }, Yellow)
                                        ForgeButton("Open Account Center", { app.browser.openAccountCenter() }, Paper)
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

@Composable
internal fun SettingsScreen(vm: AlgoViewModel, nav: NavHostController) {
    var panel by rememberSaveable { mutableStateOf("") }
    val close = { panel = "" }
    val app = LocalContext.current.applicationContext as? AlgoForgeApplication
    when (panel) {
        "reader" -> ReadingSettings(vm.readingTools, close)
        "code" -> RayCodeSettingsDialog(vm.codeSettings, { vm.updateCodeSettings(it) }, close)
    }
    Column(Modifier.fillMaxSize()) {
        TopLine(nav, "Settings")
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val twoCol = maxWidth >= 920.dp
            val appearanceCard: @Composable (Modifier) -> Unit = { mod ->
                ForgeCard(Paper, mod) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (Night) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null, Modifier.size(18.dp))
                        Title("Appearance", 17)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Classic", listOf(DayColors.cream, DayColors.mint, DayColors.yellow), "Classic"),
                            Triple("Studio", listOf(StudioNightColors.cream, StudioNightColors.success, StudioNightColors.yellow), "Studio"),
                            Triple("Pixel", listOf(PixelDayColors.cream, PixelDayColors.heroBg, PixelDayColors.cta), "Pixel"),
                        ).forEach { (name, swatches, key) ->
                            val selected = vm.appStyle == key
                            val tileBg = if (selected && AppStyle == ForgeStyle.PIXEL) Palette.navIndicator
                            else if (selected && AppStyle == ForgeStyle.CLASSIC) Yellow
                            else if (AppStyle == ForgeStyle.CLASSIC) Cream
                            else Palette.surfaceHigh
                            val shape = RoundedCornerShape(10.dp)
                            Column(
                                Modifier.weight(1f)
                                    .clip(shape)
                                    .background(tileBg)
                                    .border(if (selected) 1.5.dp else 1.dp, if (selected) Outline else Outline.copy(alpha = 0.3f), shape)
                                    .clickable { vm.chooseAppStyle(key) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    swatches.forEach { swatch ->
                                        Box(Modifier.size(13.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(swatch).border(0.6.dp, Outline.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape))
                                    }
                                }
                                Text(name, color = Ink, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Meta("Color mode", Modifier.padding(bottom = 6.dp))
                    Choices(themeChoices, vm.appearance, vm::setTheme)
                    Spacer(Modifier.height(6.dp))
                    TextButton({ vm.replayOnboarding() }) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(15.dp), tint = Ink)
                        Spacer(Modifier.width(6.dp))
                        Text("Replay welcome tour", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
            val browserCard: @Composable (Modifier) -> Unit = { mod ->
                ForgeCard(Paper, mod) {
                    Title("In-app browser & Google Account Center", 17)
                    Spacer(Modifier.height(4.dp))
                    Meta("Unrestricted in-app Chromium browser with multi-Google account management for app sign-ins across restarts.")
                    Spacer(Modifier.height(8.dp))
                    ListLink("Google Account Center", "Add & switch Google accounts for LeetCode, ChatGPT, and YouTube", Icons.Outlined.ManageAccounts, Yellow) {
                        nav.navigate("account")
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Outline.copy(alpha = 0.3f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForgeButton("Browser Homepage", { app?.browser?.openHome() }, Paper)
                        ForgeButton("Account Center", { app?.browser?.openAccountCenter() }, Yellow)
                        ForgeButton("Sign out all", {
                            vm.leetCode.disconnect()
                            app?.browser?.clearAllBrowserData()
                        }, Coral)
                    }
                }
            }
            val studyCard: @Composable (Modifier) -> Unit = { mod ->
                ForgeCard(Paper, mod) {
                    Title("Study, Reading & Code Viewer", 17)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Automatic revisions", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Meta("Schedule recall checks from recorded attempts.")
                        }
                        Switch(vm.learning.automaticReviews, { vm.learning.automatic(it) })
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Outline.copy(alpha = 0.3f))
                    ReadingStepper("Weekly goal (days)", vm.weeklyGoal, 1..7, vm::changeGoal)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Outline.copy(alpha = 0.3f))
                    ListLink("Reading typography", "${vm.readingTools.fontSize} sp · gap ${vm.readingTools.spacing}", Icons.Outlined.TextFields, Mint) { panel = "reader" }
                    ListLink("Code viewer", "${vm.codeSettings.theme.name} · ${vm.codeSettings.fontSizeSp.toInt()} sp", Icons.Outlined.Terminal, Coral) { panel = "code" }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Outline.copy(alpha = 0.3f))
                    ReminderControls(vm)
                }
            }
            val backupCard: @Composable (Modifier) -> Unit = { mod ->
                ForgeCard(Paper, mod) {
                    Title("Backup & Updates", 17)
                    Spacer(Modifier.height(6.dp))
                    Meta("Export or restore practice history, notes, bookmarks, reading highlights, and settings (v1 & v2 JSON).")
                    Spacer(Modifier.height(10.dp))
                    Backup(vm)
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Outline.copy(alpha = 0.3f))
                    UpdatesInline(vm)
                    Meta("AlgoForge Desktop · v${BuildConfig.VERSION_NAME}", Modifier.padding(top = 8.dp))
                }
            }

            LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
                if (twoCol) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                appearanceCard(Modifier.fillMaxWidth())
                                browserCard(Modifier.fillMaxWidth())
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                studyCard(Modifier.fillMaxWidth())
                                backupCard(Modifier.fillMaxWidth())
                            }
                        }
                    }
                } else {
                    item { appearanceCard(Modifier.fillMaxWidth()) }
                    item { browserCard(Modifier.fillMaxWidth()) }
                    item { studyCard(Modifier.fillMaxWidth()) }
                    item { backupCard(Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@Composable
private fun ReminderControls(vm: AlgoViewModel) {
    val context = LocalContext.current
    val r = vm.reminders
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Desktop daily reminder", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                Meta("Optional desktop notification when the app is open.")
            }
            Switch(r.enabled, { enable -> r.set(enable, r.hour, r.minute, context) })
        }
        if (r.enabled) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Time", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                RoundAction(Icons.Outlined.Remove, "Earlier hour") { r.set(true, (r.hour + 23) % 24, r.minute, context) }
                Text(r.formattedTime(), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                RoundAction(Icons.Outlined.Add, "Later hour") { r.set(true, (r.hour + 1) % 24, r.minute, context) }
                TextButton({
                    ReminderScheduler.show(context, "AlgoForge reminder test", "Desktop reminders are working for ${r.formattedTime()}.", "today")
                }) { Text("Test notification", fontSize = 12.5.sp) }
            }
        }
    }
}

@Composable
private fun UpdatesInline(vm: AlgoViewModel) {
    val context = LocalContext.current
    val u = vm.updates
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(18.dp), tint = if (u.available != null) Palette.success else Ink)
        Column(Modifier.weight(1f)) {
            Text(
                if (u.available != null) "GitHub release available · v${u.available!!.version}" else "Current desktop version · v${BuildConfig.VERSION_NAME}",
                color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
            )
            if (u.status.isNotBlank()) Meta(u.status)
        }
        if (u.available != null) {
            ForgeButton("View release", { context.external(u.available!!.pageUrl) }, Yellow)
        }
        ForgeButton(if (u.checking) "Checking…" else "Check updates", { vm.checkForUpdates() }, Paper)
    }
}

@Composable
private fun ProfileActivity(vm: AlgoViewModel, nav: NavHostController, today: LocalDate, utc: LocalDate, activity: Map<LocalDate, Int>) {
    val calendar = vm.leetCode.profile?.calendar
    var showStudy by rememberSaveable(vm.leetCode.profile?.username) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (calendar != null) {
            Box(Modifier.widthIn(max = 320.dp)) {
                Choices(listOf("LeetCode", "Study"), if (showStudy) "Study" else "LeetCode") { showStudy = it == "Study" }
            }
        }
        if (!showStudy && calendar != null) {
            Heatmap(utc, calendar.counts, true)
            if (vm.leetCode.needsLogin) ForgeButton("Sign in to refresh", { nav.navigate("leetcodeSync") })
        } else {
            Heatmap(today, activity, false)
        }
    }
}

@Composable
private fun Heatmap(today: LocalDate, counts: Map<LocalDate, Int>, online: Boolean) {
    val colors = when (AppStyle) {
        ForgeStyle.CLASSIC -> if (Night) listOf(Color(0xFF393942), Color(0xFF20604F), Color(0xFF309573), Color(0xFF5CCFA2), DayColors.mint)
        else listOf(Color(0xFFECEBE6), Mint, Color(0xFF63D19E), Color(0xFF259568), Color(0xFF10563F))
        ForgeStyle.STUDIO -> listOf(
            Palette.track,
            lerp(Palette.track, Palette.success, 0.35f),
            lerp(Palette.track, Palette.success, 0.60f),
            lerp(Palette.track, Palette.success, 0.82f),
            Palette.success,
        )
        ForgeStyle.PIXEL -> listOf(
            Palette.track,
            lerp(Palette.track, Palette.success, 0.38f),
            lerp(Palette.track, Palette.success, 0.62f),
            lerp(Palette.track, Palette.success, 0.84f),
            Palette.success,
        )
    }
    var selected by remember(today) { mutableStateOf(today) }
    val start = today.with(DayOfWeek.MONDAY).minusWeeks(15)
    ForgeCard(Paper) {
        Title(if (online) "LeetCode activity" else "Study activity", 17)
        val visible = counts.filterKeys { it in start..today }
        val totalCount = visible.values.sum()
        val activeDays = visible.size
        val unit = if (online) {
            if (totalCount == 1) "submission" else "submissions"
        } else {
            if (totalCount == 1) "activity" else "activities"
        }
        Meta("$totalCount $unit · $activeDays active ${if (activeDays == 1) "day" else "days"} in 16 weeks")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(16) { week ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { day ->
                        val date = start.plusWeeks(week.toLong()).plusDays(day.toLong())
                        val n = counts[date] ?: 0
                        val cell = Modifier.fillMaxWidth().aspectRatio(1f)
                        val shape = RoundedCornerShape(3.dp)
                        if (date > today) Spacer(cell) else Box(
                            cell.background(colors[n.coerceAtMost(4)], shape)
                                .then(if (date == selected) Modifier.border(1.5.dp, Ink, shape) else Modifier)
                                .semantics { contentDescription = "$date, $n $unit" }
                                .clickable { selected = date },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Meta(selected.format(DateTimeFormatter.ofPattern("MMM d")) + " · " + (counts[selected] ?: 0), Modifier.weight(1f))
            Meta("Less")
            colors.forEach { Spacer(Modifier.size(10.dp).background(it, RoundedCornerShape(2.dp))) }
            Meta("More")
        }
    }
}
