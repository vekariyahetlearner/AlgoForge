package com.algoforge.dsa

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DesktopSmokeTest {
    @Test
    fun bundledAssetsDatabaseAndBackupsWork() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("algoforge-desktop-test").toFile()
        try {
            val app = AlgoForgeApplication(tempDir)
            val course = app.readCourse()
            assertTrue("Expected >= 100 lessons, got ${course.lessons.size}", course.lessons.size >= 100)
            assertEquals(600, course.problems.size)
            assertTrue("Expected >= 180 demos, got ${course.demos.size}", course.demos.size >= 180)

            // Verify unrestricted web URL validation while keeping unsafe schemes blocked.
            assertTrue(isValidWebNavigationUrl("https://leetcode.com/problems/two-sum/"))
            assertTrue(isValidWebNavigationUrl("https://chatgpt.com/"))
            assertTrue(isValidWebNavigationUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
            assertTrue(isValidWebNavigationUrl("https://www.google.com/search?q=dsa"))
            assertTrue(isValidWebNavigationUrl("https://github.com/torvalds/linux"))
            assertTrue(isValidWebNavigationUrl("https://en.cppreference.com/w/"))
            assertFalse(isValidWebNavigationUrl("javascript:alert(1)"))
            assertFalse(isValidWebNavigationUrl("file:///etc/passwd"))

            // Verify multi-Google account parsing, origin checks, and AccountChooser URL generation.
            assertTrue(isTrustedGoogleAccountOrigin("https://accounts.google.com/AddSession"))
            assertTrue(isTrustedGoogleAccountOrigin("https://myaccount.google.com/"))
            assertTrue(isTrustedGoogleAccountOrigin("https://www.youtube.com/"))
            assertFalse(isTrustedGoogleAccountOrigin("http://accounts.google.com/"))
            assertFalse(isTrustedGoogleAccountOrigin("https://chatgpt.com/"))
            assertFalse(isTrustedGoogleAccountOrigin("https://accounts.google.com.evil.example/"))

            val sampleRaw = ")]}'\n" +
                """["gaia.l.a.r",[["gaia.l.a",1,"Het Personal","het.personal@gmail.com","//lh3.googleusercontent.com/a1",1,0,0,0,0],["gaia.l.a",1,"Het Work","het.work@gmail.com","https://lh3.googleusercontent.com/a2",0,0,0,0,0],["gaia.l.a",0,"Signed Out","old@gmail.com","",0,0,0,0,1]]]"""
            val parsedGoogle = parseGoogleListAccountsResponse(sampleRaw)
            assertEquals(3, parsedGoogle.size)
            assertEquals("het.personal@gmail.com", parsedGoogle[0].email)
            assertEquals("Het Personal", parsedGoogle[0].displayName)
            assertEquals("https://lh3.googleusercontent.com/a1", parsedGoogle[0].avatarUrl)
            assertTrue(parsedGoogle[0].signedIn)
            assertTrue(parsedGoogle[1].signedIn)
            assertFalse(parsedGoogle[2].signedIn)

            val domParsed = parseExtractedGoogleAccountsJson(
                """{"type":"dom","accounts":[{"email":"study@gmail.com","displayName":"Study","signedIn":true}]}""",
            )
            assertEquals(1, domParsed.size)
            assertEquals("study@gmail.com", domParsed.first().email)

            val switchUrl = buildGoogleAccountSwitchUrl("het.work@gmail.com", "https://www.youtube.com/")
            assertTrue(switchUrl.startsWith("https://accounts.google.com/AccountChooser?"))
            assertTrue(switchUrl.contains("Email=het.work%40gmail.com"))
            assertTrue(switchUrl.contains("continue=https%3A%2F%2Fwww.youtube.com%2F"))

            // Verify Google accounts & app bindings persist across app restart.
            app.browser.applyDetectedGoogleAccounts(parsedGoogle.take(2))
            app.browser.setDefaultGoogleAccount("het.work@gmail.com")
            app.browser.bindAppToGoogleAccount(BrowserServiceAccount.YOUTUBE, "het.work@gmail.com")
            app.browser.bindAppToGoogleAccount(BrowserServiceAccount.CHATGPT, "het.personal@gmail.com")
            app.browser.close()

            val reopenedApp = AlgoForgeApplication(tempDir)
            assertEquals(2, reopenedApp.browser.googleAccounts.size)
            assertEquals("het.work@gmail.com", reopenedApp.browser.defaultGoogleEmail)
            assertEquals("het.work@gmail.com", reopenedApp.browser.appGoogleBindings["youtube"])
            assertEquals("het.personal@gmail.com", reopenedApp.browser.appGoogleBindings["chatgpt"])
            reopenedApp.browser.removeGoogleAccount("het.personal@gmail.com")
            assertEquals(1, reopenedApp.browser.googleAccounts.size)
            assertNull(reopenedApp.browser.appGoogleBindings["chatgpt"])
            reopenedApp.browser.clearAllBrowserData()
            assertTrue(reopenedApp.browser.googleAccounts.isEmpty())
            assertNull(reopenedApp.browser.defaultGoogleEmail)
            reopenedApp.database.close()

            // Verify Desktop UpdateChecker selects Desktop-tagged releases cleanly without colliding with Android tags.
            val releasesJson = """
                [
                  {"tag_name":"v0.5.3","name":"AlgoForge 0.5.3 for Android","draft":false,"html_url":"https://example.invalid/v0.5.3","assets":[{"name":"AlgoForge.apk","browser_download_url":"https://example.invalid/AlgoForge.apk","size":116844835}]},
                  {"tag_name":"desktop-v0.5.10","name":"AlgoForge 0.5.10 for Linux Desktop","draft":false,"html_url":"https://example.invalid/desktop-v0.5.10","assets":[{"name":"algoforge_0.5.10-1_amd64.deb","browser_download_url":"https://example.invalid/algoforge.deb","size":350000000}]}
                ]
            """.trimIndent()
            val latestDesktop = parseLatestDesktopReleaseJson(releasesJson)
            assertNotNull(latestDesktop)
            assertEquals("desktop-v0.5.10", latestDesktop!!.tag)
            assertEquals("0.5.10", latestDesktop.version)
            assertTrue(compareSemVer("desktop-v0.5.10", "0.5.9") > 0)
            assertEquals(0, compareSemVer("desktop-v0.5.10", "0.5.10"))

            // Verify every lesson AND every problem JSON parses cleanly.
            course.lessons.forEach { lesson ->
                val blocks = app.readBlocks(lesson.id)
                assertTrue("Lesson ${lesson.id} should have blocks", blocks.isNotEmpty())
            }
            course.problems.forEach { problem ->
                val blocks = app.readBlocks(problem.id)
                assertTrue("Problem ${problem.id} should have blocks", blocks.isNotEmpty())
            }
            // Verify topic reviews asset parses cleanly.
            val reviewsJson = app.assets.open("topic_reviews.json").bufferedReader().use { it.readText() }
            assertTrue(reviewsJson.length > 100)

            // Verify bundled fonts, brand icon, clipboard lookup, and WebP decoding.
            assertNotNull(DesktopDisplayFont)
            assertNotNull(DesktopStudioDisplayFont)
            assertNotNull(DesktopReadingFont)
            assertNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream("brand/algoforge.png"))
            val firstDemo = course.demos.first()
            val firstDeck = app.readBlocks(firstDemo.lessonId)[firstDemo.block]
            val framePath = "art/s${firstDeck.label.toInt()}.webp"
            val frameBitmap = app.assets.open(framePath).use { BitmapFactory.decodeStream(it) }
            assertTrue("Decoded WebP width must be > 0", frameBitmap.width > 0)
            assertTrue("Decoded WebP height must be > 0", frameBitmap.height > 0)
            val composeBitmap = frameBitmap.asImageBitmap()
            assertEquals(frameBitmap.width, composeBitmap.width)
            assertNotNull(ClipboardCode(app))

            // Verify SQLite import and idempotency.
            app.repository.importBundledCatalog()
            app.repository.importBundledCatalog()
            val phases = app.repository.dao.phases().first()
            val patterns = app.repository.dao.patterns().first()
            val placements = app.repository.dao.placements().first()
            val modules = app.repository.dao.modules().first()
            assertEquals(8, phases.size)
            assertEquals(55, patterns.size)
            assertEquals(600, placements.size)
            assertEquals(3, modules.size)

            // Verify mutations and persistence across database reopen.
            val problemId = placements.first().problemId
            app.repository.setStatus(problemId, "SOLVED", independent = true, notes = "Desktop test")
            app.repository.setBookmark(problemId, true)
            app.repository.saveNote(problemId, "Remember hash map trade-off")
            app.repository.planRevision(problemId, true, System.currentTimeMillis() + 86_400_000L)
            assertEquals("SOLVED", app.repository.dao.progress().first().first { it.problemId == problemId }.status)
            assertEquals(1, app.repository.dao.bookmarks().first().size)
            assertEquals("Remember hash map trade-off", app.repository.dao.notes().first().first { it.problemId == problemId }.text)

            val backupFile = File(tempDir, "backup-v2.json")
            app.repository.exportBackup(Uri.fromFile(backupFile))
            assertTrue(backupFile.exists() && backupFile.length() > 100)
            app.database.close()

            // Restore into a fresh desktop data directory.
            val restoreDir = Files.createTempDirectory("algoforge-desktop-restore").toFile()
            try {
                val restoredApp = AlgoForgeApplication(restoreDir)
                restoredApp.repository.importBundledCatalog()
                val version = restoredApp.repository.restoreBackup(Uri.fromFile(backupFile))
                assertEquals(2, version)
                assertEquals("SOLVED", restoredApp.repository.dao.progress().first().first { it.problemId == problemId }.status)
                assertEquals(1, restoredApp.repository.dao.bookmarks().first().size)
                assertEquals("Remember hash map trade-off", restoredApp.repository.dao.notes().first().first { it.problemId == problemId }.text)
                restoredApp.database.close()
            } finally {
                restoreDir.deleteRecursively()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rendersDesktopScreensOffscreen() = runBlocking<Unit>(Dispatchers.Default) {
        val tempDir = Files.createTempDirectory("algoforge-desktop-ui").toFile()
        val outDir = File("build/test-screenshots").apply { mkdirs() }
        try {
            val app = AlgoForgeApplication(tempDir)
            val vm = AlgoViewModel(app)
            vm.completeOnboarding()
            var waited = 0
            while (!vm.imported && vm.loadError == null && waited < 150) {
                delay(100)
                waited++
            }
            assertNull("Course load failed: ${vm.loadError}", vm.loadError)
            assertTrue("Timed out waiting for catalog import", vm.imported)

            suspend fun savePng(name: String, width: Int, height: Int, style: String, mode: String) = withContext(Dispatchers.Main) {
                vm.chooseAppStyle(style)
                vm.setTheme(mode)
                val scene = ImageComposeScene(width = width, height = height, density = Density(1f)) {
                    AlgoDesktopRoot(app, vm)
                }
                try {
                    val image = scene.render(System.nanoTime())
                    val second = scene.render(System.nanoTime() + 16_000_000L)
                    val bytes = (second.encodeToData(EncodedImageFormat.PNG) ?: image.encodeToData(EncodedImageFormat.PNG))!!.bytes
                    File(outDir, name).writeBytes(bytes)
                } finally {
                    scene.close()
                }
            }

            savePng("pc-today-classic.png", 1280, 820, "Classic", "Light")
            savePng("pc-today-studio-dark.png", 1280, 820, "Studio", "Dark")
            savePng("pc-today-pixel.png", 1280, 820, "Pixel", "Light")

            // Render the new 3-column full-lesson desktop Reader (Java for DSA or lesson 11) in Studio Dark at 1600x900!
            val targetLesson = vm.course.lessons.firstOrNull { it.title.contains("Java", ignoreCase = true) } ?: vm.course.lessons.first()
            vm.chooseAppStyle("Studio")
            vm.setTheme("Dark")
            val readerScene = ImageComposeScene(width = 1600, height = 900, density = Density(1f)) {
                val nav = rememberNavController()
                androidx.compose.runtime.CompositionLocalProvider(LocalContext provides app) {
                    ForgeTheme(vm.appearance, vm.appStyle) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.fillMaxSize().background(Cream),
                        ) {
                            Reader(vm, nav, DpSize(1200.dp, 900.dp), targetLesson)
                        }
                    }
                }
            }
            try {
                // Give produceState(lessonBlocks) time to load on IO and recompose
                var rBytes: ByteArray? = null
                for (step in 0..8) {
                    delay(80)
                    val img = readerScene.render(System.nanoTime() + step * 16_000_000L)
                    rBytes = img.encodeToData(EncodedImageFormat.PNG)?.bytes
                }
                File(outDir, "pc-lesson-reader-wide.png").writeBytes(rBytes!!)
            } finally {
                readerScene.close()
            }

            // Verify normal multi-tab browser navigation, homepage, and account center UI.
            app.browser.applyDetectedGoogleAccounts(
                listOf(
                    GoogleAccountProfile("het.personal@gmail.com", "Het Personal", authUserIndex = 0, signedIn = true),
                    GoogleAccountProfile("het.study@gmail.com", "Het Study", authUserIndex = 1, signedIn = true),
                ),
            )
            app.browser.setDefaultGoogleAccount("het.personal@gmail.com")
            app.browser.openHome()
            assertTrue(app.browser.isOpen)
            assertTrue(app.browser.activeTab.isHome)
            savePng("pc-browser-home.png", 1360, 820, "Classic", "Light")

            app.browser.openAccountCenter()
            assertTrue(app.browser.showAccountCenter)
            savePng("pc-account-center.png", 1360, 820, "Classic", "Light")

            // Render full AccountScreen in Studio Dark with 2 Google accounts.
            withContext(Dispatchers.Main) {
                vm.chooseAppStyle("Studio")
                vm.setTheme("Dark")
                val acctScene = ImageComposeScene(width = 1280, height = 820, density = Density(1f)) {
                    val nav = rememberNavController()
                    androidx.compose.runtime.CompositionLocalProvider(LocalContext provides app) {
                        ForgeTheme(vm.appearance, vm.appStyle) {
                            androidx.compose.foundation.layout.Box(
                                androidx.compose.ui.Modifier.fillMaxSize().background(Cream),
                            ) {
                                AccountScreen(vm, nav)
                            }
                        }
                    }
                }
                try {
                    val i1 = acctScene.render(System.nanoTime())
                    val i2 = acctScene.render(System.nanoTime() + 16_000_000L)
                    val bytes = (i2.encodeToData(EncodedImageFormat.PNG) ?: i1.encodeToData(EncodedImageFormat.PNG))!!.bytes
                    File(outDir, "pc-account-center-full.png").writeBytes(bytes)
                } finally {
                    acctScene.close()
                }
            }

            // Verify sidebar tab switching returns from a problem page back to Problems cleanly.
            withContext(Dispatchers.Main) {
                var navRef: androidx.navigation.NavHostController? = null
                val navScene = ImageComposeScene(width = 1280, height = 820, density = Density(1f)) {
                    AlgoDesktopRoot(app, vm) { navRef = it }
                }
                try {
                    navScene.render(System.nanoTime())
                    val nav = requireNotNull(navRef) { "NavHostController not initialized" }
                    val problemId = vm.course.problems.first().id
                    nav.switchTab("problems")
                    navScene.render(System.nanoTime() + 16_000_000L)
                    assertEquals("problems", nav.currentDestination?.route)

                    nav.navigate("problem/$problemId")
                    navScene.render(System.nanoTime() + 32_000_000L)
                    assertTrue(nav.currentDestination?.route?.startsWith("problem/") == true)

                    // Clicking "Problems" on the sidebar while on a problem must return to "problems".
                    nav.switchTab("problems")
                    navScene.render(System.nanoTime() + 48_000_000L)
                    assertEquals("problems", nav.currentDestination?.route)

                    // Switching to another tab and back must also land cleanly on "problems", not a stale subpage.
                    nav.navigate("problem/$problemId")
                    navScene.render(System.nanoTime() + 64_000_000L)
                    nav.switchTab("roadmap")
                    navScene.render(System.nanoTime() + 80_000_000L)
                    assertEquals("roadmap", nav.currentDestination?.route)
                    nav.switchTab("problems")
                    navScene.render(System.nanoTime() + 96_000_000L)
                    assertEquals("problems", nav.currentDestination?.route)
                } finally {
                    navScene.close()
                }
            }

            app.browser.navigateAddress("https://github.com/torvalds/linux")
            assertFalse(app.browser.showAccountCenter)
            assertFalse(app.browser.activeTab.isHome)
            assertEquals("https://github.com/torvalds/linux", app.browser.currentUrl)

            // Verify all app links route into the in-app browser cleanly.
            app.external("https://github.com/vekariyahetlearner/AlgoForge/releases")
            assertTrue(app.browser.tabs.any { !it.isHome && it.url == "https://github.com/vekariyahetlearner/AlgoForge/releases" })

            app.browser.openYouTubeSearch("two sum leetcode")
            assertTrue(app.browser.currentUrl.startsWith("https://www.youtube.com/results?search_query="))
            assertTrue(app.browser.tabs.size >= 2)

            // Closing all tabs down to the last one closes the split browser panel.
            while (app.browser.tabs.size > 1) {
                app.browser.closeTab(app.browser.activeTabId)
                assertTrue(app.browser.isOpen)
            }
            assertEquals(1, app.browser.tabs.size)
            app.browser.closeTab(app.browser.activeTabId)
            assertFalse(app.browser.isOpen)
            assertFalse(app.browser.showAccountCenter)
            assertEquals(1, app.browser.tabs.size)
            assertTrue(app.browser.activeTab.isHome)

            assertTrue(File(outDir, "pc-today-classic.png").length() > 10_000)
            assertTrue(File(outDir, "pc-today-studio-dark.png").length() > 10_000)
            assertTrue(File(outDir, "pc-today-pixel.png").length() > 10_000)
            assertTrue(File(outDir, "pc-browser-home.png").length() > 10_000)
            assertTrue(File(outDir, "pc-account-center.png").length() > 10_000)
            assertTrue(File(outDir, "pc-account-center-full.png").length() > 10_000)
            app.browser.shutdown()
            app.database.close()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
