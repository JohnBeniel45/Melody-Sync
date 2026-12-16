package com.smamove.melodysync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordDataAndSkillLevelTest {

    @Test
    fun guitarChords_coverAll12RootsAndHaveValid6StringVoicings() {
        assertTrue("Expected at least 180 chord voicings, found ${GUITAR_CHORDS.size}", GUITAR_CHORDS.size >= 180)

        val roots = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
        roots.forEach { root ->
            val hasRoot = GUITAR_CHORDS.any { it.shortName == root || it.shortName.startsWith(root) }
            assertTrue("Missing chord voicings for chromatic root $root", hasRoot)
        }

        GUITAR_CHORDS.forEach { chord ->
            assertEquals("Chord ${chord.name} must have 6 frets", 6, chord.frets.size)
            assertEquals("Chord ${chord.name} must have 6 fingers", 6, chord.fingers.size)
            assertTrue("Chord ${chord.name} baseFret must be >= 1", chord.baseFret >= 1)
            assertTrue("Chord ${chord.name} difficulty must not be blank", chord.difficulty.isNotBlank())
        }
    }

    @Test
    fun parseProgressionTokens_resolvesKnownChordsAndFallback() {
        val parsed = parseProgressionTokens("Am7 - D9 - Gmaj7 - Cmaj7")
        assertEquals(4, parsed.size)
        assertEquals("Am7", parsed[0].label)
        assertNotNull(parsed[0].matchedDiagram)

        val fallback = parseProgressionTokens("")
        assertEquals(listOf("C", "G", "Am", "F"), fallback.map { it.label })
    }

    @Test
    fun skillLevel_fromIdMapsCorrectly() {
        assertEquals(SkillLevel.BEGINNER, SkillLevel.fromId("beginner"))
        assertEquals(SkillLevel.INTERMEDIATE, SkillLevel.fromId(" INTERMEDIATE "))
        assertEquals(SkillLevel.PROFESSIONAL, SkillLevel.fromId("Professional"))
        assertNull(SkillLevel.fromId("unknown"))
        assertNull(SkillLevel.fromId(null))
    }
}
