package com.algoforge.dsa

import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

internal data class LearningFeedback(val title: String, val subject: String, val detail: String,
                                     val nextReview: Long? = null, val sessionRelated: Boolean = false)
internal class LearningPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("learning_v1",Context.MODE_PRIVATE)
    var automaticReviews by mutableStateOf(prefs.getBoolean("automaticReviews",true))
        private set
    var session by mutableStateOf(decode(prefs.getString("session",null)))
        private set
    fun reloadFromPrefs() {
        automaticReviews = prefs.getBoolean("automaticReviews", true)
        session = decode(prefs.getString("session", null))
    }
    fun automatic(enabled: Boolean) {
        automaticReviews=enabled
        prefs.edit().putBoolean("automaticReviews",enabled).apply()
    }
    fun save(value: LearningSession) {
        session=value
        prefs.edit().putString("session",encode(value)).apply()
    }
    companion object {
        internal fun encode(s: LearningSession): String = JSONObject().put("id",s.id).put("day",s.day).put("review",s.review)
            .put("completed",JSONArray(s.completed)).put("started",JSONArray(s.started))
            .put("steps",JSONArray(s.steps.map { step -> JSONObject().put("kind",step.kind).put("target",step.target)
                .put("title",step.title).put("reason",step.reason).put("minutes",step.minutes).put("block",step.block) })).toString()
        internal fun decode(raw: String?): LearningSession? = runCatching {
            val root=JSONObject(raw ?: return null)
            val rows=root.getJSONArray("steps")
            require(rows.length() in 1..3)
            val steps=List(rows.length()) { i -> rows.getJSONObject(i).let {
                LearningStep(it.getString("kind"),it.getString("target"),it.getString("title"),it.getString("reason"),it.getInt("minutes"),it.optInt("block"))
            } }
            require(steps.all { it.kind in setOf("lesson","problem","review") && it.target.matches(Regex("[A-Za-z0-9_-]+")) && it.block>=0 && it.minutes in 1..60 })
            fun keys(name: String): Set<String> = root.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty()
            val valid=steps.map { it.key }.toSet()
            LearningSession(root.getString("id"),root.getString("day"),root.getBoolean("review"),steps,keys("completed").intersect(valid),keys("started").intersect(valid))
        }.getOrNull()
    }
}

internal fun AlgoViewModel.completeSessionStep(kind: String, target: String, block: Int = 0): Boolean {
    val current=learning.session ?: return false
    val updated=current.complete(kind,target,block)
    if (updated==current) return false
    learning.save(updated)
    return true
}

internal fun AlgoViewModel.completeLearningChapter(lesson: Reading, start: Int, name: String) {
    val id="${lesson.id}/$start"
    readingTools.toggleChapter(id)
    if (id in readingTools.completedAt) {
        val related=completeSessionStep("lesson",lesson.id,start)
        if (related) learningFeedback=LearningFeedback("Chapter complete",name,"You finished this chapter of ${lesson.title}.",sessionRelated=true)
    }
}

internal fun AlgoViewModel.currentPicks(): List<LearningPick> = learningPicks(course,attempts,readingTools.completedAt.keys,recent,
    pendingIds(revisions,progress.filter { it.status=="REVISIT" }.map { it.problemId },System.currentTimeMillis()),::statusOf)

internal fun AlgoViewModel.dueProblems(now: Long = System.currentTimeMillis()): List<Exercise> {
    val due=pendingIds(revisions,progress.filter { it.status=="REVISIT" }.map { it.problemId },now)
    val dates=revisions.associate { it.problemId to (it.plannedAt ?: 0) }
    return course.problems.filter { it.problemId in due }.sortedWith(compareBy<Exercise> { dates[it.problemId] ?: 0 }.thenBy { it.number })
}

internal fun AlgoViewModel.startLearningSession(review: Boolean = false, ready: () -> Unit) = viewModelScope.launch {
    val existing=learning.session
    if (existing!=null && !existing.finished) { ready(); return@launch }
    if (existing?.finished==true && existing.day==LocalDate.now().toString() && existing.review==review) { ready(); return@launch }
    try {
    val app=getApplication<android.app.Application>()
    val due=dueProblems().take(3)
    val picks=currentPicks()
    val steps=mutableListOf<LearningStep>()
    if (review) due.forEach { p -> steps+=LearningStep("review",p.id,p.title,reviewReason(p.problemId),8) }
    else {
        val recentId=recent.substringAfter('/').substringBefore('?')
        val preferred=course.readings[recentId]?.topic ?: course.exercises[recentId]?.topic ?: picks.firstOrNull()?.problem?.topic
        val lessons=course.lessons.sortedWith(compareBy<Reading> { it.id!=recentId }.thenBy { it.topic!=preferred })
        val chapter=withContext(Dispatchers.IO) {
            lessons.firstNotNullOfOrNull { lesson ->
                val blocks=app.readBlocks(lesson.id)
                val sections=chapters(blocks)
                val first=sections.firstOrNull()
                val introWords=if(first!=null) blocks.subList(first.start,first.end).sumOf { it.text.split(Regex("\\s+")).size } else 0
                val concepts=if (sections.size>1 && first?.name=="Overview" && introWords<120) sections.drop(1) else sections
                concepts.firstOrNull { "${lesson.id}/${it.start}" !in readingTools.completedAt }?.let { lesson to it }
            }
        }
        chapter?.let { (lesson,c) -> steps+=LearningStep("lesson",lesson.id,c.name,"One chapter from ${lesson.title}",5,c.start) }
        picks.firstOrNull()?.let { pick -> steps+=LearningStep("problem",pick.problem.id,pick.problem.title,pick.reason,
            if (pick.problem.level=="Easy") 10 else 20) }
        due.firstOrNull { p -> steps.none { it.target==p.id } }?.let { p -> steps+=LearningStep("review",p.id,p.title,reviewReason(p.problemId),8) }
    }
    if (steps.isNotEmpty()) learning.save(LearningSession(UUID.randomUUID().toString(),LocalDate.now().toString(),review,steps))
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
    catch (e: Exception) {
        learningFeedback=LearningFeedback("Couldn’t prepare the session","Try again","Your existing progress has been saved. You can still open lessons and problems from the study path.")
    }
    ready()
}

internal fun AlgoViewModel.reviewReason(problemId: String): String {
    if (revisions.any { it.problemId==problemId && it.active } && attempts.none { it.problemId==problemId }) return "A revision you scheduled"
    val last=attempts.filter { it.problemId==problemId }.maxByOrNull { it.at }
    return when {
        last==null -> "You marked this problem to revisit"
        last.outcome!="SOLVED" -> "Retry after an unfinished attempt"
        !last.unassisted -> "Recall check after using help"
        else -> "Check what you remember from an independent solve"
    }
}
