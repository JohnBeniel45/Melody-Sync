package com.smamove.melodysync

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class GuitarTuningString(
    val stringNumber: Int,
    val note: String,
    val octave: Int,
    val targetFrequency: Float,
    val displayName: String
)

data class GuitarTuningPreset(
    val id: String,
    val name: String,
    val shortLabel: String,
    val strings: List<GuitarTuningString>
)

data class PitchReading(
    val frequencyHz: Float,
    val smoothedFrequencyHz: Float,
    val clarity: Float,
    val hasSignal: Boolean,
    val detectedNote: String,
    val detectedOctave: Int,
    val targetStringIndex: Int,
    val targetString: GuitarTuningString,
    val targetFrequencyHz: Float,
    val centsDeviation: Float,
    val isInTune: Boolean
)

private val CHROMATIC_NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

val STANDARD_GUITAR_STRINGS = listOf(
    GuitarTuningString(6, "E", 2, 82.41f, "E2"),
    GuitarTuningString(5, "A", 2, 110.0f, "A2"),
    GuitarTuningString(4, "D", 3, 146.83f, "D3"),
    GuitarTuningString(3, "G", 3, 196.0f, "G3"),
    GuitarTuningString(2, "B", 3, 246.94f, "B3"),
    GuitarTuningString(1, "E", 4, 329.63f, "E4")
)

val TUNING_PRESET_LIST = listOf(
    GuitarTuningPreset(
        id = "standard",
        name = "Standard E (E-A-D-G-B-E)",
        shortLabel = "Standard",
        strings = STANDARD_GUITAR_STRINGS
    ),
    GuitarTuningPreset(
        id = "drop-d",
        name = "Drop D (D-A-D-G-B-E)",
        shortLabel = "Drop D",
        strings = listOf(GuitarTuningString(6, "D", 2, 73.42f, "D2")) + STANDARD_GUITAR_STRINGS.drop(1)
    ),
    GuitarTuningPreset(
        id = "dadgad",
        name = "DADGAD",
        shortLabel = "DADGAD",
        strings = listOf(
            GuitarTuningString(6, "D", 2, 73.42f, "D2"),
            GuitarTuningString(5, "A", 2, 110.0f, "A2"),
            GuitarTuningString(4, "D", 3, 146.83f, "D3"),
            GuitarTuningString(3, "G", 3, 196.0f, "G3"),
            GuitarTuningString(2, "A", 3, 220.0f, "A3"),
            GuitarTuningString(1, "D", 4, 293.66f, "D4")
        )
    ),
    GuitarTuningPreset(
        id = "open-g",
        name = "Open G (D-G-D-G-B-D)",
        shortLabel = "Open G",
        strings = listOf(
            GuitarTuningString(6, "D", 2, 73.42f, "D2"),
            GuitarTuningString(5, "G", 2, 98.0f, "G2"),
            GuitarTuningString(4, "D", 3, 146.83f, "D3"),
            GuitarTuningString(3, "G", 3, 196.0f, "G3"),
            GuitarTuningString(2, "B", 3, 246.94f, "B3"),
            GuitarTuningString(1, "D", 4, 293.66f, "D4")
        )
    ),
    GuitarTuningPreset(
        id = "open-d",
        name = "Open D (D-A-D-F#-A-D)",
        shortLabel = "Open D",
        strings = listOf(
            GuitarTuningString(6, "D", 2, 73.42f, "D2"),
            GuitarTuningString(5, "A", 2, 110.0f, "A2"),
            GuitarTuningString(4, "D", 3, 146.83f, "D3"),
            GuitarTuningString(3, "F#", 3, 185.0f, "F#3"),
            GuitarTuningString(2, "A", 3, 220.0f, "A3"),
            GuitarTuningString(1, "D", 4, 293.66f, "D4")
        )
    ),
    GuitarTuningPreset(
        id = "eb-standard",
        name = "Half Step Down (Eb-Ab-Db-Gb-Bb-Eb)",
        shortLabel = "Eb Standard",
        strings = listOf(
            GuitarTuningString(6, "Eb", 2, 77.78f, "Eb2"),
            GuitarTuningString(5, "Ab", 2, 103.83f, "Ab2"),
            GuitarTuningString(4, "Db", 3, 138.59f, "Db3"),
            GuitarTuningString(3, "Gb", 3, 185.0f, "Gb3"),
            GuitarTuningString(2, "Bb", 3, 233.08f, "Bb3"),
            GuitarTuningString(1, "Eb", 4, 311.13f, "Eb4")
        )
    )
)

fun scaleFrequencyForA4(baseFreq440: Float, referenceA4Hz: Float): Float {
    return baseFreq440 * (referenceA4Hz / 440f)
}

fun frequencyToNearestNote(freqHz: Float, referenceA4Hz: Float = 440f): Triple<String, Int, Float> {
    if (freqHz <= 0f) return Triple("E", 2, scaleFrequencyForA4(82.41f, referenceA4Hz))
    val midiFloat = 69f + 12f * log2(freqHz / referenceA4Hz)
    val midiNearest = midiFloat.roundToInt()
    val note = CHROMATIC_NOTES[((midiNearest % 12) + 12) % 12]
    val octave = floor(midiNearest / 12f).toInt() - 1
    val targetFreq = referenceA4Hz * 2f.pow((midiNearest - 69) / 12f)
    return Triple(note, octave, targetFreq)
}

class YinPitchDetector {
    private val sampleRate = 44100
    private val bufferSize = 4096
    private val halfBuffer = bufferSize / 2
    private val yinBuffer = FloatArray(halfBuffer)
    private val floatSamples = FloatArray(bufferSize)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null

    @Volatile var referencePitchHz: Float = 440f
    @Volatile var autoDetect: Boolean = true
    @Volatile var selectedStringIndex: Int = 0
    @Volatile var tuningStrings: List<GuitarTuningString> = STANDARD_GUITAR_STRINGS
    @Volatile var preciseMode: Boolean = false

    private var smoothedFreq = 82.41f

    @SuppressLint("MissingPermission")
    fun start(onReading: (PitchReading) -> Unit, onError: (String) -> Unit) {
        if (captureJob?.isActive == true) return
        captureJob = scope.launch {
            val minBufBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSize * 2)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBufBytes * 2
                )
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: "Microphone unavailable.")
                }
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                withContext(Dispatchers.Main) {
                    onError("Could not initialize microphone audio capture.")
                }
                return@launch
            }

            val shortBuf = ShortArray(bufferSize)
            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(shortBuf, 0, bufferSize)
                    if (read <= 0) continue

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val f = shortBuf[i] / 32768f
                        floatSamples[i] = f
                        sumSq += f * f
                    }
                    val rms = sqrt(sumSq / read).toFloat()

                    val strings = tuningStrings
                    val manualIdx = selectedStringIndex.coerceIn(0, strings.lastIndex)

                    if (rms < 0.0085f) {
                        val target = strings[manualIdx]
                        val scaledTarget = scaleFrequencyForA4(target.targetFrequency, referencePitchHz)
                        withContext(Dispatchers.Main) {
                            onReading(
                                PitchReading(
                                    frequencyHz = 0f,
                                    smoothedFrequencyHz = scaledTarget,
                                    clarity = 0f,
                                    hasSignal = false,
                                    detectedNote = target.note,
                                    detectedOctave = target.octave,
                                    targetStringIndex = manualIdx,
                                    targetString = target,
                                    targetFrequencyHz = scaledTarget,
                                    centsDeviation = 0f,
                                    isInTune = false
                                )
                            )
                        }
                        continue
                    }

                    val (detectedHz, clarity) = detectYinPitch(floatSamples, read)
                    if (detectedHz in 60f..950f && clarity >= 0.68f) {
                        smoothedFreq = if (abs(detectedHz - smoothedFreq) > smoothedFreq * 0.25f) {
                            detectedHz
                        } else {
                            smoothedFreq * 0.72f + detectedHz * 0.28f
                        }

                        val targetIdx = if (autoDetect) {
                            strings.indices.minByOrNull { idx ->
                                val scaled = scaleFrequencyForA4(strings[idx].targetFrequency, referencePitchHz)
                                abs(1200f * log2(smoothedFreq / scaled))
                            } ?: manualIdx
                        } else {
                            manualIdx
                        }

                        val targetStr = strings[targetIdx]
                        val targetHz = scaleFrequencyForA4(targetStr.targetFrequency, referencePitchHz)
                        val cents = (1200f * log2(smoothedFreq / targetHz)).coerceIn(-50f, 50f)
                        val (note, oct, _) = frequencyToNearestNote(smoothedFreq, referencePitchHz)
                        val tol = if (preciseMode) 2f else 3f

                        withContext(Dispatchers.Main) {
                            onReading(
                                PitchReading(
                                    frequencyHz = detectedHz,
                                    smoothedFrequencyHz = smoothedFreq,
                                    clarity = clarity,
                                    hasSignal = true,
                                    detectedNote = note,
                                    detectedOctave = oct,
                                    targetStringIndex = targetIdx,
                                    targetString = targetStr,
                                    targetFrequencyHz = targetHz,
                                    centsDeviation = cents,
                                    isInTune = abs(cents) <= tol
                                )
                            )
                        }
                    }
                }
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
    }

    private fun detectYinPitch(buffer: FloatArray, len: Int): Pair<Float, Float> {
        val maxTau = (len / 2).coerceAtMost(halfBuffer - 1)
        val minTau = (sampleRate / 950f).toInt().coerceAtLeast(16)
        val upperTau = (sampleRate / 60f).toInt().coerceAtMost(maxTau - 1)

        yinBuffer[0] = 1f
        var runningSum = 0f

        for (tau in 1..upperTau) {
            var diff = 0f
            for (i in 0 until maxTau) {
                val d = buffer[i] - buffer[i + tau]
                diff += d * d
            }
            runningSum += diff
            yinBuffer[tau] = if (runningSum == 0f) 1f else (diff * tau) / runningSum
        }

        var bestTau = -1
        for (tau in minTau until upperTau) {
            if (yinBuffer[tau] < 0.16f) {
                var t = tau
                while (t + 1 < upperTau && yinBuffer[t + 1] < yinBuffer[t]) {
                    t++
                }
                bestTau = t
                break
            }
        }

        if (bestTau == -1) return 0f to 0f

        val s0 = yinBuffer[(bestTau - 1).coerceAtLeast(0)]
        val s1 = yinBuffer[bestTau]
        val s2 = yinBuffer[(bestTau + 1).coerceAtMost(upperTau)]
        val denom = 2f * (2f * s1 - s2 - s0)
        val betterTau = if (abs(denom) > 1e-6f) {
            bestTau + (s2 - s0) / denom
        } else {
            bestTau.toFloat()
        }

        val freq = if (betterTau > 0f) sampleRate / betterTau else 0f
        val clarity = (1f - s1).coerceIn(0f, 1f)
        return freq to clarity
    }
}
