package com.access360.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Does not announce focus changes or screen updates automatically.
 * It reads the active screen only after an explicit Access360 read-screen command.
 * Password and editable fields are excluded.
 */
class ScreenReaderService : AccessibilityService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null

    private val readRequest = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_READ_SCREEN) readActiveScreen()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 0
        }
        tts = TextToSpeech(this, this)
        ContextCompat.registerReceiver(this, readRequest, IntentFilter(ACTION_READ_SCREEN), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun readActiveScreen() {
        val root = rootInActiveWindow
        if (root == null) {
            tts?.speak("स्क्रीन की जानकारी उपलब्ध नहीं है।", TextToSpeech.QUEUE_FLUSH, null, "screen-empty")
            return
        }
        val parts = mutableListOf<String>()
        collectReadableText(root, parts)
        val result = parts.distinct().joinToString(". ").take(2500)
        val output = if (result.isBlank()) "इस स्क्रीन पर पढ़ने योग्य जानकारी नहीं मिली।" else result
        val asksForCalculation = result.contains("?") ||
            result.contains("solve", ignoreCase = true) ||
            result.contains("calculate", ignoreCase = true) ||
            result.contains("कितना") || result.contains("हल करो") || result.contains("गणना")
        val calculation = if (asksForCalculation) QuestionSolver.solve(result) else null
        val spokenOutput = if (calculation != null) {
            "$output. एक संभावित गणितीय गणना: $calculation"
        } else output
        tts?.speak(spokenOutput, TextToSpeech.QUEUE_FLUSH, null, "screen-on-demand")
        root.recycle()
    }

    private fun collectReadableText(node: AccessibilityNodeInfo, output: MutableList<String>) {
        if (node.isPassword || node.isEditable) return
        node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { output.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { output.add(it) }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            collectReadableText(child, output)
            child.recycle()
            if (output.sumOf { it.length } > 2500) break
        }
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {
        // Intentionally silent: never narrate changing screens or focused controls.
    }

    override fun onInterrupt() {
        tts?.stop()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (Locale.getDefault().language == "hi") Locale("hi", "IN") else Locale.US
            tts?.language = locale
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(readRequest) } catch (_: Exception) {}
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val ACTION_READ_SCREEN = "com.access360.ai.READ_SCREEN_ON_REQUEST"
    }
}
