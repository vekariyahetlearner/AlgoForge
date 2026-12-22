package com.algoforge.dsa

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class AlgoViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AlgoForgeApplication).repository
    internal val learning = LearningPreferences(application)
    private val codePrefs = CodeViewerPrefsStore(application)
    var codeSettings by mutableStateOf(CodeViewerSettings()); private set
    var phases by mutableStateOf<List<PhaseEntity>>(emptyList()); private set
    var patterns by mutableStateOf<List<PatternEntity>>(emptyList()); private set
    var placements by mutableStateOf<List<PlacementEntity>>(emptyList()); private set
    var modules by mutableStateOf<List<InterviewModuleEntity>>(emptyList()); private set
    var solutions by mutableStateOf<List<SolutionVersionEntity>>(emptyList()); private set
    var progress by mutableStateOf<List<ProgressEntity>>(emptyList()); private set
    var attempts by mutableStateOf<List<AttemptEntity>>(emptyList()); private set
    var bookmarks by mutableStateOf<List<BookmarkEntity>>(emptyList()); private set
    var notes by mutableStateOf<List<UserNoteEntity>>(emptyList()); private set
    private var manualRevisions by mutableStateOf<List<RevisionPlanEntity>>(emptyList())
    internal val automaticReviews get() = learning.automaticReviews
    internal val revisions get() = learningReviews(attempts,manualRevisions,automaticReviews)
    internal var learningFeedback by mutableStateOf<LearningFeedback?>(null)
    var questions by mutableStateOf<List<ChallengeQuestionEntity>>(emptyList()); private set
    var challengeAttempts by mutableStateOf<List<ChallengeAttemptEntity>>(emptyList()); private set
    var loadError by mutableStateOf<String?>(null); private set
    var imported by mutableStateOf(false); private set
    var backupMessage by mutableStateOf<String?>(null); private set

    lateinit var course: Course
        private set
    private val readingPrefs = application.getSharedPreferences("course", 0)
    var appStyle by mutableStateOf(readingPrefs.getString("appStyle","Classic").orEmpty().takeIf { it in styleChoices } ?: "Classic")
        private set
    private fun defaultMode(style: String) = when(style) { "Studio" -> "Dark"; "Pixel" -> "System"; else -> "Light" }
    var appearance by mutableStateOf(readingPrefs.getString("appearance/$appStyle",
        if(appStyle=="Classic") readingPrefs.getString("appearance","Light") else defaultMode(appStyle))
        .orEmpty().takeIf { it in themeChoices } ?: defaultMode(appStyle))
        private set
    fun chooseAppStyle(style: String) {
        require(style in styleChoices)
        if(style==appStyle) return
        readingPrefs.edit().putString("appearance/$appStyle",appearance).apply()
        appStyle=style
        appearance=readingPrefs.getString("appearance/$style",defaultMode(style)).orEmpty()
            .takeIf { it in themeChoices } ?: defaultMode(style)
        readingPrefs.edit().putString("appStyle",style).putString("appearance",appearance).apply()
    }
    fun setTheme(mode: String) {
        require(mode in themeChoices)
        appearance=mode
        readingPrefs.edit().putString("appearance",mode).putString("appearance/$appStyle",mode).apply()
    }
    var recent by mutableStateOf(readingPrefs.getString("recent", "").orEmpty())
        private set
    fun opened(route: String) {
        recent = route
        readingPrefs.edit().putString("recent", route).apply()
    }
    fun position(lesson: Reading) = readingPrefs.getInt("reader2/${lesson.id}",
        lesson.migratePosition(readingPrefs.getInt(lesson.id, 0)))
    val readingTools = ReadingTools(application)
    val leetCode = (application as AlgoForgeApplication).leetCode
    internal val updates = UpdateChecker(application)
    fun checkForUpdates() {
        viewModelScope.launch { updates.check(manual = true) }
    }
    internal val reminders = ReminderPreferences(application)
    internal val sessions = application.getSharedPreferences("study_sessions", 0)
    var onboarded by mutableStateOf(readingPrefs.getBoolean("onboarded", false))
        private set
    fun completeOnboarding() {
        onboarded = true
        readingPrefs.edit().putBoolean("onboarded", true).apply()
    }
    fun replayOnboarding() {
        onboarded = false
        readingPrefs.edit().putBoolean("onboarded", false).apply()
    }
    private fun reloadFromPrefs() {
        appStyle = readingPrefs.getString("appStyle", "Classic").orEmpty().takeIf { it in styleChoices } ?: "Classic"
        appearance = readingPrefs.getString("appearance/$appStyle",
            if (appStyle == "Classic") readingPrefs.getString("appearance", "Light") else defaultMode(appStyle))
            .orEmpty().takeIf { it in themeChoices } ?: defaultMode(appStyle)
        recent = readingPrefs.getString("recent", "").orEmpty()
        weeklyGoal = readingPrefs.getInt("weeklyGoal", 5).coerceIn(1, 7)
        onboarded = readingPrefs.getBoolean("onboarded", true)
        quizDays = sessions.getStringSet("quizDays", emptySet()).orEmpty()
        readingTools.reloadFromPrefs()
        learning.reloadFromPrefs()
        reminders.reloadFromPrefs()
        val app = getApplication<Application>()
        if (reminders.enabled) ReminderScheduler.scheduleNext(app, reminders.hour, reminders.minute)
        else ReminderScheduler.cancel(app)
    }
    var weeklyGoal by mutableStateOf(readingPrefs.getInt("weeklyGoal", 5).coerceIn(1,7))
        private set
    fun changeGoal(days: Int) {
        weeklyGoal = days.coerceIn(1,7)
        readingPrefs.edit().putInt("weeklyGoal", weeklyGoal).apply()
    }
    var quizDays by mutableStateOf(sessions.getStringSet("quizDays", emptySet()).orEmpty())
        private set
    fun completedQuiz(topic: String) {
        quizDays = quizDays + "${java.time.LocalDate.now()}/$topic"
        sessions.edit().putStringSet("quizDays", quizDays).apply()
    }
    fun readingOffset(id: String) = readingPrefs.getInt("offset/$id", 0)
    fun rememberPosition(id: String, item: Int, offset: Int) {
        readingPrefs.edit().putInt("reader2/$id", item).putInt("offset/$id", offset).apply()
    }
    private val manual = androidx.compose.runtime.derivedStateOf { progress.associate { it.problemId to it.status } }
    internal fun manualStatus(id: String) = manual.value[id]
    private val statuses = androidx.compose.runtime.derivedStateOf {
        val local = manual.value.toMutableMap()
        val accepted = leetCode.solvedSlugs
        if (imported && accepted.isNotEmpty()) course.problems.forEach { p ->
            if (p.leetCodeSlug in accepted)
                local[p.problemId] = "SOLVED"
        }
        local
    }

    init {
        if (reminders.enabled) ReminderScheduler.scheduleNext(application, reminders.hour, reminders.minute)
        viewModelScope.launch { updates.check() }
        viewModelScope.launch { repo.dao.phases().collect { phases = it } }
        viewModelScope.launch { repo.dao.patterns().collect { patterns = it } }
        viewModelScope.launch { repo.dao.placements().collect { placements = it } }
        viewModelScope.launch { repo.dao.modules().collect { modules = it } }
        viewModelScope.launch { repo.dao.solutions().collect { solutions = it } }
        viewModelScope.launch { repo.dao.progress().collect { progress = it } }
        viewModelScope.launch { repo.dao.attempts().collect { attempts = it } }
        viewModelScope.launch { repo.dao.bookmarks().collect { bookmarks = it } }
        viewModelScope.launch { repo.dao.notes().collect { notes = it } }
        viewModelScope.launch { repo.dao.revisions().collect { manualRevisions = it } }
        viewModelScope.launch { repo.dao.eligibleQuestions().collect { questions = it } }
        viewModelScope.launch { repo.dao.challengeAttempts().collect { challengeAttempts = it } }
        viewModelScope.launch { codePrefs.settings.collect { codeSettings = it } }
        viewModelScope.launch { try { course = withContext(Dispatchers.IO) { application.readCourse() }
            repo.importBundledCatalog()
            // Never interrupt returning users who already have saved state from earlier versions.
            if (!onboarded && (recent.isNotBlank() || readingTools.completedAt.isNotEmpty() ||
                readingTools.savedCount > 0 || quizDays.isNotEmpty() || leetCode.profile != null ||
                progress.isNotEmpty() || attempts.isNotEmpty())) {
                completeOnboarding()
            }
            imported = true } catch (e: Exception) { loadError = e.message ?: "Catalog import failed" } }
    }

    fun updateStatus(problemId: String, status: String, source: String = "PRACTICE", independent: Boolean = false, solutionViewed: Boolean = false, notes: String = "", hintUsed: Boolean = false) = viewModelScope.launch {
        val previous=attempts.filter { it.problemId==problemId }
        try {
            repo.setStatus(problemId,status,source,independent,solutionViewed,notes,hintUsed)
            if (status != "NOT_STARTED") {
                val event = AttemptEntity("preview",problemId,System.currentTimeMillis(),status,source,null,hintUsed,solutionViewed,independent,null,notes)
                val history = previous + event
                val evidence = recallEvidence(history)
                val manual=if (source=="REVISION") manualRevisions.filter { it.problemId!=problemId } else manualRevisions
                val next = learningReviews(history,manual,automaticReviews).firstOrNull { it.problemId==problemId && it.active }?.plannedAt
                course.problems.find { it.problemId==problemId }?.let { p ->
                    val related=completeSessionStep(if (source=="REVISION") "review" else "problem",p.id)
                    learningFeedback = LearningFeedback(if (status=="SOLVED") "Practice complete" else "Practice recorded",
                        p.title, evidence.detail, next, related)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { learningFeedback = LearningFeedback("Couldn’t save the attempt","Try again", "Your attempt has not been recorded.") }
    }
    fun bookmark(problemId: String, enabled: Boolean) = viewModelScope.launch { repo.setBookmark(problemId, enabled) }
    fun saveNote(problemId: String, text: String) = viewModelScope.launch { repo.saveNote(problemId, text) }
    fun planRevision(problemId: String, enabled: Boolean, plannedAt: Long? = null) = viewModelScope.launch { repo.planRevision(problemId, enabled, plannedAt) }
    fun recordChallenge(questionId: String, selectedPatternId: String, correct: Boolean, responseMs: Long) = viewModelScope.launch { repo.recordChallenge(questionId, selectedPatternId, correct, responseMs) }
    fun updateCodeSettings(transform: (CodeViewerSettings) -> CodeViewerSettings) = viewModelScope.launch { codePrefs.update(transform) }
    fun exportBackup(uri: Uri) = viewModelScope.launch { try { repo.exportBackup(uri); backupMessage = "Backup exported" } catch (e: Exception) { backupMessage = "Backup failed: ${e.message}" } }
    fun restoreBackup(uri: Uri) = viewModelScope.launch {
        try {
            val v = repo.restoreBackup(uri)
            if (v == 2) reloadFromPrefs()
            backupMessage = if (v == 2) "Full backup restored" else "Practice backup restored"
        } catch (e: Exception) { backupMessage = "Restore failed: ${e.message}" }
    }

    fun statusOf(problemId: String): String = statuses.value[problemId] ?: "NOT_STARTED"
    fun solvedCount(items: List<PlacementEntity>): Int = items.count { statusOf(it.problemId) == "SOLVED" }
    fun mastery(patternId: String): MasteryAssessment {
        val ids = (patterns.filter { it.parentId == patternId }.map { it.id } + patternId).toSet()
        return assessMastery(patternId, ids, placements, attempts, questions, challengeAttempts)
    }
}
