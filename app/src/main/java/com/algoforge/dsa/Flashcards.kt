package com.algoforge.dsa

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable internal fun FlashcardsScreen(vm: AlgoViewModel, nav: NavHostController) {
    val solvedAll = vm.course.problems.filter { vm.statusOf(it.problemId) == "SOLVED" }
    var level by rememberSaveable { mutableStateOf("All") }
    var shuffleSeed by rememberSaveable { mutableIntStateOf(0) }
    val filtered = remember(solvedAll, level, shuffleSeed) {
        val base = if (level == "All") solvedAll else solvedAll.filter { it.level == level }
        if (shuffleSeed == 0) base else base.shuffled(kotlin.random.Random(shuffleSeed))
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Cream)) {
        TopLine(nav, "Solved flashcards") {
            if (filtered.size > 1) RoundAction(Icons.Outlined.Shuffle, "Shuffle cards") {
                shuffleSeed = if (shuffleSeed == 0) System.currentTimeMillis().toInt() else shuffleSeed + 1
                scope.launch { scroll.scrollTo(0) }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(FeedPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (solvedAll.isEmpty()) {
                ForgeCard(if (AppStyle == ForgeStyle.PIXEL) Palette.heroBg else Paper) {
                    Icon(Icons.Outlined.Style, null, Modifier.size(36.dp), tint = if (AppStyle == ForgeStyle.PIXEL) Palette.heroInk else Ink)
                    Spacer(Modifier.height(10.dp))
                    Text("No solved flashcards yet", color = if (AppStyle == ForgeStyle.PIXEL) Palette.heroInk else Ink,
                        fontFamily = DisplayFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Solve any problem manually or sync your LeetCode account. Every solved problem automatically appears here with its optimal C++17 solution.",
                        color = if (AppStyle == ForgeStyle.PIXEL) Palette.heroMuted else Muted, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(16.dp))
                    ForgeButton("Browse problems", {
                        nav.navigate("problems") { popUpTo("today") { saveState = true }; launchSingleTop = true; restoreState = true }
                    }, fullWidth = true)
                }
            } else {
                // Recreate the pager and its gesture handlers together when the deck changes.
                key(level, shuffleSeed, filtered.size) {
                    FlashcardDeck(vm, nav, filtered, solvedAll.size, scroll, level) { level = it }
                }
            }
        }
    }
}

@Composable private fun FlashcardDeck(
    vm: AlgoViewModel, nav: NavHostController, filtered: List<Exercise>, solvedCount: Int,
    scroll: ScrollState, level: String, onLevel: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    // One extra page at each end lets the deck wrap with the same one-card motion.
    val count = filtered.size
    val pager = rememberPagerState(initialPage = if (count > 1) 1 else 0) {
        if (count > 1) count + 2 else count
    }
    LaunchedEffect(pager) {
        if (count > 1) snapshotFlow { pager.settledPage }.collect { page ->
            when (page) {
                0 -> pager.scrollToPage(count)
                count + 1 -> pager.scrollToPage(1)
            }
        }
    }
    val safeIndex = deckIndex(pager.currentPage, count)
    val current = filtered.getOrNull(safeIndex)
    var showHint by rememberSaveable(pager.settledPage) { mutableStateOf(false) }
    var showOptimal by rememberSaveable(pager.settledPage) { mutableStateOf(false) }

    fun advance(delta: Int) {
        if (pager.isScrollInProgress) return
        showHint = false
        showOptimal = false
        scope.launch {
            if (scroll.value > 0) scroll.scrollTo(0)
            if (count > 1) pager.animateScrollToPage(
                (pager.currentPage + delta).coerceIn(0, count + 1),
                animationSpec = cardSnap
            )
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Meta("$solvedCount solved in your deck · updates automatically", Modifier.weight(1f))
        if (filtered.isNotEmpty()) Chip("${safeIndex + 1} / ${filtered.size}", Yellow)
    }
    Choices(listOf("All", "Easy", "Medium", "Hard"), level, onLevel)

    if (current == null) {
        ForgeCard(Paper) {
            Title("No $level solved problems", 19)
            Meta("Switch back to All or solve a $level problem to add it here.")
        }
    } else {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 10.dp,
            verticalAlignment = Alignment.Top,
            userScrollEnabled = count > 1 && !showOptimal,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pager, snapPositionalThreshold = 0.28f, snapAnimationSpec = cardSnap
            )
        ) { page ->
            val problem = filtered[deckIndex(page, count)]
            val active = page == pager.settledPage
            Box(Modifier.fillMaxWidth().graphicsLayer {
                val offset = ((page - pager.currentPage) - pager.currentPageOffsetFraction)
                    .coerceIn(-1f, 1f)
                val distance = abs(offset)
                scaleX = 1f - 0.055f * distance
                scaleY = scaleX
                rotationZ = 2.5f * offset
                alpha = 1f - 0.28f * distance
            }) {
                Flashcard(vm, problem, active && showHint, active && showOptimal,
                    onHint = { showHint = !showHint },
                    onSolution = { showOptimal = !showOptimal },
                    onOpen = { nav.navigate("problem/${problem.id}?review=true") })
            }
        }

        // Recall grading buttons
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                ForgeButton("Needs review", {
                    if (pager.isScrollInProgress) return@ForgeButton
                    vm.planRevision(current.problemId, true, System.currentTimeMillis() + LEARNING_DAY)
                    advance(1)
                }, Coral, Modifier.fillMaxWidth(), fullWidth = true)
            }
            Box(Modifier.weight(1f)) {
                ForgeButton("Got it  →", { advance(1) }, Yellow, Modifier.fillMaxWidth(), fullWidth = true)
            }
        }

        // Prev / Next accessibility row
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ advance(-1) }, enabled = count > 1) {
                Icon(Icons.Outlined.ChevronLeft, null, Modifier.size(18.dp))
                Text("Previous", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Meta(if (showOptimal) "Scroll code ← / →" else if (count > 1) "Swipe card ← / →" else "1 card")
            TextButton({ advance(1) }, enabled = count > 1) {
                Text("Next", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp))
            }
        }
    }
}

private val cardSnap = spring<Float>(dampingRatio = 0.9f, stiffness = 450f)

internal fun deckIndex(page: Int, count: Int): Int =
    if (count <= 1) 0 else Math.floorMod(page - 1, count)

@Composable private fun Flashcard(
    vm: AlgoViewModel, current: Exercise, showHint: Boolean, showOptimal: Boolean,
    onHint: () -> Unit, onSolution: () -> Unit, onOpen: () -> Unit
) {
    var copied by remember(current.id) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    val context = LocalContext.current
    val patternName = current.let { p -> vm.patterns.firstOrNull { it.id == p.pattern }?.name ?: p.group }

    ForgeCard(Paper) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Meta("#${current.number}")
            Chip(current.level, current.tint())
            Spacer(Modifier.weight(1f))
            IconButton(onOpen, Modifier.size(34.dp)) {
                Icon(Icons.Outlined.OpenInNew, "Open full problem", Modifier.size(18.dp), tint = Muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        // Reserve two title lines so the grading buttons stay put during a swipe.
        val headingHeight = with(LocalDensity.current) { 78.sp.toDp() } + 6.dp
        Column(Modifier.heightIn(min = headingHeight), verticalArrangement = Arrangement.Center) {
            Title(current.title, 25)
            Spacer(Modifier.height(6.dp))
            Meta(current.topic)
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Palette.surfaceHigh).padding(14.dp)) {
            Text("Recall the optimal pattern, time/space complexity, and core loop before opening the dropdown below.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(12.dp))
        // Quick pattern recall peek
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onHint).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lightbulb, null, Modifier.size(18.dp), tint = if (showHint) Palette.success else Muted)
            Spacer(Modifier.width(8.dp))
            Text(if (showHint) "Pattern: $patternName" else "Tap to reveal pattern",
                color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Icon(if (showHint) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Muted)
        }
        HorizontalDivider(color = Outline.copy(alpha = 0.45f))
        // Solution
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onSolution).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Code, null, Modifier.size(20.dp), tint = if (showOptimal) Palette.cta else Ink)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Optimal solution (C++17)", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Meta(if (showOptimal) "Tap to hide" else "Expand dropdown to check your answer")
            }
            Icon(if (showOptimal) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Ink)
        }
        AnimatedVisibility(
            visible = showOptimal,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val optimalData by produceState<Approach?>(null, current.id) {
                value = withContext(Dispatchers.IO) {
                    val list = context.readBlocks(current.id).approaches()
                    list.getOrNull(list.preferredCodeIndex())
                }
            }
            val opt = optimalData
            if (opt == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Ink, strokeWidth = 2.dp)
                }
            } else Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(opt.title, color = if (AppStyle == ForgeStyle.STUDIO) Palette.success else Ink,
                    fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (opt.costs.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    opt.costs.forEach { cost ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (cost.text.startsWith("Time")) Mint else Lavender)
                            .padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(cost.text, color = when {
                                AppStyle == ForgeStyle.PIXEL && cost.text.startsWith("Time") -> Palette.secondaryInk
                                AppStyle == ForgeStyle.PIXEL -> Palette.tertiaryInk
                                else -> Ink
                            }, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
                val codeText = opt.code.firstOrNull()?.text.orEmpty()
                if (codeText.isNotBlank()) {
                    val doCopy = copyAction("C++", codeText, current.title) { copied = true }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(DayColors.ink).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("C++17 · Optimal", color = DayColors.mint, fontWeight = FontWeight.Bold,
                                fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(doCopy, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null,
                                    Modifier.size(15.dp), tint = DayColors.paper)
                                Spacer(Modifier.width(4.dp))
                                Text(if (copied) "Copied" else "Copy", color = DayColors.paper, fontSize = 12.sp)
                            }
                        }
                        SelectionContainer {
                            Text(codeText, Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                                color = DayColors.paper, fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }
        }
    }
}
