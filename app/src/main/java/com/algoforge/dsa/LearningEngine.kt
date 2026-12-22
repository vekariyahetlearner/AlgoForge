package com.algoforge.dsa

import java.time.LocalDate
import java.time.ZoneId

internal const val LEARNING_DAY = 86_400_000L
internal val AttemptEntity.unassisted get() = outcome == "SOLVED" && independentlySolved && !hintUsed && !solutionViewed

internal data class RecallEvidence(val label: String, val detail: String)
internal fun recallEvidence(history: List<AttemptEntity>): RecallEvidence {
    val ordered = history.sortedBy { it.at }
    val last = ordered.lastOrNull() ?: return RecallEvidence("Not assessed", "Log an attempt to track independence and recall.")
    if (last.outcome != "SOLVED") return RecallEvidence("Practising", "The latest attempt needs another pass.")
    if (!last.unassisted) return RecallEvidence("With help", "Solved with a hint or walkthrough. Try recalling it later.")
    val earlier = ordered.dropLast(1).lastOrNull()
    return if (last.source == "REVISION" && earlier?.unassisted == true && last.at - earlier.at >= 3 * LEARNING_DAY)
        RecallEvidence("Retained", "Recalled independently at least three days after an earlier independent solve.")
    else RecallEvidence("Independent", "Solved without hints or viewing the walkthrough or code.")
}

internal fun automaticReview(history: List<AttemptEntity>): RevisionPlanEntity? {
    val sorted = history.filter { it.outcome != "NOT_STARTED" }.sortedBy { it.at }
    val last = sorted.lastOrNull() ?: return null
    var spacedSuccesses = 0
    sorted.forEachIndexed { i, a ->
        if (!a.unassisted) spacedSuccesses = 0
        else if (a.source == "REVISION" && i > 0 && sorted[i-1].unassisted && a.at-sorted[i-1].at >= LEARNING_DAY)
            spacedSuccesses++
    }
    val days = if (!last.unassisted) 1 else listOf(3,7,21,45)[spacedSuccesses.coerceAtMost(3)]
    return RevisionPlanEntity(last.problemId,last.at + days * LEARNING_DAY,true)
}

internal fun learningReviews(attempts: List<AttemptEntity>, manual: List<RevisionPlanEntity>, automatic: Boolean): List<RevisionPlanEntity> {
    val overrides = manual.associateBy { it.problemId }
    val computed = if (automatic) attempts.groupBy { it.problemId }.values.mapNotNull(::automaticReview)
        .filter { it.problemId !in overrides } else emptyList()
    return manual + computed
}

internal data class LearningPick(val problem: Exercise, val reason: String)
internal fun learningPicks(course: Course, attempts: List<AttemptEntity>, completed: Set<String>, recent: String,
                          excluded: Set<String>, status: (String) -> String): List<LearningPick> {
    val completedLessons = completed.map { it.substringBefore('/') }.toSet()
    val studied = course.lessons.filter { it.id in completedLessons }.map { it.topic }.toSet()
    val lastId = recent.substringAfter('/').substringBefore('?')
    val recentTopic = course.readings[lastId]?.topic ?: course.exercises[lastId]?.topic
    val history = attempts.groupBy { it.problemId }
    val independent = course.problems.filter { p -> history[p.problemId]?.any { it.unassisted } == true }
    val knownTopics = studied + independent.map { it.topic }
    val candidates = course.problems.filter { it.problemId !in excluded && status(it.problemId) != "SOLVED" }
    if (candidates.isEmpty()) return emptyList()
    val familiar = candidates.filter { it.topic in knownTopics || it.topic == recentTopic }
    val ready = familiar.filter { p -> p.level=="Easy" ||
        (p.level=="Medium" && (p.topic in studied || independent.count { it.topic==p.topic }>=2)) ||
        (p.level=="Hard" && independent.count { it.topic==p.topic && it.level=="Medium" }>=3) }
    val pool = ready.ifEmpty { candidates.filter { it.level == "Easy" }.ifEmpty { candidates.filter { it.level=="Medium" }.ifEmpty { candidates } } }
    return pool.sortedWith(compareBy<Exercise> { status(it.problemId) != "ATTEMPTING" }
        .thenBy { it.topic != recentTopic }
        .thenBy { p -> when(p.level) { "Easy" -> 0; "Medium" -> if (independent.count { it.topic==p.topic } >= 2) 0 else 1; else -> 2 } }
        .thenBy { it.number }).take(3).map { p ->
        LearningPick(p,when {
            status(p.problemId) == "ATTEMPTING" -> "Continue your unfinished attempt"
            p.topic in studied -> "Practice a topic you have studied"
            p.topic == recentTopic -> "Build on your latest lesson or problem"
            p.topic in knownTopics -> "Strengthen a familiar pattern"
            else -> if(p.level=="Easy") "An accessible starting point in the study path" else "The next unsolved problem in your study path"
        })
    }
}

internal data class LearningStep(val kind: String, val target: String, val title: String,
                                val reason: String, val minutes: Int, val block: Int = 0) {
    val key get() = "$kind/$target/$block"
}
internal data class LearningSession(val id: String, val day: String, val review: Boolean,
                                   val steps: List<LearningStep>, val completed: Set<String> = emptySet(), val started: Set<String> = emptySet()) {
    val next get() = steps.firstOrNull { it.key !in completed }
    val finished get() = steps.isNotEmpty() && next == null
    val minutes get() = steps.filter { it.key !in completed }.sumOf { it.minutes }
    fun complete(kind: String, target: String, block: Int = 0): LearningSession {
        val step = next ?: return this
        return if (step.kind == kind && step.target == target && (kind != "lesson" || step.block == block))
            copy(completed = completed + step.key) else this
    }
}

internal fun reviewDate(at: Long): String = java.time.Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    .toLocalDate().let { if (it == LocalDate.now().plusDays(1)) "tomorrow" else it.format(java.time.format.DateTimeFormatter.ofPattern("MMM d")) }

internal fun problemTab(saved: String?): String = when(saved) {
    "Explain", "Steps", "Walkthrough" -> "Walkthrough"
    "C++", "Code" -> "Code"
    else -> "Problem"
}
