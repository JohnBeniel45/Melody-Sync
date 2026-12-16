package com.smamove.melodysync

import androidx.compose.runtime.Immutable
import kotlin.math.pow

enum class ChordCategory(val id: String, val label: String) {
    ALL("all", "All Chords"),
    MAJOR("major", "Major"),
    MINOR("minor", "Minor"),
    SEVENTH("seventh", "7th"),
    SUS_ADD("sus_add", "Sus/Add"),
    EXTENDED("extended", "Extended"),
    DIM_AUG("dim_aug", "Dim/Aug"),
    POWER("power", "Power"),
    BARRE("barre", "Barre")
}

@Immutable
data class ChordDiagramData(
    val name: String,
    val shortName: String,
    val category: ChordCategory,
    val difficulty: String,
    val intervals: String,
    val baseFret: Int,
    val frets: List<Int>,
    val fingers: List<Int>,
    val notes: String,
    val isBarre: Boolean = false
)

enum class StrumStrokeType { DOWN, UP, CHUCK, REST }

@Immutable
data class StrumStep(
    val beatLabel: String,
    val stroke: StrumStrokeType,
    val accent: Boolean = false
)

@Immutable
data class StrummingPattern(
    val id: String,
    val name: String,
    val shortLabel: String,
    val compactLabel: String,
    val shorthand: String,
    val timeSignature: String,
    val difficulty: String,
    val bpmDefault: Int,
    val steps: List<StrumStep>
)

val OPEN_STRING_FREQUENCIES = listOf(82.41f, 110.0f, 146.83f, 196.0f, 246.94f, 329.63f)

private val CORE_GUITAR_CHORDS: List<ChordDiagramData> = listOf(
    ChordDiagramData(
        name = "C Major", shortName = "C", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(-1, 3, 2, 0, 1, 0), fingers = listOf(0, 3, 2, 0, 1, 0),
        notes = "C - E - G"
    ),
    ChordDiagramData(
        name = "A Minor", shortName = "Am", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5", baseFret = 1,
        frets = listOf(-1, 0, 2, 2, 1, 0), fingers = listOf(0, 0, 2, 3, 1, 0),
        notes = "A - C - E"
    ),
    ChordDiagramData(
        name = "G Major", shortName = "G", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(3, 2, 0, 0, 0, 3), fingers = listOf(2, 1, 0, 0, 0, 3),
        notes = "G - B - D"
    ),
    ChordDiagramData(
        name = "E Minor", shortName = "Em", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5", baseFret = 1,
        frets = listOf(0, 2, 2, 0, 0, 0), fingers = listOf(0, 1, 2, 0, 0, 0),
        notes = "E - G - B"
    ),
    ChordDiagramData(
        name = "D Major", shortName = "D", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 2), fingers = listOf(0, 0, 0, 1, 3, 2),
        notes = "D - F# - A"
    ),
    ChordDiagramData(
        name = "D Minor", shortName = "Dm", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 1), fingers = listOf(0, 0, 0, 2, 3, 1),
        notes = "D - F - A"
    ),
    ChordDiagramData(
        name = "F Major (Barre)", shortName = "F", category = ChordCategory.BARRE,
        difficulty = "Barre", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(1, 3, 3, 2, 1, 1), fingers = listOf(1, 3, 4, 2, 1, 1),
        notes = "F - A - C", isBarre = true
    ),
    ChordDiagramData(
        name = "E Major", shortName = "E", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(0, 2, 2, 1, 0, 0), fingers = listOf(0, 2, 3, 1, 0, 0),
        notes = "E - G# - B"
    ),
    ChordDiagramData(
        name = "A Major", shortName = "A", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5", baseFret = 1,
        frets = listOf(-1, 0, 2, 2, 2, 0), fingers = listOf(0, 0, 1, 2, 3, 0),
        notes = "A - C# - E"
    ),
    ChordDiagramData(
        name = "B Minor (Barre)", shortName = "Bm", category = ChordCategory.BARRE,
        difficulty = "Barre", intervals = "1 - b3 - 5", baseFret = 2,
        frets = listOf(-1, 1, 3, 3, 2, 1), fingers = listOf(0, 1, 3, 4, 2, 1),
        notes = "B - D - F#", isBarre = true
    ),
    ChordDiagramData(
        name = "F# Minor (Barre)", shortName = "F#m", category = ChordCategory.BARRE,
        difficulty = "Barre", intervals = "1 - b3 - 5", baseFret = 2,
        frets = listOf(1, 3, 3, 1, 1, 1), fingers = listOf(1, 3, 4, 1, 1, 1),
        notes = "F# - A - C#", isBarre = true
    ),
    ChordDiagramData(
        name = "B7 (Dominant)", shortName = "B7", category = ChordCategory.SEVENTH,
        difficulty = "Intermediate", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, 2, 1, 2, 0, 2), fingers = listOf(0, 2, 1, 3, 0, 4),
        notes = "B - D# - F# - A"
    ),
    ChordDiagramData(
        name = "G7 (Dominant)", shortName = "G7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(3, 2, 0, 0, 0, 1), fingers = listOf(3, 2, 0, 0, 0, 1),
        notes = "G - B - D - F"
    ),
    ChordDiagramData(
        name = "Cmaj7 (Major 7th)", shortName = "Cmaj7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - 7", baseFret = 1,
        frets = listOf(-1, 3, 2, 0, 0, 0), fingers = listOf(0, 3, 2, 0, 0, 0),
        notes = "C - E - G - B"
    ),
    ChordDiagramData(
        name = "Cadd9", shortName = "Cadd9", category = ChordCategory.SUS_ADD,
        difficulty = "Intermediate", intervals = "1 - 3 - 5 - 9", baseFret = 1,
        frets = listOf(-1, 3, 2, 0, 3, 3), fingers = listOf(0, 2, 1, 0, 3, 4),
        notes = "C - E - G - D"
    ),
    ChordDiagramData(
        name = "Dsus4", shortName = "Dsus4", category = ChordCategory.SUS_ADD,
        difficulty = "Beginner", intervals = "1 - 4 - 5", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 3), fingers = listOf(0, 0, 0, 1, 3, 4),
        notes = "D - G - A"
    ),
    ChordDiagramData(
        name = "Am7", shortName = "Am7", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, 0, 2, 0, 1, 0), fingers = listOf(0, 0, 2, 0, 1, 0),
        notes = "A - C - E - G"
    ),
    ChordDiagramData(
        name = "Em7", shortName = "Em7", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5 - b7", baseFret = 1,
        frets = listOf(0, 2, 2, 0, 3, 0), fingers = listOf(0, 1, 2, 0, 3, 0),
        notes = "E - G - B - D"
    ),
    ChordDiagramData(
        name = "Dm7", shortName = "Dm7", category = ChordCategory.MINOR,
        difficulty = "Beginner", intervals = "1 - b3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 1, 1), fingers = listOf(0, 0, 0, 2, 1, 1),
        notes = "D - F - A - C"
    ),
    ChordDiagramData(
        name = "Gmaj7", shortName = "Gmaj7", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - 7", baseFret = 1,
        frets = listOf(3, 2, 0, 0, 0, 2), fingers = listOf(2, 1, 0, 0, 0, 3),
        notes = "G - B - D - F#"
    ),
    ChordDiagramData(
        name = "Fmaj7", shortName = "Fmaj7", category = ChordCategory.MAJOR,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - 7", baseFret = 1,
        frets = listOf(-1, -1, 3, 2, 1, 0), fingers = listOf(0, 0, 3, 2, 1, 0),
        notes = "F - A - C - E"
    ),
    ChordDiagramData(
        name = "D9", shortName = "D9", category = ChordCategory.SEVENTH,
        difficulty = "Intermediate", intervals = "1 - 3 - b7 - 9", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 1, 0), fingers = listOf(0, 0, 0, 2, 1, 0),
        notes = "D - F# - C - E"
    ),
    ChordDiagramData(
        name = "A7", shortName = "A7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, 0, 2, 0, 2, 0), fingers = listOf(0, 0, 2, 0, 3, 0),
        notes = "A - C# - E - G"
    ),
    ChordDiagramData(
        name = "E7", shortName = "E7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(0, 2, 0, 1, 0, 0), fingers = listOf(0, 2, 0, 1, 0, 0),
        notes = "E - G# - B - D"
    ),
    ChordDiagramData(
        name = "D7", shortName = "D7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 1, 2), fingers = listOf(0, 0, 0, 2, 1, 3),
        notes = "D - F# - A - C"
    ),
    ChordDiagramData(
        name = "C7", shortName = "C7", category = ChordCategory.SEVENTH,
        difficulty = "Beginner", intervals = "1 - 3 - 5 - b7", baseFret = 1,
        frets = listOf(-1, 3, 2, 3, 1, 0), fingers = listOf(0, 3, 2, 4, 1, 0),
        notes = "C - E - G - Bb"
    )
)

private val SHARP_NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
private val FLAT_NOTES = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")

private data class ChromaticRootDef(val name: String, val pc: Int, val useFlats: Boolean)

private val CHROMATIC_ROOTS = listOf(
    ChromaticRootDef("C", 0, false),
    ChromaticRootDef("C#", 1, false),
    ChromaticRootDef("D", 2, false),
    ChromaticRootDef("Eb", 3, true),
    ChromaticRootDef("E", 4, false),
    ChromaticRootDef("F", 5, true),
    ChromaticRootDef("F#", 6, false),
    ChromaticRootDef("G", 7, false),
    ChromaticRootDef("Ab", 8, true),
    ChromaticRootDef("A", 9, false),
    ChromaticRootDef("Bb", 10, true),
    ChromaticRootDef("B", 11, false)
)

private data class MovableTemplate(
    val suffix: String,
    val label: String,
    val category: ChordCategory,
    val difficulty: String,
    val isBarre: Boolean = false,
    val useEShape: Boolean = false,
    val intervals: String,
    val semitones: List<Int>,
    val frets: List<Int>,
    val fingers: List<Int>
)

private val MOVABLE_TEMPLATES = listOf(
    MovableTemplate("", "Major", ChordCategory.MAJOR, "Barre", isBarre = true, useEShape = true, "1 - 3 - 5", listOf(0, 4, 7), listOf(1, 3, 3, 2, 1, 1), listOf(1, 3, 4, 2, 1, 1)),
    MovableTemplate("m", "Minor", ChordCategory.MINOR, "Barre", isBarre = true, useEShape = true, "1 - b3 - 5", listOf(0, 3, 7), listOf(1, 3, 3, 1, 1, 1), listOf(1, 3, 4, 1, 1, 1)),
    MovableTemplate("7", "Dominant 7", ChordCategory.SEVENTH, "Intermediate", isBarre = true, useEShape = true, "1 - 3 - 5 - b7", listOf(0, 4, 7, 10), listOf(1, 3, 1, 2, 1, 1), listOf(1, 3, 1, 2, 1, 1)),
    MovableTemplate("maj7", "Major 7", ChordCategory.SEVENTH, "Intermediate", isBarre = true, useEShape = false, "1 - 3 - 5 - 7", listOf(0, 4, 7, 11), listOf(-1, 1, 3, 2, 3, 1), listOf(0, 1, 3, 2, 4, 1)),
    MovableTemplate("m7", "Minor 7", ChordCategory.SEVENTH, "Intermediate", isBarre = true, useEShape = false, "1 - b3 - 5 - b7", listOf(0, 3, 7, 10), listOf(-1, 1, 3, 1, 2, 1), listOf(0, 1, 3, 1, 2, 1)),
    MovableTemplate("mMaj7", "Minor Major 7", ChordCategory.SEVENTH, "Professional", isBarre = true, useEShape = false, "1 - b3 - 5 - 7", listOf(0, 3, 7, 11), listOf(-1, 1, 3, 2, 2, 1), listOf(0, 1, 4, 2, 3, 1)),
    MovableTemplate("sus2", "Sus2", ChordCategory.SUS_ADD, "Intermediate", isBarre = true, useEShape = false, "1 - 2 - 5", listOf(0, 2, 7), listOf(-1, 1, 3, 3, 1, 1), listOf(0, 1, 3, 4, 1, 1)),
    MovableTemplate("sus4", "Sus4", ChordCategory.SUS_ADD, "Intermediate", isBarre = true, useEShape = false, "1 - 4 - 5", listOf(0, 5, 7), listOf(-1, 1, 3, 3, 4, 1), listOf(0, 1, 2, 3, 4, 1)),
    MovableTemplate("add9", "Add9", ChordCategory.SUS_ADD, "Intermediate", isBarre = false, useEShape = true, "1 - 3 - 5 - 9", listOf(0, 4, 7, 2), listOf(1, 3, 5, 2, 1, 1), listOf(1, 2, 4, 2, 1, 1)),
    MovableTemplate("6", "Major 6", ChordCategory.SUS_ADD, "Intermediate", isBarre = false, useEShape = true, "1 - 3 - 5 - 6", listOf(0, 4, 7, 9), listOf(2, -1, 1, 2, 2, -1), listOf(2, 0, 1, 3, 4, 0)),
    MovableTemplate("m6", "Minor 6", ChordCategory.SUS_ADD, "Professional", isBarre = false, useEShape = true, "1 - b3 - 5 - 6", listOf(0, 3, 7, 9), listOf(2, -1, 1, 2, 1, -1), listOf(2, 0, 1, 4, 1, 0)),
    MovableTemplate("9", "Dominant 9", ChordCategory.EXTENDED, "Professional", isBarre = false, useEShape = false, "1 - 3 - 5 - b7 - 9", listOf(0, 4, 7, 10, 2), listOf(-1, 2, 1, 2, 2, 2), listOf(0, 2, 1, 3, 3, 3)),
    MovableTemplate("maj9", "Major 9", ChordCategory.EXTENDED, "Professional", isBarre = false, useEShape = false, "1 - 3 - 5 - 7 - 9", listOf(0, 4, 7, 11, 2), listOf(-1, 2, 1, 3, 2, -1), listOf(0, 2, 1, 4, 3, 0)),
    MovableTemplate("m9", "Minor 9", ChordCategory.EXTENDED, "Professional", isBarre = false, useEShape = false, "1 - b3 - 5 - b7 - 9", listOf(0, 3, 7, 10, 2), listOf(-1, 2, 0, 2, 2, -1), listOf(0, 2, 0, 3, 4, 0)),
    MovableTemplate("11", "Dominant 11", ChordCategory.EXTENDED, "Professional", isBarre = true, useEShape = false, "1 - 5 - b7 - 9 - 11", listOf(0, 7, 10, 2, 5), listOf(-1, 1, 1, 1, 1, 1), listOf(0, 1, 1, 1, 1, 1)),
    MovableTemplate("13", "Dominant 13", ChordCategory.EXTENDED, "Professional", isBarre = false, useEShape = true, "1 - 3 - b7 - 9 - 13", listOf(0, 4, 10, 2, 9), listOf(1, -1, 1, 2, 3, -1), listOf(1, 0, 1, 2, 4, 0)),
    MovableTemplate("dim", "Diminished", ChordCategory.DIM_AUG, "Intermediate", isBarre = false, useEShape = false, "1 - b3 - b5", listOf(0, 3, 6), listOf(-1, 1, 2, 3, 2, -1), listOf(0, 1, 2, 4, 3, 0)),
    MovableTemplate("dim7", "Diminished 7", ChordCategory.DIM_AUG, "Professional", isBarre = false, useEShape = true, "1 - b3 - b5 - bb7", listOf(0, 3, 6, 9), listOf(2, -1, 1, 2, 1, -1), listOf(2, 0, 1, 3, 1, 0)),
    MovableTemplate("m7b5", "Half-Diminished", ChordCategory.DIM_AUG, "Professional", isBarre = false, useEShape = false, "1 - b3 - b5 - b7", listOf(0, 3, 6, 10), listOf(-1, 1, 2, 1, 2, -1), listOf(0, 1, 3, 2, 4, 0)),
    MovableTemplate("aug", "Augmented", ChordCategory.DIM_AUG, "Intermediate", isBarre = false, useEShape = false, "1 - 3 - #5", listOf(0, 4, 8), listOf(-1, 2, 1, 0, 0, -1), listOf(0, 3, 2, 0, 0, 0)),
    MovableTemplate("5", "Power Chord", ChordCategory.POWER, "Beginner", isBarre = false, useEShape = true, "1 - 5", listOf(0, 7), listOf(1, 3, 3, -1, -1, -1), listOf(1, 3, 4, 0, 0, 0))
)

private fun buildChromaticNotesText(rootPc: Int, semitones: List<Int>, useFlats: Boolean): String {
    val palette = if (useFlats) FLAT_NOTES else SHARP_NOTES
    return semitones.map { st -> palette[(rootPc + st) % 12] }.joinToString(" - ")
}

private fun generateAllChromaticVoicings(core: List<ChordDiagramData>): List<ChordDiagramData> {
    val seen = core.map { it.shortName.lowercase() }.toMutableSet()
    val generated = mutableListOf<ChordDiagramData>()
    for (root in CHROMATIC_ROOTS) {
        val eShapeFret = ((root.pc - 4 + 12) % 12).let { if (it == 0) 12 else it }
        val aShapeFret = ((root.pc - 9 + 12) % 12).let { if (it == 0) 12 else it }
        for (tpl in MOVABLE_TEMPLATES) {
            val shortName = "${root.name}${tpl.suffix}"
            if (!seen.add(shortName.lowercase())) continue
            generated.add(
                ChordDiagramData(
                    name = "${root.name} ${tpl.label}",
                    shortName = shortName,
                    category = tpl.category,
                    difficulty = tpl.difficulty,
                    intervals = tpl.intervals,
                    baseFret = if (tpl.useEShape) eShapeFret else aShapeFret,
                    frets = tpl.frets,
                    fingers = tpl.fingers,
                    notes = buildChromaticNotesText(root.pc, tpl.semitones, root.useFlats),
                    isBarre = tpl.isBarre
                )
            )
        }
    }
    return generated
}

val GUITAR_CHORDS: List<ChordDiagramData> = CORE_GUITAR_CHORDS + generateAllChromaticVoicings(CORE_GUITAR_CHORDS)

val STRUMMING_PATTERNS: List<StrummingPattern> = listOf(
    StrummingPattern(
        id = "steady-quarters",
        name = "Steady Quarter Downs",
        shortLabel = "Quarters",
        compactLabel = "Steady Downs",
        shorthand = "D - D - D - D",
        timeSignature = "4/4",
        difficulty = "Beginner",
        bpmDefault = 88,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("3", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("4", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST)
        )
    ),
    StrummingPattern(
        id = "island-campfire",
        name = "Island / Campfire Groove",
        shortLabel = "Campfire",
        compactLabel = "Island Groove",
        shorthand = "D - D U - U D U",
        timeSignature = "4/4",
        difficulty = "Beginner",
        bpmDefault = 96,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("3", StrumStrokeType.REST),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("4", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP)
        )
    ),
    StrummingPattern(
        id = "pop-rock-drive",
        name = "Pop / Rock Drive",
        shortLabel = "Pop Drive",
        compactLabel = "Pop / Rock",
        shorthand = "D D U U D U",
        timeSignature = "4/4",
        difficulty = "Beginner",
        bpmDefault = 106,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("3", StrumStrokeType.REST),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("4", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP)
        )
    ),
    StrummingPattern(
        id = "acoustic-ballad",
        name = "Acoustic Ballad",
        shortLabel = "Ballad",
        compactLabel = "Acoustic Ballad",
        shorthand = "D - D U D - D U",
        timeSignature = "4/4",
        difficulty = "Beginner",
        bpmDefault = 78,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("3", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("4", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.UP)
        )
    ),
    StrummingPattern(
        id = "percussive-chuck",
        name = "Percussive Chuck Groove",
        shortLabel = "Chuck",
        compactLabel = "Percussive Chuck",
        shorthand = "D - X U - U X U",
        timeSignature = "4/4",
        difficulty = "Intermediate",
        bpmDefault = 98,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.CHUCK, accent = true),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("3", StrumStrokeType.REST),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("4", StrumStrokeType.CHUCK, accent = true),
            StrumStep("&", StrumStrokeType.UP)
        )
    ),
    StrummingPattern(
        id = "waltz-3-4",
        name = "3/4 Acoustic Waltz",
        shortLabel = "3/4 Waltz",
        compactLabel = "3/4 Waltz",
        shorthand = "D - D U D U",
        timeSignature = "3/4",
        difficulty = "Beginner",
        bpmDefault = 102,
        steps = listOf(
            StrumStep("1", StrumStrokeType.DOWN, accent = true),
            StrumStep("&", StrumStrokeType.REST),
            StrumStep("2", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.UP),
            StrumStep("3", StrumStrokeType.DOWN),
            StrumStep("&", StrumStrokeType.UP)
        )
    )
)

data class ParsedChordToken(
    val label: String,
    val matchedDiagram: ChordDiagramData?,
    val frequenciesHz: List<Float>
)

private val NOTE_SEMITONES = mapOf(
    "C" to 0, "B#" to 0, "C#" to 1, "DB" to 1, "D" to 2, "D#" to 3, "EB" to 3,
    "E" to 4, "FB" to 4, "E#" to 5, "F" to 5, "F#" to 6, "GB" to 6, "G" to 7,
    "G#" to 8, "AB" to 8, "A" to 9, "A#" to 10, "BB" to 10, "B" to 11, "CB" to 11
)

fun computeChordFrequencies(
    frets: List<Int>,
    baseFret: Int = 1,
    referencePitchHz: Float = 440f
): List<Pair<Int, Float>> {
    val scale = referencePitchHz / 440f
    val result = mutableListOf<Pair<Int, Float>>()
    for (stringIdx in 0 until 6) {
        val fretVal = frets.getOrElse(stringIdx) { -1 }
        if (fretVal == -1) continue
        val baseFreq = OPEN_STRING_FREQUENCIES[stringIdx] * scale
        val effectiveFret = if (fretVal == 0) 0 else baseFret - 1 + fretVal
        val freq = baseFreq * 2f.pow(effectiveFret / 12f)
        result.add(stringIdx to freq)
    }
    return result
}

private fun synthesizeFallbackChordFrequencies(symbol: String, referencePitchHz: Float): List<Float> {
    val regex = Regex("^([A-G][#b]?)(.*)$", RegexOption.IGNORE_CASE)
    val match = regex.find(symbol.trim()) ?: return listOf(220f, 277.18f, 329.63f)
    val rootKey = match.groupValues[1].uppercase()
    val quality = match.groupValues[2].lowercase()
    val semitone = NOTE_SEMITONES[rootKey] ?: 0
    val midiRoot = 40 + ((semitone - 4 + 12) % 12)

    val isMinor = quality.startsWith("m") && !quality.startsWith("maj")
    val isDim = quality.contains("dim")
    val isSus4 = quality.contains("sus4")
    val isSus2 = quality.contains("sus2")
    val isMaj7 = quality.contains("maj7")
    val hasSeventh = quality.contains("7") || quality.contains("9")
    val hasNinth = quality.contains("9")

    val intervals = mutableListOf(0)
    intervals.add(
        when {
            isSus4 -> 5
            isSus2 -> 2
            isMinor || isDim -> 3
            else -> 4
        }
    )
    intervals.add(if (isDim) 6 else 7)
    if (isMaj7) intervals.add(11) else if (hasSeventh) intervals.add(10)
    if (hasNinth) intervals.add(14)
    intervals.add(12)

    return intervals.map { semi ->
        val midi = midiRoot + semi
        referencePitchHz * 2f.pow((midi - 69) / 12f)
    }
}

fun parseProgressionTokens(
    progressionText: String,
    referencePitchHz: Float = 440f
): List<ParsedChordToken> {
    val cleaned = progressionText
        .replace(Regex("\\(.*?\\)"), " ")
        .replace("->", " ")
        .replace("Ã¢â€ â€™", " ")
        .replace("Ã¢â‚¬â€", " ")
        .replace("|", " ")
        .trim()

    val chordRegex = Regex("^[A-G][#b]?(?:maj|min|m|dim|aug|sus|add|M)?[0-9]*(?:/[A-G][#b]?)?$", RegexOption.IGNORE_CASE)
    val rawParts = cleaned.split(Regex("[\\s,]+|(?:\\s+-\\s+)"))
        .map { it.trim('-').trim() }
        .filter { chordRegex.matches(it) }

    val expanded = if (rawParts.size > 1) {
        rawParts
    } else {
        cleaned.split(Regex("[-Ã¢â‚¬â€œÃ¢â‚¬â€\\s,]+"))
            .map { it.trim() }
            .filter { chordRegex.matches(it) }
    }

    val tokens = expanded.ifEmpty { listOf("C", "G", "Am", "F") }
    return tokens.map { label ->
        val baseSymbol = label.substringBefore("/")
        val matched = GUITAR_CHORDS.find { it.shortName.equals(baseSymbol, ignoreCase = true) }
        ParsedChordToken(
            label = label,
            matchedDiagram = matched,
            frequenciesHz = if (matched != null) emptyList() else synthesizeFallbackChordFrequencies(baseSymbol, referencePitchHz)
        )
    }
}
