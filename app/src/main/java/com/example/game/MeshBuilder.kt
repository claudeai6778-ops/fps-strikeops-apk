package com.example.game

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / 8 // pos(3) + normal(3) + uv(2)
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    fun bindAndDraw(aPos: Int, aNormal: Int, aUv: Int) {
        val stride = 8 * 4
        buffer.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(aPos)
        if (aNormal >= 0) {
            buffer.position(3)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(aNormal)
        }
        if (aUv >= 0) {
            buffer.position(6)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(aUv)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

object MeshBuilder {

    fun createUnitCube(): Mesh = createBox(1f, 1f, 1f, 1f, 1f, 1f)

    fun createBox(sx: Float, sy: Float, sz: Float, uScaleX: Float = 1f, uScaleY: Float = 1f, uScaleZ: Float = 1f): Mesh {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val out = ArrayList<Float>(36 * 8)

        fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, w: Float) {
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
            out.add(u); out.add(w)
        }

        // Front (+Z)
        v(-hx, -hy, hz, 0f, 0f, 1f, 0f, uScaleY)
        v(hx, -hy, hz, 0f, 0f, 1f, uScaleX, uScaleY)
        v(hx, hy, hz, 0f, 0f, 1f, uScaleX, 0f)
        v(-hx, -hy, hz, 0f, 0f, 1f, 0f, uScaleY)
        v(hx, hy, hz, 0f, 0f, 1f, uScaleX, 0f)
        v(-hx, hy, hz, 0f, 0f, 1f, 0f, 0f)

        // Back (-Z)
        v(hx, -hy, -hz, 0f, 0f, -1f, 0f, uScaleY)
        v(-hx, -hy, -hz, 0f, 0f, -1f, uScaleX, uScaleY)
        v(-hx, hy, -hz, 0f, 0f, -1f, uScaleX, 0f)
        v(hx, -hy, -hz, 0f, 0f, -1f, 0f, uScaleY)
        v(-hx, hy, -hz, 0f, 0f, -1f, uScaleX, 0f)
        v(hx, hy, -hz, 0f, 0f, -1f, 0f, 0f)

        // Left (-X)
        v(-hx, -hy, -hz, -1f, 0f, 0f, 0f, uScaleY)
        v(-hx, -hy, hz, -1f, 0f, 0f, uScaleZ, uScaleY)
        v(-hx, hy, hz, -1f, 0f, 0f, uScaleZ, 0f)
        v(-hx, -hy, -hz, -1f, 0f, 0f, 0f, uScaleY)
        v(-hx, hy, hz, -1f, 0f, 0f, uScaleZ, 0f)
        v(-hx, hy, -hz, -1f, 0f, 0f, 0f, 0f)

        // Right (+X)
        v(hx, -hy, hz, 1f, 0f, 0f, 0f, uScaleY)
        v(hx, -hy, -hz, 1f, 0f, 0f, uScaleZ, uScaleY)
        v(hx, hy, -hz, 1f, 0f, 0f, uScaleZ, 0f)
        v(hx, -hy, hz, 1f, 0f, 0f, 0f, uScaleY)
        v(hx, hy, -hz, 1f, 0f, 0f, uScaleZ, 0f)
        v(hx, hy, hz, 1f, 0f, 0f, 0f, 0f)

        // Top (+Y)
        v(-hx, hy, hz, 0f, 1f, 0f, 0f, uScaleZ)
        v(hx, hy, hz, 0f, 1f, 0f, uScaleX, uScaleZ)
        v(hx, hy, -hz, 0f, 1f, 0f, uScaleX, 0f)
        v(-hx, hy, hz, 0f, 1f, 0f, 0f, uScaleZ)
        v(hx, hy, -hz, 0f, 1f, 0f, uScaleX, 0f)
        v(-hx, hy, -hz, 0f, 1f, 0f, 0f, 0f)

        // Bottom (-Y)
        v(-hx, -hy, -hz, 0f, -1f, 0f, 0f, uScaleZ)
        v(hx, -hy, -hz, 0f, -1f, 0f, uScaleX, uScaleZ)
        v(hx, -hy, hz, 0f, -1f, 0f, uScaleX, 0f)
        v(-hx, -hy, -hz, 0f, -1f, 0f, 0f, uScaleZ)
        v(hx, -hy, hz, 0f, -1f, 0f, uScaleX, 0f)
        v(-hx, -hy, hz, 0f, -1f, 0f, 0f, 0f)

        return Mesh(out.toFloatArray())
    }

    fun createCylinder(radius: Float = 0.5f, height: Float = 1f, segments: Int = 14): Mesh {
        val hy = height * 0.5f
        val out = ArrayList<Float>(segments * 12 * 8)

        fun v(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, w: Float) {
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
            out.add(u); out.add(w)
        }

        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val x0 = c0 * radius; val z0 = s0 * radius
            val x1 = c1 * radius; val z1 = s1 * radius
            val u0 = i.toFloat() / segments; val u1 = (i + 1).toFloat() / segments

            // Side
            v(x0, -hy, z0, c0, 0f, s0, u0, 1f)
            v(x1, -hy, z1, c1, 0f, s1, u1, 1f)
            v(x1, hy, z1, c1, 0f, s1, u1, 0f)
            v(x0, -hy, z0, c0, 0f, s0, u0, 1f)
            v(x1, hy, z1, c1, 0f, s1, u1, 0f)
            v(x0, hy, z0, c0, 0f, s0, u0, 0f)

            // Top cap
            v(0f, hy, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            v(x0, hy, z0, 0f, 1f, 0f, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f)
            v(x1, hy, z1, 0f, 1f, 0f, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f)

            // Bottom cap
            v(0f, -hy, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
            v(x1, -hy, z1, 0f, -1f, 0f, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f)
            v(x0, -hy, z0, 0f, -1f, 0f, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f)
        }
        return Mesh(out.toFloatArray())
    }

    fun createSphere(radius: Float = 0.5f, stacks: Int = 10, slices: Int = 14): Mesh {
        val out = ArrayList<Float>(stacks * slices * 6 * 8)

        fun pt(lat: Double, lon: Double): FloatArray {
            val y = sin(lat).toFloat()
            val c = cos(lat).toFloat()
            val x = c * cos(lon).toFloat()
            val z = c * sin(lon).toFloat()
            return floatArrayOf(x * radius, y * radius, z * radius, x, y, z)
        }

        fun push(p: FloatArray, u: Float, v: Float) {
            out.add(p[0]); out.add(p[1]); out.add(p[2])
            out.add(p[3]); out.add(p[4]); out.add(p[5])
            out.add(u); out.add(v)
        }

        for (i in 0 until stacks) {
            val lat0 = -PI * 0.5 + PI * i / stacks
            val lat1 = -PI * 0.5 + PI * (i + 1) / stacks
            val v0 = i.toFloat() / stacks
            val v1 = (i + 1).toFloat() / stacks
            for (j in 0 until slices) {
                val lon0 = 2.0 * PI * j / slices
                val lon1 = 2.0 * PI * (j + 1) / slices
                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices
                val p00 = pt(lat0, lon0)
                val p10 = pt(lat1, lon0)
                val p11 = pt(lat1, lon1)
                val p01 = pt(lat0, lon1)
                push(p00, u0, v0); push(p01, u1, v0); push(p11, u1, v1)
                push(p00, u0, v0); push(p11, u1, v1); push(p10, u0, v1)
            }
        }
        return Mesh(out.toFloatArray())
    }

    fun createQuad(): Mesh {
        val verts = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f,
            0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 1f,
            0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f,
            -0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f,
            0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f,
            -0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 0f
        )
        return Mesh(verts)
    }

    fun createFloorQuad(halfSize: Float, uvTile: Float): Mesh {
        val verts = floatArrayOf(
            -halfSize, 0f, halfSize, 0f, 1f, 0f, 0f, uvTile,
            halfSize, 0f, halfSize, 0f, 1f, 0f, uvTile, uvTile,
            halfSize, 0f, -halfSize, 0f, 1f, 0f, uvTile, 0f,
            -halfSize, 0f, halfSize, 0f, 1f, 0f, 0f, uvTile,
            halfSize, 0f, -halfSize, 0f, 1f, 0f, uvTile, 0f,
            -halfSize, 0f, -halfSize, 0f, 1f, 0f, 0f, 0f
        )
        return Mesh(verts)
    }
}
