package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GamePhase
import com.example.game.PersianFormat
import com.example.ui.theme.AmberNode
import com.example.ui.theme.CoralNode
import com.example.ui.theme.CrimsonArmored
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldStar
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianMid
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GameHudOverlays(
    state: GameUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onWide: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onNextLevel: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleRelativeDrag: () -> Unit,
    onRequestReset: (Boolean) -> Unit,
    onConfirmReset: () -> Unit,
) {
    val hud = state.hud
    val progressFrac = if (hud.totalTargets > 0) {
        (hud.clearedTargets.toFloat() / hud.totalTargets.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val nextBallFrac = if (hud.nextBallThreshold > 0) {
        (hud.nextBallCurrent.toFloat() / hud.nextBallThreshold.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(modifier = Modifier.fillMaxSize()) {
        // Active Top & Bottom HUD during gameplay
        if (hud.phase != GamePhase.LEVEL_SELECT && hud.phase != GamePhase.LEADERBOARD) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, ObsidianGlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Level + Act Name
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = stringResource(
                                        R.string.hud_level_format,
                                        PersianFormat.toFaTwoDigits(hud.levelIndex),
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = hud.actTitleFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow,
                                )
                            }

                            // Score
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = PersianFormat.toFa(hud.score),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = GoldStar,
                                )
                                Text(
                                    text = stringResource(R.string.hud_score_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }

                            // Cleared X / Y
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${PersianFormat.toFa(hud.clearedTargets)} / ${PersianFormat.toFa(hud.totalTargets)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = CoralNode,
                                )
                                Text(
                                    text = "شکسته",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }

                            // Active Balls + Leaderboard Icon
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PersianFormat.toFa(hud.activeBalls),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = CyanGlow,
                                    )
                                    Text(
                                        text = "توپ‌ها",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                }
                                IconButton(
                                    onClick = onOpenLeaderboard,
                                    modifier = Modifier.testTag("hud_leaderboard_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = stringResource(R.string.cd_leaderboard),
                                        tint = GoldStar,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        // Next-Ball Score Threshold Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.hud_next_ball_format,
                                    PersianFormat.toFa(hud.nextBallCurrent),
                                    PersianFormat.toFa(hud.nextBallThreshold),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.ballJustUnlocked) GoldStar else CyanGlow,
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x28FFFFFF)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(nextBallFrac)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                if (hud.ballJustUnlocked) listOf(GoldStar, EmeraldReady)
                                                else listOf(CyanGlow, EmeraldReady)
                                            )
                                        ),
                                )
                            }
                        }
                    }
                }

                // New ball unlocked toast badge
                AnimatedVisibility(
                    visible = hud.ballJustUnlocked && hud.phase == GamePhase.PLAYING,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GoldStar.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.8f)),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.hud_ball_unlocked),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldStar,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }
                }

                // Boss core weak-point bar (Act 10)
                if (hud.isBossLevel && hud.bossHpTotal > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val bossFrac = (hud.bossHpRemaining.toFloat() / hud.bossHpTotal.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .widthIn(max = 360.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.label_boss_core),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldStar,
                                )
                                Text(
                                    text = PersianFormat.toFaPercent(bossFrac),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldStar,
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x33FFFFFF)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bossFrac)
                                        .fillMaxHeight()
                                        .background(Brush.horizontalGradient(listOf(AmberNode, GoldStar))),
                                )
                            }
                        }
                    }
                }

                // Floating combo pill
                AnimatedVisibility(
                    visible = hud.comboCount >= 5 && hud.phase == GamePhase.PLAYING && !hud.ballJustUnlocked,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AmberNode.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, AmberNode.copy(alpha = 0.7f)),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.label_combo, PersianFormat.toFa(hud.comboCount)),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldStar,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Gentle READY launch cue
            if (hud.phase == GamePhase.READY) {
                val pulseTrans = rememberInfiniteTransition(label = "readyPulse")
                val pulseAlpha by pulseTrans.animateFloat(
                    initialValue = 0.45f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                    label = "pulseAlpha",
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 112.dp)
                        .alpha(pulseAlpha),
                ) {
                    Text(
                        text = stringResource(R.string.btn_start_tap),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }

            // Bottom Control HUD
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianGlassBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Attempt counter
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = PersianFormat.toFaTwoDigits(hud.attempt),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                        )
                        Text(
                            text = "تلاش",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }

                    // Progress bar + WIDE gauge button
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = PersianFormat.toFaPercent(progressFrac),
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralNode,
                            )
                            Text(
                                text = if (hud.wideActive) stringResource(R.string.btn_wide_active)
                                else if (hud.wideEnergy >= 0.99f) "آماده" else PersianFormat.toFaPercent(hud.wideEnergy),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.wideActive) EmeraldReady else if (hud.wideEnergy >= 0.99f) CyanGlow else SlateMuted,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x28FFFFFF)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFrac)
                                    .fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(CoralNode, AmberNode))),
                            )
                        }
                        val wideReady = hud.wideEnergy >= 0.99f && !hud.wideActive
                        Surface(
                            onClick = onWide,
                            enabled = wideReady,
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                hud.wideActive -> EmeraldReady.copy(alpha = 0.28f)
                                wideReady -> CyanGlow.copy(alpha = 0.22f)
                                else -> ObsidianMid
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    hud.wideActive -> EmeraldReady
                                    wideReady -> CyanGlow
                                    else -> Color(0x24FFFFFF)
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wide_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hud.wideEnergy)
                                        .fillMaxHeight()
                                        .background(
                                            if (hud.wideActive) EmeraldReady.copy(alpha = 0.26f)
                                            else CyanGlow.copy(alpha = 0.16f)
                                        ),
                                )
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = stringResource(R.string.cd_wide),
                                        tint = if (hud.wideActive) EmeraldReady else if (wideReady) CyanGlow else SlateMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.btn_wide),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (hud.wideActive) EmeraldReady else if (wideReady) TextPrimary else SlateMuted,
                                    )
                                }
                            }
                        }
                    }

                    // Instant Retry Button (48dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = ObsidianMid,
                        border = BorderStroke(1.dp, ObsidianGlassBorder),
                    ) {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_icon_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_retry),
                                tint = AmberNode,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    // Pause Button (48dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = ObsidianMid,
                        border = BorderStroke(1.dp, ObsidianGlassBorder),
                    ) {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier.testTag("pause_icon_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = stringResource(R.string.cd_pause),
                                tint = CyanGlow,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // Quick Fail Overlay (only when the VERY LAST ball drops)
        AnimatedVisibility(
            visible = hud.phase == GamePhase.FAILED,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(120)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99060812)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.5.dp, CrimsonArmored.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.title_failed),
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrimsonArmored,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.label_run_score, PersianFormat.toFa(state.lastRunScore)),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldStar,
                        )
                        Text(
                            text = "${stringResource(R.string.hud_cleared_format, PersianFormat.toFa(hud.clearedTargets), PersianFormat.toFa(hud.totalTargets))} • ${stringResource(R.string.label_best_score, PersianFormat.toFa(state.progress.bestScore))}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralNode, contentColor = ObsidianDeep),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("fail_retry_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = stringResource(R.string.btn_retry), style = MaterialTheme.typography.labelLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenLevels,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianGlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("fail_levels_button"),
                            ) {
                                Icon(Icons.Filled.GridView, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(text = "مراحل", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = onOpenLeaderboard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("fail_leaderboard_button"),
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldStar, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(text = "رکوردها", color = GoldStar)
                            }
                        }
                    }
                }
            }
        }

        // Pause Modal
        if (hud.phase == GamePhase.PAUSED) {
            BackHandler(onBack = onResume)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB3060812)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.5.dp, ObsidianGlassBorder),
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.title_paused),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${stringResource(R.string.hud_level_format, PersianFormat.toFa(hud.levelIndex))} — ${hud.actTitleFa}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyanGlow,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = ObsidianDeep),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pause_resume_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AmberNode.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pause_retry_button"),
                            ) {
                                Text(stringResource(R.string.btn_retry), color = AmberNode)
                            }
                            OutlinedButton(
                                onClick = onOpenLevels,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianGlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pause_levels_button"),
                            ) {
                                Text("مراحل", color = TextPrimary)
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenLeaderboard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pause_leaderboard_button"),
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldStar, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.btn_leaderboard), color = GoldStar)
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        SettingToggleRow(
                            icon = if (state.progress.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            label = stringResource(R.string.label_sound),
                            checked = state.progress.soundEnabled,
                            onToggle = onToggleSound,
                        )
                        SettingToggleRow(
                            icon = Icons.Filled.Vibration,
                            label = stringResource(R.string.label_haptics),
                            checked = state.progress.hapticsEnabled,
                            onToggle = onToggleHaptics,
                        )
                        SettingToggleRow(
                            icon = Icons.Outlined.TouchApp,
                            label = stringResource(R.string.label_relative_drag),
                            checked = state.progress.relativeDrag,
                            onToggle = onToggleRelativeDrag,
                        )

                        TextButton(
                            onClick = { onRequestReset(true) },
                            modifier = Modifier.testTag("reset_progress_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.label_reset_progress),
                                color = CrimsonArmored.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }

        // Victory & Grand Victory Modal
        if (hud.phase == GamePhase.VICTORY || hud.phase == GamePhase.GRAND_VICTORY) {
            val isGrand = hud.phase == GamePhase.GRAND_VICTORY
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8060812)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(2.dp, GoldStar.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(if (isGrand) R.string.title_grand_victory else R.string.title_victory),
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                            color = GoldStar,
                            textAlign = TextAlign.Center,
                        )
                        if (isGrand) {
                            Text(
                                text = stringResource(R.string.subtitle_grand_victory),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyanGlow,
                                textAlign = TextAlign.Center,
                            )
                        }

                        // 1..3 Stars row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (s in 1..3) {
                                val filled = s <= state.lastStarsEarned
                                Icon(
                                    imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = stringResource(
                                        if (filled) R.string.cd_star_filled else R.string.cd_star_empty
                                    ),
                                    tint = if (filled) GoldStar else SlateMuted.copy(alpha = 0.5f),
                                    modifier = Modifier.size(if (s == 2) 48.dp else 38.dp),
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianCard,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.label_run_score, PersianFormat.toFa(state.lastRunScore)),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = GoldStar,
                                )
                                Text(
                                    text = stringResource(R.string.label_best_score, PersianFormat.toFa(state.progress.bestScore)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldReady,
                                )
                                Text(
                                    text = stringResource(R.string.label_max_balls, PersianFormat.toFa(state.lastMaxBalls)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyanGlow,
                                )
                            }
                        }

                        if (!isGrand) {
                            Button(
                                onClick = onNextLevel,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = ObsidianDeep),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("victory_next_button"),
                            ) {
                                Text(stringResource(R.string.btn_next_level), style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AmberNode.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("victory_replay_button"),
                            ) {
                                Text("تکرار", color = AmberNode)
                            }
                            OutlinedButton(
                                onClick = onOpenLeaderboard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("victory_leaderboard_button"),
                            ) {
                                Text("رکوردها", color = GoldStar)
                            }
                        }
                    }
                }
            }
        }

        // Level Select Full Overlay
        if (hud.phase == GamePhase.LEVEL_SELECT) {
            LevelSelectScreen(
                currentLevel = hud.levelIndex,
                progress = state.progress,
                onSelectLevel = onSelectLevel,
                onBack = onResume,
            )
        }

        // Leaderboard Full Overlay
        if (hud.phase == GamePhase.LEADERBOARD) {
            LeaderboardScreen(
                bestScore = state.progress.bestScore,
                entries = state.progress.leaderboard,
                latestEntryId = state.latestLeaderboardEntryId,
                onBack = onResume,
            )
        }

        // Reset Confirmation Dialog
        if (state.showResetConfirm) {
            AlertDialog(
                onDismissRequest = { onRequestReset(false) },
                containerColor = ObsidianSurface,
                title = { Text(stringResource(R.string.label_reset_progress), color = TextPrimary) },
                text = { Text(stringResource(R.string.desc_reset_progress), color = TextSecondary) },
                confirmButton = {
                    Button(
                        onClick = onConfirmReset,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonArmored, contentColor = TextPrimary),
                    ) {
                        Text(stringResource(R.string.label_confirm_reset))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onRequestReset(false) }) {
                        Text(stringResource(R.string.label_cancel), color = CyanGlow)
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) CyanGlow else SlateMuted,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianDeep,
                checkedTrackColor = CyanGlow,
                uncheckedThumbColor = SlateMuted,
                uncheckedTrackColor = ObsidianMid,
            ),
        )
    }
}
