package com.bw404.screenvr.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.util.Size

/**
 * Feeds local media into the stereo renderer's shared SurfaceTexture:
 * video via MediaPlayer/OES textures, photos as decoded bitmaps the caller
 * uploads through SurfaceView.queueEvent { renderer.showBitmap(...) }.
 */
class MediaBridge(private val surfaceTexture: SurfaceTexture) {

    private var player: MediaPlayer? = null

    /** Starts looping playback onto the SurfaceTexture. @return video size for the contain-fit. */
    fun playVideo(context: Context, uri: Uri): Size {
        release()
        val p = MediaPlayer.create(context, uri)
            ?: throw IllegalStateException("cannot open video: $uri")
        p.setSurface(android.view.Surface(surfaceTexture))
        p.isLooping = true
        p.start()
        player = p
        return Size(p.videoWidth, p.videoHeight)
    }

    fun pause() {
        player?.takeIf { it.isPlaying }?.pause()
    }

    fun resume() {
        player?.let { if (!it.isPlaying) it.start() }
    }

    fun isPlaying(): Boolean = player?.isPlaying == true

    /**
     * Decodes an image to a GL-safe size; caller uploads it via
     * renderer.showBitmap on the GL thread.
     * @return bitmap dimensions for the contain-fit.
     */
    fun decodeImage(context: Context, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IllegalStateException("cannot open image: $uri")
        // cap long edge so a 100MP photo doesn't blow past GL limits / memory
        var sample = 1
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        while (longEdge / sample > 4096) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: throw IllegalStateException("cannot decode image: $uri")
    }

    fun release() {
        player?.let { it.stop(); it.release() }
        player = null
    }
}
