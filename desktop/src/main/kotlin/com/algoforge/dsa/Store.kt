package com.algoforge.dsa

import android.app.Application
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.Types
import java.util.UUID

data class PhaseEntity(val id: String, val number: Int, val name: String)

data class PatternEntity(
    val id: String,
    val phaseId: String,
    val parentId: String?,
    val name: String,
    val sourceNumber: Int,
    val sortOrder: Int,
    val guide: String,
    val status: String,
)

data class ProblemEntity(val id: String, val identityStatus: String = "UNVERIFIED", val platformId: String? = null)

data class PlacementEntity(
    val id: String,
    val phaseId: String,
    val patternId: String,
    val problemId: String,
    val sortOrder: Int,
    val title: String,
    val contentStatus: String,
    val summary: String,
    val body: String,
    val officialUrl: String,
    val difficulty: String,
    val identityStatus: String = "UNVERIFIED",
    val platformId: String = "",
)

data class InterviewModuleEntity(
    val id: String,
    val phaseId: String,
    val sectionNumber: Int,
    val sortOrder: Int,
    val title: String,
    val body: String,
    val status: String,
)

data class SolutionVersionEntity(
    val id: String,
    val problemId: String,
    val version: Int,
    val status: String,
    val evidence: String,
    val code: String,
    val body: String,
)

data class ProgressEntity(val problemId: String, val status: String, val updatedAt: Long)

data class AttemptEntity(
    val id: String,
    val problemId: String,
    val at: Long,
    val outcome: String,
    val source: String,
    val durationMinutes: Int?,
    val hintUsed: Boolean,
    val solutionViewed: Boolean,
    val independentlySolved: Boolean,
    val confidence: Int?,
    val notes: String,
)

data class BookmarkEntity(val problemId: String, val at: Long)

data class UserNoteEntity(val problemId: String, val text: String, val updatedAt: Long)

data class RevisionPlanEntity(val problemId: String, val plannedAt: Long?, val active: Boolean)

data class ChallengeQuestionEntity(
    val id: String,
    val problemId: String,
    val summary: String,
    val primaryPatternId: String,
    val acceptedPatternIds: String,
    val explanation: String,
    val verified: Boolean,
)

data class ChallengeAttemptEntity(
    val id: String,
    val questionId: String,
    val selectedPatternId: String,
    val correct: Boolean,
    val responseMs: Long,
    val at: Long,
    val explanationViewed: Boolean,
)

data class ImportLedgerEntity(val sourceHash: String, val importedAt: Long, val placementCount: Int)

class CatalogDao internal constructor(private val db: AlgoDatabase) {
    private val version = MutableStateFlow(0L)

    internal fun notifyChanged() {
        version.value = version.value + 1
    }

    private fun <T> observe(query: () -> List<T>): Flow<List<T>> =
        version.map { withContext(Dispatchers.IO) { db.readLock { query() } } }

    fun phases(): Flow<List<PhaseEntity>> = observe {
        db.queryList("SELECT id, number, name FROM phase ORDER BY number") { rs ->
            PhaseEntity(rs.getString(1), rs.getInt(2), rs.getString(3))
        }
    }

    fun patterns(): Flow<List<PatternEntity>> = observe {
        db.queryList("SELECT id, phaseId, parentId, name, sourceNumber, sortOrder, guide, status FROM pattern ORDER BY phaseId, sourceNumber, sortOrder") { rs ->
            PatternEntity(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5), rs.getInt(6), rs.getString(7), rs.getString(8))
        }
    }

    fun placements(): Flow<List<PlacementEntity>> = observe {
        db.queryList("SELECT id, phaseId, patternId, problemId, sortOrder, title, contentStatus, summary, body, officialUrl, difficulty, identityStatus, platformId FROM placement ORDER BY phaseId, id") { rs ->
            PlacementEntity(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5),
                rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9), rs.getString(10),
                rs.getString(11), rs.getString(12), rs.getString(13),
            )
        }
    }

    fun modules(): Flow<List<InterviewModuleEntity>> = observe {
        db.queryList("SELECT id, phaseId, sectionNumber, sortOrder, title, body, status FROM interview_module ORDER BY sortOrder") { rs ->
            InterviewModuleEntity(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4), rs.getString(5), rs.getString(6), rs.getString(7))
        }
    }

    fun solutions(): Flow<List<SolutionVersionEntity>> = observe {
        db.queryList("SELECT id, problemId, version, status, evidence, code, body FROM solution_version ORDER BY version DESC") { rs ->
            SolutionVersionEntity(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7))
        }
    }

    suspend fun existingSolutions(): List<SolutionVersionEntity> = withContext(Dispatchers.IO) {
        db.readLock {
            db.queryList("SELECT id, problemId, version, status, evidence, code, body FROM solution_version") { rs ->
                SolutionVersionEntity(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7))
            }
        }
    }

    fun progress(): Flow<List<ProgressEntity>> = observe {
        db.queryList("SELECT problemId, status, updatedAt FROM progress") { rs ->
            ProgressEntity(rs.getString(1), rs.getString(2), rs.getLong(3))
        }
    }

    fun attempts(): Flow<List<AttemptEntity>> = observe {
        db.queryList("SELECT id, problemId, at, outcome, source, durationMinutes, hintUsed, solutionViewed, independentlySolved, confidence, notes FROM attempt ORDER BY at DESC") { rs ->
            val duration = rs.getInt(6).takeUnless { rs.wasNull() }
            val confidence = rs.getInt(10).takeUnless { rs.wasNull() }
            AttemptEntity(
                rs.getString(1), rs.getString(2), rs.getLong(3), rs.getString(4), rs.getString(5),
                duration, rs.getInt(7) != 0, rs.getInt(8) != 0, rs.getInt(9) != 0, confidence, rs.getString(11),
            )
        }
    }

    fun bookmarks(): Flow<List<BookmarkEntity>> = observe {
        db.queryList("SELECT problemId, at FROM bookmark") { rs ->
            BookmarkEntity(rs.getString(1), rs.getLong(2))
        }
    }

    fun notes(): Flow<List<UserNoteEntity>> = observe {
        db.queryList("SELECT problemId, text, updatedAt FROM user_note") { rs ->
            UserNoteEntity(rs.getString(1), rs.getString(2), rs.getLong(3))
        }
    }

    fun revisions(): Flow<List<RevisionPlanEntity>> = observe {
        db.queryList("SELECT problemId, plannedAt, active FROM revision_plan") { rs ->
            val plannedAt = rs.getLong(2).takeUnless { rs.wasNull() }
            RevisionPlanEntity(rs.getString(1), plannedAt, rs.getInt(3) != 0)
        }
    }

    fun eligibleQuestions(): Flow<List<ChallengeQuestionEntity>> = observe {
        db.queryList("SELECT id, problemId, summary, primaryPatternId, acceptedPatternIds, explanation, verified FROM challenge_question WHERE verified = 1") { rs ->
            ChallengeQuestionEntity(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getInt(7) != 0,
            )
        }
    }

    fun challengeAttempts(): Flow<List<ChallengeAttemptEntity>> = observe {
        db.queryList("SELECT id, questionId, selectedPatternId, correct, responseMs, at, explanationViewed FROM challenge_attempt ORDER BY at DESC") { rs ->
            ChallengeAttemptEntity(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4) != 0,
                rs.getLong(5), rs.getLong(6), rs.getInt(7) != 0,
            )
        }
    }

    suspend fun hasImport(hash: String): Boolean = withContext(Dispatchers.IO) {
        db.readLock {
            db.conn.prepareStatement("SELECT 1 FROM import_ledger WHERE sourceHash = ? LIMIT 1").use { ps ->
                ps.setString(1, hash)
                ps.executeQuery().use { it.next() }
            }
        }
    }

    internal fun upsertPhasesSync(items: List<PhaseEntity>) {
        db.batch("INSERT OR REPLACE INTO phase(id, number, name) VALUES (?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setInt(2, it.number); ps.setString(3, it.name)
        }
    }

    internal fun upsertPatternsSync(items: List<PatternEntity>) {
        db.batch("INSERT OR REPLACE INTO pattern(id, phaseId, parentId, name, sourceNumber, sortOrder, guide, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.phaseId)
            if (it.parentId == null) ps.setNull(3, Types.VARCHAR) else ps.setString(3, it.parentId)
            ps.setString(4, it.name); ps.setInt(5, it.sourceNumber); ps.setInt(6, it.sortOrder)
            ps.setString(7, it.guide); ps.setString(8, it.status)
        }
    }

    internal fun upsertProblemsSync(items: List<ProblemEntity>) {
        db.batch("INSERT OR REPLACE INTO problem(id, identityStatus, platformId) VALUES (?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.identityStatus)
            if (it.platformId == null) ps.setNull(3, Types.VARCHAR) else ps.setString(3, it.platformId)
        }
    }

    internal fun upsertPlacementsSync(items: List<PlacementEntity>) {
        db.batch(
            "INSERT OR REPLACE INTO placement(id, phaseId, patternId, problemId, sortOrder, title, contentStatus, summary, body, officialUrl, difficulty, identityStatus, platformId) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            items,
        ) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.phaseId); ps.setString(3, it.patternId)
            ps.setString(4, it.problemId); ps.setInt(5, it.sortOrder); ps.setString(6, it.title)
            ps.setString(7, it.contentStatus); ps.setString(8, it.summary); ps.setString(9, it.body)
            ps.setString(10, it.officialUrl); ps.setString(11, it.difficulty)
            ps.setString(12, it.identityStatus); ps.setString(13, it.platformId)
        }
    }

    internal fun upsertModulesSync(items: List<InterviewModuleEntity>) {
        db.batch("INSERT OR REPLACE INTO interview_module(id, phaseId, sectionNumber, sortOrder, title, body, status) VALUES (?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.phaseId); ps.setInt(3, it.sectionNumber)
            ps.setInt(4, it.sortOrder); ps.setString(5, it.title); ps.setString(6, it.body); ps.setString(7, it.status)
        }
    }

    internal fun insertSolutionsSync(items: List<SolutionVersionEntity>) {
        db.batch("INSERT OR IGNORE INTO solution_version(id, problemId, version, status, evidence, code, body) VALUES (?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.problemId); ps.setInt(3, it.version)
            ps.setString(4, it.status); ps.setString(5, it.evidence); ps.setString(6, it.code); ps.setString(7, it.body)
        }
    }

    internal fun updateSolutionExplanationSync(id: String, code: String, status: String, evidence: String, body: String): Int =
        db.conn.prepareStatement("UPDATE solution_version SET body = ? WHERE id = ? AND code = ? AND status = ? AND evidence = ?").use { ps ->
            ps.setString(1, body); ps.setString(2, id); ps.setString(3, code); ps.setString(4, status); ps.setString(5, evidence)
            ps.executeUpdate()
        }

    internal fun upsertQuestionsSync(items: List<ChallengeQuestionEntity>) {
        db.batch("INSERT OR REPLACE INTO challenge_question(id, problemId, summary, primaryPatternId, acceptedPatternIds, explanation, verified) VALUES (?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.problemId); ps.setString(3, it.summary)
            ps.setString(4, it.primaryPatternId); ps.setString(5, it.acceptedPatternIds)
            ps.setString(6, it.explanation); ps.setInt(7, if (it.verified) 1 else 0)
        }
    }

    internal fun insertLedgerSync(item: ImportLedgerEntity) {
        db.conn.prepareStatement("INSERT INTO import_ledger(sourceHash, importedAt, placementCount) VALUES (?, ?, ?)").use { ps ->
            ps.setString(1, item.sourceHash); ps.setLong(2, item.importedAt); ps.setInt(3, item.placementCount)
            ps.executeUpdate()
        }
    }

    internal fun upsertProgressSync(item: ProgressEntity) {
        db.conn.prepareStatement("INSERT OR REPLACE INTO progress(problemId, status, updatedAt) VALUES (?, ?, ?)").use { ps ->
            ps.setString(1, item.problemId); ps.setString(2, item.status); ps.setLong(3, item.updatedAt)
            ps.executeUpdate()
        }
    }

    internal fun insertAttemptSync(item: AttemptEntity) {
        db.conn.prepareStatement("INSERT INTO attempt(id, problemId, at, outcome, source, durationMinutes, hintUsed, solutionViewed, independentlySolved, confidence, notes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)").use { ps ->
            ps.setString(1, item.id); ps.setString(2, item.problemId); ps.setLong(3, item.at)
            ps.setString(4, item.outcome); ps.setString(5, item.source)
            if (item.durationMinutes == null) ps.setNull(6, Types.INTEGER) else ps.setInt(6, item.durationMinutes)
            ps.setInt(7, if (item.hintUsed) 1 else 0)
            ps.setInt(8, if (item.solutionViewed) 1 else 0)
            ps.setInt(9, if (item.independentlySolved) 1 else 0)
            if (item.confidence == null) ps.setNull(10, Types.INTEGER) else ps.setInt(10, item.confidence)
            ps.setString(11, item.notes)
            ps.executeUpdate()
        }
    }

    internal fun importAttemptsSync(items: List<AttemptEntity>) {
        db.batch("INSERT OR IGNORE INTO attempt(id, problemId, at, outcome, source, durationMinutes, hintUsed, solutionViewed, independentlySolved, confidence, notes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.problemId); ps.setLong(3, it.at)
            ps.setString(4, it.outcome); ps.setString(5, it.source)
            if (it.durationMinutes == null) ps.setNull(6, Types.INTEGER) else ps.setInt(6, it.durationMinutes)
            ps.setInt(7, if (it.hintUsed) 1 else 0)
            ps.setInt(8, if (it.solutionViewed) 1 else 0)
            ps.setInt(9, if (it.independentlySolved) 1 else 0)
            if (it.confidence == null) ps.setNull(10, Types.INTEGER) else ps.setInt(10, it.confidence)
            ps.setString(11, it.notes)
        }
    }

    internal fun upsertBookmarkSync(item: BookmarkEntity) {
        db.conn.prepareStatement("INSERT OR REPLACE INTO bookmark(problemId, at) VALUES (?, ?)").use { ps ->
            ps.setString(1, item.problemId); ps.setLong(2, item.at)
            ps.executeUpdate()
        }
    }

    internal fun removeBookmarkSync(problemId: String) {
        db.conn.prepareStatement("DELETE FROM bookmark WHERE problemId = ?").use { ps ->
            ps.setString(1, problemId); ps.executeUpdate()
        }
    }

    internal fun upsertNoteSync(item: UserNoteEntity) {
        db.conn.prepareStatement("INSERT OR REPLACE INTO user_note(problemId, text, updatedAt) VALUES (?, ?, ?)").use { ps ->
            ps.setString(1, item.problemId); ps.setString(2, item.text); ps.setLong(3, item.updatedAt)
            ps.executeUpdate()
        }
    }

    internal fun upsertRevisionSync(item: RevisionPlanEntity) {
        db.conn.prepareStatement("INSERT OR REPLACE INTO revision_plan(problemId, plannedAt, active) VALUES (?, ?, ?)").use { ps ->
            ps.setString(1, item.problemId)
            if (item.plannedAt == null) ps.setNull(2, Types.BIGINT) else ps.setLong(2, item.plannedAt)
            ps.setInt(3, if (item.active) 1 else 0)
            ps.executeUpdate()
        }
    }

    internal fun removeRevisionSync(problemId: String) {
        db.conn.prepareStatement("DELETE FROM revision_plan WHERE problemId = ?").use { ps ->
            ps.setString(1, problemId); ps.executeUpdate()
        }
    }

    internal fun insertChallengeAttemptSync(item: ChallengeAttemptEntity) {
        db.conn.prepareStatement("INSERT INTO challenge_attempt(id, questionId, selectedPatternId, correct, responseMs, at, explanationViewed) VALUES (?, ?, ?, ?, ?, ?, ?)").use { ps ->
            ps.setString(1, item.id); ps.setString(2, item.questionId); ps.setString(3, item.selectedPatternId)
            ps.setInt(4, if (item.correct) 1 else 0); ps.setLong(5, item.responseMs)
            ps.setLong(6, item.at); ps.setInt(7, if (item.explanationViewed) 1 else 0)
            ps.executeUpdate()
        }
    }

    internal fun importChallengeAttemptsSync(items: List<ChallengeAttemptEntity>) {
        db.batch("INSERT OR IGNORE INTO challenge_attempt(id, questionId, selectedPatternId, correct, responseMs, at, explanationViewed) VALUES (?, ?, ?, ?, ?, ?, ?)", items) { ps, it ->
            ps.setString(1, it.id); ps.setString(2, it.questionId); ps.setString(3, it.selectedPatternId)
            ps.setInt(4, if (it.correct) 1 else 0); ps.setLong(5, it.responseMs)
            ps.setLong(6, it.at); ps.setInt(7, if (it.explanationViewed) 1 else 0)
        }
    }

    suspend fun problemIds(): List<String> = withContext(Dispatchers.IO) {
        db.readLock { db.queryList("SELECT id FROM problem") { it.getString(1) } }
    }

    suspend fun questionIds(): List<String> = withContext(Dispatchers.IO) {
        db.readLock { db.queryList("SELECT id FROM challenge_question") { it.getString(1) } }
    }

    suspend fun upsertProgress(item: ProgressEntity) = db.writeTransaction { upsertProgressSync(item) }
    suspend fun upsertBookmark(item: BookmarkEntity) = db.writeTransaction { upsertBookmarkSync(item) }
    suspend fun removeBookmark(problemId: String) = db.writeTransaction { removeBookmarkSync(problemId) }
    suspend fun upsertNote(item: UserNoteEntity) = db.writeTransaction { upsertNoteSync(item) }
    suspend fun upsertRevision(item: RevisionPlanEntity) = db.writeTransaction { upsertRevisionSync(item) }
    suspend fun insertChallengeAttempt(item: ChallengeAttemptEntity) = db.writeTransaction { insertChallengeAttemptSync(item) }
}

class AlgoDatabase(private val dbFile: File) {
    private val lock = Any()
    internal val conn: Connection
    private val catalogDao = CatalogDao(this)

    init {
        dbFile.parentFile?.mkdirs()
        conn = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        conn.createStatement().use { stmt ->
            stmt.execute("PRAGMA foreign_keys = ON")
            stmt.execute("PRAGMA journal_mode = WAL")
            stmt.execute("CREATE TABLE IF NOT EXISTS phase (id TEXT PRIMARY KEY NOT NULL, number INTEGER NOT NULL UNIQUE, name TEXT NOT NULL)")
            stmt.execute("CREATE TABLE IF NOT EXISTS pattern (id TEXT PRIMARY KEY NOT NULL, phaseId TEXT NOT NULL, parentId TEXT, name TEXT NOT NULL, sourceNumber INTEGER NOT NULL, sortOrder INTEGER NOT NULL, guide TEXT NOT NULL, status TEXT NOT NULL, FOREIGN KEY(phaseId) REFERENCES phase(id), FOREIGN KEY(parentId) REFERENCES pattern(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS problem (id TEXT PRIMARY KEY NOT NULL, identityStatus TEXT NOT NULL, platformId TEXT)")
            stmt.execute("CREATE TABLE IF NOT EXISTS placement (id TEXT PRIMARY KEY NOT NULL, phaseId TEXT NOT NULL, patternId TEXT NOT NULL, problemId TEXT NOT NULL, sortOrder INTEGER NOT NULL, title TEXT NOT NULL, contentStatus TEXT NOT NULL, summary TEXT NOT NULL, body TEXT NOT NULL, officialUrl TEXT NOT NULL, difficulty TEXT NOT NULL, identityStatus TEXT NOT NULL, platformId TEXT NOT NULL, FOREIGN KEY(phaseId) REFERENCES phase(id), FOREIGN KEY(patternId) REFERENCES pattern(id), FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS interview_module (id TEXT PRIMARY KEY NOT NULL, phaseId TEXT NOT NULL, sectionNumber INTEGER NOT NULL, sortOrder INTEGER NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, status TEXT NOT NULL, FOREIGN KEY(phaseId) REFERENCES phase(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS solution_version (id TEXT PRIMARY KEY NOT NULL, problemId TEXT NOT NULL, version INTEGER NOT NULL, status TEXT NOT NULL, evidence TEXT NOT NULL, code TEXT NOT NULL, body TEXT NOT NULL, UNIQUE(problemId, version), FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS progress (problemId TEXT PRIMARY KEY NOT NULL, status TEXT NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS attempt (id TEXT PRIMARY KEY NOT NULL, problemId TEXT NOT NULL, at INTEGER NOT NULL, outcome TEXT NOT NULL, source TEXT NOT NULL, durationMinutes INTEGER, hintUsed INTEGER NOT NULL, solutionViewed INTEGER NOT NULL, independentlySolved INTEGER NOT NULL, confidence INTEGER, notes TEXT NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS bookmark (problemId TEXT PRIMARY KEY NOT NULL, at INTEGER NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS user_note (problemId TEXT PRIMARY KEY NOT NULL, text TEXT NOT NULL, updatedAt INTEGER NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS revision_plan (problemId TEXT PRIMARY KEY NOT NULL, plannedAt INTEGER, active INTEGER NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS challenge_question (id TEXT PRIMARY KEY NOT NULL, problemId TEXT NOT NULL, summary TEXT NOT NULL, primaryPatternId TEXT NOT NULL, acceptedPatternIds TEXT NOT NULL, explanation TEXT NOT NULL, verified INTEGER NOT NULL, FOREIGN KEY(problemId) REFERENCES problem(id), FOREIGN KEY(primaryPatternId) REFERENCES pattern(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS challenge_attempt (id TEXT PRIMARY KEY NOT NULL, questionId TEXT NOT NULL, selectedPatternId TEXT NOT NULL, correct INTEGER NOT NULL, responseMs INTEGER NOT NULL, at INTEGER NOT NULL, explanationViewed INTEGER NOT NULL, FOREIGN KEY(questionId) REFERENCES challenge_question(id), FOREIGN KEY(selectedPatternId) REFERENCES pattern(id))")
            stmt.execute("CREATE TABLE IF NOT EXISTS import_ledger (sourceHash TEXT PRIMARY KEY NOT NULL, importedAt INTEGER NOT NULL, placementCount INTEGER NOT NULL)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_pattern_phaseId ON pattern(phaseId)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_placement_phaseId ON placement(phaseId)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_placement_patternId ON placement(patternId)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_placement_problemId ON placement(problemId)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_placement_title ON placement(title)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_attempt_problemId ON attempt(problemId)")
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_attempt_at ON attempt(at)")
        }
    }

    fun dao(): CatalogDao = catalogDao

    internal fun <T> readLock(block: () -> T): T = synchronized(lock) { block() }

    internal fun <T> queryList(sql: String, map: (java.sql.ResultSet) -> T): List<T> =
        conn.createStatement().use { stmt ->
            stmt.executeQuery(sql).use { rs ->
                buildList {
                    while (rs.next()) add(map(rs))
                }
            }
        }

    internal fun <T> batch(sql: String, items: List<T>, bind: (java.sql.PreparedStatement, T) -> Unit) {
        if (items.isEmpty()) return
        conn.prepareStatement(sql).use { ps ->
            items.forEach { item ->
                bind(ps, item)
                ps.addBatch()
            }
            ps.executeBatch()
        }
    }

    internal suspend fun <T> writeTransaction(block: () -> T): T = withContext(Dispatchers.IO) {
        val result = synchronized(lock) {
            val prev = conn.autoCommit
            conn.autoCommit = false
            try {
                val r = block()
                conn.commit()
                r
            } catch (e: Throwable) {
                runCatching { conn.rollback() }
                throw e
            } finally {
                conn.autoCommit = prev
            }
        }
        catalogDao.notifyChanged()
        result
    }

    fun close() = synchronized(lock) {
        runCatching { conn.close() }
    }
}

class AlgoForgeApplication(dataDir: File = android.content.resolveDesktopDataDir()) : Application(dataDir) {
    internal val browser by lazy { DesktopBrowserController(this) }
    val leetCode by lazy { LeetCodeAccount(this) }
    val database: AlgoDatabase by lazy { AlgoDatabase(File(dataDir, "algoforge.db")) }
    val repository: AlgoRepository by lazy { AlgoRepository(this, database) }
}

class AlgoRepository(private val context: Context, private val db: AlgoDatabase) {
    val dao = db.dao()

    suspend fun importBundledCatalog() = withContext(Dispatchers.IO) {
        val root = JSONObject(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
        val hash = root.getString("catalogHash")
        if (dao.hasImport(hash)) return@withContext
        fun objects(key: String): List<JSONObject> =
            root.getJSONArray(key).let { array -> (0 until array.length()).map { array.getJSONObject(it) } }
        val phases = objects("phases").map { PhaseEntity(it.getString("id"), it.getInt("number"), it.getString("name")) }
        val patterns = objects("patterns").map {
            PatternEntity(
                it.getString("id"), it.getString("phaseId"),
                if (it.isNull("parentId")) null else it.getString("parentId"),
                it.getString("name"), it.getInt("sourceNumber"), it.getInt("sortOrder"),
                it.getString("guide"), it.getString("status"),
            )
        }
        val placements = objects("placements").map {
            PlacementEntity(
                it.getString("id"), it.getString("phaseId"), it.getString("patternId"),
                it.getString("problemId"), it.getInt("sortOrder"), it.getString("title"),
                it.getString("status"), it.getString("summary"), it.getString("body"),
                it.getString("officialUrl"), it.getString("difficulty"),
                it.getString("identityStatus"), it.getString("platformId"),
            )
        }
        val modules = objects("modules").map {
            InterviewModuleEntity(
                it.getString("id"), it.getString("phaseId"), it.getInt("sectionNumber"),
                it.getInt("sortOrder"), it.getString("title"), it.getString("body"), it.getString("status"),
            )
        }
        val solutions = objects("solutions").map {
            SolutionVersionEntity(
                it.getString("id"), it.getString("problemId"), it.getInt("version"),
                it.getString("status"), it.getString("evidence"), it.getString("code"), it.getString("body"),
            )
        }
        val questions = objects("challenges").map {
            ChallengeQuestionEntity(
                it.getString("id"), it.getString("problemId"), it.getString("summary"),
                it.getString("primaryPatternId"),
                it.getJSONArray("acceptedPatternIds").let { values -> (0 until values.length()).joinToString(",") { i -> values.getString(i) } },
                it.getString("explanation"), true,
            )
        }
        require(phases.size == 8 && patterns.size == 55 && placements.size == 600 && modules.size == 3)
        db.writeTransaction {
            dao.upsertPhasesSync(phases)
            dao.upsertPatternsSync(patterns)
            dao.upsertProblemsSync(objects("placements").map {
                ProblemEntity(it.getString("problemId"), it.getString("identityStatus"), it.getString("platformId").ifBlank { null })
            })
            dao.upsertPlacementsSync(placements)
            dao.upsertModulesSync(modules)
            val oldVersions = db.queryList("SELECT id, problemId, version, status, evidence, code, body FROM solution_version") { rs ->
                SolutionVersionEntity(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7))
            }.associateBy { it.id }
            solutions.forEach { incoming ->
                val existing = oldVersions[incoming.id]
                if (existing != null && existing != incoming) {
                    require(existing.copy(body = incoming.body) == incoming) {
                        "A solution's code, status or evidence changed without a new version number: ${incoming.id}"
                    }
                    require(dao.updateSolutionExplanationSync(incoming.id, incoming.code, incoming.status, incoming.evidence, incoming.body) == 1) {
                        "Could not update solution explanation: ${incoming.id}"
                    }
                }
            }
            dao.insertSolutionsSync(solutions)
            dao.upsertQuestionsSync(questions)
            dao.insertLedgerSync(ImportLedgerEntity(hash, System.currentTimeMillis(), placements.size))
        }
    }

    suspend fun setStatus(
        problemId: String,
        status: String,
        source: String = "PRACTICE",
        independent: Boolean = false,
        solutionViewed: Boolean = false,
        notes: String = "",
        hintUsed: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        require(status in setOf("NOT_STARTED", "ATTEMPTING", "SOLVED", "REVISIT"))
        val now = System.currentTimeMillis()
        db.writeTransaction {
            dao.upsertProgressSync(ProgressEntity(problemId, status, now))
            if (source == "REVISION") dao.removeRevisionSync(problemId)
            if (status == "NOT_STARTED") dao.upsertRevisionSync(RevisionPlanEntity(problemId, null, false))
            if (status != "NOT_STARTED") {
                dao.insertAttemptSync(
                    AttemptEntity(UUID.randomUUID().toString(), problemId, now, status, source, null, hintUsed, solutionViewed, independent, null, notes),
                )
            }
        }
    }

    suspend fun setBookmark(problemId: String, bookmarked: Boolean) =
        if (bookmarked) dao.upsertBookmark(BookmarkEntity(problemId, System.currentTimeMillis()))
        else dao.removeBookmark(problemId)

    suspend fun saveNote(problemId: String, text: String) =
        dao.upsertNote(UserNoteEntity(problemId, text, System.currentTimeMillis()))

    suspend fun planRevision(problemId: String, active: Boolean, plannedAt: Long? = null) =
        dao.upsertRevision(RevisionPlanEntity(problemId, plannedAt, active))

    suspend fun recordChallenge(questionId: String, selectedPatternId: String, correct: Boolean, responseMs: Long) =
        dao.insertChallengeAttempt(
            ChallengeAttemptEntity(UUID.randomUUID().toString(), questionId, selectedPatternId, correct, responseMs, System.currentTimeMillis(), true),
        )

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
            .put(
                "code_viewer",
                JSONObject()
                    .put("themeId", codeSettings.themeId)
                    .put("isDark", codeSettings.isDark)
                    .put("showLineNumbers", codeSettings.showLineNumbers)
                    .put("lineHighlightingEnabled", codeSettings.lineHighlightingEnabled)
                    .put("showFrameBackground", codeSettings.showFrameBackground)
                    .put("padding", codeSettings.padding.name)
                    .put("chrome", codeSettings.chrome.name)
                    .put("fontSizeSp", codeSettings.fontSizeSp.toDouble()),
            )
        root.put("state", state)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(root.toString(2)) }
            ?: error("Could not open backup destination")
    }

    suspend fun restoreBackup(uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Could not read backup")
        val root = JSONObject(text)
        val version = root.getInt("schemaVersion")
        require(version == 1 || version == 2) { "Unsupported backup version" }
        fun items(key: String): List<JSONObject> =
            root.getJSONArray(key).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        val progress = items("progress").map { ProgressEntity(it.getString("problemId"), it.getString("status"), it.getLong("updatedAt")) }
        val attempts = items("attempts").map {
            AttemptEntity(
                it.getString("id"), it.getString("problemId"), it.getLong("at"),
                it.getString("outcome"), it.getString("source"),
                if (it.isNull("durationMinutes")) null else it.getInt("durationMinutes"),
                it.getBoolean("hintUsed"), it.getBoolean("solutionViewed"),
                it.getBoolean("independentlySolved"),
                if (it.isNull("confidence")) null else it.getInt("confidence"),
                it.getString("notes"),
            )
        }
        val bookmarks = items("bookmarks").map { BookmarkEntity(it.getString("problemId"), it.getLong("at")) }
        val notes = items("notes").map { UserNoteEntity(it.getString("problemId"), it.getString("text"), it.getLong("updatedAt")) }
        val revisions = items("revisions").map { RevisionPlanEntity(it.getString("problemId"), if (it.isNull("plannedAt")) null else it.getLong("plannedAt"), it.getBoolean("active")) }
        val challenges = items("challengeAttempts").map {
            ChallengeAttemptEntity(
                it.getString("id"), it.getString("questionId"), it.getString("selectedPatternId"),
                it.getBoolean("correct"), it.getLong("responseMs"), it.getLong("at"), it.getBoolean("explanationViewed"),
            )
        }
        val known = dao.problemIds().toSet()
        val referenced = progress.map { it.problemId } + attempts.map { it.problemId } + bookmarks.map { it.problemId } + notes.map { it.problemId } + revisions.map { it.problemId }
        require(referenced.all { it in known }) { "Backup references problems absent from this catalog" }
        val knownQuestions = dao.questionIds().toSet()
        require(challenges.all { it.questionId in knownQuestions }) { "Backup references unavailable challenge questions" }
        require(progress.all { it.status in setOf("NOT_STARTED", "ATTEMPTING", "SOLVED", "REVISIT") }) { "Backup has invalid status" }
        db.writeTransaction {
            progress.forEach { dao.upsertProgressSync(it) }
            dao.importAttemptsSync(attempts)
            bookmarks.forEach { dao.upsertBookmarkSync(it) }
            notes.forEach { dao.upsertNoteSync(it) }
            revisions.forEach { dao.upsertRevisionSync(it) }
            dao.importChallengeAttemptsSync(challenges)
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
                            fontSizeSp = cv.optDouble("fontSizeSp", cur.fontSizeSp.toDouble()).toFloat().coerceIn(11f, 18f),
                        )
                    }
                }
            }
        }
        version
    }
}
