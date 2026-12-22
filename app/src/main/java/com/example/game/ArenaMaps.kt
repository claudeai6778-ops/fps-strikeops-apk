package com.example.game

import kotlin.math.max
import kotlin.math.min

enum class MapTexture {
    CONCRETE,
    CONTAINER_RED,
    CONTAINER_BLUE,
    CRATE_WOOD,
    HAZARD_BARRIER,
    BRICK_SAND,
    ASPHALT,
    SAND_GROUND,
    METAL_DARK,
    BARREL_ORANGE
}

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun lengthSq() = x * x + y * y + z * z
    fun length() = kotlin.math.sqrt(lengthSq())
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 0.0001f) Vec3(x / l, y / l, z / l) else Vec3(0f, 0f, 0f)
    }
    fun distanceTo(o: Vec3) = (this - o).length()
}

data class Box3D(
    val minX: Float, val minY: Float, val minZ: Float,
    val maxX: Float, val maxY: Float, val maxZ: Float,
    val texture: MapTexture,
    val uvScale: Float = 0.35f,
    val tintR: Float = 1f, val tintG: Float = 1f, val tintB: Float = 1f,
    val collidable: Boolean = true
) {
    val cx get() = (minX + maxX) * 0.5f
    val cy get() = (minY + maxY) * 0.5f
    val cz get() = (minZ + maxZ) * 0.5f
    val sx get() = maxX - minX
    val sy get() = maxY - minY
    val sz get() = maxZ - minZ

    fun intersectsRay(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxDist: Float): Float? {
        var tMin = 0f
        var tMax = maxDist

        fun axis(o: Float, d: Float, mn: Float, mx: Float): Boolean {
            if (kotlin.math.abs(d) < 1e-6f) {
                return o in mn..mx
            }
            val inv = 1f / d
            var t1 = (mn - o) * inv
            var t2 = (mx - o) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            return tMin <= tMax
        }

        if (!axis(ox, dx, minX, maxX)) return null
        if (!axis(oy, dy, minY, maxY)) return null
        if (!axis(oz, dz, minZ, maxZ)) return null
        return if (tMin >= 0f && tMin <= maxDist) tMin else null
    }
}

data class ArenaMap(
    val id: String,
    val halfSize: Float,
    val groundTex: MapTexture,
    val skyTop: FloatArray,
    val skyHorizon: FloatArray,
    val fogColor: FloatArray,
    val fogDensity: Float,
    val sunDir: FloatArray,
    val sunColor: FloatArray,
    val ambientColor: FloatArray,
    val boxes: List<Box3D>,
    val blueSpawns: List<Vec3>,
    val redSpawns: List<Vec3>,
    val waypoints: List<Vec3>
)

object ArenaMaps {
    fun get(mapId: String): ArenaMap = when (mapId) {
        "crossfire" -> buildCrossfire()
        else -> buildKillhouse()
    }

    private fun buildKillhouse(): ArenaMap {
        val h = 28f
        val boxes = mutableListOf<Box3D>()

        // Outer concrete perimeter walls
        boxes += Box3D(-h, 0f, -h - 1f, h, 8.5f, -h, MapTexture.CONCRETE, 0.22f, 0.78f, 0.80f, 0.84f)
        boxes += Box3D(-h, 0f, h, h, 8.5f, h + 1f, MapTexture.CONCRETE, 0.22f, 0.78f, 0.80f, 0.84f)
        boxes += Box3D(-h - 1f, 0f, -h, -h, 8.5f, h, MapTexture.CONCRETE, 0.22f, 0.75f, 0.78f, 0.82f)
        boxes += Box3D(h, 0f, -h, h + 1f, 8.5f, h, MapTexture.CONCRETE, 0.22f, 0.75f, 0.78f, 0.82f)

        // Warehouse roof trusses / pillars for dramatic indoor-outdoor feel
        for (px in listOf(-20f, -10f, 10f, 20f)) {
            boxes += Box3D(px - 0.5f, 0f, -h, px + 0.5f, 10f, -h + 1f, MapTexture.METAL_DARK, 0.5f)
            boxes += Box3D(px - 0.5f, 0f, h - 1f, px + 0.5f, 10f, h, MapTexture.METAL_DARK, 0.5f)
        }
        // Overhead industrial beams
        for (bz in listOf(-14f, 0f, 14f)) {
            boxes += Box3D(-h, 9.5f, bz - 0.45f, h, 10.4f, bz + 0.45f, MapTexture.METAL_DARK, 0.35f, collidable = false)
        }

        // Center shipping containers (classic Killhouse lanes!)
        boxes += Box3D(-3.2f, 0f, -2.5f, 3.2f, 2.9f, 2.5f, MapTexture.CONTAINER_RED, 0.35f)
        // Left flank blue container
        boxes += Box3D(-15.5f, 0f, -4.5f, -12.0f, 2.9f, 6.5f, MapTexture.CONTAINER_BLUE, 0.35f)
        // Right flank red container
        boxes += Box3D(12.0f, 0f, -6.5f, 15.5f, 2.9f, 4.5f, MapTexture.CONTAINER_RED, 0.35f)

        // Mid-lane tactical concrete dividers (angled lanes)
        boxes += Box3D(-8.5f, 0f, 10f, -1.5f, 3.0f, 11.1f, MapTexture.CONCRETE, 0.35f)
        boxes += Box3D(1.5f, 0f, -11.1f, 8.5f, 3.0f, -10f, MapTexture.CONCRETE, 0.35f)

        // Spawn head-glitch barriers
        boxes += Box3D(-3.5f, 0f, 16.2f, 3.5f, 1.35f, 17.0f, MapTexture.HAZARD_BARRIER, 0.6f)
        boxes += Box3D(-3.5f, 0f, -17.0f, 3.5f, 1.35f, -16.2f, MapTexture.HAZARD_BARRIER, 0.6f)

        // Wooden crate clusters & cover stacks
        boxes += Box3D(-9.2f, 0f, -10.5f, -6.8f, 1.6f, -8.2f, MapTexture.CRATE_WOOD, 0.6f)
        boxes += Box3D(-8.8f, 1.6f, -10.1f, -7.2f, 2.8f, -8.6f, MapTexture.CRATE_WOOD, 0.65f)
        boxes += Box3D(6.8f, 0f, 8.2f, 9.2f, 1.6f, 10.5f, MapTexture.CRATE_WOOD, 0.6f)
        boxes += Box3D(7.2f, 1.6f, 8.6f, 8.8f, 2.8f, 10.1f, MapTexture.CRATE_WOOD, 0.65f)

        // Outer flank crates & hazard barriers
        boxes += Box3D(-22.5f, 0f, -15f, -19.5f, 1.6f, -12f, MapTexture.CRATE_WOOD, 0.6f)
        boxes += Box3D(19.5f, 0f, 12f, 22.5f, 1.6f, 15f, MapTexture.CRATE_WOOD, 0.6f)
        boxes += Box3D(-21.5f, 0f, 13f, -18.5f, 2.2f, 14.2f, MapTexture.HAZARD_BARRIER, 0.6f)
        boxes += Box3D(18.5f, 0f, -14.2f, 21.5f, 2.2f, -13f, MapTexture.HAZARD_BARRIER, 0.6f)

        // Steel corner bunkers
        boxes += Box3D(-23f, 0f, -1.2f, -19f, 2.8f, 1.2f, MapTexture.CONTAINER_RED, 0.4f)
        boxes += Box3D(19f, 0f, -1.2f, 23f, 2.8f, 1.2f, MapTexture.CONTAINER_BLUE, 0.4f)

        // Orange industrial oil barrel clusters (visual accents + low cover)
        boxes += Box3D(4.2f, 0f, 1.5f, 5.1f, 1.2f, 2.4f, MapTexture.BARREL_ORANGE, 0.8f)
        boxes += Box3D(4.8f, 0f, 0.6f, 5.7f, 1.2f, 1.5f, MapTexture.BARREL_ORANGE, 0.8f)
        boxes += Box3D(-5.7f, 0f, -1.5f, -4.8f, 1.2f, -0.6f, MapTexture.BARREL_ORANGE, 0.8f)
        boxes += Box3D(-5.1f, 0f, -2.4f, -4.2f, 1.2f, -1.5f, MapTexture.BARREL_ORANGE, 0.8f)

        // Subtle sniper corner blocks
        boxes += Box3D(-13f, 0f, 20f, -10.5f, 2.4f, 22f, MapTexture.CONCRETE, 0.4f)
        boxes += Box3D(10.5f, 0f, -22f, 13f, 2.4f, -20f, MapTexture.CONCRETE, 0.4f)

        // Floating amber floodlight bars on walls
        boxes += Box3D(-10.5f, 7.6f, -h + 0.1f, -9.5f, 8.0f, -h + 0.35f, MapTexture.HAZARD_BARRIER, 0.8f, 1.8f, 1.3f, 0.6f, collidable = false)
        boxes += Box3D(9.5f, 7.6f, -h + 0.1f, 10.5f, 8.0f, -h + 0.35f, MapTexture.HAZARD_BARRIER, 0.8f, 1.8f, 1.3f, 0.6f, collidable = false)
        boxes += Box3D(-10.5f, 7.6f, h - 0.35f, -9.5f, 8.0f, h - 0.1f, MapTexture.HAZARD_BARRIER, 0.8f, 1.8f, 1.3f, 0.6f, collidable = false)
        boxes += Box3D(9.5f, 7.6f, h - 0.35f, 10.5f, 8.0f, h - 0.1f, MapTexture.HAZARD_BARRIER, 0.8f, 1.8f, 1.3f, 0.6f, collidable = false)

        return ArenaMap(
            id = "killhouse",
            halfSize = h,
            groundTex = MapTexture.ASPHALT,
            skyTop = floatArrayOf(0.08f, 0.11f, 0.18f),
            skyHorizon = floatArrayOf(0.32f, 0.25f, 0.20f),
            fogColor = floatArrayOf(0.18f, 0.16f, 0.16f),
            fogDensity = 0.015f,
            sunDir = floatArrayOf(0.45f, 0.82f, 0.35f),
            sunColor = floatArrayOf(1.15f, 0.96f, 0.74f),
            ambientColor = floatArrayOf(0.34f, 0.38f, 0.46f),
            boxes = boxes,
            blueSpawns = listOf(
                Vec3(0f, 0f, 22f), Vec3(-6f, 0f, 23f), Vec3(6f, 0f, 23f), Vec3(-16f, 0f, 21f)
            ),
            redSpawns = listOf(
                Vec3(0f, 0f, -22f), Vec3(6f, 0f, -23f), Vec3(-6f, 0f, -23f), Vec3(16f, 0f, -21f)
            ),
            waypoints = listOf(
                Vec3(0f, 0f, 13f), Vec3(0f, 0f, -13f),
                Vec3(-8f, 0f, 0f), Vec3(8f, 0f, 0f),
                Vec3(-18f, 0f, -7f), Vec3(18f, 0f, 7f),
                Vec3(-17f, 0f, 9f), Vec3(17f, 0f, -9f),
                Vec3(-9f, 0f, 14f), Vec3(9f, 0f, -14f),
                Vec3(-10f, 0f, -15f), Vec3(10f, 0f, 15f)
            )
        )
    }

    private fun buildCrossfire(): ArenaMap {
        val h = 30f
        val boxes = mutableListOf<Box3D>()

        // Desert urban perimeter buildings
        boxes += Box3D(-h, 0f, -h - 1.5f, h, 9f, -h, MapTexture.BRICK_SAND, 0.25f)
        boxes += Box3D(-h, 0f, h, h, 9f, h + 1.5f, MapTexture.BRICK_SAND, 0.25f)
        boxes += Box3D(-h - 1.5f, 0f, -h, -h, 9f, h, MapTexture.BRICK_SAND, 0.25f)
        boxes += Box3D(h, 0f, -h, h + 1.5f, 9f, h, MapTexture.BRICK_SAND, 0.25f)

        // Two-story flank buildings creating central sniper avenue
        boxes += Box3D(-22f, 0f, -12f, -12f, 6.5f, -5f, MapTexture.BRICK_SAND, 0.30f)
        boxes += Box3D(12f, 0f, 5f, 22f, 6.5f, 12f, MapTexture.BRICK_SAND, 0.30f)
        boxes += Box3D(-22f, 0f, 6f, -14f, 4.5f, 15f, MapTexture.BRICK_SAND, 0.30f, 0.92f, 0.88f, 0.82f)
        boxes += Box3D(14f, 0f, -15f, 22f, 4.5f, -6f, MapTexture.BRICK_SAND, 0.30f, 0.92f, 0.88f, 0.82f)

        // Center ruined fountain / sandbag bunker
        boxes += Box3D(-2.5f, 0f, -2.5f, 2.5f, 1.45f, 2.5f, MapTexture.CONCRETE, 0.45f, 0.95f, 0.87f, 0.75f)
        boxes += Box3D(-0.8f, 1.45f, -0.8f, 0.8f, 3.2f, 0.8f, MapTexture.BRICK_SAND, 0.6f)

        // Roadside armored crate / APC cover
        boxes += Box3D(-6.5f, 0f, -10f, -2.5f, 1.85f, -7.2f, MapTexture.METAL_DARK, 0.45f, 0.72f, 0.66f, 0.56f)
        boxes += Box3D(2.5f, 0f, 7.2f, 6.5f, 1.85f, 10f, MapTexture.METAL_DARK, 0.45f, 0.72f, 0.66f, 0.56f)

        // Tactical barricades down main lane
        boxes += Box3D(-5f, 0f, 17f, 1f, 1.35f, 18f, MapTexture.HAZARD_BARRIER, 0.65f)
        boxes += Box3D(-1f, 0f, -18f, 5f, 1.35f, -17f, MapTexture.HAZARD_BARRIER, 0.65f)
        boxes += Box3D(7.5f, 0f, -2f, 10.5f, 1.6f, 1.5f, MapTexture.CRATE_WOOD, 0.6f)
        boxes += Box3D(-10.5f, 0f, -1.5f, -7.5f, 1.6f, 2f, MapTexture.CRATE_WOOD, 0.6f)

        // Oil barrels
        boxes += Box3D(6.8f, 0f, 8.2f, 7.7f, 1.2f, 9.1f, MapTexture.BARREL_ORANGE, 0.8f)
        boxes += Box3D(-7.7f, 0f, -9.1f, -6.8f, 1.2f, -8.2f, MapTexture.BARREL_ORANGE, 0.8f)

        return ArenaMap(
            id = "crossfire",
            halfSize = h,
            groundTex = MapTexture.SAND_GROUND,
            skyTop = floatArrayOf(0.24f, 0.42f, 0.68f),
            skyHorizon = floatArrayOf(0.84f, 0.69f, 0.50f),
            fogColor = floatArrayOf(0.76f, 0.63f, 0.47f),
            fogDensity = 0.011f,
            sunDir = floatArrayOf(-0.55f, 0.75f, 0.36f),
            sunColor = floatArrayOf(1.25f, 1.08f, 0.82f),
            ambientColor = floatArrayOf(0.45f, 0.42f, 0.38f),
            boxes = boxes,
            blueSpawns = listOf(
                Vec3(0f, 0f, 24f), Vec3(-7f, 0f, 24f), Vec3(7f, 0f, 24f), Vec3(-18f, 0f, 22f)
            ),
            redSpawns = listOf(
                Vec3(0f, 0f, -24f), Vec3(7f, 0f, -24f), Vec3(-7f, 0f, -24f), Vec3(18f, 0f, -22f)
            ),
            waypoints = listOf(
                Vec3(0f, 0f, 14f), Vec3(0f, 0f, -14f),
                Vec3(-8f, 0f, 5f), Vec3(8f, 0f, -5f),
                Vec3(-8f, 0f, -15f), Vec3(8f, 0f, 15f),
                Vec3(-16f, 0f, 0f), Vec3(16f, 0f, 0f),
                Vec3(0f, 0f, 6f), Vec3(0f, 0f, -6f)
            )
        )
    }
}
