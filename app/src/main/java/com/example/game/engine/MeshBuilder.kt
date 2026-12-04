package com.example.game.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout:
 * pos(3) + normal(3) + color(3) + emissive(1) = 10 floats per vertex (40 bytes)
 */
class MeshBuilder {
    private val data = ArrayList<Float>(16384)
    var vertexCount = 0
        private set

    fun addTriangle(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        val ux = x2 - x1
        val uy = y2 - y1
        val uz = z2 - z1
        val vx = x3 - x1
        val vy = y3 - y1
        val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len
        ny /= len
        nz /= len

        pushVertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive)
        pushVertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive)
        pushVertex(x3, y3, z3, nx, ny, nz, r, g, b, emissive)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        addTriangle(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, emissive)
        addTriangle(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, emissive)
    }

    /**
     * Axis-aligned 3D box from (minX, minY, minZ) to (maxX, maxY, maxZ).
     */
    fun addBox(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        topShade: Float = 1.08f,
        sideShade: Float = 0.92f
    ) {
        val tr = (r * topShade).coerceAtMost(1f)
        val tg = (g * topShade).coerceAtMost(1f)
        val tb = (b * topShade).coerceAtMost(1f)
        val sr = r * sideShade
        val sg = g * sideShade
        val sb = b * sideShade

        // Front (+Z)
        addQuad(
            minX, minY, maxZ,
            maxX, minY, maxZ,
            maxX, maxY, maxZ,
            minX, maxY, maxZ,
            r, g, b, emissive
        )
        // Back (-Z)
        addQuad(
            maxX, minY, minZ,
            minX, minY, minZ,
            minX, maxY, minZ,
            maxX, maxY, minZ,
            r, g, b, emissive
        )
        // Left (-X)
        addQuad(
            minX, minY, minZ,
            minX, minY, maxZ,
            minX, maxY, maxZ,
            minX, maxY, minZ,
            sr, sg, sb, emissive
        )
        // Right (+X)
        addQuad(
            maxX, minY, maxZ,
            maxX, minY, minZ,
            maxX, maxY, minZ,
            maxX, maxY, maxZ,
            sr, sg, sb, emissive
        )
        // Top (+Y)
        addQuad(
            minX, maxY, maxZ,
            maxX, maxY, maxZ,
            maxX, maxY, minZ,
            minX, maxY, minZ,
            tr, tg, tb, emissive
        )
        // Bottom (-Y)
        addQuad(
            minX, minY, minZ,
            maxX, minY, minZ,
            maxX, minY, maxZ,
            minX, minY, maxZ,
            sr * 0.7f, sg * 0.7f, sb * 0.7f, emissive
        )
    }

    /**
     * Low-poly faceted cylinder/cone for dead pine trunks, gorilla limbs, and flashlight body.
     */
    fun addTaperedPrism(
        cx: Float, baseY: Float, cz: Float,
        bottomRadius: Float, topRadius: Float, height: Float,
        sides: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        val topY = baseY + height
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * (Math.PI * 2.0)
            val a1 = ((i + 1).toFloat() / sides) * (Math.PI * 2.0)
            val c0 = cos(a0).toFloat()
            val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat()
            val s1 = sin(a1).toFloat()

            val bx0 = cx + c0 * bottomRadius
            val bz0 = cz + s0 * bottomRadius
            val bx1 = cx + c1 * bottomRadius
            val bz1 = cz + s1 * bottomRadius

            val tx0 = cx + c0 * topRadius
            val tz0 = cz + s0 * topRadius
            val tx1 = cx + c1 * topRadius
            val tz1 = cz + s1 * topRadius

            val shade = if (i % 2 == 0) 1.0f else 0.86f
            addQuad(
                bx0, baseY, bz0,
                bx1, baseY, bz1,
                tx1, topY, tz1,
                tx0, topY, tz0,
                r * shade, g * shade, b * shade, emissive
            )
            // Top cap
            if (topRadius > 0.005f) {
                addTriangle(
                    cx, topY, cz,
                    tx0, topY, tz0,
                    tx1, topY, tz1,
                    r * 1.05f, g * 1.05f, b * 1.05f, emissive
                )
            }
            // Bottom cap
            if (bottomRadius > 0.005f) {
                addTriangle(
                    cx, baseY, cz,
                    bx1, baseY, bz1,
                    bx0, baseY, bz0,
                    r * 0.7f, g * 0.7f, b * 0.7f, emissive
                )
            }
        }
    }

    private fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float
    ) {
        data.add(x)
        data.add(y)
        data.add(z)
        data.add(nx)
        data.add(ny)
        data.add(nz)
        data.add(r)
        data.add(g)
        data.add(b)
        data.add(emissive)
        vertexCount++
    }

    fun toFloatBuffer(): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        for (i in 0 until data.size) {
            fb.put(data[i])
        }
        fb.position(0)
        return fb
    }
}
