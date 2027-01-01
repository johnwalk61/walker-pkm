package com.walkerware.walkerpkm.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Transcription/summary sidecars for call recordings, kept separate from
 * notes (calls are not mixed into the notes list). Keyed by the recording's
 * MediaStore uri; the audio itself stays in Walker Call Answer's folder.
 */
data class CallNote(
    var title: String = "",
    var transcript: String = "",
    var summary: String = "",
    var actionItems: List<String> = emptyList(),
    var transcriptSource: String = "",
    var summarySource: String = "",
    var hidden: Boolean = false,
    /** Caller label ("Incoming · John Walker") persisted at first match so
     *  clearing the call log later does not unlabel the recording. */
    var callerLabel: String = "",
)

object CallNoteStore {
    fun dir(context: Context): File = File(context.filesDir, "call-notes").apply { mkdirs() }

    private fun fileFor(context: Context, uriString: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(uriString.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(20)
        return File(dir(context), "$hash.json")
    }

    fun load(context: Context, uriString: String): CallNote? {
        val f = fileFor(context, uriString)
        if (!f.exists()) return null
        return runCatching {
            val o = JSONObject(f.readText())
            CallNote(
                title = o.optString("title"),
                transcript = o.optString("transcript"),
                summary = o.optString("summary"),
                actionItems = o.optJSONArray("actions")?.let { arr ->
                    List(arr.length()) { arr.optString(it) }
                } ?: emptyList(),
                transcriptSource = o.optString("transcriptSource"),
                summarySource = o.optString("summarySource"),
                hidden = o.optBoolean("hidden", false),
                callerLabel = o.optString("callerLabel"),
            )
        }.getOrNull()
    }

    fun save(context: Context, uriString: String, note: CallNote) {
        val o = JSONObject().apply {
            put("title", note.title)
            put("transcript", note.transcript)
            put("summary", note.summary)
            put("actions", JSONArray(note.actionItems))
            put("transcriptSource", note.transcriptSource)
            put("summarySource", note.summarySource)
            put("hidden", note.hidden)
            put("callerLabel", note.callerLabel)
        }
        runCatching { fileFor(context, uriString).writeText(o.toString()) }
    }

    fun delete(context: Context, uriString: String) {
        runCatching { fileFor(context, uriString).delete() }
    }

    fun isHidden(context: Context, uriString: String): Boolean =
        load(context, uriString)?.hidden == true
}
