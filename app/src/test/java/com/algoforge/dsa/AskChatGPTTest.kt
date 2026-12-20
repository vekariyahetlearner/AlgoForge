package com.algoforge.dsa

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class AskChatGPTTest {
    @Test fun onlyOfficialAppCanReceiveTheText() {
        val prompt = "C++: if (a < b && b > 0) ++a;\n# test"
        val intent = chatDraftIntent(prompt)
        assertEquals("com.openai.chatgpt",intent.`package`)
        assertEquals(Intent.ACTION_SEND,intent.action)
        assertEquals("text/plain",intent.type)
        assertEquals(prompt,intent.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(intent.data)
    }

    @Test fun allProblemsIncludeCompleteSelectedCppAndSupportSpoilerFreeHints() {
        val app = RuntimeEnvironment.getApplication()
        val course = app.readCourse()
        assertEquals(600,course.problems.size)
        for (p in course.problems) {
            val blocks = app.readBlocks(p.id)
            val statement = requireNotNull(blocks.last().statement)
            val approaches = blocks.approaches().filter { it.code.isNotEmpty() }
            assertTrue(p.title,approaches.isNotEmpty())
            for (approach in approaches) {
                val help = problemHelp(p,statement,approach,0)
                val prompt = help.prompt(HelpMode.Trace,"What changes?")
                assertTrue(prompt.contains(p.title))
                assertTrue(prompt.contains(statement.intro))
                assertTrue(prompt.contains("What changes?"))
                assertTrue(prompt.contains(approach.title))
                assertTrue(prompt.length < 100000)
                for (code in approach.code) {
                    assertTrue(prompt.contains(code.text))
                    assertFalse(help.prompt(HelpMode.Hint,"").contains(code.text))
                    assertFalse(help.prompt(HelpMode.Socratic,"").contains(code.text))
                }
            }
        }
    }

    @Test fun readingContextUsesVisibleExcerptAndExcludesInternalLinksAndImagePaths() {
        val lesson = Reading("r","Graph basics","Graphs",emptyList(),emptyList())
        val blocks = listOf(Block("link","article/abc"),Block("figure","internal.webp","A tree"),Block("text","Graph edges"))
        val prompt = lessonHelp(lesson,"Traversal",blocks,2).prompt(HelpMode.Explain,"")
        listOf("Graph basics","Traversal","A tree","Graph edges").forEach { assertTrue(prompt.contains(it)) }
        assertFalse(prompt.contains("article/abc"))
        assertFalse(prompt.contains("internal.webp"))
    }
}
