package com.algoforge.dsa

data class MasteryAssessment(val level: String, val explanation: String)

/** A conservative, deterministic rubric. Missing recognition evidence caps the level at Practising. */
fun assessMastery(
    patternId: String,
    patternIds: Set<String>,
    placements: List<PlacementEntity>,
    attempts: List<AttemptEntity>,
    questions: List<ChallengeQuestionEntity>,
    challengeAttempts: List<ChallengeAttemptEntity>,
    now: Long = System.currentTimeMillis()
): MasteryAssessment {
    val assigned = placements.filter { it.patternId in patternIds }
    if (assigned.isEmpty()) return MasteryAssessment("Not yet assessed", "This pattern has no coding placements to assess.")
    val problemIds = assigned.map { it.problemId }.toSet()
    val relevant = attempts.filter { it.problemId in problemIds }
    val independentIds = relevant.filter { it.outcome == "SOLVED" && it.independentlySolved && !it.solutionViewed && !it.hintUsed }.map { it.problemId }.toSet()
    val independent = independentIds.size
    val revisionSuccess = relevant.groupBy { it.problemId }.values.sumOf { history ->
        history.sortedBy { it.at }.zipWithNext().count { (prior,review) ->
            prior.unassisted && review.unassisted && review.source=="REVISION" && review.at-prior.at>=LEARNING_DAY
        }
    }
    val relevantQuestionIds = questions.filter { it.primaryPatternId == patternId || it.primaryPatternId in patternIds }.map { it.id }.toSet()
    val recognition = challengeAttempts.filter { it.questionId in relevantQuestionIds }
    val correct = recognition.count { it.correct }
    val accuracy = if (recognition.isEmpty()) 0.0 else correct.toDouble() / recognition.size
    val recent = relevant.any { it.at >= now - 90L * 24 * 60 * 60 * 1000 } || recognition.any { it.at >= now - 90L * 24 * 60 * 60 * 1000 }
    val covered = assigned.filter { it.problemId in independentIds }.map { it.patternId }.toSet().size
    val breadthNeeded = if (patternIds.size > 1) minOf(2, patternIds.size - 1) else 1
    val breadth = covered >= breadthNeeded
    val description = "$independent unassisted problems solved of ${problemIds.size} assigned; $revisionSuccess unassisted revisions; $correct/${recognition.size} recognition answers correct; $covered variation groups covered."
    val level = when {
        independent >= minOf(8, problemIds.size) && breadth && revisionSuccess >= 3 && recognition.size >= 8 && accuracy >= .85 && recent -> "Mastered"
        independent >= minOf(5, problemIds.size) && breadth && revisionSuccess >= 2 && recognition.size >= 5 && accuracy >= .70 && recent -> "Proficient"
        independent >= minOf(3, problemIds.size) && breadth && revisionSuccess >= 1 && recognition.size >= 3 && accuracy >= .50 && recent -> "Developing"
        independent >= 1 -> "Practising"
        relevant.isNotEmpty() || recognition.isNotEmpty() -> "Learning"
        else -> "Not yet assessed"
    }
    val caveat = if (recognition.isEmpty()) " Recognition evidence is not available yet; higher levels require verified challenge questions." else " Difficulty coverage is excluded until official difficulties are verified."
    return MasteryAssessment(level, description + caveat)
}
