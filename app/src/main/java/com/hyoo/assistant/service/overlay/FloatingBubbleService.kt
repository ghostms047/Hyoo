package com.hyoo.assistant.service.overlay

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.R
import com.hyoo.assistant.service.AssistLauncher
import com.hyoo.assistant.ui.MainActivity
import kotlin.math.abs

/**
 * Draggable floating bubble (SYSTEM_ALERT_WINDOW). Tap opens the assistant
 * panel over the current app; it never records anything in the background.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var bubble: View? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafely()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showBubble() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val size = (56 * resources.displayMetrics.density).toInt()
        val windowParams = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - size - 24
            y = resources.displayMetrics.heightPixels / 2
        }

        val container = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.bubble_background)
            contentDescription = getString(R.string.mic_label)
            elevation = 12f
        }
        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_hyoo_mic)
            setColorFilter(0xFF06201B.toInt())
            layoutParams = FrameLayout.LayoutParams(
                (24 * resources.displayMetrics.density).toInt(),
                (24 * resources.displayMetrics.density).toInt(),
                Gravity.CENTER,
            )
        }
        container.addView(icon)

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        container.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = windowParams.x
                    startY = windowParams.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > 12 || abs(dy) > 12) dragging = true
                    windowParams.x = (startX + dx).toInt()
                    windowParams.y = (startY + dy).toInt()
                    try {
                        windowManager?.updateViewLayout(view, windowParams)
                    } catch (error: Exception) {
                        // Window was detached.
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        AssistLauncher.start(this, autoListen = true)
                    } else {
                        snapToEdge(view)
                    }
                    true
                }
                else -> false
            }
        }

        bubble = container
        params = windowParams
        try {
            windowManager?.addView(container, windowParams)
        } catch (error: Exception) {
            stopSelf()
        }
    }

    private fun snapToEdge(view: View) {
        val layoutParams = params ?: return
        val metrics = resources.displayMetrics
        val size = (56 * metrics.density).toInt()
        layoutParams.x = if (layoutParams.x + size / 2 > metrics.widthPixels / 2) {
            metrics.widthPixels - size - 24
        } else {
            24
        }
        try {
            windowManager?.updateViewLayout(view, layoutParams)
        } catch (error: Exception) {
            // Detached.
        }
    }

    private fun startForegroundSafely() {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingBubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, AppContainer.FLOATING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_hyoo_mic)
            .setContentTitle(getString(R.string.floating_notification_title))
            .setContentText(getString(R.string.floating_notification_text))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.close), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            ServiceCompat.startForeground(
                this,
                FOREGROUND_ID,
                notification,
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                } else {
                    0
                },
            )
        } catch (error: Exception) {
            // Foreground start can be refused while backgrounded; the service
            // then stops rather than running invisibly.
            stopSelf()
        }
    }

    override fun onDestroy() {
        bubble?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (error: Exception) {
                // Already removed.
            }
        }
        bubble = null
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_ID = 42
        const val ACTION_STOP = "com.hyoo.assistant.overlay.STOP"

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingBubbleService::class.java)
            return try {
                context.startForegroundService(intent)
                true
            } catch (error: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }
}
