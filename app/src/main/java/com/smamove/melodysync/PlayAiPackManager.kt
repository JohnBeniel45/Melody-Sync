package com.smamove.melodysync

import android.content.Context
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AiPackDownloadState(
    val packName: String,
    val status: Int,
    val progressPercent: Int,
    val isReady: Boolean,
    val isDownloading: Boolean,
    val errorMessage: String? = null
)

object PlayAiPackManager {

    private const val PREFS_NAME = "tuna_model_urls"

    fun packNameForTier(tier: TunaModelTier): String? = when (tier) {
        TunaModelTier.LOW -> null
        TunaModelTier.MEDIUM -> "tuna_ai_qwen25"
        TunaModelTier.HIGH -> "tuna_ai_gemma3"
    }

    fun registerDirectModelUrl(context: Context, tier: TunaModelTier, url: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("url_${tier.id}", url.trim())
            .apply()
    }

    fun getDirectModelUrl(context: Context, tier: TunaModelTier): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("url_${tier.id}", null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun getInstalledPackModelFile(context: Context, tier: TunaModelTier): File? {
        if (tier == TunaModelTier.LOW) return null

        // 1. Check local / filesDir / adb-pushed model directories first
        val localDirs = listOfNotNull(
            File(context.filesDir, "models"),
            context.filesDir,
            context.getExternalFilesDir(null),
            File("/data/local/tmp/llm"),
            File("/data/local/tmp")
        )
        for (dir in localDirs) {
            for (fileName in tier.fileNames) {
                val candidate = File(dir, fileName)
                if (candidate.exists() && candidate.isFile && candidate.length() > 10_000_000L) {
                    return candidate
                }
            }
        }

        // 2. Check Google Play Asset Delivery installed pack
        val packName = packNameForTier(tier) ?: return null
        return runCatching {
            val manager: AssetPackManager = AssetPackManagerFactory.getInstance(context.applicationContext)
            val location = manager.getPackLocation(packName) ?: return null
            val assetsPath = location.assetsPath() ?: return null
            val assetsDir = File(assetsPath)
            if (!assetsDir.exists() || !assetsDir.isDirectory) return null

            for (fileName in tier.fileNames) {
                val candidate = File(assetsDir, fileName)
                if (candidate.exists() && candidate.isFile && candidate.length() > 10_000_000L) {
                    return candidate
                }
            }
            assetsDir.listFiles()?.firstOrNull {
                it.isFile && (it.name.endsWith(".task") || it.name.endsWith(".bin")) && it.length() > 10_000_000L
            }
        }.getOrNull()
    }

    fun fetchPackWithProgress(context: Context, tier: TunaModelTier): Flow<AiPackDownloadState> = callbackFlow {
        val packName = packNameForTier(tier)
        if (packName == null) {
            trySend(
                AiPackDownloadState(
                    packName = "built_in",
                    status = AssetPackStatus.COMPLETED,
                    progressPercent = 100,
                    isReady = true,
                    isDownloading = false
                )
            )
            close()
            return@callbackFlow
        }

        val appContext = context.applicationContext
        if (getInstalledPackModelFile(appContext, tier) != null) {
            trySend(
                AiPackDownloadState(
                    packName = packName,
                    status = AssetPackStatus.COMPLETED,
                    progressPercent = 100,
                    isReady = true,
                    isDownloading = false
                )
            )
            close()
            return@callbackFlow
        }

        val manager = AssetPackManagerFactory.getInstance(appContext)

        fun mapState(state: AssetPackState): AiPackDownloadState {
            val total = state.totalBytesToDownload()
            val downloaded = state.bytesDownloaded()
            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
            val status = state.status()
            return AiPackDownloadState(
                packName = packName,
                status = status,
                progressPercent = if (status == AssetPackStatus.COMPLETED) 100 else pct,
                isReady = status == AssetPackStatus.COMPLETED,
                isDownloading = status == AssetPackStatus.PENDING ||
                        status == AssetPackStatus.DOWNLOADING ||
                        status == AssetPackStatus.TRANSFERRING,
                errorMessage = if (status == AssetPackStatus.FAILED || status == AssetPackStatus.CANCELED) {
                    "Pack download interrupted (code ${state.errorCode()})"
                } else null
            )
        }

        val listener = AssetPackStateUpdateListener { state ->
            if (state.name() == packName) {
                val mapped = mapState(state)
                trySend(mapped)
                if (mapped.isReady || mapped.errorMessage != null) {
                    close()
                }
            }
        }

        manager.registerListener(listener)

        try {
            manager.fetch(listOf(packName))
                .addOnFailureListener { e ->
                    trySend(
                        AiPackDownloadState(
                            packName = packName,
                            status = AssetPackStatus.FAILED,
                            progressPercent = 0,
                            isReady = false,
                            isDownloading = false,
                            errorMessage = e.message ?: "Play Asset Delivery unavailable in local debug APK"
                        )
                    )
                    close()
                }
        } catch (t: Throwable) {
            trySend(
                AiPackDownloadState(
                    packName = packName,
                    status = AssetPackStatus.FAILED,
                    progressPercent = 0,
                    isReady = false,
                    isDownloading = false,
                    errorMessage = t.message ?: "Unable to request AI pack"
                )
            )
            close()
        }

        awaitClose {
            runCatching { manager.unregisterListener(listener) }
        }
    }

    fun downloadDirectModel(context: Context, tier: TunaModelTier): Flow<AiPackDownloadState> = flow {
        val packId = packNameForTier(tier) ?: "model_${tier.id}"
        val targetFileName = tier.fileNames.firstOrNull() ?: "${tier.id}_model.task"
        val modelsDir = File(context.applicationContext.filesDir, "models").apply { mkdirs() }
        val finalFile = File(modelsDir, targetFileName)
        val tempFile = File(modelsDir, "$targetFileName.part")

        if (finalFile.exists() && finalFile.length() > 10_000_000L) {
            emit(
                AiPackDownloadState(
                    packName = packId,
                    status = AssetPackStatus.COMPLETED,
                    progressPercent = 100,
                    isReady = true,
                    isDownloading = false
                )
            )
            return@flow
        }

        val urlString = getDirectModelUrl(context, tier)
        if (urlString.isNullOrBlank()) {
            emit(
                AiPackDownloadState(
                    packName = packId,
                    status = AssetPackStatus.FAILED,
                    progressPercent = 0,
                    isReady = false,
                    isDownloading = false,
                    errorMessage = "No direct model download URL configured for ${tier.title}"
                )
            )
            return@flow
        }

        emit(
            AiPackDownloadState(
                packName = packId,
                status = AssetPackStatus.DOWNLOADING,
                progressPercent = 0,
                isReady = false,
                isDownloading = true
            )
        )

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode} downloading ${tier.title}")
            }

            val totalBytes = conn.contentLengthLong
            var downloadedBytes = 0L
            var lastPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                emit(
                                    AiPackDownloadState(
                                        packName = packId,
                                        status = AssetPackStatus.DOWNLOADING,
                                        progressPercent = pct,
                                        isReady = false,
                                        isDownloading = true
                                    )
                                )
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (tempFile.length() <= 10_000_000L) {
                tempFile.delete()
                throw IllegalStateException("Downloaded file is too small or incomplete")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            emit(
                AiPackDownloadState(
                    packName = packId,
                    status = AssetPackStatus.COMPLETED,
                    progressPercent = 100,
                    isReady = true,
                    isDownloading = false
                )
            )
        } catch (t: Throwable) {
            runCatching { if (tempFile.exists()) tempFile.delete() }
            emit(
                AiPackDownloadState(
                    packName = packId,
                    status = AssetPackStatus.FAILED,
                    progressPercent = 0,
                    isReady = false,
                    isDownloading = false,
                    errorMessage = t.message ?: "Model download failed"
                )
            )
        } finally {
            conn?.disconnect()
        }
    }.flowOn(Dispatchers.IO)
}