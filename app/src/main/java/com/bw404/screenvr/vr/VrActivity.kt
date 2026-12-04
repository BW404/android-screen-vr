package com.bw404.screenvr.vr

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import com.bw404.screenvr.R
import com.bw404.screenvr.core.SettingsStore
import com.bw404.screenvr.media.MediaBridge

/**
 * Fullscreen, landscape, FLAG_SECURE (so screen capture sees black instead of
 * this view — the feedback-loop suppression the whole design rests on).
 *
 * Mode "screen": plays/paints the media chosen in MainActivity.
 * Mode "popup":  (Task 6) draws the MediaProjection stream cropped to the
 *                pop-up window region.
 */
class VrActivity : Activity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val EXTRA_URI = "uri"
        const val EXTRA_KIND = "kind"
        const val MODE_SCREEN = "screen"
        const val MODE_POPUP = "popup"
        private const val TAG = "VrActivity"

        fun start(ctx: Context, mode: String) {
            ctx.startActivity(Intent(ctx, VrActivity::class.java)
                .putExtra(EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }

        fun startWithMedia(ctx: Context, uri: Uri, kind: String) {
            ctx.startActivity(Intent(ctx, VrActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_SCREEN)
                .putExtra(EXTRA_URI, uri.toString())
                .putExtra(EXTRA_KIND, kind)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    private lateinit var renderer: StereoRenderer
    private lateinit var surface: GLSurfaceViewProxy
    private var media: MediaBridge? = null
    private var lastVolumeDown = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val root = FrameLayout(this)
        surface = GLSurfaceViewProxy(this)
        surface.setEGLContextClientVersion(3)
        renderer = StereoRenderer()
        renderer.listener = object : StereoRenderer.Listener {
            override fun onTextureReady(st: SurfaceTexture) {
                runOnUiThread {
                    if ((intent.getStringExtra(EXTRA_MODE) ?: MODE_SCREEN) == MODE_POPUP) {
                        handlePopupMode(st)
                    } else {
                        handleScreenMode(st)
                    }
                }
            }
        }
        com.bw404.screenvr.capture.CaptureSession.stopListener = object :
            com.bw404.screenvr.capture.CaptureSession.StopListener {
            override fun onCaptureStopped() {
                finish()
            }
        }
        surface.setRenderer(renderer)
        surface.renderMode = android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))

        val exit = Button(this).apply { text = getString(R.string.exit_vr); setOnClickListener { finish() } }
        val exitParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
        exitParams.setMargins(0, 0, 0, 48)
        root.addView(exit, exitParams)

        // screen-video mode: mouse-reachable play/pause
        if ((intent.getStringExtra(EXTRA_MODE) ?: MODE_SCREEN) == MODE_SCREEN &&
            intent.getStringExtra(EXTRA_KIND) == "video" && intent.getStringExtra(EXTRA_URI) != null
        ) {
            val toggle = Button(this).apply {
                text = getString(R.string.pause)
                setOnClickListener {
                    val m = media ?: return@setOnClickListener
                    if (m.isPlaying()) {
                        m.pause(); text = getString(R.string.play)
                    } else {
                        m.resume(); text = getString(R.string.pause)
                    }
                }
            }
            val toggleParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
            toggleParams.setMargins(0, 0, 220, 48)
            root.addView(toggle, toggleParams)
        }
        setContentView(root, FrameLayout.LayoutParams(-1, -1))
        immersive()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Popup mode: mirror the capture feed, cropped to the calibrated pop-up region. */
    private fun handlePopupMode(st: SurfaceTexture) {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val w = bounds.width()
        val h = bounds.height()
        val region = com.bw404.screenvr.core.SettingsStore.loadPopupRegion(this)
        // The consent service starts asynchronously; retry until the projection
        // is live so a slow service start can't leave the user in a black VR.
        if (!com.bw404.screenvr.capture.CaptureSession.isLive) {
            if (++popupAttachAttempts <= 20) {
                window.decorView.postDelayed({ handlePopupMode(st) }, 100)
                return
            }
            Log.e(TAG, "projection never became live; showing test pattern")
        }
        com.bw404.screenvr.capture.CaptureSession.attachSurface(this, st, w, h)
        surface.queueEvent {
            renderer.setStreamSize(w, h)
            renderer.enableStream()
            renderer.sourceUvRect = region.asGLSL_uvRect()
        }
    }

    private var popupAttachAttempts = 0

    private fun handleScreenMode(st: SurfaceTexture) {
        val uriStr = intent.getStringExtra(EXTRA_URI)
        val kind = intent.getStringExtra(EXTRA_KIND)
        if (uriStr == null || kind == null) {
            Log.i(TAG, "screen mode with no media: test pattern stays")
            return
        }
        try {
            val uri = Uri.parse(uriStr)
            media?.release()
            val bridge = MediaBridge(st)
            media = bridge
            if (kind == "video") {
                val size = bridge.playVideo(this, uri)
                surface.queueEvent {
                    renderer.setStreamSize(size.width, size.height)
                    renderer.enableStream()
                }
            } else {
                val bmp = bridge.decodeImage(this, uri)
                surface.queueEvent { renderer.showBitmap(bmp) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "screen mode failed", e)
        }
    }

    private fun immersive() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.hide(WindowInsets.Type.systemBars())
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }

    /** Volume-down twice quickly exits (phones strapped in a box can still reach the rocker). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val now = SystemClock.uptimeMillis()
            if (now - lastVolumeDown < 600) {
                finish()
                return true
            }
            lastVolumeDown = now
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        surface.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        surface.onResume()
        immersive()
        renderer.params = SettingsStore.loadParams(this)
    }

    override fun onDestroy() {
        renderer.listener = null
        com.bw404.screenvr.capture.CaptureSession.stopListener = null
        media?.release()
        media = null
        if ((intent.getStringExtra(EXTRA_MODE) ?: MODE_SCREEN) == MODE_POPUP) {
            com.bw404.screenvr.capture.CaptureSession.stop()
        }
        super.onDestroy()
    }
}
