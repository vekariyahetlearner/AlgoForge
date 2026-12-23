package com.algoforge.dsa

import android.os.SystemClock
import android.widget.DesktopToastHost
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.DesktopConfiguration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import org.jetbrains.skia.Image as SkiaImage

internal val Display = DesktopDisplayFont
internal val Gutter = 20.dp
internal val FeedPadding = PaddingValues(start = Gutter, end = Gutter, top = 16.dp, bottom = 24.dp)
internal val FeedGap = Arrangement.spacedBy(12.dp)

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("today", "Today", Icons.Outlined.Home),
    Tab("roadmap", "Learn", Icons.Outlined.Map),
    Tab("problems", "Problems", Icons.Outlined.Code),
    Tab("review", "Review", Icons.Outlined.Bookmarks),
    Tab("profile", "Profile", Icons.Outlined.PersonOutline),
)

private fun loadWindowIcon(): BitmapPainter? = runCatching {
    val bytes = Thread.currentThread().contextClassLoader
        .getResourceAsStream("brand/algoforge.png")
        ?.use { it.readBytes() }
        ?: return@runCatching null
    BitmapPainter(SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()

fun main() {
    val app = AlgoForgeApplication()
    val vm = AlgoViewModel(app)
    app.leetCode.onForeground()
    Runtime.getRuntime().addShutdownHook(Thread {
        app.browser.shutdown()
        app.database.close()
    })
    application {
        val windowState = rememberWindowState(
            size = DpSize(1280.dp, 820.dp),
            position = WindowPosition.Aligned(Alignment.Center),
        )
        val icon = remember { loadWindowIcon() }
        var navRef by remember { mutableStateOf<NavHostController?>(null) }
        Window(
            onCloseRequest = {
                app.browser.shutdown()
                exitApplication()
            },
            title = "AlgoForge",
            state = windowState,
            icon = icon,
            onPreviewKeyEvent = { event ->
                val nav = navRef ?: return@Window false
                if (event.type != KeyEventType.KeyDown) return@Window false
                val mod = event.isCtrlPressed || event.isMetaPressed
                when {
                    mod && event.key == Key.B -> {
                        app.browser.toggle()
                        true
                    }
                    mod && (event.key == Key.K || event.key == Key.F) -> {
                        nav.navigate("search") { launchSingleTop = true }
                        true
                    }
                    mod && event.key == Key.One -> { nav.switchTab("today"); true }
                    mod && event.key == Key.Two -> { nav.switchTab("roadmap"); true }
                    mod && event.key == Key.Three -> { nav.switchTab("problems"); true }
                    mod && event.key == Key.Four -> { nav.switchTab("review"); true }
                    mod && event.key == Key.Five -> { nav.switchTab("profile"); true }
                    event.isAltPressed && event.key == Key.DirectionLeft -> {
                        nav.popBackStack()
                    }
                    else -> false
                }
            },
        ) {
            window.minimumSize = java.awt.Dimension(860, 600)
            LaunchedEffect(app.browser.isOpen) {
                if (app.browser.isOpen && windowState.size.width < 1200.dp) {
                    windowState.size = DpSize(1360.dp, windowState.size.height.coerceAtLeast(820.dp))
                }
            }
            AlgoDesktopRoot(app, vm) { navRef = it }
        }
    }
}

private fun NavHostController.goHome() {
    if (currentDestination?.route == "today") return
    if (!popBackStack("today", inclusive = false)) {
        navigate("today") {
            popUpTo("today") { inclusive = true }
            launchSingleTop = true
        }
    }
}

internal fun NavHostController.switchTab(route: String) {
    if (route == "today") {
        goHome()
        return
    }
    if (currentDestination?.route == route) return
    if (!popBackStack(route, inclusive = false)) {
        navigate(route) {
            popUpTo("today") { saveState = false }
            launchSingleTop = true
        }
    }
}

private fun NavHostController.openSidebarScreen(route: String) {
    if (currentDestination?.route == route) return
    if (!popBackStack(route, inclusive = false)) {
        navigate(route) { launchSingleTop = true }
    }
}

private class DesktopLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    fun moveTo(state: Lifecycle.State) {
        registry.currentState = state
    }
}

@Composable
internal fun AlgoDesktopRoot(
    app: AlgoForgeApplication,
    vm: AlgoViewModel,
    onNavReady: (NavHostController) -> Unit = {},
) {
    val lifecycleOwner = remember {
        DesktopLifecycleOwner().apply { moveTo(Lifecycle.State.RESUMED) }
    }
    DisposableEffect(lifecycleOwner) {
        lifecycleOwner.moveTo(Lifecycle.State.RESUMED)
        onDispose { lifecycleOwner.moveTo(Lifecycle.State.DESTROYED) }
    }
    var toastText by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        DesktopToastHost.handler = { msg -> toastText = msg }
        onDispose { DesktopToastHost.handler = null }
    }
    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(3200)
            toastText = null
        }
    }
    CompositionLocalProvider(
        LocalContext provides app,
        LocalLifecycleOwner provides lifecycleOwner,
    ) {
        ForgeTheme(vm.appearance, vm.appStyle) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Cream)) {
                val totalPx = with(LocalDensity.current) { maxWidth.toPx() }
                val rootHeight = maxHeight
                val browserOpen = app.browser.isOpen && maxWidth >= 760.dp
                val rightFraction = if (browserOpen) app.browser.splitFraction else 0f
                val leftWidthDp = maxWidth * (1f - rightFraction)
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f - rightFraction).fillMaxHeight()) {
                        val config = DesktopConfiguration(
                            screenWidthDp = leftWidthDp.value.toInt().coerceAtLeast(360),
                            screenHeightDp = rootHeight.value.toInt().coerceAtLeast(480),
                        )
                        CompositionLocalProvider(LocalConfiguration provides config) {
                            AlgoApp(vm, app.browser, onNavReady = onNavReady)
                        }
                    }
                    if (browserOpen) {
                        SplitDragHandle(totalPx, app.browser)
                        SplitBrowserPane(
                            controller = app.browser,
                            account = vm.leetCode,
                            modifier = Modifier.weight(rightFraction),
                        )
                    }
                }
                toastText?.let { msg ->
                    Box(
                        Modifier.align(Alignment.BottomCenter).padding(20.dp)
                            .plate(Paper, 10, 2).padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(msg, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable internal fun ForgeCard(color: Color = Cream, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    when (AppStyle) {
        ForgeStyle.CLASSIC -> Column(
            modifier.fillMaxWidth().plate(color, 12, 2).padding(14.dp),
            content = content,
        )
        ForgeStyle.STUDIO -> Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(color)
                .border(1.dp, Outline, RoundedCornerShape(10.dp)).padding(14.dp),
            content = content,
        )
        ForgeStyle.PIXEL -> Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color).padding(14.dp),
            content = content,
        )
    }
}

@Composable internal fun ForgeButton(label: String, onClick: () -> Unit, color: Color = Yellow, modifier: Modifier = Modifier, fullWidth: Boolean = false) {
    when (AppStyle) {
        ForgeStyle.CLASSIC -> Box(modifier.padding(bottom = 2.dp, end = 2.dp)) {
            Box(Modifier.matchParentSize().offset(2.dp, 2.dp).clip(RoundedCornerShape(9.dp)).background(Shadow))
            Box(
                (if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                    .border(1.5.dp, Outline, RoundedCornerShape(9.dp))
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (color == Yellow) DayColors.yellow else color)
                    .clickable(onClick = onClick)
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (color == Yellow) DayColors.ink else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        ForgeStyle.STUDIO -> {
            val primary = color == Yellow
            val bg = if (primary) Palette.cta else color
            val fg = if (primary) Palette.ctaInk else if (color == DayColors.yellow) DayColors.ink else Ink
            Box(
                modifier.then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                    .clip(RoundedCornerShape(8.dp)).background(bg)
                    .then(if (!primary) Modifier.border(1.dp, Outline, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable(onClick = onClick).heightIn(min = 36.dp).padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        ForgeStyle.PIXEL -> {
            val primary = color == Yellow
            val bg = if (primary) Palette.cta else Palette.surfaceHigh
            val fg = if (primary) Palette.ctaInk else Ink
            Box(
                modifier.then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
                    .clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick)
                    .heightIn(min = 36.dp).padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable internal fun Chip(label: String, color: Color = Paper) {
    val modifier = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.border(1.dp, Outline, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(color)
        ForgeStyle.STUDIO -> Modifier.clip(RoundedCornerShape(5.dp)).background(color)
        ForgeStyle.PIXEL -> Modifier.clip(RoundedCornerShape(8.dp)).background(color)
    }
    val textColor = when {
        AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.heroInk
        AppStyle == ForgeStyle.PIXEL && color == Mint -> Palette.secondaryInk
        AppStyle == ForgeStyle.PIXEL && color == Lavender -> Palette.tertiaryInk
        AppStyle == ForgeStyle.STUDIO && color == Yellow -> Color(0xFF141418)
        AppStyle == ForgeStyle.STUDIO && color == Mint -> if (Night) Palette.success else Color(0xFF116345)
        else -> Ink
    }
    Box(modifier.padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(label, color = textColor, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun ForgeFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val border = if (AppStyle == ForgeStyle.PIXEL) null else BorderStroke(1.dp, Outline)
    val radius = 8.dp
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
        border = border, shape = RoundedCornerShape(radius),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (AppStyle == ForgeStyle.PIXEL) Palette.surfaceHigh else Paper,
            selectedContainerColor = SelectionFill, labelColor = Ink, selectedLabelColor = AccentInk,
        ),
    )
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
    val height = when (AppStyle) { ForgeStyle.CLASSIC -> 8.dp; ForgeStyle.STUDIO -> 5.dp; ForgeStyle.PIXEL -> 6.dp }
    val track = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.fillMaxWidth().height(height).border(1.dp, Outline, RoundedCornerShape(5.dp)).clip(RoundedCornerShape(5.dp)).background(Paper)
        ForgeStyle.STUDIO -> Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(3.dp)).background(Palette.track)
        ForgeStyle.PIXEL -> Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(4.dp)).background(Palette.track)
    }
    Box(track) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(fill))
    }
}

@Composable private fun ModuleScreen(vm: AlgoViewModel, nav: NavHostController, id: String) {
    val module = vm.modules.firstOrNull { it.id == id } ?: return
    val statusLabel = module.status.lowercase().replaceFirstChar { it.uppercase() }
    val chipColor = if (module.status == "REVIEWED" || module.status == "VERIFIED") Mint else Coral
    Page(module.title, "Interview Readiness • $statusLabel learning module", { nav.popBackStack() }) {
        ForgeCard(Cream) { Chip(module.status, chipColor); Spacer(Modifier.height(10.dp)); MarkdownBody(module.body) }
    }
}

@Composable private fun ChallengeScreen(vm: AlgoViewModel, nav: NavHostController) {
    Page("Pattern challenge", "Train pattern recognition before seeing a solution.", { nav.popBackStack() }) {
        if (vm.questions.isEmpty()) {
            PendingCard("Questions are being verified", "The roadmap is ready. Pattern questions will appear here as their summaries, answers and explanations are reviewed.")
        } else {
            var phaseFilter by rememberSaveable { mutableStateOf("") }
            var patternFilter by rememberSaveable { mutableStateOf("") }
            var difficultyFilter by rememberSaveable { mutableStateOf("") }
            val phaseOptions = vm.questions.mapNotNull { q -> vm.placements.firstOrNull { it.problemId == q.problemId }?.phaseId }.distinct()
            val patternOptions = vm.questions.map { it.primaryPatternId }.distinct()
            val difficultyOptions = vm.questions.mapNotNull { q -> vm.placements.firstOrNull { it.problemId == q.problemId }?.takeIf { it.identityStatus == "VERIFIED" && it.difficulty.isNotBlank() }?.difficulty }.distinct()
            Text("Filter questions", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                    Chip("QUESTION", Yellow); Spacer(Modifier.height(8.dp))
                    Text(problem?.title ?: "Pattern question", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(question.summary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Text("Which pattern fits best?", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                optionIds.forEach { id ->
                    val pattern = vm.patterns.firstOrNull { it.id == id }
                    if (pattern != null) ForgeCard(if (selectedId == id) Yellow else Paper, Modifier.clickable(enabled = !submitted) { selectedId = id }) {
                        Text(pattern.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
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
                        Text(if (selectedId in accepted) "Correct pattern" else "Keep practising", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("Recommended: ${vm.patterns.firstOrNull { it.id == question.primaryPatternId }?.name.orEmpty()}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(question.explanation, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForgeButton("Learn pattern", { nav.navigate("pattern/${question.primaryPatternId}") }, Paper)
                        if (problem != null) ForgeButton("Open problem", { nav.navigate("problem/${problem.id}") }, Paper)
                        ForgeButton("Next question →", { nextQuestion() }, Yellow)
                    }
                }
            }
        }
    }
}

@Composable internal fun PendingCard(title: String, detail: String) {
    ForgeCard(Cream) { Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp)); Text(detail, fontSize = 14.sp, lineHeight = 20.sp) }
}

@Composable internal fun MarkdownBody(raw: String) {
    if (raw.isBlank()) { Text("Content pending."); return }
    var code = false
    raw.lineSequence().take(1500).forEach { line ->
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> { code = !code; Spacer(Modifier.height(4.dp)) }
            code -> Text(line, color = Ink, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().background(Paper).padding(horizontal = 8.dp))
            trimmed.startsWith("#") -> Text(trimmed.trimStart('#', ' '), color = Ink, fontSize = if (trimmed.startsWith("##")) 16.sp else 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            trimmed.startsWith("- ") -> Text("• " + trimmed.removePrefix("- ").replace("**", "").replace("`", ""), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 2.dp))
            trimmed.startsWith("|") -> Text(trimmed, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
            trimmed.isBlank() || trimmed == "---" -> Spacer(Modifier.height(6.dp))
            else -> Text(trimmed.replace("**", "").replace("`", ""), fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable private fun AlgoApp(
    vm: AlgoViewModel,
    browser: DesktopBrowserController,
    onNavReady: (NavHostController) -> Unit = {},
) {
    val nav = rememberNavController()
    LaunchedEffect(nav) { onNavReady(nav) }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var onboardingTarget by rememberSaveable { mutableStateOf<String?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Cream), contentAlignment = Alignment.TopCenter) {
        val paneWidth = maxWidth
        val compactRail = paneWidth < 900.dp
        val playerBounds = DpSize(
            (paneWidth - if (compactRail) 74.dp else 200.dp).coerceAtLeast(360.dp),
            maxHeight,
        )
        if (vm.loadError != null) {
            Text("Could not load the course. ${vm.loadError}", Modifier.padding(24.dp))
        } else if (!vm.imported || vm.phases.isEmpty() || vm.placements.isEmpty()) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = Ink)
                Meta("Loading AlgoForge offline course…")
            }
        } else if (!vm.onboarded) {
            Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                OnboardingScreen(vm) { onboardingTarget = it }
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                DesktopSidebar(nav, route, browser, compactRail)
                VerticalDivider(color = Outline.copy(alpha = if (AppStyle == ForgeStyle.CLASSIC) 0.22f else 1f))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    DesktopTopBar(vm, nav, entry, route, browser, showLabels = paneWidth >= 600.dp)
                    HorizontalDivider(color = Outline.copy(alpha = if (AppStyle == ForgeStyle.CLASSIC) 0.18f else 0.7f))
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(navController = nav, startDestination = "today", modifier = Modifier.fillMaxSize()) {
                                composable("today") { Today(vm, nav) }
                                composable("flashcards") { FlashcardsScreen(vm, nav) }
                                composable("savedReading") { SavedReadingScreen(vm, nav) }
                                composable("topicReview/{name}") { entry ->
                                    val raw = entry.arguments!!.getString("name")!!
                                    val topic = vm.course.topics.firstOrNull { it.name == raw }
                                        ?: vm.course.topics.first { it.name == android.net.Uri.decode(raw) }
                                    TopicReviewScreen(vm, nav, topic)
                                }
                                composable("roadmap") { Roadmap(vm, nav) }
                                composable("problems") { Browse(vm, nav) }
                                composable("review") { Browse(vm, nav, review = true) }
                                composable("pending") { RevisionQueueScreen(vm, nav) }
                                composable("session") { LearningSessionScreen(vm, nav) }
                                composable("leetcodeSync") { FullSyncScreen(vm.leetCode, nav) }
                                composable("profile") { ProfileScreen(vm, nav) }
                                composable("settings") { SettingsScreen(vm, nav) }
                                composable("account") { AccountScreen(vm, nav) }
                                composable("accounts") { AccountScreen(vm, nav) }
                                composable("progress") { ProfileScreen(vm, nav) }
                                composable("animations") { AnimationLibrary(vm.course, nav) }
                                composable("animation/{id}/{block}") {
                                    Reader(
                                        vm, nav, playerBounds,
                                        vm.course.readings.getValue(it.arguments!!.getString("id")!!),
                                        it.arguments!!.getString("block")!!.toInt(),
                                    )
                                }
                                composable("search") { CourseSearch(vm, nav) }
                                composable("challenge") { ChallengeScreen(vm, nav) }
                                composable("topic/{index}") { TopicScreen(vm, nav, vm.course.topics[it.arguments!!.getString("index")!!.toInt()]) }
                                composable("pattern/{id}") { Guide(vm, nav, it.arguments!!.getString("id")!!) }
                                composable("module/{id}") { ModuleScreen(vm, nav, it.arguments!!.getString("id")!!) }
                                composable("article/{id}") { Reader(vm, nav, playerBounds, vm.course.readings.getValue(it.arguments!!.getString("id")!!)) }
                                composable(
                                    "problem/{id}?review={review}&resume={resume}",
                                    arguments = listOf(
                                        androidx.navigation.navArgument("resume") { defaultValue = "false" },
                                        androidx.navigation.navArgument("review") { defaultValue = "false" },
                                    ),
                                ) {
                                    ProblemDetailScreen(
                                        vm, nav,
                                        vm.course.exercises.getValue(it.arguments!!.getString("id")!!),
                                        it.arguments!!.getString("review") == "true",
                                        it.arguments!!.getString("resume") == "true",
                                    )
                                }
                            }
                        }
                }
            }

            LaunchedEffect(onboardingTarget) {
                val target = onboardingTarget ?: return@LaunchedEffect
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
            }
        }
        if (vm.imported) LearningFeedbackDialog(vm, nav)
    }
}

@Composable
private fun DesktopTopBar(
    vm: AlgoViewModel,
    nav: NavHostController,
    entry: androidx.navigation.NavBackStackEntry?,
    route: String?,
    browser: DesktopBrowserController,
    showLabels: Boolean,
) {
    val onHome = route == "today"
    val canBack = nav.previousBackStackEntry != null
    val argId = entry?.arguments?.getString("id")
    val label = when {
        onHome -> "Home"
        route == "roadmap" -> "Home › Study Path"
        route == "problems" -> "Home › Problems"
        route == "review" -> "Home › Review"
        route == "profile" -> "Home › Profile"
        route == "account" || route == "accounts" -> "Home › Account Center"
        route == "settings" -> "Home › Settings"
        route == "search" -> "Home › Search"
        route == "animations" -> "Home › Animations"
        route?.startsWith("problem/") == true -> "Home › Problems › ${vm.course.exercises[argId]?.title ?: "Problem"}"
        route?.startsWith("article/") == true -> "Home › Study Path › ${vm.course.readings[argId]?.title ?: "Lesson"}"
        route?.startsWith("topic/") == true -> {
            val idx = entry?.arguments?.getString("index")?.toIntOrNull()
            val name = idx?.let { vm.course.topics.getOrNull(it)?.name } ?: "Section"
            "Home › Study Path › $name"
        }
        else -> "Home › AlgoForge"
    }
    Row(
        Modifier.fillMaxWidth().height(46.dp).background(Palette.navBg).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (canBack) {
            IconButton({ nav.popBackStack() }, Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", Modifier.size(16.dp), tint = Ink)
            }
        }
        if (!onHome) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(Paper)
                    .border(1.dp, Outline.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                    .clickable { nav.goHome() }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Outlined.Home, "Go to Home", Modifier.size(15.dp), tint = Ink)
                if (showLabels) Text("Home", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Row(
            Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(Paper)
                .border(1.dp, Outline.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                .clickable { nav.navigate("search") { launchSingleTop = true } }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.Search, "Search", Modifier.size(15.dp), tint = Muted)
            if (showLabels) Text("Search  Ctrl+K", color = Muted, fontSize = 12.sp)
        }
        // Single clean Browser toggle button (Ctrl+B)
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (browser.isOpen) SelectionFill else Paper)
                .border(1.dp, Outline.copy(alpha = if (browser.isOpen) 0.75f else 0.35f), RoundedCornerShape(8.dp))
                .clickable { browser.toggle() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Outlined.Language,
                if (browser.isOpen) "Close Browser" else "Open Browser",
                Modifier.size(16.dp),
                tint = if (browser.isOpen) AccentInk else Ink,
            )
            if (showLabels) {
                Text(
                    if (browser.isOpen) "Browser" else "Browser",
                    color = if (browser.isOpen) AccentInk else Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun DesktopSidebar(
    nav: NavHostController,
    route: String?,
    browser: DesktopBrowserController,
    compact: Boolean,
) {
    Column(
        Modifier
            .width(if (compact) 74.dp else 200.dp)
            .fillMaxHeight()
            .background(Palette.navBg)
            .padding(horizontal = if (compact) 6.dp else 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { nav.goHome() }
                .padding(horizontal = if (compact) 0.dp else 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(10.dp),
        ) {
            ForgeLogo(30)
            if (!compact) {
                Column {
                    Text("AlgoForge", color = Ink, fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Desktop · v${BuildConfig.VERSION_NAME}", color = Muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        tabs.forEachIndexed { index, item ->
            val active = item.route == route
            val bg = when {
                !active -> Color.Transparent
                AppStyle == ForgeStyle.CLASSIC -> SelectionFill
                AppStyle == ForgeStyle.STUDIO -> Palette.surfaceHigh
                else -> Palette.navIndicator
            }
            val fg = when {
                !active -> Muted
                AppStyle == ForgeStyle.CLASSIC -> AccentInk
                AppStyle == ForgeStyle.STUDIO -> Ink
                else -> Palette.navActiveInk
            }
            if (compact) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .then(if (active && AppStyle == ForgeStyle.CLASSIC) Modifier.plate(SelectionFill, 9) else Modifier.background(bg))
                        .semantics { selected = active }
                        .clickable { nav.switchTab(item.route) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(item.icon, item.label, Modifier.size(18.dp), tint = if (active) fg else Ink.copy(alpha = 0.72f))
                    Text(item.label, color = if (active) fg else Muted, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(if (AppStyle == ForgeStyle.PIXEL) 10.dp else 9.dp))
                        .then(if (active && AppStyle == ForgeStyle.CLASSIC) Modifier.plate(SelectionFill, 9) else Modifier.background(bg))
                        .semantics { selected = active }
                        .clickable { nav.switchTab(item.route) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(item.icon, item.label, Modifier.size(18.dp), tint = if (active) fg else Ink.copy(alpha = 0.72f))
                    Text(item.label, Modifier.weight(1f), color = if (active) fg else Ink, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 13.5.sp)
                    Text("⌃${index + 1}", color = if (active) fg.copy(alpha = 0.6f) else Muted.copy(alpha = 0.55f), fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Outline.copy(alpha = 0.3f))
        Spacer(Modifier.height(4.dp))
        SidebarQuickAction("Animations", "", Icons.Outlined.Slideshow, compact) { nav.openSidebarScreen("animations") }
        SidebarQuickAction("Flashcards", "", Icons.Outlined.Style, compact) { nav.openSidebarScreen("flashcards") }
        SidebarQuickAction("Challenge", "", Icons.Outlined.Bolt, compact) { nav.openSidebarScreen("challenge") }
        SidebarQuickAction("Accounts", "", Icons.Outlined.ManageAccounts, compact) { nav.openSidebarScreen("account") }
        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = Outline.copy(alpha = 0.3f))
        Spacer(Modifier.height(4.dp))
        SidebarQuickAction("Settings", "", Icons.Outlined.Settings, compact) { nav.openSidebarScreen("settings") }
    }
}

@Composable
private fun SidebarQuickAction(label: String, hint: String, icon: ImageVector, compact: Boolean, onClick: () -> Unit) {
    if (compact) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, label, Modifier.size(17.dp), tint = Muted)
            Text(label, color = Muted, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(icon, label, Modifier.size(17.dp), tint = Muted)
            Text(label, Modifier.weight(1f), color = Muted, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            if (hint.isNotBlank()) Text(hint, color = Muted.copy(alpha = 0.6f), fontSize = 11.sp)
        }
    }
}

@Composable internal fun Modifier.plate(color: Color, radius: Int = 12, shadow: Int = 0): Modifier {
    val shade = Shadow
    val style = AppStyle
    val actualRadius = when (style) {
        ForgeStyle.CLASSIC -> radius.coerceAtMost(14)
        ForgeStyle.STUDIO -> radius.coerceAtMost(10)
        ForgeStyle.PIXEL -> radius.coerceAtLeast(10).coerceAtMost(16)
    }
    val actualShadow = if (style == ForgeStyle.CLASSIC) shadow.coerceAtMost(2) else 0
    val shape = RoundedCornerShape(actualRadius.dp)
    return this.padding(end = actualShadow.dp, bottom = actualShadow.dp).then(
        if (actualShadow == 0) Modifier else Modifier.drawBehind {
            drawRoundRect(
                shade,
                androidx.compose.ui.geometry.Offset(actualShadow.dp.toPx(), actualShadow.dp.toPx()),
                size,
                androidx.compose.ui.geometry.CornerRadius(actualRadius.dp.toPx()),
            )
        },
    ).clip(shape).background(color).then(
        when (style) {
            ForgeStyle.CLASSIC -> Modifier.border(1.5.dp, Outline, shape)
            ForgeStyle.STUDIO -> Modifier.border(1.dp, Outline, shape)
            ForgeStyle.PIXEL -> Modifier
        },
    )
}

@Composable internal fun Title(value: String, size: Int = 24, modifier: Modifier = Modifier) {
    val pcSize = when {
        size >= 34 -> 26
        size >= 27 -> 22
        size >= 23 -> 20
        size >= 20 -> 18
        size >= 17 -> 16
        else -> 14
    }
    Text(
        value, modifier, color = Ink, fontFamily = DisplayFamily,
        fontWeight = when (AppStyle) {
            ForgeStyle.CLASSIC -> FontWeight.Bold
            ForgeStyle.STUDIO -> FontWeight.Bold
            ForgeStyle.PIXEL -> FontWeight.SemiBold
        },
        fontSize = pcSize.sp, lineHeight = (pcSize + 5).sp,
        letterSpacing = when (AppStyle) {
            ForgeStyle.CLASSIC -> (-0.3).sp
            ForgeStyle.STUDIO -> (-0.4).sp
            ForgeStyle.PIXEL -> (-0.15).sp
        },
    )
}

@Composable internal fun Label(value: String, modifier: Modifier = Modifier) {
    Text(
        if (AppStyle == ForgeStyle.PIXEL) value else value.uppercase(), modifier,
        color = if (AppStyle == ForgeStyle.STUDIO) Muted else Ink,
        fontSize = if (AppStyle == ForgeStyle.PIXEL) 12.sp else 11.sp, lineHeight = 15.sp,
        letterSpacing = if (AppStyle == ForgeStyle.PIXEL) 0.1.sp else 0.9.sp,
        fontWeight = if (AppStyle == ForgeStyle.PIXEL) FontWeight.SemiBold else FontWeight.Bold,
    )
}

@Composable internal fun Meta(value: String, modifier: Modifier = Modifier) {
    Text(value, modifier, color = Muted, fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
}

@Composable internal fun RoundAction(icon: ImageVector, label: String, color: Color = Paper, click: () -> Unit) {
    val bg = when {
        AppStyle == ForgeStyle.CLASSIC && color == Yellow -> DayColors.yellow
        AppStyle == ForgeStyle.PIXEL && color == Paper -> Palette.surfaceHigh
        AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.navIndicator
        AppStyle == ForgeStyle.STUDIO && color == Paper -> Palette.surfaceHigh
        else -> color
    }
    val tint = if (color == Yellow) AccentInk else Ink
    IconButton(click, Modifier.size(34.dp)) {
        Box(
            Modifier.size(32.dp).then(
                if (AppStyle == ForgeStyle.CLASSIC) Modifier.plate(bg, 9)
                else if (AppStyle == ForgeStyle.STUDIO) Modifier.clip(RoundedCornerShape(8.dp)).background(bg).border(1.dp, Outline, RoundedCornerShape(8.dp))
                else Modifier.clip(RoundedCornerShape(9.dp)).background(bg),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, Modifier.size(17.dp), tint = tint)
        }
    }
}

@Composable
internal fun DesktopModalDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    title: String = "AlgoForge",
    content: @Composable () -> Unit,
) {
    val large = !properties.usePlatformDefaultWidth
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = title,
        state = rememberDialogState(
            size = if (large) DpSize(980.dp, 760.dp) else DpSize(520.dp, 540.dp),
            position = WindowPosition.Aligned(Alignment.Center),
        ),
        resizable = true,
    ) {
        Surface(Modifier.fillMaxSize(), color = Cream, contentColor = Ink) {
            content()
        }
    }
}

@Composable internal fun TopLine(nav: NavHostController, label: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp,
            lineHeight = 23.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable internal fun Page(title: String, subtitle: String?, @Suppress("UNUSED_PARAMETER") back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(FeedPadding)) {
        Title(title, 22)
        subtitle?.let { Meta(it) }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable internal fun Choices(options: List<String>, current: String, select: (String) -> Unit) {
    val railColor = when (AppStyle) {
        ForgeStyle.CLASSIC -> Paper
        ForgeStyle.STUDIO -> Palette.surfaceHigh
        ForgeStyle.PIXEL -> Palette.surfaceHigh
    }
    val railMod = when (AppStyle) {
        ForgeStyle.CLASSIC -> Modifier.fillMaxWidth().plate(railColor, 10).padding(3.dp)
        ForgeStyle.STUDIO -> Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(railColor).border(1.dp, Outline, RoundedCornerShape(8.dp)).padding(3.dp)
        ForgeStyle.PIXEL -> Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(railColor).padding(3.dp)
    }
    Row(railMod, verticalAlignment = Alignment.CenterVertically) {
        options.forEach { option ->
            val active = option == current
            val thumb = when {
                !active -> Modifier
                AppStyle == ForgeStyle.CLASSIC -> Modifier.plate(SelectionFill, 8)
                AppStyle == ForgeStyle.STUDIO -> Modifier.clip(RoundedCornerShape(6.dp)).background(if (Night) Color(0xFF2E2E3B) else Paper)
                else -> Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.cta)
            }
            val fg = when {
                !active -> Muted
                AppStyle == ForgeStyle.CLASSIC -> AccentInk
                AppStyle == ForgeStyle.STUDIO -> Ink
                else -> Palette.ctaInk
            }
            Box(
                Modifier.weight(1f).then(thumb)
                    .semantics { selected = active }.clickable { select(option) }.heightIn(min = 32.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, color = fg, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable internal fun ListLink(title: String, subtitle: String?, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val iconShape = RoundedCornerShape(8.dp)
        val iconBg = if (AppStyle == ForgeStyle.CLASSIC) color else color.copy(alpha = if (Night) 0.9f else 0.95f)
        val iconTint = when {
            AppStyle == ForgeStyle.PIXEL && color == Mint -> Palette.secondaryInk
            AppStyle == ForgeStyle.PIXEL && color == Lavender -> Palette.tertiaryInk
            AppStyle == ForgeStyle.PIXEL && color == Yellow -> Palette.heroInk
            AppStyle == ForgeStyle.STUDIO && color == Mint -> if (Night) Palette.success else Color(0xFF116345)
            AppStyle == ForgeStyle.STUDIO && color == Yellow -> Color(0xFF141418)
            else -> Ink
        }
        Box(
            Modifier.size(32.dp).then(
                if (AppStyle == ForgeStyle.CLASSIC) Modifier.plate(iconBg, 8)
                else Modifier.clip(iconShape).background(iconBg),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(17.dp), tint = iconTint)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp)
            if (!subtitle.isNullOrEmpty()) Meta(subtitle)
        }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = Muted)
    }
}
