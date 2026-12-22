package com.algoforge.dsa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavHostController

@Composable internal fun ReadingSettings(tools: ReadingTools, close: () -> Unit) {
    Dialog(close) {
        Column(Modifier.fillMaxWidth().plate(Cream, 20, 4).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Title("Reading", 21, Modifier.weight(1f))
                RoundAction(Icons.Outlined.Close, "Close", click = close)
            }
            Column(Modifier.fillMaxWidth().plate(Paper, 14).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label("Source Sans 3")
                LessonHeading("A little room to think", tools.fontSize)
                Text("Read one idea at a time. Clear type and comfortable spacing help you follow the steps and understand the algorithm.",
                    color = Ink, style = lessonBodyStyle(tools.fontSize, tools.spacing))
            }
            ReadingStepper("Text size", tools.fontSize, 14..24) { tools.typography(it, tools.spacing) }
            ReadingStepper("Line gap", tools.spacing, 5..15) { tools.typography(tools.fontSize, it) }
            Meta("Tap a paragraph in the lesson to highlight sentences or add a note.")
            TextButton({ tools.typography(DEFAULT_READING_SIZE, DEFAULT_READING_GAP) }) { Text("Restore defaults", color = Ink) }
        }
    }
}

@Composable internal fun ReadingStepper(name: String, value: Int, range: IntRange, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold)
        IconButton({ set(value - 1) }, enabled = value > range.first) {
            Icon(Icons.Outlined.Remove, "Decrease $name")
        }
        Text("$value", color = Ink)
        IconButton({ set(value + 1) }, enabled = value < range.last) {
            Icon(Icons.Outlined.Add, "Increase $name")
        }
    }
}

@Composable internal fun ReadingParagraph(text: AnnotatedString, tools: ReadingTools, note: ReadingMark, lessonTitle: String,
                                         modifier: Modifier = Modifier) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val ranges = remember(text) { readingSentences(text.text) }
    val marked = buildAnnotatedString {
        append(text)
        for (range in ranges) {
            if (tools[note.copy(kind = "highlight", offset = range.first)] != null)
                addStyle(SpanStyle(background = Yellow), range.first, range.last + 1)
        }
    }
    val bodyStyle = lessonBodyStyle(tools.fontSize, tools.spacing)
    Column(modifier.fillMaxWidth().clickable(onClickLabel = "Highlight or add a note") { editing = true }) {
        SelectionContainer {
            Text(marked, color = Ink, style = bodyStyle)
        }
        tools[note]?.let {
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().plate(Lavender, 12).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("Your note")
                Text(it, color = Ink, style = bodyStyle)
            }
        }
    }
    if (editing) {
        var draft by rememberSaveable { mutableStateOf(tools[note].orEmpty()) }
        Dialog({ editing = false }) {
            Column(Modifier.fillMaxWidth().plate(Cream, 20, 4).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title("Paragraph", 20, Modifier.weight(1f))
                    AskButton {
                        val highlighted = ranges.mapNotNull { range ->
                            tools[note.copy(kind="highlight",offset=range.first)]
                        }.joinToString(" ")
                        val focus = if (highlighted.isEmpty()) "" else "Focus on this passage: $highlighted\n\n"
                        HelpContext(lessonTitle,focus+text.text)
                    }
                    RoundAction(Icons.Outlined.Close, "Close", click = { editing = false })
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Meta("Tap a sentence to add or remove a highlight.")
                    ranges.forEach { range ->
                        val key = note.copy(kind = "highlight", offset = range.first)
                        val selected = tools[key] != null
                        val sentence = text.text.substring(range)
                        Text(sentence, Modifier.fillMaxWidth().plate(if (selected) Yellow else Paper, 12)
                            .clickable { tools.save(key, if (selected) null else sentence) }.padding(12.dp),
                            color = Ink, style = bodyStyle)
                    }
                    OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth(),
                        label = { Text("Paragraph note") }, minLines = 2, maxLines = 6)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (tools[note] != null) TextButton({
                        tools.save(note, null)
                        editing = false
                    }) { Text("Delete note", color = Ink) }
                    TextButton({
                        tools.save(note, draft.trim())
                        editing = false
                    }) { Text("Done", color = Ink, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable internal fun SavedReadingScreen(vm: AlgoViewModel, nav: NavHostController) {
    val saved = vm.readingTools.saved
    Column {
        TopLine(nav, "Saved reading")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = FeedPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (saved.isEmpty()) item {
                Meta("Tap a paragraph to highlight a sentence or add a note. Use the bookmark on an animation to save it here.")
            }
            vm.course.lessons.forEach { lesson ->
                val entries = saved.entries.filter { it.key.lesson == lesson.id }
                    .sortedWith(compareBy({ it.key.block }, { it.key.offset }))
                if (entries.isNotEmpty()) {
                    item { Title(lesson.title, 19) }
                    items(entries, key = { it.key.key }) { (mark, value) ->
                        val (name, icon, color) = when (mark.kind) {
                            "animation" -> Triple("Animation", Icons.Outlined.Slideshow, Mint)
                            "note" -> Triple("Note", Icons.Outlined.Edit, Lavender)
                            else -> Triple("Highlight", Icons.Outlined.Highlight, Yellow)
                        }
                        ListLink(value, name, icon, color) {
                            nav.navigate("animation/${lesson.id}/${mark.block}")
                        }
                    }
                }
            }
        }
    }
}
