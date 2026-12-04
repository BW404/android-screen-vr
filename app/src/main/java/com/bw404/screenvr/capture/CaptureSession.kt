package com.bw404.screenvr.capture

import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface

/**
 * Process-wide capture state. Only [CaptureService] (a mediaProjection-type
 * foreground service) may obtain the projection — Android 14 requires the FGS
 * to be running before the VirtualDisplay is created — but the VR activity
 * attaches its SurfaceTexture to it. A singleton because the projection is
 * process-wide state spanning service and activity.
 */
object CaptureSession {

    interface StopListener {
        /** Called (main thread) when capture is revoked or stopped. */
        fun onCaptureStopped()
    }

    @Volatile var stopListener: StopListener? = null

    private const val TAG = "CaptureSession"
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var appContext: Context? = null

    val isLive: Boolean get() = projection != null

    /** Called by CaptureService after startForeground(); registers the stop callback. */
    fun setProjection(context: Context, p: MediaProjection) {
        appContext = context.applicationContext
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "projection stopped by user/system")
                teardownDisplay()
                projection = null
                stopListener?.onCaptureStopped()
                // the FGS exists only while capture runs; whatever stopped the
                // projection (user, system, notification action), end it
                appContext?.stopService(Intent(appContext, CaptureService::class.java))
            }
        }, Handler(Looper.getMainLooper()))
    }

    /**
     * Creates the VirtualDisplay onto the renderer's SurfaceTexture at the
     * device's real resolution. Call from the VR activity's UI thread once a
     * texture is ready.
     */
    fun attachSurface(context: Context, st: SurfaceTexture, width: Int, height: Int) {
        val p = projection ?: run {
            Log.w(TAG, "attachSurface with no live projection")
            return
        }
        st.setDefaultBufferSize(width, height)
        val dpi = context.resources.displayMetrics.densityDpi
        if (display != null) return
        display = p.createVirtualDisplay(
            "ScreenVRCapture", width, height, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            Surface(st), null, Handler(Looper.getMainLooper()),
        )
        Log.i(TAG, "virtual display attached ${width}x$height")
    }

    fun stop() {
        display?.release()
        display = null
        projection?.stop()
        projection = null
    }

    private fun teardownDisplay() {
        display?.release()
        display = null
    }
}
