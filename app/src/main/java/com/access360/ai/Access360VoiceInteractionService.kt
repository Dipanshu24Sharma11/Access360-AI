package com.access360.ai

import android.service.voice.VoiceInteractionService

/**
 * Android-managed assistant entry point.
 *
 * Custom "Hey Access" listening is owned by HeyAccessService (the user-enabled
 * foreground service). Keeping a second SpeechRecognizer here caused two
 * independent recognizers to compete for the microphone. System assistant
 * invocation still opens Access360VoiceInteractionSession.
 */
class Access360VoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }

    companion object {
        const val EXTRA_ACCESS_WAKE = "com.access360.ai.ACCESS_WAKE"
    }
}
