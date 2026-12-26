package com.xiaoxiaole.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxiaole.game.data.PlayerProgress
import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.model.LevelConfig
import com.xiaoxiaole.game.model.LevelObjective
import com.xiaoxiaole.game.ui.theme.GamePalette

@Composable
fun LevelSelectScreen(
    progress: PlayerProgress,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit
) {
    val levels = LevelRepository.campaignLevels

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GamePalette.BgTop, GamePalette.BgMid, GamePalette.BgBottom)
                )
            )
            .safeDrawingPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "关卡地图",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "共 ${levels.size} 关 · 逐步解锁",
                        color = GamePalette.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = GamePalette.CardSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = GamePalette.Gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${progress.totalStars} / ${levels.size * 3}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(levels, key = { it.id }) { level ->
                val unlocked = level.id <= progress.highestUnlockedLevel
                val stars = progress.levelStars[level.id] ?: 0
                val bestScore = progress.levelBestScores[level.id] ?: 0
                LevelCard(
                    level = level,
                    unlocked = unlocked,
                    stars = stars,
                    bestScore = bestScore,
                    isCurrentTarget = level.id == progress.highestUnlockedLevel,
                    onClick = { if (unlocked) onSelectLevel(level.id) }
                )
            }
        }
    }
}

@Composable
private fun LevelCard(
    level: LevelConfig,
    unlocked: Boolean,
    stars: Int,
    bestScore: Int,
    isCurrentTarget: Boolean,
    onClick: () -> Unit
) {
    val badgeText = when {
        level.objectives.any { it is LevelObjective.ClearIce } -> "破冰"
        level.objectives.any { it is LevelObjective.CollectTiles } -> "收集"
        else -> "得分"
    }
    val badgeColor = when (badgeText) {
        "破冰" -> GamePalette.SkyIce
        "收集" -> GamePalette.Mint
        else -> GamePalette.Gold
    }

    val borderColor = when {
        isCurrentTarget -> GamePalette.Gold
        unlocked -> Color(0x44FFFFFF)
        else -> Color(0x22FFFFFF)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (unlocked) GamePalette.CardSurfaceLight.copy(alpha = 0.92f)
                else GamePalette.CardSurface.copy(alpha = 0.65f)
            )
            .border(
                width = if (isCurrentTarget) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = unlocked, onClick = onClick)
            .alpha(if (unlocked) 1f else 0.55f)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第${level.id}关",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = level.title,
            color = GamePalette.TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (unlocked) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 1..3) {
                    Icon(
                        imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (i <= stars) GamePalette.Gold else Color(0x66FFFFFF),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (bestScore > 0) "最高 $bestScore" else "${level.maxMoves} 步",
                color = Color(0x99FFFFFF),
                fontSize = 10.sp
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "未解锁",
                tint = Color(0x99FFFFFF),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "通关解锁",
                color = Color(0x77FFFFFF),
                fontSize = 10.sp
            )
        }
    }
}
