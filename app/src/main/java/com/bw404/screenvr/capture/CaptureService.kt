package com.bw404.screenvr.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import android.util.Log

/**
 * Foreground service of type mediaProjection (mandatory on Android 14+).
 * Runs for the whole VR session: it owns the projection and shows the
 * required "capture running" notification with a Stop action.
 */
class CaptureService : Service() {

    companion object {
        const val ACTION_STOP = "com.bw404.screenvr.capture.STOP"
        private const val EXTRA_RC = "resultCode"
        private const val EXTRA_DATA = "data"
        private const val CHANNEL = "capture"
        private const val NOTIF_ID = 1
        private const val TAG = "CaptureService"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, CaptureService::class.java)
                .putExtra(EXTRA_RC, resultCode)
                .putExtra(EXTRA_DATA, data)
            context.startForegroundService(intent)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            CaptureSession.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        if (!CaptureSession.isLive) {
            val resultCode = intent?.getIntExtra(EXTRA_RC, -1) ?: -1
            @Suppress("DEPRECATION")
            val data: Intent? = intent?.getParcelableExtra(EXTRA_DATA)
            if (resultCode >= 0 && data != null) {
                val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                try {
                    CaptureSession.setProjection(this, mgr.getMediaProjection(resultCode, data))
                } catch (e: Exception) {
                    Log.e(TAG, "projection refused", e)
                    stopSelf()
                }
            } else {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Screen capture", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE)
        val notif: Notification =
            Notification.Builder(this, CHANNEL)
                .setContentTitle(getString(com.bw404.screenvr.R.string.capture_notif_title))
                .setContentText(getString(com.bw404.screenvr.R.string.capture_notif_text))
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .addAction(Notification.Action.Builder(
                    null, getString(com.bw404.screenvr.R.string.capture_stop), stop).build())
                .setOngoing(true)
                .build()
        startForeground(NOTIF_ID, notif)
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
