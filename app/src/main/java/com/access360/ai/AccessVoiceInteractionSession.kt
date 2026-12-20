package com.access360.ai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.service.voice.VoiceInteractionSession
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * Lightweight assistant surface. The OS invokes this session for assistant gestures/buttons.
 * A spoken wake phrase still depends on OEM/system hotword support.
 */
class AccessVoiceInteractionSession(context: android.content.Context) :
    VoiceInteractionSession(context), RecognitionListener {

    private var recognizer: SpeechRecognizer? = null
    private var status: TextView? = null
    private var listening = false

    override fun onCreateContentView(): View {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 40, 48, 40)
        }
        status = TextView(context).apply {
            text = "Access360 AI\nजी, बताइए। क्या करना है?"
            textSize = 22f
            gravity = Gravity.CENTER
        }
        layout.addView(status)
        return layout
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        status?.text = "Access360 AI\nजी, बताइए। क्या करना है?"
        beginListening()
    }

    private fun beginListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            status?.text = "Speech recognition इस फोन पर उपलब्ध नहीं है।"
            return
        }
        try {
            recognizer?.destroy()
            recognizer = if (android.os.Build.VERSION.SDK_INT >= 31 &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer?.setRecognitionListener(this)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Hey Access — कमांड बोलें")
            }
            listening = true
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            status?.text = "माइक्रोफोन शुरू नहीं हो पाया। Access360 खोलकर अनुमति जाँचें।"
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        val packageName = when {
            command.contains("youtube") || command.contains("यूट्यूब") -> "com.google.android.youtube"
            command.contains("chrome") || command.contains("browser") || command.contains("ब्राउज़र") -> "com.android.chrome"
            command.contains("google") || command.contains("गूगल") -> "com.google.android.googlequicksearchbox"
            command.contains("maps") || command.contains("मैप") -> "com.google.android.apps.maps"
            command.contains("whatsapp") || command.contains("व्हाट्सएप") -> "com.whatsapp"
            else -> null
        }
        if (packageName == null) {
            status?.text = "यह कमांड अभी समर्थित नहीं है। ऐप खोलने के लिए कहें, जैसे YouTube खोलो।"
            return
        }
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            status?.text = "यह ऐप फोन में इंस्टॉल नहीं है।"
            return
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startAssistantActivity(launch)
            hide()
        } catch (_: Exception) {
            status?.text = "ऐप नहीं खुल पाया। दोबारा कोशिश करें।"
        }
    }

    override fun onReadyForSpeech(params: Bundle?) { status?.text = "सुन रहा हूँ… बोलिए।" }
    override fun onBeginningOfSpeech() { status?.text = "आपकी कमांड सुन रहा हूँ…" }
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() { status?.text = "कमांड समझ रहा हूँ…" }
    override fun onError(error: Int) {
        listening = false
        status?.text = "आवाज़ साफ़ नहीं मिली। फिर से बोलिए।"
        // Do not loop indefinitely; a fresh assistant invocation starts a fresh session.
    }
    override fun onResults(results: Bundle?) {
        listening = false
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (spoken.isNullOrBlank()) {
            status?.text = "कमांड समझ नहीं आई। फिर से बोलिए।"
        } else {
            status?.text = "कमांड: $spoken"
            handleCommand(spoken)
        }
    }
    override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!partial.isNullOrBlank()) status?.text = partial
    }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onHide() {
        listening = false
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        super.onHide()
    }
}