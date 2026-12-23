package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val phaseIcons = listOf(
    Icons.Outlined.School, Icons.Outlined.DataArray, Icons.Outlined.Layers,
    Icons.Outlined.AccountTree, Icons.Outlined.Category, Icons.Outlined.Hub, Icons.Outlined.GridView,
    Icons.Outlined.Extension, Icons.Outlined.WorkOutline,
)

@Composable
internal fun Mascot() {
    Canvas(Modifier.size(80.dp)) {
        scale(size.width / 120f, pivot = Offset.Zero) {
            fun panel(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) {
                drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
                drawRoundRect(DayColors.ink, Offset(x, y), Size(w, h), CornerRadius(r), style = Stroke(3f))
            }
            fun line(x: Float, y: Float, x2: Float, y2: Float, w: Float = 3f, c: Color = DayColors.ink) =
                drawLine(c, Offset(x, y), Offset(x2, y2), w, StrokeCap.Round)
            fun spark(x: Float, y: Float, radius: Float) {
                val p = Path().apply {
                    moveTo(x, y - radius)
                    quadraticTo(x + 1, y - 1, x + radius, y)
                    quadraticTo(x + 1, y + 1, x, y + radius)
                    quadraticTo(x - 1, y + 1, x - radius, y)
                    quadraticTo(x - 1, y - 1, x, y - radius)
                }
                drawPath(p, DayColors.yellow)
                drawPath(p, DayColors.ink, style = Stroke(2f))
            }
            drawOval(DayColors.ink, Offset(18f, 101f), Size(92f, 9f))
            rotate(-7f, Offset(60f, 60f)) {
                panel(47f, 79f, 31f, 17f, 3f, DayColors.coral)
                panel(30f, 91f, 62f, 10f, 5f, DayColors.yellow)
                panel(26f, 19f, 78f, 67f, 13f, DayColors.yellow)
                panel(16f, 19f, 78f, 67f, 13f, DayColors.cream)
                panel(23f, 26f, 64f, 45f, 9f, DayColors.ink)
                line(31f, 78f, 42f, 78f)
                drawCircle(DayColors.coral, 3.2f, Offset(79f, 78f))
                line(42f, 41f, 42f, 48f, 5f, DayColors.mint)
                line(66f, 41f, 66f, 48f, 5f, DayColors.mint)
                drawArc(DayColors.mint, 15f, 150f, false, Offset(47f, 48f), Size(14f, 12f), style = Stroke(3.5f, cap = StrokeCap.Round))
                line(32f, 54f, 36f, 54f, 3f, DayColors.pink)
                line(72f, 54f, 76f, 54f, 3f, DayColors.pink)
            }
            spark(13f, 19f, 11f)
            spark(104f, 89f, 9f)
            line(98f, 9f, 102f, 3f)
            line(105f, 15f, 114f, 11f)
        }
    }
}

@Composable
internal fun Roadmap(vm: AlgoViewModel, nav: NavHostController) {
    val phases = listOf(PhaseEntity("intro", 0, "Foundations")) + vm.phases
    var selectedTopicName by rememberSaveable {
        mutableStateOf(vm.course.topics.firstOrNull()?.name.orEmpty())
    }
    var expandedPhase by rememberSaveable { mutableStateOf("") }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val masterDetail = maxWidth >= 680.dp
        if (masterDetail) {
            val selectedTopic = vm.course.topics.firstOrNull { it.name == selectedTopicName }
                ?: vm.course.topics.first()
            Row(Modifier.fillMaxSize()) {
                // Left column: Phases & Sections index
                LazyColumn(
                    Modifier.width(280.dp).fillMaxHeight().background(Palette.navBg.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Title("Study path", 18, Modifier.weight(1f))
                            Chip("${vm.course.demos.size} demos", Lavender)
                        }
                    }
                    phases.forEach { phase ->
                        val topics = vm.course.topics.filter { it.phase == phase.id }
                        if (topics.isNotEmpty()) {
                            item(key = "hdr_${phase.id}") {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(phaseIcons[phase.number], null, Modifier.size(15.dp), tint = Muted)
                                    Label(if (phase.number == 0) "Foundations" else "Phase 0${phase.number} · ${phase.name}")
                                }
                            }
                            items(topics, key = { it.name }) { t ->
                                val active = t.name == selectedTopic.name
                                val solved = t.problems.count { vm.statusOf(it.problemId) == "SOLVED" }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) SelectionFill else Paper)
                                        .border(1.dp, if (active) Outline else Outline.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .clickable { selectedTopicName = t.name }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            t.name,
                                            color = if (active) AccentInk else Ink,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val detail = listOfNotNull(
                                            t.lessons.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) "lesson" else "lessons"}" },
                                            t.problems.size.takeIf { it > 0 }?.let { "$solved/$it solved" },
                                        ).joinToString(" · ")
                                        Text(
                                            detail,
                                            color = if (active) AccentInk.copy(alpha = 0.78f) else Muted,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalDivider(color = Outline.copy(alpha = 0.25f))
                // Right column: Selected topic detail
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    TopicContentPane(vm, nav, selectedTopic, showTopLine = false)
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Title("Study path", 22, Modifier.weight(1f))
                        ForgeButton("${vm.course.demos.size} animations", { nav.navigate("animations") }, Lavender)
                    }
                }
                items(phases, key = { it.id }) { phase ->
                    val topics = vm.course.topics.filter { it.phase == phase.id }
                    val exercises = topics.flatMap { it.problems }
                    val count = topics.sumOf { it.lessons.size }
                    val number = phase.number
                    val color = Swatches[number]
                    val open = expandedPhase == phase.id
                    val subtitle = if (exercises.isEmpty()) "$count lessons" else
                        "${topics.size} sections · ${exercises.count { vm.statusOf(it.problemId) == "SOLVED" }}/${exercises.size} solved"
                    Column(Modifier.fillMaxWidth().plate(Paper, 12, 2)) {
                        Row(
                            Modifier.fillMaxWidth().background(if (open) color else Paper)
                                .clickable { expandedPhase = if (open) "" else phase.id }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.size(36.dp).plate(if (open) Paper else color, 9), contentAlignment = Alignment.Center) {
                                Icon(phaseIcons[number], null, Modifier.size(19.dp), tint = Ink)
                            }
                            Column(Modifier.weight(1f)) {
                                Label(if (number == 0) "Getting started" else "Phase 0$number")
                                Title(phase.name, 16)
                                Meta(subtitle)
                            }
                            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                        }
                        if (open) topics.forEach { t ->
                            HorizontalDivider(color = Ink.copy(alpha = 0.2f))
                            Row(
                                Modifier.fillMaxWidth().clickable { nav.topic(vm, t.name) }.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Meta(
                                        listOfNotNull(
                                            t.lessons.size.takeIf { it > 0 }?.let { "$it lessons" },
                                            t.problems.size.takeIf { it > 0 }?.let { "$it problems" },
                                        ).joinToString(" · "),
                                    )
                                }
                                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun NavHostController.topic(vm: AlgoViewModel, name: String) {
    val index = vm.course.topics.indexOfFirst { it.name == name }
    val route = "topic/$index"
    if (previousBackStackEntry?.arguments?.getString("index") == index.toString()) popBackStack()
    else navigate(route) { launchSingleTop = true }
}

@Composable
internal fun LessonLink(nav: NavHostController, item: Reading) {
    ListLink(
        item.title,
        if (item.decks > 0) "${item.decks} interactive demo" + if (item.decks > 1) "s" else "" else null,
        if (item.decks > 0) Icons.Outlined.Slideshow else Icons.Outlined.MenuBook,
        Lavender,
    ) {
        nav.navigate("article/${item.id}")
    }
}

@Composable
internal fun TopicScreen(vm: AlgoViewModel, nav: NavHostController, topic: Topic) {
    TopicContentPane(vm, nav, topic, showTopLine = true)
}

@Composable
private fun TopicContentPane(vm: AlgoViewModel, nav: NavHostController, topic: Topic, showTopLine: Boolean) {
    val phase = vm.phases.find { it.id == topic.phase }
    val ids = topic.problems.map { it.pattern }.toSet()
    val guides = vm.patterns.filter { it.id in ids || it.id in vm.patterns.filter { p -> p.id in ids }.map { p -> p.parentId } }
    var group by rememberSaveable(topic.name) { mutableStateOf("") }
    val groups = topic.problems.map { it.group }.distinct()
    val list = topic.problems.filter { group.isBlank() || it.group == group }
    val context = LocalContext.current.applicationContext
    val summary by produceState("", topic.name) {
        value = withContext(Dispatchers.IO) {
            context.readTopicReviews()[topic.name]?.summary.orEmpty()
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (showTopLine) {
            TopLine(nav, if (phase != null) "Phase 0${phase.number} · ${topic.name}" else topic.name) {
                AskButton {
                    val sections = (topic.lessons.map { it.title } + groups).distinct()
                    HelpContext(topic.name, summary + "\n" + sections.joinToString("\n"))
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = FeedGap) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label(if (phase != null) "Phase 0${phase.number} · ${phase.name}" else "Foundations")
                        Title(topic.name, 22)
                    }
                    AskButton {
                        val sections = (topic.lessons.map { it.title } + groups).distinct()
                        HelpContext(topic.name, summary + "\n" + sections.joinToString("\n"))
                    }
                    ForgeButton("YouTube", {
                        (context as? AlgoForgeApplication)?.browser?.openYouTubeSearch("${topic.name} DSA algorithm")
                    }, Paper)
                }
            }
            if (topic.lessons.isNotEmpty() || guides.isNotEmpty()) item {
                ForgeCard(Paper) {
                    Label("Lessons & Pattern Guides")
                    Spacer(Modifier.height(4.dp))
                    topic.lessons.forEach { LessonLink(nav, it) }
                    if (guides.isNotEmpty()) {
                        var show by rememberSaveable(topic.name) { mutableStateOf(guides.size <= 3) }
                        ListLink(
                            if (guides.size == 1) "Pattern guide" else "Pattern guides (${guides.size})",
                            if (guides.size == 1) vm.mastery(guides[0].id).level else "Tap to expand",
                            Icons.Outlined.AutoStories,
                            Mint,
                        ) {
                            if (guides.size == 1) nav.navigate("pattern/${guides.first().id}") else show = !show
                        }
                        if (show) guides.forEach { g ->
                            ListLink(g.name, vm.mastery(g.id).level, Icons.Outlined.Book, Yellow) { nav.navigate("pattern/${g.id}") }
                        }
                    }
                }
            }
            if (phase?.number == 8) items(vm.modules) { m ->
                ListLink(m.title, "Interview module", Icons.Outlined.WorkOutline, Mint) { nav.navigate("module/${m.id}") }
            }
            item { TopicReviewLink(topic, nav) }
            if (topic.problems.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Title("Practice problems", 17, Modifier.weight(1f))
                        Meta("${list.count { vm.statusOf(it.problemId) == "SOLVED" }} / ${list.size} solved")
                    }
                    if (groups.size > 1) Pick("All patterns", group, groups) { group = it }
                }
                itemsIndexed(list, key = { _, p -> p.id }) { i, p ->
                    if (group.isBlank() && list.getOrNull(i - 1)?.group != p.group) {
                        Label(p.group, Modifier.padding(top = 6.dp, bottom = 4.dp))
                    }
                    ProblemRow(vm, nav, p, sequence = list)
                }
            }
        }
    }
}

@Composable
internal fun Guide(vm: AlgoViewModel, nav: NavHostController, id: String) {
    val g = vm.patterns.firstOrNull { it.id == id } ?: return
    val score = vm.mastery(id)
    Page(g.name, "${g.status.lowercase().replaceFirstChar { it.uppercase() }} guide", { nav.popBackStack() }) {
        ForgeCard(Mint) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Title(score.level, 17)
                    Meta(score.explanation)
                }
                AskButton { HelpContext(g.name, g.guide) }
            }
        }
        Spacer(Modifier.height(10.dp))
        MarkdownBody(g.guide)
    }
}

@Composable
internal fun SearchBox(query: String, hint: String, autoFocus: Boolean = false, set: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    OutlinedTextField(
        query, set, Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text(hint, fontSize = 13.5.sp) }, leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(18.dp)) },
        trailingIcon = if (query.isBlank()) null else { { IconButton({ set("") }) { Icon(Icons.Outlined.Close, "Clear", Modifier.size(17.dp)) } } },
        singleLine = true, shape = RoundedCornerShape(9.dp),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.5.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Paper, unfocusedContainerColor = Paper,
            focusedBorderColor = Ink, unfocusedBorderColor = Outline.copy(alpha = 0.5f), cursorColor = Ink,
        ),
    )
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
internal fun CourseSearch(vm: AlgoViewModel, nav: NavHostController) {
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    Column {
        TopLine(nav, "Search AlgoForge")
        Box(Modifier.padding(horizontal = Gutter)) { SearchBox(query, "Lesson, animation, or problem # / title", true) { query = it } }
        key(term) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val topics = vm.course.topics.filter { it.name.contains(term, true) || vm.phases.any { p -> p.id == it.phase && p.name.contains(term, true) } }
                val articles = vm.course.lessons.filter { it.title.contains(term, true) }
                val demos = vm.course.demos.filter { it.title.contains(term, true) }
                val problems = vm.course.problems.filter { it.matches(term) }
                if (topics.isNotEmpty()) item { Label("Sections") }
                items(topics) { t -> ListLink(t.name, null, Icons.Outlined.FolderOpen, Yellow) { nav.topic(vm, t.name) } }
                if (term.isNotEmpty()) {
                    if (articles.isNotEmpty()) item { Label("Lessons") }
                    items(articles) { LessonLink(nav, it) }
                    if (demos.isNotEmpty()) item { Label("Animations") }
                    items(demos) { DemoLink(vm.course, nav, it) }
                    if (problems.isNotEmpty()) item { Label("Problems") }
                    items(problems) { ProblemRow(vm, nav, it, sequence = problems) }
                    if (topics.isEmpty() && articles.isEmpty() && demos.isEmpty() && problems.isEmpty()) item { Meta("No matches. Try a title or problem number.") }
                }
            }
        }
    }
}
