package com.bw404.screenvr.vr

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import com.bw404.screenvr.core.StereoParams
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * The stereo engine. Draws the same content once per eye through a CPU-warped
 * mesh that pre-compensates the lenses' pincushion: flat-corner coordinates
 * are pushed outward by (1 + k1*r^2 + k2*r^4), normalized so the mesh's
 * corners land exactly on the eye viewport's corners.
 *
 * Two texture paths share the mesh: an external-OES SurfaceTexture fed by a
 * video decoder (VR Screen mode) or the screen capture (Pop-up mode), and a
 * plain 2D bitmap (photos, and the built-in test pattern). Whichever was
 * loaded last is drawn.
 */
class StereoRenderer : GLSurfaceView.Renderer {

    interface Listener {
        /** Called on the GL thread once the shared SurfaceTexture exists. */
        fun onTextureReady(surfaceTexture: SurfaceTexture)
    }

    var listener: Listener? = null

    /** Latest params; applied on the GL thread before the next frame. */
    @Volatile var params: StereoParams = StereoParams()
        set(value) {
            field = value
            meshDirty = true
        }

    /** Source crop region as a normalized uv rect (GL-space, v flipped). */
    @Volatile var sourceUvRect: FloatArray = floatArrayOf(0f, 0f, 1f, 1f)
        set(value) {
            field = value
            meshDirty = true
        }

    private var prog2D = 0
    private var progOES = 0
    private var meshVbo = 0
    private var idxVbo = 0
    private var meshIndexCount = 0
    private var bitmapTex = 0
    private var oesTex = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var lastTimestamp = Long.MIN_VALUE

    @Volatile private var drawOes = false
    @Volatile private var bitmapWidth = 0
    @Volatile private var bitmapHeight = 0
    @Volatile private var streamWidth = 1080
    @Volatile private var streamHeight = 2400
    @Volatile private var viewWidth = 0
    @Volatile private var viewHeight = 0
    @Volatile private var meshDirty = true

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog2D = buildProgram(VrShaders.VERTEX, VrShaders.FRAG_2D)
        progOES = buildProgram(VrShaders.VERTEX, VrShaders.FRAG_OES)
        bitmapTex = genTexture(GLES30.GL_TEXTURE_2D)
        oesTex = genTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        uploadTestPattern()
        val st = SurfaceTexture(oesTex)
        surfaceTexture = st
        listener?.onTextureReady(st)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width
        viewHeight = height
    }

    override fun onDrawFrame(gl: GL10?) {
        val p = params
        if (meshDirty) {
            rebuildMesh(p)
            meshDirty = false
        }
        if (drawOes) {
            surfaceTexture?.takeIf { !it.isReleased }?.let { st ->
                val ts = st.timestamp
                if (ts != lastTimestamp && ts != 0L) {
                    lastTimestamp = ts
                    st.updateTexImage()
                }
            }
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        val (u0, v0, u1, v1) = sourceUvRect
        for (eye in 0..1) {
            val halfW = viewWidth / 2
            GLES30.glViewport(if (eye == 0) 0 else halfW, 0, halfW, viewHeight)
            val program = if (drawOes) progOES else prog2D
            GLES30.glUseProgram(program)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            if (drawOes) {
                GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
            } else {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bitmapTex)
            }
            setUniforms(program, p, u0, v0, u1, v1, if (eye == 0) -1f else +1f)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, meshVbo)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxVbo)
            val posLoc = GLES30.glGetAttribLocation(program, "aPos")
            val flatLoc = GLES30.glGetAttribLocation(program, "aFlat")
            GLES30.glEnableVertexAttribArray(posLoc)
            GLES30.glVertexAttribPointer(posLoc, 2, GLES30.GL_FLOAT, false, 16, 0)
            GLES30.glEnableVertexAttribArray(flatLoc)
            GLES30.glVertexAttribPointer(flatLoc, 2, GLES30.GL_FLOAT, false, 16, 8)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, meshIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
            GLES30.glDisableVertexAttribArray(posLoc)
            GLES30.glDisableVertexAttribArray(flatLoc)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        }
    }

    /** Switches to the external texture path; stream buffers set via [setStreamSize]. */
    fun enableStream() {
        drawOes = true
    }

    /** Declares the OES stream size (used for the contain-fit). Call from a GL-queueEvent. */
    fun setStreamSize(width: Int, height: Int) {
        streamWidth = width
        streamHeight = height
    }

    /** Uploads and draws a bitmap. GL-thread only (caller: glSurfaceView.queueEvent). */
    fun showBitmap(bmp: Bitmap) {
        bitmapWidth = bmp.width
        bitmapHeight = bmp.height
        drawOes = false
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bitmapTex)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
    }

    private fun setUniforms(
        program: Int, p: StereoParams,
        u0: Float, v0: Float, u1: Float, v1: Float,
        eyeSign: Float,
    ) {
        val tw: Int
        val th: Int
        if (drawOes) {
            tw = streamWidth; th = streamHeight
        } else {
            tw = bitmapWidth; th = bitmapHeight
        }
        val srcW = (u1 - u0) * tw
        val srcH = (v1 - v0) * th
        val contentAspect = if (srcH > 0) srcW / srcH else 1f
        val viewAspect = if (viewHeight > 0) (viewWidth / 2f) / viewHeight else 1f
        var hx = 0.5f
        var hy = 0.5f
        if (contentAspect > 0 && contentAspect > viewAspect) hy = hx * (viewAspect / contentAspect)
        else if (contentAspect > 0) hx = hy * (contentAspect / viewAspect)
        val zoomInv = 1f / p.zoom.coerceAtLeast(0.1f)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uUvCenter"), (u0 + u1) / 2f, (v0 + v1) / 2f)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(program, "uUvHalf"), hx * zoomInv, hy * zoomInv)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uEyeSign"), eyeSign)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uEyeGap"), p.eyeGap)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTex"), 0)
    }

    /** Builds the warped grid: vertices displaced by (1+k1 r^2+k2 r^4)/g(corner). */
    private fun rebuildMesh(p: StereoParams) {
        val g = 8
        val vertCount = (g + 1) * (g + 1)
        val pos = FloatArray(vertCount * 2)
        val flat = FloatArray(vertCount * 2)
        val gCorner = 1f + p.k1 * 2f + p.k2 * 4f // distortion factor at len=sqrt(2)
        var i = 0
        for (iy in 0..g) {
            for (ix in 0..g) {
                val fx = (ix.toFloat() / g) * 2f - 1f
                val fy = (iy.toFloat() / g) * 2f - 1f
                val r2 = fx * fx + fy * fy
                val gg = (1f + p.k1 * r2 + p.k2 * r2 * r2) / gCorner
                pos[i * 2] = fx * gg
                pos[i * 2 + 1] = fy * gg
                flat[i * 2] = fx
                flat[i * 2 + 1] = fy
                i++
            }
        }
        val idx = ShortArray(g * g * 6)
        var ii = 0
        for (iy in 0 until g) {
            for (ix in 0 until g) {
                val a = (iy * (g + 1) + ix).toShort()
                idx[ii++] = a
                idx[ii++] = (a.toInt() + 1).toShort()
                idx[ii++] = (a.toInt() + g + 2).toShort()
                idx[ii++] = a
                idx[ii++] = (a.toInt() + g + 2).toShort()
                idx[ii++] = (a.toInt() + g + 1).toShort()
            }
        }
        meshIndexCount = idx.size
        if (meshVbo == 0) {
            val vbos = IntArray(2)
            GLES30.glGenBuffers(2, vbos, 0)
            meshVbo = vbos[0]
            idxVbo = vbos[1]
        }
        val posData = floatBuffer(pos)
        val flatData = floatBuffer(flat)
        val idxData = ByteBuffer.allocateDirect(idx.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        idxData.put(idx); idxData.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, meshVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, (pos.size + flat.size) * 4, null, GLES30.GL_STATIC_DRAW)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, pos.size * 4, posData)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, pos.size * 4, flat.size * 4, flatData)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxVbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idx.size * 2, idxData, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun floatBuffer(values: FloatArray) =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            .also { it.put(values); it.position(0) }

    /** Black/white checkerboard with colored cross-hairs: distortion errors show immediately. */
    private fun uploadTestPattern() {
        val size = 512
        val cell = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                var color = if (((x / cell) + (y / cell)) % 2 == 0) 0xFFDDDDDD.toInt() else 0xFF222222.toInt()
                if (y in size / 2 - 2..size / 2 + 2) color = 0xFFFF2222.toInt()   // horizontal (red)
                if (x in size / 2 - 2..size / 2 + 2) color = 0xFF22FF22.toInt()   // vertical (green)
                if (x < 4 || x > size - 5 || y < 4 || y > size - 5) color = 0xFF2255FF.toInt() // border (blue)
                pixels[y * size + x] = color
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        showBitmap(bmp)
        bmp.recycle()
    }

    private fun genTexture(target: Int): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(target, ids[0])
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun buildProgram(vertex: String, fragment: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "shader link failed: " + GLES30.glGetProgramInfoLog(program) }
        return program
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source.trimIndent())
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "shader compile failed: " + GLES30.glGetShaderInfoLog(shader) }
        return shader
    }
}
