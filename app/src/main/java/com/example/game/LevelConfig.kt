package com.example.game

enum class GateMode {
    WIDE_OPEN,
    STANDARD,
    NARROW,
    SPLIT_DEFLECT,
    PULSING_GATE,
}

enum class MoundShape {
    CIRCLE,
    TWIN_LOBE,
    DIAMOND,
    HEX_CRYSTAL,
    TRI_CORE,
    BOSS_GEOMETRIC,
}

enum class PackingPattern {
    HEX_GRID,
    CONCENTRIC_RINGS,
    SPIRAL_SHELL,
    ARMORED_LAYERS,
    CLUSTER_ORBIT,
    BOSS_RING,
}

enum class ActModifier {
    NONE,
    BOUNCY_PEGS,
    STRONG_MOUND,
    GRAVITY_WELL,
    OSCILLATING_CLUSTERS,
    CHAIN_FUSE,
    MULTIPLIER_GATES,
    PULSING_ARENA,
    ARMORED_NODES,
    BOSS_CORE,
}

enum class GamePhase {
    READY,
    PLAYING,
    PAUSED,
    FAILED,
    VICTORY,
    GRAND_VICTORY,
    LEVEL_SELECT,
    LEADERBOARD,
}

data class LeaderboardEntry(
    val id: Long,
    val score: Int,
    val levelIndex: Int,
    val actTitleFa: String,
    val maxBalls: Int,
    val stars: Int,
    val isVictory: Boolean,
    val timestampMs: Long,
)

data class ActInfo(
    val actNumber: Int,
    val titleFa: String,
    val subtitleFa: String,
    val startLevel: Int,
    val endLevel: Int,
    val accentHex: Long,
)

data class TargetDef(
    val x: Float,
    val y: Float,
    val radius: Float,
    val hp: Int,
    val isFuse: Boolean = false,
    val isWeakPoint: Boolean = false,
    val orbitAngle: Float = 0f,
    val orbitRadius: Float = 0f,
)

data class PegDef(
    val x: Float,
    val y: Float,
    val radius: Float,
    val isBumper: Boolean = false,
    val isMultiplier: Boolean = false,
)

data class RailDef(
    val ax: Float,
    val ay: Float,
    val bx: Float,
    val by: Float,
    val radius: Float,
    val restitution: Float,
    val isSpeedPad: Boolean = false,
)

data class MoundCircle(
    val ox: Float,
    val oy: Float,
    val radius: Float,
)

data class LevelConfig(
    val levelIndex: Int, // 1..100
    val actNumber: Int,  // 1..10
    val actTitleFa: String,
    val seed: Int,
    val arenaCenterX: Float,
    val arenaCenterY: Float,
    val arenaRadius: Float,
    val gateMode: GateMode,
    val gateHalfAngleRad: Float,
    val moundShape: MoundShape,
    val moundScale: Float,
    val moundCircles: List<MoundCircle>,
    val targets: List<TargetDef>,
    val pegs: List<PegDef>,
    val rails: List<RailDef>,
    val gravity: Float,
    val wallRestitution: Float,
    val targetRestitution: Float,
    val pegRestitution: Float,
    val paddleRestitution: Float,
    val ballRadius: Float,
    val baseSpeed: Float,
    val minSpeed: Float,
    val maxSpeed: Float,
    val spawnPerBreak: Int,
    val maxBallsCap: Int,
    val paddleY: Float,
    val paddleWidth: Float,
    val wideDurationMs: Long,
    val wideCooldownMs: Long,
    val actModifier: ActModifier,
    val isBossLevel: Boolean,
    val bossWeakPoints: Int,
)

data class HudSnapshot(
    val levelIndex: Int = 1,
    val actNumber: Int = 1,
    val actTitleFa: String = "آبشار نخست",
    val clearedTargets: Int = 0,
    val totalTargets: Int = 0,
    val activeBalls: Int = 1,
    val maxBallsSeen: Int = 1,
    val attempt: Int = 1,
    val score: Int = 0,
    val nextBallCurrent: Int = 0,
    val nextBallThreshold: Int = 200,
    val ballJustUnlocked: Boolean = false,
    val wideActive: Boolean = false,
    val wideEnergy: Float = 1f, // 0..1 ready gauge or active remaining
    val wideCooldownRemaining: Float = 0f,
    val comboCount: Int = 0,
    val starsEarned: Int = 0,
    val phase: GamePhase = GamePhase.READY,
    val isBossLevel: Boolean = false,
    val bossHpRemaining: Int = 0,
    val bossHpTotal: Int = 0,
)
