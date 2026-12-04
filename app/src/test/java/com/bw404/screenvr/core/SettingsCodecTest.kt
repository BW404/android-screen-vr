package com.bw404.screenvr.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCodecTest {

    @Test
    fun `garbage parses to defaults`() {
        assertEquals(StereoParams(), parseStereoParams("garbage"))
        assertEquals(StereoParams(), parseStereoParams(""))
        assertEquals(StereoParams(), parseStereoParams("1;a;b;c;d"))
        assertEquals(PopupRegion(0f, 0f, 1f, 1f), parsePopupRegion("garbage"))
        assertEquals(PopupRegion(0f, 0f, 1f, 1f), parsePopupRegion(""))
    }

    @Test
    fun `stereo params round trip at extreme values`() {
        val p = StereoParams(k1 = -0.4f, k2 = 0.6f, eyeGap = 0.15f, zoom = 3.0f)
        assertEquals(p, parseStereoParams(p.encoded()))
        val q = StereoParams(k1 = 0.4f, k2 = -0.1f, eyeGap = 0f, zoom = 0.5f)
        assertEquals(q, parseStereoParams(q.encoded()))
    }

    @Test
    fun `popup region round trip`() {
        val r = PopupRegion(0.05f, 0.1f, 0.95f, 0.9f)
        assertEquals(r, parsePopupRegion(r.encoded()))
    }

    @Test
    fun `wrong version prefix falls back to defaults`() {
        assertEquals(StereoParams(), parseStereoParams("999;2;2;0.5;5"))
    }
}
