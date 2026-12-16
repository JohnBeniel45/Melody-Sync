package com.smamove.melodysync

object InputValidator {
    const val BPM_MIN = 40
    const val BPM_MAX = 240
    const val A4_MIN_HZ = 432
    const val A4_MAX_HZ = 444
    const val RIFF_TITLE_MIN = 2
    const val RIFF_TITLE_MAX = 40
    const val DISPLAY_NAME_MIN = 2
    const val DISPLAY_NAME_MAX = 30
    const val CHAT_PROMPT_MAX = 500
    const val CHORD_SEARCH_MAX = 40

    val VALID_KEY_SIGNATURES = listOf(
        "C Major", "G Major", "D Major", "A Major", "E Major", "B Major",
        "F# Major", "Db Major", "Ab Major", "Eb Major", "Bb Major", "F Major",
        "A Minor", "E Minor", "B Minor", "F# Minor", "C# Minor", "G# Minor",
        "Eb Minor", "Bb Minor", "F Minor", "C Minor", "G Minor", "D Minor"
    )

    data class BpmResult(val valid: Boolean, val numericValue: Int?, val error: String?)
    data class TextResult(val valid: Boolean, val cleaned: String, val error: String?)
    data class SimpleResult(val valid: Boolean, val error: String?)
    data class IntResult(val valid: Boolean, val clamped: Int, val error: String?)
    data class ProgressionResult(
        val valid: Boolean,
        val cleaned: String,
        val chords: List<String>,
        val error: String?
    )

    fun sanitizeDigitsOnly(raw: String): String = raw.filter { it.isDigit() }

    fun validateBpm(raw: String): BpmResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !trimmed.all { it.isDigit() }) {
            return BpmResult(false, null, "BPM must be a whole number between $BPM_MIN and $BPM_MAX")
        }
        val parsed = trimmed.toIntOrNull()
        if (parsed == null || parsed < BPM_MIN || parsed > BPM_MAX) {
            return BpmResult(false, null, "BPM must be a whole number between $BPM_MIN and $BPM_MAX")
        }
        return BpmResult(true, parsed, null)
    }

    fun validateRiffTitle(raw: String): TextResult {
        val cleaned = raw
            .replace("|||", "")
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .trim()
        if (cleaned.length < RIFF_TITLE_MIN) {
            return TextResult(false, cleaned, "Title must be at least $RIFF_TITLE_MIN characters")
        }
        if (cleaned.length > RIFF_TITLE_MAX) {
            return TextResult(false, cleaned.take(RIFF_TITLE_MAX), "Title must be $RIFF_TITLE_MAX characters or fewer")
        }
        if (!cleaned.any { it.isLetterOrDigit() }) {
            return TextResult(false, cleaned, "Title must include at least one letter or number")
        }
        return TextResult(true, cleaned, null)
    }

    fun validateA4Calibration(hz: Int): IntResult {
        if (hz < A4_MIN_HZ || hz > A4_MAX_HZ) {
            return IntResult(
                false,
                hz.coerceIn(A4_MIN_HZ, A4_MAX_HZ),
                "A4 pitch must be between $A4_MIN_HZ and $A4_MAX_HZ Hz"
            )
        }
        return IntResult(true, hz, null)
    }

    fun validateEmail(email: String): TextResult {
        val cleaned = email.trim()
        if (cleaned.isEmpty()) return TextResult(false, cleaned, "Email address is required")
        val regex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")
        if (!regex.matches(cleaned)) {
            return TextResult(false, cleaned, "Please enter a valid email address")
        }
        return TextResult(true, cleaned, null)
    }

    fun validatePassword(password: String): SimpleResult {
        if (password.length < 6) {
            return SimpleResult(false, "Password must be at least 6 characters")
        }
        return SimpleResult(true, null)
    }

    fun validateDisplayName(name: String): TextResult {
        val cleaned = name.replace(Regex("[\\u0000-\\u001F\\u007F]"), "").trim()
        if (cleaned.length < DISPLAY_NAME_MIN) {
            return TextResult(false, cleaned, "Display name must be at least $DISPLAY_NAME_MIN characters")
        }
        if (cleaned.length > DISPLAY_NAME_MAX) {
            return TextResult(false, cleaned.take(DISPLAY_NAME_MAX), "Display name must be $DISPLAY_NAME_MAX characters or fewer")
        }
        return TextResult(true, cleaned, null)
    }

    fun validateChatPrompt(prompt: String): TextResult {
        val cleaned = prompt.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]"), "").trim()
        if (cleaned.isEmpty()) return TextResult(false, cleaned, "Please enter a question or prompt")
        if (cleaned.length > CHAT_PROMPT_MAX) {
            return TextResult(false, cleaned.take(CHAT_PROMPT_MAX), "Prompt cannot exceed $CHAT_PROMPT_MAX characters")
        }
        return TextResult(true, cleaned, null)
    }

    fun validateKeySignature(key: String): TextResult {
        val normalized = key.replace("|||", "").trim()
        val match = VALID_KEY_SIGNATURES.firstOrNull { it.equals(normalized, ignoreCase = true) }
        return if (match != null) {
            TextResult(true, match, null)
        } else {
            TextResult(false, "", "Please select a valid Major or Minor key signature")
        }
    }

    private val CHORD_SYMBOL_REGEX = Regex(
        "^[A-G](?:#|b)?(?:maj7|maj9|maj|mMaj7|min|m7b5|m7|m9|m6|m11|m13|m|dim7|dim|aug|sus2|sus4|add9|add2|add4|7sus4|7b9|7#9|7|9|11|13|6|5)?(?:(?:sus2|sus4|add9|b5|#5|b9|#9))?(?:/[A-G](?:#|b)?)?$"
    )

    fun validateChordProgression(raw: String): ProgressionResult {
        val sanitized = raw
            .replace("|||", " ")
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .trim()
        if (sanitized.isEmpty()) {
            return ProgressionResult(false, "", emptyList(), "Enter at least one valid chord (e.g., G - D - Em - C)")
        }
        val tokens = sanitized
            .split(Regex("[\\s,|→>-]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return ProgressionResult(false, "", emptyList(), "Enter at least one valid chord (e.g., G - D - Em - C)")
        }
        if (tokens.size > 16) {
            val capped = tokens.take(16)
            return ProgressionResult(false, capped.joinToString(" - "), capped, "Progression cannot exceed 16 chords")
        }
        val invalid = tokens.firstOrNull { !CHORD_SYMBOL_REGEX.matches(it) }
        if (invalid != null) {
            return ProgressionResult(
                false,
                tokens.joinToString(" - "),
                tokens,
                "Invalid chord symbol: \"$invalid\" (use e.g. C, Am7, F#m, Bb, Dsus4)"
            )
        }
        return ProgressionResult(true, tokens.joinToString(" - "), tokens, null)
    }

    private val NOTE_TO_PC = mapOf(
        "C" to 0, "B#" to 0, "C#" to 1, "Db" to 1, "D" to 2, "D#" to 3, "Eb" to 3,
        "E" to 4, "Fb" to 4, "F" to 5, "E#" to 5, "F#" to 6, "Gb" to 6, "G" to 7,
        "G#" to 8, "Ab" to 8, "A" to 9, "A#" to 10, "Bb" to 10, "B" to 11, "Cb" to 11
    )

    private val KEY_ROOT_META: Map<String, Pair<Int, Boolean>> = mapOf(
        "C Major" to (0 to false), "G Major" to (7 to false), "D Major" to (2 to false),
        "A Major" to (9 to false), "E Major" to (4 to false), "B Major" to (11 to false),
        "F# Major" to (6 to false), "Db Major" to (1 to false), "Ab Major" to (8 to false),
        "Eb Major" to (3 to false), "Bb Major" to (10 to false), "F Major" to (5 to false),
        "A Minor" to (9 to true), "E Minor" to (4 to true), "B Minor" to (11 to true),
        "F# Minor" to (6 to true), "C# Minor" to (1 to true), "G# Minor" to (8 to true),
        "Eb Minor" to (3 to true), "Bb Minor" to (10 to true), "F Minor" to (5 to true),
        "C Minor" to (0 to true), "G Minor" to (7 to true), "D Minor" to (2 to true)
    )

    fun detectKeyFromChords(chords: List<String>): String {
        if (chords.isEmpty()) return "C Major"
        val rootRegex = Regex("^([A-G](?:#|b)?)(.*)$")
        val parsed = chords.mapNotNull { sym ->
            val m = rootRegex.find(sym.trim()) ?: return@mapNotNull null
            val pc = NOTE_TO_PC[m.groupValues[1]] ?: return@mapNotNull null
            val suffix = m.groupValues[2]
            val isMinor = suffix.startsWith("m", ignoreCase = true) && !suffix.startsWith("maj", ignoreCase = true)
            pc to isMinor
        }
        if (parsed.isEmpty()) return "C Major"

        var bestKey = "C Major"
        var bestScore = -1.0
        for (key in VALID_KEY_SIGNATURES) {
            val (rootPc, isMinorKey) = KEY_ROOT_META.getValue(key)
            val offsets = if (isMinorKey) listOf(0, 2, 3, 5, 7, 8, 10) else listOf(0, 2, 4, 5, 7, 9, 11)
            val diatonic = offsets.map { (rootPc + it) % 12 }.toSet()
            val minorDegrees = if (isMinorKey) setOf(0, 3, 5) else setOf(2, 4, 9)

            var score = 0.0
            parsed.forEachIndexed { idx, (pc, isMinorChord) ->
                if (pc in diatonic) {
                    score += 2.0
                    val rel = (pc - rootPc + 12) % 12
                    if (rel in minorDegrees && isMinorChord) score += 1.5
                    if (rel !in minorDegrees && !isMinorChord) score += 1.5
                }
                if ((idx == 0 || idx == parsed.lastIndex) && pc == rootPc && isMinorChord == isMinorKey) {
                    score += 3.0
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestKey = key
            }
        }
        return bestKey
    }

    fun autoDetectKeyFromProgression(progression: String): String {
        val parsed = validateChordProgression(progression)
        return detectKeyFromChords(parsed.chords)
    }
}
