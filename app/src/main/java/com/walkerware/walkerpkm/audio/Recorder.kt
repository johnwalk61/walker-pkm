package com.walkerware.walkerpkm.audio

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.Locale

data class RecordingState(
    val recording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0f,
    val liveText: String = "",
    val dictationAvailable: Boolean = false,
)

/**
 * Voice-note recorder: MediaRecorder to an .m4a file plus live
 * on-device dictation via SpeechRecognizer (on-device engine when the
 * device offers one) running in parallel. Dictation restarts itself
 * on errors/end-of-speech until recording stops.
 */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var recognizer: SpeechRecognizer? = null
    private var outputFile: File? = null
    private var startedAt = 0L
    private var committed = StringBuilder()
    private var partial = ""
    private var wantsDictation = false

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state

    val dictationAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(output: File) {
        stopInternal()
        outputFile = output
        startedAt = SystemClock.elapsedRealtime()
        committed = StringBuilder()
        partial = ""
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(44_100)
            setOutputFile(output.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        _state.value = RecordingState(recording = true, dictationAvailable = dictationAvailable)
        startDictation()
    }

    /** Stops and returns the recorded duration in ms (0 on failure). */
    fun stop(): Long {
        wantsDictation = false
        recognizer?.stopListening()
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        val duration = SystemClock.elapsedRealtime() - startedAt
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        recorder?.release()
        recorder = null
        _state.value = RecordingState()
        return duration
    }

    fun amplitude(): Float = runCatching { recorder?.maxAmplitude?.toFloat() ?: 0f }.getOrDefault(0f)

    fun liveTranscript(): String = (committed.toString() + " " + partial).trim()

    private fun startDictation() {
        if (!dictationAvailable) return
        wantsDictation = true
        val sr = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (wantsDictation) restart(sr)
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    if (committed.isNotEmpty()) committed.append(" ")
                    committed.append(text)
                }
                partial = ""
                publish()
                if (wantsDictation) restart(sr)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                publish()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        listen(sr)
    }

    private fun restart(sr: SpeechRecognizer) {
        // Brief breather so the service can reset before re-listening.
        Thread.sleep(120)
        if (wantsDictation) listen(sr)
    }

    private fun listen(sr: SpeechRecognizer) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { sr.startListening(intent) }
    }

    private fun publish() {
        val current = _state.value
        _state.value = current.copy(
            liveText = liveTranscript(),
            elapsedMs = SystemClock.elapsedRealtime() - startedAt,
        )
    }

    private fun stopInternal() {
        if (recorder != null || recognizer != null) stop()
    }
}
