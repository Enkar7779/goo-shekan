package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.render.GameSurfaceView
import com.example.ui.GameHudOverlays
import com.example.ui.GameViewModel
import com.example.ui.theme.GoyShakanTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    private var gameSurfaceView: GameSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        setContent {
            GoyShakanTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                val surfaceView = remember {
                    GameSurfaceView(
                        context = this@MainActivity,
                        world = viewModel.physicsWorld,
                        onHudTick = { viewModel.syncHudFromRenderThread() },
                    ).also { gameSurfaceView = it }
                }

                LaunchedEffect(state.progress.relativeDrag) {
                    surfaceView.relativeDrag = state.progress.relativeDrag
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { surfaceView },
                        modifier = Modifier.fillMaxSize(),
                    )

                    GameHudOverlays(
                        state = state,
                        onPause = { viewModel.pauseGame() },
                        onResume = { viewModel.resumeGame() },
                        onRetry = { viewModel.retryInstant() },
                        onWide = { viewModel.activateWide() },
                        onOpenLevels = { viewModel.openLevelSelect() },
                        onOpenLeaderboard = { viewModel.openLeaderboard() },
                        onSelectLevel = { lvl -> viewModel.startLevel(lvl) },
                        onNextLevel = { viewModel.nextLevel() },
                        onToggleSound = { viewModel.toggleSound() },
                        onToggleHaptics = { viewModel.toggleHaptics() },
                        onToggleRelativeDrag = { viewModel.toggleRelativeDrag() },
                        onRequestReset = { show -> viewModel.requestResetConfirm(show) },
                        onConfirmReset = { viewModel.confirmResetProgress() },
                    )
                }
            }
        }
    }

    private fun applyImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    override fun onResume() {
        super.onResume()
        gameSurfaceView?.onResume()
    }

    override fun onPause() {
        gameSurfaceView?.onPause()
        viewModel.pauseGame()
        super.onPause()
    }
}
