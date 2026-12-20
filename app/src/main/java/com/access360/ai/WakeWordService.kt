package com.access360.ai

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.content.Context
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * User-started, visible wake phrase prototype.
 * Listens only while the screen is interactive and the persistent notification is visible.
 * Android speech services/OEM policies can stop recognition; this is not a DSP-level always-on hotword.
 */
class WakeWordService : Service(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var stopping = false
    private var restarting = false
    private var restartDelay = 900L
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) stopListening()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL, "Hey Access wake phrase", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        ContextCompat.registerReceiver(this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            return START_NOT_STICKY
        }
        stopping = false
        val stop = PendingIntent.getService(
            this, 3608, Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Hey Access is active")
            .setContentText("Screen-on wake phrase listening. Say “Hey Access”. Tap Stop to end.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stop)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        if (!isScreenOn()) {
            stopListening()
            return START_NOT_STICKY
        }
        beginListening()
        return START_NOT_STICKY
    }

    private fun isScreenOn(): Boolean =
        (getSystemService(POWER_SERVICE) as PowerManager).isInteractive

    private fun beginListening() {
        if (stopping || !isScreenOn()) {
            stopListening()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }
        try {
            recognizer?.destroy()
            recognizer = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(this)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(intent)
        } catch (_: SecurityException) {
            stopListening()
        } catch (_: Exception) {
            scheduleRestart()
        }
    }

    private fun isWakePhrase(text: String): Boolean {
        val normalized = text.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z\\u0900-\\u097f ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return normalized.contains("hey access") ||
            normalized.contains("hey axes") ||
            normalized.contains("हे एक्सेस") ||
            normalized.contains("हे एक्सेस")
    }

    private fun onRecognizedText(text: String?) {
        if (text.isNullOrBlank() || stopping) return
        if (isWakePhrase(text)) {
            stopping = true
            recognizer?.cancel()
            val open = Intent(this, MainActivity::class.java).apply {
                action = ACTION_WAKE_DETECTED
                putExtra(EXTRA_WAKE_DETECTED, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(open)
            stopSelf()
        }
    }

    private fun scheduleRestart() {
        if (stopping || restarting) return
        restarting = true
        val delay = restartDelay
        restartDelay = (restartDelay * 2).coerceAtMost(6000L)
        android.os.Handler(mainLooper).postDelayed({
            restarting = false
            if (!stopping) beginListening()
        }, delay)
    }

    override fun onReadyForSpeech(params: android.os.Bundle?) { restartDelay = 900L }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) {
        if (!stopping) scheduleRestart()
    }
    override fun onResults(results: android.os.Bundle?) {
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        matches.forEach { onRecognizedText(it) }
        if (!stopping) scheduleRestart()
    }
    override fun onPartialResults(partialResults: android.os.Bundle?) {
        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        matches.forEach { onRecognizedText(it) }
    }
    override fun onEvent(eventType: Int, params: android.os.Bundle?) {}

    private fun stopListening() {
        stopping = true
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        stopping = true
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        try { unregisterReceiver(screenOffReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.access360.ai.STOP_WAKE_WORD"
        const val ACTION_WAKE_DETECTED = "com.access360.ai.WAKE_DETECTED"
        const val EXTRA_WAKE_DETECTED = "wake_detected"
        private const val CHANNEL = "access360_wake_word"
        private const val NOTIFICATION_ID = 3608
    }
}
