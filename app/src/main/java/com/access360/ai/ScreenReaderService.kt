package com.access360.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Announces only the item the user moves accessibility focus to.
 * It deliberately does not dump/read the whole screen whenever content changes,
 * and ignores Access360's own screen so the app's welcome prompt is not repeated.
 */
class ScreenReaderService : AccessibilityService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var lastText = ""
    private var lastSpokenAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED or
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 150
        }
        tts = TextToSpeech(this, this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.packageName?.toString() == packageName) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastText = ""
            return
        }
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED) return

        val node = event.source
        if (node != null && (node.isPassword || node.isEditable)) return
        val text = buildString {
            node?.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { append(it) }
            node?.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() && it != toString() }?.let {
                if (isNotEmpty()) append(". ")
                append(it)
            }
            if (isEmpty()) {
                event.text.joinToString(" ").trim().takeIf { it.isNotBlank() }?.let { append(it) }
            }
        }.take(300).trim()

        if (text.isBlank() || text == lastText) return
        val now = System.currentTimeMillis()
        if (now - lastSpokenAt < 350L) return
        lastText = text
        lastSpokenAt = now
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "access360-focused-item")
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
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
