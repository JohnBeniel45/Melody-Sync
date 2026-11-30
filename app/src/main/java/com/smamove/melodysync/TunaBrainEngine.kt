package com.smamove.melodysync

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

enum class TunaModelTier(
    val id: String,
    val title: String,
    val tierBadge: String,
    val connectivityBadge: String,
    val description: String,
    val fileNames: List<String>
) {
    LOW(
        id = "low",
        title = "Tuna Instant",
        tierBadge = "Low • Ultra-Fast",
        connectivityBadge = "100% Offline • Built-in",
        description = "Works instantly on all phones with zero downloads and built-in music & theory tools.",
        fileNames = emptyList()
    ),
    MEDIUM(
        id = "medium",
        title = "Qwen 3 (4B Server)",
        tierBadge = "Medium • Balanced AI",
        connectivityBadge = "Server AI + Live Web",
        description = "Balanced quantized server AI with live web search context for songs, theory & general questions.",
        fileNames = listOf("qwen2.5-1.5b-instruct-int4.task", "qwen.task")
    ),
    HIGH(
        id = "high",
        title = "Gemma 3 (4B Server)",
        tierBadge = "High • Deep AI",
        connectivityBadge = "Server AI + Live Web",
        description = "Direct, accurate answers & songwriting powered by Gemma 3 (4B) server + live web context.",
        fileNames = listOf(
            "gemma3-1b-it-int4.task",
            "Gemma3-1B-IT_multi-prefill-seq_q4_ekv2048.task",
            "gemma-3-1b-it-int4.task",
            "gemma-2b-it-gpu-int4.bin",
            "gemma.task"
        )
    )
}

data class TunaActionLink(
    val label: String,
    val url: String
)

data class TunaAiReply(
    val text: String,
    val moodTag: String = "Assistant",
    val links: List<TunaActionLink> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val saveableRiffTitle: String? = null,
    val saveableProgression: String? = null,
    val poweredByLocalLlm: Boolean = false
)

object TunaBrainEngine {

    private const val PREFS_NAME = "tuna_ai_engine_prefs"
    private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    private const val KEY_OPENAI_COMPAT_URL = "openai_compat_url"
    private const val KEY_OPENAI_COMPAT_KEY = "openai_compat_key"

    private const val DEFAULT_SERVER_URL = "http://10.0.2.2:11434/v1"
    private const val DEFAULT_SERVER_KEY = "ollama"

    private val llmExecutor = Executors.newSingleThreadExecutor()
    private val llmDispatcher: CoroutineDispatcher = llmExecutor.asCoroutineDispatcher()
    private val modelMutex = Mutex()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var llmInference: LlmInference? = null

    @Volatile
    private var loadedTier: TunaModelTier? = null

    @Volatile
    private var selectedTier: TunaModelTier = TunaModelTier.HIGH

    @Volatile
    private var lastLoadError: String? = null

    private var lastRootNote: String = "C"
    private var lastGearQuery: String? = null
    private val recentTurns = ArrayDeque<Pair<String, String>>(6)
    private val chromaticNotes = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    private val officialBrandSites = linkedMapOf(
        "Roland" to "https://www.roland.com/global/",
        "Yamaha" to "https://in.yamaha.com/en/products/musical_instruments/index.html",
        "Alesis" to "https://www.alesis.com/",
        "Casio" to "https://www.casio.com/in/electronic-musical-instruments/",
        "Fender" to "https://www.fender.com/",
        "Ibanez" to "https://www.ibanez.com/",
        "Taylor" to "https://www.taylorguitars.com/",
        "Martin" to "https://www.martinguitar.com/",
        "Cort" to "https://www.cortguitars.com/",
        "Boss" to "https://www.boss.info/global/",
        "Focusrite" to "https://focusrite.com/",
        "Shure" to "https://www.shure.com/en-IN",
        "Audio-Technica" to "https://www.audio-technica.com/",
        "Akai" to "https://www.akaipro.com/",
        "Korg" to "https://www.korg.com/",
        "Kawai" to "https://www.kawai-global.com/",
        "Gibson" to "https://www.gibson.com/",
        "Epiphone" to "https://www.epiphone.com/",
        "Pearl" to "https://pearldrum.com/",
        "Tama" to "https://www.tama.com/",
        "Mapex" to "https://www.mapexdrums.com/",
        "Zildjian" to "https://zildjian.com/",
        "Meinl" to "https://meinlpercussion.com/",
        "Behringer" to "https://www.behringer.com/",
        "Sennheiser" to "https://www.sennheiser.com/en-in",
        "Rode" to "https://rode.com/",
        "Novation" to "https://novationmusic.com/",
        "Arturia" to "https://www.arturia.com/",
        "Marshall" to "https://www.marshall.com/",
        "Zoom" to "https://zoomcorp.com/",
        "Hohner" to "https://www.hohner.de/en",
        "Kala" to "https://kalabrand.com/",
        "Muramatsu" to "https://www.muramatsuflute.com/english/",
        "Buffet Crampon" to "https://www.buffet-crampon.com/en/"
    )

    private fun currentFormattedDate(): String {
        val formatter = SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH)
        return formatter.format(Date())
    }

    fun configureCloudEndpoints(
        context: Context,
        geminiApiKey: String? = null,
        openAiCompatibleUrl: String? = null,
        openAiCompatibleApiKey: String? = null
    ) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (geminiApiKey != null) prefs.putString(KEY_GEMINI_API_KEY, geminiApiKey.trim())
        if (openAiCompatibleUrl != null) prefs.putString(KEY_OPENAI_COMPAT_URL, openAiCompatibleUrl.trim())
        if (openAiCompatibleApiKey != null) prefs.putString(KEY_OPENAI_COMPAT_KEY, openAiCompatibleApiKey.trim())
        prefs.apply()
    }

    fun getSelectedTier(): TunaModelTier = selectedTier

    fun getLastLoadError(): String? = lastLoadError

    fun isModelFileAvailable(context: Context, tier: TunaModelTier): Boolean {
        if (tier == TunaModelTier.LOW) return true
        return hasCloudConfig(context.applicationContext) || findModelFileForTier(context, tier) != null
    }

    fun getActiveStatusSubtitle(context: Context): String {
        appContext = context.applicationContext
        val hasCloud = hasCloudConfig(context.applicationContext)
        return when (selectedTier) {
            TunaModelTier.LOW -> "Low • Instant Offline"
            TunaModelTier.MEDIUM -> when {
                hasCloud -> "Medium • Qwen 3 (4B) + Live Web"
                loadedTier == TunaModelTier.MEDIUM -> "Medium • Qwen + Live Web"
                isModelFileAvailable(context, TunaModelTier.MEDIUM) -> "Medium • Qwen Ready"
                else -> "Medium • Live Web + Fallback"
            }
            TunaModelTier.HIGH -> when {
                hasCloud -> "High • Gemma 3 (4B) + Live Web"
                loadedTier == TunaModelTier.HIGH -> "High • Gemma + Live Web"
                isModelFileAvailable(context, TunaModelTier.HIGH) -> "High • Gemma Ready"
                else -> "High • Live Web + Fallback"
            }
        }
    }

    suspend fun selectModelTier(context: Context, tier: TunaModelTier) {
        appContext = context.applicationContext
        selectedTier = tier
        lastLoadError = null

        if (tier == TunaModelTier.LOW) {
            modelMutex.withLock {
                withContext(llmDispatcher) {
                    runCatching { llmInference?.close() }
                    llmInference = null
                    loadedTier = null
                }
            }
            return
        }

        if (hasCloudConfig(context.applicationContext)) return
        warmUpTierModel(context, tier)
    }

    private suspend fun warmUpTierModel(context: Context, tier: TunaModelTier) {
        modelMutex.withLock {
            if (loadedTier == tier && llmInference != null) return

            withContext(llmDispatcher) {
                try {
                    runCatching { llmInference?.close() }
                    llmInference = null
                    loadedTier = null

                    val modelFile = findModelFileForTier(context, tier)
                    if (modelFile == null) {
                        lastLoadError = "No local .task file for ${tier.title}; using server/web AI."
                        return@withContext
                    }

                    val options = LlmInference.LlmInferenceOptions.builder()
                        .setModelPath(modelFile.absolutePath)
                        .setMaxTokens(1024)
                        .setMaxTopK(40)
                        .build()

                    llmInference = LlmInference.createFromOptions(context.applicationContext, options)
                    loadedTier = tier
                    lastLoadError = null
                } catch (t: Throwable) {
                    llmInference = null
                    loadedTier = null
                    lastLoadError = t.message ?: t.javaClass.simpleName
                }
            }
        }
    }

    private fun findModelFileForTier(context: Context, tier: TunaModelTier): File? {
        if (tier == TunaModelTier.LOW) return null
        PlayAiPackManager.getInstalledPackModelFile(context, tier)?.let { return it }

        val searchDirs = listOfNotNull(
            File(context.filesDir, "models"),
            context.filesDir,
            context.getExternalFilesDir(null),
            File("/data/local/tmp/llm"),
            File("/data/local/tmp")
        )
        for (dir in searchDirs) {
            for (fileName in tier.fileNames) {
                val f = File(dir, fileName)
                if (f.exists() && f.isFile && f.length() > 10_000_000L) {
                    return f
                }
            }
        }
        return null
    }

    private fun hasCloudConfig(ctx: Context?): Boolean {
        if (ctx == null) return DEFAULT_SERVER_URL.isNotBlank()
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val geminiKey = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()
        val compatUrl = prefs.getString(KEY_OPENAI_COMPAT_URL, DEFAULT_SERVER_URL).orEmpty()
        val compatKey = prefs.getString(KEY_OPENAI_COMPAT_KEY, DEFAULT_SERVER_KEY).orEmpty()
        return geminiKey.isNotBlank() || (compatUrl.isNotBlank() && compatKey.isNotBlank())
    }

    private fun sanitizeModelText(raw: String): String {
        val withoutThink = raw
            .replace(Regex("<think>.*?</think>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
            .replace(Regex("<think>.*", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
        return withoutThink
            .replace(Regex("\\[([^\\]]*)]\\(https?://[^)]+\\)"), "$1")
            .replace(Regex("https?://\\S+"), "")
            .replace("\\r\\n", "\n")
            .replace("\\n", "\n")
            .replace("\\t", " ")
            .replace(Regex(" {2,}"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun recordTurn(userPrompt: String, assistantReply: String) {
        val cleanReply = sanitizeModelText(assistantReply)
        if (userPrompt.isBlank() || cleanReply.isBlank()) return
        if (cleanReply.startsWith("Server issue:")) return
        if (recentTurns.size >= 4) {
            recentTurns.removeFirst()
        }
        recentTurns.addLast(userPrompt to cleanReply.take(260))
    }

    private fun hasBuyingIntent(lower: String): Boolean {
        return containsAny(
            lower,
            "recommend", "buy", "purchase", "link", "amazon", "flipkart",
            "price", "cost", "shop", "store", "order", "best ", "suggest",
            "budget", "under ", "where to get", "website", "official", "top "
        )
    }

    private fun answerOnlySystemPrompt(userName: String, today: String, webContext: String?): String {
        return buildString {
            append("You are Tuna, a helpful and concise AI assistant inside MelodySync for $userName. Current date: $today. ")
            append("Keep answers clear, direct, and concise (under 110 words for gear recommendations). Avoid filler greetings or unrelated tangents. ")
            append("When recommending any musical instrument or gear, name 2 or 3 real models briefly, and DO NOT write raw website URLs because MelodySync automatically shows clickable Amazon, Flipkart, and Official buttons below your reply. ")
            if (!webContext.isNullOrBlank()) {
                append("Use the following reference context only if directly relevant:\n$webContext")
            }
        }
    }

    fun streamReply(rawPrompt: String, userName: String): Flow<TunaAiReply> {
        val prompt = rawPrompt.trim()
        val metadata = buildStructuredReply(prompt, userName)
        val activeInference = llmInference
        val activeTier = loadedTier
        val ctx = appContext

        if (selectedTier != TunaModelTier.LOW && hasCloudConfig(ctx)) {
            return streamFromCloudLlm(ctx, selectedTier, prompt, userName, metadata)
        }

        if (selectedTier != TunaModelTier.LOW && activeInference != null && activeTier != null) {
            return streamFromLocalLlmWithWeb(activeInference, activeTier, prompt, userName, metadata)
        }

        return flow {
            val resolvedLinks = resolveShoppingLinks(prompt, metadata.text, metadata.links)
            val finalMeta = metadata.copy(links = resolvedLinks)
            val words = finalMeta.text.split(" ")
            val builder = StringBuilder()
            for (i in words.indices) {
                if (i > 0) builder.append(" ")
                builder.append(words[i])
                emit(finalMeta.copy(text = builder.toString()))
                delay(16)
            }
        }.flowOn(llmDispatcher)
    }

    private fun shouldFetchWebContext(prompt: String): Boolean {
        val lower = prompt.lowercase(Locale.getDefault()).trim()
        if (isGreetingPrompt(lower)) return false
        if (trySolveMathOrBpm(lower) != null) return false
        if (hasBuyingIntent(lower)) return false
        return true
    }

    private fun fetchQuickReferenceContext(userPrompt: String): String? {
        val cleaned = userPrompt
            .replace(Regex("\\b(?i)tn\\b"), "Tamil Nadu")
            .replace(Regex("\\b(?i)cm\\b"), "Chief Minister")
            .replace(Regex("\\b(?i)pm\\b"), "Prime Minister")
            .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return null

        return runCatching {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&srlimit=2"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", "MelodySync-Android/1.0")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()

            val arr = JSONObject(body).optJSONObject("query")?.optJSONArray("search") ?: return@runCatching null
            if (arr.length() == 0) return@runCatching null
            val snippets = mutableListOf<String>()
            for (i in 0 until minOf(2, arr.length())) {
                val item = arr.getJSONObject(i)
                val title = item.optString("title", "")
                val snippet = item.optString("snippet", "")
                    .replace(Regex("<[^>]*>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (title.isNotBlank() && snippet.isNotBlank()) {
                    snippets.add("$title: $snippet")
                }
            }
            snippets.joinToString("\n").takeIf { it.isNotBlank() }
        }.getOrNull()?.take(700)
    }

    private fun streamFromLocalLlmWithWeb(
        inference: LlmInference,
        tier: TunaModelTier,
        userPrompt: String,
        userName: String,
        metadata: TunaAiReply
    ): Flow<TunaAiReply> = callbackFlow {
        val today = currentFormattedDate()
        val initialLinks = resolveShoppingLinks(userPrompt, "", metadata.links)
        val webContext = if (shouldFetchWebContext(userPrompt)) {
            runCatching { fetchQuickReferenceContext(userPrompt) }.getOrNull()
        } else null
        val hasWeb = !webContext.isNullOrBlank()

        val historyBlock = if (recentTurns.isNotEmpty()) {
            buildString {
                append("\nRecent conversation:\n")
                for ((u, a) in recentTurns) {
                    append("User: $u\nAssistant: $a\n")
                }
            }
        } else {
            ""
        }

        val systemInstruction = answerOnlySystemPrompt(userName, today, webContext) + historyBlock
        val formattedPrompt = if (tier == TunaModelTier.MEDIUM) {
            "<|im_start|>system\n$systemInstruction<|im_end|>\n<|im_start|>user\n$userPrompt<|im_end|>\n<|im_start|>assistant\n"
        } else {
            "<start_of_turn>user\n$systemInstruction\n\nUser: $userPrompt<end_of_turn>\n<start_of_turn>model\n"
        }

        val acc = StringBuilder()
        val finished = AtomicBoolean(false)
        val sessionRef = AtomicReference<LlmInferenceSession?>(null)
        val badgeLabel = if (hasWeb) "${tier.title} • Live Web" else "${tier.title} • Offline"

        fun finishStream(fallbackIfEmpty: Boolean) {
            if (!finished.compareAndSet(false, true)) return
            val currentText = sanitizeModelText(acc.toString())
            if (currentText.isNotEmpty()) {
                val resolvedLinks = resolveShoppingLinks(userPrompt, currentText, initialLinks)
                recordTurn(userPrompt, currentText)
                trySend(
                    metadata.copy(
                        text = currentText,
                        moodTag = badgeLabel,
                        links = resolvedLinks,
                        poweredByLocalLlm = true
                    )
                )
            } else if (fallbackIfEmpty) {
                val resolvedLinks = resolveShoppingLinks(userPrompt, metadata.text, initialLinks)
                recordTurn(userPrompt, metadata.text)
                trySend(metadata.copy(text = sanitizeModelText(metadata.text), links = resolvedLinks))
            }
            llmExecutor.execute {
                val currentSession = sessionRef.getAndSet(null)
                runCatching { currentSession?.close() }
            }
            close()
        }

        try {
            val sessionOptions = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                .setTemperature(0.25f)
                .setTopK(40)
                .build()

            val createdSession = LlmInferenceSession.createFromOptions(inference, sessionOptions)
            sessionRef.set(createdSession)
            createdSession.addQueryChunk(formattedPrompt)
            createdSession.generateResponseAsync { partialResult, done ->
                if (!partialResult.isNullOrEmpty()) {
                    acc.append(partialResult)
                    if (!finished.get()) {
                        val cleanedPartial = sanitizeModelText(acc.toString())
                        if (cleanedPartial.isNotEmpty()) {
                            val liveLinks = resolveShoppingLinks(userPrompt, cleanedPartial, initialLinks)
                            trySend(
                                metadata.copy(
                                    text = cleanedPartial,
                                    moodTag = badgeLabel,
                                    links = liveLinks,
                                    poweredByLocalLlm = true
                                )
                            )
                        }
                    }
                }
                if (done) {
                    finishStream(fallbackIfEmpty = true)
                }
            }
        } catch (_: Throwable) {
            finishStream(fallbackIfEmpty = true)
        }

        awaitClose {
            finished.set(true)
            llmExecutor.execute {
                val currentSession = sessionRef.getAndSet(null)
                runCatching { currentSession?.close() }
            }
        }
    }.flowOn(llmDispatcher)

    private fun streamFromCloudLlm(
        ctx: Context?,
        tier: TunaModelTier,
        userPrompt: String,
        userName: String,
        fallbackMetadata: TunaAiReply
    ): Flow<TunaAiReply> = flow {
        val today = currentFormattedDate()
        val initialLinks = resolveShoppingLinks(userPrompt, "", fallbackMetadata.links)
        val prefs = ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val geminiKey = prefs?.getString(KEY_GEMINI_API_KEY, "").orEmpty()
        val compatUrl = prefs?.getString(KEY_OPENAI_COMPAT_URL, DEFAULT_SERVER_URL).orEmpty()
        val compatKey = prefs?.getString(KEY_OPENAI_COMPAT_KEY, DEFAULT_SERVER_KEY).orEmpty()

        val webContext = if (shouldFetchWebContext(userPrompt)) {
            withContext(llmDispatcher) { runCatching { fetchQuickReferenceContext(userPrompt) }.getOrNull() }
        } else {
            null
        }

        val systemPrompt = answerOnlySystemPrompt(userName, today, webContext)
        var serverError: String? = null

        if (compatUrl.isNotBlank() && compatKey.isNotBlank()) {
            val modelName = if (tier == TunaModelTier.HIGH) "gemma3:4b" else "qwen3:4b"
            val tag = if (tier == TunaModelTier.HIGH) "Gemma 3 (4B) • Server" else "Qwen 3 (4B) • Server"
            val acc = StringBuilder()
            var streamedAny = false

            runCatching {
                streamOpenAiCompatibleChat(compatUrl, compatKey, modelName, systemPrompt, userPrompt) { token ->
                    acc.append(token)
                    streamedAny = true
                    val cleanedPartial = sanitizeModelText(acc.toString())
                    if (cleanedPartial.isNotEmpty()) {
                        val liveLinks = resolveShoppingLinks(userPrompt, cleanedPartial, initialLinks)
                        emit(fallbackMetadata.copy(text = cleanedPartial, moodTag = tag, links = liveLinks))
                    }
                }
            }.onFailure { err ->
                serverError = err.message ?: "Connection or timeout error"
            }

            val finalClean = sanitizeModelText(acc.toString())
            if (streamedAny && finalClean.isNotBlank()) {
                val resolvedLinks = resolveShoppingLinks(userPrompt, finalClean, initialLinks)
                recordTurn(userPrompt, finalClean)
                emit(fallbackMetadata.copy(text = finalClean, moodTag = tag, links = resolvedLinks))
                return@flow
            } else if (serverError == null) {
                serverError = "Empty response returned from $modelName"
            }
        }

        if (geminiKey.isNotBlank()) {
            val modelId = if (tier == TunaModelTier.HIGH) "gemini-2.5-flash" else "gemini-2.5-flash-lite"
            val answerText = withContext(llmDispatcher) {
                runCatching { callGeminiGenerateContent(geminiKey, modelId, systemPrompt, userPrompt) }.getOrNull()
            }
            if (!answerText.isNullOrBlank()) {
                val cleaned = sanitizeModelText(answerText)
                val resolvedLinks = resolveShoppingLinks(userPrompt, cleaned, initialLinks)
                recordTurn(userPrompt, cleaned)
                emit(fallbackMetadata.copy(text = cleaned, moodTag = "Cloud AI", links = resolvedLinks))
                return@flow
            }
        }

        val isGenericFallback = fallbackMetadata.moodTag == "Tuna Studio AI" &&
                !isGreetingPrompt(userPrompt.lowercase(Locale.getDefault()))

        if (isGenericFallback) {
            val diagnostic = serverError ?: "Server did not return a response."
            emit(
                fallbackMetadata.copy(
                    text = "Server issue: $diagnostic. Check that Ollama is running on your PC and try again.",
                    moodTag = "Server Status",
                    links = initialLinks
                )
            )
            return@flow
        }

        val cleaned = sanitizeModelText(fallbackMetadata.text)
        val resolvedLinks = resolveShoppingLinks(userPrompt, cleaned, initialLinks)
        recordTurn(userPrompt, cleaned)
        val words = cleaned.split(" ")
        val sb = StringBuilder()
        for (i in words.indices) {
            if (i > 0) sb.append(" ")
            sb.append(words[i])
            emit(fallbackMetadata.copy(text = sb.toString(), links = resolvedLinks))
            delay(16)
        }
    }.flowOn(llmDispatcher)

    private suspend fun streamOpenAiCompatibleChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String,
        onToken: suspend (String) -> Unit
    ) {
        val cleanUrl = baseUrl.trimEnd('/')
        val endpoint = if (cleanUrl.endsWith("/chat/completions")) cleanUrl else "$cleanUrl/chat/completions"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemInstruction))
            for ((pastUser, pastAssistant) in recentTurns) {
                put(JSONObject().put("role", "user").put("content", pastUser))
                put(JSONObject().put("role", "assistant").put("content", pastAssistant))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("stream", true)
            put("temperature", 0.25)
            put("max_tokens", 320)
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
        if (conn.responseCode !in 200..299) {
            val errBody = runCatching {
                BufferedReader(InputStreamReader(conn.errorStream, Charsets.UTF_8)).use { it.readText() }
            }.getOrDefault("")
            conn.disconnect()
            throw IllegalStateException("HTTP ${conn.responseCode} for '$model' ${errBody.take(120)}")
        }

        BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line?.trim().orEmpty()
                if (!trimmed.startsWith("data:")) continue
                val dataStr = trimmed.removePrefix("data:").trim()
                if (dataStr == "[DONE]") break
                runCatching {
                    val chunkJson = JSONObject(dataStr)
                    val choices = chunkJson.optJSONArray("choices") ?: return@runCatching
                    if (choices.length() == 0) return@runCatching
                    val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return@runCatching
                    val token = delta.optString("content", "")
                    if (token.isNotEmpty()) {
                        onToken(token)
                    }
                }
            }
        }
        conn.disconnect()
    }

    private fun callGeminiGenerateContent(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String
    ): String? {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))))
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return null
        }

        val responseBody = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()

        val json = JSONObject(responseBody)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return null
        if (parts.length() == 0) return null
        return parts.getJSONObject(0).optString("text", "").takeIf { it.isNotBlank() }
    }

    fun resetConversation() {
        lastRootNote = "C"
        lastGearQuery = null
        recentTurns.clear()
    }

    private fun buildStoreLinks(query: String, brandLabel: String, brandUrl: String): List<TunaActionLink> {
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query.replace(" ", "+"))
        return listOf(
            TunaActionLink("Amazon India", "https://www.amazon.in/s?k=$encoded"),
            TunaActionLink("Flipkart", "https://www.flipkart.com/search?q=$encoded"),
            TunaActionLink(brandLabel, brandUrl)
        )
    }

    /**
     * Universal shopping link generator for ANY musical instrument or gear.
     */
    private fun resolveShoppingLinks(
        userPrompt: String,
        replyText: String,
        existingLinks: List<TunaActionLink>
    ): List<TunaActionLink> {
        val promptLower = userPrompt.lowercase(Locale.getDefault())

        val isNonShoppingMusicTask = containsAny(
            promptLower,
            "chord progression", "write a song", "lyrics", "chords for", "bpm", "delay time", "scale", "key of"
        ) && !containsAny(promptLower, "buy", "link", "amazon", "flipkart", "price", "recommend")
        if (isNonShoppingMusicTask) return existingLinks

        val buyingIntent = hasBuyingIntent(promptLower)
        val matchedBrandEntry = officialBrandSites.entries.firstOrNull { (brand, _) ->
            replyText.contains(brand, ignoreCase = true) || userPrompt.contains(brand, ignoreCase = true)
        }

        if (!buyingIntent && matchedBrandEntry == null) {
            return existingLinks
        }

        var extractedQuery: String? = null
        if (matchedBrandEntry != null) {
            val brandRegex = Regex(
                "\\b(${Regex.escape(matchedBrandEntry.key)}\\s+[A-Za-z0-9][A-Za-z0-9\\-]*(\\s+[A-Za-z0-9\\-]+)?)",
                RegexOption.IGNORE_CASE
            )
            extractedQuery = brandRegex.find(replyText)?.groupValues?.get(1)?.trim()
                ?: brandRegex.find(userPrompt)?.groupValues?.get(1)?.trim()
        }

        if (extractedQuery.isNullOrBlank()) {
            val cleanedPrompt = userPrompt
                .replace(
                    Regex(
                        "(?i)\\b(i|want|need|looking|please|can you|could you|recommend|suggest|give|me|a|an|the|best|good|top|budget|cheap|affordable|for|beginners|beginner|intermediate|advanced|pro|buy|buying|purchase|link|links|url|amazon|flipkart|official|website|site|store|shop|price|cost|in|india|that|this|it|to|on|of|from|where|get)\\b"
                    ),
                    " "
                )
                .replace(Regex("[^a-zA-Z0-9\\s\\-]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

            if (cleanedPrompt.length >= 2) {
                extractedQuery = cleanedPrompt
            }
        }

        val finalQuery = (extractedQuery ?: lastGearQuery)?.take(60)?.trim()
        if (finalQuery.isNullOrBlank()) return existingLinks

        lastGearQuery = finalQuery

        val encoded = runCatching { URLEncoder.encode(finalQuery, "UTF-8") }.getOrDefault(finalQuery.replace(" ", "+"))
        val officialLabel = matchedBrandEntry?.let { "${it.key} Official" } ?: "Bajaao India"
        val officialUrl = matchedBrandEntry?.value ?: "https://www.bajaao.com/search?q=$encoded"

        return buildStoreLinks(
            query = finalQuery,
            brandLabel = officialLabel,
            brandUrl = officialUrl
        )
    }

    private fun buildStructuredReply(prompt: String, userName: String): TunaAiReply {
        val lower = prompt.lowercase(Locale.getDefault())
        val musicianName = userName.trim().ifBlank { "Musician" }

        if (containsAny(lower, "stay") && containsAny(lower, "bieber", "laroi", "chord", "guitar", "song")) {
            return TunaAiReply(
                text = "You can play \"Stay\" on guitar with a capo on the first fret using the open chords G, Em, C, and D at roughly 170 BPM with a crisp eighth-note groove.",
                moodTag = "Song Chords",
                saveableRiffTitle = "Stay — Chords",
                saveableProgression = "G -> Em -> C -> D (Capo 1)",
                followUpSuggestions = listOf(
                    "Chords for Perfect by Ed Sheeran",
                    "Build a chord progression in G major",
                    "Write a verse & chorus with guitar chords"
                )
            )
        }

        if (containsAny(lower, "perfect") && containsAny(lower, "ed sheeran", "sheeran", "chord", "guitar", "song")) {
            return TunaAiReply(
                text = "You can play \"Perfect\" on guitar with a capo on the first fret using G, Em, C, and D in a gentle 6/8 feel around 63 BPM, walking into Em with a D/F# bass note.",
                moodTag = "Song Chords",
                saveableRiffTitle = "Perfect — Chords",
                saveableProgression = "G -> Em -> C -> D (Capo 1)",
                followUpSuggestions = listOf(
                    "Chords for Stay by Justin Bieber",
                    "Build a chord progression in G major",
                    "Write a verse & chorus with guitar chords"
                )
            )
        }

        if (containsAny(lower, "idk", "you tell", "you itself tell", "surprise me", "anything", "up to you", "bored")) {
            return TunaAiReply(
                text = "We can work on song chords, chord progressions, songwriting drafts, BPM delay timings, or instrument recommendations—let me know what you want to tackle.",
                moodTag = "Suggested Topics",
                followUpSuggestions = listOf(
                    "Write a song about late night drives with chords",
                    "Explore careers & internships in music",
                    "Build a chord progression in G major"
                )
            )
        }

        if (containsAny(
                lower,
                "drained", "tired", "exhausted", "sleepy", "burnout",
                "stress", "stressed", "headache", "fed up"
            ) && !containsAny(lower, "song", "chord", "keyboard", "guitar", "internship", "career")
        ) {
            return TunaAiReply(
                text = "Taking a short break can help rest your ears and eyes before you jump back in.",
                moodTag = "Session Break",
                followUpSuggestions = listOf(
                    "Build a chord progression in G major",
                    "Explore careers & internships in music",
                    "Write a calm song with chords"
                )
            )
        }

        if (isGreetingPrompt(lower)) {
            return TunaAiReply(
                text = "I'm ready to help—ask me any question or share a music topic you want to work on.",
                moodTag = "Tuna Studio AI",
                followUpSuggestions = listOf(
                    "Chords for Perfect by Ed Sheeran",
                    "Chords for Stay by Justin Bieber",
                    "Build a chord progression in G major"
                )
            )
        }

        if (containsAny(lower, "internship", "intern", "career", "careers", "job", "jobs", "industry", "music production", "sound engineer", "composer", "session musician")) {
            return TunaAiReply(
                text = "Music production and arrangement focus on building tracks and cues in a DAW like Ableton Live, Logic Pro, or FL Studio, while audio and live engineering cover recording, mixing, mastering, and sound reinforcement. For internships and entry roles, having three to five clean, well-mixed work samples makes a strong impression.",
                moodTag = "Music Careers",
                followUpSuggestions = listOf(
                    "Recommend an intermediate stage keyboard",
                    "Build a chord progression in G major",
                    "Write a song about chasing goals"
                )
            )
        }

        if (containsAny(lower, "write a song", "song about", "lyrics", "lyric", "chorus", "verse", "hook", "compose", "melody for")) {
            return buildSongWithChordsAndTune(prompt, lower, musicianName)
        }

        if (containsAny(lower, "chord", "progression", "scale", "notes in", "key of")) {
            val detectedRoot = extractRootNote(prompt) ?: lastRootNote
            lastRootNote = detectedRoot
            return buildDynamicMusicTheoryReply(lower, detectedRoot, musicianName)
        }

        if (containsAny(lower, "keyboard", "piano", "synth", "casio", "yamaha", "roland", "kawai", "keys")) {
            return TunaAiReply(
                text = "Strong intermediate keyboard and digital piano options include the Roland FP-30X for weighted hammer action, the Yamaha PSR-E383 or P-145 for reliable everyday tones, and the Casio PX-870 or CT-X3000 for versatile home practice and arrangement.",
                moodTag = "Keyboard Guide",
                links = buildStoreLinks(
                    query = "Roland FP-30X Yamaha PSR-E383 keyboard",
                    brandLabel = "Yamaha Official",
                    brandUrl = "https://in.yamaha.com/en/products/musical_instruments/keyboards/portable_keyboards/index.html"
                ),
                followUpSuggestions = listOf(
                    "Recommend an intermediate acoustic guitar",
                    "Build a chord progression in G major",
                    "Write a verse & chorus with guitar chords"
                )
            )
        }

        if (containsAny(lower, "guitar", "acoustic", "electric", "strat", "fender", "ibanez", "cort", "taylor", "martin")) {
            return TunaAiReply(
                text = "Solid intermediate guitar choices include the Yamaha FSX800C or Fender CD-60SCE for cutaway acoustic-electric versatility, the Taylor Academy 10e or 214ce for balanced projection, and the Ibanez AEG50 or Cort CR200 for slim playability and tone.",
                moodTag = "Guitar Guide",
                links = buildStoreLinks(
                    query = "Yamaha FSX800C Fender CD-60SCE guitar",
                    brandLabel = "Yamaha Official",
                    brandUrl = "https://in.yamaha.com/en/musical_instruments/guitars-basses-amps/products/acoustic-guitars/"
                ),
                followUpSuggestions = listOf(
                    "Recommend an intermediate stage keyboard",
                    "Build a chord progression in E major",
                    "Write a verse & chorus with guitar chords"
                )
            )
        }

        val mathResult = trySolveMathOrBpm(lower)
        if (mathResult != null) return mathResult

        if (containsAny(lower, "joke", "funny", "laugh")) {
            return TunaAiReply(
                text = "Why did the guitarist bring a ladder to the studio? To reach the high notes.",
                moodTag = "Studio Note",
                followUpSuggestions = listOf(
                    "Explore careers & internships in music",
                    "Write a verse & chorus with guitar chords",
                    "Recommend an intermediate stage keyboard"
                )
            )
        }

        return TunaAiReply(
            text = "Ask your question and I will give you a direct answer.",
            moodTag = "Tuna Studio AI",
            followUpSuggestions = listOf(
                "Chords for Perfect by Ed Sheeran",
                "Chords for Stay by Justin Bieber",
                "Build a chord progression in G major"
            )
        )
    }

    private fun isGreetingPrompt(lower: String): Boolean {
        val cleaned = lower.replace(Regex("[^a-z\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return false
        val greetingWords = setOf(
            "hi", "hii", "hiii", "hiiii", "hello", "hey", "heyy", "heyyy", "heyyyy",
            "bro", "yo", "sup", "whats up", "what s up", "how are you", "how r u"
        )
        val tokens = cleaned.split(" ")
        return cleaned in greetingWords ||
                (tokens.size <= 7 && containsAny(cleaned, "how are you", "how r u", "what s up", "whats up", "hello", "hey "))
    }

    private fun buildSongWithChordsAndTune(prompt: String, lower: String, musicianName: String): TunaAiReply {
        val root = extractRootNote(prompt) ?: lastRootNote
        lastRootNote = root
        val rootIdx = chromaticNotes.indexOf(root).coerceAtLeast(0)
        fun note(semi: Int) = chromaticNotes[(rootIdx + semi) % 12]

        val isSad = containsAny(lower, "sad", "heartbreak", "rain", "night", "alone", "miss", "emotional", "slow", "calm", "minor")
        val topicLabel = extractSongTopic(prompt)

        val chords = if (isSad) {
            "${note(9)}m -> ${note(5)} -> ${note(0)} -> ${note(7)}"
        } else {
            "${note(0)} -> ${note(7)} -> ${note(9)}m -> ${note(5)}"
        }

        val tempoAndTune = if (isSad) {
            "76 BPM in 4/4 with a fingerpicked arpeggio"
        } else {
            "108 BPM in 4/4 with a D - D U - U D U strum pattern"
        }

        val lyrics = if (isSad) {
            "Verse:\n" +
                    "Quiet hours settling in the room,\n" +
                    "Tracing thoughts of $topicLabel through the gloom,\n" +
                    "Every honest feeling still stays clear,\n" +
                    "Even when the weight feels heavy here.\n\n" +
                    "Chorus:\n" +
                    "Breathe in slow and let the tension fade,\n" +
                    "There is still a spark in what we made,\n" +
                    "Every measured step becomes a line we sing,\n" +
                    "Finding steady ground in everything."
        } else {
            "Verse:\n" +
                    "Open sky and a focused pace,\n" +
                    "Focusing on $topicLabel in this space,\n" +
                    "Shaping every story, clear and true,\n" +
                    "Building something lasting out of what we do.\n\n" +
                    "Chorus:\n" +
                    "Let the rhythm lift you off the ground,\n" +
                    "Every honest detail makes a sound,\n" +
                    "Carrying the melody until the day is done,\n" +
                    "Stepping forward into morning sun."
        }

        return TunaAiReply(
            text = "This draft uses the chord progression $chords at $tempoAndTune.\n\n$lyrics",
            moodTag = "Song + Chords",
            saveableRiffTitle = "Song: ${topicLabel.take(24)}",
            saveableProgression = chords,
            followUpSuggestions = listOf(
                "Create a minor-key version of this song",
                "Build another chord progression",
                "Explore careers & internships in music"
            )
        )
    }

    private fun extractSongTopic(prompt: String): String {
        val cleaned = prompt
            .replace(Regex("(?i)\\b(write a song|song about|lyrics|lyric|chorus|verse|hook|compose|melody for|with chords|and tune|ideas|please)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.length >= 2) cleaned else "everyday moments"
    }

    private fun extractRootNote(prompt: String): String? {
        val regex = Regex("\\b([A-G]#?b?)\\b", RegexOption.IGNORE_CASE)
        val match = regex.find(prompt) ?: return null
        val raw = match.groupValues[1].uppercase(Locale.getDefault())
        return when (raw) {
            "DB" -> "C#"
            "EB" -> "D#"
            "GB" -> "F#"
            "AB" -> "G#"
            "BB" -> "A#"
            else -> if (chromaticNotes.contains(raw)) raw else null
        }
    }

    private fun buildDynamicMusicTheoryReply(lower: String, root: String, musicianName: String): TunaAiReply {
        val rootIdx = chromaticNotes.indexOf(root).coerceAtLeast(0)
        fun noteAt(semitones: Int): String = chromaticNotes[(rootIdx + semitones) % 12]

        val isSad = containsAny(lower, "sad", "minor", "lofi", "lo-fi", "dark", "melancholic")
        return if (isSad) {
            val prog = "${noteAt(0)}m -> ${noteAt(8)} -> ${noteAt(3)} -> ${noteAt(10)}"
            val scaleNotes = listOf(0, 2, 3, 5, 7, 8, 10).joinToString(" - ") { noteAt(it) }
            TunaAiReply(
                text = "A natural minor progression in $root is $prog, built from the $root natural minor scale ($scaleNotes) at around 82 BPM in 4/4.",
                moodTag = "Minor Chords",
                followUpSuggestions = listOf("Try a major progression in $root", "Write a minor song with these chords", "Build a progression in A minor"),
                saveableRiffTitle = "$root Minor Groove",
                saveableProgression = prog
            )
        } else {
            val prog = "${noteAt(0)} -> ${noteAt(7)} -> ${noteAt(9)}m -> ${noteAt(5)}"
            val scaleNotes = listOf(0, 2, 4, 5, 7, 9, 11).joinToString(" - ") { noteAt(it) }
            TunaAiReply(
                text = "A major progression in $root is $prog, built from the $root major scale ($scaleNotes) at around 110 BPM in 4/4.",
                moodTag = "Major Chords",
                followUpSuggestions = listOf("Try a minor progression in $root", "Write a song in $root major", "Build a progression in D major"),
                saveableRiffTitle = "$root Major Progression",
                saveableProgression = prog
            )
        }
    }

    private fun trySolveMathOrBpm(lower: String): TunaAiReply? {
        if (lower.contains("bpm") && containsAny(lower, "delay", "ms", "millisecond", "time")) {
            val num = Regex("\\b(\\d{2,3})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            if (num != null && num > 0) {
                val quarterMs = (60000.0 / num).roundToInt()
                val eighthMs = quarterMs / 2
                val dottedEighthMs = (quarterMs * 0.75).roundToInt()
                return TunaAiReply(
                    text = "At $num BPM, a quarter note is $quarterMs ms, a dotted eighth note is $dottedEighthMs ms, and an eighth note is $eighthMs ms.",
                    moodTag = "BPM Timing",
                    followUpSuggestions = listOf("Build a chord progression in C major", "Write a song at $num BPM")
                )
            }
        }

        val exprMatch = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x])\\s*(-?\\d+(?:\\.\\d+)?)").find(lower)
        if (exprMatch != null) {
            val a = exprMatch.groupValues[1].toDoubleOrNull()
            val op = exprMatch.groupValues[2]
            val b = exprMatch.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val ans = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "x" -> a * b
                    "/" -> if (b != 0.0) a / b else null
                    else -> null
                }
                if (ans != null) {
                    val formatted = if (ans % 1.0 == 0.0) ans.toLong().toString() else String.format(Locale.getDefault(), "%.2f", ans)
                    return TunaAiReply(
                        text = "$a $op $b equals $formatted.",
                        moodTag = "Calculation",
                        followUpSuggestions = listOf("Delay time at 120 BPM", "Build a chord progression in G major")
                    )
                }
            }
        }
        return null
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }
}