package io.github.tavantuan24.asalife.wallpaper

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import io.github.tavantuan24.asalife.live2d.AsaLive2DModel
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Asa's bedroom from Home, centre-cropped behind her and dimmed like Home's dark theme
 * so the white lock-screen clock stays readable. GL state lives on the render thread.
 */
internal class WallpaperBackdrop(private val assets: AssetManager) {
    private val room: Bitmap? by lazy { loadRoom(assets) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val quad = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program = 0
    private var texture = 0

    /** Clears the bound surface and draws the room; the Live2D model draws on top. */
    fun drawGl(width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        AsaLive2DModel.clearWallpaperBackground()
        val image = room ?: return
        if (program == 0) setUp(image)
        val crop = cropUv(image.width, image.height, width, height)
        quad.clear()
        // x, y, u, v for a triangle strip; v = 0 is the top of the bitmap.
        quad.put(floatArrayOf(
            -1f, -1f, crop[0], crop[3],
            1f, -1f, crop[2], crop[3],
            -1f, 1f, crop[0], crop[1],
            1f, 1f, crop[2], crop[1],
        ))
        GLES20.glUseProgram(program)
        // Cubism may leave its own buffers and blending bound from the last frame.
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        val position = GLES20.glGetAttribLocation(program, "aPos")
        val uv = GLES20.glGetAttribLocation(program, "aUv")
        quad.position(0)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 16, quad)
        quad.position(2)
        GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, 16, quad)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(uv)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(uv)
    }

    /** The same room for the Canvas still fallback. */
    fun drawCanvas(canvas: Canvas) {
        canvas.drawColor(AsaLive2DModel.WALLPAPER_BACKGROUND_COLOR)
        val image = room ?: return
        val crop = cropUv(image.width, image.height, canvas.width, canvas.height)
        val source = Rect(
            (crop[0] * image.width).toInt(), (crop[1] * image.height).toInt(),
            (crop[2] * image.width).toInt(), (crop[3] * image.height).toInt(),
        )
        canvas.drawBitmap(image, source, Rect(0, 0, canvas.width, canvas.height), paint)
        canvas.drawColor(SCRIM_COLOR)
    }

    /** Called after the EGL context is destroyed, which already freed the program and texture. */
    fun forgetGl() {
        program = 0
        texture = 0
    }

    private fun setUp(image: Bitmap) {
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, VERTEX))
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
        GLES20.glLinkProgram(program)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, image, 0)
        AsaLive2DModel.throwIfOutOfMemory("wallpaper room upload")
    }

    private fun shader(type: Int, source: String): Int = GLES20.glCreateShader(type).also {
        GLES20.glShaderSource(it, source)
        GLES20.glCompileShader(it)
    }

    internal companion object {
        /** Where Compose packs the shared `room_bedroom_empty` drawable inside the APK. */
        const val ROOM_ASSET = "composeResources/io.github.tavantuan24.asalife.resources/drawable/room_bedroom_empty.webp"
        private const val DIM = 0.68f
        private const val SCRIM_COLOR = 0x52000000

        private const val VERTEX = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() { vUv = aUv; gl_Position = vec4(aPos, 0.0, 1.0); }
        """
        private const val FRAGMENT = """
            precision mediump float;
            varying vec2 vUv;
            uniform sampler2D uTex;
            void main() { gl_FragColor = vec4(texture2D(uTex, vUv).rgb * $DIM, 1.0); }
        """

        fun loadRoom(assets: AssetManager): Bitmap? = try {
            assets.open(ROOM_ASSET).use(BitmapFactory::decodeStream)
        } catch (error: IOException) {
            Log.w("AsaWallpaper", "Room backdrop is missing", error)
            null
        }

        /** Centre-crop of an image onto a surface, as [left, top, right, bottom] in 0..1. */
        fun cropUv(imageWidth: Int, imageHeight: Int, width: Int, height: Int): FloatArray {
            val imageAspect = imageWidth.toFloat() / imageHeight
            val surfaceAspect = width.toFloat() / height
            return if (surfaceAspect < imageAspect) {
                val margin = (1f - surfaceAspect / imageAspect) / 2f
                floatArrayOf(margin, 0f, 1f - margin, 1f)
            } else {
                val margin = (1f - imageAspect / surfaceAspect) / 2f
                floatArrayOf(0f, margin, 1f, 1f - margin)
            }
        }
    }
}
