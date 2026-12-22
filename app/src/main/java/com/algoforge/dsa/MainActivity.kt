package com.algoforge.dsa

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    private val pendingShortcut = mutableStateOf<String?>(null)

    override fun onResume() {
        super.onResume()
        (application as AlgoForgeApplication).leetCode.onForeground()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("shortcut")?.let { pendingShortcut.value = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pendingShortcut", pendingShortcut.value)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingShortcut.value = if (savedInstanceState == null) intent?.getStringExtra("shortcut")
            else savedInstanceState.getString("pendingShortcut")
        enableEdgeToEdge()
        setContent {
            val vm: AlgoViewModel = viewModel()
            ForgeTheme(vm.appearance, vm.appStyle) {
                AlgoApp(vm, pendingShortcut.value) { pendingShortcut.value = null }
            }
        }
    }
}

@Composable internal fun ForgeCard(color: Color = Cream, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    when (AppStyle) {
        ForgeStyle.CLASSIC -> Box(modifier.padding(bottom = 8.dp, end = 6.dp)) {
            Box(Modifier.matchParentSize().offset(5.dp, 6.dp).clip(RoundedCornerShape(22.dp)).background(Shadow))
            Column(Modifier.fillMaxWidth().border(2.5.dp, Outline, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(color).padding(16.dp), content = content)
        }
        ForgeStyle.STUDIO -> Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color)
                .border(1.dp, Outline, RoundedCornerShape(14.dp)).padding(18.dp),
            content = content
        )
        // Pixel: authentic Material 3 tonal surface with zero wireframe border.
        ForgeStyle.PIXEL -> Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color).padding(18.dp),
            content = content
        )
    }
}

@Composable internal fun ForgeButton(label: String, onClick: () -> Unit, color: Color = Yellow, modifier: Modifier = Modifier, fullWidth: Boolean = false) {
    when (AppStyle) {
        ForgeStyle.CLASSIC -> Box(modifier.padding(bottom = 4.dp, end = 3.dp)) {
            Box(Modifier.matchParentSize().offset(3.dp, 4.dp).clip(RoundedCornerShape(13.dp)).background(Shadow))
            Box((if (fullWidth) Modifier.fillMaxWidth() else Modifier).border(2.dp, Outline, RoundedCornerShape(13.dp)).clip(RoundedCornerShape(13.dp)).background(if (color == Yellow) DayColors.yellow else color).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) { Text(label, color = if (color == Yellow) DayColors.ink else Ink, fontWeight = FontWeight.Black, fontSize = 14.sp) }
        }
        ForgeStyle.STUDIO -> {
            val primary = color == Yellow
            val bg = if (primary) Palette.cta else color
            val fg = if (primary) Palette.ctaInk else if (color == DayColors.yellow) DayColors.ink else Ink
            Box(modifier.then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(RoundedCornerShape(11.dp)).background(bg)
                .then(if (!primary) Modifier.border(1.dp, Outline, RoundedCornerShape(11.dp)) else Modifier)
                .clickable(onClick = onClick).heightIn(min = 50.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center) {
                Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        ForgeStyle.PIXEL -> {
            val primary = color == Yellow
            val bg = if (primary) Palette.cta else Palette.surfaceHigh
            val fg = if (primary) Palette.ctaInk else Ink
            Box(modifier.then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(RoundedCornerShape(26.dp)).background(bg).clickable(onClick = onClick)
                .heightIn(min = 50.dp).padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center) {
                Text(label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable internal fun Chip(label: String, color: Color = Paper) {
    val modifier = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.border(1.5.dp, Outline, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)).background(color)
        ForgeStyle.STUDIO -> Modifier.clip(RoundedCornerShape(6.dp)).background(color)
        ForgeStyle.PIXEL -> Modifier.clip(RoundedCornerShape(100.dp)).background(color)
    }
    val textColor = when {
        AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.heroInk
        AppStyle == ForgeStyle.PIXEL && color == Mint -> Palette.secondaryInk
        AppStyle == ForgeStyle.PIXEL && color == Lavender -> Palette.tertiaryInk
        AppStyle == ForgeStyle.STUDIO && color == Yellow -> Color(0xFF141418)
        AppStyle == ForgeStyle.STUDIO && color == Mint -> if (Night) Palette.success else Color(0xFF116345)
        else -> Ink
    }
    Box(modifier.padding(horizontal = 9.dp, vertical = 4.dp)) {
        Text(label, color = textColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun ForgeFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val border = if (AppStyle == ForgeStyle.PIXEL) null else BorderStroke(if (AppStyle == ForgeStyle.CLASSIC) 1.5.dp else 1.dp, Outline)
    val radius = if (AppStyle == ForgeStyle.PIXEL) 20.dp else 11.dp
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontWeight = FontWeight.Bold) },
        border = border, shape = RoundedCornerShape(radius),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (AppStyle == ForgeStyle.PIXEL) Palette.surfaceHigh else Paper,
            selectedContainerColor = SelectionFill, labelColor = Ink, selectedLabelColor = AccentInk
        ))
}

@Composable internal fun ProgressBar(solved: Int, total: Int, color: Color = Mint) {
    val fraction = if (total == 0) 0f else (solved.toFloat() / total).coerceIn(0f, 1f)
    val fill = when (AppStyle) {
        ForgeStyle.CLASSIC -> when (color) {
            Mint -> DayColors.mint; Lavender -> DayColors.lavender; Yellow -> DayColors.yellow
            Coral -> DayColors.coral; Pink -> DayColors.pink; else -> color
        }
        ForgeStyle.STUDIO -> if (color == Mint) Palette.success else color
        ForgeStyle.PIXEL -> if (color == Mint) Palette.cta else color
    }
    val height = when (AppStyle) { ForgeStyle.CLASSIC -> 15.dp; ForgeStyle.STUDIO -> 6.dp; ForgeStyle.PIXEL -> 10.dp }
    val track = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.fillMaxWidth().height(height).border(2.dp, Outline, RoundedCornerShape(9.dp)).clip(RoundedCornerShape(9.dp)).background(Paper)
        ForgeStyle.STUDIO -> Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(3.dp)).background(Palette.track)
        ForgeStyle.PIXEL -> Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(5.dp)).background(Palette.track)
    }
    Box(track) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(9.dp)).background(fill))
    }
}

@Composable private fun ModuleScreen(vm: AlgoViewModel, nav: NavHostController, id: String) {
    val module = vm.modules.firstOrNull { it.id == id } ?: return
    val statusLabel = module.status.lowercase().replaceFirstChar { it.uppercase() }
    val chipColor = if (module.status == "REVIEWED" || module.status == "VERIFIED") Mint else Coral
    Page(module.title, "Interview Readiness • $statusLabel learning module", { nav.popBackStack() }) { ForgeCard(Cream) { Chip(module.status, chipColor); Spacer(Modifier.height(12.dp)); MarkdownBody(module.body) } }
}

@Composable private fun ChallengeScreen(vm: AlgoViewModel, nav: NavHostController) {
    Page("Pattern challenge", "Train pattern recognition before seeing a solution.", { nav.popBackStack() }) {
        if (vm.questions.isEmpty()) {
            PendingCard("Questions are being verified", "The roadmap is ready. Pattern questions will appear here as their summaries, answers and explanations are reviewed.")

        }
        else {
            var phaseFilter by rememberSaveable { mutableStateOf("") }
            var patternFilter by rememberSaveable { mutableStateOf("") }
            var difficultyFilter by rememberSaveable { mutableStateOf("") }
            val phaseOptions = vm.questions.mapNotNull { q -> vm.placements.firstOrNull { it.problemId == q.problemId }?.phaseId }.distinct()
            val patternOptions = vm.questions.map { it.primaryPatternId }.distinct()
            val difficultyOptions = vm.questions.mapNotNull { q -> vm.placements.firstOrNull { it.problemId == q.problemId }?.takeIf { it.identityStatus == "VERIFIED" && it.difficulty.isNotBlank() }?.difficulty }.distinct()
            Text("Filter questions", fontSize = 16.sp, fontWeight = FontWeight.Black)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ForgeFilterChip("All phases", phaseFilter.isBlank()) { phaseFilter = "" }
                phaseOptions.forEach { id -> ForgeFilterChip(vm.phases.firstOrNull { it.id == id }?.let { "Phase ${it.number}" } ?: id, phaseFilter == id) { phaseFilter = id } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ForgeFilterChip("All patterns", patternFilter.isBlank()) { patternFilter = "" }
                patternOptions.forEach { id -> ForgeFilterChip(vm.patterns.firstOrNull { it.id == id }?.name ?: id, patternFilter == id) { patternFilter = id } }
            }
            if (difficultyOptions.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ForgeFilterChip("All levels", difficultyFilter.isBlank()) { difficultyFilter = "" }
                difficultyOptions.forEach { value -> ForgeFilterChip(value, difficultyFilter == value) { difficultyFilter = value } }
            }
            val eligible = vm.questions.filter { q ->
                val p = vm.placements.firstOrNull { it.problemId == q.problemId }
                (phaseFilter.isBlank() || p?.phaseId == phaseFilter) && (patternFilter.isBlank() || q.primaryPatternId == patternFilter || patternFilter in q.acceptedPatternIds.split(',')) && (difficultyFilter.isBlank() || p?.difficulty == difficultyFilter)
            }
            var currentId by rememberSaveable { mutableStateOf("") }
            var selectedId by rememberSaveable { mutableStateOf("") }
            var submitted by rememberSaveable { mutableStateOf(false) }
            var startedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
            fun nextQuestion() {
                val attempted = vm.challengeAttempts.map { it.questionId }.toSet()
                val unseen = eligible.filter { it.id !in attempted && it.id != currentId }
                val choices = if (unseen.isNotEmpty()) unseen else eligible.filter { it.id != currentId }.ifEmpty { eligible }
                currentId = choices.randomOrNull()?.id.orEmpty()
                selectedId = ""
                submitted = false
                startedAt = SystemClock.elapsedRealtime()
            }
            LaunchedEffect(eligible) { if (currentId.isBlank() || eligible.none { it.id == currentId }) nextQuestion() }
            if (eligible.isEmpty()) PendingCard("No questions match", "Try another verified phase, pattern or difficulty filter.")
            val question = eligible.firstOrNull { it.id == currentId }
            if (question != null) {
                val problem = vm.placements.firstOrNull { it.problemId == question.problemId }
                val accepted = (question.acceptedPatternIds.split(',') + question.primaryPatternId).filter { it.isNotBlank() }.toSet()
                val optionIds = remember(question.id, vm.patterns) {
                    val phaseId = problem?.phaseId
                    val distractors = vm.patterns.filter { it.phaseId == phaseId && it.id !in accepted }.shuffled().take((4 - accepted.size).coerceAtLeast(0)).map { it.id }
                    (accepted + distractors).shuffled()
                }
                ForgeCard(Cream) {
                    Chip("QUESTION", Yellow); Spacer(Modifier.height(10.dp))
                    Text(problem?.title ?: "Pattern question", fontSize = 23.sp, fontWeight = FontWeight.Black)
                    Text(question.summary, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 10.dp))
                }
                Text("Which pattern fits best?", fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp, bottom = 10.dp))
                optionIds.forEach { id ->
                    val pattern = vm.patterns.firstOrNull { it.id == id }
                    if (pattern != null) ForgeCard(if (selectedId == id) Yellow else Paper, Modifier.clickable(enabled = !submitted) { selectedId = id }) { Text(pattern.name, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(6.dp))
                }
                if (!submitted) ForgeButton("Submit answer", {
                    if (selectedId.isNotBlank()) {
                        vm.recordChallenge(question.id, selectedId, selectedId in accepted, SystemClock.elapsedRealtime() - startedAt)
                        submitted = true
                    }
                }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
                else {
                    ForgeCard(if (selectedId in accepted) Mint else Coral) {
                        Text(if (selectedId in accepted) "Correct pattern" else "Keep practising", fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("Recommended: ${vm.patterns.firstOrNull { it.id == question.primaryPatternId }?.name.orEmpty()}", fontWeight = FontWeight.Bold)
                        Text(question.explanation, modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    ForgeButton("Learn the pattern", { nav.navigate("pattern/${question.primaryPatternId}") }, Paper)
                    if (problem != null) ForgeButton("Open problem", { nav.navigate("problem/${problem.id}") }, Paper)
                    ForgeButton("Next question →", { nextQuestion() }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
                }
            }
        }
    }
}

@Composable internal fun PendingCard(title: String, detail: String) { ForgeCard(Cream) { Text(title, fontSize = 22.sp, fontWeight = FontWeight.Black); Spacer(Modifier.height(8.dp)); Text(detail, fontSize = 15.sp, lineHeight = 21.sp) } }

@Composable internal fun MarkdownBody(raw: String) {
    if (raw.isBlank()) { Text("Content pending."); return }
    var code = false
    raw.lineSequence().take(1500).forEach { line ->
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> { code = !code; Spacer(Modifier.height(4.dp)) }
            code -> Text(line, color = Ink, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.fillMaxWidth().background(Paper).padding(horizontal = 7.dp))
            trimmed.startsWith("#") -> Text(trimmed.trimStart('#', ' '), color = Ink, fontSize = if (trimmed.startsWith("##")) 19.sp else 22.sp, lineHeight = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp, bottom = 5.dp))
            trimmed.startsWith("- ") -> Text("• " + trimmed.removePrefix("- ").replace("**", "").replace("`", ""), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 2.dp))
            trimmed.startsWith("|") -> Text(trimmed, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)
            trimmed.isBlank() || trimmed == "---" -> Spacer(Modifier.height(6.dp))
            else -> Text(trimmed.replace("**", "").replace("`", ""), fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

internal val Display = FontFamily(Font(R.font.jakarta_extra, FontWeight.ExtraBold))
internal val Gutter = 18.dp
internal val FeedPadding = PaddingValues(start = Gutter, end = Gutter, top = 12.dp, bottom = 24.dp)
internal val FeedGap = Arrangement.spacedBy(13.dp)

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("today", "Today", Icons.Outlined.Home),
    Tab("roadmap", "Learn", Icons.Outlined.Map),
    Tab("problems", "Problems", Icons.Outlined.Code),
    Tab("review", "Review", Icons.Outlined.Bookmarks),
    Tab("profile", "Profile", Icons.Outlined.PersonOutline),
)

@Composable private fun AlgoApp(
    vm: AlgoViewModel = viewModel(),
    shortcut: String? = null,
    onShortcutHandled: () -> Unit = {}
) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var onboardingTarget by rememberSaveable { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Cream).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val playerBounds = DpSize(maxWidth, maxHeight)
        if (vm.loadError != null) {
            Text("Could not load the course. ${vm.loadError}", Modifier.padding(24.dp))
        } else if (!vm.imported || vm.phases.isEmpty() || vm.placements.isEmpty()) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Ink)
        } else if (!vm.onboarded) {
            Box(Modifier.widthIn(max = 740.dp).fillMaxSize()) {
                OnboardingScreen(vm) { onboardingTarget = it }
            }
        } else Column(Modifier.widthIn(max = 740.dp).fillMaxSize()) {
            NavHost(navController = nav, startDestination = "today", modifier = Modifier.weight(1f)) {
                composable("today") { Today(vm, nav) }
                composable("flashcards") { FlashcardsScreen(vm, nav) }
                composable("savedReading") { SavedReadingScreen(vm, nav) }
                composable("topicReview/{name}") { entry ->
                    TopicReviewScreen(vm, nav, vm.course.topics.first { it.name == entry.arguments!!.getString("name") })
                }
                composable("roadmap") { Roadmap(vm, nav) }
                composable("problems") { Browse(vm, nav) }
                composable("review") { Browse(vm, nav, review = true) }
                composable("pending") { RevisionQueueScreen(vm, nav) }
                composable("session") { LearningSessionScreen(vm,nav) }
                composable("leetcodeSync") { FullSyncScreen(vm.leetCode, nav) }
                composable("profile") { ProfileScreen(vm,nav) }
                composable("settings") { SettingsScreen(vm,nav) }
                composable("account") { AccountScreen(vm,nav) }
                composable("progress") { ProfileScreen(vm,nav) }
                composable("animations") { AnimationLibrary(vm.course, nav) }
                composable("animation/{id}/{block}") {
                    Reader(vm, nav, playerBounds, vm.course.readings.getValue(it.arguments!!.getString("id")!!),
                        it.arguments!!.getString("block")!!.toInt())
                }
                composable("search") { CourseSearch(vm, nav) }
                composable("challenge") { ChallengeScreen(vm, nav) }
                composable("topic/{index}") { TopicScreen(vm, nav, vm.course.topics[it.arguments!!.getString("index")!!.toInt()]) }
                composable("pattern/{id}") { Guide(vm, nav, it.arguments!!.getString("id")!!) }
                composable("module/{id}") { ModuleScreen(vm, nav, it.arguments!!.getString("id")!!) }
                composable("article/{id}") { Reader(vm, nav, playerBounds, vm.course.readings.getValue(it.arguments!!.getString("id")!!)) }
                composable("problem/{id}?review={review}&resume={resume}", arguments = listOf(
                    androidx.navigation.navArgument("resume") { defaultValue = "false" },
                    androidx.navigation.navArgument("review") { defaultValue = "false" }
                )) { ProblemDetailScreen(vm, nav, vm.course.exercises.getValue(it.arguments!!.getString("id")!!),
                    it.arguments!!.getString("review") == "true", it.arguments!!.getString("resume") == "true") }
            }
            // First-run actions and cold shortcuts must wait for NavHost to install its graph.
            LaunchedEffect(shortcut, onboardingTarget) {
                val target = shortcut ?: onboardingTarget ?: return@LaunchedEffect
                when (target) {
                    "daily" -> {
                        val daily = vm.currentPicks().firstOrNull()?.problem
                            ?: vm.course.problems[dailyIndex(java.time.LocalDate.now(), vm.course.problems.size)]
                        nav.navigate("problem/${daily.id}") { launchSingleTop = true }
                    }
                    "session" -> vm.startLearningSession { nav.navigate("session") { launchSingleTop = true } }
                    "flashcards", "pending", "roadmap" -> nav.navigate(target) { launchSingleTop = true }
                    "continue" -> nav.continueStudy(vm)
                    "today" -> nav.popBackStack("today", inclusive = false)
                }
                onboardingTarget = null
                if (shortcut != null) onShortcutHandled()
            }
            if (tabs.any { route == it.route }) BottomBar(nav, route)
        }
        if (vm.imported) LearningFeedbackDialog(vm,nav)
    }
}

@Composable private fun BottomBar(nav: NavHostController, route: String?) {
    val large = LocalDensity.current.fontScale * 270 > LocalConfiguration.current.screenWidthDp - 44
    fun open(item: Tab) {
        if(item.route!=route) nav.navigate(item.route) {
            popUpTo("today") { saveState=true }
            launchSingleTop=true
            restoreState=true
        }
    }
    if (AppStyle == ForgeStyle.STUDIO) {
        Column(Modifier.fillMaxWidth().background(Palette.navBg)) {
            HorizontalDivider(color = Outline)
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { item ->
                    val active = item.route == route
                    val tint = if (active) Palette.navActiveInk else Muted
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { open(item) }
                        .heightIn(min = 56.dp).semantics { selected = active },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Box(Modifier.width(22.dp).height(2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) Palette.navIndicator else Color.Transparent))
                        Spacer(Modifier.height(6.dp))
                        Icon(item.icon, item.label, Modifier.size(21.dp), tint = tint)
                        if (!large) Text(item.label, color = tint,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
        return
    }
    if (AppStyle == ForgeStyle.PIXEL) {
        // Authentic Material 3 NavigationBar: tonal surface container, zero divider, generous pill indicator.
        Row(Modifier.fillMaxWidth().background(Palette.navBg).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { item ->
                val active = item.route == route
                Column(Modifier.weight(1f).heightIn(min = 60.dp).clickable { open(item) }
                    .semantics { selected = active },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(width = 62.dp, height = 32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) Palette.navIndicator else Color.Transparent),
                        contentAlignment = Alignment.Center) {
                        Icon(item.icon, item.label, Modifier.size(21.dp),
                            tint = if (active) Palette.navActiveInk else Muted)
                    }
                    if (!large) Text(item.label, color = if (active) Ink else Muted,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        return
    }
    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth()
        .plate(Paper, 25, 4).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        tabs.forEach { item ->
            val active = item.route == route
            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                .then(if (active) Modifier.plate(SelectionFill, 18) else Modifier)
                .semantics { selected = active }
                .clickable { open(item) }.heightIn(min = 54.dp).padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(item.icon, if (large) item.label else null, Modifier.size(23.dp),tint=if (active) AccentInk else Ink)
                if (!large) Text(item.label, color=if (active) AccentInk else Ink, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 1)
            }
        }
    }
}

@Composable internal fun Modifier.plate(color: Color, radius: Int = 14, shadow: Int = 0): Modifier {
    val shade = Shadow
    val style = AppStyle
    val actualRadius = when (style) {
        ForgeStyle.CLASSIC -> radius
        ForgeStyle.STUDIO -> radius.coerceAtMost(14)
        ForgeStyle.PIXEL -> radius.coerceAtLeast(16)
    }
    val actualShadow = if (style == ForgeStyle.CLASSIC) shadow else 0
    val shape = RoundedCornerShape(actualRadius.dp)
    return this.padding(end = actualShadow.dp, bottom = actualShadow.dp).then(
        if (actualShadow == 0) Modifier else Modifier.drawBehind {
            drawRoundRect(shade, androidx.compose.ui.geometry.Offset(actualShadow.dp.toPx(), actualShadow.dp.toPx()),
                size, androidx.compose.ui.geometry.CornerRadius(actualRadius.dp.toPx()))
        }
    ).clip(shape).background(color).then(when (style) {
        ForgeStyle.CLASSIC -> Modifier.border(2.dp, Outline, shape)
        ForgeStyle.STUDIO -> Modifier.border(1.dp, Outline, shape)
        // Pixel: NO wireframe outlines — tonal surface layering only.
        ForgeStyle.PIXEL -> Modifier
    })
}

@Composable internal fun Title(value: String, size: Int = 29, modifier: Modifier = Modifier) {
    val actualSize = if (AppStyle == ForgeStyle.STUDIO) size.coerceAtMost(38) else size
    Text(value, modifier, color = Ink, fontFamily = DisplayFamily,
        fontWeight = when (AppStyle) {
            ForgeStyle.CLASSIC -> FontWeight.ExtraBold
            ForgeStyle.STUDIO -> FontWeight.Bold
            ForgeStyle.PIXEL -> FontWeight.SemiBold
        },
        fontSize = actualSize.sp, lineHeight = (actualSize + 5).sp,
        letterSpacing = when (AppStyle) {
            ForgeStyle.CLASSIC -> (-0.55).sp
            ForgeStyle.STUDIO -> if (actualSize >= 32) (-1.3).sp else (-0.45).sp
            ForgeStyle.PIXEL -> (-0.2).sp
        })
}

@Composable internal fun Label(value: String, modifier: Modifier = Modifier) {
    Text(if (AppStyle == ForgeStyle.PIXEL) value else value.uppercase(), modifier,
        color = if (AppStyle == ForgeStyle.STUDIO) Muted else Ink,
        fontSize = if (AppStyle == ForgeStyle.PIXEL) 12.sp else 10.sp, lineHeight = 15.sp,
        letterSpacing = if (AppStyle == ForgeStyle.PIXEL) 0.1.sp else 1.2.sp,
        fontWeight = if (AppStyle == ForgeStyle.PIXEL) FontWeight.Medium else FontWeight.Bold)
}

@Composable internal fun Meta(value: String, modifier: Modifier = Modifier) {
    Text(value, modifier, color = Muted, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
}

@Composable internal fun RoundAction(icon: ImageVector, label: String, color: Color = Paper, click: () -> Unit) {
    val bg = when {
        AppStyle == ForgeStyle.CLASSIC && color == Yellow -> DayColors.yellow
        AppStyle == ForgeStyle.PIXEL && color == Paper -> Palette.surfaceHigh
        AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.navIndicator
        AppStyle == ForgeStyle.STUDIO && color == Paper -> Palette.surfaceHigh
        else -> color
    }
    val tint = when {
        color == Yellow -> AccentInk
        else -> Ink
    }
    IconButton(click, Modifier.size(48.dp)) {
        Box(Modifier.size(40.dp).then(
            if (AppStyle == ForgeStyle.CLASSIC) Modifier.plate(bg, 20)
            else if (AppStyle == ForgeStyle.STUDIO) Modifier.clip(RoundedCornerShape(20.dp)).background(bg).border(1.dp, Outline, RoundedCornerShape(20.dp))
            else Modifier.clip(RoundedCornerShape(20.dp)).background(bg)
        ), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(20.dp), tint = tint)
        }
    }
}

@Composable internal fun TopLine(nav: NavHostController, label: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RoundAction(Icons.Outlined.ArrowBack, "Back") { nav.popBackStack() }
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 14.sp,
            lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable internal fun Page(title: String, subtitle: String?, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(FeedPadding)) {
        RoundAction(Icons.Outlined.ArrowBack, "Back", click = back)
        Title(title)
        subtitle?.let { Meta(it, Modifier.padding(vertical = 10.dp)) }
        content()
    }
}

@Composable internal fun Choices(options: List<String>, current: String, select: (String) -> Unit) {
    val scroll = LocalDensity.current.fontScale > 1.25f ||
        LocalConfiguration.current.screenWidthDp < 350
    val railColor = when (AppStyle) {
        ForgeStyle.CLASSIC -> Paper
        ForgeStyle.STUDIO -> Palette.surfaceHigh
        ForgeStyle.PIXEL -> Palette.surfaceHigh
    }
    val railMod = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.fillMaxWidth().plate(railColor, 16).padding(4.dp)
        ForgeStyle.STUDIO -> Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(railColor).border(1.dp, Outline, RoundedCornerShape(10.dp)).padding(3.dp)
        ForgeStyle.PIXEL -> Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(railColor).padding(4.dp)
    }
    Row(railMod.then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        verticalAlignment = Alignment.CenterVertically) {
        options.forEach { option ->
            val active = option == current
            val thumb = when {
                !active -> Modifier
                AppStyle == ForgeStyle.CLASSIC -> Modifier.plate(SelectionFill, 12)
                AppStyle == ForgeStyle.STUDIO -> Modifier.clip(RoundedCornerShape(8.dp)).background(if (Night) Color(0xFF2E2E3B) else Paper)
                else -> Modifier.clip(RoundedCornerShape(22.dp)).background(Palette.cta)
            }
            val fg = when {
                !active -> Muted
                AppStyle == ForgeStyle.CLASSIC -> AccentInk
                AppStyle == ForgeStyle.STUDIO -> Ink
                else -> Palette.ctaInk
            }
            Box((if (scroll) Modifier.padding(horizontal = 4.dp) else Modifier.weight(1f)).then(thumb)
                .semantics { selected = active }.clickable { select(option) }.heightIn(min = 42.dp).padding(if (scroll) 9.dp else 4.dp),
                contentAlignment = Alignment.Center) {
                Text(option, color = fg, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable internal fun ListLink(title: String, subtitle: String?, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
        .padding(vertical = 10.dp, horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val iconShape = if (AppStyle == ForgeStyle.PIXEL) RoundedCornerShape(14.dp) else RoundedCornerShape(11.dp)
        val iconBg = if (AppStyle == ForgeStyle.CLASSIC) color else color.copy(alpha = if (Night) 0.9f else 0.95f)
        val iconTint = when {
            AppStyle == ForgeStyle.PIXEL && color == Mint -> Palette.secondaryInk
            AppStyle == ForgeStyle.PIXEL && color == Lavender -> Palette.tertiaryInk
            AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.heroInk
            AppStyle == ForgeStyle.STUDIO && color == Mint -> if (Night) Palette.success else Color(0xFF116345)
            AppStyle == ForgeStyle.STUDIO && color == Yellow -> Color(0xFF141418)
            else -> Ink
        }
        Box(Modifier.size(40.dp).then(
            if (AppStyle == ForgeStyle.CLASSIC) Modifier.plate(iconBg, 12)
            else Modifier.clip(iconShape).background(iconBg)
        ), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = iconTint)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
            if (!subtitle.isNullOrEmpty()) Meta(subtitle)
        }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp), tint = Muted)
    }
}
