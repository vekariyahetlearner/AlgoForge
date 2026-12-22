package com.algoforge.dsa

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
    var section by rememberSaveable { mutableStateOf("Overview") }
    var breakdown by rememberSaveable { mutableStateOf("Phase") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val sets = progressSets(vm,breakdown)
    LazyColumn(Modifier.fillMaxSize(),contentPadding=FeedPadding,verticalArrangement=FeedGap) {
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("YOUR SPACE")
                    Title("Profile",29)
                }
                RoundAction(Icons.Outlined.Settings,"Settings",Yellow) { nav.navigate("settings") }
            }
        }
        item { Choices(listOf("Overview","Progress"),section) { section=it } }
        if(section=="Overview") {
        item {
            if (lc == null) ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Paper) {
                val titleColor = if (AppStyle == ForgeStyle.PIXEL) Palette.heroInk else Ink
                val subColor = if (AppStyle == ForgeStyle.PIXEL) Palette.heroMuted else Muted
                Text("Connect LeetCode", color = titleColor, fontFamily = DisplayFamily,
                    fontWeight = if (AppStyle == ForgeStyle.CLASSIC) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 21.sp)
                Spacer(Modifier.height(4.dp))
                Text("Bring your public stats, submissions and activity into your profile.",
                    color = subColor, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                ForgeButton("Connect account", { nav.navigate("account") }, fullWidth = true)
            } else ForgeCard(Paper) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LeetCodePhoto(lc, 58)
                    Column(Modifier.weight(1f)) {
                        Title(lc.identity?.realName?.ifBlank { lc.username } ?: lc.username, 21)
                        Meta("@${lc.username} · LeetCode")
                    }
                    RoundAction(Icons.Outlined.Sync, "Manage LeetCode sync", Yellow) { nav.navigate("account") }
                }
                Spacer(Modifier.height(10.dp))
                Meta("${lc.total} solved on LeetCode  ·  Rating ${lc.rating ?: "—"}")
                Meta("Easy ${lc.easy}  ·  Medium ${lc.medium}  ·  Hard ${lc.hard}")
            }
        }
        item { ProfileProgressSummary(vm) }
        item {
            Label("ACTIVITY & GOALS")
            Spacer(Modifier.height(8.dp))
            ProfileActivity(vm,nav,today,utc,activity)
        }
        item {
            val goalTint = if (AppStyle == ForgeStyle.PIXEL) Palette.secondaryBg else Mint
            val goalInk = if (AppStyle == ForgeStyle.PIXEL) Palette.secondaryInk else Ink
            val goalSub = if (AppStyle == ForgeStyle.PIXEL) Palette.secondaryInk.copy(alpha = 0.8f) else Muted
            Row(Modifier.fillMaxWidth().plate(goalTint, if (AppStyle == ForgeStyle.PIXEL) 24 else 16, 3).padding(15.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FlameBadge()
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${dayCount(streak(today, activity.keys))} study streak", color = goalInk, fontWeight = FontWeight.Bold)
                    Text("Weekly goal · $week / ${vm.weeklyGoal} ${if (vm.weeklyGoal == 1) "day" else "days"}",
                        color = goalSub, fontSize = 13.sp)
                }
                if (week >= vm.weeklyGoal) Icon(Icons.Outlined.CheckCircle, "Goal met", tint = Palette.success)
            }
        }
        item {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val palette = Palette
            val style = AppStyle
            val dark = Night
            var sharing by remember { mutableStateOf(false) }
            val calendar = lc?.calendar
            ForgeButton(if (sharing) "Generating card…" else "Share progress card", {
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
                                today = activeDate, counts = counts, isLeetCode = calendar != null
                            )
                        } finally { sharing = false }
                    }
                }
            }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
        }
        } else {
        item { LearningProgressCard(vm) }
        item { ProfilePracticeHistory(vm,nav) }
        item {
            Title("Progress by $breakdown",21,Modifier.padding(bottom=8.dp))
            Choices(listOf("Phase","Pattern","Level"),breakdown) { breakdown=it; showAll=false }
        }
        itemsIndexed(sets.take(if(showAll) sets.size else 4)) { i,(name,set,id) ->
            val count=set.count { vm.statusOf(it.problemId)=="SOLVED" }
            Column(Modifier.fillMaxWidth().then(if(id!=null) Modifier.clickable { nav.navigate("pattern/$id") } else Modifier)
                .padding(vertical=4.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold)
                    Meta("$count / ${set.size}")
                }
                Spacer(Modifier.height(6.dp))
                ProgressBar(count,set.size,Swatches[i%Swatches.size])
            }
        }
        if(sets.size>4) item {
            TextButton({ showAll=!showAll }) { Text(if(showAll) "Show less" else "Show all ${sets.size} $breakdown groups") }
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
                    Meta("App theme", Modifier.padding(bottom = 10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Classic", listOf(DayColors.cream, DayColors.mint, DayColors.yellow), "Classic"),
                            Triple("Studio", listOf(StudioNightColors.cream, StudioNightColors.success, StudioNightColors.yellow), "Studio"),
                            Triple("Pixel", listOf(PixelDayColors.cream, PixelDayColors.heroBg, PixelDayColors.cta), "Pixel")
                        ).forEach { (name, swatches, key) ->
                            val selected = vm.appStyle == key
                            val tileBg = if (selected && AppStyle == ForgeStyle.PIXEL) Palette.navIndicator
                                else if (selected && AppStyle == ForgeStyle.CLASSIC) Yellow
                                else if (AppStyle == ForgeStyle.CLASSIC) Cream
                                else Palette.surfaceHigh
                            val shape = RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 18.dp else 12.dp)
                            Column(Modifier.weight(1f)
                                .clip(shape)
                                .background(tileBg)
                                .then(if (selected && AppStyle != ForgeStyle.PIXEL) Modifier.border(2.dp, if (AppStyle == ForgeStyle.CLASSIC) Outline else Palette.success, shape)
                                    else if (AppStyle == ForgeStyle.STUDIO) Modifier.border(1.dp, Outline, shape)
                                    else if (AppStyle == ForgeStyle.CLASSIC) Modifier.border(1.5.dp, Outline, shape)
                                    else Modifier)
                                .clickable { vm.chooseAppStyle(key) }
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    swatches.forEach { swatch ->
                                        Box(Modifier.size(15.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(swatch).border(0.6.dp, Outline.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape))
                                    }
                                }
                                Text(name, color = if (selected && AppStyle == ForgeStyle.PIXEL) Palette.navActiveInk
                                    else if (selected && AppStyle == ForgeStyle.CLASSIC) DayColors.ink else Ink,
                                    fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                    Meta(when (vm.appStyle) {
                        "Studio" -> "Obsidian workspace, cream type, mint accents and forge-yellow CTA."
                        "Pixel" -> "Borderless Material 3 tonal surfaces and wallpaper colors."
                        else -> "The original neo-brutalist AlgoForge look."
                    }, Modifier.padding(top = 8.dp, bottom = 14.dp))
                    Meta("Color mode",Modifier.padding(bottom=8.dp))
                    Choices(themeChoices,vm.appearance,vm::setTheme)
                    Meta("System follows your phone’s light or dark mode. Pixel uses your wallpaper colors on Android 12 and newer.",Modifier.padding(top=8.dp))
                    Spacer(Modifier.height(10.dp))
                    TextButton({ vm.replayOnboarding() }) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = Ink)
                        Spacer(Modifier.width(6.dp))
                        Text("Replay welcome tour", color = Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item {
                Label("Profile & sync", Modifier.padding(bottom = 8.dp))
                ForgeCard(Paper, Modifier) {
                    ListLink("LeetCode", vm.leetCode.profile?.let { "@${it.username}" } ?: "Connect your account",
                        Icons.Outlined.Sync, Yellow) { nav.navigate("account") }
                }
            }
            item {
                Label("Learning", Modifier.padding(bottom = 8.dp))
                ForgeCard(Paper) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Automatic revisions", color = Ink, fontWeight = FontWeight.SemiBold)
                            Meta("Schedule recall checks from recorded attempts. Manual dates take priority.")
                        }
                        Switch(vm.learning.automaticReviews, { vm.learning.automatic(it) })
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Outline.copy(alpha = 0.5f))
                    ReadingStepper("Weekly goal", vm.weeklyGoal, 1..7, vm::changeGoal)
                    Meta("Study days per week, starting Monday. Log an attempt, finish a chapter or complete a quiz.")
                    HorizontalDivider(Modifier.padding(top = 12.dp), color = Outline.copy(alpha = 0.5f))
                    ListLink("Reading", "Text size and line spacing", Icons.Outlined.TextFields, Mint) { panel = "reader" }
                    HorizontalDivider(color = Outline.copy(alpha = 0.5f))
                    ListLink("Code viewer", "${vm.codeSettings.theme.name} · ${vm.codeSettings.fontSizeSp.toInt()} sp",
                        Icons.Outlined.Terminal, Coral) { panel = "code" }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Outline.copy(alpha = 0.5f))
                    ReminderControls(vm)
                }
            }
            item {
                Label("Updates", Modifier.padding(bottom = 8.dp))
                UpdatesCard(vm)
            }
            item {
                Label("Full backup", Modifier.padding(bottom = 8.dp))
                ForgeCard(Paper) {
                    Meta("Backs up everything: practice records, problem notes, bookmarks, revisions, reading highlights, chapter completions, quiz scores, goals, reminders, code viewer, and theme settings. Still restores older v1 backups.")
                    Spacer(Modifier.height(12.dp))
                    Backup(vm)
                }
                Meta("AlgoForge · v${BuildConfig.VERSION_NAME}", Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable private fun ReminderControls(vm: AlgoViewModel) {
    val context = LocalContext.current
    val r = vm.reminders
    var canPost by remember { mutableStateOf(ReminderScheduler.canPost(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        canPost = ReminderScheduler.canPost(context)
        if (canPost) denied = false
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) r.set(true, r.hour, r.minute, context)
        canPost = ReminderScheduler.canPost(context)
        denied = !canPost
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Daily reminder", color = Ink, fontWeight = FontWeight.SemiBold)
                Meta("Streak-at-risk and due-revision nudge (stays quiet once you study).")
            }
            Switch(r.enabled, { enable ->
                if (!enable) r.set(false, r.hour, r.minute, context)
                else if (ReminderScheduler.hasPermission(context)) r.set(true, r.hour, r.minute, context)
                else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else r.set(true, r.hour, r.minute, context)
            })
        }
        if (!canPost && (r.enabled || denied)) {
            Meta("Android is blocking reminders. Allow notifications for AlgoForge and its Study reminders channel.")
            TextButton({
                context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Notification settings", color = Ink) }
        }
        if (r.enabled && canPost) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Time", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                RoundAction(Icons.Outlined.Remove, "Earlier hour") { r.set(true, (r.hour + 23) % 24, r.minute, context) }
                Text(r.formattedTime(), color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                RoundAction(Icons.Outlined.Add, "Later hour") { r.set(true, (r.hour + 1) % 24, r.minute, context) }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(8 to "8 AM", 13 to "1 PM", 19 to "7 PM", 20 to "8 PM", 21 to "9 PM").forEach { (h, lbl) ->
                    val active = r.hour == h && r.minute == 0
                    Box(Modifier.clip(RoundedCornerShape(100.dp))
                        .background(if (active) SelectionFill else Palette.surfaceHigh)
                        .clickable { r.set(true, h, 0, context) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text(lbl, color = if (active) AccentInk else Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            TextButton({
                ReminderScheduler.show(context, "AlgoForge reminder test", "Notifications are working for ${r.formattedTime()}.", "today")
            }) {
                Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(16.dp), tint = Ink)
                Spacer(Modifier.width(6.dp))
                Text("Send test notification", color = Ink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable private fun UpdatesCard(vm: AlgoViewModel) {
    val context = LocalContext.current
    val u = vm.updates
    ForgeCard(Paper) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.SystemUpdate, null, tint = if (u.available != null) Palette.success else Ink)
            Column(Modifier.weight(1f)) {
                Text(if (u.available != null) "Update available · v${u.available!!.version}" else "Current version · v${BuildConfig.VERSION_NAME}",
                    color = Ink, fontWeight = FontWeight.SemiBold)
                if (u.status.isNotBlank()) Meta(u.status)
            }
        }
        u.available?.let { rel ->
            Spacer(Modifier.height(10.dp))
            val preview = rel.notes.lines().filter { it.isNotBlank() && !it.startsWith("[Download") }.take(4).joinToString("\n")
            if (preview.isNotBlank()) Meta(preview)
            if (rel.sizeBytes > 0) Meta("Download size: ~${rel.sizeBytes / (1024 * 1024)} MB", Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
            if (rel.apkUrl.isNotBlank()) ForgeButton("Download v${rel.version} APK", { context.external(rel.apkUrl) }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
            TextButton({ context.external(rel.pageUrl) }) {
                Text("View release notes & SHA-256 on GitHub", color = Ink, fontSize = 12.sp)
            }
        } ?: Spacer(Modifier.height(12.dp))
        ForgeButton(if (u.checking) "Checking…" else "Check for updates", {
            vm.checkForUpdates()
        }, Paper, Modifier.fillMaxWidth(), fullWidth = true)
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
    // Use Palette.track for empty cells so Studio/Pixel grids are always clearly visible against Paper!
    val colors = when (AppStyle) {
        ForgeStyle.CLASSIC -> if (Night) listOf(Color(0xFF393942), Color(0xFF20604F), Color(0xFF309573), Color(0xFF5CCFA2), DayColors.mint)
            else listOf(Color(0xFFECEBE6), Mint, Color(0xFF63D19E), Color(0xFF259568), Color(0xFF10563F))
        ForgeStyle.STUDIO -> listOf(Palette.track,
            lerp(Palette.track, Palette.success, 0.35f),
            lerp(Palette.track, Palette.success, 0.60f),
            lerp(Palette.track, Palette.success, 0.82f),
            Palette.success)
        ForgeStyle.PIXEL -> listOf(Palette.track,
            lerp(Palette.track, Palette.success, 0.38f),
            lerp(Palette.track, Palette.success, 0.62f),
            lerp(Palette.track, Palette.success, 0.84f),
            Palette.success)
    }
    var selected by remember(today) { mutableStateOf(today) }
    val start = today.with(DayOfWeek.MONDAY).minusWeeks(15)
    ForgeCard(Paper) {
        Title(if (online) "LeetCode activity" else "Study activity", 20)
        val visible = counts.filterKeys { it in start..today }
        val totalCount = visible.values.sum()
        val activeDays = visible.size
        val unit = if (online) {
            if (totalCount == 1) "submission" else "submissions"
        } else {
            if (totalCount == 1) "activity" else "activities"
        }
        val dayWord = if (activeDays == 1) "day" else "days"
        Meta("$totalCount $unit · $activeDays active $dayWord in 16 weeks")
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(16) { week ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(7) { day ->
                        val date = start.plusWeeks(week.toLong()).plusDays(day.toLong())
                        val n = counts[date] ?: 0
                        val cell = Modifier.fillMaxWidth().aspectRatio(1f)
                        val shape = RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 4.dp else 3.dp)
                        if (date > today) Spacer(cell) else Box(
                            cell.background(colors[n.coerceAtMost(4)], shape)
                                .then(if (date == selected) Modifier.border(2.dp, if (AppStyle == ForgeStyle.PIXEL) Palette.cta else Ink, shape) else Modifier)
                                .semantics { contentDescription = "$date, $n ${if (n == 1) "activity" else "activities"}" }
                                .clickable { selected = date }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Meta(selected.format(DateTimeFormatter.ofPattern("MMM d")) + " · " + (counts[selected] ?: 0), Modifier.weight(1f))
            Meta("Less")
            colors.forEach { Spacer(Modifier.size(11.dp).background(it, RoundedCornerShape(2.dp))) }
            Meta("More")
        }
        Meta(if (online) "All submissions, grouped by UTC day." else "Counts attempts, completed chapters and quizzes.", Modifier.padding(top = 6.dp))
    }
}
