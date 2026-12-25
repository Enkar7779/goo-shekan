package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic seeded PRNG (Xorshift32) generating all 100 playable levels across 10 Acts.
 * Logical virtual coordinate space: 1080 x 1920.
 */
object LevelGenerator {

    const val WORLD_W = 1080f
    const val WORLD_H = 1920f
    const val TOTAL_LEVELS = 100
    const val TOTAL_ACTS = 10

    val ACTS: List<ActInfo> = listOf(
        ActInfo(1, "آبشار نخست", "آشنایی با حلقه و تکثیر توپ", 1, 10, 0xFF66E8FF),
        ActInfo(2, "حلقه‌های هم‌مرکز", "میخ‌های فنری و لایه‌های دوتایی", 11, 20, 0xFF42F5B3),
        ActInfo(3, "تنگنای دوقلو", "پشته سنگی دوقلو و دروازه باریک", 21, 30, 0xFFFFB86B),
        ActInfo(4, "چاه گرانش", "کشش مرکزی به سوی هسته تاریک", 31, 40, 0xFF8C9EFF),
        ActInfo(5, "مدار نوسان", "خوشه‌های چرخان و ریل‌های پرجهش", 41, 50, 0xFFFF7A6B),
        ActInfo(6, "زنجیره انفجار", "پوسته‌های زره‌دار و گره‌های فیوزدار", 51, 60, 0xFFFF6E40),
        ActInfo(7, "جنگل پین‌بال", "پین‌های فشرده و دروازه ضریب‌دار", 61, 70, 0xFF4DD0E1),
        ActInfo(8, "تپش عرصه", "حلقه تپنده و صفحات شتاب‌دهنده", 71, 80, 0xFFFFD166),
        ActInfo(9, "دژ آهنین", "هدف‌های سه‌ضربه‌ای و آبشار سنگین", 81, 90, 0xFFFF5370),
        ActInfo(10, "هسته فرمانروا", "نبرد هندسی با نقاط ضعف چرخان", 91, 100, 0xFFFFD700),
    )

    private class SeededRng(seed: Int) {
        private var state: Int = if (seed == 0) 0x6D2B79F5 else seed

        fun nextInt(): Int {
            var x = state
            x = x xor (x shl 13)
            x = x xor (x ushr 17)
            x = x xor (x shl 5)
            state = x
            return x and 0x7FFFFFFF
        }

        fun nextFloat(): Float = (nextInt() and 0xFFFFFF) / 16777216f

        fun range(minVal: Float, maxVal: Float): Float = minVal + (maxVal - minVal) * nextFloat()

        fun rangeInt(minVal: Int, maxVal: Int): Int {
            if (maxVal <= minVal) return minVal
            return minVal + (nextInt() % (maxVal - minVal + 1))
        }
    }

    fun getActForLevel(levelIndex: Int): ActInfo {
        val idx = ((levelIndex - 1) / 10).coerceIn(0, ACTS.lastIndex)
        return ACTS[idx]
    }

    fun generate(levelIndex: Int): LevelConfig {
        val lv = levelIndex.coerceIn(1, TOTAL_LEVELS)
        val act = getActForLevel(lv)
        val actNum = act.actNumber
        val localIdx = (lv - 1) % 10 // 0..9
        val t = localIdx / 9f        // 0..1 within act
        val overallT = (lv - 1) / 99f

        val seed = 1000 + lv * 7919
        val rng = SeededRng(seed)

        val arenaCx = WORLD_W * 0.50f
        val arenaCy = WORLD_H * 0.40f
        val arenaRadius = (WORLD_W * (0.378f + (actNum % 2) * 0.014f + t * 0.016f)).coerceIn(392f, 442f)

        val gateMode = when (actNum) {
            1 -> GateMode.WIDE_OPEN
            2 -> if (localIdx < 5) GateMode.WIDE_OPEN else GateMode.STANDARD
            3 -> GateMode.NARROW
            4 -> GateMode.STANDARD
            5 -> if (localIdx % 2 == 0) GateMode.SPLIT_DEFLECT else GateMode.STANDARD
            6 -> GateMode.NARROW
            7 -> GateMode.SPLIT_DEFLECT
            8 -> GateMode.PULSING_GATE
            9 -> GateMode.NARROW
            else -> GateMode.PULSING_GATE
        }

        val gateHalfAngle = when (gateMode) {
            GateMode.WIDE_OPEN -> 0.50f - t * 0.04f
            GateMode.STANDARD -> 0.42f
            GateMode.NARROW -> 0.33f
            GateMode.SPLIT_DEFLECT -> 0.46f
            GateMode.PULSING_GATE -> 0.39f
        }

        val moundShape = when (actNum) {
            1 -> MoundShape.CIRCLE
            2 -> if (localIdx < 6) MoundShape.CIRCLE else MoundShape.HEX_CRYSTAL
            3 -> MoundShape.TWIN_LOBE
            4 -> MoundShape.CIRCLE
            5 -> MoundShape.DIAMOND
            6 -> MoundShape.HEX_CRYSTAL
            7 -> MoundShape.TRI_CORE
            8 -> MoundShape.DIAMOND
            9 -> MoundShape.TWIN_LOBE
            else -> MoundShape.BOSS_GEOMETRIC
        }

        val moundScale = when (actNum) {
            1 -> 0.85f + t * 0.12f
            2 -> 0.92f + t * 0.12f
            3 -> 1.05f + t * 0.15f
            4 -> 0.98f + t * 0.12f
            5 -> 1.02f + t * 0.12f
            6 -> 1.08f + t * 0.12f
            7 -> 1.00f + t * 0.12f
            8 -> 1.04f + t * 0.14f
            9 -> 1.12f + t * 0.10f
            else -> 1.16f + t * 0.08f
        }

        val moundCenterY = arenaCy + arenaRadius * 0.28f
        val moundCircles = buildMoundCircles(moundShape, arenaCx, moundCenterY, moundScale, rng)

        // Dense packing: keep the circular arena visually full of target orbs from Act 1 onward
        val (targetCount, maxBallsCap, spawnPerBreak) = when (actNum) {
            1 -> Triple((120 + (t * 45f).toInt()), 140, 1)
            2 -> Triple((165 + (t * 40f).toInt()), 170, if (localIdx < 5) 1 else 2)
            3 -> Triple((195 + (t * 40f).toInt()), 200, if (localIdx < 6) 1 else 2)
            4 -> Triple((220 + (t * 35f).toInt()), 220, 2)
            5 -> Triple((240 + (t * 35f).toInt()), 240, 2)
            6 -> Triple((260 + (t * 35f).toInt()), 260, 2)
            7 -> Triple((280 + (t * 35f).toInt()), 280, 2)
            8 -> Triple((300 + (t * 35f).toInt()), 300, 2)
            9 -> Triple((320 + (t * 35f).toInt()), 320, if (localIdx < 5) 2 else 3)
            else -> Triple((345 + (t * 35f).toInt()), 360, if (lv == 100) 4 else 3)
        }

        val actModifier = when (actNum) {
            1 -> ActModifier.NONE
            2 -> ActModifier.BOUNCY_PEGS
            3 -> ActModifier.STRONG_MOUND
            4 -> ActModifier.GRAVITY_WELL
            5 -> ActModifier.OSCILLATING_CLUSTERS
            6 -> ActModifier.CHAIN_FUSE
            7 -> ActModifier.MULTIPLIER_GATES
            8 -> ActModifier.PULSING_ARENA
            9 -> ActModifier.ARMORED_NODES
            else -> ActModifier.BOSS_CORE
        }

        val packingPattern = when (actNum) {
            1 -> PackingPattern.HEX_GRID
            2 -> PackingPattern.CONCENTRIC_RINGS
            3 -> PackingPattern.HEX_GRID
            4 -> PackingPattern.SPIRAL_SHELL
            5 -> PackingPattern.CLUSTER_ORBIT
            6 -> PackingPattern.ARMORED_LAYERS
            7 -> PackingPattern.HEX_GRID
            8 -> PackingPattern.CONCENTRIC_RINGS
            9 -> PackingPattern.ARMORED_LAYERS
            else -> PackingPattern.BOSS_RING
        }

        val ballRadius = (13.0f - overallT * 2.2f).coerceIn(10.5f, 13.5f)
        val targets = buildTargets(
            pattern = packingPattern,
            desiredCount = targetCount,
            actNum = actNum,
            localIdx = localIdx,
            arenaCx = arenaCx,
            arenaCy = arenaCy,
            arenaRadius = arenaRadius,
            moundCircles = moundCircles,
            gateHalfAngle = gateHalfAngle,
            rng = rng,
        )

        val pegCount = when (actNum) {
            1 -> if (localIdx < 4) 0 else if (localIdx < 8) 1 else 2
            2 -> 4 + (t * 4f).toInt()
            3 -> 8 + (t * 4f).toInt()
            4 -> 6 + (t * 4f).toInt()
            5 -> 12 + (t * 4f).toInt()
            6 -> 8 + (t * 4f).toInt()
            7 -> 14 + (t * 6f).toInt()
            8 -> 10 + (t * 6f).toInt()
            9 -> 12 + (t * 4f).toInt()
            else -> 12 + (t * 6f).toInt()
        }

        val paddleY = WORLD_H * 0.868f
        val paddleWidth = when (actNum) {
            1 -> 268f - t * 14f
            2 -> 244f - t * 12f
            3 -> 216f - t * 10f
            4 -> 224f - t * 12f
            5 -> 210f - t * 10f
            6 -> 210f - t * 10f
            7 -> 208f - t * 10f
            8 -> 186f - t * 8f
            9 -> 196f - t * 8f
            else -> 192f - t * 10f
        }

        val (pegs, rails) = buildDeflectorField(
            actNum = actNum,
            localIdx = localIdx,
            pegCount = pegCount,
            arenaCx = arenaCx,
            arenaCy = arenaCy,
            arenaRadius = arenaRadius,
            paddleY = paddleY,
            rng = rng,
        )

        val gravity = when (actNum) {
            1 -> 265f
            2 -> 290f
            3 -> 320f
            4 -> 250f // gravity well dominates near center
            5 -> 330f
            6 -> 340f
            7 -> 350f
            8 -> 360f
            9 -> 370f
            else -> 385f
        }

        val baseSpeed = (820f + overallT * 240f).coerceIn(820f, 1120f)
        val bossWeakPoints = if (actNum == 10) targets.count { it.isWeakPoint } else 0

        return LevelConfig(
            levelIndex = lv,
            actNumber = actNum,
            actTitleFa = act.titleFa,
            seed = seed,
            arenaCenterX = arenaCx,
            arenaCenterY = arenaCy,
            arenaRadius = arenaRadius,
            gateMode = gateMode,
            gateHalfAngleRad = gateHalfAngle,
            moundShape = moundShape,
            moundScale = moundScale,
            moundCircles = moundCircles,
            targets = targets,
            pegs = pegs,
            rails = rails,
            gravity = gravity,
            wallRestitution = 0.96f,
            targetRestitution = 0.94f,
            pegRestitution = if (actNum == 2 || actNum == 5) 1.08f else 1.01f,
            paddleRestitution = 1.02f,
            ballRadius = ballRadius,
            baseSpeed = baseSpeed,
            minSpeed = 320f,
            maxSpeed = 2100f,
            spawnPerBreak = spawnPerBreak,
            maxBallsCap = maxBallsCap,
            paddleY = paddleY,
            paddleWidth = paddleWidth,
            wideDurationMs = 7500L,
            wideCooldownMs = 14000L - (actNum * 250L).coerceAtMost(2000L),
            actModifier = actModifier,
            isBossLevel = actNum == 10,
            bossWeakPoints = bossWeakPoints,
        )
    }

    private fun buildMoundCircles(
        shape: MoundShape,
        cx: Float,
        cy: Float,
        scale: Float,
        rng: SeededRng,
    ): List<MoundCircle> {
        val list = ArrayList<MoundCircle>(5)
        val baseR = 64f * scale
        when (shape) {
            MoundShape.CIRCLE -> {
                list.add(MoundCircle(cx, cy, baseR))
                list.add(MoundCircle(cx - baseR * 0.48f, cy + baseR * 0.25f, baseR * 0.62f))
                list.add(MoundCircle(cx + baseR * 0.48f, cy + baseR * 0.25f, baseR * 0.62f))
            }
            MoundShape.TWIN_LOBE -> {
                list.add(MoundCircle(cx - baseR * 0.72f, cy + 4f, baseR * 0.72f))
                list.add(MoundCircle(cx + baseR * 0.72f, cy + 4f, baseR * 0.72f))
                list.add(MoundCircle(cx, cy + baseR * 0.32f, baseR * 0.56f))
            }
            MoundShape.DIAMOND -> {
                list.add(MoundCircle(cx, cy - baseR * 0.55f, baseR * 0.48f))
                list.add(MoundCircle(cx, cy + baseR * 0.40f, baseR * 0.62f))
                list.add(MoundCircle(cx - baseR * 0.55f, cy, baseR * 0.46f))
                list.add(MoundCircle(cx + baseR * 0.55f, cy, baseR * 0.46f))
            }
            MoundShape.HEX_CRYSTAL -> {
                list.add(MoundCircle(cx, cy, baseR * 0.78f))
                for (i in 0..2) {
                    val a = (-PI / 2.0 + i * 2.0 * PI / 3.0).toFloat()
                    list.add(
                        MoundCircle(
                            cx + cos(a) * baseR * 0.52f,
                            cy + sin(a) * baseR * 0.52f,
                            baseR * 0.44f,
                        )
                    )
                }
            }
            MoundShape.TRI_CORE -> {
                val j = rng.range(-6f, 6f)
                list.add(MoundCircle(cx + j, cy - baseR * 0.48f, baseR * 0.52f))
                list.add(MoundCircle(cx - baseR * 0.62f, cy + baseR * 0.34f, baseR * 0.56f))
                list.add(MoundCircle(cx + baseR * 0.62f, cy + baseR * 0.34f, baseR * 0.56f))
            }
            MoundShape.BOSS_GEOMETRIC -> {
                list.add(MoundCircle(cx, cy - 30f, baseR * 0.76f))
                list.add(MoundCircle(cx - baseR * 0.66f, cy + 16f, baseR * 0.48f))
                list.add(MoundCircle(cx + baseR * 0.66f, cy + 16f, baseR * 0.48f))
                list.add(MoundCircle(cx, cy + baseR * 0.48f, baseR * 0.46f))
            }
        }
        return list
    }

    private fun isInsideMound(
        x: Float,
        y: Float,
        targetR: Float,
        moundCircles: List<MoundCircle>,
        margin: Float,
    ): Boolean {
        for (i in moundCircles.indices) {
            val m = moundCircles[i]
            val d = hypot(x - m.ox, y - m.oy)
            if (d < m.radius + targetR + margin) return true
        }
        return false
    }

    private fun buildTargets(
        pattern: PackingPattern,
        desiredCount: Int,
        actNum: Int,
        localIdx: Int,
        arenaCx: Float,
        arenaCy: Float,
        arenaRadius: Float,
        moundCircles: List<MoundCircle>,
        gateHalfAngle: Float,
        rng: SeededRng,
    ): List<TargetDef> {
        val candidates = ArrayList<Pair<Float, Float>>(desiredCount + 120)
        // Adaptive target radius + tight spacing so the circular arena is packed completely full
        val targetR = when {
            desiredCount <= 135 -> 24.5f
            desiredCount <= 175 -> 21.5f
            desiredCount <= 220 -> 19.2f
            desiredCount <= 265 -> 17.4f
            desiredCount <= 315 -> 15.6f
            else -> 14.3f
        }
        val spacing = targetR * 2.08f
        val maxPackR = arenaRadius - targetR - 11f
        val moundMargin = 10f

        when (pattern) {
            PackingPattern.HEX_GRID, PackingPattern.ARMORED_LAYERS -> {
                val rowH = spacing * 0.866f
                var row = -((maxPackR / rowH).toInt()) - 1
                val maxRow = ((maxPackR / rowH).toInt()) + 1
                while (row <= maxRow) {
                    val y = arenaCy + row * rowH
                    val xOffset = if ((row and 1) == 0) 0f else spacing * 0.5f
                    var col = -((maxPackR / spacing).toInt()) - 1
                    val maxCol = ((maxPackR / spacing).toInt()) + 1
                    while (col <= maxCol) {
                        val x = arenaCx + col * spacing + xOffset
                        val dx = x - arenaCx
                        val dy = y - arenaCy
                        val dist = hypot(dx, dy)
                        if (dist <= maxPackR && y <= arenaCy + arenaRadius * 0.80f) {
                            if (!isInsideMound(x, y, targetR, moundCircles, moundMargin)) {
                                // Keep narrow entry corridor just above bottom gate so launched ball hits inner orbs immediately
                                val bottomCorridor = (y > arenaCy + arenaRadius * 0.56f && kotlin.math.abs(dx) < arenaRadius * sin(gateHalfAngle) * 0.42f)
                                if (!bottomCorridor) {
                                    candidates.add(x to y)
                                }
                            }
                        }
                        col++
                    }
                    row++
                }
            }
            PackingPattern.CONCENTRIC_RINGS, PackingPattern.BOSS_RING -> {
                val ringCount = (maxPackR / spacing).toInt().coerceAtLeast(3)
                for (rIdx in 1..ringCount) {
                    val rad = rIdx * spacing
                    if (rad > maxPackR) break
                    val circ = 2f * PI.toFloat() * rad
                    val count = max(6, (circ / spacing).toInt())
                    val phase = if ((rIdx and 1) == 0) 0f else (PI.toFloat() / count)
                    for (k in 0 until count) {
                        val a = phase + k * (2f * PI.toFloat() / count)
                        val x = arenaCx + cos(a) * rad
                        val y = arenaCy + sin(a) * rad
                        if (y > arenaCy + arenaRadius * 0.80f) continue
                        val bottomCorridor = (y > arenaCy + arenaRadius * 0.56f && kotlin.math.abs(x - arenaCx) < arenaRadius * sin(gateHalfAngle) * 0.40f)
                        if (!bottomCorridor && !isInsideMound(x, y, targetR, moundCircles, moundMargin)) {
                            candidates.add(x to y)
                        }
                    }
                }
            }
            PackingPattern.SPIRAL_SHELL -> {
                val totalSteps = desiredCount * 3
                var angle = 0f
                var rad = 85f
                val b = spacing * 0.165f
                for (i in 0 until totalSteps) {
                    val x = arenaCx + cos(angle) * rad
                    val y = arenaCy + sin(angle) * rad
                    if (rad <= maxPackR && y <= arenaCy + arenaRadius * 0.72f &&
                        !isInsideMound(x, y, targetR, moundCircles, moundMargin)
                    ) {
                        var tooClose = false
                        for (j in candidates.indices) {
                            val p = candidates[j]
                            if (hypot(x - p.first, y - p.second) < spacing * 0.94f) {
                                tooClose = true
                                break
                            }
                        }
                        if (!tooClose) candidates.add(x to y)
                    }
                    val step = spacing / max(rad, 50f)
                    angle += step
                    rad = 70f + b * angle
                    if (rad > maxPackR + spacing) break
                }
            }
            PackingPattern.CLUSTER_ORBIT -> {
                val ringCount = (maxPackR / spacing).toInt().coerceAtLeast(3)
                for (rIdx in 1..ringCount) {
                    val rad = rIdx * spacing
                    if (rad > maxPackR) break
                    val circ = 2f * PI.toFloat() * rad
                    val count = max(6, (circ / spacing).toInt())
                    for (k in 0 until count) {
                        val a = k * (2f * PI.toFloat() / count) + (rIdx * 0.25f)
                        val x = arenaCx + cos(a) * rad
                        val y = arenaCy + sin(a) * rad
                        if (y > arenaCy + arenaRadius * 0.72f) continue
                        if (!isInsideMound(x, y, targetR, moundCircles, moundMargin)) {
                            candidates.add(x to y)
                        }
                    }
                }
            }
        }

        // Precompute sort key with seeded jitter so TimSort ordering is strictly deterministic & transitive
        val scoredCandidates = ArrayList<Triple<Float, Float, Float>>(candidates.size)
        for (i in candidates.indices) {
            val (x, y) = candidates[i]
            val topBias = (y - (arenaCy - arenaRadius * 0.35f)) * 0.95f
            val symBias = kotlin.math.abs(x - arenaCx) * 0.12f
            scoredCandidates.add(Triple(x, y, topBias + symBias + rng.range(-18f, 18f)))
        }
        scoredCandidates.sortBy { it.third }

        val chosenCount = min(desiredCount, scoredCandidates.size)
        val result = ArrayList<TargetDef>(chosenCount)
        val weakCount = if (actNum == 10) (4 + (localIdx / 3)).coerceAtMost(7) else 0

        for (i in 0 until chosenCount) {
            val item = scoredCandidates[i]
            val x = item.first
            val y = item.second
            val distFromMound = hypot(x - arenaCx, y - (arenaCy + arenaRadius * 0.22f))
            val isWeak = actNum == 10 && i < weakCount
            val hp = when {
                isWeak -> 3
                actNum == 1 -> 1
                actNum == 2 -> if (distFromMound < arenaRadius * 0.50f && localIdx >= 4) 2 else 1
                actNum == 3 -> 2
                actNum == 4 -> if (i % 3 == 0) 2 else 1
                actNum == 5 -> if (i % 2 == 0) 2 else 1
                actNum == 6 -> if (distFromMound < arenaRadius * 0.48f) 3 else 2
                actNum == 7 -> if (i % 4 == 0) 3 else 2
                actNum == 8 -> if (i % 3 == 0) 3 else 2
                actNum == 9 -> if (localIdx >= 4 || distFromMound < arenaRadius * 0.62f) 3 else 2
                else -> if (i % 2 == 0) 3 else 2
            }
            val isFuse = actNum == 6 && (i % 13 == 4)
            val orbitRadius = if (actNum == 5 || isWeak) hypot(x - arenaCx, y - arenaCy) else 0f
            val orbitAngle = if (actNum == 5 || isWeak) kotlin.math.atan2(y - arenaCy, x - arenaCx) else 0f
            result.add(
                TargetDef(
                    x = x,
                    y = y,
                    radius = if (isWeak) targetR * 1.25f else targetR,
                    hp = hp,
                    isFuse = isFuse,
                    isWeakPoint = isWeak,
                    orbitAngle = orbitAngle,
                    orbitRadius = orbitRadius,
                )
            )
        }
        return result
    }

    private fun buildDeflectorField(
        actNum: Int,
        localIdx: Int,
        pegCount: Int,
        arenaCx: Float,
        arenaCy: Float,
        arenaRadius: Float,
        paddleY: Float,
        rng: SeededRng,
    ): Pair<List<PegDef>, List<RailDef>> {
        val pegs = ArrayList<PegDef>(pegCount + 2)
        val rails = ArrayList<RailDef>(6)

        val fieldTop = arenaCy + arenaRadius + 28f
        val fieldBottom = paddleY - 125f
        val fieldHeight = max(120f, fieldBottom - fieldTop)

        // Classic angled deflector rails (\ | /) below the arena gate
        val leftRailX1 = arenaCx - arenaRadius * 0.88f
        val rightRailX1 = arenaCx + arenaRadius * 0.88f
        val railYTop = arenaCy + arenaRadius * 0.88f
        val railYBot = fieldTop + fieldHeight * 0.45f
        val railRest = if (actNum == 5) 1.12f else 0.98f

        rails.add(
            RailDef(
                ax = leftRailX1,
                ay = railYTop,
                bx = arenaCx - 220f,
                by = railYBot,
                radius = 12f,
                restitution = railRest,
                isSpeedPad = actNum == 8,
            )
        )
        rails.add(
            RailDef(
                ax = rightRailX1,
                ay = railYTop,
                bx = arenaCx + 220f,
                by = railYBot,
                radius = 12f,
                restitution = railRest,
                isSpeedPad = actNum == 8,
            )
        )

        if (actNum >= 3) {
            // Optional central micro-divider rail (|) or lower speed guide
            val y1 = fieldTop + fieldHeight * 0.16f
            val y2 = fieldTop + fieldHeight * 0.56f
            if (actNum == 5 || actNum == 7 || actNum == 10 || (localIdx % 2 == 1)) {
                rails.add(
                    RailDef(
                        ax = arenaCx,
                        ay = y1,
                        bx = arenaCx,
                        by = y2,
                        radius = 10f,
                        restitution = railRest,
                        isSpeedPad = actNum == 8,
                    )
                )
            }
        }

        // Side funnel walls keeping balls inside virtual playfield
        rails.add(RailDef(32f, arenaCy + arenaRadius * 0.35f, 32f, paddleY + 90f, 10f, 0.94f))
        rails.add(RailDef(WORLD_W - 32f, arenaCy + arenaRadius * 0.35f, WORLD_W - 32f, paddleY + 90f, 10f, 0.94f))

        // Symmetrical lower deflector pegs
        val halfPairs = pegCount / 2
        val oddCenter = (pegCount and 1) == 1
        val pegRadius = if (actNum == 7) 14f else 16f

        if (oddCenter) {
            pegs.add(
                PegDef(
                    x = arenaCx,
                    y = fieldTop + fieldHeight * 0.38f,
                    radius = pegRadius + 3f,
                    isBumper = actNum == 2 || actNum == 5,
                    isMultiplier = actNum == 7,
                )
            )
        }

        for (i in 0 until halfPairs) {
            val row = i / 2
            val col = i % 2
            val normY = ((row + 0.6f) / max(1, (halfPairs + 1) / 2)).coerceIn(0.18f, 0.86f)
            val py = fieldTop + fieldHeight * normY + rng.range(-10f, 10f)
            val spread = 135f + col * 145f + (row % 2) * 58f + rng.range(-14f, 14f)
            val isBumper = (actNum == 2 || actNum == 5 || actNum == 8) && (i % 2 == 0)
            val isMult = actNum == 7 && (i % 3 == 0)

            val lx = (arenaCx - spread).coerceIn(92f, arenaCx - 64f)
            val rx = (arenaCx + spread).coerceIn(arenaCx + 64f, WORLD_W - 92f)
            pegs.add(PegDef(lx, py, pegRadius, isBumper, isMult))
            pegs.add(PegDef(rx, py, pegRadius, isBumper, isMult))
        }

        return pegs to rails
    }
}
