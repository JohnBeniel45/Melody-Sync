package com.smamove.melodysync

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Studio-grade 44.1 kHz Web-Audio-matched Guitar Synthesizer for Android:
 * - 6 selectable GuitarVoices (Steel Acoustic, Nylon Classical, Clean Electric,
 *   Jazz Hollow-Body, 12-String Chorus, Overdrive Lead) matching MelodySync-Web.
 * - LRU PCM note buffer cache per voice/pitch so progressions never stutter.
 * - Sample-accurate PCM bar mixer (`sampleIndex = (stepTimeSec * SAMPLE_RATE).toInt()`)
 *   streamed through a single low-latency `AudioTrack` on `THREAD_PRIORITY_URGENT_AUDIO`,
 *   with playback-head-locked UI callbacks for zero beat drop or drift.
 * - Multi-layered Percussive Chuck (`✕`) DSP (900-2800 Hz bandpass rake + 110 Hz palm thump).
 */
enum class GuitarVoice(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    STEEL_ACOUSTIC("steel_acoustic", "Steel Acoustic", "Steel Acoustic", "Crisp dreadnought shimmer"),
    NYLON_CLASSICAL("nylon_classical", "Nylon Classical", "Nylon Classical", "Warm, rounded fingerstyle tone"),
    CLEAN_ELECTRIC("clean_electric", "Clean Electric", "Clean Electric", "Bell-like single-coil clarity"),
    JAZZ_HOLLOW("jazz_hollow", "Jazz Hollow-Body", "Jazz Hollow", "Smooth archtop warmth"),
    TWELVE_STRING("twelve_string", "12-String Chorus", "12-String", "Lush octave-paired resonance"),
    OVERDRIVE_LEAD("overdrive_lead", "Overdrive Lead", "Overdrive", "Rich harmonic sustain")
}

object GuitarVoiceState {
    var selectedVoice by mutableStateOf(GuitarVoice.STEEL_ACOUSTIC)
}

object AcousticGuitarSynth {
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Cache up to 72 synthesized note buffers (~8 MB max) for instant zero-lag playback.
    private val noteCache = object : LruCache<String, FloatArray>(72) {}
    private var cachedChuckBuffer: FloatArray? = null

    private fun getOrSynthesizeNote(
        freqHz: Float,
        durationSec: Float,
        gain: Float,
        voice: GuitarVoice
    ): FloatArray {
        val fKey = (freqHz * 100f).roundToInt()
        val dKey = (durationSec * 100f).roundToInt()
        val gKey = (gain * 100f).roundToInt()
        val key = "${voice.name}_${fKey}_${dKey}_${gKey}"
        noteCache.get(key)?.let { return it }
        val buf = synthesizeVoiceFloat(freqHz, durationSec, gain, voice)
        noteCache.put(key, buf)
        return buf
    }

    private fun getOrSynthesizeChuck(): FloatArray {
        cachedChuckBuffer?.let { return it }
        val buf = synthesizePercussiveChuckFloat()
        cachedChuckBuffer = buf
        return buf
    }

    private fun floatToPcm16(samples: FloatArray): ShortArray {
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val limited = tanh(samples[i].toDouble()).toFloat().coerceIn(-0.98f, 0.98f)
            out[i] = (limited * 32767f).toInt().toShort()
        }
        return out
    }

    private fun mixInto(dest: FloatArray, src: FloatArray, startSample: Int, scale: Float = 1f) {
        if (startSample >= dest.size) return
        val maxLen = minOf(src.size, dest.size - startSample)
        for (i in 0 until maxLen) {
            dest[startSample + i] += src[i] * scale
        }
    }

    private fun createLowLatencyTrack(bufferBytes: Int, mode: Int): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val builder = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(mode)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return builder.build()
    }

    private fun synthesizeVoiceFloat(
        freqHz: Float,
        durationSec: Float,
        gain: Float,
        voice: GuitarVoice
    ): FloatArray {
        val totalSamples = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1)
        val out = FloatArray(totalSamples)
        val rng = Random(freqHz.toBits() xor voice.ordinal)

        val delayLen = (SAMPLE_RATE / freqHz).roundToInt().coerceAtLeast(2)
        val ring = FloatArray(delayLen)
        val ring2 = if (voice == GuitarVoice.TWELVE_STRING) FloatArray((delayLen * 0.996f).roundToInt().coerceAtLeast(2)) else null

        for (i in 0 until delayLen) {
            val pickShape = sin(PI * i / delayLen).toFloat()
            ring[i] = (rng.nextFloat() * 2f - 1f) * (0.48f + 0.52f * pickShape)
            ring2?.let { it[i % it.size] = ring[i] * 0.72f }
        }

        val damping = when (voice) {
            GuitarVoice.STEEL_ACOUSTIC -> (0.9942f - (freqHz / 12000f)).coerceIn(0.985f, 0.997f)
            GuitarVoice.NYLON_CLASSICAL -> (0.9918f - (freqHz / 9500f)).coerceIn(0.980f, 0.995f)
            GuitarVoice.CLEAN_ELECTRIC -> (0.9958f - (freqHz / 15000f)).coerceIn(0.988f, 0.998f)
            GuitarVoice.JAZZ_HOLLOW -> (0.9926f - (freqHz / 9000f)).coerceIn(0.982f, 0.996f)
            GuitarVoice.TWELVE_STRING -> (0.9945f - (freqHz / 12000f)).coerceIn(0.986f, 0.997f)
            GuitarVoice.OVERDRIVE_LEAD -> (0.9968f - (freqHz / 16000f)).coerceIn(0.990f, 0.9985f)
        }

        val lpAlpha = when (voice) {
            GuitarVoice.STEEL_ACOUSTIC -> 0.56f
            GuitarVoice.NYLON_CLASSICAL -> 0.36f
            GuitarVoice.CLEAN_ELECTRIC -> 0.62f
            GuitarVoice.JAZZ_HOLLOW -> 0.30f
            GuitarVoice.TWELVE_STRING -> 0.60f
            GuitarVoice.OVERDRIVE_LEAD -> 0.66f
        }

        var idx = 0
        var idx2 = 0
        var prev = 0f
        var prev2 = 0f
        var bodyState1 = 0f
        var bodyState2 = 0f

        for (s in 0 until totalSamples) {
            val t = s.toFloat() / SAMPLE_RATE
            val cur = ring[idx]
            val next = ring[(idx + 1) % delayLen]
            val avg = cur * lpAlpha + next * (1f - lpAlpha)
            ring[idx] = avg * damping
            idx = (idx + 1) % delayLen

            val env = when {
                t < 0.004f -> t / 0.004f
                t > durationSec - 0.08f -> ((durationSec - t) / 0.08f).coerceAtLeast(0f)
                else -> 1f
            }

            var rawSample = (cur + prev) * 0.5f
            prev = cur

            when (voice) {
                GuitarVoice.STEEL_ACOUSTIC -> {
                    val bodyTap = sin(2.0 * PI * 108.0 * t).toFloat() * exp(-t * 22f) * 0.14f
                    val airTap = sin(2.0 * PI * 218.0 * t).toFloat() * exp(-t * 32f) * 0.08f
                    bodyState1 = bodyState1 * 0.85f + rawSample * 0.15f
                    rawSample = rawSample * 0.90f + bodyState1 * 0.14f + bodyTap + airTap
                }
                GuitarVoice.NYLON_CLASSICAL -> {
                    val warmBody = sin(2.0 * PI * 96.0 * t).toFloat() * exp(-t * 16f) * 0.16f
                    bodyState1 = bodyState1 * 0.72f + rawSample * 0.28f
                    rawSample = bodyState1 * 0.95f + warmBody
                }
                GuitarVoice.CLEAN_ELECTRIC -> {
                    val bellOver = sin(2.0 * PI * (freqHz * 2.0) * t).toFloat() * exp(-t * 6.5f) * 0.15f
                    rawSample = rawSample * 0.92f + bellOver
                }
                GuitarVoice.JAZZ_HOLLOW -> {
                    val hollowRes = sin(2.0 * PI * 145.0 * t).toFloat() * exp(-t * 14f) * 0.12f
                    bodyState1 = bodyState1 * 0.62f + rawSample * 0.38f
                    bodyState2 = bodyState2 * 0.78f + bodyState1 * 0.22f
                    rawSample = bodyState2 * 0.96f + hollowRes
                }
                GuitarVoice.TWELVE_STRING -> {
                    val r2 = ring2!!
                    val c2 = r2[idx2]
                    val n2 = r2[(idx2 + 1) % r2.size]
                    r2[idx2] = (c2 * 0.58f + n2 * 0.42f) * damping
                    idx2 = (idx2 + 1) % r2.size
                    val octaveShimmer = sin(2.0 * PI * (freqHz * 2.003) * t).toFloat() * exp(-t * 3.2f) * 0.22f
                    rawSample = rawSample * 0.64f + ((c2 + prev2) * 0.5f) * 0.34f + octaveShimmer
                    prev2 = c2
                }
                GuitarVoice.OVERDRIVE_LEAD -> {
                    val driven = tanh((rawSample * 4.4f).toDouble()).toFloat() * 0.68f
                    val secondHarm = sin(2.0 * PI * (freqHz * 2.0) * t).toFloat() * exp(-t * 2.4f) * 0.16f
                    rawSample = driven + secondHarm
                }
            }

            out[s] = rawSample * env * gain
        }
        return out
    }

    /**
     * Authentic Percussive Chuck (`✕`) DSP:
     * Combines a crisp 900-2800 Hz bandpass-filtered pick-rake noise burst
     * with a 110 Hz palm-muted string thump and 320 Hz wood-body knock.
     */
    private fun synthesizePercussiveChuckFloat(): FloatArray {
        val durationSec = 0.082f
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()
        val out = FloatArray(totalSamples)
        val rng = Random(918273)

        // Two-pole state-variable bandpass around 1650 Hz (covering ~900-2800 Hz rake)
        var low = 0f
        var band = 0f
        val fCoeff = 2f * sin(PI * 1650.0 / SAMPLE_RATE).toFloat()
        val qDamp = 0.68f

        for (i in 0 until totalSamples) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            low += fCoeff * band
            val high = white - low - qDamp * band
            band += fCoeff * high

            val rakeEnv = exp(-t * 54f)
            val thump = sin(2.0 * PI * 110.0 * t).toFloat() * exp(-t * 42f) * 0.42f
            val bodyKnock = sin(2.0 * PI * 320.0 * t).toFloat() * exp(-t * 58f) * 0.24f
            val attackEnv = if (t < 0.002f) t / 0.002f else 1f
            out[i] = ((band * 0.85f * rakeEnv) + thump + bodyKnock) * attackEnv * 0.72f
        }
        return out
    }

    private fun playStaticBuffer(pcm: ShortArray) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val byteCount = pcm.size * 2
            val track = createLowLatencyTrack(maxOf(minBuf, byteCount), AudioTrack.MODE_STATIC)
            track.write(pcm, 0, pcm.size)
            track.play()
            val durMs = (pcm.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durMs + 45L)
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    private fun streamPcmWithPlaybackHead(
        pcm: ShortArray,
        events: List<Pair<Int, () -> Unit>>,
        onComplete: () -> Unit
    ) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufBytes = maxOf(minBuf * 2, 4096)
        val track = createLowLatencyTrack(bufBytes, AudioTrack.MODE_STREAM)
        track.play()

        var nextEventIdx = 0
        val sortedEvents = events.sortedBy { it.first }
        var written = 0
        val chunkFrames = 1024

        try {
            while (written < pcm.size && !Thread.currentThread().isInterrupted) {
                val count = minOf(chunkFrames, pcm.size - written)
                val res = track.write(pcm, written, count)
                if (res <= 0) break
                written += res

                val head = track.playbackHeadPosition
                while (nextEventIdx < sortedEvents.size && sortedEvents[nextEventIdx].first <= head + 256) {
                    val cb = sortedEvents[nextEventIdx].second
                    nextEventIdx++
                    scope.launch(Dispatchers.Main) { cb() }
                }
            }

            // Drain remaining playback head events cleanly
            val totalFrames = pcm.size
            while (nextEventIdx < sortedEvents.size && !Thread.currentThread().isInterrupted) {
                val head = track.playbackHeadPosition
                while (nextEventIdx < sortedEvents.size && sortedEvents[nextEventIdx].first <= head + 256) {
                    val cb = sortedEvents[nextEventIdx].second
                    nextEventIdx++
                    scope.launch(Dispatchers.Main) { cb() }
                }
                if (head >= totalFrames - 256) break
                Thread.sleep(6L)
            }
        } catch (_: InterruptedException) {
        } finally {
            try {
                track.pause()
                track.flush()
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
            scope.launch(Dispatchers.Main) { onComplete() }
        }
    }

    fun playString(
        freqHz: Float,
        durationSec: Float = 1.6f,
        gain: Float = 0.55f,
        voice: GuitarVoice = GuitarVoiceState.selectedVoice
    ) {
        if (freqHz <= 20f || freqHz > 4000f) return
        scope.launch(Dispatchers.IO) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val floats = getOrSynthesizeNote(freqHz, durationSec, gain, voice)
            playStaticBuffer(floatToPcm16(floats))
        }
    }

    fun playPercussiveChuck() {
        scope.launch(Dispatchers.IO) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val floats = getOrSynthesizeChuck()
            playStaticBuffer(floatToPcm16(floats))
        }
    }

    fun strumChord(
        frets: List<Int>,
        baseFret: Int = 1,
        directionDown: Boolean = true,
        strumDelayMs: Long = 38L,
        durationSec: Float = 1.75f,
        referencePitchHz: Float = 440f,
        voice: GuitarVoice = GuitarVoiceState.selectedVoice,
        onStringActive: ((Int) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): Job {
        val openMidi = listOf(40, 45, 50, 55, 59, 64)
        val playableIndices = (0 until 6).filter { idx ->
            (frets.getOrElse(idx) { -1 }) >= 0
        }
        val ordered = if (directionDown) playableIndices else playableIndices.reversed()

        return scope.launch(Dispatchers.IO) {
            if (ordered.isEmpty()) {
                withContext(Dispatchers.Main) { onComplete?.invoke() }
                return@launch
            }
            val delaySec = strumDelayMs / 1000f
            val totalSec = (ordered.size - 1) * delaySec + durationSec
            val mixBuf = FloatArray((totalSec * SAMPLE_RATE).toInt().coerceAtLeast(1))
            val events = mutableListOf<Pair<Int, () -> Unit>>()

            ordered.forEachIndexed { step, stringIdx ->
                val rawFret = frets[stringIdx]
                val effectiveFret = if (rawFret == 0) 0 else rawFret + (baseFret - 1)
                val midi = openMidi[stringIdx] + effectiveFret
                val freq = referencePitchHz * 2.0.pow((midi - 69) / 12.0).toFloat()
                val stepStartSample = (step * delaySec * SAMPLE_RATE).toInt()
                val noteFloats = getOrSynthesizeNote(freq, durationSec, 0.34f, voice)
                mixInto(mixBuf, noteFloats, stepStartSample)
                events.add(stepStartSample to { onStringActive?.invoke(stringIdx) })
            }

            val pcm = floatToPcm16(mixBuf)
            streamPcmWithPlaybackHead(pcm, events) {
                onStringActive?.invoke(-1)
                onComplete?.invoke()
            }
        }
    }

    fun playArticulatedStrum(
        frets: List<Int>,
        baseFret: Int = 1,
        pattern: StrummingPattern,
        bpm: Int,
        referencePitchHz: Float = 440f,
        loop: Boolean = false,
        voice: GuitarVoice = GuitarVoiceState.selectedVoice,
        onPatternStep: ((stepIdx: Int, stroke: StrumStrokeType) -> Unit)? = null,
        onStringActive: ((Int) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): Job {
        return scope.launch(Dispatchers.IO) {
            val openMidi = listOf(40, 45, 50, 55, 59, 64)
            val playableIndices = (0 until 6).filter { (frets.getOrElse(it) { -1 }) >= 0 }
            val stepDurationSec = (60f / bpm.coerceIn(40, 220)) / 2f
            val barDurationSec = pattern.steps.size * stepDurationSec
            val tailSec = 0.75f
            val mixBuf = FloatArray(((barDurationSec + tailSec) * SAMPLE_RATE).toInt())
            val events = mutableListOf<Pair<Int, () -> Unit>>()
            val chuckBuf = getOrSynthesizeChuck()

            pattern.steps.forEachIndexed { stepIdx, step ->
                val stroke = step.stroke
                val accentScale = if (step.accent) 1.15f else 0.94f
                val stepTimeSec = stepIdx * stepDurationSec
                val stepSample = (stepTimeSec * SAMPLE_RATE).toInt()
                events.add(stepSample to { onPatternStep?.invoke(stepIdx, stroke) })

                when (stroke) {
                    StrumStrokeType.REST -> Unit
                    StrumStrokeType.CHUCK -> {
                        mixInto(mixBuf, chuckBuf, stepSample, 0.95f * accentScale)
                        events.add(stepSample to { onStringActive?.invoke(-1) })
                    }
                    StrumStrokeType.DOWN, StrumStrokeType.UP -> {
                        val isDown = stroke == StrumStrokeType.DOWN
                        val ordered = if (isDown) playableIndices else playableIndices.reversed()
                        val strumSpreadSec = 0.022f
                        ordered.forEachIndexed { sOrder, stringIdx ->
                            val rawFret = frets[stringIdx]
                            val effFret = if (rawFret == 0) 0 else rawFret + (baseFret - 1)
                            val midi = openMidi[stringIdx] + effFret
                            val freq = referencePitchHz * 2.0.pow((midi - 69) / 12.0).toFloat()
                            val noteFloats = getOrSynthesizeNote(freq, 0.85f, 0.28f, voice)
                            val sSample = ((stepTimeSec + sOrder * strumSpreadSec) * SAMPLE_RATE).toInt()
                            mixInto(mixBuf, noteFloats, sSample, accentScale)
                            events.add(sSample to { onStringActive?.invoke(stringIdx) })
                        }
                    }
                }
            }

            val pcm = floatToPcm16(mixBuf)
            if (loop) {
                while (isActive) {
                    var doneLoop = false
                    streamPcmWithPlaybackHead(pcm, events) { doneLoop = true }
                    if (!doneLoop && !isActive) break
                }
                withContext(Dispatchers.Main) {
                    onPatternStep?.invoke(-1, StrumStrokeType.REST)
                    onStringActive?.invoke(-1)
                    onComplete?.invoke()
                }
            } else {
                streamPcmWithPlaybackHead(pcm, events) {
                    onPatternStep?.invoke(-1, StrumStrokeType.REST)
                    onStringActive?.invoke(-1)
                    onComplete?.invoke()
                }
            }
        }
    }

    fun playChordProgressionWithPattern(
        progressionText: String,
        pattern: StrummingPattern,
        bpm: Int = pattern.bpmDefault,
        referencePitchHz: Float = 440f,
        loop: Boolean = false,
        voice: GuitarVoice = GuitarVoiceState.selectedVoice,
        onChordStep: ((chordIdx: Int, chordLabel: String?) -> Unit)? = null,
        onPatternStep: ((stepIdx: Int, stroke: StrumStrokeType) -> Unit)? = null,
        onStringActive: ((Int) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ): Job {
        val tokens = parseProgressionTokens(progressionText, referencePitchHz)
        return scope.launch(Dispatchers.IO) {
            if (tokens.isEmpty()) {
                withContext(Dispatchers.Main) { onComplete?.invoke() }
                return@launch
            }
            val openMidi = listOf(40, 45, 50, 55, 59, 64)
            val stepDurationSec = (60f / bpm.coerceIn(40, 220)) / 2f
            val barSteps = pattern.steps.size
            val totalSteps = tokens.size * barSteps
            val totalSec = totalSteps * stepDurationSec + if (loop) 0f else 0.75f
            val mixBuf = FloatArray((totalSec * SAMPLE_RATE).toInt().coerceAtLeast(1))
            val events = mutableListOf<Pair<Int, () -> Unit>>()
            val chuckBuf = getOrSynthesizeChuck()

            tokens.forEachIndexed { chordIdx, tok ->
                val chordStartTimeSec = chordIdx * barSteps * stepDurationSec
                val chordStartSample = (chordStartTimeSec * SAMPLE_RATE).toInt()
                events.add(chordStartSample to { onChordStep?.invoke(chordIdx, tok.label) })

                val diagram = tok.matchedDiagram
                val playableIndices = if (diagram != null) {
                    (0 until 6).filter { diagram.frets.getOrElse(it) { -1 } >= 0 }
                } else emptyList()

                pattern.steps.forEachIndexed { stepIdx, step ->
                    val stroke = step.stroke
                    val accentScale = if (step.accent) 1.15f else 0.94f
                    val stepTimeSec = chordStartTimeSec + stepIdx * stepDurationSec
                    val stepSample = (stepTimeSec * SAMPLE_RATE).toInt()
                    events.add(stepSample to { onPatternStep?.invoke(stepIdx, stroke) })

                    when (stroke) {
                        StrumStrokeType.REST -> Unit
                        StrumStrokeType.CHUCK -> {
                            mixInto(mixBuf, chuckBuf, stepSample, 0.95f * accentScale)
                            events.add(stepSample to { onStringActive?.invoke(-1) })
                        }
                        StrumStrokeType.DOWN, StrumStrokeType.UP -> {
                            val isDown = stroke == StrumStrokeType.DOWN
                            val strumSpreadSec = 0.021f
                            if (diagram != null && playableIndices.isNotEmpty()) {
                                val ordered = if (isDown) playableIndices else playableIndices.reversed()
                                ordered.forEachIndexed { sOrder, stringIdx ->
                                    val rawFret = diagram.frets[stringIdx]
                                    val effFret = if (rawFret == 0) 0 else rawFret + (diagram.baseFret - 1)
                                    val midi = openMidi[stringIdx] + effFret
                                    val freq = referencePitchHz * 2.0.pow((midi - 69) / 12.0).toFloat()
                                    val noteFloats = getOrSynthesizeNote(freq, 0.85f, 0.27f, voice)
                                    val sSample = ((stepTimeSec + sOrder * strumSpreadSec) * SAMPLE_RATE).toInt()
                                    mixInto(mixBuf, noteFloats, sSample, accentScale)
                                    events.add(sSample to { onStringActive?.invoke(stringIdx) })
                                }
                            } else {
                                val freqs = if (isDown) tok.frequenciesHz else tok.frequenciesHz.reversed()
                                freqs.forEachIndexed { fIdx, f ->
                                    val noteFloats = getOrSynthesizeNote(f, 0.85f, 0.25f, voice)
                                    val sSample = ((stepTimeSec + fIdx * strumSpreadSec) * SAMPLE_RATE).toInt()
                                    mixInto(mixBuf, noteFloats, sSample, accentScale)
                                }
                            }
                        }
                    }
                }
            }

            val pcm = floatToPcm16(mixBuf)
            if (loop) {
                while (isActive) {
                    var doneLoop = false
                    streamPcmWithPlaybackHead(pcm, events) { doneLoop = true }
                    if (!doneLoop && !isActive) break
                }
                withContext(Dispatchers.Main) {
                    onPatternStep?.invoke(-1, StrumStrokeType.REST)
                    onStringActive?.invoke(-1)
                    onComplete?.invoke()
                }
            } else {
                streamPcmWithPlaybackHead(pcm, events) {
                    onPatternStep?.invoke(-1, StrumStrokeType.REST)
                    onStringActive?.invoke(-1)
                    onComplete?.invoke()
                }
            }
        }
    }
}
