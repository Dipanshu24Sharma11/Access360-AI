package com.access360.ai

import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.util.Log

/**
 * System entry point when Access360 AI is selected as the device's digital assistant.
 * This does not create a custom always-on hotword; hotword availability is device/OEM controlled.
 */
class AccessVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        Log.i(TAG, "Access360 VoiceInteractionService is ready")
    }

    companion object {
        private const val TAG = "Access360Assistant"
    }

    fun showAccessSession() {
        showSession(Bundle(), 0)
    }
}