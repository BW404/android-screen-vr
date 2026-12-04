package com.bw404.screenvr.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StereoParamsTest {

    @Test
    fun `constructor clamps k values into range`() {
        val p = StereoParams(k1 = 10f, k2 = -10f, eyeGap = 5f, zoom = 0f)
        assertTrue(p.k1 <= 0.6f && p.k1 >= -0.4f)
        assertTrue(p.k2 <= 0.6f && p.k2 >= -0.4f)
        assertTrue(p.eyeGap <= 0.15f && p.eyeGap >= 0f)
        assertTrue(p.zoom <= 3.0f && p.zoom >= 0.5f)
    }

    @Test
    fun `encoded then parsed equals original`() {
        val p = StereoParams(k1 = 0.2f, k2 = -0.1f, eyeGap = 0.08f, zoom = 1.7f)
        assertEquals(p, parseStereoParams(p.encoded()))
    }

    @Test
    fun `defaults round trip`() {
        val p = StereoParams()
        assertEquals(p, parseStereoParams(p.encoded()))
    }
}
