package com.walkerware.walkerpkm.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class VoiceNote(
    val id: String,
    val createdAt: Long,
    var title: String,
    val audioName: String,
    var durationMs: Long = 0L,
    var transcript: String = "",
    var summary: String = "",
    var actionItems: List<String> = emptyList(),
    var transcriptSource: String = "",
    var summarySource: String = "",
) {
    fun audioFile(dir: File): File = File(dir, audioName)
    fun hasTranscript(): Boolean = transcript.isNotBlank()
    fun hasSummary(): Boolean = summary.isNotBlank()
}

object NoteStore {
    fun dir(context: Context): File = File(context.filesDir, "notes").apply { mkdirs() }

    fun loadAll(context: Context): List<VoiceNote> {
        val d = dir(context)
        val files = d.listFiles { f -> f.name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()
        }.filter { File(d, it.audioName).exists() }
            .sortedByDescending { it.createdAt }
    }

    fun save(context: Context, note: VoiceNote) {
        val d = dir(context)
        val f = File(d, "${note.id}.json")
        f.writeText(toJson(note).toString())
    }

    fun delete(context: Context, note: VoiceNote) {
        val d = dir(context)
        runCatching { File(d, note.audioName).delete() }
        runCatching { File(d, "${note.id}.json").delete() }
    }

    fun newNote(context: Context, durationMs: Long, transcript: String): VoiceNote {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val firstLine = transcript.trim().lineSequence().firstOrNull()?.trim().orEmpty()
        val title = if (firstLine.isBlank()) {
            java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(now))
        } else if (firstLine.length > 48) {
            firstLine.take(48).trimEnd() + "…"
        } else {
            firstLine
        }
        return VoiceNote(
            id = id,
            createdAt = now,
            title = title,
            audioName = "$id.m4a",
            durationMs = durationMs,
            transcript = transcript.trim(),
            transcriptSource = if (transcript.isNotBlank()) "live" else "",
        )
    }

    private fun toJson(note: VoiceNote): JSONObject = JSONObject().apply {
        put("id", note.id)
        put("createdAt", note.createdAt)
        put("title", note.title)
        put("audioName", note.audioName)
        put("durationMs", note.durationMs)
        put("transcript", note.transcript)
        put("summary", note.summary)
        put("actionItems", JSONArray(note.actionItems))
        put("transcriptSource", note.transcriptSource)
        put("summarySource", note.summarySource)
    }

    private fun fromJson(o: JSONObject): VoiceNote {
        val items = o.optJSONArray("actionItems")
        val actions = if (items == null) emptyList() else List(items.length()) { items.optString(it) }
        return VoiceNote(
            id = o.getString("id"),
            createdAt = o.optLong("createdAt"),
            title = o.optString("title"),
            audioName = o.getString("audioName"),
            durationMs = o.optLong("durationMs"),
            transcript = o.optString("transcript"),
            summary = o.optString("summary"),
            actionItems = actions,
            transcriptSource = o.optString("transcriptSource"),
            summarySource = o.optString("summarySource"),
        )
    }
}
