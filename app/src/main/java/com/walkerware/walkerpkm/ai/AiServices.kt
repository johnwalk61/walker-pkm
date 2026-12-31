package com.walkerware.walkerpkm.ai

import android.content.Context
import android.util.Base64
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

enum class SummarizeMode { AUTO, NANO, CLOUD, SIMPLE }

data class SummaryResult(val summary: String, val actionItems: List<String>, val source: String)

enum class NanoStatus { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

/** On-device Gemini Nano via ML Kit GenAI Summarization (AICore, Pixel-class devices). */
object NanoSummarizer {

    private fun client(context: Context) = Summarization.getClient(
        SummarizerOptions.builder(context.applicationContext)
            .setInputType(SummarizerOptions.InputType.CONVERSATION)
            .setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
            .setLanguage(SummarizerOptions.Language.ENGLISH)
            .build()
    )

    suspend fun status(context: Context): NanoStatus = withContext(Dispatchers.IO) {
        val summarizer = client(context)
        try {
            when (summarizer.checkFeatureStatus().get()) {
                FeatureStatus.AVAILABLE -> NanoStatus.AVAILABLE
                FeatureStatus.DOWNLOADABLE -> NanoStatus.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> NanoStatus.DOWNLOADING
                else -> NanoStatus.UNAVAILABLE
            }
        } catch (_: Exception) {
            NanoStatus.UNAVAILABLE
        } finally {
            runCatching { summarizer.close() }
        }
    }

    suspend fun summarize(context: Context, text: String): String? = withContext(Dispatchers.IO) {
        val trimmed = text.trim().take(12000)
        if (trimmed.isBlank()) return@withContext null
        val summarizer = client(context)
        try {
            when (summarizer.checkFeatureStatus().get()) {
                FeatureStatus.AVAILABLE -> Unit
                FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> {
                    val callback = object : DownloadCallback {
                        override fun onDownloadStarted(bytesToDownload: Long) {}
                        override fun onDownloadFailed(e: com.google.mlkit.genai.common.GenAiException) {}
                        override fun onDownloadProgress(totalBytesDownloaded: Long) {}
                        override fun onDownloadCompleted() {}
                    }
                    runCatching { summarizer.downloadFeature(callback).get(10, TimeUnit.MINUTES) }
                }
                else -> return@withContext null
            }
            summarizer.runInference(SummarizationRequest.builder(trimmed).build()).get()?.summary
        } catch (_: Exception) {
            null
        } finally {
            runCatching { summarizer.close() }
        }
    }
}

/** Gemini cloud via REST (no SDK dependency): transcription from audio + text summarization. */
object GeminiAi {

    data class Transcription(
        val title: String,
        val transcript: String,
        val summary: String,
        val actionItems: List<String>,
    )

    // gemini-2.5-flash was deprecated 2026-12-01 (new projects get a 404
    // naming it); its replacement is gemini-3.5-flash-lite. The model is
    // user-editable in Settings (prepopulated with this default) so the
    // next deprecation is a settings change, not an app update.
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    private fun post(apiKey: String, model: String, body: JSONObject): JSONObject {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            .openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.use { it.readBytes().decodeToString() } ?: ""
        check(code in 200..299) { "Gemini HTTP $code: ${text.take(200)}" }
        return JSONObject(text)
    }

    private fun generate(apiKey: String, model: String, parts: JSONArray): JSONObject {
        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
            })
        }
        val response = post(apiKey, model, body)
        val text = response.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
            ?.optString("text").orEmpty()
        val cleaned = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        return JSONObject(cleaned)
    }

    suspend fun transcribe(apiKey: String, model: String = DEFAULT_MODEL, audio: File): Transcription = withContext(Dispatchers.IO) {
        val prompt = """
            Transcribe this voice note verbatim. Respond with ONLY a JSON object:
            {"title":"short descriptive title","transcript":"full verbatim transcript","summary":"2-3 sentence summary","action_items":["each concrete action item, or empty array"]}
        """.trimIndent()
        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", when (audio.extension.lowercase()) {
                        "ogg" -> "audio/ogg"
                        "opus" -> "audio/ogg"
                        "wav" -> "audio/wav"
                        "mp3" -> "audio/mpeg"
                        else -> "audio/mp4"
                    })
                        put("data", Base64.encodeToString(audio.readBytes(), Base64.NO_WRAP))
                    }
                )
            )
        val json = generate(apiKey, model, parts)
        val items = json.optJSONArray("action_items")
        Transcription(
            title = json.optString("title"),
            transcript = json.optString("transcript"),
            summary = json.optString("summary"),
            actionItems = if (items == null) emptyList() else List(items.length()) { items.optString(it) },
        )
    }

    suspend fun summarize(apiKey: String, model: String = DEFAULT_MODEL, text: String): Pair<String, List<String>> = withContext(Dispatchers.IO) {
        val prompt = """
            Summarize this voice note transcript. Respond with ONLY a JSON object:
            {"summary":"concise summary as short paragraphs or bullets","action_items":["each concrete action item, or empty array"]}
            Transcript:
            $text
        """.trimIndent()
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        val json = generate(apiKey, model, parts)
        val items = json.optJSONArray("action_items")
        json.optString("summary") to if (items == null) emptyList() else List(items.length()) { items.optString(it) }
    }

    /**
     * Queries the live models list and picks the newest text-capable model
     * in the flash-lite tier (falling back to base flash only if no lite
     * model is listed) — lite is the line that reliably stays available.
     */
    suspend fun detectLatestFlashModel(apiKey: String): String? = withContext(Dispatchers.IO) {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey&pageSize=200")
            .openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.use { it.readBytes().decodeToString() } ?: ""
        check(code in 200..299) { "Gemini HTTP $code: ${text.take(200)}" }
        pickLatestFlashModel(JSONObject(text))
    }

    fun pickLatestFlashModel(listJson: JSONObject): String? {
        val arr = listJson.optJSONArray("models") ?: return null
        val candidates = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val name = m.optString("name").removePrefix("models/")
            if (name.isBlank()) continue
            val methods = m.optJSONArray("supportedGenerationMethods")
            val supportsGen = methods != null &&
                (0 until methods.length()).any { methods.optString(it) == "generateContent" }
            if (!supportsGen) continue
            if (!name.contains("flash")) continue
            if (name.contains("image") || name.contains("tts") || name.contains("audio") ||
                name.contains("embedding") || name.contains("computer-use") || name.contains("robotics")
            ) continue
            candidates += name
        }
        // Prefer the flash-lite tier over base flash (lite is the line that
        // reliably stays free/available; base flash got deprecated), then
        // the highest version within the tier.
        return candidates.maxWithOrNull { a, b ->
            val liteA = if (a.contains("flash-lite")) 1 else 0
            val liteB = if (b.contains("flash-lite")) 1 else 0
            var cmp = liteA.compareTo(liteB)
            if (cmp == 0) {
                val va = versionKey(a)
                val vb = versionKey(b)
                for (i in 0 until maxOf(va.size, vb.size)) {
                    cmp = (if (i < va.size) va[i] else 0).compareTo(if (i < vb.size) vb[i] else 0)
                    if (cmp != 0) break
                }
            }
            cmp
        }
    }

    private fun versionKey(name: String): List<Int> =
        name.removePrefix("gemini-").split('-').firstOrNull()?.split('.')?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()
}

object SummaryEngine {

    suspend fun summarize(
        context: Context,
        text: String,
        mode: SummarizeMode,
        apiKey: String,
        model: String = GeminiAi.DEFAULT_MODEL,
    ): SummaryResult? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        return when (mode) {
            SummarizeMode.NANO -> NanoSummarizer.summarize(context, trimmed)
                ?.let { SummaryResult(it, emptyList(), "nano") }
            SummarizeMode.CLOUD -> if (apiKey.isBlank()) null else runCatching {
                val (summary, items) = GeminiAi.summarize(apiKey, model, trimmed)
                SummaryResult(summary, items, "cloud")
            }.getOrNull()
            SummarizeMode.SIMPLE -> simpleSummary(trimmed)?.let { SummaryResult(it, emptyList(), "simple") }
            SummarizeMode.AUTO -> {
                NanoSummarizer.summarize(context, trimmed)?.let { nano ->
                    return SummaryResult(nano, emptyList(), "nano")
                }
                if (apiKey.isNotBlank()) {
                    val cloud = runCatching {
                        val (summary, items) = GeminiAi.summarize(apiKey, model, trimmed)
                        SummaryResult(summary, items, "cloud")
                    }.getOrNull()
                    if (cloud != null) return cloud
                }
                simpleSummary(trimmed)?.let { SummaryResult(it, emptyList(), "simple") }
            }
        }
    }

    /** Offline extractive fallback: first sentences plus action-word sentences. */
    fun simpleSummary(text: String): String? {
        val sentences = text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.length > 2 }
        if (sentences.isEmpty()) return null
        val actionWords = listOf(
            "need", "must", "should", "call", "email", "send", "fix", "check", "remember", "todo", "to do"
        )
        val picked = sentences.take(2).toMutableList()
        sentences.drop(2).filter { s -> actionWords.any { it in s.lowercase() } }.take(3)
            .forEach { if (it !in picked) picked.add(it) }
        return picked.joinToString(" ")
    }
}
