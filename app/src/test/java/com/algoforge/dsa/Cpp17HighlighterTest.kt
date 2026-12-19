package com.algoforge.dsa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Cpp17HighlighterTest {
    private val sampleCpp = """
        // Optimal linear scan
        class Solution {
        public:
            int findMaxConsecutiveOnes(vector<int>& nums) {
                int current = 0;
                int best = 0;
                for (int x : nums) {
                    current = (x == 1) ? current + 1 : 0;
                    best = max(best, current);
                }
                return best;
            }
        };
    """.trimIndent()

    @Test
    fun tokensCoverInputLosslesslyWithExactIndentation() {
        val tokens = tokenizeCpp17(sampleCpp)
        assertEquals(0, tokens.first().start)
        assertEquals(sampleCpp.length, tokens.last().end)
        for (i in 1 until tokens.size) {
            assertEquals(tokens[i - 1].end, tokens[i].start)
        }
        val reconstructed = tokens.joinToString("") { sampleCpp.substring(it.start, it.end) }
        assertEquals(sampleCpp, reconstructed)
    }

    @Test
    fun classifiesCpp17ConstructsCorrectly() {
        val tokens = tokenizeCpp17(sampleCpp)
        fun kindOf(text: String): CppTokenKind? =
            tokens.firstOrNull { sampleCpp.substring(it.start, it.end) == text }?.kind

        assertEquals(CppTokenKind.COMMENT, kindOf("// Optimal linear scan"))
        assertEquals(CppTokenKind.KEYWORD, kindOf("class"))
        assertEquals(CppTokenKind.KEYWORD, kindOf("return"))
        assertEquals(CppTokenKind.TYPE_OR_CONSTANT, kindOf("vector"))
        assertEquals(CppTokenKind.TYPE_OR_CONSTANT, kindOf("Solution"))
        assertEquals(CppTokenKind.FUNCTION, kindOf("findMaxConsecutiveOnes"))
        assertEquals(CppTokenKind.FUNCTION, kindOf("max"))
        assertEquals(CppTokenKind.NUMBER, kindOf("1"))
    }

    @Test
    fun highlightsAllRayThemesInDarkAndLightModes() {
        assertTrue(RayCodeThemes.all.size >= 30)
        for (theme in RayCodeThemes.all) {
            val dark = highlightCpp17(sampleCpp, theme.palette(isDark = true))
            val light = highlightCpp17(sampleCpp, theme.palette(isDark = false))
            assertEquals(sampleCpp, dark.text)
            assertEquals(sampleCpp, light.text)
            assertTrue("${theme.id} dark spans empty", dark.spanStyles.isNotEmpty())
            assertTrue("${theme.id} light spans empty", light.spanStyles.isNotEmpty())
        }
    }
}
