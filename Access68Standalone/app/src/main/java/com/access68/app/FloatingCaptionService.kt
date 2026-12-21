package com.access68.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class FloatingCaptionService : Service() {
    private var windowManager: WindowManager? = null
    private var caption: TextView? = null

    override fun onCreate() {
        super.onCreate()
        val channelId = "access68_caption"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channelId, "Access68 captions", NotificationManager.IMPORTANCE_LOW))
            val notification = Notification.Builder(this, channelId)
                .setContentTitle("Access68 captions active")
                .setContentText("Floating caption overlay is enabled")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
            startForeground(68, notification)
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        caption = TextView(this).apply {
            text = "Access68 captions ready"
            textSize = 16f
            setTextColor(0xffffffff.toInt())
            setBackgroundColor(0xdd202124.toInt())
            setPadding(18, 12, 18, 12)
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.TOP
        try { windowManager?.addView(caption, params) } catch (_: Exception) { stopSelf() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        caption?.text = intent?.getStringExtra("text") ?: "Access68 captions ready"
        return START_NOT_STICKY
    }
    override fun onDestroy() { try { caption?.let { windowManager?.removeView(it) } } catch (_: Exception) {}; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}