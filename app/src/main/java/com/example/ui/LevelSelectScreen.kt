package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameProgress
import com.example.game.LevelGenerator
import com.example.game.PersianFormat
import com.example.ui.theme.CyanGlow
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
fun LevelSelectScreen(
    currentLevel: Int,
    progress: GameProgress,
    onSelectLevel: (Int) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedAct by remember(currentLevel) {
        mutableIntStateOf(LevelGenerator.getActForLevel(currentLevel).actNumber)
    }
    val actInfo = LevelGenerator.ACTS[selectedAct - 1]
    val levelsInAct = remember(selectedAct) {
        (actInfo.startLevel..actInfo.endLevel).toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF0060812), Color(0xF50B1026), Color(0xF8060812))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("level_select_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.title_level_select),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Summary chips
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianGlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = GoldStar,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.label_stars_total, PersianFormat.toFa(progress.totalStars)),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.label_cleared_total, PersianFormat.toFa(progress.totalCleared)),
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanGlow,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Act selector tabs (1..10)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(LevelGenerator.ACTS) { act ->
                    val isSelected = act.actNumber == selectedAct
                    val accent = Color(act.accentHex)
                    Surface(
                        onClick = { selectedAct = act.actNumber },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accent.copy(alpha = 0.22f) else ObsidianMid.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else Color(0x28FFFFFF),
                        ),
                        modifier = Modifier.testTag("act_tab_${act.actNumber}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.label_act_prefix, PersianFormat.toFa(act.actNumber)),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) accent else TextPrimary,
                            )
                            Text(
                                text = "${PersianFormat.toFa(act.startLevel)}–${PersianFormat.toFa(act.endLevel)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Active Act Banner
            val actAccent = Color(actInfo.accentHex)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, actAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.label_act_prefix, PersianFormat.toFa(actInfo.actNumber))}: ${actInfo.titleFa}",
                        style = MaterialTheme.typography.titleLarge,
                        color = actAccent,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = actInfo.subtitleFa,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 10 Levels grid for selected Act
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(levelsInAct) { lvl ->
                    val unlocked = lvl <= progress.unlockedLevel
                    val stars = progress.stars[lvl]
                    val isCurrent = lvl == currentLevel
                    val bestAtt = progress.bestAttempts[lvl]

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = when {
                            isCurrent -> actAccent.copy(alpha = 0.20f)
                            unlocked -> ObsidianCard
                            else -> ObsidianDeep.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = when {
                                isCurrent -> actAccent
                                unlocked -> ObsidianGlassBorder
                                else -> Color(0x1EFFFFFF)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.42f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = unlocked) { onSelectLevel(lvl) }
                            .testTag("level_card_$lvl"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = PersianFormat.toFaTwoDigits(lvl),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (unlocked) TextPrimary else SlateMuted,
                                )
                                if (!unlocked) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = stringResource(R.string.cd_locked_level),
                                        tint = SlateMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else if (bestAtt > 0) {
                                    Text(
                                        text = "${PersianFormat.toFa(bestAtt)}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = actAccent,
                                    )
                                }
                            }

                            if (unlocked) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    for (s in 1..3) {
                                        val filled = s <= stars
                                        Icon(
                                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                            contentDescription = stringResource(
                                                if (filled) R.string.cd_star_filled else R.string.cd_star_empty
                                            ),
                                            tint = if (filled) GoldStar else SlateMuted.copy(alpha = 0.55f),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "قفل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
