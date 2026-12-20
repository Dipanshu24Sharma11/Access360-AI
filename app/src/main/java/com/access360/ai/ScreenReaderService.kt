package com.access360.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Reads visible UI text only after the user explicitly enables this Android
 * Accessibility Service in system Settings. It skips editable/password fields.
 */
class ScreenReaderService : AccessibilityService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastText = ""
    private var lastSpokenAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 700
        }
        tts = TextToSpeech(this, this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        handler.removeCallbacks(readRunnable)
        handler.postDelayed(readRunnable, 850)
    }

    private val readRunnable = Runnable {
        val root = rootInActiveWindow ?: return@Runnable
        val collected = ArrayList<String>()
        collectVisibleText(root, collected, 0)
        val text = collected.distinct().joinToString(". ").take(900).trim()
        if (text.isBlank() || text == lastText) return@Runnable
        val now = System.currentTimeMillis()
        if (now - lastSpokenAt < 1200L) return@Runnable
        lastText = text
        lastSpokenAt = now
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access360-screen-read")
    }

    private fun collectVisibleText(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 12 || out.size >= 80 || !node.isVisibleToUser) return
        if (!node.isPassword && !node.isEditable) {
            node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(out::add)
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(out::add)
        }
        for (i in 0 until node.childCount) {
            collectVisibleText(node.getChild(i), out, depth + 1)
            if (out.size >= 80) break
        }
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
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
