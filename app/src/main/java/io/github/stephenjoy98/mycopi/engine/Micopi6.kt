/*
 * Mycopi. Copyright (C) 2026 stephenjoy98. GPL-3.0-or-later.
 *
 * Ported from Micopi 6.1.92's Contact (random numbers), ColorCollection, Painter, ImageFactory, MaterialGenerator,
 * BeamsGenerator and GalleryGenerator (Copyright (C) Easy Target, Apache License 2.0). The drawing rules are
 * unchanged, except that Micopi 6 used Math.random() for the ragged edge of a "broken corner", so the same contact
 * looked different every time; Mycopi draws it from the contact's own numbers, so it always looks the same.
 */
package io.github.stephenjoy98.mycopi.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Micopi 6's styles and its random numbers, which come from the contact's details. */
object Micopi6 {
    /** Micopi 6's styles in the order its settings listed them; a mix picks among the checked ones in this order. */
    val ORDER = listOf(Style.SHAPES, Style.PIXELS, Style.MATERIAL, Style.BEAMS, Style.TILES)

    /** Micopi 6's random numbers: Java's LCG seeded from the contact's details and the retry factor. */
    class Rng(private val seed: Seed, version: Int) {
        private val retry = version * Seed.RETRY_STEP
        var state = 0L
            private set

        init { reset() }

        /** Micopi 6's initSeed(). */
        fun reset() {
            // Micopi 6 used "" for a missing phone number; Micopi 4 used "047". Null e-mail/birthday print as "null".
            val phone = if (seed.phone == Seed.NO_PHONE) "" else seed.phone
            val hash = (seed.name + seed.email + phone + seed.birthday + retry).hashCode().toLong()
            state = hash * (if (retry == 0) 999 else retry).toLong()
        }

        private fun next(bits: Int): Int {
            state = (state * 25214903917L + 11L) and 0xFFFFFFFFFFFFL
            return (state ushr (48 - bits)).toInt()
        }

        fun float(): Float = next(24) / 16777216f
        fun int(bound: Int = Int.MAX_VALUE): Int = abs(next(32) % bound)
    }

    /** Which style a mix of [styles] gives this contact, the way Micopi 6 picked among its checked styles. */
    fun pick(seed: Seed, version: Int, styles: Collection<Style>): Style {
        val checked = ORDER.filter { it in styles }.ifEmpty { ORDER }
        val rng = Rng(seed, version)
        return checked[rng.int(checked.size)]
    }

    /** Micopi 6's initials: first letter, the second word's, and the last word's if there are more than two. */
    fun initials(name: String): String {
        if (name.isEmpty()) return ""
        val parts = name.split(" ").filter { it.isNotEmpty() }
        if (parts.size <= 1) return name.take(1)
        val sb = StringBuilder().append(name[0]).append(parts[1][0])
        if (parts.size > 2) sb.append(parts.last()[0])
        return sb.toString()
    }

    /**
     * Draws [style] (MATERIAL, BEAMS or TILES) for [seed] on [bitmap], composed at [logicalSize] and scaled to the
     * bitmap. [text] is what goes in the middle ("" for nothing).
     */
    fun draw(context: Context, bitmap: Bitmap, logicalSize: Int, seed: Seed, version: Int, style: Style, mix: Collection<Style>, text: String) {
        val rng = Rng(seed, version)
        val background = color(rng.int())
        rng.reset()
        val canvas = Canvas(bitmap)
        canvas.scale(bitmap.width / logicalSize.toFloat(), bitmap.height / logicalSize.toFloat())
        canvas.drawColor(background)
        val painter = Painter6(context, canvas, logicalSize, color(2))
        // Micopi 6 picks the style first, even when only one is checked, so the numbers after it line up.
        val styles = if (style == Style.MIX) ORDER.filter { it in mix }.ifEmpty { ORDER } else listOf(style)
        when (styles[rng.int(styles.size)]) {
            Style.BEAMS -> {
                beams(painter, rng)
                if (rng.float() > 0.5f) mirror(bitmap)
            }
            Style.TILES -> tiles(painter, rng)
            else -> material(painter, rng)
        }
        if (text.isNotEmpty()) painter.paintChars(text, Color6.WHITE)
    }

    private fun material(painter: Painter6, rng: Rng) {
        painter.setStyle(Paint.Style.FILL)
        painter.enableShadows()
        val unit = (painter.imageSize / 4).toFloat()
        val count = rng.int(5) + 5
        painter.rotate(rng.float() * 90f)
        val edges = java.util.Random(rng.state)
        for (i in 1..count) {
            val r2 = (rng.int(2) + 1).toFloat()
            val r3 = (rng.int(4) + 1).toFloat()
            val r4 = (rng.int(4) + 1).toFloat()
            val color = color(rng.int(16))
            val texture = if (rng.int(10) < 2) 0 else rng.int()
            if (rng.int(10) > 2) {
                val radius = rng.float() * 3f + 1f
                val dx = rng.float() * 3f + 1f
                val dy = rng.float() * 3f + 1f
                painter.setShadowLayer(radius, dx, dy)
            }
            val kind = rng.int(20)
            when {
                kind < 5 -> painter.paintCircle(color, texture, r3 * unit, r4 * unit, unit * r2)
                kind < 7 -> painter.paintBrokenCorner(color, texture, rng.int(4), edges)
                else -> painter.paintPolygon(color, texture, if (kind < 10) 3 else 4, unit * r3, unit * r4, unit * r2)
            }
        }
        painter.disableShadows()
        painter.restore()
    }

    private fun beams(painter: Painter6, rng: Rng) {
        painter.setStyle(Paint.Style.STROKE)
        painter.disableShadows()
        val size = painter.imageSize.toFloat()
        val offset = -size * 0.1f
        val spread = size * 0.5f
        val minSide = size * 0.3f
        val sideRange = size * 0.8f
        val pivot = size * 0.33f
        val count = rng.int(6) + 4
        repeat(count) {
            painter.rotate(rng.int(45).toFloat(), pivot, pivot)
            val color = color(rng.int(128))
            val texture = if (rng.int(10) > 5) 0 else rng.int(128)
            val x = rng.float() * spread + offset
            val y = rng.float() * spread + offset
            val side = rng.float() * sideRange + minSide
            painter.paintSquare(color, texture, x, y, side)
            painter.restore()
        }
    }

    private fun tiles(painter: Painter6, rng: Rng) {
        painter.disableShadows()
        val perRow = rng.int(7) + 2
        val grid = perRow * 5 + 1
        val unit = painter.imageSize.toFloat() / grid
        val side = 4f * unit
        var a = 1
        while (a < grid) {
            var b = 1
            while (b < grid) {
                val color = color(rng.int(128))
                painter.paintSquare(color, rng.int(128), a * unit, b * unit, side)
                b += 5
            }
            a += 5
        }
    }

    /** Micopi 6's mirror: the left half copied onto the right, then the top half onto the bottom. */
    private fun mirror(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val width = w - 1
        val height = h - 1
        val half = (width * 0.5).toInt()
        for (x in 0 until half) for (y in 0 until height) px[y * w + (width - x)] = px[y * w + x]
        for (x in 0 until width) for (y in 0 until half) px[(height - y) * w + x] = px[y * w + x]
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** Micopi 6's palette. Like Micopi 6, the last entry is never picked. */
    fun color(i: Int): Int = PALETTE[i % (PALETTE.size - 1)]

    private val PALETTE = intArrayOf(
        -24576, -16121, -1683200, -37120, -12434878, -14606047, -10395295, -9079435, -7508381, -10665929, -16611119,
        -16615491, -16739862, -4941, -10453621, -9920712, -765666, -4246004, -7617718, -2298424, -16121, -16611119,
        -16537100, -4987396, -11751600, -14983648, -13407970, -11171025, -8227049, -16738680, -16746133, -5054501,
        -49023, -24576, -16121, -4941, -3285959, -15108398, -14575885, -4464901, -43230, -13615201, -12627531,
        -3814679, 1355139817, -16728876, -13070788, -13730510, -11751600, -3610935, -8630785, -24576, -16121,
        -13558894, -16750244, -16757440, -1023342, -749647, -1499549, -16752540, -4560696, -5552196, -2080517,
        -2817799, -2818048, -3862174, -16689253, -10158118, -4941, -16537100, -278483, -5317, -256, -1114303, -5317,
        -5317, -141259, -2659, -1596, -43230, -9920712, -6982195, -5005861, -5011201, -7561473, -3814679, -9823334,
        -7617718, -2298424, -44462, -1684967, -43230, -13124, -7860657, -11922292, -3285959, -689152, -26624, -8014,
        -49023, -16738393, -16728876, -4776932, -5051406, -43230, -13615201, -12627531, -6313766, -14776091,
        -15906911, -12345273, -44462, -9079435, -1, -4342339, -16777216, -16777216, -16777216, -16777216,
    )
}

private object Color6 {
    const val WHITE = -1
}

/** Micopi 6's textures (assets/m6), decoded once. Numbers 4 and 11 never shipped, so those shapes stay plain. */
private object Textures6 {
    private val cache = HashMap<Int, Bitmap?>()

    @Synchronized
    fun get(context: Context, n: Int): Bitmap? = cache.getOrPut(n) {
        runCatching { context.assets.open("m6/texture_$n.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()
    }
}

/** Micopi 6's Painter: one Paint whose colour, shader and shadow carry over from shape to shape, as they did there. */
private class Painter6(private val context: Context, private val canvas: Canvas, val imageSize: Int, private val lightColor: Int) {
    private val shadowRadius = imageSize * 0.005f
    private var hasShadows = false
    private val paint = Paint().apply {
        alpha = 255
        strokeWidth = imageSize / 25f
        strokeCap = Paint.Cap.BUTT
        isAntiAlias = true
    }

    private fun clearShader() {
        paint.colorFilter = null
        paint.shader = null
        paint.alpha = 255
    }

    private fun paintPath(color: Int, texture: Int, path: Path) {
        paint.color = color
        canvas.drawPath(path, paint)
        if (texture > 0) {
            setShader(texture, color)
            canvas.drawPath(path, paint)
            clearShader()
        }
    }

    private fun setShader(texture: Int, color: Int) {
        val bitmap = Textures6.get(context, texture % 18 + 1)
        if (bitmap == null) {
            paint.color = color
            clearShader()
            return
        }
        paint.clearShadowLayer()
        paint.shader = BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
        paint.colorFilter = LightingColorFilter(lightColor, color)
        paint.alpha = 200
    }

    fun disableShadows() {
        if (hasShadows) {
            paint.clearShadowLayer()
            hasShadows = false
        }
        clearShader()
    }

    fun enableShadows() {
        paint.setShadowLayer(shadowRadius, 0f, 0f, SHADOW_COLOR)
        hasShadows = true
    }

    fun setShadowLayer(radius: Float, dx: Float, dy: Float) {
        paint.setShadowLayer(radius * shadowRadius, dx * shadowRadius, dy * shadowRadius, SHADOW_COLOR)
        hasShadows = true
    }

    fun setStyle(style: Paint.Style) { paint.style = style }

    fun rotate(degrees: Float, px: Float = imageSize / 2f, py: Float = imageSize / 2f) {
        canvas.save()
        canvas.rotate(degrees, px, py)
    }

    fun restore() = canvas.restore()

    /** A ragged diagonal cut across a corner. [edges] stands in for Micopi 6's Math.random(). */
    fun paintBrokenCorner(color: Int, texture: Int, corner: Int, edges: java.util.Random) {
        val path = Path()
        val extent = imageSize * 1.1f
        val c = corner % 4
        val step = imageSize / 192f
        val dy: Float
        val startY: Float
        if (c == 1 || c == 2) { dy = step; startY = 0f } else { dy = -step; startY = extent }
        path.moveTo(0f, startY)
        var x = 0f
        var y = startY
        while (x <= extent && y <= extent && y >= 0f) {
            x = (x + edges.nextDouble() * step).toFloat()
            y = (y + edges.nextDouble() * dy).toFloat()
            path.lineTo(x, y)
        }
        path.lineTo(if (c == 0 || c == 2) 0f else extent, if (c == 0 || c == 1) 0f else extent)
        path.close()
        enableShadows()
        paintPath(color, texture, path)
    }

    fun paintCircle(color: Int, texture: Int, x: Float, y: Float, r: Float) {
        enableShadows()
        if (texture <= 0) {
            paint.color = color
            canvas.drawCircle(x, y, r, paint)
        } else {
            // Micopi 6 drew the base circle in whatever colour the paint already had.
            canvas.drawCircle(x, y, r, paint)
            setShader(texture, color)
            canvas.drawCircle(x, y, r, paint)
            clearShader()
        }
    }

    fun paintPolygon(color: Int, texture: Int, edges: Int, x: Float, y: Float, r: Float) {
        val path = Path()
        for (i in 1..edges) {
            val a = (i * TWO_PI / edges).toDouble()
            val px = (x + cos(a) * r).toFloat()
            val py = (y + r * sin(a)).toFloat()
            if (i == 1) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        paintPath(color, texture, path)
    }

    fun paintSquare(color: Int, texture: Int, x: Float, y: Float, side: Float) {
        if (texture <= 0) {
            paint.color = color
            canvas.drawRect(x, y, x + side, y + side, paint)
        } else {
            setShader(texture, color)
            canvas.drawRect(x, y, x + side, y + side, paint)
            clearShader()
        }
    }

    fun paintChars(text: String, color: Int) {
        if (text.isEmpty()) return
        val count = text.length.coerceAtMost(4)
        enableShadows()
        clearShader()
        paint.color = color
        paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        paint.textSize = (66f / sqrt(text.length.toFloat())) * (imageSize / 100f)
        paint.textAlign = Paint.Align.CENTER
        paint.style = Paint.Style.FILL
        val rect = Rect()
        paint.getTextBounds(text, 0, 1, rect)
        val half = imageSize * 0.5f
        canvas.drawText(text, 0, count, half, half + (rect.bottom - rect.top) * 0.5f, paint)
    }

    private companion object {
        const val SHADOW_COLOR = 0x60000000
        const val TWO_PI = 6.2831855f
    }
}
