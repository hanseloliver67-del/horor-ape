package com.example.game.model

enum class Difficulty(
    val label: String,
    val monsterPatrolSpeed: Float,
    val monsterHuntSpeed: Float,
    val monsterLungeSpeed: Float,
    val batteryDrainRate: Float,
    val fogDensity: Float
) {
    STALKER(
        label = "STALKER",
        monsterPatrolSpeed = 2.75f,
        monsterHuntSpeed = 4.95f,
        monsterLungeSpeed = 6.2f,
        batteryDrainRate = 1.05f,
        fogDensity = 0.085f
    ),
    NIGHTMARE(
        label = "NIGHTMARE",
        monsterPatrolSpeed = 3.4f,
        monsterHuntSpeed = 5.65f,
        monsterLungeSpeed = 6.95f,
        batteryDrainRate = 1.45f,
        fogDensity = 0.115f
    )
}

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    JUMPSCARE,
    DEAD,
    ESCAPED
}

enum class MonsterState {
    PATROL,
    INVESTIGATE,
    HUNT,
    LUNGE
}

data class FuseNode(
    val id: Int,
    val x: Float,
    val z: Float,
    val label: String,
    val collected: Boolean = false
)

data class BatteryPickup(
    val id: Int,
    val x: Float,
    val z: Float,
    val active: Boolean = true,
    val respawnTimer: Float = 0f
)

enum class ObstacleKind {
    BUNKER_WALL,
    TREE_TRUNK,
    CRATE,
    PILLAR
}

data class ObstacleBox(
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val height: Float,
    val kind: ObstacleKind
)

data class GameHudState(
    val phase: GamePhase = GamePhase.TITLE,
    val difficulty: Difficulty = Difficulty.STALKER,
    val battery: Float = 100f,
    val stamina: Float = 100f,
    val flashlightOn: Boolean = true,
    val isSprinting: Boolean = false,
    val fusesCollected: Int = 0,
    val totalFuses: Int = 5,
    val exitUnlocked: Boolean = false,
    val monsterDistance: Float = 99f,
    val monsterState: MonsterState = MonsterState.PATROL,
    val dangerLevel: Float = 0f,
    val survivalSeconds: Float = 0f,
    val bestEscapeSeconds: Float? = null,
    val totalDeaths: Int = 0,
    val totalEscapes: Int = 0,
    val audioMuted: Boolean = false,
    val statusBanner: String = "",
    val nearFuseId: Int? = null,
    val nearExit: Boolean = false,
    val deathCause: String = "SUBJECT-09 TORE YOU APART IN THE DARK",
    val jumpscareProgress: Float = 0f,
    val hitFlash: Float = 0f,
    val bpm: Int = 64,
    val isNewRecord: Boolean = false
)
