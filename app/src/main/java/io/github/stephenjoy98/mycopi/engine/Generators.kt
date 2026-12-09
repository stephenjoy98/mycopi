/*
 * Mycopi. Copyright (C) 2026 stephenjoy98. GPL-3.0-or-later.
 *
 * Ported from Micopi's PlatesGenerator, PixelGenerator and ImageFactory (Copyright (C) 2014 Easy Target,
 * Apache License 2.0). The drawing rules are unchanged.
 */
package io.github.stephenjoy98.mycopi.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import java.math.BigInteger
import java.security.MessageDigest

/**
 * Which pattern to draw. AUTO lets the contact's data choose between Shapes and Pixels, as Micopi 4 did. SHAPES and
 * PIXELS are Micopi 4's; MATERIAL, BEAMS and TILES are Micopi 6's. MIX picks one of the styles checked in Settings
 * for each contact, the way Micopi 6 did.
 */
enum class Style { AUTO, SHAPES, PIXELS, MATERIAL, BEAMS, TILES, MIX }

/** What goes in the middle of the picture: nothing, the first letter, or initials (up to three, as in Micopi 6). */
enum class Letters { NONE, FIRST, INITIALS }

/**
 * What a picture is made from: the contact's details, exactly as Micopi combined them, so a contact gets the same
 * picture Micopi would have given it. [version] counts "Another one" taps (Micopi's retry factor in steps of 9).
 */
data class Seed(
    val name: String,
    val email: String?,
    val phone: String,
    val birthday: String?,
) {
    /** Micopi's MD5 string for this seed at [version]: hex without leading zeros, padded with the name. */
    fun md5(version: Int): String {
        // Java string concatenation writes null as "null"; Micopi relied on that.
        val combined = name + email + phone + birthday + (version * RETRY_STEP)
        val bytes = combined.toByteArray(Charsets.ISO_8859_1)
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        var s = BigInteger(1, digest).toString(16)
        while (s.length < 32) s += name
        return s
    }

    /** The first word of the name, as Micopi split it. */
    val firstWord: String get() = if (name.isEmpty()) " " else name.split(" ").first()

    companion object {
        /** Micopi stepped its retry factor by 9 per "Another one". */
        const val RETRY_STEP = 9

        /** Micopi's stand-in when a contact has no phone number. */
        const val NO_PHONE = "047"
    }
}

/** Options for one picture. */
data class PictureOptions(
    val style: Style = Style.AUTO,
    val letters: Letters = Letters.FIRST,
    val size: Int = 1080,
    /** The styles a [Style.MIX] picks from. */
    val mix: Set<Style> = Micopi6.ORDER.toSet(),
)

object PictureFactory {
    /**
     * Pictures are composed on a 1080 px canvas, whatever [PictureOptions.size] is, and scaled to it. Micopi
     * composed at the screen's width, so the same contact looked different on different phones; Mycopi doesn't.
     */
    const val LOGICAL_SIZE = 1080

    /** Draws the picture for [seed] at [version]. Returns null for a contact without a name. */
    fun make(context: Context, seed: Seed, version: Int, options: PictureOptions): Bitmap? {
        if (seed.name.isEmpty()) return null
        val style = if (options.style == Style.MIX) Micopi6.pick(seed, version, options.mix) else options.style
        val bitmap = Bitmap.createBitmap(options.size, options.size, Bitmap.Config.ARGB_8888)
        if (style == Style.MATERIAL || style == Style.BEAMS || style == Style.TILES) {
            val text = when (options.letters) {
                Letters.NONE -> ""
                Letters.FIRST -> seed.name.take(1)
                Letters.INITIALS -> Micopi6.initials(seed.name)
            }
            Micopi6.draw(context, bitmap, LOGICAL_SIZE, seed, version, options.style, options.mix, text)
            return bitmap
        }
        Textures.load(context)
        val canvas = Canvas(bitmap)
        val scale = options.size / LOGICAL_SIZE.toFloat()
        canvas.scale(scale, scale)
        val firstChar = seed.name[0]
        canvas.drawColor(ColorCollection.color(firstChar))

        val md5 = seed.md5(version)
        val painter = Painter(canvas, LOGICAL_SIZE)
        val pixels = when (style) {
            Style.PIXELS -> true
            Style.SHAPES -> false
            else -> md5[3].code % 4 == 1
        }
        if (pixels) paintPixels(painter, md5) else paintPlates(painter, md5, seed.firstWord)
        painter.disableShadows()
        when (options.letters) {
            Letters.NONE -> Unit
            Letters.FIRST -> painter.paintChars(firstChar.toString().uppercase(), Color.WHITE)
            Letters.INITIALS -> painter.paintChars(Micopi6.initials(seed.name).uppercase(), Color.WHITE)
        }
        return bitmap
    }

    /** Overlapping plates (polygons, circles, rounded squares) with shadows and textures. */
    private fun paintPlates(painter: Painter, md5: String, firstWord: String) {
        val imageSize = painter.imageSize
        var angleOffset = 0f
        var width = (md5[7].code.toFloat() + md5[19].code.toFloat()) + imageSize * 0.67f
        val minWidth = width * 0.37f
        val md5Length = md5.length
        var x = imageSize * 0.5f
        var y = x
        val numberOfPlates = md5[28].code % 3 + 3
        var paintRoundedSquares = false
        var numberOfEdges = firstWord.length
        if (numberOfEdges < 3) {
            numberOfEdges = 3
        } else if (numberOfEdges > 10) {
            numberOfEdges = 10
        } else if (numberOfEdges == 4) {
            paintRoundedSquares = true
        }
        val extraDividend = md5[23].code.toFloat()
        var md5Pos = 0

        painter.enableShadows()
        val shadowChar = md5[7].code
        when (shadowChar % 6) {
            0 -> painter.setShadowLayer(((shadowChar % 15) / 15f) + 0.7f, 2f, 2f)
            1 -> painter.setShadowLayer(((shadowChar % 15) / 15f) + 1f, 3f, 3f)
            // Micopi divided by an int 15 here, which always gives 0.
            else -> painter.setShadowLayer(((shadowChar % 15) / 15) + 1.5f, 1f, 1f)
        }

        for (i in 0 until numberOfPlates) {
            md5Pos++
            if (md5Pos >= md5Length) md5Pos = 0
            val md5Char = md5[md5Pos].code + i * 3
            val texture: Painter.Texture
            when (md5Char % 6) {
                0 -> { x += md5Char; y -= md5Char * 2; texture = Painter.Texture.MARBLE }
                1 -> { x -= md5Char * 2; y += md5Char; texture = Painter.Texture.NONE }
                2 -> { x += md5Char * 2; texture = Painter.Texture.GRAIN }
                3 -> { y += md5Char * 3; texture = Painter.Texture.TOWEL }
                4 -> { x -= md5Char * 2; y -= md5Char; texture = Painter.Texture.GRAIN }
                else -> { x -= md5Char; y -= md5Char * 2; texture = Painter.Texture.NONE }
            }
            val color = ColorCollection.color(md5[md5Pos])
            if (md5Char % 4 != 0) {
                if (paintRoundedSquares && md5Char % 3 == 0) {
                    painter.paintRoundedSquare(color, texture, x, y, width)
                } else {
                    angleOffset += extraDividend / md5Char
                    painter.paintPolygon(color, texture, angleOffset, numberOfEdges, md5Char % 3 == 0, x, y, width)
                }
            } else {
                painter.paintCircle(color, texture, x, y, width * 0.5f)
            }
            if (width < minWidth) width *= 3.5f else width *= 0.67f
        }
        painter.disableShadows()
    }

    /** A grid of translucent squares in two colours. */
    private fun paintPixels(painter: Painter, md5: String) {
        painter.disableShadows()
        val md5Length = md5.length
        val color1 = ColorCollection.color(md5[16])
        val color2 = ColorCollection.color(md5[17])
        val numberOfSquares = md5[15].code % 10 + 15
        val textureShift = md5[25].code
        val sideLength = painter.imageSize.toFloat() / numberOfSquares
        val leftAligned = md5[14].code % 2 == 0
        val topAligned = md5[13].code % 2 == 0
        var md5Index = 0
        var x = 0f
        var y = 0f
        for (i in 0 until numberOfSquares) {
            for (j in 0 until numberOfSquares) {
                md5Index++
                if (md5Index >= md5Length) md5Index = 0
                val md5Char = md5[md5Index].code
                val texture = when ((i * j + textureShift) % 7) {
                    1 -> Painter.Texture.GRAIN
                    2 -> Painter.Texture.TOWEL
                    3 -> Painter.Texture.MARBLE
                    else -> Painter.Texture.NONE
                }
                if (x > 0 && y > 0) {
                    if (Integer.bitCount(md5Char and 0xFFFF) and 1 != 0) {
                        painter.paintSquare(
                            color1, texture, 255 - md5Char % 100,
                            if (leftAligned) md5Char % y else numberOfSquares - md5Char % y,
                            if (topAligned) md5Char % x else numberOfSquares - md5Char % x,
                            sideLength,
                        )
                    } else if (x % 2 == 0f) {
                        painter.paintSquare(
                            color2, texture, 255 - md5Char % 100,
                            if (leftAligned) md5Char % x else numberOfSquares - md5Char % x,
                            if (topAligned) md5Char % y else numberOfSquares - md5Char % y,
                            sideLength,
                        )
                    }
                }
                ++y
            }
            ++x
            y = 0f
        }
    }
}
