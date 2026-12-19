package com.algoforge.dsa

import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogImportTest {
    @Test fun importsAuthoredSolutionsAndPreservesInventory(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication() as AlgoForgeApplication
        val repo = app.repository
        repo.importBundledCatalog()
        assertEquals(8, repo.dao.phases().first().size)
        val placements = repo.dao.placements().first()
        val patterns = repo.dao.patterns().first()
        val modules = repo.dao.modules().first()
        val solutions = repo.dao.solutions().first()
        assertEquals(600, placements.size)
        assertEquals(55, patterns.size)
        assertEquals(3, modules.size)
        assertEquals(600, solutions.size)
        assertEquals(600, placements.count { it.contentStatus == "DRAFT" })
        assertTrue(solutions.all { it.code.isNotBlank() && it.body.isNotBlank() })
        assertEquals(600, placements.count { it.identityStatus == "VERIFIED" })
        assertEquals(0, repo.dao.eligibleQuestions().first().size)

        val id = placements.first().problemId
        repo.setStatus(id, "SOLVED", independent = true)
        val before = repo.dao.attempts().first().size
        repo.importBundledCatalog()
        assertEquals(600, repo.dao.placements().first().size)
        assertEquals(600, repo.dao.solutions().first().size)
        assertEquals(before, repo.dao.attempts().first().size)
        assertTrue(repo.dao.progress().first().any { it.problemId == id && it.status == "SOLVED" })

        // A previous APK may hold an older explanation for the same code version.
        val original = solutions.first { it.problemId == id }
        repo.dao.updateSolutionExplanation(original.id, original.code, original.status, original.evidence, "older explanation")
        app.database.openHelper.writableDatabase.execSQL("DELETE FROM import_ledger")
        repo.importBundledCatalog()
        assertEquals(original.body, repo.dao.solutions().first().first { it.id == original.id }.body)
        assertEquals(before, repo.dao.attempts().first().size)
        assertTrue(repo.dao.progress().first().any { it.problemId == id && it.status == "SOLVED" })

        // Code edits still require a new solution version; the import must reject them.
        val sqlite = app.database.openHelper.writableDatabase
        sqlite.execSQL("UPDATE solution_version SET code = ? WHERE id = ?", arrayOf("tampered code", original.id))
        sqlite.execSQL("DELETE FROM import_ledger")
        var rejectedCodeChange = false
        try {
            repo.importBundledCatalog()
        } catch (_: IllegalArgumentException) {
            rejectedCodeChange = true
        }
        assertTrue(rejectedCodeChange)
        assertEquals(before, repo.dao.attempts().first().size)
        sqlite.execSQL("UPDATE solution_version SET code = ? WHERE id = ?", arrayOf(original.code, original.id))
        repo.importBundledCatalog()

        val backup = File.createTempFile("algoforge-test", ".json")
        repo.exportBackup(Uri.fromFile(backup))
        assertEquals(1, JSONObject(backup.readText()).getInt("schemaVersion"))
        repo.restoreBackup(Uri.fromFile(backup))
        assertEquals(before, repo.dao.attempts().first().size)
        backup.delete()
        app.database.close()
    }

    @Test fun migration1To2DeletesOldSolutionsAndPreservesUserProgress(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-test.db"
        context.deleteDatabase(dbName)

        // Create a v1 database with old solution_version rows and user progress
        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `phase` (`id` TEXT NOT NULL, `number` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `pattern` (`id` TEXT NOT NULL, `phaseId` TEXT NOT NULL, `parentId` TEXT, `name` TEXT NOT NULL, `sourceNumber` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `guide` TEXT NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `problem` (`id` TEXT NOT NULL, `identityStatus` TEXT NOT NULL, `platformId` TEXT, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `placement` (`id` TEXT NOT NULL, `phaseId` TEXT NOT NULL, `patternId` TEXT NOT NULL, `problemId` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `title` TEXT NOT NULL, `contentStatus` TEXT NOT NULL, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `officialUrl` TEXT NOT NULL, `difficulty` TEXT NOT NULL, `identityStatus` TEXT NOT NULL, `platformId` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `interview_module` (`id` TEXT NOT NULL, `phaseId` TEXT NOT NULL, `sectionNumber` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `solution_version` (`id` TEXT NOT NULL, `problemId` TEXT NOT NULL, `version` INTEGER NOT NULL, `status` TEXT NOT NULL, `evidence` TEXT NOT NULL, `code` TEXT NOT NULL, `body` TEXT NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `progress` (`problemId` TEXT NOT NULL, `status` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `independentlySolved` INTEGER NOT NULL, PRIMARY KEY(`problemId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `attempt` (`id` TEXT NOT NULL, `problemId` TEXT NOT NULL, `source` TEXT NOT NULL, `outcome` TEXT NOT NULL, `independentlySolved` INTEGER NOT NULL, `solutionViewed` INTEGER NOT NULL, `hintUsed` INTEGER NOT NULL, `durationSec` INTEGER NOT NULL, `notes` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `bookmark` (`problemId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`problemId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_note` (`problemId` TEXT NOT NULL, `text` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`problemId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `revision_plan` (`problemId` TEXT NOT NULL, `plannedAt` INTEGER, `active` INTEGER NOT NULL, PRIMARY KEY(`problemId`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `challenge_question` (`id` TEXT NOT NULL, `problemId` TEXT NOT NULL, `summary` TEXT NOT NULL, `primaryPatternId` TEXT NOT NULL, `acceptedPatternIds` TEXT NOT NULL, `explanation` TEXT NOT NULL, `eligible` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `challenge_attempt` (`id` TEXT NOT NULL, `questionId` TEXT NOT NULL, `selectedPatternId` TEXT NOT NULL, `correct` INTEGER NOT NULL, `responseMs` INTEGER NOT NULL, `at` INTEGER NOT NULL, `explanationViewed` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `import_ledger` (`catalogHash` TEXT NOT NULL, `importedAt` INTEGER NOT NULL, `placementCount` INTEGER NOT NULL, PRIMARY KEY(`catalogHash`))")

                        db.execSQL("INSERT INTO `solution_version` VALUES ('p01-s01-001-v1', 'p01-s01-001', 1, 'DRAFT', 'LOCAL_TESTED', 'class Solution {};', 'old body')")
                        db.execSQL("INSERT INTO `solution_version` VALUES ('p01-s01-001-v2', 'p01-s01-001', 2, 'VERIFIED', 'OFFICIAL', 'class Solution {};', 'old body 2')")
                        db.execSQL("INSERT INTO `progress` VALUES ('p01-s01-001', 'SOLVED', 1000, 1)")
                        db.execSQL("INSERT INTO `attempt` VALUES ('att-1', 'p01-s01-001', 'PRACTICE', 'SOLVED', 1, 0, 0, 120, 'great', 1000)")
                        db.execSQL("INSERT INTO `bookmark` VALUES ('p01-s01-001', 1000)")
                        db.execSQL("INSERT INTO `user_note` VALUES ('p01-s01-001', 'keep my note', 1000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val db = v1Helper.writableDatabase
        AlgoDatabase.MIGRATION_1_2.migrate(db)

        db.query("SELECT COUNT(*) FROM solution_version").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM progress WHERE problemId = 'p01-s01-001' AND status = 'SOLVED'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM attempt").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM bookmark").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT text FROM user_note WHERE problemId = 'p01-s01-001'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("keep my note", c.getString(0))
        }
        db.close()
        context.deleteDatabase(dbName)
        Unit
    }
}
