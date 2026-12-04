package com.example.game.engine

import com.example.game.model.ObstacleKind
import com.example.game.world.HorrorMap
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

class GpuMesh(val vertexBuffer: FloatBuffer, val vertexCount: Int)

object SceneGeometry {

    fun buildStaticWorld(map: HorrorMap): GpuMesh {
        val mb = MeshBuilder()
        val halfWorld = HorrorMap.GRID_SIZE * HorrorMap.CELL_SIZE * 0.5f

        // Floor tiles across the 23x23 grid with forest vs bunker visual contrast
        for (row in 0 until HorrorMap.GRID_SIZE) {
            for (col in 0 until HorrorMap.GRID_SIZE) {
                val cx = map.cellCenterX(col)
                val cz = map.cellCenterZ(row)
                val hs = HorrorMap.CELL_SIZE * 0.5f
                val isBunker = map.isBunkerCell(row, col)
                val checker = ((row * 7 + col * 13) % 5) * 0.012f
                val (r, g, b) = if (isBunker) {
                    Triple(0.16f + checker, 0.17f + checker, 0.19f + checker)
                } else {
                    Triple(0.11f + checker, 0.14f + checker, 0.10f + checker)
                }
                mb.addQuad(
                    cx - hs, 0f, cz + hs,
                    cx + hs, 0f, cz + hs,
                    cx + hs, 0f, cz - hs,
                    cx - hs, 0f, cz - hs,
                    r, g, b, emissive = 0f
                )
            }
        }

        // High dark sky/bunker canopy ceiling grid beams so looking up feels claustrophobic
        for (i in -3..3) {
            val z = i * 9.6f
            mb.addBox(
                -halfWorld, 6.2f, z - 0.25f,
                halfWorld, 6.6f, z + 0.25f,
                0.08f, 0.08f, 0.10f
            )
            val x = i * 9.6f
            mb.addBox(
                x - 0.25f, 6.2f, -halfWorld,
                x + 0.25f, 6.6f, halfWorld,
                0.08f, 0.08f, 0.10f
            )
        }

        // Obstacles: Bunker walls, dead trees, crates, concrete pillars
        for ((idx, obs) in map.obstacles.withIndex()) {
            val cx = (obs.minX + obs.maxX) * 0.5f
            val cz = (obs.minZ + obs.maxZ) * 0.5f
            when (obs.kind) {
                ObstacleKind.BUNKER_WALL -> {
                    // Main concrete wall
                    mb.addBox(
                        obs.minX, 0f, obs.minZ,
                        obs.maxX, obs.height, obs.maxZ,
                        0.23f, 0.24f, 0.27f
                    )
                    // Dark base skirting
                    mb.addBox(
                        obs.minX - 0.03f, 0f, obs.minZ - 0.03f,
                        obs.maxX + 0.03f, 0.35f, obs.maxZ + 0.03f,
                        0.12f, 0.12f, 0.14f
                    )
                    // Hazard crimson stripe at chest height
                    mb.addBox(
                        obs.minX - 0.015f, 1.45f, obs.minZ - 0.015f,
                        obs.maxX + 0.015f, 1.62f, obs.maxZ + 0.015f,
                        0.45f, 0.09f, 0.10f
                    )
                }
                ObstacleKind.PILLAR -> {
                    mb.addBox(
                        obs.minX, 0f, obs.minZ,
                        obs.maxX, obs.height, obs.maxZ,
                        0.27f, 0.26f, 0.28f
                    )
                    mb.addBox(
                        obs.minX - 0.08f, obs.height - 0.35f, obs.minZ - 0.08f,
                        obs.maxX + 0.08f, obs.height, obs.maxZ + 0.08f,
                        0.18f, 0.18f, 0.20f
                    )
                }
                ObstacleKind.CRATE -> {
                    mb.addBox(
                        obs.minX, 0f, obs.minZ,
                        obs.maxX, obs.height, obs.maxZ,
                        0.34f, 0.23f, 0.14f
                    )
                    // Cross timber frame accent
                    mb.addBox(
                        obs.minX - 0.02f, obs.height - 0.18f, obs.minZ - 0.02f,
                        obs.maxX + 0.02f, obs.height, obs.maxZ + 0.02f,
                        0.22f, 0.15f, 0.09f
                    )
                }
                ObstacleKind.TREE_TRUNK -> {
                    val trunkR = ((obs.maxX - obs.minX) * 0.45f).coerceIn(0.32f, 0.72f)
                    mb.addTaperedPrism(
                        cx, 0f, cz,
                        bottomRadius = trunkR * 1.15f,
                        topRadius = trunkR * 0.35f,
                        height = obs.height,
                        sides = 7,
                        r = 0.17f, g = 0.13f, b = 0.10f
                    )
                    // Gnarled dead branches jutting out at eerie angles
                    val branchCount = 3
                    for (b in 0 until branchCount) {
                        val angle = idx * 1.3f + b * 2.1f
                        val by = 2.6f + b * 1.25f
                        val bx = cx + cos(angle) * (trunkR + 0.85f)
                        val bz = cz + sin(angle) * (trunkR + 0.85f)
                        mb.addBox(
                            minOf(cx, bx) - 0.08f, by, minOf(cz, bz) - 0.08f,
                            maxOf(cx, bx) + 0.08f, by + 0.16f, maxOf(cz, bz) + 0.08f,
                            0.14f, 0.10f, 0.08f
                        )
                    }
                }
            }
        }

        // Fuse terminal pedestals (static metal housing)
        for (fuse in map.initialFuses) {
            mb.addBox(
                fuse.x - 0.32f, 0f, fuse.z - 0.32f,
                fuse.x + 0.32f, 1.15f, fuse.z + 0.32f,
                0.20f, 0.22f, 0.25f
            )
            mb.addBox(
                fuse.x - 0.36f, 1.15f, fuse.z - 0.36f,
                fuse.x + 0.36f, 1.28f, fuse.z + 0.36f,
                0.35f, 0.35f, 0.38f
            )
        }

        // Exit Gate Archway Frame
        val ex = map.exitX
        val ez = map.exitZ - HorrorMap.CELL_SIZE * 0.35f
        mb.addBox(ex - 1.5f, 0f, ez - 0.3f, ex - 1.1f, 3.6f, ez + 0.3f, 0.30f, 0.30f, 0.34f)
        mb.addBox(ex + 1.1f, 0f, ez - 0.3f, ex + 1.5f, 3.6f, ez + 0.3f, 0.30f, 0.30f, 0.34f)
        mb.addBox(ex - 1.55f, 3.2f, ez - 0.35f, ex + 1.55f, 3.7f, ez + 0.35f, 0.25f, 0.25f, 0.29f)

        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Glowing rotating core mounted above each fuse box.
     */
    fun buildFuseCore(r: Float, g: Float, b: Float): GpuMesh {
        val mb = MeshBuilder()
        mb.addTaperedPrism(0f, 0f, 0f, 0.02f, 0.22f, 0.25f, 6, r, g, b, emissive = 1.0f)
        mb.addTaperedPrism(0f, 0.25f, 0f, 0.22f, 0.02f, 0.25f, 6, r, g, b, emissive = 1.0f)
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Glowing battery cell pickup.
     */
    fun buildBatteryMesh(): GpuMesh {
        val mb = MeshBuilder()
        mb.addTaperedPrism(0f, 0f, 0f, 0.14f, 0.14f, 0.34f, 8, 0.95f, 0.78f, 0.22f, emissive = 0.85f)
        mb.addTaperedPrism(0f, 0.34f, 0f, 0.07f, 0.07f, 0.07f, 8, 0.9f, 0.9f, 0.95f, emissive = 0.9f)
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Blast Exit Gate door panel (red when locked, glowing emergency green when unlocked).
     */
    fun buildExitDoor(r: Float, g: Float, b: Float): GpuMesh {
        val mb = MeshBuilder()
        mb.addBox(-1.1f, 0.05f, -0.14f, 1.1f, 3.18f, 0.14f, 0.18f, 0.19f, 0.22f)
        // Horizontal glowing status bars
        mb.addBox(-1.0f, 2.55f, -0.18f, 1.0f, 2.85f, 0.18f, r, g, b, emissive = 1.0f)
        mb.addBox(-0.65f, 1.45f, -0.18f, 0.65f, 1.72f, 0.18f, r, g, b, emissive = 0.95f)
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Gorilla-Tag-Inspired Monster ("SUBJECT-09") Torso & Head Base (origin at floor center).
     * Massive hunched chest, no legs (torn dragging stump), snarling skull with glowing red eyes.
     */
    fun buildMonsterTorsoAndHead(): GpuMesh {
        val mb = MeshBuilder()
        val furR = 0.10f
        val furG = 0.08f
        val furB = 0.09f

        // Torn withered lower stump (no legs - Gorilla Tag silhouette)
        mb.addTaperedPrism(0f, 0.25f, 0.08f, 0.26f, 0.42f, 0.65f, 7, 0.14f, 0.05f, 0.06f)

        // Massive hunched gorilla torso
        mb.addBox(-0.52f, 0.85f, -0.34f, 0.52f, 1.85f, 0.30f, furR, furG, furB)
        // Broad hunched upper back & shoulder hump
        mb.addBox(-0.62f, 1.50f, -0.40f, 0.62f, 2.05f, 0.28f, furR * 1.1f, furG * 1.1f, furB * 1.1f)
        // Exposed blood-drenched ribcage scars on chest
        mb.addBox(-0.34f, 1.10f, 0.29f, 0.34f, 1.66f, 0.35f, 0.38f, 0.04f, 0.06f)
        for (i in 0..2) {
            val ry = 1.18f + i * 0.17f
            mb.addBox(-0.28f, ry, 0.33f, 0.28f, ry + 0.05f, 0.38f, 0.72f, 0.64f, 0.58f)
        }

        // Thick hunched neck
        mb.addBox(-0.24f, 1.92f, -0.14f, 0.24f, 2.20f, 0.34f, furR, furG, furB)

        // Elongated Gorilla Horror Skull (pushed forward menacingly)
        mb.addBox(-0.30f, 2.08f, 0.06f, 0.30f, 2.66f, 0.62f, furR * 1.2f, furG * 1.2f, furB * 1.2f)
        // Heavy protruding brow ridge
        mb.addBox(-0.33f, 2.42f, 0.48f, 0.33f, 2.58f, 0.72f, 0.16f, 0.13f, 0.14f)
        // Upper snout
        mb.addBox(-0.23f, 2.18f, 0.55f, 0.23f, 2.38f, 0.78f, 0.18f, 0.13f, 0.14f)

        // PIERCING GLOWING CRIMSON EYES (emissive = 1.0 cuts through darkness fog!)
        mb.addBox(-0.22f, 2.34f, 0.60f, -0.08f, 2.45f, 0.70f, 1.0f, 0.08f, 0.12f, emissive = 1.0f)
        mb.addBox(0.08f, 2.34f, 0.60f, 0.22f, 2.45f, 0.70f, 1.0f, 0.08f, 0.12f, emissive = 1.0f)

        // Gaping bloody mouth cavity behind fangs
        mb.addBox(-0.18f, 2.02f, 0.50f, 0.18f, 2.22f, 0.66f, 0.45f, 0.02f, 0.05f, emissive = 0.25f)

        // Upper jagged fangs
        val fangPositions = floatArrayOf(-0.17f, -0.09f, 0.0f, 0.09f, 0.17f)
        for ((i, fx) in fangPositions.withIndex()) {
            val len = if (i == 0 || i == 4) 0.13f else 0.09f
            mb.addTaperedPrism(fx, 2.20f - len, 0.72f, 0.005f, 0.028f, len, 4, 0.92f, 0.88f, 0.82f)
        }

        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Hinged lower jaw with sharp bottom fangs (origin at jaw hinge: (0, 2.06f, 0.38f)).
     */
    fun buildMonsterJaw(): GpuMesh {
        val mb = MeshBuilder()
        // Lower jawbone
        mb.addBox(-0.20f, -0.10f, 0.0f, 0.20f, 0.04f, 0.38f, 0.16f, 0.11f, 0.12f)
        // Blood-stained chin
        mb.addBox(-0.16f, -0.12f, 0.28f, 0.16f, 0.02f, 0.40f, 0.42f, 0.05f, 0.07f)
        // Lower fangs pointing upward
        val fangPositions = floatArrayOf(-0.15f, -0.07f, 0.01f, 0.08f, 0.15f)
        for ((i, fx) in fangPositions.withIndex()) {
            val len = if (i == 0 || i == 4) 0.12f else 0.08f
            mb.addTaperedPrism(fx, 0.03f, 0.33f, 0.026f, 0.004f, len, 4, 0.90f, 0.82f, 0.78f)
        }
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * Oversized Gorilla-Tag-style Arm (origin at shoulder joint (0, 0, 0), extending downward -Y and forward +Z).
     */
    fun buildMonsterArm(isLeft: Boolean): GpuMesh {
        val mb = MeshBuilder()
        val xSign = if (isLeft) -1f else 1f
        val furR = 0.11f
        val furG = 0.09f
        val furB = 0.10f

        // Shoulder deltoid cap
        mb.addBox(-0.20f, -0.22f, -0.20f, 0.20f, 0.22f, 0.20f, furR, furG, furB)
        // Long muscular upper arm
        mb.addBox(-0.16f, -1.05f, -0.16f, 0.16f, -0.18f, 0.18f, furR * 1.05f, furG * 1.05f, furB * 1.05f)
        // Massive forearm angled forward for knuckle-walking
        mb.addBox(-0.19f, -1.85f, -0.08f, 0.19f, -0.95f, 0.28f, 0.14f, 0.10f, 0.11f)
        // Huge Gorilla-Tag knuckle fist
        mb.addBox(-0.22f, -2.14f, -0.04f, 0.22f, -1.80f, 0.36f, 0.24f, 0.08f, 0.10f)
        // 3 long blood-soaked claws jutting forward/down
        for (c in -1..1) {
            val cx = c * 0.11f + xSign * 0.01f
            mb.addBox(cx - 0.025f, -2.32f, 0.20f, cx + 0.025f, -1.96f, 0.48f, 0.75f, 0.12f, 0.14f, emissive = 0.15f)
        }

        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * First-Person Gorilla-Tag-style Left Arm viewmodel (camera space).
     */
    fun buildPlayerLeftArm(): GpuMesh {
        val mb = MeshBuilder()
        // Forearm
        mb.addBox(-0.07f, -0.08f, -0.45f, 0.07f, 0.07f, 0.05f, 0.18f, 0.15f, 0.16f)
        // Blocky Gorilla hand
        mb.addBox(-0.085f, -0.095f, -0.58f, 0.085f, 0.08f, -0.43f, 0.22f, 0.18f, 0.19f)
        // Knuckle thumb
        mb.addBox(0.06f, -0.04f, -0.54f, 0.12f, 0.05f, -0.45f, 0.22f, 0.18f, 0.19f)
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }

    /**
     * First-Person Gorilla-Tag-style Right Arm holding the Flashlight (camera space).
     */
    fun buildPlayerRightArmWithFlashlight(): GpuMesh {
        val mb = MeshBuilder()
        // Forearm
        mb.addBox(-0.07f, -0.08f, -0.42f, 0.07f, 0.07f, 0.05f, 0.18f, 0.15f, 0.16f)
        // Blocky Gorilla hand gripping flashlight
        mb.addBox(-0.085f, -0.09f, -0.54f, 0.085f, 0.08f, -0.40f, 0.22f, 0.18f, 0.19f)
        // Flashlight metallic barrel
        mb.addBox(-0.04f, 0.03f, -0.66f, 0.04f, 0.11f, -0.36f, 0.26f, 0.27f, 0.30f)
        // Flashlight flared head
        mb.addBox(-0.055f, 0.015f, -0.74f, 0.055f, 0.125f, -0.65f, 0.32f, 0.33f, 0.36f)
        // Glowing flashlight lens
        mb.addBox(-0.045f, 0.025f, -0.75f, 0.045f, 0.115f, -0.738f, 1.0f, 0.90f, 0.65f, emissive = 1.0f)
        return GpuMesh(mb.toFloatBuffer(), mb.vertexCount)
    }
}
