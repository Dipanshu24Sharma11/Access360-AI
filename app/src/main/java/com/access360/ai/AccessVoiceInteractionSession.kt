package com.access360.ai

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The system displays this session after the user invokes the selected assistant.
 * Hand off to the app's normal activity so permissions and voice-command UI use
 * the same tested Activity Result flow as the launcher app.
 */
class AccessVoiceInteractionSession(context: android.content.Context) :
    VoiceInteractionSession(context) {

    override fun onCreateContentView(): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            addView(TextView(context).apply {
                text = "Access360 AI\nखोल रहे हैं…"
                textSize = 22f
                gravity = Gravity.CENTER
            })
        }
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Log.i(TAG, "Assistant session shown; launching Access360 activity")
        try {
            val launch = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_ASSISTANT_ENTRY, true)
            }
            startAssistantActivity(launch)
            hide()
        } catch (error: Exception) {
            Log.e(TAG, "Could not launch Access360 activity from assistant session", error)
        }
    }

    companion object {
        const val EXTRA_ASSISTANT_ENTRY = "com.access360.ai.EXTRA_ASSISTANT_ENTRY"
        private const val TAG = "Access360Assistant"
    }
}
