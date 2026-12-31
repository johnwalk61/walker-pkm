package com.walkerware.walkerpkm.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

enum class NoteFilter { ALL, LAST_7_DAYS, TRANSCRIBED, SUMMARIZED, ARCHIVED, TRASHED }

enum class NoteSort { NEWEST, OLDEST, TITLE }

data class SearchHit(val note: VoiceNote, val score: Int, val snippet: String)

/**
 * Tiny ranked full-text search over notes: multi-term AND matching across
 * title/summary/action items/transcript, weighted scoring, and a context
 * snippet around the first match. Pure functions over the in-memory list —
 * plenty fast at personal-library scale.
 */
object NoteSearch {

    private fun occurrences(haystack: String, term: String): Int {
        if (term.isEmpty()) return 0
        var count = 0
        var from = 0
        while (true) {
            val idx = haystack.indexOf(term, from)
            if (idx < 0) break
            count++
            from = idx + term.length
        }
        return count
    }

    private fun passesFilter(note: VoiceNote, filter: NoteFilter, now: Long): Boolean {
        // Trashed notes hide everywhere except Trash; archived hide from
        // normal filters and show only under Archived.
        if (filter == NoteFilter.TRASHED) return note.deletedAt > 0L
        if (note.deletedAt > 0L) return false
        if (filter == NoteFilter.ARCHIVED) return note.archived
        if (note.archived) return false
        return when (filter) {
            NoteFilter.ALL -> true
            NoteFilter.LAST_7_DAYS -> note.createdAt >= now - 7 * 24 * 60 * 60_000L
            NoteFilter.TRANSCRIBED -> note.hasTranscript()
            NoteFilter.SUMMARIZED -> note.hasSummary()
            NoteFilter.ARCHIVED, NoteFilter.TRASHED -> false // handled above
        }
    }

    fun search(notes: List<VoiceNote>, query: String, filter: NoteFilter, now: Long): List<SearchHit> {
        val terms = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val hits = mutableListOf<SearchHit>()
        for (note in notes) {
            if (!passesFilter(note, filter, now)) continue
            if (terms.isEmpty()) {
                hits += SearchHit(note, 0, note.summary.ifBlank { note.transcript })
                continue
            }
            val title = note.title.lowercase()
            val summary = note.summary.lowercase()
            val actions = note.actionItems.joinToString(" ").lowercase()
            val transcript = note.transcript.lowercase()
            val combined = "$title $summary $actions $transcript"
            if (!terms.all { it in combined }) continue
            var score = 0
            for (term in terms) {
                score += minOf(occurrences(title, term), 3) * 5
                score += minOf(occurrences(summary, term), 3) * 3
                score += minOf(occurrences(actions, term), 3) * 2
                score += minOf(occurrences(transcript, term), 5)
            }
            hits += SearchHit(note, score, snippet(note, terms))
        }
        return hits.sortedWith(
            compareByDescending<SearchHit> { it.score }.thenByDescending { it.note.createdAt }
        )
    }

    fun sorted(notes: List<VoiceNote>, sort: NoteSort): List<VoiceNote> = when (sort) {
        NoteSort.NEWEST -> notes.sortedByDescending { it.createdAt }
        NoteSort.OLDEST -> notes.sortedBy { it.createdAt }
        NoteSort.TITLE -> notes.sortedBy { it.title.lowercase() }
    }

    fun snippet(note: VoiceNote, terms: List<String>): String {
        val source = listOf(note.summary, note.transcript, note.title)
            .firstOrNull { field -> terms.any { it in field.lowercase() } }
            ?: note.summary.ifBlank { note.transcript }
        if (source.isBlank()) return ""
        val lower = source.lowercase()
        val firstIdx = terms.mapNotNull { term ->
            lower.indexOf(term).takeIf { it >= 0 }
        }.minOrNull() ?: 0
        val start = (firstIdx - 50).coerceAtLeast(0)
        val end = (firstIdx + 130).coerceAtMost(source.length)
        val window = source.substring(start, end)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < source.length) "…" else ""
        return prefix + window + suffix
    }

    fun highlight(text: String, terms: List<String>, color: Color): AnnotatedString {
        if (terms.isEmpty()) return AnnotatedString(text)
        return buildAnnotatedString {
            append(text)
            val lower = text.lowercase()
            for (term in terms) {
                var from = 0
                while (true) {
                    val idx = lower.indexOf(term, from)
                    if (idx < 0) break
                    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                        append("") // span anchor; styled range added below via addStyle
                    }
                    addStyle(
                        SpanStyle(color = color, fontWeight = FontWeight.Bold),
                        idx, idx + term.length,
                    )
                    from = idx + term.length
                }
            }
        }
    }

    fun termsOf(query: String): List<String> =
        query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
}
