package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Generates crisp procedural military textures directly in memory for OpenGL ES 2.0.
 * Zero external files needed, fast generation, high-contrast tactical detail!
 */
class TextureAtlas {
    private val mapTextures = mutableMapOf<MapTexture, Int>()

    fun init() {
        for (t in MapTexture.entries) {
            val bmp = buildTexture(t)
            val id = upload(bmp)
            bmp.recycle()
            mapTextures[t] = id
        }
    }

    fun get(tex: MapTexture): Int = mapTextures[tex] ?: 0

    private fun upload(bmp: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return ids[0]
    }

    private fun buildTexture(t: MapTexture): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(t.ordinal * 9137 + 42)

        when (t) {
            MapTexture.CONCRETE -> {
                c.drawColor(Color.rgb(112, 118, 124))
                speckle(c, p, rng, s, 450, 20)
                p.color = Color.argb(75, 45, 48, 52)
                p.strokeWidth = 2f
                c.drawLine(0f, s * 0.5f, s.toFloat(), s * 0.5f, p)
                c.drawLine(s * 0.5f, 0f, s * 0.5f, s.toFloat(), p)
                // Formwork bolt dots
                p.color = Color.argb(90, 35, 38, 42)
                for (bx in listOf(18f, 110f)) for (by in listOf(18f, 110f)) {
                    c.drawCircle(bx, by, 2.5f, p)
                }
            }
            MapTexture.CONTAINER_RED -> drawCorrugated(c, p, rng, s, 148, 46, 38)
            MapTexture.CONTAINER_BLUE -> drawCorrugated(c, p, rng, s, 38, 78, 118)
            MapTexture.CRATE_WOOD -> {
                c.drawColor(Color.rgb(142, 102, 62))
                for (y in 0 until s step 16) {
                    val shade = rng.nextInt(-12, 13)
                    p.color = Color.rgb(138 + shade, 98 + shade, 58 + shade)
                    c.drawRect(0f, y.toFloat(), s.toFloat(), (y + 15).toFloat(), p)
                }
                p.color = Color.rgb(92, 64, 38)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 10f
                c.drawRect(5f, 5f, s - 5f, s - 5f, p)
                c.drawLine(6f, 6f, s - 6f, s - 6f, p)
                c.drawLine(s - 6f, 6f, 6f, s - 6f, p)
                p.style = Paint.Style.FILL
                speckle(c, p, rng, s, 260, 16)
            }
            MapTexture.HAZARD_BARRIER -> {
                c.drawColor(Color.rgb(96, 100, 106))
                speckle(c, p, rng, s, 300, 18)
                // Yellow & dark hazard top band
                p.color = Color.rgb(218, 168, 22)
                c.drawRect(0f, 0f, s.toFloat(), 28f, p)
                p.color = Color.rgb(30, 32, 36)
                p.strokeWidth = 14f
                for (x in -32 until s + 32 step 32) {
                    c.drawLine(x.toFloat(), 0f, x + 24f, 28f, p)
                }
            }
            MapTexture.BRICK_SAND -> {
                c.drawColor(Color.rgb(188, 162, 128))
                speckle(c, p, rng, s, 400, 18)
                p.color = Color.argb(65, 118, 92, 65)
                p.strokeWidth = 2f
                val rh = 16
                for (row in 0 until s / rh) {
                    val y = (row * rh).toFloat()
                    c.drawLine(0f, y, s.toFloat(), y, p)
                    val offset = if (row % 2 == 0) 0 else 16
                    for (x in offset until s step 32) {
                        c.drawLine(x.toFloat(), y, x.toFloat(), y + rh, p)
                    }
                }
            }
            MapTexture.ASPHALT -> {
                c.drawColor(Color.rgb(58, 62, 68))
                speckle(c, p, rng, s, 1100, 22)
                p.color = Color.argb(40, 200, 180, 120)
                c.drawRect(0f, 60f, s.toFloat(), 65f, p)
            }
            MapTexture.SAND_GROUND -> {
                c.drawColor(Color.rgb(182, 152, 114))
                speckle(c, p, rng, s, 900, 24)
            }
            MapTexture.METAL_DARK -> {
                c.drawColor(Color.rgb(56, 62, 70))
                speckle(c, p, rng, s, 280, 16)
                p.color = Color.argb(80, 25, 28, 32)
                p.strokeWidth = 3f
                c.drawLine(0f, 0f, s.toFloat(), 0f, p)
                c.drawLine(0f, 0f, 0f, s.toFloat(), p)
            }
            MapTexture.BARREL_ORANGE -> {
                c.drawColor(Color.rgb(184, 72, 30))
                p.color = Color.rgb(42, 42, 46)
                c.drawRect(0f, 38f, s.toFloat(), 50f, p)
                c.drawRect(0f, 78f, s.toFloat(), 90f, p)
                speckle(c, p, rng, s, 200, 22)
            }
        }
        return bmp
    }

    private fun drawCorrugated(c: Canvas, p: Paint, rng: Random, s: Int, r: Int, g: Int, b: Int) {
        c.drawColor(Color.rgb(r, g, b))
        for (x in 0 until s step 8) {
            p.color = Color.argb(55, 255, 255, 255)
            c.drawRect(x.toFloat(), 0f, (x + 2).toFloat(), s.toFloat(), p)
            p.color = Color.argb(75, 0, 0, 0)
            c.drawRect((x + 4).toFloat(), 0f, (x + 6).toFloat(), s.toFloat(), p)
        }
        // Dark steel rim borders
        p.color = Color.argb(110, 22, 24, 28)
        c.drawRect(0f, 0f, s.toFloat(), 8f, p)
        c.drawRect(0f, (s - 8).toFloat(), s.toFloat(), s.toFloat(), p)
        speckle(c, p, rng, s, 260, 18)
    }

    private fun speckle(c: Canvas, p: Paint, rng: Random, s: Int, count: Int, delta: Int) {
        for (i in 0 until count) {
            val v = rng.nextInt(0, 2) * 255
            p.color = Color.argb(rng.nextInt(8, delta), v, v, v)
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            val sz = rng.nextFloat() * 2.5f + 0.8f
            c.drawRect(x, y, x + sz, y + sz, p)
        }
    }
}
