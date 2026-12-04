package com.bw404.screenvr.capture

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.bw404.screenvr.R
import com.bw404.screenvr.core.PopupRegion
import com.bw404.screenvr.core.SettingsStore

/**
 * Draw the rectangle that covers the pop-up window the magnifier will crop.
 * Runs in landscape to match the capture feed's orientation. Mouse drag or
 * finger: drag a corner handle. Save normalizes to [0..1] and persists.
 */
class PopupCalibrateActivity : Activity() {

    companion object {
        fun start(ctx: Context) {
            ctx.startActivity(android.content.Intent(ctx, PopupCalibrateActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this)
        val calib = CalibrateView(this)
        root.addView(calib, FrameLayout.LayoutParams(-1, -1))

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        buttons.addView(saveButton(calib, R.string.calib_save), bp)
        buttons.addView(resetButton(calib, R.string.calib_reset), bp)
        buttons.addView(cancelButton(R.string.calib_cancel), bp)
        root.addView(buttons, FrameLayout.LayoutParams(-1, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(24, 0, 24, 24)
        })
        setContentView(root, FrameLayout.LayoutParams(-1, -1))
    }

    private fun saveButton(calib: CalibrateView, resId: Int) = Button(this).apply {
        text = getString(resId)
        setOnClickListener {
            val w = calib.width.coerceAtLeast(1)
            val h = calib.height.coerceAtLeast(1)
            val r = calib.rect
            SettingsStore.savePopupRegion(this@PopupCalibrateActivity, normalize(r, w, h))
            finish()
        }
    }

    private fun resetButton(calib: CalibrateView, resId: Int) = Button(this).apply {
        text = getString(resId)
        setOnClickListener { calib.reset() }
    }

    private fun cancelButton(resId: Int) = Button(this).apply {
        text = getString(resId)
        setOnClickListener { finish() }
    }

    private fun normalize(r: RectF, w: Int, h: Int): PopupRegion {
        val region = PopupRegion(
            r.left / w, r.top / h, r.right / w, r.bottom / h)
        return region.clamped()
    }
}

/**
 * The draggable selection rectangle. Handles are the four corners; drag with
 * mouse (press-drag) or finger. Background outside the rectangle is dimmed so
 * the pop-up window stays visible inside the selection.
 */
class CalibrateView(context: Context) : View(context) {

    var rect = RectF()
    private var active = NO_HANDLE
    private val stroke = Paint().apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 6f }
    private val handleFill = Paint().apply { color = 0xFFFFEE58.toInt() }
    private val inside = Paint().apply { color = 0x1400FF00 }
    private val outsideDim = Paint().apply { color = 0xB0000000.toInt() }
    private val hint = Paint().apply { color = 0xFFFFFFFF.toInt(); textSize = 42f; isAntiAlias = true }

    init {
        reset()
    }

    /** reset() built the default rect from fallback dimensions; rebuild once real size is known. */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (usedFallbackDims && w > 0 && h > 0) {
            usedFallbackDims = false
            reset()
        }
    }

    private var usedFallbackDims = true

    fun reset() {
        // default: centered 40% of width, 50% of height
        rect = RectF(wF() * 0.30f, hF() * 0.25f, wF() * 0.70f, hF() * 0.75f)
        invalidate()
    }

    private fun wF() = width.toFloat().takeIf { it > 0 } ?: 1000f
    private fun hF() = height.toFloat().takeIf { it > 0 } ?: 500f

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0x50000000)
        // dim everything outside the selection
        canvas.drawRect(0f, 0f, width.toFloat(), rect.top, outsideDim)
        canvas.drawRect(0f, rect.bottom, width.toFloat(), height.toFloat(), outsideDim)
        canvas.drawRect(0f, rect.top, rect.left, rect.bottom, outsideDim)
        canvas.drawRect(rect.right, rect.top, width.toFloat(), rect.bottom, outsideDim)
        canvas.drawRect(rect, inside)
        canvas.drawRect(rect, stroke)
        for (p in cornerPoints()) canvas.drawCircle(p.x, p.y, HANDLE_R, handleFill)
        canvas.drawText(
            context.getString(R.string.calib_hint), 40f, 80f, hint)
    }

    private fun cornerPoints() = listOf(
        (rect.left to rect.top), (rect.right to rect.top),
        (rect.right to rect.bottom), (rect.left to rect.bottom),
    ).map { (x, y) -> android.graphics.PointF(x, y) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val (x, y) = event.x to event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> active = hitHandle(x, y)
            MotionEvent.ACTION_MOVE -> {
                if (active != NO_HANDLE) moveHandle(active, x, y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active = NO_HANDLE
                performClick()
            }
        }
        invalidate()
        return true
    }

    private fun hitHandle(x: Float, y: Float): Int {
        return cornerPoints().indexOfFirst {
            (x - it.x) * (x - it.x) + (y - it.y) * (y - it.y) <= HANDLE_R * HANDLE_R * 4
        }
    }

    private fun moveHandle(handle: Int, x: Float, y: Float) {
        val cx = x.coerceIn(0f, width.toFloat())
        val cy = y.coerceIn(0f, height.toFloat())
        when (handle) {
            0 -> { rect.left = cx; rect.top = cy }
            1 -> { rect.right = cx; rect.top = cy }
            2 -> { rect.right = cx; rect.bottom = cy }
            3 -> { rect.left = cx; rect.bottom = cy }
        }
    }

    companion object {
        private const val NO_HANDLE = -1
        private const val HANDLE_R = 28f
    }
}
