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
    var archived: Boolean = false,
    var audioDeleted: Boolean = false,
    /** 0 = not trashed; otherwise the trash timestamp (purged after 3 days). */
    var deletedAt: Long = 0L,
    /** MediaStore uri this note was imported from, or "" for native recordings. */
    var sourceUri: String = "",
) {
    fun audioFile(dir: File): File = File(dir, audioName)
    fun hasAudioFile(dir: File): Boolean = !audioDeleted && audioFile(dir).exists()
    fun hasTranscript(): Boolean = transcript.isNotBlank()
    fun hasSummary(): Boolean = summary.isNotBlank()
}

object NoteStore {
    fun dir(context: Context): File = File(context.filesDir, "notes").apply { mkdirs() }

    /** How long trashed notes survive before permanent purge. */
    const val TRASH_RETENTION_MS = 3L * 24 * 60 * 60_000L

    fun loadAll(context: Context): List<VoiceNote> {
        val d = dir(context)
        val files = d.listFiles { f -> f.name.endsWith(".json") } ?: return emptyList()
        // Notes are kept even if their audio was deleted (text-only notes).
        val parsed = files.mapNotNull { f ->
            runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()
        }
        // Purge trash older than the retention window (files + metadata).
        val now = System.currentTimeMillis()
        val expired = parsed.filter { it.deletedAt > 0L && now - it.deletedAt > TRASH_RETENTION_MS }
        expired.forEach { n ->
            runCatching { File(d, n.audioName).delete() }
            runCatching { File(d, "${n.id}.json").delete() }
        }
        return parsed.filter { it !in expired }.sortedByDescending { it.createdAt }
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

    /** Soft-delete to trash (keeps audio + metadata for restore). Caller saves. */
    fun trash(context: Context, note: VoiceNote) {
        note.deletedAt = System.currentTimeMillis()
    }

    /** Undo trash. Caller saves. */
    fun restore(note: VoiceNote) {
        note.deletedAt = 0L
    }

    /** Deletes just the audio file; the note (transcript/summary) is kept. Caller saves. */
    fun deleteAudioFile(context: Context, note: VoiceNote) {
        runCatching { File(dir(context), note.audioName).delete() }
        note.audioDeleted = true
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

    /** Builds a note for an imported recording file (already copied into the notes dir). */
    fun importedNote(
        sourceUri: String,
        audioName: String,
        durationMs: Long,
        title: String,
    ): VoiceNote = VoiceNote(
        id = UUID.randomUUID().toString(),
        createdAt = System.currentTimeMillis(),
        title = title,
        audioName = audioName,
        durationMs = durationMs,
        sourceUri = sourceUri,
    )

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
        put("archived", note.archived)
        put("audioDeleted", note.audioDeleted)
        put("sourceUri", note.sourceUri)
        put("deletedAt", note.deletedAt)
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
            archived = o.optBoolean("archived", false),
            audioDeleted = o.optBoolean("audioDeleted", false),
            sourceUri = o.optString("sourceUri"),
            deletedAt = o.optLong("deletedAt", 0L),
        )
    }
}
