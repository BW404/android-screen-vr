package com.bw404.screenvr.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DistortionMapperTest {

    @Test
    fun `distort at radius zero is zero`() {
        assertEquals(0f, DistortionMapper.distort(0f, 0.15f, 0.15f), 1e-6f)
    }

    @Test
    fun `zero coefficients are identity`() {
        for (r in listOf(0.1f, 0.5f, 1.0f)) {
            assertEquals(r, DistortionMapper.distort(r, 0f, 0f), 1e-6f)
            assertEquals(r, DistortionMapper.distortInverse(r, 0f, 0f), 1e-6f)
        }
    }

    @Test
    fun `round trip distort then inverse returns original at defaults`() {
        for (x in listOf(0.1f, 0.25f, 0.5f, 0.75f, 0.9f)) {
            val back = DistortionMapper.distortInverse(DistortionMapper.distort(x, 0.15f, 0.15f), 0.15f, 0.15f)
            assertTrue("x=$x back=$back", abs(back - x) < 1e-4f)
        }
    }

    @Test
    fun `inverse stays in bounds for extreme coefficients and targets`() {
        for (target in listOf(-0.5f, 1.7f)) {
            val r = DistortionMapper.distortInverse(target, -0.4f, 0.6f)
            assertTrue("target=$target r=$r", r >= 0f && r <= 1f)
        }
    }

    @Test
    fun `inverse of a target above the max maps to radius 1`() {
        val max = DistortionMapper.distort(1f, 0.15f, 0.15f)
        val r = DistortionMapper.distortInverse(max + 0.5f, 0.15f, 0.15f)
        assertEquals(1f, r, 1e-3f)
    }
}
