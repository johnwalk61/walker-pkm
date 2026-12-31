package com.walkerware.walkerpkm.data

import android.content.Context
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Export engine: renders voice notes as Joplin JEX (tar of per-item
 * markdown + resources/) and as a plain Markdown ZIP (human-readable,
 * with audio attachments). Joplin imports .jex natively
 * (File → Import → JEX) and Markdown directories/zips.
 */
object Exporter {

    private val isoFmt: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT

    private fun iso(millis: Long): String = isoFmt.format(Instant.ofEpochMilli(millis))

    private fun hexId(seed: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun slug(title: String): String =
        title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(48).ifBlank { "note" }

    private fun datePrefix(millis: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(millis))

    fun noteMarkdownBody(note: VoiceNote, audioLink: String?): String = buildString {
        if (note.summary.isNotBlank()) {
            appendLine("## Summary")
            appendLine()
            appendLine(note.summary)
            appendLine()
        }
        if (note.actionItems.isNotEmpty()) {
            appendLine("## Action items")
            appendLine()
            note.actionItems.forEach { appendLine("- [ ] $it") }
            appendLine()
        }
        if (note.transcript.isNotBlank()) {
            appendLine("## Transcript")
            appendLine()
            appendLine(note.transcript)
            appendLine()
        }
        if (audioLink != null) {
            appendLine("## Audio")
            appendLine()
            appendLine(audioLink)
            appendLine()
        }
    }.trimEnd() + "\n"

    /** Joplin JEX: uncompressed tar. Notebook + per-note .md items + resources/. */
    fun exportJex(context: Context, notes: List<VoiceNote>): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val out = File(dir, "walker-pkm-export.jex")
        val notebookId = hexId("Walker PKM")
        val entries = mutableListOf<Pair<String, ByteArray>>()
        entries += "$notebookId.md" to (
            "Walker PKM\n\nid: $notebookId\nparent_id: \ntype_: 2\n"
        ).toByteArray()
        val audioDir = NoteStore.dir(context)
        for (note in notes) {
            val noteId = hexId(note.id)
            val resourceId = hexId(note.id + "-audio")
            val audioFile = note.audioFile(audioDir)
            val embed = if (audioFile.exists()) "![${audioFile.name}](:/$resourceId)" else null
            val body = noteMarkdownBody(note, embed)
            val props = listOf(
                "id" to noteId,
                "parent_id" to notebookId,
                "created_time" to iso(note.createdAt),
                "updated_time" to iso(note.createdAt),
                "is_conflict" to "0",
                "latitude" to "0.00000000",
                "longitude" to "0.00000000",
                "altitude" to "0.0000",
                "author" to "",
                "source_url" to "",
                "is_todo" to "0",
                "todo_due" to "0",
                "todo_completed" to "0",
                "source" to "walker-pkm",
                "source_application" to context.packageName,
                "application_data" to "",
                "order" to "0",
                "user_created_time" to iso(note.createdAt),
                "user_updated_time" to iso(note.createdAt),
                "encryption_cipher_text" to "",
                "encryption_applied" to "0",
                "markup_language" to "1",
                "is_shared" to "0",
                "share_id" to "",
                "conflict_original_id" to "",
                "type_" to "1",
            ).joinToString("\n") { (k, v) -> "$k: $v" }
            val md = "${note.title}\n\n$body\n$props\n"
            entries += "$noteId.md" to md.toByteArray()
            if (audioFile.exists()) {
                val resProps = listOf(
                    "id" to resourceId,
                    "mime" to "audio/mp4",
                    "filename" to audioFile.name,
                    "file_extension" to "m4a",
                    "type_" to "4",
                ).joinToString("\n") { (k, v) -> "$k: $v" }
                entries += "$resourceId.md" to resProps.toByteArray()
                entries += "resources/$resourceId.m4a" to audioFile.readBytes()
            }
        }
        out.outputStream().use { writeTar(it, entries) }
        return out
    }

    /** Markdown ZIP: one .md per note + attachments/ audio files. */
    fun exportMarkdownZip(context: Context, notes: List<VoiceNote>): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val out = File(dir, "walker-pkm-export.zip")
        val audioDir = NoteStore.dir(context)
        ZipOutputStream(out.outputStream()).use { zip ->
            for (note in notes) {
                val audioFile = note.audioFile(audioDir)
                val link = if (audioFile.exists()) "[${audioFile.name}](attachments/${audioFile.name})" else null
                val meta = buildString {
                    appendLine("# ${note.title}")
                    appendLine()
                    appendLine("**Date:** ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(note.createdAt))}")
                    appendLine()
                    append(noteMarkdownBody(note, link))
                }
                val name = "${datePrefix(note.createdAt)}_${slug(note.title)}.md"
                zip.putNextEntry(ZipEntry(name))
                zip.write(meta.toByteArray())
                zip.closeEntry()
                if (audioFile.exists()) {
                    zip.putNextEntry(ZipEntry("attachments/${audioFile.name}"))
                    zip.write(audioFile.readBytes())
                    zip.closeEntry()
                }
            }
        }
        return out
    }

    /** Minimal ustar writer (short names only — our entries are all short). */
    private fun writeTar(out: OutputStream, entries: List<Pair<String, ByteArray>>) {
        val header = ByteArray(512)
        fun put(off: Int, s: String) {
            s.toByteArray(Charsets.US_ASCII).copyInto(header, off)
        }
        fun putNum(off: Int, len: Int, value: Long) {
            put(off, value.toString(8).padStart(len - 1, '0') + "\u0000")
        }
        fun reset() = header.fill(0)
        for ((name, data) in entries) {
            reset()
            put(0, name.take(100))
            putNum(100, 8, 420L) // 0644 octal
            putNum(108, 8, 0L)
            putNum(116, 8, 0L)
            putNum(124, 12, data.size.toLong())
            putNum(136, 12, System.currentTimeMillis() / 1000)
            for (i in 148..155) header[i] = ' '.code.toByte()
            header[156] = '0'.code.toByte()
            put(257, "ustar")
            header[262] = 0
            put(263, "00")
            val sum = header.sumOf { it.toInt() and 0xFF }
            put(148, sum.toString(8).padStart(6, '0') + "\u0000 ")
            out.write(header)
            out.write(data)
            val pad = (512 - data.size % 512) % 512
            if (pad > 0) out.write(ByteArray(pad))
        }
        out.write(ByteArray(1024))
    }
}
