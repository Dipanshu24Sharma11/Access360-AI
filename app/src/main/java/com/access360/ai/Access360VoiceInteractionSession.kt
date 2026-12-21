package com.access360.ai

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession

class Access360VoiceInteractionSession(context: android.content.Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_START_VOICE_COMMAND, true)
            .putExtra(Access360VoiceInteractionService.EXTRA_ACCESS_WAKE,
                args?.getBoolean(Access360VoiceInteractionService.EXTRA_ACCESS_WAKE, false) == true)
        startVoiceActivity(launch)
    }
}
