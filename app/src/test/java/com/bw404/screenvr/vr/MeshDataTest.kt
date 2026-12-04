package com.bw404.screenvr.vr

import com.bw404.screenvr.core.StereoParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the interleaved mesh layout the GL renderer binds with stride=16
 * (vertex k = floats [4k..4k+3] = px, py, fx, fy) and the corner-pinning
 * warp normalization. Guards against the block-upload / interleaved-pointer
 * mismatch found in review.
 */
class MeshDataTest {

    @Test
    fun `interleave layout matches stride-16 binding`() {
        val mesh = meshData(StereoParams(), grid = 4)
        assertEquals(25 * 4, mesh.interleaved.size)
        assertEquals(25 * 4, mesh.vertexCount * 4)
        // flat coordinates live at offsets 4k+2, 4k+3 within each vertex
        val flatAt = { k: Int, axis: Int -> mesh.interleaved[k * 4 + 2 + axis] }
        val first = meshDataCorner(mesh, 0)
        // vertex 0 is (ix=0, iy=0) -> flat (-1,-1)
        assertEquals(-1f, flatAt(0, 0), 1e-6f)
        assertEquals(-1f, flatAt(0, 1), 1e-6f)
        // vertex 1 is (ix=1, iy=0) -> flat x = -1 + 2/4
        assertEquals(-0.5f, flatAt(1, 0), 1e-6f)
    }

    private fun meshDataCorner(mesh: MeshData, vertex: Int): FloatArray =
        floatArrayOf(mesh.interleaved[vertex * 4], mesh.interleaved[vertex * 4 + 1])

    @Test
    fun `corners are pinned to the viewport corners`() {
        val mesh = meshData(StereoParams(k1 = 0.3f, k2 = 0.1f), grid = 4)
        // corner vertices: pos == flat (displacement factor 1.0 at r=sqrt(2))
        val corners = listOf(0, 4, 20, 24)
        for (k in corners) {
            val px = mesh.interleaved[k * 4]
            val py = mesh.interleaved[k * 4 + 1]
            val fx = mesh.interleaved[k * 4 + 2]
            val fy = mesh.interleaved[k * 4 + 3]
            assertEquals("corner $k x", fx, px, 1e-6f)
            assertEquals("corner $k y", fy, py, 1e-6f)
        }
    }

    @Test
    fun `edge midpoint displaced by expected factor`() {
        // vertex 2 = (ix=2, iy=0): flat (0,-1), r=1, g=(1+k1+k2)/gCorner
        val p = StereoParams(k1 = 0.15f, k2 = 0.15f)
        val mesh = meshData(p, grid = 4)
        val expectedG = (1f + p.k1 + p.k2) / (1f + p.k1 * 2f + p.k2 * 4f)
        assertEquals(0f, mesh.interleaved[2 * 4], 1e-6f)
        assertEquals(-expectedG, mesh.interleaved[2 * 4 + 1], 1e-5f)
    }

    @Test
    fun `center vertex stays put`() {
        val mesh = meshData(StereoParams(k1 = 0.3f, k2 = 0.2f), grid = 4)
        val cx = 12 // (ix=2, iy=2)
        assertEquals(0f, mesh.interleaved[cx * 4], 1e-7f)
        assertEquals(0f, mesh.interleaved[cx * 4 + 1], 1e-7f)
    }

    @Test
    fun `index buffer covers all quads`() {
        val mesh = meshData(StereoParams(), grid = 4)
        assertEquals(4 * 4 * 6, mesh.indexCount)
        for (i in mesh.indices) assertTrue(i in 0 until mesh.vertexCount)
    }
}
