package com.example.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.example.game.ActModifier
import com.example.game.LevelGenerator
import com.example.physics.PhysicsWorld
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure OpenGL ES 2.0 renderer with custom GLSL shaders.
 * Zero per-frame heap allocations: all vertex buffers are direct, preallocated once.
 * Virtual logical space: 1080 x 1920, adaptively fitted to any portrait aspect (9:16..20:9).
 */
class GlesRenderer(
    private val world: PhysicsWorld,
    private val onHudTick: () -> Unit,
) : GLSurfaceView.Renderer {

    private var surfaceW = 1080
    private var surfaceH = 1920
    var viewScale = 1f
        private set
    var viewOffsetX = 0f
        private set
    var viewOffsetY = 0f
        private set

    // Timing
    private var lastFrameNanos = 0L
    private var hudAccumSec = 0f
    private var animTime = 0f

    // GL Programs
    private var bgProgram = 0
    private var bgPosLoc = 0
    private var bgTimeLoc = 0
    private var bgDangerLoc = 0
    private var bgArenaLoc = 0
    private var bgResLoc = 0

    private var sdfProgram = 0
    private var sdfPosLoc = 0
    private var sdfUvLoc = 0
    private var sdfColorLoc = 0
    private var sdfModeLoc = 0
    private var sdfMvpLoc = 0

    private var polyProgram = 0
    private var polyPosLoc = 0
    private var polyColorLoc = 0
    private var polyMvpLoc = 0

    // Preallocated Orthographic/Viewport projection transform (maps 1080x1920 -> NDC)
    private val projMatrix = FloatArray(16)

    // Background fullscreen quad
    private val bgQuadBuf: FloatBuffer = allocFloatBuffer(12).apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f, 1f))
        position(0)
    }

    // Batched SDF Quads: stride = 9 floats (x, y, u, v, r, g, b, a, mode)
    private val MAX_SDF_QUADS = 2600
    private val SDF_FLOATS_PER_VERT = 9
    private val SDF_VERTS_PER_QUAD = 6
    private val sdfArray = FloatArray(MAX_SDF_QUADS * SDF_VERTS_PER_QUAD * SDF_FLOATS_PER_VERT)
    private val sdfBuffer: FloatBuffer = allocFloatBuffer(sdfArray.size)
    private var sdfQuadCount = 0

    // Batched Poly Triangles: stride = 6 floats (x, y, r, g, b, a)
    private val MAX_POLY_VERTS = 26000
    private val POLY_FLOATS_PER_VERT = 6
    private val polyArray = FloatArray(MAX_POLY_VERTS * POLY_FLOATS_PER_VERT)
    private val polyBuffer: FloatBuffer = allocFloatBuffer(polyArray.size)
    private var polyVertCount = 0

    // Reusable temp color RGB triplets (indexed 0..5)
    private val palR = floatArrayOf(1.00f, 1.00f, 0.40f, 1.00f, 1.00f, 1.00f)
    private val palG = floatArrayOf(0.48f, 0.72f, 0.91f, 1.00f, 0.84f, 0.31f)
    private val palB = floatArrayOf(0.42f, 0.42f, 1.00f, 1.00f, 0.32f, 0.43f)

    private fun allocFloatBuffer(floatCount: Int): FloatBuffer =
        ByteBuffer.allocateDirect(floatCount * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.024f, 0.031f, 0.071f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        bgProgram = buildProgram(BG_VS, BG_FS)
        bgPosLoc = GLES20.glGetAttribLocation(bgProgram, "aPos")
        bgTimeLoc = GLES20.glGetUniformLocation(bgProgram, "uTime")
        bgDangerLoc = GLES20.glGetUniformLocation(bgProgram, "uDanger")
        bgArenaLoc = GLES20.glGetUniformLocation(bgProgram, "uArena")
        bgResLoc = GLES20.glGetUniformLocation(bgProgram, "uRes")

        sdfProgram = buildProgram(SDF_VS, SDF_FS)
        sdfPosLoc = GLES20.glGetAttribLocation(sdfProgram, "aPos")
        sdfUvLoc = GLES20.glGetAttribLocation(sdfProgram, "aUv")
        sdfColorLoc = GLES20.glGetAttribLocation(sdfProgram, "aColor")
        sdfModeLoc = GLES20.glGetAttribLocation(sdfProgram, "aMode")
        sdfMvpLoc = GLES20.glGetUniformLocation(sdfProgram, "uMvp")

        polyProgram = buildProgram(POLY_VS, POLY_FS)
        polyPosLoc = GLES20.glGetAttribLocation(polyProgram, "aPos")
        polyColorLoc = GLES20.glGetAttribLocation(polyProgram, "aColor")
        polyMvpLoc = GLES20.glGetUniformLocation(polyProgram, "uMvp")

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceW = max(1, width)
        surfaceH = max(1, height)
        GLES20.glViewport(0, 0, surfaceW, surfaceH)

        // Adaptive fit: keep full 1080x1920 logical arena visible on 9:16 and 20:9 displays
        val scaleX = surfaceW / LevelGenerator.WORLD_W
        val scaleY = surfaceH / LevelGenerator.WORLD_H
        viewScale = min(scaleX, scaleY)
        val drawW = LevelGenerator.WORLD_W * viewScale
        val drawH = LevelGenerator.WORLD_H * viewScale
        viewOffsetX = (surfaceW - drawW) * 0.5f
        viewOffsetY = (surfaceH - drawH) * 0.5f
        updateProjectionMatrix(0f, 0f)
    }

    fun screenToWorldX(screenX: Float): Float = (screenX - viewOffsetX) / max(viewScale, 0.001f)

    private fun updateProjectionMatrix(shakeX: Float, shakeY: Float) {
        // Maps virtual [0..1080, 0..1920] (top-left origin) -> OpenGL NDC [-1..1]
        val sx = 2f * viewScale / surfaceW
        val sy = -2f * viewScale / surfaceH
        val tx = (2f * (viewOffsetX + shakeX * viewScale) / surfaceW) - 1f
        val ty = 1f - (2f * (viewOffsetY + shakeY * viewScale) / surfaceH)

        for (i in 0..15) projMatrix[i] = 0f
        projMatrix[0] = sx
        projMatrix[5] = sy
        projMatrix[10] = 1f
        projMatrix[12] = tx
        projMatrix[13] = ty
        projMatrix[15] = 1f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 1f / 60f else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.050f)
        lastFrameNanos = now
        animTime += dt

        // Step deterministic physics simulation
        world.stepFrame(dt)

        // Throttled HUD update (~20 Hz) to keep Compose silky & GC-free
        hudAccumSec += dt
        if (hudAccumSec >= 0.045f) {
            hudAccumSec = 0f
            onHudTick()
        }

        updateProjectionMatrix(world.shakeX, world.shakeY)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        // 1. Background cosmic shader
        drawBackground()

        // 2. Build & draw normal-blended solid geometry (rails, mound, arena ring, trails, shards, paddle)
        polyVertCount = 0
        sdfQuadCount = 0

        val cfg = world.config
        val cx = cfg.arenaCenterX
        val cy = cfg.arenaCenterY
        val R = world.currentArenaRadius

        // Arena outer subtle tick ring & main ring
        buildArenaRingGeometry(cx, cy, R, world.currentGateHalfAngle)

        // Deflector rails (\ | /) and speed pads
        buildRailsGeometry()

        // Faceted dark basalt Core Mound
        buildMoundGeometry()

        // Ball ribbon trails
        buildTrailsGeometry()

        // Shatter shards
        buildShardsGeometry()

        // Player paddle body
        buildPaddleGeometry()

        // Subtle danger line below paddle
        buildKillZoneHint()

        // Flush solid poly batch (normal alpha)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        flushPolys()

        // 3. Normal-blended SDF discs (targets with cracks, pegs, balls, mound rim dots)
        buildSdfSceneSolid()
        flushSdf()

        // 4. Additive glow pass (glow halos, shockwaves, particles, wide energy aura, critical ring)
        sdfQuadCount = 0
        buildSdfSceneAdditive()
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        flushSdf()
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawBackground() {
        GLES20.glUseProgram(bgProgram)
        bgQuadBuf.position(0)
        GLES20.glEnableVertexAttribArray(bgPosLoc)
        GLES20.glVertexAttribPointer(bgPosLoc, 2, GLES20.GL_FLOAT, false, 8, bgQuadBuf)

        val ax = (viewOffsetX + world.config.arenaCenterX * viewScale) / surfaceW
        val ay = 1f - (viewOffsetY + world.config.arenaCenterY * viewScale) / surfaceH
        GLES20.glUniform1f(bgTimeLoc, animTime)
        GLES20.glUniform1f(bgDangerLoc, world.dangerLevel)
        GLES20.glUniform2f(bgArenaLoc, ax, ay)
        GLES20.glUniform2f(bgResLoc, surfaceW.toFloat(), surfaceH.toFloat())
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(bgPosLoc)
    }

    private fun buildArenaRingGeometry(cx: Float, cy: Float, R: Float, gateHalfA: Float) {
        val segs = 72
        val startA = (PI / 2.0).toFloat() + gateHalfA
        val endA = (PI / 2.0).toFloat() + (2.0 * PI).toFloat() - gateHalfA
        val span = endA - startA

        // Soft dark inner backdrop ring shadow
        val step = span / segs
        for (i in 0 until segs) {
            val a0 = startA + i * step
            val a1 = a0 + step
            // Outer cyan glow band
            pushRingSegment(cx, cy, a0, a1, R - 3f, R + 16f, 0.25f, 0.86f, 1.0f, 0.24f)
            // Crisp ivory/cyan main wall
            pushRingSegment(cx, cy, a0, a1, R - 2f, R + 7.5f, 0.88f, 0.96f, 1.0f, 0.95f)
            // Subtle inner dark rim line for depth
            pushRingSegment(cx, cy, a0, a1, R - 6f, R - 2f, 0.20f, 0.62f, 0.82f, 0.45f)
        }

        // Radial tick marks around exterior perimeter
        val ticks = 48
        for (k in 0 until ticks) {
            val a = (k.toFloat() / ticks) * 2f * PI.toFloat()
            val dBot = kotlin.math.abs(((a - PI.toFloat() / 2f + 3f * PI.toFloat()) % (2f * PI.toFloat())) - PI.toFloat())
            if (dBot < gateHalfA + 0.05f) continue
            val isMajor = (k % 4 == 0)
            val rIn = R + 14f
            val rOut = R + (if (isMajor) 28f else 21f)
            pushSegmentLine(
                cx + cos(a) * rIn,
                cy + sin(a) * rIn,
                cx + cos(a) * rOut,
                cy + sin(a) * rOut,
                if (isMajor) 2.2f else 1.2f,
                0.55f, 0.90f, 1.0f, if (isMajor) 0.55f else 0.25f,
            )
        }

        // Gate energy indicator arcs near bottom opening
        val leftX = cx + cos(startA) * R
        val leftY = cy + sin(startA) * R
        val rightX = cx + cos(endA) * R
        val rightY = cy + sin(endA) * R
        val pulse = 0.55f + 0.45f * sin(animTime * 4f)
        pushSegmentLine(leftX, leftY, leftX - 18f, leftY + 34f, 4f, 0.40f, 0.92f, 1.0f, 0.60f * pulse)
        pushSegmentLine(rightX, rightY, rightX + 18f, rightY + 34f, 4f, 0.40f, 0.92f, 1.0f, 0.60f * pulse)

        // Act 4 gravity well ring hints
        if (world.config.actModifier == ActModifier.GRAVITY_WELL) {
            val wellR = R * (0.45f + 0.35f * (1f - (animTime * 0.55f) % 1f))
            val alpha = 0.20f * ((animTime * 0.55f) % 1f)
            val wSegs = 40
            for (i in 0 until wSegs) {
                val a0 = i * (2f * PI.toFloat() / wSegs)
                val a1 = (i + 1) * (2f * PI.toFloat() / wSegs)
                pushRingSegment(cx, cy + 30f, a0, a1, wellR - 2f, wellR + 2f, 0.55f, 0.62f, 1.0f, alpha)
            }
        }
    }

    private fun buildMoundGeometry() {
        val mCount = world.moundCount
        val flash = world.moundFlash
        val isBoss = world.config.isBossLevel
        for (m in 0 until mCount) {
            val ox = world.moundX[m]
            val oy = world.moundY[m]
            val rad = world.moundR[m] * 1.04f
            val sides = if (isBoss) 8 else 7
            val rotOffset = if (isBoss) world.bossAngle * 0.5f else m * 0.42f

            // Outer glowing basalt rim
            for (s in 0 until sides) {
                val a0 = rotOffset + s * (2f * PI.toFloat() / sides)
                val a1 = rotOffset + (s + 1) * (2f * PI.toFloat() / sides)
                val x0 = ox + cos(a0) * (rad + 4f)
                val y0 = oy + sin(a0) * (rad + 4f)
                val x1 = ox + cos(a1) * (rad + 4f)
                val y1 = oy + sin(a1) * (rad + 4f)
                val rr = if (isBoss) 1.0f else (0.28f + flash * 0.45f)
                val gg = if (isBoss) (0.72f + flash * 0.28f) else (0.75f + flash * 0.25f)
                val bb = if (isBoss) (0.22f + flash * 0.55f) else (0.95f)
                pushTri(ox, oy, x0, y0, x1, y1, rr, gg, bb, 0.50f + flash * 0.35f)
            }

            // Faceted dark crystalline body
            for (s in 0 until sides) {
                val a0 = rotOffset + s * (2f * PI.toFloat() / sides)
                val a1 = rotOffset + (s + 1) * (2f * PI.toFloat() / sides)
                val x0 = ox + cos(a0) * rad
                val y0 = oy + sin(a0) * rad
                val x1 = ox + cos(a1) * rad
                val y1 = oy + sin(a1) * rad
                val facetShade = 0.06f + 0.07f * sin(a0 - 1.1f) + flash * 0.14f
                pushTri(
                    ox, oy - rad * 0.12f,
                    x0, y0,
                    x1, y1,
                    facetShade * 0.85f,
                    facetShade * 1.15f,
                    facetShade * 1.75f + 0.05f,
                    0.98f,
                )
                // Crisp facet highlight edge
                pushSegmentLine(x0, y0, x1, y1, 2.2f, 0.38f + flash * 0.4f, 0.78f + flash * 0.2f, 0.96f, 0.55f)
            }
        }
    }

    private fun buildRailsGeometry() {
        for (k in 0 until world.railCount) {
            val ax = world.railAx[k]
            val ay = world.railAy[k]
            val bx = world.railBx[k]
            val by = world.railBy[k]
            val r = world.railR[k]
            val fl = world.railFlash[k]
            val spd = world.railIsSpeed[k]
            val cr = if (spd) 1.0f else (0.35f + fl * 0.55f)
            val cg = if (spd) (0.82f + fl * 0.18f) else (0.82f + fl * 0.18f)
            val cb = if (spd) 0.35f else 1.0f

            // Glow outer
            pushSegmentLine(ax, ay, bx, by, r * 2.5f, cr, cg, cb, 0.16f + fl * 0.28f)
            // Metallic dark body
            pushSegmentLine(ax, ay, bx, by, r * 1.85f, 0.12f, 0.18f, 0.32f, 0.95f)
            // Luminous inner core
            pushSegmentLine(ax, ay, bx, by, r * 0.70f, cr, cg, cb, 0.78f + fl * 0.22f)
        }
    }

    private fun buildTrailsGeometry() {
        val len = PhysicsWorld.TRAIL_LEN
        for (i in 0 until PhysicsWorld.MAX_BALLS) {
            if (!world.ballActive[i]) continue
            val isCrit = world.ballCritical[i]
            val head = world.ballTrailHead[i]
            val br = world.ballR[i]
            val tint = world.ballSpeedTint[i]
            val cr = if (isCrit) 1.0f else (0.65f + tint * 0.35f)
            val cg = if (isCrit) 0.94f else (0.90f + tint * 0.10f)
            val cb = if (isCrit) 0.65f else 1.0f
            val base = i * len
            for (step in 0 until len - 1) {
                val idx0 = (head - step + len) % len
                val idx1 = (head - step - 1 + len) % len
                val x0 = world.ballTrailX[base + idx0]
                val y0 = world.ballTrailY[base + idx0]
                val x1 = world.ballTrailX[base + idx1]
                val y1 = world.ballTrailY[base + idx1]
                if (hypot(x1 - x0, y1 - y0) > 120f) continue
                val fade = (1f - step.toFloat() / len)
                pushSegmentLine(x0, y0, x1, y1, br * 1.15f * fade, cr, cg, cb, fade * 0.36f)
            }
        }
    }

    private fun buildShardsGeometry() {
        for (i in 0 until PhysicsWorld.MAX_SHARDS) {
            if (!world.shardActive[i]) continue
            val lifeFrac = (world.shardLife[i] / world.shardMaxLife[i]).coerceIn(0f, 1f)
            val x = world.shardX[i]
            val y = world.shardY[i]
            val sz = world.shardSize[i] * (0.5f + 0.5f * lifeFrac)
            val a = world.shardAngle[i]
            val c = world.shardColor[i].coerceIn(0, 5)
            val x0 = x + cos(a) * sz
            val y0 = y + sin(a) * sz
            val x1 = x + cos(a + 2.15f) * sz * 0.85f
            val y1 = y + sin(a + 2.15f) * sz * 0.85f
            val x2 = x + cos(a + 4.25f) * sz * 0.7f
            val y2 = y + sin(a + 4.25f) * sz * 0.7f
            pushTri(x0, y0, x1, y1, x2, y2, palR[c], palG[c], palB[c], lifeFrac * 0.92f)
        }
    }

    private fun buildPaddleGeometry() {
        val px = world.paddleX
        val py = world.paddleY
        val squash = world.paddleSquash
        val hw = world.paddleHalfW * (1f + squash * 0.14f)
        val hh = world.paddleHalfH * (1f - squash * 0.22f)
        val wide = world.wideActive

        val cr = if (wide) 0.26f else 0.40f
        val cg = if (wide) 0.96f else 0.91f
        val cb = if (wide) 0.70f else 1.0f

        // Wide energy aura outline
        pushSegmentLine(px - hw, py, px + hw, py, hh * (if (wide) 3.1f else 2.5f), cr, cg, cb, if (wide) 0.28f else 0.16f)
        // Outer metallic hull
        pushSegmentLine(px - hw, py, px + hw, py, hh * 2.0f, 0.14f, 0.22f, 0.36f, 0.98f)
        // Luminous upper bevel bar
        pushSegmentLine(px - hw * 0.92f, py - hh * 0.28f, px + hw * 0.92f, py - hh * 0.28f, hh * 0.85f, cr, cg, cb, 0.95f)
        // Hot white center stripe
        pushSegmentLine(px - hw * 0.55f, py - hh * 0.32f, px + hw * 0.55f, py - hh * 0.32f, hh * 0.38f, 1f, 1f, 1f, 0.92f)
    }

    private fun buildKillZoneHint() {
        val danger = world.dangerLevel
        val alpha = 0.08f + danger * 0.45f
        val y = world.paddleY + PhysicsWorld.KILL_MARGIN
        pushSegmentLine(42f, y, LevelGenerator.WORLD_W - 42f, y, 2.5f + danger * 4f, 1.0f, 0.30f, 0.42f, alpha)
    }

    private fun buildSdfSceneSolid() {
        // Gate lip caps
        val cx = world.config.arenaCenterX
        val cy = world.config.arenaCenterY
        val R = world.currentArenaRadius
        val startA = (PI / 2.0).toFloat() + world.currentGateHalfAngle
        val endA = (PI / 2.0).toFloat() - world.currentGateHalfAngle
        pushSdfQuad(cx + cos(startA) * R, cy + sin(startA) * R, 13f, 0.65f, 0.95f, 1f, 0.98f, 1f)
        pushSdfQuad(cx + cos(endA) * R, cy + sin(endA) * R, 13f, 0.65f, 0.95f, 1f, 0.98f, 1f)

        // Target Nodes (Coral/Salmon -> Amber -> Crimson / Gold Weak Points)
        for (i in 0 until world.targetCount) {
            if (!world.targetAlive[i]) continue
            val x = world.targetX[i]
            val y = world.targetY[i]
            val r = world.targetR[i]
            val hp = world.targetHp[i]
            val maxHp = world.targetMaxHp[i]
            val fl = world.targetFlash[i]

            val cr: Float
            val cg: Float
            val cb: Float
            when {
                world.targetIsWeak[i] -> {
                    cr = 1.0f
                    cg = 0.84f + fl * 0.16f
                    cb = 0.25f + fl * 0.6f
                }
                world.targetIsFuse[i] -> {
                    val pulse = 0.5f + 0.5f * sin(animTime * 9f + i)
                    cr = 1.0f
                    cg = 0.26f + pulse * 0.35f + fl * 0.35f
                    cb = 0.30f + fl * 0.5f
                }
                hp >= 3 -> {
                    cr = 1.0f
                    cg = 0.34f + fl * 0.5f
                    cb = 0.44f + fl * 0.45f
                }
                hp == 2 -> {
                    cr = 1.0f
                    cg = 0.66f + fl * 0.3f
                    cb = 0.36f + fl * 0.5f
                }
                else -> {
                    cr = 1.0f
                    cg = 0.48f + fl * 0.4f
                    cb = 0.42f + fl * 0.45f
                }
            }
            pushSdfQuad(x, y, r, cr, cg, cb, 0.98f, 1f)

            // Crack ring indicator on damaged multi-HP targets
            if (hp < maxHp) {
                pushSdfQuad(x, y, r * 0.72f, 0.08f, 0.09f, 0.18f, 0.82f, 2f)
            }
        }

        // Deflector Pegs
        for (p in 0 until world.pegCount) {
            val x = world.pegX[p]
            val y = world.pegY[p]
            val r = world.pegR[p]
            val fl = world.pegFlash[p]
            when {
                world.pegIsMultiplier[p] -> pushSdfQuad(x, y, r * (1f + fl * 0.2f), 1.0f, 0.84f, 0.32f, 1f, 1f)
                world.pegIsBumper[p] -> pushSdfQuad(x, y, r * (1f + fl * 0.22f), 0.30f + fl * 0.6f, 0.96f, 0.72f, 1f, 1f)
                else -> pushSdfQuad(x, y, r * (1f + fl * 0.16f), 0.48f + fl * 0.5f, 0.88f + fl * 0.1f, 1.0f, 1f, 1f)
            }
        }

        // Active Balls (white-hot core with speed tint)
        for (i in 0 until PhysicsWorld.MAX_BALLS) {
            if (!world.ballActive[i]) continue
            val isCrit = world.ballCritical[i]
            val r = world.ballR[i]
            val tint = world.ballSpeedTint[i]
            if (isCrit) {
                pushSdfQuad(world.ballX[i], world.ballY[i], r * 1.08f, 1.0f, 0.96f, 0.74f, 1f, 1f)
            } else {
                pushSdfQuad(
                    world.ballX[i],
                    world.ballY[i],
                    r,
                    0.90f + tint * 0.10f,
                    0.96f + tint * 0.04f,
                    1.0f,
                    1f,
                    1f,
                )
            }
        }
    }

    private fun buildSdfSceneAdditive() {
        // Critical ball golden beacon ring so player never loses sight of it in 300-ball cascades
        for (i in 0 until PhysicsWorld.MAX_BALLS) {
            if (!world.ballActive[i]) continue
            val x = world.ballX[i]
            val y = world.ballY[i]
            val r = world.ballR[i]
            if (world.ballCritical[i]) {
                val pulse = 1f + 0.16f * sin(animTime * 8f)
                pushSdfQuad(x, y, r * 3.1f * pulse, 1.0f, 0.86f, 0.35f, 0.38f, 0f)
                pushSdfQuad(x, y, r * 1.85f * pulse, 1.0f, 0.92f, 0.45f, 0.78f, 2f)
            } else if (world.activeBallCount < 160) {
                pushSdfQuad(x, y, r * 2.15f, 0.40f, 0.91f, 1.0f, 0.18f, 0f)
            }
        }

        // Boss weak-point pulsing halo
        for (i in 0 until world.targetCount) {
            if (!world.targetAlive[i] || !world.targetIsWeak[i]) continue
            val pulse = 1f + 0.2f * sin(animTime * 6f + i)
            pushSdfQuad(world.targetX[i], world.targetY[i], world.targetR[i] * 2.3f * pulse, 1.0f, 0.82f, 0.22f, 0.42f, 0f)
        }

        // Shockwave rings
        for (i in 0 until PhysicsWorld.MAX_WAVES) {
            if (!world.waveActive[i]) continue
            val frac = (world.waveLife[i] / world.waveMaxLife[i]).coerceIn(0f, 1f)
            val c = world.waveColor[i].coerceIn(0, 5)
            pushSdfQuad(world.waveX[i], world.waveY[i], world.waveR[i], palR[c], palG[c], palB[c], frac * 0.72f, 2f)
        }

        // Particles
        for (i in 0 until PhysicsWorld.MAX_PARTICLES) {
            if (!world.partActive[i]) continue
            val frac = (world.partLife[i] / world.partMaxLife[i]).coerceIn(0f, 1f)
            val c = world.partColor[i].coerceIn(0, 5)
            pushSdfQuad(
                world.partX[i],
                world.partY[i],
                world.partSize[i] * (0.5f + frac * 0.9f),
                palR[c], palG[c], palB[c], frac * 0.88f, 0f,
            )
        }
    }

    private fun pushSdfQuad(x: Float, y: Float, radius: Float, r: Float, g: Float, b: Float, a: Float, mode: Float) {
        if (sdfQuadCount >= MAX_SDF_QUADS) return
        val x0 = x - radius
        val y0 = y - radius
        val x1 = x + radius
        val y1 = y + radius
        var p = sdfQuadCount * SDF_VERTS_PER_QUAD * SDF_FLOATS_PER_VERT
        // Tri 1
        p = putSdfVert(p, x0, y0, -1f, -1f, r, g, b, a, mode)
        p = putSdfVert(p, x1, y0, 1f, -1f, r, g, b, a, mode)
        p = putSdfVert(p, x0, y1, -1f, 1f, r, g, b, a, mode)
        // Tri 2
        p = putSdfVert(p, x0, y1, -1f, 1f, r, g, b, a, mode)
        p = putSdfVert(p, x1, y0, 1f, -1f, r, g, b, a, mode)
        putSdfVert(p, x1, y1, 1f, 1f, r, g, b, a, mode)
        sdfQuadCount++
    }

    private fun putSdfVert(idx: Int, x: Float, y: Float, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float, m: Float): Int {
        var p = idx
        sdfArray[p++] = x
        sdfArray[p++] = y
        sdfArray[p++] = u
        sdfArray[p++] = v
        sdfArray[p++] = r
        sdfArray[p++] = g
        sdfArray[p++] = b
        sdfArray[p++] = a
        sdfArray[p++] = m
        return p
    }

    private fun pushRingSegment(
        cx: Float,
        cy: Float,
        a0: Float,
        a1: Float,
        rIn: Float,
        rOut: Float,
        r: Float,
        g: Float,
        b: Float,
        a: Float,
    ) {
        val c0 = cos(a0)
        val s0 = sin(a0)
        val c1 = cos(a1)
        val s1 = sin(a1)
        val ix0 = cx + c0 * rIn
        val iy0 = cy + s0 * rIn
        val ox0 = cx + c0 * rOut
        val oy0 = cy + s0 * rOut
        val ix1 = cx + c1 * rIn
        val iy1 = cy + s1 * rIn
        val ox1 = cx + c1 * rOut
        val oy1 = cy + s1 * rOut
        pushTri(ix0, iy0, ox0, oy0, ox1, oy1, r, g, b, a)
        pushTri(ix0, iy0, ox1, oy1, ix1, iy1, r, g, b, a)
    }

    private fun pushSegmentLine(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        thickness: Float,
        r: Float,
        g: Float,
        b: Float,
        a: Float,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = max(hypot(dx, dy), 0.001f)
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        pushTri(x0 + nx, y0 + ny, x0 - nx, y0 - ny, x1 - nx, y1 - ny, r, g, b, a)
        pushTri(x0 + nx, y0 + ny, x1 - nx, y1 - ny, x1 + nx, y1 + ny, r, g, b, a)
    }

    private fun pushTri(
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        r: Float, g: Float, b: Float, a: Float,
    ) {
        if (polyVertCount + 3 > MAX_POLY_VERTS) return
        var p = polyVertCount * POLY_FLOATS_PER_VERT
        polyArray[p++] = x0; polyArray[p++] = y0; polyArray[p++] = r; polyArray[p++] = g; polyArray[p++] = b; polyArray[p++] = a
        polyArray[p++] = x1; polyArray[p++] = y1; polyArray[p++] = r; polyArray[p++] = g; polyArray[p++] = b; polyArray[p++] = a
        polyArray[p++] = x2; polyArray[p++] = y2; polyArray[p++] = r; polyArray[p++] = g; polyArray[p++] = b; polyArray[p++] = a
        polyVertCount += 3
    }

    private fun flushPolys() {
        if (polyVertCount == 0) return
        val floatCount = polyVertCount * POLY_FLOATS_PER_VERT
        polyBuffer.position(0)
        polyBuffer.put(polyArray, 0, floatCount)
        polyBuffer.position(0)

        GLES20.glUseProgram(polyProgram)
        GLES20.glUniformMatrix4fv(polyMvpLoc, 1, false, projMatrix, 0)
        val stride = POLY_FLOATS_PER_VERT * 4
        polyBuffer.position(0)
        GLES20.glEnableVertexAttribArray(polyPosLoc)
        GLES20.glVertexAttribPointer(polyPosLoc, 2, GLES20.GL_FLOAT, false, stride, polyBuffer)
        polyBuffer.position(2)
        GLES20.glEnableVertexAttribArray(polyColorLoc)
        GLES20.glVertexAttribPointer(polyColorLoc, 4, GLES20.GL_FLOAT, false, stride, polyBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, polyVertCount)
        GLES20.glDisableVertexAttribArray(polyPosLoc)
        GLES20.glDisableVertexAttribArray(polyColorLoc)
    }

    private fun flushSdf() {
        if (sdfQuadCount == 0) return
        val vertCount = sdfQuadCount * SDF_VERTS_PER_QUAD
        val floatCount = vertCount * SDF_FLOATS_PER_VERT
        sdfBuffer.position(0)
        sdfBuffer.put(sdfArray, 0, floatCount)
        sdfBuffer.position(0)

        GLES20.glUseProgram(sdfProgram)
        GLES20.glUniformMatrix4fv(sdfMvpLoc, 1, false, projMatrix, 0)
        val stride = SDF_FLOATS_PER_VERT * 4
        sdfBuffer.position(0)
        GLES20.glEnableVertexAttribArray(sdfPosLoc)
        GLES20.glVertexAttribPointer(sdfPosLoc, 2, GLES20.GL_FLOAT, false, stride, sdfBuffer)
        sdfBuffer.position(2)
        GLES20.glEnableVertexAttribArray(sdfUvLoc)
        GLES20.glVertexAttribPointer(sdfUvLoc, 2, GLES20.GL_FLOAT, false, stride, sdfBuffer)
        sdfBuffer.position(4)
        GLES20.glEnableVertexAttribArray(sdfColorLoc)
        GLES20.glVertexAttribPointer(sdfColorLoc, 4, GLES20.GL_FLOAT, false, stride, sdfBuffer)
        sdfBuffer.position(8)
        GLES20.glEnableVertexAttribArray(sdfModeLoc)
        GLES20.glVertexAttribPointer(sdfModeLoc, 1, GLES20.GL_FLOAT, false, stride, sdfBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)
        GLES20.glDisableVertexAttribArray(sdfPosLoc)
        GLES20.glDisableVertexAttribArray(sdfUvLoc)
        GLES20.glDisableVertexAttribArray(sdfColorLoc)
        GLES20.glDisableVertexAttribArray(sdfModeLoc)
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        private const val BG_VS = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val BG_FS = """
            precision mediump float;
            varying vec2 vUv;
            uniform float uTime;
            uniform float uDanger;
            uniform vec2 uArena;
            uniform vec2 uRes;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            void main() {
                vec3 topC = vec3(0.024, 0.031, 0.071);
                vec3 botC = vec3(0.043, 0.063, 0.149);
                vec3 col = mix(botC, topC, vUv.y);

                vec2 aspect = vec2(uRes.x / max(uRes.y, 1.0), 1.0);
                float dArena = length((vUv - uArena) * aspect);
                float arenaGlow = exp(-dArena * 3.8) * 0.18;
                col += vec3(0.10, 0.34, 0.52) * arenaGlow;

                float dBot = (1.0 - vUv.y);
                col += vec3(0.65, 0.09, 0.16) * pow(max(0.0, 1.0 - dBot * 2.8), 2.5) * uDanger * 0.5;

                // Subtle starfield
                vec2 starGrid = floor(vUv * vec2(42.0, 74.0));
                float rnd = hash(starGrid);
                if (rnd > 0.962) {
                    vec2 f = fract(vUv * vec2(42.0, 74.0)) - 0.5;
                    float twinkle = 0.55 + 0.45 * sin(uTime * 2.5 + rnd * 100.0);
                    float star = smoothstep(0.18, 0.01, length(f)) * twinkle;
                    col += vec3(0.75, 0.90, 1.0) * star * 0.55;
                }
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val SDF_VS = """
            uniform mat4 uMvp;
            attribute vec2 aPos;
            attribute vec2 aUv;
            attribute vec4 aColor;
            attribute float aMode;
            varying vec2 vUv;
            varying vec4 vColor;
            varying float vMode;
            void main() {
                vUv = aUv;
                vColor = aColor;
                vMode = aMode;
                gl_Position = uMvp * vec4(aPos, 0.0, 1.0);
            }
        """

        private const val SDF_FS = """
            precision mediump float;
            varying vec2 vUv;
            varying vec4 vColor;
            varying float vMode;
            void main() {
                float d = length(vUv);
                if (d > 1.0) discard;
                if (vMode < 0.5) {
                    // Additive radial glow halo
                    float glow = pow(1.0 - d, 2.2);
                    gl_FragColor = vec4(vColor.rgb, vColor.a * glow);
                } else if (vMode < 1.5) {
                    // Glossy 3D-lit sphere with crisp rim and specular dot
                    float edge = smoothstep(1.0, 0.84, d);
                    float z = sqrt(max(0.0, 1.0 - d * d));
                    vec3 n = normalize(vec3(vUv.x, -vUv.y, z));
                    vec3 lightDir = normalize(vec3(-0.38, 0.55, 0.74));
                    float diff = max(0.32, dot(n, lightDir));
                    float spec = pow(max(0.0, dot(reflect(-lightDir, n), vec3(0.0, 0.0, 1.0))), 16.0);
                    float rim = pow(1.0 - z, 2.5) * 0.40;
                    vec3 rgb = vColor.rgb * (diff * 0.92 + 0.16) + vec3(1.0) * spec * 0.62 + vColor.rgb * rim;
                    gl_FragColor = vec4(rgb, vColor.a * edge);
                } else {
                    // Anti-aliased ring
                    float ring = smoothstep(0.66, 0.80, d) * smoothstep(1.0, 0.88, d);
                    gl_FragColor = vec4(vColor.rgb, vColor.a * ring);
                }
            }
        """

        private const val POLY_VS = """
            uniform mat4 uMvp;
            attribute vec2 aPos;
            attribute vec4 aColor;
            varying vec4 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMvp * vec4(aPos, 0.0, 1.0);
            }
        """

        private const val POLY_FS = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vColor;
            }
        """
    }
}
