package com.access360.ai

import android.os.Bundle
import android.service.voice.VoiceInteractionService

/**
 * System entry point when Access360 AI is selected as the device's digital assistant.
 * This does not create a custom always-on hotword; hotword availability is device/OEM controlled.
 */
class AccessVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }

    fun showAccessSession() {
        showSession(Bundle(), 0)
    }
}