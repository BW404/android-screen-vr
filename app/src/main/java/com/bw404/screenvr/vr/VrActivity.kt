package com.bw404.screenvr.vr

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import com.bw404.screenvr.R

/**
 * Fullscreen, landscape, FLAG_SECURE (so screen capture sees black instead of
 * this view — the feedback-loop suppression the whole design rests on).
 */
class VrActivity : Activity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_SCREEN = "screen"
        const val MODE_POPUP = "popup"

        fun start(ctx: Context, mode: String) {
            ctx.startActivity(Intent(ctx, VrActivity::class.java)
                .putExtra(EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    private lateinit var renderer: StereoRenderer
    private lateinit var surface: GLSurfaceViewProxy
    private var lastVolumeDown = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val root = FrameLayout(this)
        surface = GLSurfaceViewProxy(this)
        surface.setEGLContextClientVersion(3)
        renderer = StereoRenderer()
        surface.setRenderer(renderer)
        surface.renderMode = android.opengl.GLSurfaceView.RENDERMODE_CONTINUOUSLY
        root.addView(surface, FrameLayout.LayoutParams(-1, -1))
        val exit = Button(this).apply { text = getString(R.string.exit_vr) }
        exit.setOnClickListener { finish() }
        root.addView(exit, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL).apply { setMargins(0, 0, 0, 48) })
        setContentView(root, FrameLayout.LayoutParams(-1, -1))
        immersive()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
    }
}
