package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.game.AudioEngine
import com.example.game.GamePhase
import com.example.game.GameProgress
import com.example.game.Haptics
import com.example.game.HudSnapshot
import com.example.game.LeaderboardEntry
import com.example.game.LevelGenerator
import com.example.game.SaveManager
import com.example.physics.PhysicsWorld
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GameUiState(
    val hud: HudSnapshot = HudSnapshot(),
    val progress: GameProgress = GameProgress(),
    val lastStarsEarned: Int = 0,
    val lastMaxBalls: Int = 1,
    val lastAttemptCount: Int = 1,
    val lastRunScore: Int = 0,
    val latestLeaderboardEntryId: Long? = null,
    val showResetConfirm: Boolean = false,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    val saveManager = SaveManager(application)
    val audioEngine = AudioEngine()
    val haptics = Haptics(application)
    val physicsWorld = PhysicsWorld(audioEngine, haptics)

    private var cachedSnapshot = HudSnapshot()
    private var previousPhaseBeforeOverlay: GamePhase = GamePhase.READY

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        val loaded = saveManager.load()
        audioEngine.enabled = loaded.soundEnabled
        haptics.enabled = loaded.hapticsEnabled

        val startLevel = loaded.lastPlayedLevel.coerceIn(1, loaded.unlockedLevel)
        val cfg = LevelGenerator.generate(startLevel)
        physicsWorld.loadLevel(cfg, resetAttempt = true)

        physicsWorld.onVictory = { levelIdx, stars, attempt, maxBalls, runScore ->
            recordRun(
                levelIdx = levelIdx,
                stars = stars,
                attempt = attempt,
                maxBalls = maxBalls,
                runScore = runScore,
                isVictory = true,
            )
        }

        physicsWorld.onFail = { levelIdx, attempt, maxBalls, runScore ->
            recordRun(
                levelIdx = levelIdx,
                stars = 0,
                attempt = attempt,
                maxBalls = maxBalls,
                runScore = runScore,
                isVictory = false,
            )
        }

        cachedSnapshot = physicsWorld.getSnapshot(cachedSnapshot)
        _uiState.value = GameUiState(
            hud = cachedSnapshot,
            progress = loaded,
        )
    }

    private fun recordRun(
        levelIdx: Int,
        stars: Int,
        attempt: Int,
        maxBalls: Int,
        runScore: Int,
        isVictory: Boolean,
    ) {
        val current = _uiState.value.progress
        val newStars = current.stars.copyOf()
        val newBest = current.bestAttempts.copyOf()
        var nextUnlocked = current.unlockedLevel

        if (isVictory) {
            if (stars > newStars[levelIdx]) newStars[levelIdx] = stars
            if (newBest[levelIdx] == 0 || attempt < newBest[levelIdx]) {
                newBest[levelIdx] = attempt
            }
            if (levelIdx >= current.unlockedLevel && levelIdx < LevelGenerator.TOTAL_LEVELS) {
                nextUnlocked = levelIdx + 1
            }
        }

        var entryId: Long? = null
        val updatedLb = if (runScore > 0) {
            val now = System.currentTimeMillis()
            entryId = now
            val actTitle = LevelGenerator.getActForLevel(levelIdx).titleFa
            val newEntry = LeaderboardEntry(
                id = now,
                score = runScore,
                levelIndex = levelIdx,
                actTitleFa = actTitle,
                maxBalls = maxBalls,
                stars = stars,
                isVictory = isVictory,
                timestampMs = now,
            )
            (current.leaderboard + newEntry)
                .sortedByDescending { it.score }
                .take(SaveManager.MAX_LEADERBOARD_ENTRIES)
        } else {
            current.leaderboard
        }

        val newBestScore = maxOf(current.bestScore, runScore)
        val updated = current.copy(
            unlockedLevel = nextUnlocked,
            lastPlayedLevel = levelIdx,
            stars = newStars,
            bestAttempts = newBest,
            bestScore = newBestScore,
            leaderboard = updatedLb,
        )
        saveManager.save(updated)

        _uiState.update {
            it.copy(
                progress = updated,
                lastStarsEarned = stars,
                lastMaxBalls = maxBalls,
                lastAttemptCount = attempt,
                lastRunScore = runScore,
                latestLeaderboardEntryId = entryId ?: it.latestLeaderboardEntryId,
                hud = physicsWorld.getSnapshot(cachedSnapshot).copy(starsEarned = stars),
            )
        }
    }

    fun syncHudFromRenderThread() {
        val snap = physicsWorld.getSnapshot(cachedSnapshot)
        if (snap != cachedSnapshot) {
            cachedSnapshot = snap
            _uiState.update { it.copy(hud = snap) }
        }
    }

    fun startLevel(levelIndex: Int) {
        val clamped = levelIndex.coerceIn(1, LevelGenerator.TOTAL_LEVELS)
        val updatedProgress = _uiState.value.progress.copy(lastPlayedLevel = clamped)
        saveManager.save(updatedProgress)
        val cfg = LevelGenerator.generate(clamped)
        physicsWorld.loadLevel(cfg, resetAttempt = true)
        cachedSnapshot = physicsWorld.getSnapshot(cachedSnapshot)
        _uiState.update {
            it.copy(
                progress = updatedProgress,
                hud = cachedSnapshot,
                showResetConfirm = false,
            )
        }
    }

    fun nextLevel() {
        val cur = _uiState.value.hud.levelIndex
        val next = (cur + 1).coerceAtMost(LevelGenerator.TOTAL_LEVELS)
        startLevel(next)
    }

    fun retryInstant() {
        physicsWorld.retryInstant()
        cachedSnapshot = physicsWorld.getSnapshot(cachedSnapshot)
        _uiState.update { it.copy(hud = cachedSnapshot) }
    }

    fun activateWide() {
        physicsWorld.activateWide()
        syncHudFromRenderThread()
    }

    fun pauseGame() {
        val p = physicsWorld.phase
        if (p == GamePhase.PLAYING || p == GamePhase.READY) {
            physicsWorld.setPhase(GamePhase.PAUSED)
            syncHudFromRenderThread()
        }
    }

    fun resumeGame() {
        val p = physicsWorld.phase
        if (p == GamePhase.PAUSED || p == GamePhase.LEVEL_SELECT || p == GamePhase.LEADERBOARD) {
            val targetPhase = if (p == GamePhase.LEADERBOARD &&
                (previousPhaseBeforeOverlay == GamePhase.PAUSED ||
                    previousPhaseBeforeOverlay == GamePhase.FAILED ||
                    previousPhaseBeforeOverlay == GamePhase.VICTORY ||
                    previousPhaseBeforeOverlay == GamePhase.GRAND_VICTORY ||
                    previousPhaseBeforeOverlay == GamePhase.LEVEL_SELECT)
            ) {
                previousPhaseBeforeOverlay
            } else {
                determineActivePhase()
            }
            physicsWorld.setPhase(targetPhase)
            syncHudFromRenderThread()
        }
    }

    private fun determineActivePhase(): GamePhase {
        val stationary = physicsWorld.activeBallCount == 1 &&
            physicsWorld.clearedCount == 0 &&
            physicsWorld.score == 0 &&
            physicsWorld.ballVy.let { arr ->
                var still = true
                for (i in 0 until PhysicsWorld.MAX_BALLS) {
                    if (physicsWorld.ballActive[i] && kotlin.math.abs(arr[i]) > 1f) {
                        still = false
                        break
                    }
                }
                still
            }
        return if (stationary) GamePhase.READY else GamePhase.PLAYING
    }

    fun openLevelSelect() {
        physicsWorld.setPhase(GamePhase.LEVEL_SELECT)
        syncHudFromRenderThread()
    }

    fun openLeaderboard() {
        previousPhaseBeforeOverlay = physicsWorld.phase
        physicsWorld.setPhase(GamePhase.LEADERBOARD)
        syncHudFromRenderThread()
    }

    fun toggleSound() {
        val next = !_uiState.value.progress.soundEnabled
        audioEngine.enabled = next
        val updated = _uiState.value.progress.copy(soundEnabled = next)
        saveManager.save(updated)
        _uiState.update { it.copy(progress = updated) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.progress.hapticsEnabled
        haptics.enabled = next
        val updated = _uiState.value.progress.copy(hapticsEnabled = next)
        saveManager.save(updated)
        _uiState.update { it.copy(progress = updated) }
    }

    fun toggleRelativeDrag() {
        val next = !_uiState.value.progress.relativeDrag
        val updated = _uiState.value.progress.copy(relativeDrag = next)
        saveManager.save(updated)
        _uiState.update { it.copy(progress = updated) }
    }

    fun requestResetConfirm(show: Boolean) {
        _uiState.update { it.copy(showResetConfirm = show) }
    }

    fun confirmResetProgress() {
        val fresh = saveManager.reset()
        audioEngine.enabled = fresh.soundEnabled
        haptics.enabled = fresh.hapticsEnabled
        val cfg = LevelGenerator.generate(1)
        physicsWorld.loadLevel(cfg, resetAttempt = true)
        cachedSnapshot = physicsWorld.getSnapshot(cachedSnapshot)
        _uiState.update {
            it.copy(
                progress = fresh,
                hud = cachedSnapshot,
                latestLeaderboardEntryId = null,
                showResetConfirm = false,
            )
        }
    }

    override fun onCleared() {
        audioEngine.release()
        super.onCleared()
    }
}
