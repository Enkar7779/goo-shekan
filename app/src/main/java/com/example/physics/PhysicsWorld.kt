package com.example.physics

import com.example.game.ActModifier
import com.example.game.AudioEngine
import com.example.game.GamePhase
import com.example.game.Haptics
import com.example.game.HudSnapshot
import com.example.game.LevelConfig
import com.example.game.LevelGenerator
import com.example.game.MoundShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Allocation-free Structure-of-Arrays (SoA) 2D rigid-body physics engine.
 * Fixed timestep: 1/240s, accumulator clamp: 50ms, max 12 substeps/frame.
 * Swept CCD for Arena Ring, Compound Mound SDF, Target Nodes, Pegs, Rails & Kinematic Paddle.
 * Spatial Hash Grid for Ball-vs-Ball up to 360 simultaneous balls with zero GC churn.
 */
class PhysicsWorld(
    private val audio: AudioEngine,
    private val haptics: Haptics,
) {
    companion object {
        const val FIXED_DT = 1f / 240f
        const val MAX_ACCUM = 0.050f
        const val MAX_SUBSTEPS = 12
        const val MAX_BALLS = 380
        const val MAX_TARGETS = 420
        const val MAX_PEGS = 48
        const val MAX_RAILS = 16
        const val MAX_MOUND_CIRCLES = 8
        const val MAX_SPAWN_QUEUE = 512
        const val MAX_PARTICLES = 1200
        const val MAX_SHARDS = 420
        const val MAX_WAVES = 36
        const val TRAIL_LEN = 8
        const val HASH_GRID_W = 24
        const val HASH_GRID_H = 40
        const val HASH_CELL_SIZE = 50f
        const val HASH_SIZE = HASH_GRID_W * HASH_GRID_H
        const val SLOP = 0.05f
        const val RESTITUTION_THRESHOLD = 25f
        const val KILL_MARGIN = 76f
        const val MAX_PADDLE_ANGLE_RAD = (68.0 * PI / 180.0).toFloat()
        const val MIN_UP_SPEED = 460f
        const val MIN_SPEED_FLOOR = 320f
        const val MAX_SPEED_CEIL = 2100f
    }

    // Active Level Config
    lateinit var config: LevelConfig
        private set

    @Volatile
    var phase: GamePhase = GamePhase.READY
        private set

    var attempt: Int = 1
        private set
    var worldTime: Float = 0f
        private set
    var currentArenaRadius: Float = 412f
        private set
    var currentGateHalfAngle: Float = 0.45f
        private set
    var bossAngle: Float = 0f
        private set

    // Balls SoA
    val ballActive = BooleanArray(MAX_BALLS)
    val ballCritical = BooleanArray(MAX_BALLS)
    val ballX = FloatArray(MAX_BALLS)
    val ballY = FloatArray(MAX_BALLS)
    val ballPrevX = FloatArray(MAX_BALLS)
    val ballPrevY = FloatArray(MAX_BALLS)
    val ballVx = FloatArray(MAX_BALLS)
    val ballVy = FloatArray(MAX_BALLS)
    val ballR = FloatArray(MAX_BALLS)
    val ballGrace = IntArray(MAX_BALLS)
    val ballTrailX = FloatArray(MAX_BALLS * TRAIL_LEN)
    val ballTrailY = FloatArray(MAX_BALLS * TRAIL_LEN)
    val ballTrailHead = IntArray(MAX_BALLS)
    val ballSpeedTint = FloatArray(MAX_BALLS)
    val ballMultCooldown = FloatArray(MAX_BALLS)
    var activeBallCount: Int = 0
        private set
    var maxBallsSeen: Int = 1
        private set

    // Spatial Hash Grid (flat linked list, zero alloc)
    private val hashHead = IntArray(HASH_SIZE)
    private val hashNext = IntArray(MAX_BALLS)

    // Targets SoA
    var targetCount: Int = 0
        private set
    var clearedCount: Int = 0
        private set
    val targetAlive = BooleanArray(MAX_TARGETS)
    val targetX = FloatArray(MAX_TARGETS)
    val targetY = FloatArray(MAX_TARGETS)
    val targetBaseX = FloatArray(MAX_TARGETS)
    val targetBaseY = FloatArray(MAX_TARGETS)
    val targetR = FloatArray(MAX_TARGETS)
    val targetHp = IntArray(MAX_TARGETS)
    val targetMaxHp = IntArray(MAX_TARGETS)
    val targetIsFuse = BooleanArray(MAX_TARGETS)
    val targetIsWeak = BooleanArray(MAX_TARGETS)
    val targetOrbitAngle = FloatArray(MAX_TARGETS)
    val targetOrbitR = FloatArray(MAX_TARGETS)
    val targetFlash = FloatArray(MAX_TARGETS)
    var bossHpTotal: Int = 0
        private set
    var bossHpRemaining: Int = 0
        private set

    // Pegs SoA
    var pegCount: Int = 0
        private set
    val pegX = FloatArray(MAX_PEGS)
    val pegY = FloatArray(MAX_PEGS)
    val pegR = FloatArray(MAX_PEGS)
    val pegIsBumper = BooleanArray(MAX_PEGS)
    val pegIsMultiplier = BooleanArray(MAX_PEGS)
    val pegFlash = FloatArray(MAX_PEGS)

    // Rails SoA
    var railCount: Int = 0
        private set
    val railAx = FloatArray(MAX_RAILS)
    val railAy = FloatArray(MAX_RAILS)
    val railBx = FloatArray(MAX_RAILS)
    val railBy = FloatArray(MAX_RAILS)
    val railR = FloatArray(MAX_RAILS)
    val railRest = FloatArray(MAX_RAILS)
    val railIsSpeed = BooleanArray(MAX_RAILS)
    val railFlash = FloatArray(MAX_RAILS)

    // Compound Mound SDF Circles
    var moundCount: Int = 0
        private set
    val moundX = FloatArray(MAX_MOUND_CIRCLES)
    val moundY = FloatArray(MAX_MOUND_CIRCLES)
    val moundBaseX = FloatArray(MAX_MOUND_CIRCLES)
    val moundBaseY = FloatArray(MAX_MOUND_CIRCLES)
    val moundR = FloatArray(MAX_MOUND_CIRCLES)
    var moundFlash: Float = 0f
        private set

    // Spawn Queue (deferred radial clearance)
    private val sqX = FloatArray(MAX_SPAWN_QUEUE)
    private val sqY = FloatArray(MAX_SPAWN_QUEUE)
    private val sqAngle = FloatArray(MAX_SPAWN_QUEUE)
    private val sqSpeed = FloatArray(MAX_SPAWN_QUEUE)
    private val sqDelay = FloatArray(MAX_SPAWN_QUEUE)
    private val sqActive = BooleanArray(MAX_SPAWN_QUEUE)
    private var sqHead = 0

    // Pooled Particles
    val partActive = BooleanArray(MAX_PARTICLES)
    val partX = FloatArray(MAX_PARTICLES)
    val partY = FloatArray(MAX_PARTICLES)
    val partVx = FloatArray(MAX_PARTICLES)
    val partVy = FloatArray(MAX_PARTICLES)
    val partLife = FloatArray(MAX_PARTICLES)
    val partMaxLife = FloatArray(MAX_PARTICLES)
    val partSize = FloatArray(MAX_PARTICLES)
    val partColor = IntArray(MAX_PARTICLES) // 0=coral,1=amber,2=cyan,3=white,4=gold,5=crimson
    private var partCursor = 0

    // Pooled Shatter Shards
    val shardActive = BooleanArray(MAX_SHARDS)
    val shardX = FloatArray(MAX_SHARDS)
    val shardY = FloatArray(MAX_SHARDS)
    val shardVx = FloatArray(MAX_SHARDS)
    val shardVy = FloatArray(MAX_SHARDS)
    val shardAngle = FloatArray(MAX_SHARDS)
    val shardSpin = FloatArray(MAX_SHARDS)
    val shardSize = FloatArray(MAX_SHARDS)
    val shardLife = FloatArray(MAX_SHARDS)
    val shardMaxLife = FloatArray(MAX_SHARDS)
    val shardColor = IntArray(MAX_SHARDS)
    private var shardCursor = 0

    // Pooled Shockwave Rings
    val waveActive = BooleanArray(MAX_WAVES)
    val waveX = FloatArray(MAX_WAVES)
    val waveY = FloatArray(MAX_WAVES)
    val waveR = FloatArray(MAX_WAVES)
    val waveMaxR = FloatArray(MAX_WAVES)
    val waveLife = FloatArray(MAX_WAVES)
    val waveMaxLife = FloatArray(MAX_WAVES)
    val waveColor = IntArray(MAX_WAVES)
    private var waveCursor = 0

    // Paddle state
    var paddleX: Float = LevelGenerator.WORLD_W * 0.5f
        private set
    var paddleTargetX: Float = LevelGenerator.WORLD_W * 0.5f
        private set
    var paddleY: Float = LevelGenerator.WORLD_H * 0.868f
        private set
    var paddleHalfW: Float = 128f
        private set
    var paddleBaseHalfW: Float = 128f
        private set
    var paddleVelX: Float = 0f
        private set
    var paddleHalfH: Float = 18f
    var paddleSquash: Float = 0f
        private set

    // Wide gauge
    var wideActive: Boolean = false
        private set
    private var wideTimerSec: Float = 0f
    private var wideCooldownSec: Float = 0f
    var wideEnergy: Float = 1f
        private set

    // Juice & Timing
    var trauma: Float = 0f
        private set
    var shakeX: Float = 0f
        private set
    var shakeY: Float = 0f
        private set
    private var hitStopTimer: Float = 0f
    private var accumulator: Float = 0f
    private var trailTickCounter: Int = 0
    private var comboCount: Int = 0
    private var comboTimer: Float = 0f
    private var failFlashTimer: Float = 0f
    var dangerLevel: Float = 0f
        private set

    // Score & Score-Gated Ball Unlock System
    var score: Int = 0
        private set
    var nextBallAccum: Int = 0
        private set
    var nextBallThreshold: Int = 200
        private set
    private var ballUnlockFlashTimer: Float = 0f

    // Deterministic RNG for physics perturbations & particles (no Math.random allocations)
    private var rngState: Int = 0x51C0FFEE

    private fun nextRand(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return ((x and 0x7FFFFFFF) and 0xFFFFFF) / 16777216f
    }

    private fun randRange(a: Float, b: Float): Float = a + (b - a) * nextRand()

    // Event callback for level victory/fail transitions
    var onVictory: ((levelIndex: Int, stars: Int, attempt: Int, maxBalls: Int, score: Int) -> Unit)? = null
    var onFail: ((levelIndex: Int, attempt: Int, maxBalls: Int, score: Int) -> Unit)? = null

    private val lock = Any()

    fun loadLevel(cfg: LevelConfig, resetAttempt: Boolean = true) {
        synchronized(lock) {
            config = cfg
            if (resetAttempt) attempt = 1
            rngState = cfg.seed xor 0x3A91F7
            resetWorldState()
        }
    }

    fun retryInstant() {
        synchronized(lock) {
            attempt++
            resetWorldState()
        }
    }

    private fun resetWorldState() {
        worldTime = 0f
        bossAngle = 0f
        accumulator = 0f
        hitStopTimer = 0f
        trauma = 0f
        shakeX = 0f
        shakeY = 0f
        comboCount = 0
        comboTimer = 0f
        failFlashTimer = 0f
        dangerLevel = 0f
        moundFlash = 0f
        score = 0
        nextBallAccum = 0
        ballUnlockFlashTimer = 0f
        nextBallThreshold = computeNextBallThreshold(1)
        currentArenaRadius = config.arenaRadius
        currentGateHalfAngle = config.gateHalfAngleRad

        // Reset pools
        ballActive.fill(false)
        ballCritical.fill(false)
        sqActive.fill(false)
        partActive.fill(false)
        shardActive.fill(false)
        waveActive.fill(false)
        sqHead = 0
        activeBallCount = 0
        maxBallsSeen = 1

        // Targets
        targetCount = min(config.targets.size, MAX_TARGETS)
        clearedCount = 0
        bossHpTotal = 0
        for (i in 0 until targetCount) {
            val t = config.targets[i]
            targetAlive[i] = true
            targetX[i] = t.x
            targetY[i] = t.y
            targetBaseX[i] = t.x
            targetBaseY[i] = t.y
            targetR[i] = t.radius
            targetHp[i] = t.hp
            targetMaxHp[i] = t.hp
            targetIsFuse[i] = t.isFuse
            targetIsWeak[i] = t.isWeakPoint
            targetOrbitAngle[i] = t.orbitAngle
            targetOrbitR[i] = t.orbitRadius
            targetFlash[i] = 0f
            if (t.isWeakPoint) bossHpTotal += t.hp
        }
        bossHpRemaining = bossHpTotal

        // Pegs
        pegCount = min(config.pegs.size, MAX_PEGS)
        for (i in 0 until pegCount) {
            val p = config.pegs[i]
            pegX[i] = p.x
            pegY[i] = p.y
            pegR[i] = p.radius
            pegIsBumper[i] = p.isBumper
            pegIsMultiplier[i] = p.isMultiplier
            pegFlash[i] = 0f
        }

        // Rails
        railCount = min(config.rails.size, MAX_RAILS)
        for (i in 0 until railCount) {
            val r = config.rails[i]
            railAx[i] = r.ax
            railAy[i] = r.ay
            railBx[i] = r.bx
            railBy[i] = r.by
            railR[i] = r.radius
            railRest[i] = r.restitution
            railIsSpeed[i] = r.isSpeedPad
            railFlash[i] = 0f
        }

        // Mound
        moundCount = min(config.moundCircles.size, MAX_MOUND_CIRCLES)
        for (i in 0 until moundCount) {
            val m = config.moundCircles[i]
            moundX[i] = m.ox
            moundY[i] = m.oy
            moundBaseX[i] = m.ox
            moundBaseY[i] = m.oy
            moundR[i] = m.radius
        }

        // Paddle
        paddleY = config.paddleY
        paddleX = LevelGenerator.WORLD_W * 0.5f
        paddleTargetX = paddleX
        paddleBaseHalfW = config.paddleWidth * 0.5f
        paddleHalfW = paddleBaseHalfW
        paddleVelX = 0f
        paddleSquash = 0f

        wideActive = false
        wideTimerSec = 0f
        wideCooldownSec = 0f
        wideEnergy = 1f

        // Spawn primary critical ball resting above paddle ready to launch
        spawnBallImmediate(
            x = paddleX,
            y = paddleY - paddleHalfH - config.ballRadius - 8f,
            vx = 0f,
            vy = 0f,
            critical = true,
            grace = 0,
        )
        phase = GamePhase.READY
    }

    fun launchIfReady() {
        synchronized(lock) {
            if (phase != GamePhase.READY) return
            phase = GamePhase.PLAYING
            val angle = (-PI.toFloat() / 2f) + randRange(-0.10f, 0.10f)
            val spd = config.baseSpeed * 1.16f
            for (i in 0 until MAX_BALLS) {
                if (ballActive[i] && ballCritical[i]) {
                    ballVx[i] = cos(angle) * spd
                    ballVy[i] = sin(angle) * spd
                    break
                }
            }
            paddleSquash = 0.35f
            audio.playPaddleBounce()
            haptics.paddleBounce()
            emitWave(paddleX, paddleY - 24f, 110f, 2)
        }
    }

    fun setPhase(newPhase: GamePhase) {
        synchronized(lock) {
            phase = newPhase
        }
    }

    fun activateWide() {
        synchronized(lock) {
            if (phase != GamePhase.PLAYING && phase != GamePhase.READY) return
            if (wideActive || wideCooldownSec > 0f) return
            wideActive = true
            wideTimerSec = config.wideDurationMs / 1000f
            wideEnergy = 1f
            audio.playWideActivate()
            haptics.widePulse()
            emitWave(paddleX, paddleY, 165f, 2)
            emitBurst(paddleX, paddleY, 18, 2, 260f)
        }
    }

    fun setPaddleTargetX(worldX: Float) {
        val margin = paddleHalfW + 38f
        paddleTargetX = worldX.coerceIn(margin, LevelGenerator.WORLD_W - margin)
    }

    fun nudgePaddleTargetX(deltaWorldX: Float) {
        setPaddleTargetX(paddleTargetX + deltaWorldX)
    }

    fun getSnapshot(out: HudSnapshot): HudSnapshot {
        synchronized(lock) {
            return out.copy(
                levelIndex = config.levelIndex,
                actNumber = config.actNumber,
                actTitleFa = config.actTitleFa,
                clearedTargets = clearedCount,
                totalTargets = targetCount,
                activeBalls = activeBallCount,
                maxBallsSeen = maxBallsSeen,
                attempt = attempt,
                score = score,
                nextBallCurrent = nextBallAccum,
                nextBallThreshold = nextBallThreshold,
                ballJustUnlocked = ballUnlockFlashTimer > 0f,
                wideActive = wideActive,
                wideEnergy = wideEnergy,
                wideCooldownRemaining = wideCooldownSec,
                comboCount = comboCount,
                phase = phase,
                isBossLevel = config.isBossLevel,
                bossHpRemaining = bossHpRemaining,
                bossHpTotal = bossHpTotal,
            )
        }
    }

    private fun computeNextBallThreshold(currentBalls: Int): Int {
        val base = 180 + (config.actNumber - 1) * 14
        val scale = (currentBalls / 4) * 32
        return (base + scale).coerceIn(160, 1200)
    }

    private fun addScore(points: Int, sourceX: Float, sourceY: Float, baseAngle: Float) {
        if (points <= 0) return
        score += points
        val cap = min(config.maxBallsCap, MAX_BALLS)
        if (activeBallCount >= cap) {
            nextBallAccum = nextBallThreshold
            return
        }
        nextBallAccum += points
        while (nextBallAccum >= nextBallThreshold && activeBallCount < cap) {
            nextBallAccum -= nextBallThreshold
            val spawnCount = config.spawnPerBreak.coerceIn(1, 3)
            scheduleCascadeSpawn(sourceX, sourceY, baseAngle, spawnCount)
            nextBallThreshold = computeNextBallThreshold(activeBallCount + spawnCount)
            ballUnlockFlashTimer = 1.15f
            emitWave(sourceX, sourceY, 150f, 4)
            emitBurst(sourceX, sourceY, 16, 4, 340f)
            audio.playWideActivate()
        }
    }

    fun stepFrame(rawDt: Float) {
        synchronized(lock) {
            val dt = rawDt.coerceIn(0f, MAX_ACCUM)

            // Update visual juice even during pause/victory/fail
            updateParticlesAndFx(dt)

            if (ballUnlockFlashTimer > 0f) {
                ballUnlockFlashTimer = (ballUnlockFlashTimer - dt).coerceAtLeast(0f)
            }

            if (phase == GamePhase.PAUSED || phase == GamePhase.LEVEL_SELECT ||
                phase == GamePhase.LEADERBOARD ||
                phase == GamePhase.VICTORY || phase == GamePhase.GRAND_VICTORY
            ) {
                return
            }

            if (phase == GamePhase.FAILED) {
                failFlashTimer += dt
                return
            }

            // Paddle follows finger smoothly in both READY and PLAYING
            val targetHalfW = if (wideActive) paddleBaseHalfW * 1.48f else paddleBaseHalfW
            paddleHalfW += (targetHalfW - paddleHalfW) * min(1f, dt * 16f)
            val margin = paddleHalfW + 38f
            paddleTargetX = paddleTargetX.coerceIn(margin, LevelGenerator.WORLD_W - margin)

            if (phase == GamePhase.READY) {
                val prevX = paddleX
                paddleX += (paddleTargetX - paddleX) * min(1f, dt * 24f)
                paddleVelX = (paddleX - prevX) / max(dt, 0.001f)
                worldTime += dt
                updateDynamicGeometry(dt)
                for (i in 0 until MAX_BALLS) {
                    if (ballActive[i] && ballCritical[i]) {
                        ballX[i] = paddleX
                        ballY[i] = paddleY - paddleHalfH - ballR[i] - 8f + sin(worldTime * 4f) * 3f
                        ballPrevX[i] = ballX[i]
                        ballPrevY[i] = ballY[i]
                    }
                }
                return
            }

            // Hit-stop micro-freeze on big chain/boss breaks (15-35ms)
            if (hitStopTimer > 0f) {
                hitStopTimer -= dt
                return
            }

            // Wide timer
            if (wideActive) {
                wideTimerSec -= dt
                wideEnergy = (wideTimerSec / (config.wideDurationMs / 1000f)).coerceIn(0f, 1f)
                if (wideTimerSec <= 0f) {
                    wideActive = false
                    wideCooldownSec = config.wideCooldownMs / 1000f
                    wideEnergy = 0f
                }
            } else if (wideCooldownSec > 0f) {
                wideCooldownSec -= dt
                wideEnergy = (1f - wideCooldownSec / (config.wideCooldownMs / 1000f)).coerceIn(0f, 1f)
                if (wideCooldownSec <= 0f) {
                    wideCooldownSec = 0f
                    wideEnergy = 1f
                }
            }

            // Combo decay
            if (comboTimer > 0f) {
                comboTimer -= dt
                if (comboTimer <= 0f) comboCount = 0
            }

            // Accumulator fixed-timestep loop
            accumulator = min(accumulator + dt, MAX_ACCUM)
            var substeps = 0
            while (accumulator >= FIXED_DT && substeps < MAX_SUBSTEPS) {
                fixedStep(FIXED_DT)
                accumulator -= FIXED_DT
                substeps++
                if (phase != GamePhase.PLAYING) break
            }

            // Record ribbon trail points once per render frame
            trailTickCounter++
            if (trailTickCounter >= 1) {
                trailTickCounter = 0
                for (i in 0 until MAX_BALLS) {
                    if (!ballActive[i]) continue
                    val nextH = (ballTrailHead[i] + 1) % TRAIL_LEN
                    ballTrailHead[i] = nextH
                    val base = i * TRAIL_LEN + nextH
                    ballTrailX[base] = ballX[i]
                    ballTrailY[base] = ballY[i]
                }
            }
        }
    }

    private fun updateDynamicGeometry(dt: Float) {
        // Pulsing Arena (Act 8)
        if (config.actModifier == ActModifier.PULSING_ARENA) {
            currentArenaRadius = config.arenaRadius * (1f + 0.055f * sin(worldTime * 1.45f))
            currentGateHalfAngle = config.gateHalfAngleRad * (1f + 0.14f * sin(worldTime * 1.85f))
        } else if (config.actModifier == ActModifier.BOSS_CORE) {
            currentGateHalfAngle = config.gateHalfAngleRad * (1f + 0.10f * sin(worldTime * 1.6f))
            bossAngle += dt * 0.65f
        }

        // Oscillating clusters (Act 5) or Rotating Boss Weak Points (Act 10)
        if (config.actModifier == ActModifier.OSCILLATING_CLUSTERS) {
            val sway = sin(worldTime * 1.3f) * 0.08f
            val cx = config.arenaCenterX
            val cy = config.arenaCenterY
            for (i in 0 until targetCount) {
                if (!targetAlive[i]) continue
                val a = targetOrbitAngle[i] + sway
                val r = targetOrbitR[i]
                targetX[i] = cx + cos(a) * r
                targetY[i] = cy + sin(a) * r
            }
        } else if (config.actModifier == ActModifier.BOSS_CORE) {
            val cx = config.arenaCenterX
            val cy = config.arenaCenterY
            for (i in 0 until targetCount) {
                if (!targetAlive[i] || !targetIsWeak[i]) continue
                val a = targetOrbitAngle[i] + bossAngle
                val r = targetOrbitR[i]
                targetX[i] = cx + cos(a) * r
                targetY[i] = cy + sin(a) * r
            }
        }
    }

    private fun fixedStep(dt: Float) {
        worldTime += dt
        updateDynamicGeometry(dt)

        // Smooth kinematic paddle update
        val prevPaddleX = paddleX
        paddleX += (paddleTargetX - paddleX) * min(1f, dt * 36f)
        paddleVelX = ((paddleX - prevPaddleX) / dt).coerceIn(-2600f, 2600f)

        // Process deferred cascade spawns
        processSpawnQueue(dt)

        val cx = config.arenaCenterX
        val cy = config.arenaCenterY
        val grav = config.gravity
        val gravityWell = config.actModifier == ActModifier.GRAVITY_WELL
        val killY = paddleY + KILL_MARGIN
        var closestCritY = 0f
        var aliveCritCount = 0

        // 1. Integrate balls with micro-substepping anti-tunneling
        for (i in 0 until MAX_BALLS) {
            if (!ballActive[i]) continue
            ballPrevX[i] = ballX[i]
            ballPrevY[i] = ballY[i]
            if (ballGrace[i] > 0) ballGrace[i]--
            if (ballMultCooldown[i] > 0f) ballMultCooldown[i] -= dt

            var vx = ballVx[i]
            var vy = ballVy[i] + grav * dt

            // Act 4 Gravity Well inside arena pulling lightly toward mound core
            if (gravityWell) {
                val dx = cx - ballX[i]
                val dy = (cy + 30f) - ballY[i]
                val distSq = dx * dx + dy * dy
                if (distSq < currentArenaRadius * currentArenaRadius * 1.15f && distSq > 1600f) {
                    val dist = sqrt(distSq)
                    val pull = 290f * (1f - dist / (currentArenaRadius * 1.15f)).coerceAtLeast(0f)
                    vx += (dx / dist) * pull * dt
                    vy += (dy / dist) * pull * dt
                }
            }

            // Clamp speed [vMin, vMax]
            val spdSq = vx * vx + vy * vy
            if (spdSq < MIN_SPEED_FLOOR * MIN_SPEED_FLOOR) {
                val spd = sqrt(max(spdSq, 1f))
                val s = MIN_SPEED_FLOOR / spd
                vx *= s
                vy *= s
            } else if (spdSq > MAX_SPEED_CEIL * MAX_SPEED_CEIL) {
                val spd = sqrt(spdSq)
                val s = MAX_SPEED_CEIL / spd
                vx *= s
                vy *= s
            }
            ballVx[i] = vx
            ballVy[i] = vy
            val spd = sqrt(vx * vx + vy * vy)
            ballSpeedTint[i] = ((spd - MIN_SPEED_FLOOR) / (MAX_SPEED_CEIL - MIN_SPEED_FLOOR)).coerceIn(0f, 1f)

            val r = ballR[i]
            val disp = spd * dt
            val microSteps = if (disp > 0.5f * r) min(4, (disp / (0.45f * r)).toInt() + 1) else 1
            val mdt = dt / microSteps

            for (ms in 0 until microSteps) {
                ballX[i] += ballVx[i] * mdt
                ballY[i] += ballVy[i] * mdt

                collideArenaRing(i)
                collideMoundSDF(i)
                collideTargets(i)
                collidePegs(i)
                collideRails(i)
                collidePaddle(i)
                collideOuterBounds(i)
            }

            // Track danger & kill plane: NEVER lose while any other ball remains!
            if (ballActive[i]) {
                if (ballCritical[i]) {
                    aliveCritCount++
                    if (ballY[i] > closestCritY) closestCritY = ballY[i]
                }
                if (ballY[i] > killY) {
                    val wasCrit = ballCritical[i]
                    val fx = ballX[i]
                    removeBall(i)
                    if (activeBallCount <= 0) {
                        // Very last ball lost -> Attempt fails
                        triggerFail(fx, paddleY + 40f)
                        return
                    } else {
                        // Still have surviving ball(s) -> keep playing!
                        emitBurst(fx, paddleY + 32f, 6, 2, 170f)
                        if (wasCrit) aliveCritCount--
                    }
                }
            }
        }

        // Always keep one remaining ball highlighted as critical while at least 1 ball is active
        if (aliveCritCount == 0 && activeBallCount > 0) {
            for (i in 0 until MAX_BALLS) {
                if (ballActive[i]) {
                    ballCritical[i] = true
                    aliveCritCount = 1
                    break
                }
            }
        }

        dangerLevel = if (activeBallCount <= 1) {
            ((closestCritY - (paddleY - 260f)) / 280f).coerceIn(0f, 1f)
        } else {
            0f
        }

        // 2. Ball-vs-Ball using zero-alloc Spatial Hash Grid
        resolveBallBallCollisions()

        // 3. Check Victory condition
        if (clearedCount >= targetCount && targetCount > 0 && phase == GamePhase.PLAYING) {
            triggerVictory()
        }
    }

    private fun collideArenaRing(i: Int) {
        val cx = config.arenaCenterX
        val cy = config.arenaCenterY
        val R = currentArenaRadius
        val r = ballR[i]
        val dx = ballX[i] - cx
        val dy = ballY[i] - cy
        val dist = hypot(dx, dy)
        if (dist < 0.001f) return

        // Bottom gate check: opening centered at +PI/2 (straight down)
        val angle = atan2(dy, dx)
        val distFromBottom = abs(angle - PI.toFloat() / 2f)
        val inGateOpening = distFromBottom < currentGateHalfAngle

        if (inGateOpening) {
            // Let balls pass freely through the bottom gate, except collide with gate lip caps
            val leftLipA = PI.toFloat() / 2f + currentGateHalfAngle
            val rightLipA = PI.toFloat() / 2f - currentGateHalfAngle
            collideStaticCirclePoint(i, cx + cos(leftLipA) * R, cy + sin(leftLipA) * R, 12f, 0.96f)
            collideStaticCirclePoint(i, cx + cos(rightLipA) * R, cy + sin(rightLipA) * R, 12f, 0.96f)
            return
        }

        val innerLimit = R - r
        val outerLimit = R + r
        val prevDx = ballPrevX[i] - cx
        val prevDy = ballPrevY[i] - cy
        val prevDist = hypot(prevDx, prevDy)

        // Ball inside ring hitting inner wall OR bouncing from outside outer wall
        if (prevDist <= R && dist > innerLimit) {
            val nx = dx / dist
            val ny = dy / dist
            ballX[i] = cx + nx * innerLimit
            ballY[i] = cy + ny * innerLimit
            reflectAgainstNormal(i, -nx, -ny, config.wallRestitution, friction = 0.02f)
            audio.playWallTick()
        } else if (prevDist > R && dist < outerLimit && dist > innerLimit) {
            val nx = dx / dist
            val ny = dy / dist
            ballX[i] = cx + nx * outerLimit
            ballY[i] = cy + ny * outerLimit
            reflectAgainstNormal(i, nx, ny, config.wallRestitution, friction = 0.02f)
            audio.playWallTick()
        }
    }

    private fun collideStaticCirclePoint(i: Int, ox: Float, oy: Float, orad: Float, rest: Float): Boolean {
        val dx = ballX[i] - ox
        val dy = ballY[i] - oy
        val minD = ballR[i] + orad
        val dSq = dx * dx + dy * dy
        if (dSq >= minD * minD || dSq < 0.0001f) return false
        val d = sqrt(dSq)
        val nx = dx / d
        val ny = dy / d
        ballX[i] = ox + nx * (minD + 0.1f)
        ballY[i] = oy + ny * (minD + 0.1f)
        reflectAgainstNormal(i, nx, ny, rest, friction = 0.015f)
        return true
    }

    private fun collideMoundSDF(i: Int) {
        if (moundCount == 0) return
        val bx = ballX[i]
        val by = ballY[i]
        val br = ballR[i]
        var minSdf = Float.MAX_VALUE
        var bestIdx = 0
        for (m in 0 until moundCount) {
            val d = hypot(bx - moundX[m], by - moundY[m]) - moundR[m]
            if (d < minSdf) {
                minSdf = d
                bestIdx = m
            }
        }
        if (minSdf < br) {
            val ox = moundX[bestIdx]
            val oy = moundY[bestIdx]
            val dx = bx - ox
            val dy = by - oy
            val d = max(hypot(dx, dy), 0.001f)
            val nx = dx / d
            val ny = dy / d
            val pen = br - minSdf
            ballX[i] = bx + nx * (pen + 0.15f)
            ballY[i] = by + ny * (pen + 0.15f)
            val rest = if (config.actModifier == ActModifier.STRONG_MOUND) 1.08f else 0.98f
            reflectAgainstNormal(i, nx, ny, rest, friction = 0.02f)
            moundFlash = 1f
            emitBurst(bx - nx * br, by - ny * br, 3, 2, 180f)
        }
    }

    private fun collideTargets(i: Int) {
        val bx = ballX[i]
        val by = ballY[i]
        val br = ballR[i]
        for (t in 0 until targetCount) {
            if (!targetAlive[t]) continue
            val tx = targetX[t]
            val ty = targetY[t]
            val tr = targetR[t]
            val minD = br + tr
            val dx = bx - tx
            val dy = by - ty
            val dSq = dx * dx + dy * dy
            if (dSq >= minD * minD) continue

            val d = max(sqrt(dSq), 0.001f)
            val nx = dx / d
            val ny = dy / d
            ballX[i] = tx + nx * (minD + 0.2f)
            ballY[i] = ty + ny * (minD + 0.2f)

            val impulse = reflectAgainstNormal(i, nx, ny, config.targetRestitution, friction = 0.01f)
            if (impulse >= 20f || ballCritical[i]) {
                damageTarget(t, nx, ny)
            }
            break // One target resolution per micro-step keeps impulse crisp
        }
    }

    private fun damageTarget(t: Int, nx: Float, ny: Float) {
        if (!targetAlive[t]) return
        targetHp[t]--
        targetFlash[t] = 1f
        if (targetIsWeak[t] && bossHpRemaining > 0) {
            bossHpRemaining = (bossHpRemaining - 1).coerceAtLeast(0)
        }

        val tx = targetX[t]
        val ty = targetY[t]
        val tr = targetR[t]

        if (targetHp[t] <= 0) {
            targetAlive[t] = false
            clearedCount++
            comboCount++
            comboTimer = 1.6f

            val colorId = when {
                targetIsWeak[t] -> 4 // gold
                targetIsFuse[t] -> 5 // crimson
                targetMaxHp[t] >= 3 -> 5
                targetMaxHp[t] == 2 -> 1 // amber
                else -> 0 // coral
            }

            emitBurst(tx, ty, if (targetIsWeak[t]) 22 else 8, colorId, 340f)
            emitShards(tx, ty, tr, if (targetIsWeak[t]) 7 else 4, colorId)
            emitWave(tx, ty, if (targetIsWeak[t]) 135f else tr * 3.1f, colorId)
            audio.playTargetShatter(comboCount)
            haptics.shatter()
            addTrauma(if (targetIsWeak[t]) 0.42f else if (targetIsFuse[t]) 0.36f else 0.10f)

            if (targetIsWeak[t]) {
                hitStopTimer = 0.028f
            } else if (targetIsFuse[t]) {
                hitStopTimer = 0.020f
                detonateFuseCluster(tx, ty, tr * 4.4f)
            }

            // Award score; new balls only spawn after passing the score threshold!
            val comboMult = 1 + (comboCount / 8).coerceAtMost(4)
            val basePts = when {
                targetIsWeak[t] -> 120
                targetMaxHp[t] >= 3 -> 70
                targetMaxHp[t] == 2 -> 55
                else -> 40
            }
            addScore(basePts * comboMult, tx, ty, atan2(ny, nx))
        } else {
            addScore(12, tx, ty, atan2(ny, nx))
            emitBurst(tx + nx * tr, ty + ny * tr, 4, 1, 180f)
            audio.playTargetCrack()
            haptics.tickLight()
        }
    }

    private fun detonateFuseCluster(fx: Float, fy: Float, blastR: Float) {
        val blastRSq = blastR * blastR
        emitWave(fx, fy, blastR * 1.15f, 5)
        for (k in 0 until targetCount) {
            if (!targetAlive[k]) continue
            val dx = targetX[k] - fx
            val dy = targetY[k] - fy
            if (dx * dx + dy * dy <= blastRSq) {
                targetHp[k] = 0
                targetAlive[k] = false
                clearedCount++
                emitBurst(targetX[k], targetY[k], 6, 1, 320f)
                emitShards(targetX[k], targetY[k], targetR[k], 3, 1)
                addScore(35, targetX[k], targetY[k], atan2(dy, dx))
            }
        }
    }

    private fun collidePegs(i: Int) {
        for (p in 0 until pegCount) {
            if (collideStaticCirclePoint(
                    i,
                    pegX[p],
                    pegY[p],
                    pegR[p],
                    if (pegIsBumper[p]) max(1.12f, config.pegRestitution) else config.pegRestitution,
                )
            ) {
                pegFlash[p] = 1f
                comboCount++
                comboTimer = 1.4f
                audio.playPegPing(comboCount)
                haptics.tickLight()
                emitWave(pegX[p], pegY[p], pegR[p] * 3.0f, if (pegIsMultiplier[p]) 4 else 2)
                if (pegIsMultiplier[p] && ballMultCooldown[i] <= 0f) {
                    ballMultCooldown[i] = 1.4f
                    addScore(65, pegX[p], pegY[p] - 24f, -PI.toFloat() / 2f)
                } else {
                    addScore(15, pegX[p], pegY[p], -PI.toFloat() / 2f)
                }
            }
        }
    }

    private fun collideRails(i: Int) {
        val bx = ballX[i]
        val by = ballY[i]
        val br = ballR[i]
        for (k in 0 until railCount) {
            val ax = railAx[k]
            val ay = railAy[k]
            val cx = railBx[k]
            val cy = railBy[k]
            val abx = cx - ax
            val aby = cy - ay
            val abLenSq = abx * abx + aby * aby
            val t = if (abLenSq > 0.001f) {
                (((bx - ax) * abx + (by - ay) * aby) / abLenSq).coerceIn(0f, 1f)
            } else 0f
            val px = ax + abx * t
            val py = ay + aby * t
            val dx = bx - px
            val dy = by - py
            val minD = br + railR[k]
            val dSq = dx * dx + dy * dy
            if (dSq >= minD * minD || dSq < 0.0001f) continue
            val d = sqrt(dSq)
            val nx = dx / d
            val ny = dy / d
            ballX[i] = px + nx * (minD + 0.15f)
            ballY[i] = py + ny * (minD + 0.15f)
            reflectAgainstNormal(i, nx, ny, railRest[k], friction = 0.01f)
            if (railIsSpeed[k]) {
                ballVx[i] *= 1.18f
                ballVy[i] *= 1.18f
                clampBallSpeed(i)
            }
            railFlash[k] = 1f
            audio.playPegPing(comboCount)
        }
    }

    private fun collidePaddle(i: Int) {
        val vy = ballVy[i]
        if (vy <= 0f) return // Only catch balls moving downward

        val bx = ballX[i]
        val by = ballY[i]
        val br = ballR[i]
        val clampedX = bx.coerceIn(paddleX - paddleHalfW, paddleX + paddleHalfW)
        val dx = bx - clampedX
        val dy = by - paddleY
        val minD = br + paddleHalfH
        val dSq = dx * dx + dy * dy
        if (dSq >= minD * minD) return

        val u = ((bx - paddleX) / max(paddleHalfW + br, 1f)).coerceIn(-1f, 1f)
        val theta = -PI.toFloat() / 2f + u * MAX_PADDLE_ANGLE_RAD
        val curSpeed = hypot(ballVx[i], vy)
        val launchSpeed = max(curSpeed, config.baseSpeed * 1.12f).coerceAtMost(MAX_SPEED_CEIL)

        ballY[i] = paddleY - minD - 1.5f
        var outVx = cos(theta) * launchSpeed + paddleVelX * 0.35f
        var outVy = sin(theta) * launchSpeed

        if (outVy > -MIN_UP_SPEED) {
            outVy = -MIN_UP_SPEED
        }
        // Anti-vertical-lock deterministic nudge
        if (abs(outVx) < 8f) {
            outVx += if ((i and 1) == 0) 12f else -12f
        }

        ballVx[i] = outVx
        ballVy[i] = outVy
        clampBallSpeed(i)

        paddleSquash = 0.42f
        audio.playPaddleBounce()
        haptics.paddleBounce()
        emitBurst(clampedX, paddleY - paddleHalfH, 6, 2, 210f)
        emitWave(clampedX, paddleY - paddleHalfH, 72f, 2)
    }

    private fun collideOuterBounds(i: Int) {
        val r = ballR[i]
        if (ballX[i] < 40f + r) {
            ballX[i] = 40f + r
            reflectAgainstNormal(i, 1f, 0f, 0.96f, 0.01f)
        } else if (ballX[i] > LevelGenerator.WORLD_W - 40f - r) {
            ballX[i] = LevelGenerator.WORLD_W - 40f - r
            reflectAgainstNormal(i, -1f, 0f, 0.96f, 0.01f)
        }
        if (ballY[i] < 130f + r) {
            ballY[i] = 130f + r
            reflectAgainstNormal(i, 0f, 1f, 0.96f, 0.01f)
        }
    }

    private fun reflectAgainstNormal(i: Int, nx: Float, ny: Float, restitution: Float, friction: Float): Float {
        val vx = ballVx[i]
        val vy = ballVy[i]
        val vn = vx * nx + vy * ny
        if (vn >= 0f) return 0f

        val e = if (abs(vn) < RESTITUTION_THRESHOLD) 0f else restitution
        val j = -(1f + e) * vn
        var nvx = vx + j * nx
        var nvy = vy + j * ny

        // Tangential Coulomb friction
        val tx = -ny
        val ty = nx
        val vt = nvx * tx + nvy * ty
        val jt = (-vt * friction).coerceIn(-friction * j, friction * j)
        nvx += jt * tx
        nvy += jt * ty

        // Anti-vertical-lock deterministic perturbation
        if (abs(nvx) < 8f) {
            nvx += if (((i + clearedCount) and 1) == 0) 12f else -12f
        }

        ballVx[i] = nvx
        ballVy[i] = nvy
        clampBallSpeed(i)
        return j
    }

    private fun clampBallSpeed(i: Int) {
        val vx = ballVx[i]
        val vy = ballVy[i]
        val spdSq = vx * vx + vy * vy
        if (spdSq > MAX_SPEED_CEIL * MAX_SPEED_CEIL) {
            val s = MAX_SPEED_CEIL / sqrt(spdSq)
            ballVx[i] = vx * s
            ballVy[i] = vy * s
        } else if (spdSq < MIN_SPEED_FLOOR * MIN_SPEED_FLOOR) {
            val s = MIN_SPEED_FLOOR / max(sqrt(spdSq), 0.001f)
            ballVx[i] = vx * s
            ballVy[i] = vy * s
        }
    }

    private fun resolveBallBallCollisions() {
        hashHead.fill(-1)
        for (i in 0 until MAX_BALLS) {
            if (!ballActive[i]) continue
            val gx = (ballX[i] / HASH_CELL_SIZE).toInt().coerceIn(0, HASH_GRID_W - 1)
            val gy = (ballY[i] / HASH_CELL_SIZE).toInt().coerceIn(0, HASH_GRID_H - 1)
            val cell = gy * HASH_GRID_W + gx
            hashNext[i] = hashHead[cell]
            hashHead[cell] = i
        }

        for (i in 0 until MAX_BALLS) {
            if (!ballActive[i] || ballGrace[i] > 0) continue
            val ax = ballX[i]
            val ay = ballY[i]
            val ar = ballR[i]
            val gx = (ax / HASH_CELL_SIZE).toInt().coerceIn(0, HASH_GRID_W - 1)
            val gy = (ay / HASH_CELL_SIZE).toInt().coerceIn(0, HASH_GRID_H - 1)

            for (oy in -1..1) {
                val ngy = gy + oy
                if (ngy < 0 || ngy >= HASH_GRID_H) continue
                for (ox in -1..1) {
                    val ngx = gx + ox
                    if (ngx < 0 || ngx >= HASH_GRID_W) continue
                    var j = hashHead[ngy * HASH_GRID_W + ngx]
                    while (j != -1) {
                        if (j > i && ballActive[j] && ballGrace[j] == 0) {
                            val dx = ballX[j] - ax
                            val dy = ballY[j] - ay
                            val minD = ar + ballR[j]
                            val dSq = dx * dx + dy * dy
                            if (dSq < minD * minD && dSq > 0.0001f) {
                                val dist = sqrt(dSq)
                                val nx = dx / dist
                                val ny = dy / dist
                                val pen = minD - dist

                                // Baumgarte positional correction (0.8 * max(pen - slop, 0) / invMassSum)
                                val corr = 0.8f * max(pen - SLOP, 0f) * 0.5f
                                ballX[i] -= nx * corr
                                ballY[i] -= ny * corr
                                ballX[j] += nx * corr
                                ballY[j] += ny * corr

                                val rvx = ballVx[j] - ballVx[i]
                                val rvy = ballVy[j] - ballVy[i]
                                val velAlongN = rvx * nx + rvy * ny
                                if (velAlongN < 0f) {
                                    val e = if (abs(velAlongN) < RESTITUTION_THRESHOLD) 0f else 0.90f
                                    val imp = -(1f + e) * velAlongN * 0.5f
                                    ballVx[i] -= imp * nx
                                    ballVy[i] -= imp * ny
                                    ballVx[j] += imp * nx
                                    ballVy[j] += imp * ny

                                    // Slight Coulomb tangent friction
                                    val tx = -ny
                                    val ty = nx
                                    val vt = rvx * tx + rvy * ty
                                    val jt = (-vt * 0.02f).coerceIn(-0.02f * imp, 0.02f * imp)
                                    ballVx[i] -= jt * tx
                                    ballVy[i] -= jt * ty
                                    ballVx[j] += jt * tx
                                    ballVy[j] += jt * ty
                                }
                            }
                        }
                        j = hashNext[j]
                    }
                }
            }
        }
    }

    private fun scheduleCascadeSpawn(x: Float, y: Float, baseAngle: Float, count: Int) {
        val cap = min(config.maxBallsCap, MAX_BALLS)
        for (k in 0 until count) {
            if (activeBallCount >= cap) {
                emitBurst(x, y, 4, 4, 240f)
                return
            }
            val spread = if (count <= 1) randRange(-0.35f, 0.35f) else {
                val frac = (k.toFloat() / (count - 1).coerceAtLeast(1)) - 0.5f
                frac * 0.70f + randRange(-0.15f, 0.15f)
            }
            val slot = sqHead
            sqHead = (sqHead + 1) % MAX_SPAWN_QUEUE
            sqActive[slot] = true
            sqX[slot] = x
            sqY[slot] = y
            sqAngle[slot] = baseAngle + spread
            sqSpeed[slot] = config.baseSpeed * randRange(0.95f, 1.18f)
            sqDelay[slot] = 0.01f + k * 0.025f
        }
    }

    private fun processSpawnQueue(dt: Float) {
        val cap = min(config.maxBallsCap, MAX_BALLS)
        val spawnDist = config.ballRadius * 2.4f
        for (s in 0 until MAX_SPAWN_QUEUE) {
            if (!sqActive[s]) continue
            sqDelay[s] -= dt
            if (sqDelay[s] > 0f) continue
            if (activeBallCount >= cap) {
                sqActive[s] = false
                continue
            }
            val a = sqAngle[s]
            val sx = sqX[s] + cos(a) * spawnDist
            val sy = sqY[s] + sin(a) * spawnDist
            if (hasSpatialClearance(sx, sy, config.ballRadius * 1.6f)) {
                spawnBallImmediate(
                    x = sx,
                    y = sy,
                    vx = cos(a) * sqSpeed[s],
                    vy = sin(a) * sqSpeed[s],
                    critical = false,
                    grace = 2,
                )
                sqActive[s] = false
            } else {
                sqDelay[s] = 0.03f
                sqAngle[s] += 0.55f
            }
        }
    }

    private fun hasSpatialClearance(x: Float, y: Float, minD: Float): Boolean {
        val minDSq = minD * minD
        for (i in 0 until MAX_BALLS) {
            if (!ballActive[i]) continue
            val dx = ballX[i] - x
            val dy = ballY[i] - y
            if (dx * dx + dy * dy < minDSq) return false
        }
        return true
    }

    private fun spawnBallImmediate(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        critical: Boolean,
        grace: Int,
    ): Int {
        for (i in 0 until MAX_BALLS) {
            if (!ballActive[i]) {
                ballActive[i] = true
                ballCritical[i] = critical
                ballX[i] = x
                ballY[i] = y
                ballPrevX[i] = x
                ballPrevY[i] = y
                ballVx[i] = vx
                ballVy[i] = vy
                ballR[i] = config.ballRadius
                ballGrace[i] = grace
                ballMultCooldown[i] = 0f
                ballTrailHead[i] = 0
                val base = i * TRAIL_LEN
                for (t in 0 until TRAIL_LEN) {
                    ballTrailX[base + t] = x
                    ballTrailY[base + t] = y
                }
                activeBallCount++
                if (activeBallCount > maxBallsSeen) maxBallsSeen = activeBallCount
                return i
            }
        }
        return -1
    }

    private fun removeBall(i: Int) {
        if (!ballActive[i]) return
        ballActive[i] = false
        ballCritical[i] = false
        activeBallCount--
    }

    private fun triggerFail(fx: Float, fy: Float) {
        phase = GamePhase.FAILED
        failFlashTimer = 0f
        addTrauma(0.65f)
        emitBurst(fx, fy, 36, 5, 420f)
        emitWave(fx, fy, 220f, 5)
        audio.playFail()
        haptics.fail()
        onFail?.invoke(config.levelIndex, attempt, maxBallsSeen, score)
    }

    private fun triggerVictory() {
        phase = if (config.levelIndex >= LevelGenerator.TOTAL_LEVELS) {
            GamePhase.GRAND_VICTORY
        } else {
            GamePhase.VICTORY
        }
        val stars = when {
            attempt == 1 -> 3
            attempt <= 3 -> 2
            else -> 1
        }
        // Victory completion bonus points
        score += stars * 250 + activeBallCount * 15
        addTrauma(0.45f)
        emitWave(config.arenaCenterX, config.arenaCenterY, currentArenaRadius * 1.35f, 4)
        emitBurst(config.arenaCenterX, config.arenaCenterY, 72, 4, 520f)
        audio.playVictory()
        haptics.victory()
        onVictory?.invoke(config.levelIndex, stars, attempt, maxBallsSeen, score)
    }

    private fun addTrauma(amount: Float) {
        trauma = (trauma + amount).coerceIn(0f, 1f)
    }

    private fun updateParticlesAndFx(dt: Float) {
        // Screenshake decay
        trauma = (trauma - dt * 2.4f).coerceAtLeast(0f)
        val shakeMag = trauma * trauma * 22f
        shakeX = sin(worldTime * 97f) * shakeMag
        shakeY = cos(worldTime * 113f) * shakeMag

        // Paddle squash & flashes decay
        paddleSquash = (paddleSquash - dt * 3.8f).coerceAtLeast(0f)
        moundFlash = (moundFlash - dt * 4.5f).coerceAtLeast(0f)
        for (i in 0 until targetCount) {
            if (targetFlash[i] > 0f) targetFlash[i] = (targetFlash[i] - dt * 5f).coerceAtLeast(0f)
        }
        for (i in 0 until pegCount) {
            if (pegFlash[i] > 0f) pegFlash[i] = (pegFlash[i] - dt * 4.5f).coerceAtLeast(0f)
        }
        for (i in 0 until railCount) {
            if (railFlash[i] > 0f) railFlash[i] = (railFlash[i] - dt * 4.5f).coerceAtLeast(0f)
        }

        // Particles
        for (i in 0 until MAX_PARTICLES) {
            if (!partActive[i]) continue
            partLife[i] -= dt
            if (partLife[i] <= 0f) {
                partActive[i] = false
                continue
            }
            partX[i] += partVx[i] * dt
            partY[i] += partVy[i] * dt
            partVy[i] += 360f * dt
            partVx[i] *= 0.985f
        }

        // Shards
        for (i in 0 until MAX_SHARDS) {
            if (!shardActive[i]) continue
            shardLife[i] -= dt
            if (shardLife[i] <= 0f) {
                shardActive[i] = false
                continue
            }
            shardX[i] += shardVx[i] * dt
            shardY[i] += shardVy[i] * dt
            shardVy[i] += 540f * dt
            shardAngle[i] += shardSpin[i] * dt
        }

        // Shockwave rings
        for (i in 0 until MAX_WAVES) {
            if (!waveActive[i]) continue
            waveLife[i] -= dt
            if (waveLife[i] <= 0f) {
                waveActive[i] = false
                continue
            }
            val p = 1f - waveLife[i] / waveMaxLife[i]
            waveR[i] = waveMaxR[i] * (1f - (1f - p) * (1f - p))
        }
    }

    private fun emitBurst(x: Float, y: Float, count: Int, colorId: Int, speed: Float) {
        for (k in 0 until count) {
            val idx = partCursor
            partCursor = (partCursor + 1) % MAX_PARTICLES
            val a = nextRand() * 2f * PI.toFloat()
            val s = speed * randRange(0.28f, 1.0f)
            partActive[idx] = true
            partX[idx] = x
            partY[idx] = y
            partVx[idx] = cos(a) * s
            partVy[idx] = sin(a) * s
            partMaxLife[idx] = randRange(0.22f, 0.52f)
            partLife[idx] = partMaxLife[idx]
            partSize[idx] = randRange(3.5f, 8.5f)
            partColor[idx] = colorId
        }
    }

    private fun emitShards(x: Float, y: Float, radius: Float, count: Int, colorId: Int) {
        for (k in 0 until count) {
            val idx = shardCursor
            shardCursor = (shardCursor + 1) % MAX_SHARDS
            val a = nextRand() * 2f * PI.toFloat()
            val s = randRange(120f, 380f)
            shardActive[idx] = true
            shardX[idx] = x + cos(a) * radius * 0.4f
            shardY[idx] = y + sin(a) * radius * 0.4f
            shardVx[idx] = cos(a) * s
            shardVy[idx] = sin(a) * s - 90f
            shardAngle[idx] = nextRand() * 6.28f
            shardSpin[idx] = randRange(-12f, 12f)
            shardSize[idx] = radius * randRange(0.28f, 0.50f)
            shardMaxLife[idx] = randRange(0.32f, 0.65f)
            shardLife[idx] = shardMaxLife[idx]
            shardColor[idx] = colorId
        }
    }

    private fun emitWave(x: Float, y: Float, maxR: Float, colorId: Int) {
        val idx = waveCursor
        waveCursor = (waveCursor + 1) % MAX_WAVES
        waveActive[idx] = true
        waveX[idx] = x
        waveY[idx] = y
        waveR[idx] = 8f
        waveMaxR[idx] = maxR
        waveMaxLife[idx] = 0.28f
        waveLife[idx] = 0.28f
        waveColor[idx] = colorId
    }
}
