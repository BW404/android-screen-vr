package com.bw404.screenvr.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun `NaN and Infinity fall back to defaults`() {
        assertEquals(StereoParams(), parseStereoParams("1;NaN;0.1;0.05;1"))
        assertEquals(StereoParams(), parseStereoParams("1;0.1;-Infinity;0.05;1"))
        assertEquals(StereoParams(), parseStereoParams("1;0.1;0.1;0.05;Infinity"))
    }

    @Test
    fun `parse never returns NaN coordinates`() {
        val r = parsePopupRegion("1;NaN;0.1;0.9;0.9")
        assertTrue("got l=$r", r.l.isFinite())
        assertTrue("got t=$r", r.t.isFinite())
        assertTrue("got r=$r", r.r.isFinite())
        assertTrue("got b=$r", r.b.isFinite())
    }

    @Test
    fun `parse clamps out of range regions`() {
        val r = parsePopupRegion("1;5;-3;9;2")
        for (v in listOf(r.l, r.t, r.r, r.b)) assertTrue("out of 0..1: $v", v >= 0f && v <= 1f)
        assertTrue("l<r ($r)", r.l < r.r)
        assertTrue("t<b ($r)", r.t < r.b)
        // 2% span, modulo float rounding at the 1.0 edge
        assertTrue("span x ($r)", r.r - r.l >= 0.02f - 1e-6f)
    }
}
