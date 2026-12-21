package com.access360.ai

import android.app.assist.AssistStructure
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.voice.VoiceInteractionService
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * System-managed default assistant entry point.
 * The selected service is kept alive by Android; speech recognition is opt-in
 * by selecting Access360 as the device assistant.
 */
class Access360VoiceInteractionService : VoiceInteractionService(), RecognitionListener {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var restarting = false
    private var lastTriggerAt = 0L

    override fun onReady() {
        super.onReady()
        startWakeRecognition()
    }

    private fun startWakeRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        if (recognizer == null) {
            recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(this)
            } catch (_: Exception) {
                null
            }
            recognizer?.setRecognitionListener(this)
        }
        listenChunk()
    }

    private fun listenChunk() {
        if (restarting) return
        restarting = true
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            recognizer?.startListening(request)
        } catch (_: Exception) {
            scheduleRestart(1800L)
        }
    }

    private fun inspect(results: Bundle?) {
        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        val heardWakePhrase = candidates.any { raw ->
            val phrase = raw.lowercase(Locale.ROOT)
            phrase.contains("hey access") || phrase.contains("hey, access") ||
                phrase.contains("हे एक्सेस") || phrase.contains("है एक्सेस")
        }
        val now = System.currentTimeMillis()
        if (heardWakePhrase && now - lastTriggerAt > 5000L) {
            lastTriggerAt = now
            handler.removeCallbacksAndMessages(null)
            try { recognizer?.cancel() } catch (_: Exception) {}
            showSession(Bundle().apply { putBoolean(EXTRA_ACCESS_WAKE, true) }, 0)
        }
    }

    private fun scheduleRestart(delay: Long = 700L) {
        if (handler.hasCallbacks(restartRunnable)) return
        handler.postDelayed(restartRunnable, delay)
    }

    private val restartRunnable = Runnable {
        restarting = false
        startWakeRecognition()
    }

    override fun onReadyForSpeech(params: Bundle?) { restarting = false }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) { scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1600L else 900L) }
    override fun onResults(results: Bundle?) { inspect(results); scheduleRestart() }
    override fun onPartialResults(partialResults: Bundle?) { inspect(partialResults) }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onShutdown() {
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        super.onShutdown()
    }

    companion object {
        const val EXTRA_ACCESS_WAKE = "com.access360.ai.ACCESS_WAKE"
    }
}
