package com.bw404.screenvr.core

/**
 * Barrel-distortion mapping used to cancel the optical pincushion of the VR
 * box lenses. `distort(r) = r * (1 + k1*r^2 + k2*r^4)`. The inverse has no
 * closed form, so it is found by bisection on the monotone-over-[0,1]
 * function f(r) = distort(r) - target; non-monotone or out-of-range inputs
 * clamp r into [0, 1].
 */
object DistortionMapper {
    const val BISECTION_STEPS = 40

    fun distort(r: Float, k1: Float, k2: Float): Float {
        val r2 = r * r
        return r * (1f + k1 * r2 + k2 * r2 * r2)
    }

    fun distortInverse(target: Float, k1: Float, k2: Float): Float {
        var lo = 0f
        var hi = 1f
        repeat(BISECTION_STEPS) {
            val mid = 0.5f * (lo + hi)
            if (distort(mid, k1, k2) < target) lo = mid else hi = mid
        }
        return 0.5f * (lo + hi)
    }
}
