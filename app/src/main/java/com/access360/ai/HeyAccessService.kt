package com.access360.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.util.Locale

/**
 * Opt-in wake phrase listener. Android SpeechRecognizer is chunk-based and may
 * stop/restart depending on the device's speech provider and power management.
 */
class HeyAccessService : Service(), RecognitionListener {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var language = "en-IN"
    private var stopping = false
    private var restarting = false
    private var lastTriggerAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Hey Access", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopping = true
            stopSelf()
            return START_NOT_STICKY
        }
        language = intent?.getStringExtra(EXTRA_LANGUAGE) ?: language
        val stop = PendingIntent.getService(this, 3608, Intent(this, HeyAccessService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Access360 AI — Hey Access")
            .setContentText("Wake phrase listening is ON. Say “Hey Access”.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop listening", stop)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        if (recognizer == null) beginListening()
        return START_NOT_STICKY
    }

    private fun beginListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return }
        recognizer = try {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this))
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            else SpeechRecognizer.createSpeechRecognizer(this)
        } catch (_: Exception) { stopSelf(); return }
        recognizer?.setRecognitionListener(this)
        listenChunk()
    }

    private fun listenChunk() {
        if (stopping) return
        restarting = false
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { recognizer?.startListening(request) } catch (_: Exception) { scheduleRestart(2500L) }
    }

    private fun inspect(results: Bundle?) {
        if (stopping) return
        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        val phrase = candidates.any { raw ->
            val value = raw.lowercase(Locale.ROOT)
            value.contains("hey access") || value.contains("hey, access") ||
                value.contains("हे एक्सेस") || value.contains("है एक्सेस")
        }
        val now = System.currentTimeMillis()
        if (phrase && now - lastTriggerAt > 5000L) {
            lastTriggerAt = now
            stopping = true
            handler.removeCallbacksAndMessages(null)
            recognizer?.cancel()
            val open = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_WAKE_TRIGGERED, true)
            startActivity(open)
            stopSelf()
        }
    }

    private fun scheduleRestart(delay: Long = 900L) {
        if (stopping || restarting) return
        restarting = true
        handler.postDelayed({ if (!stopping) listenChunk() }, delay)
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) { if (!stopping) scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1800L else 1100L) }
    override fun onResults(results: Bundle?) { inspect(results); if (!stopping) scheduleRestart() }
    override fun onPartialResults(partialResults: Bundle?) { inspect(partialResults) }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onDestroy() {
        stopping = true
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_LANGUAGE = "wake_language"
        const val EXTRA_WAKE_TRIGGERED = "wake_triggered"
        private const val ACTION_STOP = "com.access360.ai.STOP_WAKE"
        private const val CHANNEL_ID = "access360_hey_access"
        private const val NOTIFICATION_ID = 3608
        @Volatile var isRunning: Boolean = false
            private set
    }
}
