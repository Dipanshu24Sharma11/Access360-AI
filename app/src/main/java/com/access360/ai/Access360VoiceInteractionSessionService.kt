package com.access360.ai

import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

class Access360VoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: android.os.Bundle?): VoiceInteractionSession {
        return Access360VoiceInteractionSession(this)
    }
}
