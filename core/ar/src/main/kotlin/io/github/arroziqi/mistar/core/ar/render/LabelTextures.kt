package io.github.arroziqi.mistar.core.ar.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.ceil

/**
 * Text labels rendered once into textures and reused while their text stays the same.
 *
 * A pill-shaped background and the text are drawn with Android's Canvas into a bitmap, which is
 * uploaded as a GL texture. A small LRU keeps recent labels; the live label changes every few
 * frames while aiming, which is cheap at this size.
 */
internal class LabelTextures(private val maxEntries: Int = 48) {

    class Label(val textureId: Int, val width: Int, val height: Int)

    private val cache = object : LinkedHashMap<String, Label>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Label>): Boolean {
            if (size <= maxEntries) return false
            GLES20.glDeleteTextures(1, intArrayOf(eldest.value.textureId), 0)
            return true
        }
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val background = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Forgets every texture without deleting it: call when the GL context was recreated. */
    fun reset() = cache.clear()

    fun get(text: String, live: Boolean, style: OverlayStyle, density: Float): Label {
        val key = "$live|$text"
        cache[key]?.let { return it }

        paint.textSize = style.labelTextSp * density
        paint.color = if (live) style.ink else style.paper
        background.color = if (live) style.accent else (style.ink and 0x00FFFFFF) or (0xD9 shl 24)
        val padH = 8f * density
        val padV = 4f * density
        val metrics = paint.fontMetrics
        val width = ceil(paint.measureText(text) + padH * 2).toInt()
        val height = ceil(metrics.descent - metrics.ascent + padV * 2).toInt()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), height / 2f, height / 2f, background)
            drawText(text, padH, padV - metrics.ascent, paint)
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()

        return Label(ids[0], width, height).also { cache[key] = it }
    }
}
