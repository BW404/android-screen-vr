package com.bw404.screenvr.vr

import android.content.Context
import android.opengl.GLSurfaceView

/** GLSurfaceView without type parameters noise; exists so VrActivity stays readable. */
class GLSurfaceViewProxy(context: Context) : GLSurfaceView(context)
