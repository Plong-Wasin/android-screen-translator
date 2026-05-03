package com.screentranslator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log

class ScreenCaptureNotificationService : Service() {

    companion object {
        private const val TAG = "ScreenCaptureSvc"
        private const val CHANNEL_ID = "screen_capture_channel"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_DATA = "captureData"

        // Set before calling startForCapture; invoked from onStartCommand after startForeground()
        var onProjectionReady: ((MediaProjection) -> Unit)? = null
        var onProjectionError: ((String) -> Unit)? = null

        /**
         * Start the foreground service AND obtain MediaProjection inside it.
         * This is required on Android 14+ — getMediaProjection() must be called
         * after startForeground() has run.
         */
        fun startForCapture(
            context: Context,
            resultCode: Int,
            data: Intent,
            onReady: (MediaProjection) -> Unit,
            onError: (String) -> Unit
        ) {
            onProjectionReady = onReady
            onProjectionError = onError
            val intent = Intent(context, ScreenCaptureNotificationService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenCaptureNotificationService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground() MUST be called before getMediaProjection() on Android 14+
        startForeground(NOTIFICATION_ID, buildNotification())
        Log.d(TAG, "Foreground service started, now safe to call getMediaProjection()")

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }

        if (resultCode != 0 && data != null) {
            try {
                val pm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = pm.getMediaProjection(resultCode, data)
                    ?: throw IllegalStateException("getMediaProjection returned null")
                Log.d(TAG, "MediaProjection created inside foreground service: $projection")
                onProjectionReady?.invoke(projection)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get MediaProjection in service", e)
                onProjectionError?.invoke("Failed to get MediaProjection: ${e.message}")
            } finally {
                onProjectionReady = null
                onProjectionError = null
            }
        } else {
            Log.w(TAG, "onStartCommand: no capture data (resultCode=$resultCode, data=$data)")
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Screen Capture Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Required for screen capture"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Screen Translator Active")
            .setContentText("Capturing and reading screen text")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
    }
}
