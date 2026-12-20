package com.access360.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat

/** Foreground speech-to-text service with an optional one-line system-wide caption overlay. */
class LiveCaptionService : Service(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var language = "en-IN"
    private var stopping = false
    private var restartScheduled = false
    private var restartDelayMs = 1200L
    private var lastPublishedCaption = ""
    private var windowManager: WindowManager? = null
    private var captionOverlay: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopping = true
            handler.removeCallbacksAndMessages(null)
            stopSelf()
            return START_NOT_STICKY
        }
        language = intent?.getStringExtra(EXTRA_LANGUAGE) ?: language
        val stopIntent = Intent(this, LiveCaptionService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(this, 4102, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(if (language.startsWith("hi")) "Access360: लाइव कैप्शन चालू" else "Access360: Live captions active")
            .setContentText(if (language.startsWith("hi")) "स्क्रीन के ऊपर कैप्शन दिख रहे हैं" else "Captions appear in a bar above your apps")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, if (language.startsWith("hi")) "बंद करें" else "Stop", stopPending)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        showCaptionOverlay()
        if (recognizer == null) beginRecognition()
        return START_NOT_STICKY
    }

    private fun showCaptionOverlay() {
        if (!Settings.canDrawOverlays(this) || captionOverlay != null) return
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val text = TextView(this).apply {
                text = if (language.startsWith("hi")) "Access360 लाइव कैप्शन…" else "Access360 live captions…"
                textSize = 16f
                setTextColor(0xFFFFFFFF.toInt())
                setBackgroundColor(0xE610263A.toInt())
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), 0, dp(14), 0)
                setSingleLine(true)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                marqueeRepeatLimit = -1
                isSelected = true
                contentDescription = if (language.startsWith("hi")) "लाइव कैप्शन" else "Live captions"
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            }
            val overlayType = if (Build.VERSION.SDK_INT >= 26)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                dp(48),
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 0
            }
            windowManager?.addView(text, params)
            captionOverlay = text
        } catch (_: Exception) {
            captionOverlay = null
            windowManager = null
        }
    }

    private fun updateCaptionOverlay(text: String) {
        handler.post {
            captionOverlay?.text = text
            captionOverlay?.isSelected = true
        }
    }

    private fun removeCaptionOverlay() {
        try {
            captionOverlay?.let { windowManager?.removeView(it) }
        } catch (_: Exception) { }
        captionOverlay = null
        windowManager = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Live captions", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun beginRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return }
        recognizer = try {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            else SpeechRecognizer.createSpeechRecognizer(this)
        } catch (_: Exception) { stopSelf(); return }
        recognizer?.setRecognitionListener(this)
        startChunk()
    }

    private fun startChunk() {
        if (stopping) return
        restartScheduled = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try { recognizer?.startListening(intent) } catch (_: Exception) { scheduleRestart() }
    }

    private fun publishCaption(text: String?) {
        if (text.isNullOrBlank() || text == lastPublishedCaption) return
        lastPublishedCaption = text
        getSharedPreferences("access360_captions", MODE_PRIVATE).edit().putString("latest_caption", text).apply()
        updateCaptionOverlay(text)
        sendBroadcast(Intent(ACTION_CAPTION).setPackage(packageName).putExtra(EXTRA_CAPTION, text))
    }

    private fun scheduleRestart() {
        if (stopping || restartScheduled) return
        restartScheduled = true
        val delay = restartDelayMs
        restartDelayMs = (restartDelayMs * 2).coerceAtMost(8000L)
        handler.postDelayed({ if (!stopping) startChunk() }, delay)
    }
    override fun onReadyForSpeech(params: Bundle?) { restartDelayMs = 1200L }
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(error: Int) {
        if (stopping) return
        if (error == SpeechRecognizer.ERROR_CLIENT) {
            stopping = true
            stopSelf()
        } else scheduleRestart()
    }
    override fun onResults(results: Bundle?) {
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        publishCaption(text)
        restartDelayMs = 1200L
        scheduleRestart()
    }
    override fun onPartialResults(partialResults: Bundle?) {
        publishCaption(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
    }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onDestroy() {
        stopping = true
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        removeCaptionOverlay()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        super.onDestroy()
    }

    companion object {
        const val ACTION_CAPTION = "com.access360.ai.LIVE_CAPTION"
        const val EXTRA_CAPTION = "caption_text"
        const val EXTRA_LANGUAGE = "caption_language"
        const val ACTION_STOP = "com.access360.ai.STOP_CAPTIONS"
        private const val CHANNEL_ID = "access360_live_captions"
        private const val NOTIFICATION_ID = 3601
        @Volatile var isRunning: Boolean = false
            private set
    }
}
