package com.aethertune.optimizer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.aethertune.optimizer.R
import com.aethertune.optimizer.engine.TuneRepository
import com.aethertune.optimizer.ui.MainActivity

class WatchdogService : Service() {
    private val repo by lazy { TuneRepository(this) }
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var overlay: TextView? = null

    private val tick = object : Runnable {
        override fun run() {
            runCatching { repo.onGameTick() }
            runCatching { updateOverlayText() }
            handler?.postDelayed(this, 2500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        ensureLoop()
        when (intent?.action) {
            ACTION_APPLY -> post { repo.applyFps(true) }
            ACTION_CLEAR -> post { repo.applyFps(false) }
            ACTION_PREPARE -> post { repo.applyPrepare() }
        }
        if (repo.overlayEnabled && repo.canOverlay()) showOverlay() else hideOverlay()
        return START_STICKY
    }

    override fun onDestroy() {
        handler?.removeCallbacksAndMessages(null)
        worker?.quitSafely()
        hideOverlay()
        super.onDestroy()
    }

    private fun post(block: () -> Unit) {
        ensureLoop()
        handler?.post { runCatching { block() } }
    }

    private fun ensureLoop() {
        if (worker != null) return
        val thread = HandlerThread("aether-watch")
        thread.start()
        worker = thread
        handler = Handler(thread.looper)
        handler?.post(tick)
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            channel.description = getString(R.string.channel_desc)
            manager.createNotificationChannel(channel)
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun showOverlay() {
        if (overlay != null) return
        val wm = getSystemService(WindowManager::class.java) ?: return
        val view = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xCC000000.toInt())
            textSize = 12f
            setPadding(24, 12, 24, 12)
            text = "AetherTune"
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.END
        params.y = 48
        runCatching {
            wm.addView(view, params)
            overlay = view
        }
    }

    private fun updateOverlayText() {
        val view = overlay ?: return
        val hz = repo.refreshRate()
        val (avail, total) = repo.memoryMb()
        val fg = repo.foregroundPackage() ?: "—"
        val text = "Hz ${"%.0f".format(hz)}  RAM $avail/$total MB\n$fg"
        view.post { view.text = text }
    }

    private fun hideOverlay() {
        val view = overlay ?: return
        val wm = getSystemService(WindowManager::class.java)
        runCatching { wm.removeView(view) }
        overlay = null
    }

    companion object {
        private const val CHANNEL = "watchdog"
        private const val NOTIF_ID = 1
        const val ACTION_APPLY = "com.aethertune.optimizer.APPLY"
        const val ACTION_CLEAR = "com.aethertune.optimizer.CLEAR"
        const val ACTION_PREPARE = "com.aethertune.optimizer.PREPARE"

        fun start(context: Context, action: String? = null) {
            val intent = Intent(context, WatchdogService::class.java)
            if (action != null) intent.action = action
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }
}
