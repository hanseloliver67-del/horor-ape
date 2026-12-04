package com.example.game.engine

import com.example.game.model.BatteryPickup
import com.example.game.model.Difficulty
import com.example.game.model.FuseNode
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.MonsterState
import com.example.game.world.HorrorMap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class RenderSnapshot(
    val phase: GamePhase,
    val time: Float,
    val camX: Float,
    val camY: Float,
    val camZ: Float,
    val camYaw: Float,
    val camPitch: Float,
    val flashlightIntensity: Float,
    val fogDensity: Float,
    val dangerLevel: Float,
    val armBobX: Float,
    val armBobY: Float,
    val leftArmSwingDeg: Float,
    val rightArmSwingDeg: Float,
    val monsterX: Float,
    val monsterY: Float,
    val monsterZ: Float,
    val monsterYawDeg: Float,
    val monsterBodyTiltDeg: Float,
    val monsterHunchDeg: Float,
    val monsterJawOpenDeg: Float,
    val monsterLeftArmPitchDeg: Float,
    val monsterRightArmPitchDeg: Float,
    val fuses: List<FuseNode>,
    val batteries: List<BatteryPickup>,
    val exitX: Float,
    val exitZ: Float,
    val exitUnlocked: Boolean,
    val pointLights: List<RenderPointLight>
)

interface GameEventsListener {
    fun onHudUpdated(hud: GameHudState)
    fun onFlashlightToggled(on: Boolean)
    fun onFuseCollected(count: Int, total: Int)
    fun onBatteryPickedUp()
    fun onExitUnlocked()
    fun onPlayerEscaped(survivalSeconds: Float)
    fun onMonsterRoar()
    fun onMonsterStep(distance: Float)
    fun onPlayerStep(sprinting: Boolean)
    fun onBrutalKill()
}

class GameSimulation(
    private val listener: GameEventsListener
) {
    val map = HorrorMap()

    private val lock = Any()

    // Core simulation state
    private var phase = GamePhase.TITLE
    private var difficulty = Difficulty.STALKER
    private var simTime = 0f
    private var survivalSeconds = 0f

    // Player state
    private var playerX = map.playerSpawnX
    private var playerY = 0f
    private var playerZ = map.playerSpawnZ
    private var playerVy = 0f
    private var playerYaw = 0f // 0 = facing -Z (North)
    private var playerPitch = 0f
    private var battery = 100f
    private var stamina = 100f
    private var flashlightOn = true
    private var sprintingInput = false
    private var moveInputX = 0f
    private var moveInputY = 0f
    private var walkPhase = 0f
    private var lastPlayerStepCycle = 0
    private var lungeBoostTimer = 0f
    private var armLungeAnim = 0f

    // Monster state
    private var monsterX = map.monsterSpawnX
    private var monsterY = 0f
    private var monsterZ = map.monsterSpawnZ
    private var monsterYawDeg = 180f
    private var monsterState = MonsterState.PATROL
    private var monsterArmPhase = 0f
    private var lastMonsterStepCycle = 0
    private var monsterTargetX = map.playerSpawnX
    private var monsterTargetZ = map.playerSpawnZ
    private var patrolWaypointX = map.cellCenterX(11)
    private var patrolWaypointZ = map.cellCenterZ(11)
    private var pathRefreshTimer = 0f
    private var nextGridStepX = map.monsterSpawnX
    private var nextGridStepZ = map.monsterSpawnZ
    private var loseSightTimer = 0f
    private var roarCooldown = 0f

    // Jumpscare & feedback state
    private var jumpscareTimer = 0f
    private var statusBanner = ""
    private var statusBannerTimer = 0f

    // World collectibles
    private var fuses = map.initialFuses.map { it.copy() }.toMutableList()
    private var batteries = map.initialBatteries.map { it.copy() }.toMutableList()
    private var exitUnlocked = false

    // Persistent meta stats synced from ViewModel
    private var bestEscapeSeconds: Float? = null
    private var totalDeaths = 0
    private var totalEscapes = 0
    private var audioMuted = false

    private var hudEmitAccum = 0f

    fun syncMetaStats(best: Float?, deaths: Int, escapes: Int, muted: Boolean) {
        synchronized(lock) {
            bestEscapeSeconds = best
            totalDeaths = deaths
            totalEscapes = escapes
            audioMuted = muted
        }
    }

    fun startNewRun(diff: Difficulty) {
        synchronized(lock) {
            difficulty = diff
            phase = GamePhase.PLAYING
            simTime = 0f
            survivalSeconds = 0f

            playerX = map.playerSpawnX
            playerY = 0f
            playerZ = map.playerSpawnZ
            playerVy = 0f
            playerYaw = 0f
            playerPitch = 0f
            battery = 100f
            stamina = 100f
            flashlightOn = true
            sprintingInput = false
            moveInputX = 0f
            moveInputY = 0f
            walkPhase = 0f
            lastPlayerStepCycle = 0
            lungeBoostTimer = 0f
            armLungeAnim = 0f

            monsterX = map.monsterSpawnX
            monsterY = 0f
            monsterZ = map.monsterSpawnZ
            monsterYawDeg = 180f
            monsterState = MonsterState.PATROL
            monsterArmPhase = 0f
            lastMonsterStepCycle = 0
            pickNewPatrolTarget()
            nextGridStepX = patrolWaypointX
            nextGridStepZ = patrolWaypointZ
            pathRefreshTimer = 0f
            loseSightTimer = 0f
            roarCooldown = 0f
            jumpscareTimer = 0f

            fuses = map.initialFuses.map { it.copy(collected = false) }.toMutableList()
            batteries = map.initialBatteries.map { it.copy(active = true, respawnTimer = 0f) }.toMutableList()
            exitUnlocked = false
            setBanner("RESTORE ALL 5 FUSES TO UNLOCK THE BLAST GATE", 4.5f)
            emitHud()
        }
    }

    fun pauseGame() {
        synchronized(lock) {
            if (phase == GamePhase.PLAYING) {
                phase = GamePhase.PAUSED
                moveInputX = 0f
                moveInputY = 0f
                sprintingInput = false
                emitHud()
            }
        }
    }

    fun resumeGame() {
        synchronized(lock) {
            if (phase == GamePhase.PAUSED) {
                phase = GamePhase.PLAYING
                emitHud()
            }
        }
    }

    fun returnToTitle() {
        synchronized(lock) {
            phase = GamePhase.TITLE
            moveInputX = 0f
            moveInputY = 0f
            sprintingInput = false
            emitHud()
        }
    }

    fun setMoveInput(x: Float, y: Float) {
        synchronized(lock) {
            moveInputX = x.coerceIn(-1f, 1f)
            moveInputY = y.coerceIn(-1f, 1f)
        }
    }

    fun addLookDelta(deltaYawDeg: Float, deltaPitchDeg: Float) {
        synchronized(lock) {
            if (phase != GamePhase.PLAYING) return
            playerYaw = (playerYaw + deltaYawDeg) % 360f
            playerPitch = (playerPitch + deltaPitchDeg).coerceIn(-68f, 68f)
        }
    }

    fun setSprinting(sprinting: Boolean) {
        synchronized(lock) {
            sprintingInput = sprinting
        }
    }

    fun toggleFlashlight() {
        synchronized(lock) {
            if (phase != GamePhase.PLAYING) return
            if (battery <= 0.5f && !flashlightOn) {
                setBanner("FLASHLIGHT BATTERY DEPLETED!", 2.0f)
                return
            }
            flashlightOn = !flashlightOn
            listener.onFlashlightToggled(flashlightOn)
            emitHud()
        }
    }

    fun triggerJumpDash() {
        synchronized(lock) {
            if (phase != GamePhase.PLAYING) return
            if (playerY <= 0.02f && stamina >= 12f) {
                playerVy = 5.3f
                lungeBoostTimer = 0.28f
                armLungeAnim = 1.0f
                stamina = (stamina - 14f).coerceAtLeast(0f)
            }
        }
    }

    fun interact() {
        synchronized(lock) {
            if (phase != GamePhase.PLAYING) return
            // Check nearest fuse
            for (i in fuses.indices) {
                val f = fuses[i]
                if (!f.collected && dist2D(playerX, playerZ, f.x, f.z) < 2.65f) {
                    fuses[i] = f.copy(collected = true)
                    val count = fuses.count { it.collected }
                    listener.onFuseCollected(count, fuses.size)
                    // Electrical surge alerts monster if moderately close
                    if (dist2D(monsterX, monsterZ, f.x, f.z) < 26f && monsterState == MonsterState.PATROL) {
                        monsterState = MonsterState.INVESTIGATE
                        monsterTargetX = f.x
                        monsterTargetZ = f.z
                        pathRefreshTimer = 0f
                    }
                    if (count >= fuses.size) {
                        exitUnlocked = true
                        listener.onExitUnlocked()
                        setBanner("BLAST GATE UNLOCKED! RUN NORTH TO ESCAPE!", 5.0f)
                        // Monster becomes frantic when exit opens
                        if (monsterState == MonsterState.PATROL) {
                            monsterState = MonsterState.INVESTIGATE
                            monsterTargetX = map.exitX
                            monsterTargetZ = map.exitZ
                        }
                    } else {
                        setBanner("FUSE ${count}/${fuses.size} ONLINE — ${f.label}", 3.0f)
                    }
                    emitHud()
                    return
                }
            }
            // Check Exit Gate
            if (dist2D(playerX, playerZ, map.exitX, map.exitZ) < 3.0f) {
                if (exitUnlocked) {
                    phase = GamePhase.ESCAPED
                    totalEscapes++
                    val prevBest = bestEscapeSeconds
                    if (prevBest == null || survivalSeconds < prevBest) {
                        bestEscapeSeconds = survivalSeconds
                    }
                    listener.onPlayerEscaped(survivalSeconds)
                    emitHud()
                } else {
                    val remaining = fuses.count { !it.collected }
                    setBanner("GATE LOCKED — $remaining FUSES REMAINING", 2.5f)
                    emitHud()
                }
            }
        }
    }

    fun step(dt: Float) {
        synchronized(lock) {
            simTime += dt

            if (statusBannerTimer > 0f) {
                statusBannerTimer -= dt
                if (statusBannerTimer <= 0f) statusBanner = ""
            }

            if (phase == GamePhase.TITLE) {
                // Slow cinematic camera drift on title background if GL runs behind
                playerYaw = (playerYaw + dt * 6f) % 360f
                return
            }

            if (phase == GamePhase.PAUSED || phase == GamePhase.DEAD || phase == GamePhase.ESCAPED) {
                return
            }

            if (phase == GamePhase.JUMPSCARE) {
                jumpscareTimer += dt
                monsterArmPhase += dt * 18f
                // Violent snap toward monster face
                val dx = playerX - monsterX
                val dz = playerZ - monsterZ
                val faceYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                monsterYawDeg = faceYaw
                // Position player camera straight in front of monster's snarling skull
                val lookYawToMonster = (faceYaw + 180f) % 360f
                playerYaw = lookYawToMonster
                playerPitch = 14f + sin(jumpscareTimer * 52f) * 6f

                hudEmitAccum += dt
                if (hudEmitAccum >= 0.03f) {
                    hudEmitAccum = 0f
                    emitHud()
                }

                if (jumpscareTimer >= 1.65f) {
                    phase = GamePhase.DEAD
                    totalDeaths++
                    emitHud()
                }
                return
            }

            // PLAYING state
            survivalSeconds += dt
            roarCooldown = (roarCooldown - dt).coerceAtLeast(0f)
            armLungeAnim = (armLungeAnim - dt * 3.2f).coerceAtLeast(0f)

            stepPlayer(dt)
            stepCollectibles(dt)
            stepMonster(dt)

            hudEmitAccum += dt
            if (hudEmitAccum >= 0.06f) {
                hudEmitAccum = 0f
                emitHud()
            }
        }
    }

    private fun stepPlayer(dt: Float) {
        val moving = (moveInputX * moveInputX + moveInputY * moveInputY) > 0.02f
        val canSprint = sprintingInput && moving && stamina > 1f
        if (canSprint) {
            stamina = (stamina - 22f * dt).coerceAtLeast(0f)
        } else {
            val regen = if (moving) 11f else 20f
            stamina = (stamina + regen * dt).coerceAtMost(100f)
        }

        if (lungeBoostTimer > 0f) {
            lungeBoostTimer -= dt
        }

        val baseSpeed = if (canSprint) 6.3f else 3.9f
        val speed = baseSpeed + if (lungeBoostTimer > 0f) 2.2f else 0f

        val yawRad = Math.toRadians(playerYaw.toDouble())
        val forwardX = sin(yawRad).toFloat()
        val forwardZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()

        // Joystick Y up (+1) moves forward; X right (+1) strafes right
        var vx = (forwardX * moveInputY + rightX * moveInputX)
        var vz = (forwardZ * moveInputY + rightZ * moveInputX)
        val len = sqrt(vx * vx + vz * vz)
        if (len > 1f) {
            vx /= len
            vz /= len
        }

        val nextX = playerX + vx * speed * dt
        val nextZ = playerZ + vz * speed * dt
        val (resolvedX, resolvedZ) = map.resolveCircleCollision(nextX, nextZ, 0.48f)
        playerX = resolvedX
        playerZ = resolvedZ

        // Vertical jump / gravity
        if (playerY > 0f || playerVy > 0f) {
            playerVy -= 15.5f * dt
            playerY += playerVy * dt
            if (playerY <= 0f) {
                playerY = 0f
                playerVy = 0f
            }
        }

        // Walk bob & footstep audio
        if (moving && playerY <= 0.02f) {
            val stepRate = if (canSprint) 12.5f else 8.0f
            walkPhase += dt * stepRate
            val cycle = (walkPhase / PI).toInt()
            if (cycle != lastPlayerStepCycle) {
                lastPlayerStepCycle = cycle
                listener.onPlayerStep(canSprint)
            }
        } else {
            walkPhase += dt * 1.4f
        }

        // Flashlight battery drain
        if (flashlightOn) {
            battery = (battery - difficulty.batteryDrainRate * dt).coerceAtLeast(0f)
            if (battery <= 0f) {
                flashlightOn = false
                listener.onFlashlightToggled(false)
                setBanner("FLASHLIGHT DEAD! FIND A BATTERY PACK", 3.5f)
            }
        }
    }

    private fun stepCollectibles(dt: Float) {
        // Auto-pickup battery packs when walking over them
        for (i in batteries.indices) {
            val bat = batteries[i]
            if (bat.active) {
                if (dist2D(playerX, playerZ, bat.x, bat.z) < 1.35f) {
                    batteries[i] = bat.copy(active = false, respawnTimer = 32f)
                    battery = (battery + 48f).coerceAtMost(100f)
                    if (!flashlightOn && battery > 10f) {
                        flashlightOn = true
                    }
                    listener.onBatteryPickedUp()
                    setBanner("BATTERY +48% RECHARGED", 2.2f)
                    emitHud()
                }
            } else {
                val rem = bat.respawnTimer - dt
                if (rem <= 0f) {
                    batteries[i] = bat.copy(active = true, respawnTimer = 0f)
                } else {
                    batteries[i] = bat.copy(respawnTimer = rem)
                }
            }
        }
    }

    private fun stepMonster(dt: Float) {
        val distToPlayer = dist2D(monsterX, monsterZ, playerX, playerZ)
        val hasLos = distToPlayer < 26f && map.hasLineOfSight(monsterX, monsterZ, playerX, playerZ)

        // Detection range depends on whether player's flashlight is on and whether sprinting
        val sightRange = if (flashlightOn) 21.5f else 9.0f
        val playerMovingFast = sprintingInput && (moveInputX * moveInputX + moveInputY * moveInputY) > 0.1f
        val hearRange = if (playerMovingFast) 13.5f else 4.2f

        val seesPlayer = hasLos && distToPlayer <= sightRange
        val hearsPlayer = distToPlayer <= hearRange

        when {
            seesPlayer -> {
                if (monsterState == MonsterState.PATROL || monsterState == MonsterState.INVESTIGATE) {
                    if (roarCooldown <= 0f) {
                        listener.onMonsterRoar()
                        roarCooldown = 5.5f
                    }
                }
                monsterState = if (distToPlayer < 7.5f) MonsterState.LUNGE else MonsterState.HUNT
                monsterTargetX = playerX
                monsterTargetZ = playerZ
                loseSightTimer = 4.5f
            }
            hearsPlayer -> {
                if (monsterState == MonsterState.PATROL) {
                    monsterState = MonsterState.INVESTIGATE
                }
                monsterTargetX = playerX
                monsterTargetZ = playerZ
                loseSightTimer = 3.5f
            }
            monsterState == MonsterState.HUNT || monsterState == MonsterState.LUNGE -> {
                loseSightTimer -= dt
                if (loseSightTimer <= 0f) {
                    monsterState = MonsterState.INVESTIGATE
                }
            }
            monsterState == MonsterState.INVESTIGATE -> {
                if (dist2D(monsterX, monsterZ, monsterTargetX, monsterTargetZ) < 1.8f) {
                    monsterState = MonsterState.PATROL
                    pickNewPatrolTarget()
                }
            }
            else -> {
                if (dist2D(monsterX, monsterZ, patrolWaypointX, patrolWaypointZ) < 2.0f) {
                    pickNewPatrolTarget()
                }
                monsterTargetX = patrolWaypointX
                monsterTargetZ = patrolWaypointZ
            }
        }

        // Refresh BFS path periodically
        pathRefreshTimer -= dt
        if (pathRefreshTimer <= 0f || dist2D(monsterX, monsterZ, nextGridStepX, nextGridStepZ) < 0.7f) {
            pathRefreshTimer = if (monsterState == MonsterState.HUNT || monsterState == MonsterState.LUNGE) 0.22f else 0.55f
            if (hasLos && (monsterState == MonsterState.HUNT || monsterState == MonsterState.LUNGE)) {
                nextGridStepX = playerX
                nextGridStepZ = playerZ
            } else {
                val (wx, wz) = map.findNextWaypoint(monsterX, monsterZ, monsterTargetX, monsterTargetZ)
                nextGridStepX = wx
                nextGridStepZ = wz
            }
        }

        val speed = when (monsterState) {
            MonsterState.PATROL -> difficulty.monsterPatrolSpeed
            MonsterState.INVESTIGATE -> (difficulty.monsterPatrolSpeed + difficulty.monsterHuntSpeed) * 0.52f
            MonsterState.HUNT -> difficulty.monsterHuntSpeed
            MonsterState.LUNGE -> difficulty.monsterLungeSpeed
        }

        val dirX = nextGridStepX - monsterX
        val dirZ = nextGridStepZ - monsterZ
        val dirLen = sqrt(dirX * dirX + dirZ * dirZ).coerceAtLeast(0.0001f)
        val stepX = (dirX / dirLen) * speed * dt
        val stepZ = (dirZ / dirLen) * speed * dt

        val (rmx, rmz) = map.resolveCircleCollision(monsterX + stepX, monsterZ + stepZ, 0.62f)
        monsterX = rmx
        monsterZ = rmz

        // Smoothly turn monster toward movement direction (+Z local forward)
        val targetYaw = Math.toDegrees(atan2(dirX.toDouble(), dirZ.toDouble())).toFloat()
        monsterYawDeg = lerpAngleDeg(monsterYawDeg, targetYaw, (dt * 8.5f).coerceAtMost(1f))

        // Gorilla-Tag knuckle-walk arm swing cycle
        monsterArmPhase += dt * speed * 1.65f
        val mStepCycle = (monsterArmPhase / PI).toInt()
        if (mStepCycle != lastMonsterStepCycle) {
            lastMonsterStepCycle = mStepCycle
            if (distToPlayer < 28f) {
                listener.onMonsterStep(distToPlayer)
            }
        }

        // Check Brutal Kill Trigger!
        if (distToPlayer < 1.38f && map.hasLineOfSight(monsterX, monsterZ, playerX, playerZ)) {
            triggerBrutalJumpscare()
        }
    }

    private fun triggerBrutalJumpscare() {
        phase = GamePhase.JUMPSCARE
        jumpscareTimer = 0f
        // Place monster 0.95m directly in front of player for terrifying close-up
        val dx = playerX - monsterX
        val dz = playerZ - monsterZ
        val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        monsterX = playerX - (dx / d) * 0.96f
        monsterZ = playerZ - (dz / d) * 0.96f
        listener.onBrutalKill()
        emitHud()
    }

    private fun pickNewPatrolTarget() {
        val cells = map.walkableCells
        if (cells.isEmpty()) return
        val (r, c) = cells[Random.nextInt(cells.size)]
        patrolWaypointX = map.cellCenterX(c)
        patrolWaypointZ = map.cellCenterZ(r)
    }

    private fun setBanner(text: String, duration: Float) {
        statusBanner = text
        statusBannerTimer = duration
    }

    fun snapshot(): RenderSnapshot {
        synchronized(lock) {
            val dist = dist2D(playerX, playerZ, monsterX, monsterZ)
            val danger = ((18f - dist) / 16f).coerceIn(0f, 1f)

            // Flashlight intensity + terrifying horror flicker when monster is close
            var spotIntensity = if (flashlightOn) (0.35f + 0.65f * (battery / 100f).coerceIn(0f, 1f)) else 0f
            if (flashlightOn && danger > 0.35f) {
                val flicker = sin(simTime * 47f) * sin(simTime * 19f)
                if (flicker > 0.42f - danger * 0.25f) {
                    spotIntensity *= 0.15f
                }
            }
            if (phase == GamePhase.JUMPSCARE) {
                // Strobing red-white horror glare on monster's face
                spotIntensity = if (((jumpscareTimer * 18f).toInt() % 2) == 0) 1.35f else 0.45f
            }

            // Camera position + subtle run bob + proximity ground shake
            val moving = (moveInputX * moveInputX + moveInputY * moveInputY) > 0.02f
            val bobAmp = if (moving && phase == GamePhase.PLAYING) (if (sprintingInput) 0.075f else 0.042f) else 0.008f
            val bobY = sin(walkPhase) * bobAmp
            val shakeAmp = when {
                phase == GamePhase.JUMPSCARE -> 0.085f
                danger > 0.45f -> (danger - 0.45f) * 0.045f
                else -> 0f
            }
            val shakeX = sin(simTime * 61f) * shakeAmp
            val shakeY = cos(simTime * 53f) * shakeAmp

            val eyeHeight = if (phase == GamePhase.JUMPSCARE) 1.95f else (1.72f + playerY)
            val camX = playerX + shakeX
            val camY = eyeHeight + bobY + shakeY
            val camZ = playerZ

            // Monster Gorilla-Tag arm animations
            val leftArmDeg: Float
            val rightArmDeg: Float
            val bodyTilt: Float
            val hunchDeg: Float
            val jawDeg: Float
            if (phase == GamePhase.JUMPSCARE) {
                // Both clawed arms lunge violently straight into the player's face!
                val thrash = sin(jumpscareTimer * 36f) * 18f
                leftArmDeg = -102f + thrash
                rightArmDeg = -102f - thrash
                bodyTilt = sin(jumpscareTimer * 28f) * 7f
                hunchDeg = 12f
                jawDeg = 46f + sin(jumpscareTimer * 40f) * 10f
            } else if (monsterState == MonsterState.LUNGE) {
                // Savage double-arm Gorilla gallop
                leftArmDeg = -65f + sin(monsterArmPhase) * 45f
                rightArmDeg = -65f + sin(monsterArmPhase + 0.6f) * 45f
                bodyTilt = sin(monsterArmPhase) * 7.5f
                hunchDeg = 18f
                jawDeg = 34f + sin(simTime * 16f) * 8f
            } else {
                // Eerie heavy knuckle-walk alternating arm swing
                leftArmDeg = -28f + sin(monsterArmPhase) * 52f
                rightArmDeg = -28f - sin(monsterArmPhase) * 52f
                bodyTilt = sin(monsterArmPhase) * 5.5f
                hunchDeg = 12f
                jawDeg = if (monsterState == MonsterState.HUNT) 28f + sin(simTime * 11f) * 6f else 8f + sin(simTime * 3f) * 4f
            }

            // First-person player arm bob & lunge swing
            val armBobX = sin(walkPhase * 0.5f) * (if (moving) 0.025f else 0.005f)
            val armBobY = cos(walkPhase) * (if (moving) 0.022f else 0.004f)
            val lungeDeg = armLungeAnim * -45f

            // Build up to 6 closest point lights (monster eye crimson glow + exit beacon + nearest fuses)
            val lights = ArrayList<RenderPointLight>(6)
            lights.add(
                RenderPointLight(
                    x = monsterX,
                    y = 2.25f,
                    z = monsterZ,
                    r = 1.0f,
                    g = 0.08f,
                    b = 0.12f,
                    radius = if (phase == GamePhase.JUMPSCARE) 6.5f else 4.2f
                )
            )
            lights.add(
                RenderPointLight(
                    x = map.exitX,
                    y = 2.4f,
                    z = map.exitZ - 0.9f,
                    r = if (exitUnlocked) 0.2f else 0.95f,
                    g = if (exitUnlocked) 0.95f else 0.12f,
                    b = if (exitUnlocked) 0.5f else 0.16f,
                    radius = 7.5f
                )
            )
            val sortedFuses = fuses.sortedBy { dist2D(playerX, playerZ, it.x, it.z) }
            for (f in sortedFuses) {
                if (lights.size >= 6) break
                lights.add(
                    RenderPointLight(
                        x = f.x,
                        y = 1.6f,
                        z = f.z,
                        r = if (f.collected) 0.18f else 1.0f,
                        g = if (f.collected) 0.95f else 0.18f,
                        b = if (f.collected) 0.52f else 0.14f,
                        radius = 4.8f
                    )
                )
            }

            return RenderSnapshot(
                phase = phase,
                time = simTime,
                camX = camX,
                camY = camY,
                camZ = camZ,
                camYaw = playerYaw,
                camPitch = playerPitch,
                flashlightIntensity = spotIntensity,
                fogDensity = difficulty.fogDensity,
                dangerLevel = danger,
                armBobX = armBobX,
                armBobY = armBobY,
                leftArmSwingDeg = lungeDeg,
                rightArmSwingDeg = lungeDeg * 0.65f,
                monsterX = monsterX,
                monsterY = monsterY,
                monsterZ = monsterZ,
                monsterYawDeg = monsterYawDeg,
                monsterBodyTiltDeg = bodyTilt,
                monsterHunchDeg = hunchDeg,
                monsterJawOpenDeg = jawDeg,
                monsterLeftArmPitchDeg = leftArmDeg,
                monsterRightArmPitchDeg = rightArmDeg,
                fuses = fuses.toList(),
                batteries = batteries.toList(),
                exitX = map.exitX,
                exitZ = map.exitZ,
                exitUnlocked = exitUnlocked,
                pointLights = lights
            )
        }
    }

    private fun emitHud() {
        val dist = dist2D(playerX, playerZ, monsterX, monsterZ)
        val danger = ((18f - dist) / 16f).coerceIn(0f, 1f)
        val nearFuse = fuses.firstOrNull { !it.collected && dist2D(playerX, playerZ, it.x, it.z) < 2.65f }?.id
        val nearExit = dist2D(playerX, playerZ, map.exitX, map.exitZ) < 3.0f
        val bpm = (64 + (danger * 108f)).toInt()
        val cause = when {
            !flashlightOn && battery <= 1f -> "BLINDED IN THE DARK — SUBJECT-09 AMBUSHED YOU"
            monsterState == MonsterState.LUNGE -> "SAVAGELY MAULED BY SUBJECT-09'S CLAWS"
            else -> "HUNTED DOWN & TORN APART BY SUBJECT-09"
        }

        listener.onHudUpdated(
            GameHudState(
                phase = phase,
                difficulty = difficulty,
                battery = battery,
                stamina = stamina,
                flashlightOn = flashlightOn,
                isSprinting = sprintingInput && stamina > 1f,
                fusesCollected = fuses.count { it.collected },
                totalFuses = fuses.size,
                exitUnlocked = exitUnlocked,
                monsterDistance = dist,
                monsterState = monsterState,
                dangerLevel = danger,
                survivalSeconds = survivalSeconds,
                bestEscapeSeconds = bestEscapeSeconds,
                totalDeaths = totalDeaths,
                totalEscapes = totalEscapes,
                audioMuted = audioMuted,
                statusBanner = statusBanner,
                nearFuseId = nearFuse,
                nearExit = nearExit,
                deathCause = cause,
                jumpscareProgress = (jumpscareTimer / 1.65f).coerceIn(0f, 1f),
                hitFlash = if (phase == GamePhase.JUMPSCARE) {
                    (0.55f + 0.45f * absSin(jumpscareTimer * 18f))
                } else 0f,
                bpm = bpm,
                isNewRecord = phase == GamePhase.ESCAPED && bestEscapeSeconds == survivalSeconds
            )
        )
    }

    private fun absSin(v: Float): Float {
        val s = sin(v)
        return if (s < 0f) -s else s
    }

    private fun dist2D(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    private fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return from + diff * t
    }
}
