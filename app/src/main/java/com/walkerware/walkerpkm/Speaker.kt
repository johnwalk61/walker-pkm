package com.walkerware.walkerpkm

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Reads text aloud with the system TTS engine. Long text is chunked at
 * sentence boundaries (engines cap a single utterance), queued in order;
 * [onFinished] fires when the last chunk completes, errors, or is stopped.
 */
class Speaker(context: Context, private val onFinished: () -> Unit) {

    private var ready = false
    private var pending: String? = null
    private var finishedCalled = false

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            ready = true
            pending?.let { speakNow(it) }
            pending = null
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = finishOnce()
            @Deprecated("deprecated in Java")
            override fun onError(utteranceId: String?) = finishOnce()
            override fun onError(utteranceId: String?, errorCode: Int) = finishOnce()
        })
    }

    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        tts.language = Locale.getDefault()
        finishedCalled = false
        val chunks = chunk(text)
        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(chunk, mode, Bundle(), "pkm-$index-${chunks.lastIndex}")
        }
        if (chunks.isEmpty()) finishOnce()
    }

    fun stop() {
        tts.stop()
        finishOnce()
    }

    fun shutdown() {
        runCatching { tts.stop(); tts.shutdown() }
    }

    private fun finishOnce() {
        if (finishedCalled) return
        finishedCalled = true
        onFinished()
    }

    private fun chunk(text: String): List<String> {
        val out = mutableListOf<String>()
        var current = StringBuilder()
        for (sentence in text.split(Regex("(?<=[.!?])\\s+"))) {
            val piece = sentence.trim()
            if (piece.isEmpty()) continue
            if (current.length + piece.length + 1 > 480 && current.isNotBlank()) {
                out += current.toString()
                current = StringBuilder()
            }
            if (current.isNotBlank()) current.append(' ')
            current.append(piece)
        }
        if (current.isNotBlank()) out += current.toString()
        // Any single sentence still too long for one utterance: hard-split.
        return out.flatMap { piece ->
            if (piece.length <= 900) listOf(piece)
            else piece.chunked(900)
        }
    }
}
