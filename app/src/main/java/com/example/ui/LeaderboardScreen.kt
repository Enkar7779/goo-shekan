package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.LeaderboardEntry
import com.example.game.PersianFormat
import com.example.ui.theme.AmberNode
import com.example.ui.theme.CoralNode
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldStar
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianMid
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardScreen(
    bestScore: Int,
    entries: List<LeaderboardEntry>,
    latestEntryId: Long?,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF2060812), Color(0xF60B1026), Color(0xFA060812))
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
                    modifier = Modifier.testTag("leaderboard_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.btn_back),
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.title_leaderboard),
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldStar,
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Best Record Banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.5.dp, GoldStar.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = GoldStar.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, GoldStar.copy(alpha = 0.6f)),
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = GoldStar,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "برترین امتیاز ثبت‌شده",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Text(
                                text = PersianFormat.toFa(bestScore),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = GoldStar,
                            )
                        }
                    }
                    Text(
                        text = "${PersianFormat.toFa(entries.size)} رکورد",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanGlow,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (entries.isEmpty()) {
                // Friendly empty state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, ObsidianGlassBorder),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(56.dp),
                            )
                            Text(
                                text = stringResource(R.string.label_empty_leaderboard),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.desc_empty_leaderboard),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(entries, key = { _, e -> e.id }) { idx, entry ->
                        val rank = idx + 1
                        val isLatest = latestEntryId != null && entry.id == latestEntryId
                        val rankColor = when (rank) {
                            1 -> GoldStar
                            2 -> Color(0xFFD5E1F5)
                            3 -> AmberNode
                            else -> CyanGlow
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isLatest) rankColor.copy(alpha = 0.14f) else ObsidianCard,
                            border = BorderStroke(
                                width = if (rank <= 3 || isLatest) 1.5.dp else 1.dp,
                                color = when {
                                    isLatest -> EmeraldReady.copy(alpha = 0.85f)
                                    rank <= 3 -> rankColor.copy(alpha = 0.55f)
                                    else -> ObsidianGlassBorder
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leaderboard_row_$rank"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Rank badge
                                Surface(
                                    shape = CircleShape,
                                    color = rankColor.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, rankColor.copy(alpha = 0.65f)),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = PersianFormat.toFa(rank),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = rankColor,
                                        )
                                    }
                                }

                                // Level + Act + Status
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "مرحله ${PersianFormat.toFa(entry.levelIndex)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (entry.isVictory) EmeraldReady.copy(alpha = 0.18f) else ObsidianMid,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (entry.isVictory) R.string.label_victory_badge
                                                    else R.string.label_attempt_badge
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (entry.isVictory) EmeraldReady else SlateMuted,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${entry.actTitleFa} • حداکثر ${PersianFormat.toFa(entry.maxBalls)} توپ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                }

                                // Score + Stars
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PersianFormat.toFa(entry.score),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (rank == 1) GoldStar else CoralNode,
                                    )
                                    if (entry.stars > 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                            for (s in 1..entry.stars) {
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = null,
                                                    tint = GoldStar,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
