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

private fun Context.courseData(id: String) = assets.open("course/$id.json").bufferedReader().use { it.readText() }

fun Context.readCourse(): Course {
    val root = JSONObject(courseData("index"))
    fun <T> records(name: String, parse: JSONObject.() -> T): List<T> {
        val a = root.getJSONArray(name)
        return List(a.length()) { a.getJSONObject(it).parse() }
    }
    return Course(records("problems") {
        Exercise(getInt("number"), getString("id"), getString("problemId"), getString("topic"),
            getString("group"), getString("title"), getString("level"), getString("phase"),
            getString("pattern"), getString("leetcode"))
    }, records("articles") {
        val id = getString("id")
        val players = getJSONArray("players")
        val posters = getJSONArray("oldPosters")
        Reading(id, getString("title"), getString("topic"), List(players.length()) { i ->
            with(players.getJSONObject(i)) { Demo(id, getString("title"), getInt("block"), getInt("frames")) }
        }, List(posters.length()) { posters.getInt(it) })
    })
}

data class ExampleField(val kind: String, val key: String, val value: String)
data class StudioExample(val fields: List<ExampleField>, val explanation: String)
data class Statement(val intro: String, val examples: List<StudioExample>, val constraints: List<String>,
                     val followUp: String, val hints: List<String>)

private fun JSONObject.statement(): Statement {
    val examples = getJSONArray("examples")
    val tail = getString("tail").removePrefix("Constraints:").trim().replace(' ',' ')
    val parts = tail.split(Regex("(?i)\n+Follow[ -]?up:?"), limit=2)
    return Statement(getString("intro"), List(examples.length()) { i ->
        val example = examples.getJSONObject(i)
        val fields = example.getJSONArray("fields")
        StudioExample(List(fields.length()) { j ->
            val f = fields.getJSONArray(j)
            ExampleField(f.getString(0), f.getString(1), f.getString(2))
        }, example.getString("more").removePrefix("Explanation:").trim())
    }, parts[0].lines().filter { it.isNotBlank() }, parts.getOrNull(1).orEmpty().trim(), getJSONArray("hints").strings())
}

data class Block(val type: String, val text: String, val label: String = "",
                 val rows: List<List<String>> = emptyList(), val captions: List<String> = emptyList(),
                 val statement: Statement? = null, val firstStep: Int = 1, val aspect: Float = 2f)

private fun JSONArray.strings() = List(length()) { getString(it) }

fun Context.readBlocks(id: String): List<Block> {
    val data = JSONArray(courseData(id))
    return List(data.length()) { i ->
        val b = data.getJSONArray(i)
        val kind = b.getString(0)
        when (kind) {
            "problem" -> Block(kind, "", statement=b.getJSONObject(1).statement())
            "solution" -> {
                require(b.getString(2) == "C++") { "Only C++ implementations are supported" }
                Block(kind, b.getString(1), "C++")
            }
            "table" -> {
                val rows = b.getJSONArray(1)
                Block(kind, "", rows = List(rows.length()) { rows.getJSONArray(it).strings() })
            }
            "deck" -> Block(kind, b.getString(1), b.getString(2), captions = b.getJSONArray(3).strings(), firstStep = b.getInt(4), aspect = b.getDouble(5).toFloat())
            else -> Block(kind, b.getString(1), b.optString(2))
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
