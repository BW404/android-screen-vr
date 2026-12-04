package com.bw404.screenvr.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupRegionTest {

    @Test
    fun `clamped fixes inverted and out of range rect`() {
        // l=0.9 > r=0.2, t=0.1 > b=0.05 -> must swap and clamp into 0..1
        val rect = PopupRegion(0.9f, 0.1f, 0.2f, 0.05f).clamped()
        assertTrue("l<r violated: $rect", rect.l < rect.r)
        assertTrue("t<b violated: $rect", rect.t < rect.b)
        for (v in listOf(rect.l, rect.t, rect.r, rect.b)) {
            assertTrue("out of 0..1: $v", v >= 0f && v <= 1f)
        }
    }

    @Test
    fun `clamped enforces minimum span`() {
        val rect = PopupRegion(0.4f, 0.4f, 0.41f, 0.405f).clamped()
        assertTrue("span x too small: $rect", rect.r - rect.l >= 0.02f)
        assertTrue("span y too small: $rect", rect.b - rect.t >= 0.02f)
    }

    @Test
    fun `glsl uv rect flips vertical axis`() {
        val rect = PopupRegion(0.1f, 0.2f, 0.3f, 0.4f)
        val uv = rect.asGLSL_uvRect()
        // Screen top (t=0.2) becomes GL texture max-v after v-flip
        assertEquals(0.1f, uv[0], 1e-6f)
        assertEquals(1f - 0.4f, uv[1], 1e-6f)
        assertEquals(0.3f, uv[2], 1e-6f)
        assertEquals(1f - 0.2f, uv[3], 1e-6f)
    }

    @Test
    fun `encoded then parsed equals original`() {
        val rect = PopupRegion(0.1f, 0.22f, 0.85f, 0.9f)
        assertEquals(rect, parsePopupRegion(rect.encoded()))
    }
}
