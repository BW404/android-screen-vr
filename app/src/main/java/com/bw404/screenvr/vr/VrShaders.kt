package com.bw404.screenvr.vr

/**
 * GLSL sources. One vertex shader per program pair (2D bitmap / external OES
 * stream) plus two trivial fragment shaders. All geometry distortion happens
 * on the CPU when the mesh is built; this keeps shaders cheap (a phone render
 * loop at 90-120 Hz), which matters far more than shader elegance here.
 */
object VrShaders {

    /**
     * aPos: displaced screen position (NDC, inside the per-eye viewport).
     * aFlat: undistorted content coordinates (-1..1); uv is derived from it so
     * zoom/eye-shift stay uniform-driven and never force a mesh rebuild.
     * uTexMat: the SurfaceTexture transform matrix (identity for the 2D path).
     */
    const val VERTEX = """
        attribute vec2 aPos;
        attribute vec2 aFlat;
        uniform vec2 uUvCenter;
        uniform vec2 uUvHalf;
        uniform float uEyeSign;
        uniform float uEyeGap;
        uniform mat4 uTexMat;
        varying vec2 v_uv;
        void main() {
            gl_Position = vec4(aPos, 0.0, 1.0);
            vec2 f01 = aFlat * 0.5 + 0.5;
            f01.x += uEyeSign * uEyeGap * uUvHalf.x * 2.0;
            vec2 uvCrop = uUvCenter + (f01 - 0.5) * 2.0 * uUvHalf;
            v_uv = (uTexMat * vec4(uvCrop, 0.0, 1.0)).xy;
        }
    """

    const val FRAG_2D = """
        precision mediump float;
        uniform sampler2D uTex;
        varying vec2 v_uv;
        void main() {
            gl_FragColor = texture2D(uTex, v_uv);
        }
    """

    const val FRAG_OES = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        uniform samplerExternalOES uTex;
        varying vec2 v_uv;
        void main() {
            gl_FragColor = texture2D(uTex, v_uv);
        }
    """
}
