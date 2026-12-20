package com.access360.ai

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * RecognitionService bridge used by Android's VoiceInteractionService validation.
 * It forwards recognition requests to an installed system/provider recognition service.
 */
class AccessRecognitionService : RecognitionService(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var activeCallback: Callback? = null

    override fun onStartListening(intent: Intent, callback: Callback) {
        stopAndRelease()
        activeCallback = callback
        val provider = findExternalRecognitionProvider()
        if (provider == null) {
            callback.error(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
            activeCallback = null
            return
        }
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this, provider).also {
                it.setRecognitionListener(this)
                it.startListening(intent)
            }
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
        return packageManager.queryIntentServices(query, PackageManager.MATCH_DEFAULT_ONLY)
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
    override fun onEvent(eventType: Int, params: Bundle?) {
        activeCallback?.event(eventType, params)
    }

    override fun onDestroy() {
        stopAndRelease()
        super.onDestroy()
    }
}
