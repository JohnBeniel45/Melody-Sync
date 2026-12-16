package com.smamove.melodysync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidatorTest {

    @Test
    fun sanitizeDigitsOnly_stripsNonNumericCharacters() {
        assertEquals("120", InputValidator.sanitizeDigitsOnly("12a0!"))
        assertEquals("", InputValidator.sanitizeDigitsOnly("abc-+."))
        assertEquals("40", InputValidator.sanitizeDigitsOnly("  40 bpm "))
    }

    @Test
    fun validateBpm_enforcesRange40To240() {
        assertTrue(InputValidator.validateBpm("40").valid)
        assertEquals(40, InputValidator.validateBpm("40").numericValue)
        assertTrue(InputValidator.validateBpm("120").valid)
        assertTrue(InputValidator.validateBpm("240").valid)

        assertFalse(InputValidator.validateBpm("39").valid)
        assertFalse(InputValidator.validateBpm("241").valid)
        assertFalse(InputValidator.validateBpm("120.5").valid)
        assertFalse(InputValidator.validateBpm("").valid)
        assertFalse(InputValidator.validateBpm("abc").valid)
    }

    @Test
    fun validKeySignatures_containsAll24MajorAndMinorKeys() {
        assertEquals(24, InputValidator.VALID_KEY_SIGNATURES.size)
        assertTrue(InputValidator.validateKeySignature("c major").valid)
        assertEquals("C Major", InputValidator.validateKeySignature("c major").cleaned)
        assertTrue(InputValidator.validateKeySignature("F# Minor").valid)
        assertFalse(InputValidator.validateKeySignature("H Major").valid)
        assertFalse(InputValidator.validateKeySignature("C|||Major").valid)
    }

    @Test
    fun validateChordProgression_sanitizesDelimiterAndValidatesSymbols() {
        val valid = InputValidator.validateChordProgression("G - D - Em - C")
        assertTrue(valid.valid)
        assertEquals(listOf("G", "D", "Em", "C"), valid.chords)

        val withDelimiter = InputValidator.validateChordProgression("Am|||F|||C|||G")
        assertTrue(withDelimiter.valid)
        assertFalse(withDelimiter.cleaned.contains("|||"))
        assertEquals(listOf("Am", "F", "C", "G"), withDelimiter.chords)

        val invalidSymbol = InputValidator.validateChordProgression("C - Z99 - G")
        assertFalse(invalidSymbol.valid)
        assertTrue(invalidSymbol.error?.contains("Z99") == true)

        val empty = InputValidator.validateChordProgression("   ")
        assertFalse(empty.valid)
    }

    @Test
    fun detectKeyFromChords_identifiesExpectedKeys() {
        assertEquals("G Major", InputValidator.detectKeyFromChords(listOf("G", "D", "Em", "C")))
        assertEquals("A Minor", InputValidator.detectKeyFromChords(listOf("Am", "F", "C", "G")))
        assertEquals("C Major", InputValidator.detectKeyFromChords(emptyList()))
    }

    @Test
    fun validateRiffTitle_stripsFirestoreDelimiterAndEnforcesBounds() {
        val stripped = InputValidator.validateRiffTitle("Campfire|||Groove")
        assertTrue(stripped.valid)
        assertEquals("CampfireGroove", stripped.cleaned)

        assertFalse(InputValidator.validateRiffTitle("A").valid)
        assertFalse(InputValidator.validateRiffTitle("!!!").valid)
        assertFalse(InputValidator.validateRiffTitle("X".repeat(41)).valid)
    }

    @Test
    fun validateA4Calibration_enforces432To444Range() {
        assertTrue(InputValidator.validateA4Calibration(440).valid)
        assertTrue(InputValidator.validateA4Calibration(432).valid)
        assertTrue(InputValidator.validateA4Calibration(444).valid)

        val low = InputValidator.validateA4Calibration(420)
        assertFalse(low.valid)
        assertEquals(432, low.clamped)

        val high = InputValidator.validateA4Calibration(450)
        assertFalse(high.valid)
        assertEquals(444, high.clamped)
    }

    @Test
    fun validateAuthAndChatInputs_enforceConstraints() {
        assertTrue(InputValidator.validateEmail("guitarist@melodysync.app").valid)
        assertFalse(InputValidator.validateEmail("invalid-email").valid)

        assertTrue(InputValidator.validatePassword("secret6").valid)
        assertNull(InputValidator.validatePassword("secret6").error)
        assertFalse(InputValidator.validatePassword("12345").valid)

        assertTrue(InputValidator.validateDisplayName("Alex").valid)
        assertFalse(InputValidator.validateDisplayName("A").valid)
        assertFalse(InputValidator.validateDisplayName("A".repeat(31)).valid)

        assertTrue(InputValidator.validateChatPrompt("Suggest a neo-soul progression").valid)
        assertFalse(InputValidator.validateChatPrompt("   ").valid)
        assertFalse(InputValidator.validateChatPrompt("a".repeat(501)).valid)
    }
}
