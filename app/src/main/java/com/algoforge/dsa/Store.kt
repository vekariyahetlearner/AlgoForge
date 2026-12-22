package com.algoforge.dsa

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

@Entity(tableName = "phase", indices = [Index(value = ["number"], unique = true)])
data class PhaseEntity(@PrimaryKey val id: String, val number: Int, val name: String)

@Entity(tableName = "pattern", foreignKeys = [ForeignKey(entity = PhaseEntity::class, parentColumns = ["id"], childColumns = ["phaseId"]), ForeignKey(entity = PatternEntity::class, parentColumns = ["id"], childColumns = ["parentId"])], indices = [Index("phaseId"), Index("parentId")])
data class PatternEntity(@PrimaryKey val id: String, val phaseId: String, val parentId: String?, val name: String, val sourceNumber: Int, val sortOrder: Int, val guide: String, val status: String)

@Entity(tableName = "problem")
data class ProblemEntity(@PrimaryKey val id: String, val identityStatus: String = "UNVERIFIED", val platformId: String? = null)

@Entity(tableName = "placement", foreignKeys = [ForeignKey(entity = PhaseEntity::class, parentColumns = ["id"], childColumns = ["phaseId"]), ForeignKey(entity = PatternEntity::class, parentColumns = ["id"], childColumns = ["patternId"]), ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])], indices = [Index("phaseId"), Index("patternId"), Index("problemId"), Index("title")])
data class PlacementEntity(@PrimaryKey val id: String, val phaseId: String, val patternId: String, val problemId: String, val sortOrder: Int, val title: String, val contentStatus: String, val summary: String, val body: String, val officialUrl: String, val difficulty: String, val identityStatus: String = "UNVERIFIED", val platformId: String = "")

@Entity(tableName = "interview_module", foreignKeys = [ForeignKey(entity = PhaseEntity::class, parentColumns = ["id"], childColumns = ["phaseId"])], indices = [Index("phaseId")])
data class InterviewModuleEntity(@PrimaryKey val id: String, val phaseId: String, val sectionNumber: Int, val sortOrder: Int, val title: String, val body: String, val status: String)

@Entity(tableName = "solution_version", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])], indices = [Index(value = ["problemId", "version"], unique = true)])
data class SolutionVersionEntity(@PrimaryKey val id: String, val problemId: String, val version: Int, val status: String, val evidence: String, val code: String, val body: String)

@Entity(tableName = "progress", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])])
data class ProgressEntity(@PrimaryKey val problemId: String, val status: String, val updatedAt: Long)

@Entity(tableName = "attempt", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])], indices = [Index("problemId"), Index("at")])
data class AttemptEntity(@PrimaryKey val id: String, val problemId: String, val at: Long, val outcome: String, val source: String, val durationMinutes: Int?, val hintUsed: Boolean, val solutionViewed: Boolean, val independentlySolved: Boolean, val confidence: Int?, val notes: String)

@Entity(tableName = "bookmark", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])])
data class BookmarkEntity(@PrimaryKey val problemId: String, val at: Long)

@Entity(tableName = "user_note", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])])
data class UserNoteEntity(@PrimaryKey val problemId: String, val text: String, val updatedAt: Long)

@Entity(tableName = "revision_plan", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"])])
data class RevisionPlanEntity(@PrimaryKey val problemId: String, val plannedAt: Long?, val active: Boolean)

@Entity(tableName = "challenge_question", foreignKeys = [ForeignKey(entity = ProblemEntity::class, parentColumns = ["id"], childColumns = ["problemId"]), ForeignKey(entity = PatternEntity::class, parentColumns = ["id"], childColumns = ["primaryPatternId"])], indices = [Index("problemId"), Index("primaryPatternId")])
data class ChallengeQuestionEntity(@PrimaryKey val id: String, val problemId: String, val summary: String, val primaryPatternId: String, val acceptedPatternIds: String, val explanation: String, val verified: Boolean)

@Entity(tableName = "challenge_attempt", foreignKeys = [ForeignKey(entity = ChallengeQuestionEntity::class, parentColumns = ["id"], childColumns = ["questionId"]), ForeignKey(entity = PatternEntity::class, parentColumns = ["id"], childColumns = ["selectedPatternId"])], indices = [Index("questionId"), Index("selectedPatternId"), Index("at")])
data class ChallengeAttemptEntity(@PrimaryKey val id: String, val questionId: String, val selectedPatternId: String, val correct: Boolean, val responseMs: Long, val at: Long, val explanationViewed: Boolean)

@Entity(tableName = "import_ledger")
data class ImportLedgerEntity(@PrimaryKey val sourceHash: String, val importedAt: Long, val placementCount: Int)

@Dao interface CatalogDao {
    @Query("SELECT * FROM phase ORDER BY number") fun phases(): Flow<List<PhaseEntity>>
    @Query("SELECT * FROM pattern ORDER BY phaseId, sourceNumber, sortOrder") fun patterns(): Flow<List<PatternEntity>>
    @Query("SELECT * FROM placement ORDER BY phaseId, id") fun placements(): Flow<List<PlacementEntity>>
    @Query("SELECT * FROM interview_module ORDER BY sortOrder") fun modules(): Flow<List<InterviewModuleEntity>>
    @Query("SELECT * FROM solution_version ORDER BY version DESC") fun solutions(): Flow<List<SolutionVersionEntity>>
    @Query("SELECT * FROM solution_version") suspend fun existingSolutions(): List<SolutionVersionEntity>
    @Query("SELECT * FROM progress") fun progress(): Flow<List<ProgressEntity>>
    @Query("SELECT * FROM attempt ORDER BY at DESC") fun attempts(): Flow<List<AttemptEntity>>
    @Query("SELECT * FROM bookmark") fun bookmarks(): Flow<List<BookmarkEntity>>
    @Query("SELECT * FROM user_note") fun notes(): Flow<List<UserNoteEntity>>
    @Query("SELECT * FROM revision_plan") fun revisions(): Flow<List<RevisionPlanEntity>>
    @Query("SELECT * FROM challenge_question WHERE verified = 1") fun eligibleQuestions(): Flow<List<ChallengeQuestionEntity>>
    @Query("SELECT * FROM challenge_attempt ORDER BY at DESC") fun challengeAttempts(): Flow<List<ChallengeAttemptEntity>>
    @Query("SELECT EXISTS(SELECT 1 FROM import_ledger WHERE sourceHash = :hash)") suspend fun hasImport(hash: String): Boolean
    @Upsert suspend fun upsertPhases(items: List<PhaseEntity>)
    @Upsert suspend fun upsertPatterns(items: List<PatternEntity>)
    @Upsert suspend fun upsertProblems(items: List<ProblemEntity>)
    @Upsert suspend fun upsertPlacements(items: List<PlacementEntity>)
    @Upsert suspend fun upsertModules(items: List<InterviewModuleEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSolutions(items: List<SolutionVersionEntity>)
    @Query("UPDATE solution_version SET body = :body WHERE id = :id AND code = :code AND status = :status AND evidence = :evidence")
    suspend fun updateSolutionExplanation(id: String, code: String, status: String, evidence: String, body: String): Int
    @Upsert suspend fun upsertQuestions(items: List<ChallengeQuestionEntity>)
    @Insert suspend fun insertLedger(item: ImportLedgerEntity)
    @Upsert suspend fun upsertProgress(item: ProgressEntity)
    @Insert suspend fun insertAttempt(item: AttemptEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun importAttempts(items: List<AttemptEntity>)
    @Upsert suspend fun upsertBookmark(item: BookmarkEntity)
    @Query("DELETE FROM bookmark WHERE problemId = :problemId") suspend fun removeBookmark(problemId: String)
    @Upsert suspend fun upsertNote(item: UserNoteEntity)
    @Query("DELETE FROM revision_plan WHERE problemId = :problemId") suspend fun removeRevision(problemId: String)
    @Upsert suspend fun upsertRevision(item: RevisionPlanEntity)
    @Insert suspend fun insertChallengeAttempt(item: ChallengeAttemptEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun importChallengeAttempts(items: List<ChallengeAttemptEntity>)
    @Query("SELECT id FROM problem") suspend fun problemIds(): List<String>
    @Query("SELECT id FROM challenge_question") suspend fun questionIds(): List<String>
}

@Database(entities = [PhaseEntity::class, PatternEntity::class, ProblemEntity::class, PlacementEntity::class, InterviewModuleEntity::class, SolutionVersionEntity::class, ProgressEntity::class, AttemptEntity::class, BookmarkEntity::class, UserNoteEntity::class, RevisionPlanEntity::class, ChallengeQuestionEntity::class, ChallengeAttemptEntity::class, ImportLedgerEntity::class], version = 2, exportSchema = true)
abstract class AlgoDatabase : RoomDatabase() {
    abstract fun dao(): CatalogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM solution_version")
                db.execSQL("UPDATE placement SET contentStatus = 'PENDING'")
            }
        }
    }
}

class AlgoForgeApplication : Application() {
    val leetCode by lazy { LeetCodeAccount(this) }
    val database: AlgoDatabase by lazy {
        Room.databaseBuilder(this, AlgoDatabase::class.java, "algoforge.db")
            .addMigrations(AlgoDatabase.MIGRATION_1_2)
            .build()
    }
    val repository: AlgoRepository by lazy { AlgoRepository(this, database) }
}

class AlgoRepository(private val context: Context, private val db: AlgoDatabase) {
    val dao = db.dao()

    suspend fun importBundledCatalog() = withContext(Dispatchers.IO) {
        val root = JSONObject(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
        val hash = root.getString("catalogHash")
        if (dao.hasImport(hash)) return@withContext
        fun objects(key: String): List<JSONObject> = root.getJSONArray(key).let { array -> (0 until array.length()).map { array.getJSONObject(it) } }
        val phases = objects("phases").map { PhaseEntity(it.getString("id"), it.getInt("number"), it.getString("name")) }
        val patterns = objects("patterns").map { PatternEntity(it.getString("id"), it.getString("phaseId"), if (it.isNull("parentId")) null else it.getString("parentId"), it.getString("name"), it.getInt("sourceNumber"), it.getInt("sortOrder"), it.getString("guide"), it.getString("status")) }
        val placements = objects("placements").map { PlacementEntity(it.getString("id"), it.getString("phaseId"), it.getString("patternId"), it.getString("problemId"), it.getInt("sortOrder"), it.getString("title"), it.getString("status"), it.getString("summary"), it.getString("body"), it.getString("officialUrl"), it.getString("difficulty"), it.getString("identityStatus"), it.getString("platformId")) }
        val modules = objects("modules").map { InterviewModuleEntity(it.getString("id"), it.getString("phaseId"), it.getInt("sectionNumber"), it.getInt("sortOrder"), it.getString("title"), it.getString("body"), it.getString("status")) }
        val solutions = objects("solutions").map { SolutionVersionEntity(it.getString("id"), it.getString("problemId"), it.getInt("version"), it.getString("status"), it.getString("evidence"), it.getString("code"), it.getString("body")) }
        val questions = objects("challenges").map { ChallengeQuestionEntity(it.getString("id"), it.getString("problemId"), it.getString("summary"), it.getString("primaryPatternId"), it.getJSONArray("acceptedPatternIds").let { values -> (0 until values.length()).joinToString(",") { i -> values.getString(i) } }, it.getString("explanation"), true) }
        require(phases.size == 8 && patterns.size == 55 && placements.size == 600 && modules.size == 3 && solutions.size >= 0)
        db.withTransaction {
            dao.upsertPhases(phases)
            dao.upsertPatterns(patterns)
            dao.upsertProblems(objects("placements").map { ProblemEntity(it.getString("problemId"), it.getString("identityStatus"), it.getString("platformId").ifBlank { null }) })
            dao.upsertPlacements(placements)
            dao.upsertModules(modules)
            val oldVersions = dao.existingSolutions().associateBy { it.id }
            solutions.forEach { incoming ->
                val existing = oldVersions[incoming.id]
                if (existing != null && existing != incoming) {
                    require(existing.copy(body = incoming.body) == incoming) {
                        "A solution's code, status or evidence changed without a new version number: ${incoming.id}"
                    }
                    require(dao.updateSolutionExplanation(incoming.id, incoming.code, incoming.status, incoming.evidence, incoming.body) == 1) {
                        "Could not update solution explanation: ${incoming.id}"
                    }
                }
            }
            dao.insertSolutions(solutions)
            dao.upsertQuestions(questions)
            dao.insertLedger(ImportLedgerEntity(hash, System.currentTimeMillis(), placements.size))
        }
    }

    suspend fun setStatus(problemId: String, status: String, source: String = "PRACTICE", independent: Boolean = false, solutionViewed: Boolean = false, notes: String = "", hintUsed: Boolean = false) = withContext(Dispatchers.IO) {
        require(status in setOf("NOT_STARTED", "ATTEMPTING", "SOLVED", "REVISIT"))
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.upsertProgress(ProgressEntity(problemId, status, now))
            if (source == "REVISION") dao.removeRevision(problemId)
            if (status == "NOT_STARTED") dao.upsertRevision(RevisionPlanEntity(problemId,null,false))
            if (status != "NOT_STARTED") dao.insertAttempt(AttemptEntity(UUID.randomUUID().toString(), problemId, now, status, source, null, hintUsed, solutionViewed, independent, null, notes))
        }
    }
    suspend fun setBookmark(problemId: String, bookmarked: Boolean) = withContext(Dispatchers.IO) { if (bookmarked) dao.upsertBookmark(BookmarkEntity(problemId, System.currentTimeMillis())) else dao.removeBookmark(problemId) }
    suspend fun saveNote(problemId: String, text: String) = withContext(Dispatchers.IO) { dao.upsertNote(UserNoteEntity(problemId, text, System.currentTimeMillis())) }
    suspend fun planRevision(problemId: String, active: Boolean, plannedAt: Long? = null) = withContext(Dispatchers.IO) { dao.upsertRevision(RevisionPlanEntity(problemId, plannedAt, active)) }
    suspend fun recordChallenge(questionId: String, selectedPatternId: String, correct: Boolean, responseMs: Long) = withContext(Dispatchers.IO) {
        dao.insertChallengeAttempt(ChallengeAttemptEntity(UUID.randomUUID().toString(), questionId, selectedPatternId, correct, responseMs, System.currentTimeMillis(), true))
    }

    private fun encodePrefsMap(prefsName: String): JSONObject {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val out = JSONObject()
        prefs.all.forEach { (k, v) ->
            val entry = JSONObject()
            when (v) {
                is Boolean -> entry.put("t", "b").put("v", v)
                is Int -> entry.put("t", "i").put("v", v)
                is Long -> entry.put("t", "l").put("v", v)
                is Float -> entry.put("t", "f").put("v", v.toDouble())
                is String -> entry.put("t", "s").put("v", v)
                is Set<*> -> entry.put("t", "ss").put("v", JSONArray(v.filterIsInstance<String>()))
                else -> return@forEach
            }
            out.put(k, entry)
        }
        return out
    }

    private fun restorePrefsMap(prefsName: String, obj: JSONObject?) {
        obj ?: return
        val editor = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit()
        obj.keys().forEach { k ->
            val entry = obj.optJSONObject(k) ?: return@forEach
            when (entry.optString("t")) {
                "b" -> editor.putBoolean(k, entry.getBoolean("v"))
                "i" -> editor.putInt(k, entry.getInt("v"))
                "l" -> editor.putLong(k, entry.getLong("v"))
                "f" -> editor.putFloat(k, entry.getDouble("v").toFloat())
                "s" -> editor.putString(k, entry.getString("v"))
                "ss" -> {
                    val arr = entry.getJSONArray("v")
                    editor.putStringSet(k, (0 until arr.length()).map { arr.getString(it) }.toSet())
                }
            }
        }
        editor.apply()
    }

    suspend fun exportBackup(uri: Uri) = withContext(Dispatchers.IO) {
        fun array(items: List<JSONObject>) = JSONArray().apply { items.forEach { put(it) } }
        val root = JSONObject().put("schemaVersion", 2).put("exportedAt", System.currentTimeMillis())
        root.put("progress", array(dao.progress().first().map { JSONObject().put("problemId", it.problemId).put("status", it.status).put("updatedAt", it.updatedAt) }))
        root.put("attempts", array(dao.attempts().first().map { JSONObject().put("id", it.id).put("problemId", it.problemId).put("at", it.at).put("outcome", it.outcome).put("source", it.source).put("durationMinutes", it.durationMinutes).put("hintUsed", it.hintUsed).put("solutionViewed", it.solutionViewed).put("independentlySolved", it.independentlySolved).put("confidence", it.confidence).put("notes", it.notes) }))
        root.put("bookmarks", array(dao.bookmarks().first().map { JSONObject().put("problemId", it.problemId).put("at", it.at) }))
        root.put("notes", array(dao.notes().first().map { JSONObject().put("problemId", it.problemId).put("text", it.text).put("updatedAt", it.updatedAt) }))
        root.put("revisions", array(dao.revisions().first().map { JSONObject().put("problemId", it.problemId).put("plannedAt", it.plannedAt).put("active", it.active) }))
        root.put("challengeAttempts", array(dao.challengeAttempts().first().map { JSONObject().put("id", it.id).put("questionId", it.questionId).put("selectedPatternId", it.selectedPatternId).put("correct", it.correct).put("responseMs", it.responseMs).put("at", it.at).put("explanationViewed", it.explanationViewed) }))
        val codeSettings = CodeViewerPrefsStore(context).settings.first()
        val state = JSONObject()
            .put("course", encodePrefsMap("course"))
            .put("reading_tools", encodePrefsMap("reading_tools"))
            .put("study_sessions", encodePrefsMap("study_sessions"))
            .put("topic_reviews_v1", encodePrefsMap("topic_reviews_v1"))
            .put("learning_v1", encodePrefsMap("learning_v1"))
            .put("reminders_v1", encodePrefsMap("reminders_v1"))
            .put("code_viewer", JSONObject()
                .put("themeId", codeSettings.themeId)
                .put("isDark", codeSettings.isDark)
                .put("showLineNumbers", codeSettings.showLineNumbers)
                .put("lineHighlightingEnabled", codeSettings.lineHighlightingEnabled)
                .put("showFrameBackground", codeSettings.showFrameBackground)
                .put("padding", codeSettings.padding.name)
                .put("chrome", codeSettings.chrome.name)
                .put("fontSizeSp", codeSettings.fontSizeSp.toDouble()))
        root.put("state", state)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(root.toString(2)) } ?: error("Could not open backup destination")
    }

    suspend fun restoreBackup(uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Could not read backup")
        val root = JSONObject(text)
        val version = root.getInt("schemaVersion")
        require(version == 1 || version == 2) { "Unsupported backup version" }
        fun items(key: String): List<JSONObject> = root.getJSONArray(key).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val progress = items("progress").map { ProgressEntity(it.getString("problemId"), it.getString("status"), it.getLong("updatedAt")) }
        val attempts = items("attempts").map { AttemptEntity(it.getString("id"), it.getString("problemId"), it.getLong("at"), it.getString("outcome"), it.getString("source"), if (it.isNull("durationMinutes")) null else it.getInt("durationMinutes"), it.getBoolean("hintUsed"), it.getBoolean("solutionViewed"), it.getBoolean("independentlySolved"), if (it.isNull("confidence")) null else it.getInt("confidence"), it.getString("notes")) }
        val bookmarks = items("bookmarks").map { BookmarkEntity(it.getString("problemId"), it.getLong("at")) }
        val notes = items("notes").map { UserNoteEntity(it.getString("problemId"), it.getString("text"), it.getLong("updatedAt")) }
        val revisions = items("revisions").map { RevisionPlanEntity(it.getString("problemId"), if (it.isNull("plannedAt")) null else it.getLong("plannedAt"), it.getBoolean("active")) }
        val challenges = items("challengeAttempts").map { ChallengeAttemptEntity(it.getString("id"), it.getString("questionId"), it.getString("selectedPatternId"), it.getBoolean("correct"), it.getLong("responseMs"), it.getLong("at"), it.getBoolean("explanationViewed")) }
        val known = dao.problemIds().toSet()
        val referenced = progress.map { it.problemId } + attempts.map { it.problemId } + bookmarks.map { it.problemId } + notes.map { it.problemId } + revisions.map { it.problemId }
        require(referenced.all { it in known }) { "Backup references problems absent from this catalog" }
        val knownQuestions = dao.questionIds().toSet()
        require(challenges.all { it.questionId in knownQuestions }) { "Backup references unavailable challenge questions" }
        require(progress.all { it.status in setOf("NOT_STARTED", "ATTEMPTING", "SOLVED", "REVISIT") }) { "Backup has invalid status" }
        db.withTransaction {
            progress.forEach { dao.upsertProgress(it) }
            dao.importAttempts(attempts)
            bookmarks.forEach { dao.upsertBookmark(it) }
            notes.forEach { dao.upsertNote(it) }
            revisions.forEach { dao.upsertRevision(it) }
            dao.importChallengeAttempts(challenges)
        }
        if (version == 2) {
            root.optJSONObject("state")?.let { state ->
                listOf("course", "reading_tools", "study_sessions", "topic_reviews_v1", "learning_v1", "reminders_v1").forEach { name ->
                    restorePrefsMap(name, state.optJSONObject(name))
                }
                state.optJSONObject("code_viewer")?.let { cv ->
                    CodeViewerPrefsStore(context).update { cur ->
                        cur.copy(
                            themeId = cv.optString("themeId", cur.themeId),
                            isDark = cv.optBoolean("isDark", cur.isDark),
                            showLineNumbers = cv.optBoolean("showLineNumbers", cur.showLineNumbers),
                            lineHighlightingEnabled = cv.optBoolean("lineHighlightingEnabled", cur.lineHighlightingEnabled),
                            showFrameBackground = cv.optBoolean("showFrameBackground", cur.showFrameBackground),
                            padding = CodeFramePadding.entries.firstOrNull { it.name == cv.optString("padding") } ?: cur.padding,
                            chrome = CodeWindowChrome.entries.firstOrNull { it.name == cv.optString("chrome") } ?: cur.chrome,
                            fontSizeSp = cv.optDouble("fontSizeSp", cur.fontSizeSp.toDouble()).toFloat().coerceIn(11f, 18f)
                        )
                    }
                }
            }
        }
        version
    }
}
