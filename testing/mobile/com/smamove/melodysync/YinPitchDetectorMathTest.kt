package com.smamove.melodysync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YinPitchDetectorMathTest {

    @Test
    fun tuningPresets_includeAll6PresetsWith6StringsEach() {
        assertEquals(6, TUNING_PRESET_LIST.size)
        assertEquals(6, STANDARD_GUITAR_STRINGS.size)
        TUNING_PRESET_LIST.forEach { preset ->
            assertEquals("Preset ${preset.id} must have 6 strings", 6, preset.strings.size)
        }
    }

    @Test
    fun scaleFrequencyForA4_scalesProportionally() {
        assertEquals(440f, scaleFrequencyForA4(440f, 440f), 0.001f)
        assertEquals(432f, scaleFrequencyForA4(440f, 432f), 0.001f)
        assertEquals(80.9116f, scaleFrequencyForA4(82.41f, 432f), 0.01f)
    }

    @Test
    fun frequencyToNearestNote_mapsStandardPitchesAccurately() {
        val (noteA4, octA4, targetA4) = frequencyToNearestNote(440f, 440f)
        assertEquals("A", noteA4)
        assertEquals(4, octA4)
        assertEquals(440f, targetA4, 0.01f)

        val (noteE2, octE2, targetE2) = frequencyToNearestNote(82.41f, 440f)
        assertEquals("E", noteE2)
        assertEquals(2, octE2)
        assertTrue(targetE2 in 82.0f..83.0f)

        val (fallbackNote, fallbackOct, _) = frequencyToNearestNote(0f, 440f)
        assertEquals("E", fallbackNote)
        assertEquals(2, fallbackOct)
    }
}
