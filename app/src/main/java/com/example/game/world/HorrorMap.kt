package com.example.game.world

import com.example.game.model.BatteryPickup
import com.example.game.model.FuseNode
import com.example.game.model.ObstacleBox
import com.example.game.model.ObstacleKind
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class HorrorMap {

    companion object {
        const val CELL_SIZE = 3.2f
        const val GRID_SIZE = 23

        // 23x23 Sector-09 Dark Forest & Abandoned Concrete Bunker
        // '#' = Bunker wall, 'T' = Dead pine tree, 'P' = Pillar/Crate,
        // 'S' = Player spawn, 'M' = Monster spawn, 'F' = Fuse relay,
        // 'B' = Battery pack, 'E' = Blast Exit Gate, '.' = Walkable floor
        private val LAYOUT = arrayOf(
            "TTTTTTTTTTTETTTTTTTTTTT",
            "T..B..#.........#..F..T",
            "T.###.#.P..T..P.#.###.T",
            "T.#...#.........#...#.T",
            "T.#.P...###.###...P.#.T",
            "T...#.....#.#.....#...T",
            "TT###.###.#.#.###.###TT",
            "T.F.#.....B.....#...M.T",
            "T...#.P.T.....T.#.P...T",
            "T.###...#..P..#...###.T",
            "T.....#.#.....#.#.....T",
            "T.T.P.#...###...#.P.T.T",
            "T.....#.#.....#.#.....T",
            "T.###...#..B..#...###.T",
            "T...#.T...P.P...T.#...T",
            "T.B.#...#.....#...#.F.T",
            "TT###.###.###.###.###TT",
            "T...#.....#.#.....#...T",
            "T.#...P.#.#.#.#.P...#.T",
            "T.#.F.#.#.....#.#.F.#.T",
            "T.###.#...P.P...#.###.T",
            "T.........S...........T",
            "TTTTTTTTTTTTTTTTTTTTTTT"
        )
    }

    val obstacles = mutableListOf<ObstacleBox>()
    val initialFuses = mutableListOf<FuseNode>()
    val initialBatteries = mutableListOf<BatteryPickup>()
    val walkableCells = mutableListOf<Pair<Int, Int>>()

    var playerSpawnX = 0f
    var playerSpawnZ = 0f
    var monsterSpawnX = 0f
    var monsterSpawnZ = 0f
    var exitX = 0f
    var exitZ = 0f

    private val blocked = Array(GRID_SIZE) { BooleanArray(GRID_SIZE) }

    init {
        val fuseNames = listOf(
            "WEST GENERATOR",
            "FOREST RELAY",
            "EAST BUNKER",
            "SOUTH-WEST JUNCTION",
            "SOUTH-EAST CONDUIT"
        )
        var fuseIdx = 0
        var batIdx = 0

        for (row in 0 until GRID_SIZE) {
            val line = LAYOUT[row]
            for (col in 0 until GRID_SIZE) {
                val ch = line[col]
                val cx = cellCenterX(col)
                val cz = cellCenterZ(row)
                when (ch) {
                    '#' -> {
                        blocked[row][col] = true
                        obstacles.add(
                            ObstacleBox(
                                minX = cx - CELL_SIZE * 0.5f,
                                minZ = cz - CELL_SIZE * 0.5f,
                                maxX = cx + CELL_SIZE * 0.5f,
                                maxZ = cz + CELL_SIZE * 0.5f,
                                height = 4.2f,
                                kind = ObstacleKind.BUNKER_WALL
                            )
                        )
                    }
                    'T' -> {
                        blocked[row][col] = true
                        val radius = if (row == 0 || row == GRID_SIZE - 1 || col == 0 || col == GRID_SIZE - 1) {
                            CELL_SIZE * 0.48f
                        } else {
                            CELL_SIZE * 0.28f
                        }
                        obstacles.add(
                            ObstacleBox(
                                minX = cx - radius,
                                minZ = cz - radius,
                                maxX = cx + radius,
                                maxZ = cz + radius,
                                height = 7.5f,
                                kind = ObstacleKind.TREE_TRUNK
                            )
                        )
                    }
                    'P' -> {
                        blocked[row][col] = true
                        val half = CELL_SIZE * 0.27f
                        val isCrate = (row + col) % 2 == 0
                        obstacles.add(
                            ObstacleBox(
                                minX = cx - half,
                                minZ = cz - half,
                                maxX = cx + half,
                                maxZ = cz + half,
                                height = if (isCrate) 1.75f else 3.8f,
                                kind = if (isCrate) ObstacleKind.CRATE else ObstacleKind.PILLAR
                            )
                        )
                    }
                    'E' -> {
                        blocked[row][col] = true
                        exitX = cx
                        exitZ = cz + CELL_SIZE * 0.85f
                        obstacles.add(
                            ObstacleBox(
                                minX = cx - CELL_SIZE * 0.5f,
                                minZ = cz - CELL_SIZE * 0.5f,
                                maxX = cx + CELL_SIZE * 0.5f,
                                maxZ = cz + CELL_SIZE * 0.5f,
                                height = 4.6f,
                                kind = ObstacleKind.BUNKER_WALL
                            )
                        )
                    }
                    'S' -> {
                        playerSpawnX = cx
                        playerSpawnZ = cz
                        walkableCells.add(row to col)
                    }
                    'M' -> {
                        monsterSpawnX = cx
                        monsterSpawnZ = cz
                        walkableCells.add(row to col)
                    }
                    'F' -> {
                        initialFuses.add(
                            FuseNode(
                                id = fuseIdx,
                                x = cx,
                                z = cz,
                                label = fuseNames.getOrElse(fuseIdx) { "RELAY #${fuseIdx + 1}" }
                            )
                        )
                        fuseIdx++
                        walkableCells.add(row to col)
                    }
                    'B' -> {
                        initialBatteries.add(BatteryPickup(id = batIdx++, x = cx, z = cz))
                        walkableCells.add(row to col)
                    }
                    else -> {
                        walkableCells.add(row to col)
                    }
                }
            }
        }
    }

    fun cellCenterX(col: Int): Float = (col - GRID_SIZE / 2f + 0.5f) * CELL_SIZE
    fun cellCenterZ(row: Int): Float = (row - GRID_SIZE / 2f + 0.5f) * CELL_SIZE

    fun worldToCell(x: Float, z: Float): Pair<Int, Int> {
        val col = ((x / CELL_SIZE) + GRID_SIZE / 2f).toInt().coerceIn(0, GRID_SIZE - 1)
        val row = ((z / CELL_SIZE) + GRID_SIZE / 2f).toInt().coerceIn(0, GRID_SIZE - 1)
        return row to col
    }

    fun isCellWalkable(row: Int, col: Int): Boolean {
        if (row !in 0 until GRID_SIZE || col !in 0 until GRID_SIZE) return false
        return !blocked[row][col]
    }

    fun isBunkerCell(row: Int, col: Int): Boolean {
        if (row !in 0 until GRID_SIZE || col !in 0 until GRID_SIZE) return false
        for (dr in -1..1) {
            for (dc in -1..1) {
                val r = row + dr
                val c = col + dc
                if (r in 0 until GRID_SIZE && c in 0 until GRID_SIZE && LAYOUT[r][c] == '#') {
                    return true
                }
            }
        }
        return false
    }

    fun resolveCircleCollision(x: Float, z: Float, radius: Float): Pair<Float, Float> {
        var rx = x
        var rz = z
        // 2 passes for clean corner sliding
        repeat(2) {
            for (obs in obstacles) {
                val closestX = max(obs.minX, min(rx, obs.maxX))
                val closestZ = max(obs.minZ, min(rz, obs.maxZ))
                val dx = rx - closestX
                val dz = rz - closestZ
                val distSq = dx * dx + dz * dz
                if (distSq < radius * radius) {
                    val dist = sqrt(distSq)
                    if (dist > 0.0001f) {
                        val push = radius - dist
                        rx += (dx / dist) * push
                        rz += (dz / dist) * push
                    } else {
                        // Inside AABB fallback: push out along shallowest axis
                        val leftPen = abs(rx - obs.minX)
                        val rightPen = abs(obs.maxX - rx)
                        val topPen = abs(rz - obs.minZ)
                        val botPen = abs(obs.maxZ - rz)
                        val minPen = minOf(leftPen, rightPen, topPen, botPen)
                        when (minPen) {
                            leftPen -> rx = obs.minX - radius
                            rightPen -> rx = obs.maxX + radius
                            topPen -> rz = obs.minZ - radius
                            else -> rz = obs.maxZ + radius
                        }
                    }
                }
            }
        }
        return rx to rz
    }

    fun hasLineOfSight(x1: Float, z1: Float, x2: Float, z2: Float): Boolean {
        val dx = x2 - x1
        val dz = z2 - z1
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.25f) return true
        val steps = (dist / 0.45f).toInt().coerceAtLeast(2)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val px = x1 + dx * t
            val pz = z1 + dz * t
            val (r, c) = worldToCell(px, pz)
            if (!isCellWalkable(r, c)) {
                // Check fine obstacle bounds for thinner trees/pillars
                for (obs in obstacles) {
                    if (px >= obs.minX && px <= obs.maxX && pz >= obs.minZ && pz <= obs.maxZ) {
                        return false
                    }
                }
            }
        }
        return true
    }

    /**
     * BFS shortest path on the grid from (startX, startZ) to (targetX, targetZ),
     * returning the next world-space waypoint (x, z) to move toward.
     */
    fun findNextWaypoint(
        startX: Float,
        startZ: Float,
        targetX: Float,
        targetZ: Float
    ): Pair<Float, Float> {
        val (sr, sc) = worldToCell(startX, startZ)
        val (tr, tc) = worldToCell(targetX, targetZ)
        if (sr == tr && sc == tc) return targetX to targetZ

        val visited = Array(GRID_SIZE) { BooleanArray(GRID_SIZE) }
        val parentRow = Array(GRID_SIZE) { IntArray(GRID_SIZE) { -1 } }
        val parentCol = Array(GRID_SIZE) { IntArray(GRID_SIZE) { -1 } }
        val queue = ArrayDeque<Pair<Int, Int>>()

        visited[sr][sc] = true
        queue.add(sr to sc)

        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        var found = false

        while (queue.isNotEmpty()) {
            val (r, c) = queue.removeFirst()
            if (r == tr && c == tc) {
                found = true
                break
            }
            for ((dr, dc) in dirs) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE &&
                    !visited[nr][nc] && isCellWalkable(nr, nc)
                ) {
                    visited[nr][nc] = true
                    parentRow[nr][nc] = r
                    parentCol[nr][nc] = c
                    queue.add(nr to nc)
                }
            }
        }

        if (!found) return targetX to targetZ

        // Backtrack from target to find immediate neighbor of start
        var curR = tr
        var curC = tc
        while (true) {
            val pr = parentRow[curR][curC]
            val pc = parentCol[curR][curC]
            if (pr == -1 || (pr == sr && pc == sc)) break
            curR = pr
            curC = pc
        }
        return cellCenterX(curC) to cellCenterZ(curR)
    }
}
