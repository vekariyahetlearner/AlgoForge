package com.algoforge.dsa

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Exercise(
    val number: Int, val id: String, val problemId: String, val topic: String, val group: String,
    val title: String, val level: String, val phase: String, val pattern: String,
    val leetcode: String,
)
data class Demo(val lessonId: String, val title: String, val block: Int, val frames: Int)
data class Reading(val id: String, val title: String, val topic: String, val players: List<Demo>,
                   val oldPosters: List<Int>) {
    val decks get() = players.size
    fun migratePosition(position: Int) = position - oldPosters.count { it < position }
}
data class Topic(val name: String, val phase: String, val lessons: List<Reading>, val problems: List<Exercise>)
data class Course(val problems: List<Exercise>, val lessons: List<Reading>) {
    val topics = (lessons.takeWhile { it.topic != problems.first().topic }.map { it.topic } + problems.map { it.topic } + lessons.last().topic)
        .distinct().map { name ->
            val set = problems.filter { it.topic == name }
            Topic(name, set.firstOrNull()?.phase ?: if (name == "Interview Skills") "phase8" else "intro",
                lessons.filter { it.topic == name }, set)
        }
    val demos = lessons.flatMap { it.players }
    val exercises = problems.associateBy { it.id }
    val readings = lessons.associateBy { it.id }
    fun title(route: String): String? {
        val id = route.substringAfter('/')
        return when (route.substringBefore('/')) {
            "article" -> readings[id]?.title
            "problem" -> exercises[id]?.title
            else -> null
        }
    }
}

private fun JSONArray.text(index: Int): String =
    if (index < 0 || index >= length() || isNull(index)) "" else get(index).toString()

private fun JSONObject.text(key: String): String =
    if (!has(key) || isNull(key)) "" else get(key).toString()

private fun Context.courseData(id: String) = assets.open("course/$id.json").bufferedReader().use { it.readText() }

fun Context.readCourse(): Course {
    val root = JSONObject(courseData("index"))
    fun <T> records(name: String, parse: JSONObject.() -> T): List<T> {
        val a = root.getJSONArray(name)
        return List(a.length()) { a.getJSONObject(it).parse() }
    }
    return Course(records("problems") {
        Exercise(getInt("number"), text("id"), text("problemId"), text("topic"),
            text("group"), text("title"), text("level"), text("phase"),
            text("pattern"), text("leetcode"))
    }, records("articles") {
        val id = text("id")
        val players = getJSONArray("players")
        val posters = getJSONArray("oldPosters")
        Reading(id, text("title"), text("topic"), List(players.length()) { i ->
            with(players.getJSONObject(i)) { Demo(id, text("title"), getInt("block"), getInt("frames")) }
        }, List(posters.length()) { posters.getInt(it) })
    })
}

data class ExampleField(val kind: String, val key: String, val value: String)
data class StudioExample(val fields: List<ExampleField>, val explanation: String)
data class Statement(val intro: String, val examples: List<StudioExample>, val constraints: List<String>,
                     val followUp: String, val hints: List<String>)

private fun JSONObject.statement(): Statement {
    val examples = getJSONArray("examples")
    val tail = text("tail").removePrefix("Constraints:").trim().replace('\u00A0', ' ')
    val parts = tail.split(Regex("(?i)\n+Follow[ -]?up:?"), limit = 2)
    return Statement(text("intro"), List(examples.length()) { i ->
        val example = examples.getJSONObject(i)
        val fields = example.getJSONArray("fields")
        StudioExample(List(fields.length()) { j ->
            val f = fields.getJSONArray(j)
            ExampleField(f.text(0), f.text(1), f.text(2))
        }, example.text("more").removePrefix("Explanation:").trim())
    }, parts[0].lines().filter { it.isNotBlank() }, parts.getOrNull(1).orEmpty().trim(), getJSONArray("hints").strings())
}

data class Block(val type: String, val text: String, val label: String = "",
                 val rows: List<List<String>> = emptyList(), val captions: List<String> = emptyList(),
                 val statement: Statement? = null, val firstStep: Int = 1, val aspect: Float = 2f)

private fun JSONArray.strings() = List(length()) { text(it) }

fun Context.readBlocks(id: String): List<Block> {
    val data = JSONArray(courseData(id))
    return List(data.length()) { i ->
        val b = data.getJSONArray(i)
        val kind = b.text(0)
        when (kind) {
            "problem" -> Block(kind, "", statement = b.getJSONObject(1).statement())
            "solution" -> {
                require(b.text(2) == "C++") { "Only C++ implementations are supported" }
                Block(kind, b.text(1), "C++")
            }
            "table" -> {
                val rows = b.getJSONArray(1)
                Block(kind, "", rows = List(rows.length()) { rows.getJSONArray(it).strings() })
            }
            "deck" -> Block(kind, b.text(1), b.text(2), captions = b.getJSONArray(3).strings(), firstStep = b.getInt(4), aspect = b.getDouble(5).toFloat())
            else -> Block(kind, b.text(1), b.text(2))
        }
    }
}

@Composable
internal fun lessonBlocks(id: String): List<Block>? {
    val context = LocalContext.current
    return produceState<List<Block>?>(null, id) {
        value = withContext(Dispatchers.IO) { context.readBlocks(id) }
    }.value
}
