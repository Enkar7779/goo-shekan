package com.example.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.example.game.GamePhase
import com.example.physics.PhysicsWorld
import kotlin.math.abs

/**
 * Low-latency OpenGL ES GLSurfaceView handling absolute & relative touch drag for the paddle.
 */
@SuppressLint("ViewConstructor")
class GameSurfaceView(
    context: Context,
    private val world: PhysicsWorld,
    private val onHudTick: () -> Unit,
) : GLSurfaceView(context) {

    val renderer: GlesRenderer
    @Volatile
    var relativeDrag: Boolean = false

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchWorldX = 0f
    private var touchDownX = 0f
    private var touchMoved = false

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        renderer = GlesRenderer(world, onHudTick)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val phase = world.phase
        if (phase != GamePhase.PLAYING && phase != GamePhase.READY) {
            return super.onTouchEvent(event)
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                val wx = renderer.screenToWorldX(event.getX(0))
                lastTouchWorldX = wx
                touchDownX = wx
                touchMoved = false
                if (!relativeDrag) {
                    world.setPaddleTargetX(wx)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = event.findPointerIndex(activePointerId)
                if (idx >= 0) {
                    val wx = renderer.screenToWorldX(event.getX(idx))
                    val dx = wx - lastTouchWorldX
                    if (abs(wx - touchDownX) > 16f) touchMoved = true
                    if (relativeDrag) {
                        world.nudgePaddleTargetX(dx * 1.18f)
                    } else {
                        world.setPaddleTargetX(wx)
                    }
                    lastTouchWorldX = wx
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (phase == GamePhase.READY && event.actionMasked == MotionEvent.ACTION_UP) {
                    world.launchIfReady()
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val pIdx = event.actionIndex
                if (event.getPointerId(pIdx) == activePointerId) {
                    val newIdx = if (pIdx == 0) 1 else 0
                    if (newIdx < event.pointerCount) {
                        activePointerId = event.getPointerId(newIdx)
                        lastTouchWorldX = renderer.screenToWorldX(event.getX(newIdx))
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
