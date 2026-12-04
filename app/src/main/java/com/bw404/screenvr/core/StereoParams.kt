package com.bw404.screenvr.core

/**
 * Tunable stereo/lens parameters, persisted via [com.bw404.screenvr.core.SettingsStore].
 *
 * @param k1 primary barrel-distortion coefficient (positive corrects pincushion lenses)
 * @param k2 secondary barrel-distortion coefficient
 * @param eyeGap fraction of screen width between the two eye viewports (IPD proxy)
 * @param zoom content magnification inside each eye viewport
 */
data class StereoParams(
    var k1: Float = 0.15f,
    var k2: Float = 0.15f,
    var eyeGap: Float = 0.04f,
    var zoom: Float = 1.0f,
) {
    init {
        k1 = k1.coerceIn(K_MIN, K_MAX)
        k2 = k2.coerceIn(K_MIN, K_MAX)
        eyeGap = eyeGap.coerceIn(EYE_GAP_MIN, EYE_GAP_MAX)
        zoom = zoom.coerceIn(ZOOM_MIN, ZOOM_MAX)
    }

    fun encoded(): String = "1;$k1;$k2;$eyeGap;$zoom"

    companion object {
        const val K_MIN = -0.4f
        const val K_MAX = 0.6f
        const val EYE_GAP_MIN = 0f
        const val EYE_GAP_MAX = 0.15f
        const val ZOOM_MIN = 0.5f
        const val ZOOM_MAX = 3.0f
    }
}

/** Parses CSV `v1;k1;k2;eyeGap;zoom`; anything unparseable or non-finite falls back to defaults. */
fun parseStereoParams(s: String): StereoParams {
    return runCatching {
        val parts = s.split(";")
        require(parts.size == 5 && parts[0] == "1")
        val k1 = parts[1].trim().toFloat()
        val k2 = parts[2].trim().toFloat()
        val eyeGap = parts[3].trim().toFloat()
        val zoom = parts[4].trim().toFloat()
        // check BEFORE construction: the constructor coerces +-Infinity into
        // range, which would launder them into plausible-looking values
        require(listOf(k1, k2, eyeGap, zoom).all { it.isFinite() })
        StereoParams(k1, k2, eyeGap, zoom)
    }.getOrDefault(StereoParams())
}
