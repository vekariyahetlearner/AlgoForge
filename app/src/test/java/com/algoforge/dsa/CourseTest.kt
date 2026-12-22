package com.algoforge.dsa

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CourseTest {
    @Test fun everyLessonIsReachableAndHasItsMedia() {
        val app = RuntimeEnvironment.getApplication()
        val course = app.readCourse()
        assertEquals(600,course.exercises.size)
        assertEquals(110,course.readings.size)
        assertEquals("Introduction to DSA",course.topics.first().name)
        assertTrue(course.topics.none { it.name=="Welcome" })
        assertTrue(course.problems.all { it.leetcode.startsWith("https://leetcode.com/") })
        val index = app.assets.open("course/index.json").bufferedReader().use { it.readText() }
        assertFalse(index.contains("algomaster.io", ignoreCase=true))
        assertEquals(course.problems,course.topics.flatMap { it.problems })
        assertEquals(course.lessons.toSet(),course.topics.flatMap { it.lessons }.toSet())
        val art = app.assets.list("art")!!.toSet()
        val used = mutableSetOf<String>()
        var frames = 0
        course.lessons.forEach { lesson ->
            val blocks = app.readBlocks(lesson.id)
            assertTrue(blocks.isNotEmpty())
            val sections = chapters(blocks)
            assertEquals(blocks,sections.flatMap { blocks.subList(it.start,it.end) })
            assertTrue(sections.all { it.end>it.start })
            assertEquals(lesson.decks,blocks.count { it.type=="deck" })
            lesson.players.forEach { demo ->
                val b=blocks[demo.block]
                assertEquals(lesson.id,demo.lessonId)
                assertEquals("deck",b.type)
                assertEquals(b.text,demo.title)
                assertEquals(b.captions.size,demo.frames)
                assertTrue(demo.frames>1 && b.captions.none { it.isBlank() })
                assertTrue(b.firstStep in 0..1)
            }
            blocks.forEach { block ->
                when (block.type) {
                    "deck" -> {
                        assertEquals(frames,block.label.toInt())
                        block.captions.forEach { used.add("s${frames++}.webp") }
                    }
                    "figure" -> used.add("${block.text}.webp")
                    "link" -> if (!block.text.startsWith("https://")) assertNotNull(course.title(block.text))
                }
            }
        }
        assertEquals(2827,frames)
        assertEquals(335,used.count { it.startsWith("f") })
        assertEquals(186,course.demos.size)
        assertEquals(186,course.lessons.sumOf { it.decks })
        assertEquals(used,art)
    }

    @Test fun savedPosterPositionsMoveToTheMatchingPlayer() {
        val app = RuntimeEnvironment.getApplication()
        val course = app.readCourse()
        assertEquals(98,course.lessons.sumOf { it.oldPosters.size })
        course.lessons.forEach { lesson ->
            val blocks = app.readBlocks(lesson.id)
            lesson.oldPosters.forEach { poster ->
                assertEquals(lesson.migratePosition(poster),lesson.migratePosition(poster+1))
                assertEquals("deck",blocks[lesson.migratePosition(poster+1)-1].type)
            }
        }
    }

    @Test fun problemPagesUseStudioTextAndCodeInSourceOrder() {
        val app = RuntimeEnvironment.getApplication()
        val course = app.readCourse()
        var solutions = 0
        var examples = 0
        var hints = 0
        course.problems.forEachIndexed { i,problem ->
            assertEquals(i+1,problem.number)
            val blocks = app.readBlocks(problem.id)
            assertEquals("Understanding the Problem",blocks.first().text)
            assertEquals("text",blocks[1].type)
            val page = requireNotNull(blocks.last().statement)
            assertTrue(page.intro.isNotBlank() && page.constraints.isNotEmpty())
            assertTrue(page.examples.isNotEmpty() && page.hints.isNotEmpty())
            assertTrue(page.examples.all { it.fields.isNotEmpty() })
            examples += page.examples.size
            hints += page.hints.size
            val approaches = blocks.approaches()
            assertTrue(problem.title,approaches.all { it.steps.isNotEmpty() })
            assertTrue(problem.title,approaches.all { it.code.isNotEmpty() || problem.number==454 && "Naive" in it.title })
            assertTrue(problem.title,approaches.isNotEmpty())
            val preferred = approaches[approaches.preferredCodeIndex()]
            assertTrue(problem.title, preferred.code.any { it.label == "C++" && it.text.isNotBlank() })
            if (approaches.any { it.title.contains("Optimal", ignoreCase = true) }) assertTrue(problem.title, preferred.title.contains("Optimal", ignoreCase = true))
            val code = approaches.flatMap { it.blocks }.filter { it.type=="solution" }
            assertTrue(problem.title,code.isNotEmpty())
            assertTrue(code.all { it.label=="C++" && "public:" in it.text })
            solutions+=code.size
        }
        assertEquals(1567,solutions)
        assertEquals(1440,examples)
        assertEquals(2316,hints)
        assertEquals("Design HashMap",course.problems[23].title)
        assertTrue(app.readBlocks(course.problems.first().id).approaches().last().blocks
            .any { it.type=="solution" && "findMaxConsecutiveOnes" in it.text && it.label=="C++" })
    }

    @Test fun sparseTreeUsesOnlyNonNullParents() {
        val tree = treeNodes(listOf("1","null","2","3"))
        assertEquals(listOf(-1,0,1),tree.map { it.parent })
        assertEquals(listOf(0,2,1),tree.map { it.column })
        assertTrue(treeNodes(listOf("null")).isEmpty())
    }
}
