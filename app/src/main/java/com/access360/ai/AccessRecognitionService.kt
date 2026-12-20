package com.access360.ai

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * RecognitionService bridge used by Android's VoiceInteractionService validation.
 * It forwards recognition requests to the installed system recognition provider.
 */
class AccessRecognitionService : RecognitionService(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var activeCallback: Callback? = null

    override fun onStartListening(intent: Intent, callback: Callback) {
        stopAndRelease()
        activeCallback = callback
        try {
            val speechRecognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val provider = findExternalRecognitionProvider()
                if (provider != null) SpeechRecognizer.createSpeechRecognizer(this, provider)
                else SpeechRecognizer.createSpeechRecognizer(this)
            } else {
                // The ComponentName overload is only available from Android 12 (API 31).
                SpeechRecognizer.createSpeechRecognizer(this)
            }
            recognizer = speechRecognizer
            speechRecognizer.setRecognitionListener(this)
            speechRecognizer.startListening(intent)
        } catch (_: Exception) {
            callback.error(SpeechRecognizer.ERROR_CLIENT)
            stopAndRelease()
        }
    }

    override fun onStopListening(callback: Callback) {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
            callback.error(SpeechRecognizer.ERROR_CLIENT)
            stopAndRelease()
        }
    }

    override fun onCancel(callback: Callback) {
        stopAndRelease()
    }

    private fun findExternalRecognitionProvider(): ComponentName? {
        val query = Intent(RecognitionService.SERVICE_INTERFACE)
        return packageManager.queryIntentServices(query, 0)
            .asSequence()
            .mapNotNull { it.serviceInfo }
            .firstOrNull { it.packageName != packageName }
            ?.let { ComponentName(it.packageName, it.name) }
    }

    private fun stopAndRelease() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        activeCallback = null
    }

    override fun onReadyForSpeech(params: Bundle?) { activeCallback?.readyForSpeech(params) }
    override fun onBeginningOfSpeech() { activeCallback?.beginningOfSpeech() }
    override fun onRmsChanged(rmsdB: Float) { activeCallback?.rmsChanged(rmsdB) }
    override fun onBufferReceived(buffer: ByteArray?) {
        if (buffer != null) activeCallback?.bufferReceived(buffer)
    }
    override fun onEndOfSpeech() { activeCallback?.endOfSpeech() }
    override fun onError(error: Int) {
        activeCallback?.error(error)
        stopAndRelease()
    }
    override fun onResults(results: Bundle?) {
        activeCallback?.results(results)
        stopAndRelease()
    }
    override fun onPartialResults(partialResults: Bundle?) {
        activeCallback?.partialResults(partialResults)
    }

    // RecognitionListener requires this method; the framework callback has no event() method.
    override fun onEvent(eventType: Int, params: Bundle?) {
        // Reserved for future recognition events; nothing needs forwarding here.
    }

    override fun onDestroy() {
        stopAndRelease()
        super.onDestroy()
    }
}
