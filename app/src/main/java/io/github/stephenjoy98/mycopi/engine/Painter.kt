/*
 * Mycopi. Copyright (C) 2026 stephenjoy98. GPL-3.0-or-later.
 *
 * Ported from Micopi's Painter, ColorCollection and ColorUtilities (Copyright (C) 2014 Easy Target,
 * Apache License 2.0). The drawing rules are unchanged, so a contact gets the picture Micopi would have made.
 */
package io.github.stephenjoy98.mycopi.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Micopi's colours. A character picks one; every third character gets a darker shade. */
object ColorCollection {
    private val PALETTE = intArrayOf(
        0xFF00E676.toInt(), 0xFFFF9800.toInt(), 0xFFe6c484.toInt(), 0xFFCDDC39.toInt(), 0xFFf4c4ba.toInt(),
        0xFFFFA000.toInt(), 0xFFFFAB40.toInt(), 0xFF9F9F9F.toInt(), 0xFF555555.toInt(), 0xFF7C4DFF.toInt(),
        0xFF3f3c37.toInt(), 0xFF0288D1.toInt(), 0xFFD32F2F.toInt(), 0xFF29B6F6.toInt(), 0xFFFFF59D.toInt(),
        0xFFFFC107.toInt(), 0xFF7C4DFF.toInt(), 0xFFF44336.toInt(), 0xFFe6c484.toInt(), 0xFF141414.toInt(),
        0xFFFFEB3B.toInt(), 0xFF2196F3.toInt(), 0xFF777777.toInt(), 0xFFFF4081.toInt(), 0xFF536DFE.toInt(),
        0xFFC2185B.toInt(), 0xFFF57C00.toInt(), 0xFF4CAF50.toInt(), 0xFFD3D3D3.toInt(), 0xFF303F9F.toInt(),
        0xFFf0ebe5.toInt(), 0xFF3F51B5.toInt(), 0xFF03A9F4.toInt(), 0xFFAD1457.toInt(), 0xFFE64A19.toInt(),
        0xFFFFF9C4.toInt(), 0xFFFF5722.toInt(), 0xFF00796B.toInt(), 0xFF009688.toInt(), 0xFFBBDEFB.toInt(),
        0xFF80CBC4.toInt(), 0xFF524942.toInt(), 0xFF437478.toInt(), 0xFF009688.toInt(), 0xFFFF5252.toInt(),
        0xFF1976D2.toInt(),
    )

    fun color(ch: Char): Int {
        var c = ch
        // Lower-case a..z count as upper case.
        if (c in 'a'..'z') c -= 32
        val index = c.code % (PALETTE.size - 1)
        return if (c.code % 3 == 0) darkened(PALETTE[index]) else PALETTE[index]
    }

    private fun darkened(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] *= 0.8f
        return Color.HSVToColor(hsv)
    }
}

/** The three textures Micopi lays over some shapes, loaded once and kept. */
object Textures {
    @Volatile private var grain: Bitmap? = null
    @Volatile private var towel: Bitmap? = null
    @Volatile private var marble: Bitmap? = null

    @Synchronized
    fun load(context: Context) {
        if (grain != null) return
        fun open(name: String) = context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        grain = open("texture_noise.png")
        towel = open("texture_towel.png")
        marble = open("texture_marble.png")
    }

    fun bitmap(texture: Painter.Texture): Bitmap? = when (texture) {
        Painter.Texture.GRAIN -> grain
        Painter.Texture.TOWEL -> towel
        Painter.Texture.MARBLE -> marble
        Painter.Texture.NONE -> null
    }
}

/**
 * Draws Micopi's shapes on a canvas whose logical size is [imageSize] (the canvas may be scaled to a different
 * bitmap size; see [PictureFactory]).
 */
class Painter(private val canvas: Canvas, val imageSize: Int) {
    enum class Texture { NONE, GRAIN, TOWEL, MARBLE }

    private val shadowRadius = imageSize * 0.05f
    private val paint = Paint().apply {
        alpha = 255
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val shaders = HashMap<Texture, Shader>()

    private fun setShader(texture: Texture) {
        val bitmap = Textures.bitmap(texture)
        paint.shader = if (bitmap == null) null else shaders.getOrPut(texture) {
            BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
        }
    }

    private fun clearShader() {
        paint.shader = null
    }

    fun enableShadows() = paint.setShadowLayer(shadowRadius, 0f, 0f, SHADOW_COLOR)

    fun setShadowLayer(radiusScale: Float, offsetFactorX: Float, offsetFactorY: Float) {
        paint.setShadowLayer(
            shadowRadius * radiusScale,
            shadowRadius * ((offsetFactorX % 40) / 40f),
            shadowRadius * ((offsetFactorY % 40) / 40f),
            SHADOW_COLOR,
        )
    }

    fun disableShadows() = paint.clearShadowLayer()

    /** A square in a grid of [size]-sized cells, at cell ([x], [y]). */
    fun paintSquare(color: Int, texture: Texture, alpha: Int, x: Float, y: Float, size: Float) {
        val left = x * size
        val top = y * size
        paint.color = color
        paint.alpha = alpha
        canvas.drawRect(left, top, left + size, top + size, paint)
        if (texture != Texture.NONE) {
            setShader(texture)
            canvas.drawRect(left, top, left + size, top + size, paint)
            clearShader()
        }
    }

    fun paintPolygon(
        color: Int,
        texture: Texture,
        angleOffset: Float,
        numberOfEdges: Int,
        hasCurvedEdge: Boolean,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ) {
        var lastX = 0f
        var lastY = 0f
        val path = Path()
        for (edge in 1..numberOfEdges) {
            val angle = (TWO_PI * edge / numberOfEdges).toDouble()
            val x = (centerX + radius * cos(angle + angleOffset)).toFloat()
            val y = (centerY + radius * sin(angle + angleOffset)).toFloat()
            if (edge == 1) {
                path.moveTo(x, y)
                if (hasCurvedEdge) {
                    lastX = x
                    lastY = y
                }
            } else if (hasCurvedEdge && edge == 2) {
                path.quadTo((x * 2f + lastX + centerX) / 4f, (y * 2f + lastY + centerY) / 4f, x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        paint.color = color
        canvas.drawPath(path, paint)
        if (texture != Texture.NONE) {
            setShader(texture)
            canvas.drawPath(path, paint)
            clearShader()
        }
    }

    fun paintCircle(color: Int, texture: Texture, centerX: Float, centerY: Float, radius: Float) {
        paint.color = color
        canvas.drawCircle(centerX, centerY, radius, paint)
        if (texture != Texture.NONE) {
            setShader(texture)
            canvas.drawCircle(centerX, centerY, radius, paint)
            clearShader()
        }
    }

    fun paintRoundedSquare(color: Int, texture: Texture, centerX: Float, centerY: Float, width: Float) {
        paint.color = color
        val corner = width / 5f
        canvas.drawRoundRect(centerX - width, centerY - width, centerX + width, centerY + width, corner, corner, paint)
        if (texture != Texture.NONE) {
            setShader(texture)
            canvas.drawRoundRect(centerX - width, centerY - width, centerX + width, centerY + width, corner, corner, paint)
            clearShader()
        }
    }

    /** Up to four characters, centred, white in the original. */
    fun paintChars(string: String, color: Int) {
        if (string.isEmpty()) return
        val count = string.length.coerceAtMost(4)
        paint.color = color
        paint.alpha = 255
        paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        paint.textSize = (66f / sqrt(string.length.toFloat())) * (imageSize / 100f)
        paint.textAlign = Paint.Align.CENTER
        val rect = Rect()
        paint.getTextBounds(string, 0, 1, rect)
        val half = imageSize * 0.5f
        canvas.drawText(string, 0, count, half, half + (rect.bottom - rect.top) * 0.5f, paint)
    }

    private companion object {
        const val SHADOW_COLOR = 0xDD000000.toInt()
        const val TWO_PI = 2f * Math.PI.toFloat()
    }
}
