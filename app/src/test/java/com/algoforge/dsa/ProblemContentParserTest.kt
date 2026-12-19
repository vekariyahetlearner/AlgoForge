package com.algoforge.dsa

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProblemContentParserTest {
    private fun loadCatalogPlacementsAndSolutions(): Pair<List<PlacementEntity>, Map<String, SolutionVersionEntity>> {
        val candidates = listOf(
            File("src/main/assets/catalog.json"),
            File("app/src/main/assets/catalog.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate catalog.json from ${File(".").absolutePath}")
        val root = JSONObject(file.readText())
        val placementsArr = root.getJSONArray("placements")
        val placements = (0 until placementsArr.length()).map { i ->
            val o = placementsArr.getJSONObject(i)
            PlacementEntity(
                id = o.getString("id"),
                phaseId = o.getString("phaseId"),
                patternId = o.getString("patternId"),
                problemId = o.getString("problemId"),
                sortOrder = o.getInt("sortOrder"),
                title = o.getString("title"),
                contentStatus = o.getString("status"),
                summary = o.getString("summary"),
                body = o.getString("body"),
                officialUrl = o.getString("officialUrl"),
                difficulty = o.getString("difficulty"),
                identityStatus = o.getString("identityStatus"),
                platformId = o.getString("platformId"),
            )
        }
        val solArr = root.getJSONArray("solutions")
        val solutions = (0 until solArr.length()).map { i ->
            val o = solArr.getJSONObject(i)
            SolutionVersionEntity(
                id = o.getString("id"),
                problemId = o.getString("problemId"),
                version = o.getInt("version"),
                status = o.getString("status"),
                evidence = o.getString("evidence"),
                code = o.getString("code"),
                body = o.getString("body"),
            )
        }.groupBy { it.problemId }.mapValues { (_, list) -> list.maxBy { it.version } }
        return placements to solutions
    }

    @Test
    fun parsesAllPlacementsWithPreservedStatementsAndSolutions() {
        val (placements, solutions) = loadCatalogPlacementsAndSolutions()
        assertEquals(600, placements.size)
        assertEquals(600, solutions.size)
        assertEquals(600, placements.count { it.contentStatus == "DRAFT" })
        assertTrue(solutions.values.all { it.code.isNotBlank() && it.body.isNotBlank() })

        val maxOnes = placements.first { it.id == "p01-s01-001" }
        val maxOnesSol = solutions["p01-s01-001"]
        val parsedMaxOnes = parseProblemDetail(maxOnes, maxOnesSol)
        assertTrue(parsedMaxOnes.statement.isNotBlank())
        assertTrue(maxOnesSol != null && maxOnesSol.code.isNotBlank())

        // Verify all 23 imported problems parse Dry Run under walkthroughs and exact Auxiliary Space
        for (i in 1..23) {
            val pid = "p01-s01-%03d".format(i)
            val p = placements.first { it.id == pid }
            val s = solutions[pid]
            assertNotNull("Missing solution for $pid", s)
            val detail = parseProblemDetail(p, s)
            assertTrue("Missing dry run walkthrough for $pid", detail.walkthroughs.isNotEmpty())
            assertTrue("Invalid timeLabel '${detail.complexity.timeLabel}' for $pid", detail.complexity.timeLabel != "See derivation" && detail.complexity.timeLabel != "Pending")
            assertTrue("Invalid spaceLabel '${detail.complexity.spaceLabel}' for $pid", detail.complexity.spaceLabel != "See derivation" && detail.complexity.spaceLabel != "Pending")
        }

        assertEquals("O(1)", parsedMaxOnes.complexity.spaceLabel)
        assertEquals("[1,1,0,1,1,1]", parsedMaxOnes.walkthroughs.first().inputBanner)

        val strStr = parseProblemDetail(placements.first { it.id == "p01-s01-004" }, solutions["p01-s01-004"])
        assertEquals("O(n+m)", strStr.complexity.timeLabel)
        assertEquals("O(m)", strStr.complexity.spaceLabel)

        val zigzag = parseProblemDetail(placements.first { it.id == "p01-s01-017" }, solutions["p01-s01-017"])
        assertEquals("O(n)", zigzag.complexity.spaceLabel)
        assertTrue(zigzag.walkthroughs.first().steps.any { !it.codeBlock.isNullOrBlank() })

        val countAndSay = parseProblemDetail(placements.first { it.id == "p01-s01-018" }, solutions["p01-s01-018"])
        assertEquals("Proportional to L", countAndSay.complexity.timeLabel)
        assertEquals("O(L)", countAndSay.complexity.spaceLabel)
        assertNotNull(countAndSay.walkthroughs.first().table)

        val guessWord = parseProblemDetail(placements.first { it.id == "p01-s01-023" }, solutions["p01-s01-023"])
        assertEquals("O(N)", guessWord.complexity.spaceLabel)
        assertEquals("Dry Run (Illustrative)", guessWord.walkthroughs.first().title)
        assertTrue(!solutions["p01-s01-023"]!!.body.contains("Completion checklist"))

        for (i in 1..22) {
            val pid = "p01-s02-%03d".format(i)
            val placement = placements.first { it.id == pid }
            val solution = solutions[pid]
            assertNotNull("Missing hashing solution for $pid", solution)
            val detail = parseProblemDetail(placement, solution)
            assertTrue("Missing hashing dry run for $pid", detail.walkthroughs.isNotEmpty())
            assertTrue("Missing time complexity for $pid", detail.complexity.timeLabel != "Pending" && detail.complexity.timeLabel != "See derivation")
            assertTrue("Missing space complexity for $pid", detail.complexity.spaceLabel != "Pending" && detail.complexity.spaceLabel != "See derivation")
        }
        for (i in 1..4) {
            val pid = "p01-s03-%03d".format(i)
            val placement = placements.first { it.id == pid }
            val detail = parseProblemDetail(placement, solutions[pid])
            assertEquals("Missing Sorting dry runs for $pid", if (i <= 2) 3 else 2, detail.walkthroughs.size)
            assertTrue("Missing Sorting approach for $pid", detail.approachSummary.isNotBlank())
            assertTrue("Missing Sorting time for $pid", detail.complexity.timeLabel.startsWith("O("))
            assertTrue("Missing Sorting space for $pid", detail.complexity.spaceLabel.startsWith("O("))
        }
        val twoSum = parseProblemDetail(placements.first { it.id == "p01-s02-002" }, solutions["p01-s02-002"])
        assertTrue(twoSum.statement.contains("array of integers"))
        assertTrue(twoSum.examples.isNotEmpty())
        assertEquals("O(n)", twoSum.complexity.timeLabel)
        assertEquals("O(n)", twoSum.complexity.spaceLabel)
        assertTrue(twoSum.approachSummary.contains("HashMap Complement"))
        val hashMap = parseProblemDetail(placements.first { it.id == "p01-s02-001" }, solutions["p01-s02-001"])
        assertTrue(hashMap.statement.contains("put"))
        assertEquals(1, hashMap.examples.size)
        assertTrue(hashMap.examples.first().input.contains("MyHashMap"))
        assertTrue(hashMap.examples.first().output.contains("null"))
        val shifted = parseProblemDetail(placements.first { it.id == "p01-s02-020" }, solutions["p01-s02-020"])
        assertTrue(shifted.statement.contains("group strings"))
        assertTrue(shifted.examples.isNotEmpty())
        assertTrue(shifted.examples.first().isAccessibleLabel)
    }

    @Test
    fun handlesPendingPlacementGracefully() {
        val pending = PlacementEntity("p01-s02-017", "phase1", "s02", "p01-s02-017", 17, "Isomorphic Strings", "PENDING", "", "", "https://leetcode.com/problems/isomorphic-strings/", "Easy", "VERIFIED", "205")
        val parsed = parseProblemDetail(pending, null)
        assertEquals("", parsed.statement)
        assertTrue(parsed.examples.isEmpty())
        assertTrue(parsed.walkthroughs.isEmpty())
        assertEquals("Pending", parsed.complexity.timeLabel)
        assertNull(parsed.signature)
    }
}
