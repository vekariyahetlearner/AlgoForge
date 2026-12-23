package com.algoforge.dsa

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.openUrlInBrowser
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState

internal enum class HelpMode(val label: String, val instruction: String) {
    Explain("Explain simply", "Explain the intuition step by step for a beginner. Use one small example."),
    Example("Example", "Walk me through a concrete example, showing what changes at each step."),
    Analogy("Analogy", "Give a real-world analogy and explain where it stops working."),
    Quiz("Quiz me", "Ask one short question at a time and wait for my answer before giving feedback."),
    Hint("Hint only", "Give one small hint. Do not reveal the solution, code or final answer."),
    Trace("Dry run", "Dry-run the supplied C++ on the example. Show how key variables change at each step."),
    Costs("Complexity", "Derive the time and auxiliary space complexity of this C++ code. Explain each term."),
    Improve("Optimize", "Can this C++ solution be improved? Compare trade-offs and explain why."),
    Socratic("Socratic", "Guide me with one question at a time. Wait for my reply. Do not reveal the solution or code."),
}

internal data class HelpContext(val title: String, val details: String, val solution: String = "") {
    val modes get() = if (solution.isEmpty())
        listOf(HelpMode.Explain, HelpMode.Example, HelpMode.Analogy, HelpMode.Quiz, HelpMode.Socratic)
    else listOf(HelpMode.Explain, HelpMode.Hint, HelpMode.Trace, HelpMode.Costs, HelpMode.Improve, HelpMode.Socratic)

    fun prompt(mode: HelpMode, question: String) = buildString {
        appendLine("Be my data structures and algorithms tutor. ${mode.instruction}")
        if (question.isNotBlank()) appendLine("Focus on my question: ${question.trim()}")
        appendLine()
        appendLine(title)
        append(details.trim())
        if (solution.isNotBlank() && mode != HelpMode.Hint && mode != HelpMode.Socratic) {
            append("\n\n")
            append(solution)
        }
    }
}

internal fun problemHelp(p: Exercise, statement: Statement, approach: Approach, example: Int): HelpContext {
    val details = buildString {
        appendLine(statement.intro)
        statement.examples.getOrNull(example)?.let { selected ->
            appendLine("Example")
            selected.fields.forEach { field ->
                appendLine(listOf(field.kind, field.key, field.value).filter(String::isNotBlank).joinToString(" "))
            }
            if (selected.explanation.isNotBlank()) appendLine(selected.explanation)
        }
        if (statement.constraints.isNotEmpty()) appendLine(statement.constraints.joinToString("\n", "Constraints\n"))
        if (statement.followUp.isNotBlank()) appendLine(statement.followUp)
    }
    val solution = buildString {
        appendLine(approach.title)
        approach.code.forEach { appendLine("```cpp\n${it.text}\n```") }
        approach.costs.forEach { appendLine(it.text) }
    }
    return HelpContext(p.title, details, solution.trimEnd())
}

internal fun lessonHelp(lesson: Reading, chapter: String, blocks: List<Block>, focus: Int): HelpContext {
    val excerpt = blocks.subList((focus - 2).coerceAtLeast(0), (focus + 7).coerceAtMost(blocks.size))
        .mapNotNull { block ->
            when (block.type) {
                "figure" -> block.label
                "table" -> block.rows.joinToString("\n") { it.joinToString(" | ") }
                "link", "section" -> null
                else -> block.text
            }
        }.joinToString("\n").take(6000)
    return HelpContext(lesson.title, "${lesson.topic} · $chapter\n$excerpt")
}

@Composable
internal fun AskButton(beforeOpen: () -> Unit = {}, build: () -> HelpContext) {
    var help by remember { mutableStateOf<HelpContext?>(null) }
    IconButton({ beforeOpen(); help = build() }, Modifier.size(34.dp)) {
        Box(Modifier.size(32.dp).plate(Lavender, 9), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_chatgpt), "Ask ChatGPT", Modifier.size(18.dp), tint = Ink)
        }
    }
    help?.let { AskSheet(it) { help = null } }
}

private fun Context.openChatGptSplit(text: String): String? {
    if (text.isBlank()) return "Enter a prompt first."
    if (text.length > 100_000) return "Shorten the prompt to under 100,000 characters."
    val app = applicationContext as? AlgoForgeApplication
    if (app != null) {
        app.browser.openChatGpt(text)
        return null
    }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AlgoForge question", text))
    return if (openUrlInBrowser("https://chatgpt.com/")) null
    else "Prompt copied to clipboard. Open chatgpt.com in your browser and paste it."
}

private fun Context.copyAndOpenExternalChatGpt(text: String): String? {
    if (text.isBlank()) return "Enter a prompt first."
    if (text.length > 100_000) return "Shorten the prompt to under 100,000 characters."
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AlgoForge question", text))
    return if (openUrlInBrowser("https://chatgpt.com/")) null
    else "Prompt copied to clipboard. Open chatgpt.com in your browser and paste it."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AskSheet(help: HelpContext, dismiss: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(HelpMode.Explain) }
    var question by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val preview = draft

    // Render inside a native floating DialogWindow so heavyweight Chromium never clips or covers it.
    DialogWindow(
        onCloseRequest = dismiss,
        title = if (preview == null) "Ask ChatGPT" else "Review Prompt",
        state = rememberDialogState(
            size = DpSize(540.dp, 540.dp),
            position = WindowPosition.Aligned(Alignment.Center),
        ),
        resizable = true,
    ) {
        Surface(Modifier.fillMaxSize(), color = Cream, contentColor = Ink) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = FeedGap,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(if (preview == null) "Ask ChatGPT" else "Review prompt", 20, Modifier.weight(1f))
                    RoundAction(Icons.Outlined.Close, "Close", click = dismiss)
                }
                if (preview == null) {
                    Column(Modifier.fillMaxWidth().plate(Mint, 10, 2).padding(12.dp)) {
                        Label("About")
                        Title(help.title, 16)
                        if (help.solution.isNotEmpty()) {
                            Meta(
                                if (mode == HelpMode.Hint || mode == HelpMode.Socratic) "Problem only · Solution hidden"
                                else "Includes C++ · ${help.solution.substringBefore('\n')}",
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        help.modes.forEach { choice ->
                            Text(
                                choice.label,
                                Modifier.plate(if (choice == mode) Yellow else Paper, 9)
                                    .semantics { selected = choice == mode }.clickable { mode = choice }
                                    .padding(horizontal = 11.dp, vertical = 8.dp),
                                color = if (choice == mode && (AppStyle == ForgeStyle.CLASSIC || AppStyle == ForgeStyle.STUDIO)) DayColors.ink else Ink,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                    OutlinedTextField(
                        question, { question = it }, Modifier.fillMaxWidth(),
                        label = { Text("Your question (optional)") }, minLines = 3, maxLines = 5,
                    )
                    ForgeButton("Preview prompt", { draft = help.prompt(mode, question) }, fullWidth = true)
                } else {
                    OutlinedTextField(
                        preview, { draft = it }, Modifier.fillMaxWidth(), minLines = 7, maxLines = 13,
                        label = { Text("Edit before sending") },
                    )
                    Meta("Opens ChatGPT in the in-app browser pane and fills/copies your prompt.")
                    status?.let { Text(it, Modifier.plate(Coral, 9).padding(10.dp)) }
                    ForgeButton(
                        "Open in ChatGPT",
                        {
                            val err = context.openChatGptSplit(preview)
                            if (err == null) dismiss() else status = err
                        },
                        fullWidth = true,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton({ draft = null; status = null }) { Text("Back to options") }
                        TextButton({
                            val err = context.copyAndOpenExternalChatGpt(preview)
                            status = err ?: "Copied and opened in external browser."
                        }) { Text("External browser") }
                    }
                }
            }
        }
    }
}
