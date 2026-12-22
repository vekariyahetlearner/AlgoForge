package com.algoforge.dsa

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewFeaturesTest {
    @Test fun codeScrollKeepsVerticalDragAndFlingAtBothEdges() = runBlocking {
        for (direction in listOf(-1f, 1f)) {
            val remainder = 120f * direction
            assertEquals(Offset(0f, remainder), CodeScrollBoundary.onPostScroll(
                Offset.Zero, Offset(10f, remainder), NestedScrollSource.UserInput))
            assertEquals(Velocity(0f, remainder), CodeScrollBoundary.onPostFling(
                Velocity.Zero, Velocity(20f, remainder)))
        }
    }

    @Test fun flashcardPagesWrapAtTheEndsOfEachDeck() {
        assertEquals(0, deckIndex(0, 0))
        assertEquals(0, deckIndex(0, 1))
        for (count in listOf(2, 3, 99, 600)) {
            assertEquals(count - 1, deckIndex(0, count))
            for (page in 1..count) assertEquals(page - 1, deckIndex(page, count))
            assertEquals(0, deckIndex(count + 1, count))
        }
    }

    @Test fun remindersKeepTheUpcomingMinuteAndUseLocalTimeTomorrow() {
        val now = java.time.ZonedDateTime.parse("2026-12-23T19:59:45+05:30[Asia/Kolkata]")
        val eight = now.plusSeconds(15)
        assertEquals(eight, nextReminder(now, 20, 0))
        assertEquals(eight.plusDays(1), nextReminder(eight, 20, 0))
    }

    @Test fun updatesRecomputeStatusAfterUpgrade() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("updates_v1", 0).edit()
            .putString("status", "Update available: v0.5.0")
            .putString("cached", """{"tag":"v0.5.0","version":"0.5.0","pageUrl":"","apkUrl":""}""")
            .apply()
        val updates = UpdateChecker(app)
        assertNull(updates.available)
        assertTrue(updates.status.contains(BuildConfig.VERSION_NAME))
    }

    @Test fun semVerComparisonHandlesPrefixesAndLength() {
        assertTrue(compareSemVer("v0.5.0", "0.4.4") > 0)
        assertTrue(compareSemVer("1.0", "0.9.9") > 0)
        assertEquals(0, compareSemVer("v0.4.4", "0.4.4"))
        assertTrue(compareSemVer("0.4.3", "0.4.4") < 0)
        assertTrue(compareSemVer("0.10.0", "0.9.9") > 0)
    }

    @Test fun fullBackupV2ExportsAndRestoresStateAndPrefs(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication() as AlgoForgeApplication
        app.repository.importBundledCatalog()
        val id = app.repository.dao.problemIds().first()
        app.repository.setStatus(id, "SOLVED", independent = true)

        val coursePrefs = app.getSharedPreferences("course", 0)
        coursePrefs.edit().putString("appStyle", "Studio").putInt("weeklyGoal", 6).putBoolean("onboarded", true).apply()
        val reading = app.getSharedPreferences("reading_tools", 0)
        reading.edit().putInt("font", 20).putLong("done/r1/0", 12345L).apply()
        val reminders = app.getSharedPreferences("reminders_v1", 0)
        reminders.edit().putBoolean("enabled", true).putInt("hour", 19).putInt("minute", 30).apply()

        val tmpFile = File.createTempFile("af_v2_backup", ".json", app.cacheDir)
        try {
            app.repository.exportBackup(Uri.fromFile(tmpFile))
            val json = tmpFile.readText()
            assertTrue(json.contains("\"schemaVersion\": 2"))
            assertTrue(json.contains("\"reading_tools\""))
            assertTrue(json.contains("\"reminders_v1\""))

            // Wipe prefs before restore to prove v2 restores everything cleanly
            coursePrefs.edit().clear().apply()
            reading.edit().clear().apply()
            reminders.edit().clear().apply()

            val restoredVersion = app.repository.restoreBackup(Uri.fromFile(tmpFile))
            assertEquals(2, restoredVersion)
            assertEquals("Studio", coursePrefs.getString("appStyle", null))
            assertEquals(6, coursePrefs.getInt("weeklyGoal", -1))
            assertTrue(coursePrefs.getBoolean("onboarded", false))
            assertEquals(20, reading.getInt("font", -1))
            assertEquals(12345L, reading.getLong("done/r1/0", -1L))
            assertTrue(reminders.getBoolean("enabled", false))
            assertEquals(19, reminders.getInt("hour", -1))
            assertEquals(30, reminders.getInt("minute", -1))
        } finally {
            tmpFile.delete()
            app.database.close()
        }
    }

    @Test fun backupV1RemainsBackwardCompatible(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication() as AlgoForgeApplication
        app.repository.importBundledCatalog()
        val tmpFile = File.createTempFile("af_v1_backup", ".json", app.cacheDir)
        try {
            tmpFile.writeText(
                """{"schemaVersion":1,"exportedAt":1000,"progress":[],"attempts":[],"bookmarks":[],"notes":[],"revisions":[],"challengeAttempts":[]}"""
            )
            assertEquals(1, app.repository.restoreBackup(Uri.fromFile(tmpFile)))
        } finally {
            tmpFile.delete()
            app.database.close()
        }
    }

    @Test fun reminderPreferencesPersistTimeAndFormat() {
        val app = RuntimeEnvironment.getApplication()
        val rp = ReminderPreferences(app)
        rp.set(false, 20, 0, app)
        assertEquals("8:00 PM", rp.formattedTime())
        rp.set(false, 8, 5, app)
        assertEquals("8:05 AM", rp.formattedTime())
        rp.set(false, 0, 0, app)
        assertEquals("12:00 AM", rp.formattedTime())
    }
}
