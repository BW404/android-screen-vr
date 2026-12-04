package com.bw404.screenvr.core

/**
 * The pop-up window region on the physical screen, in normalized
 * [0..1] screen coordinates (top-left origin). Draggable in the calibration
 * UI; cropped out of the MediaProjection feed while magnifying.
 */
data class PopupRegion(
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float,
) {
    /** Enforces l<r, t<b, all values in 0..1, and a minimum 2% span on each axis. */
    fun clamped(): PopupRegion {
        val min = SPAN_MIN
        var left = l.coerceIn(0f, 1f)
        var right = r.coerceIn(0f, 1f)
        var top = t.coerceIn(0f, 1f)
        var bottom = b.coerceIn(0f, 1f)
        if (left > right) {
            val tmp = left; left = right; right = tmp
        }
        if (top > bottom) {
            val tmp = top; top = bottom; bottom = tmp
        }
        if (right - left < min) {
            val mid = (left + right) / 2f
            left = (mid - min / 2f).coerceAtLeast(0f)
            right = (left + min).coerceAtMost(1f)
            left = right - min
        }
        if (bottom - top < min) {
            val mid = (top + bottom) / 2f
            top = (mid - min / 2f).coerceAtLeast(0f)
            bottom = (top + min).coerceAtMost(1f)
            top = bottom - min
        }
        return PopupRegion(left, top, right, bottom)
    }

    /** `[u0, v0, u1, v1]` for GL texture space (v flipped: screen top = texture v max). */
    fun asGLSL_uvRect(): FloatArray = floatArrayOf(l, 1f - b, r, 1f - t)

    fun encoded(): String = "1;$l;$t;$r;$b"

    companion object {
        const val SPAN_MIN = 0.02f
    }
}

/**
 * Parses CSV `v1;l;t;r;b`; anything unparseable or non-finite falls back to a
 * full-screen region; parseable-but-crazy values are clamped on load so
 * corrupted prefs can never reach the sampler (review fix).
 */
fun parsePopupRegion(s: String): PopupRegion = runCatching {
    val parts = s.split(";")
    require(parts.size == 5 && parts[0] == "1")
    val r = PopupRegion(
        parts[1].trim().toFloat(), parts[2].trim().toFloat(),
        parts[3].trim().toFloat(), parts[4].trim().toFloat())
    require(listOf(r.l, r.t, r.r, r.b).all { it.isFinite() })
    r.clamped()
}.getOrDefault(PopupRegion(0f, 0f, 1f, 1f))
