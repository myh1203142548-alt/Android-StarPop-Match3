package com.xiaoxiaole.game.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.GameStatus
import com.xiaoxiaole.game.model.LevelObjective
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.TileType
import com.xiaoxiaole.game.ui.components.BoardView
import com.xiaoxiaole.game.ui.components.MiniIceBadge
import com.xiaoxiaole.game.ui.components.MiniTileBadge
import com.xiaoxiaole.game.ui.theme.GamePalette
import com.xiaoxiaole.game.viewmodel.ActiveGameState

@Composable
fun GameScreen(
    game: ActiveGameState,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onTileTap: (Pos) -> Unit,
    onSwipeSwap: (Pos, Pos) -> Unit,
    onHintClick: () -> Unit,
    onHammerClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenPause: () -> Unit,
    onDismissPause: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onGoLevelSelect: () -> Unit,
    onGoHome: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(game.hapticPulseId) {
        if (game.hapticPulseId > 0 && hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GamePalette.BgTop, GamePalette.BgMid, GamePalette.BgBottom)
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onOpenPause,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = "暂停", tint = Color.White)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (game.mode == GameMode.ENDLESS) {
                            "无尽模式 · 第 ${game.endlessWave} 波"
                        } else {
                            "第 ${game.levelConfig.id} 关 · ${game.levelConfig.title}"
                        },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = game.levelConfig.subtitle,
                        color = GamePalette.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "音效开关",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // HUD Row: Moves + Objectives + Score
            HudPanel(game = game)

            Spacer(modifier = Modifier.height(10.dp))

            // Board Area with floating Combo / Toast overlays
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                BoardView(
                    board = game.board,
                    selectedPos = game.selectedPos,
                    hintPair = game.hintPair,
                    activeSwap = game.activeSwap,
                    popPositions = game.popPositions,
                    blastCues = game.blastCues,
                    fallMoves = game.fallMoves,
                    fallGeneration = game.fallGeneration,
                    isHammerMode = game.isHammerMode,
                    isInputLocked = game.isAnimating || game.status != GameStatus.PLAYING || game.showPauseDialog,
                    onTileTap = onTileTap,
                    onSwipeSwap = onSwipeSwap,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 4.dp)
                )

                // Floating Combo Banner
                this@Column.AnimatedVisibility(
                    visible = game.comboBannerText != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.7f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GamePalette.Gold,
                        shadowElevation = 8.dp
                    ) {
                        Text(
                            text = game.comboBannerText.orEmpty(),
                            color = Color(0xFF2B1B00),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                        )
                    }
                }

                // Transient Toast Pill
                this@Column.AnimatedVisibility(
                    visible = game.statusToast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xDD0F172A),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = game.statusToast.orEmpty(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Booster Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GamePalette.CardSurface.copy(alpha = 0.9f))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoosterButton(
                    icon = Icons.Rounded.Lightbulb,
                    label = "提示",
                    badge = "无限",
                    highlighted = false,
                    enabled = !game.isAnimating && game.status == GameStatus.PLAYING,
                    accent = GamePalette.Gold,
                    onClick = onHintClick,
                    modifier = Modifier.weight(1f)
                )
                BoosterButton(
                    icon = Icons.Rounded.Hardware,
                    label = if (game.isHammerMode) "点选敲碎" else "小木锤",
                    badge = "×${game.hammersLeft}",
                    highlighted = game.isHammerMode,
                    enabled = !game.isAnimating && game.status == GameStatus.PLAYING && game.hammersLeft > 0,
                    accent = GamePalette.Coral,
                    onClick = onHammerClick,
                    modifier = Modifier.weight(1f)
                )
                BoosterButton(
                    icon = Icons.Rounded.Shuffle,
                    label = "重排",
                    badge = "×${game.shufflesLeft}",
                    highlighted = false,
                    enabled = !game.isAnimating && game.status == GameStatus.PLAYING && game.shufflesLeft > 0,
                    accent = GamePalette.SkyIce,
                    onClick = onShuffleClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (game.showPauseDialog) {
        PauseDialog(
            mode = game.mode,
            onResume = onDismissPause,
            onRestart = onRestart,
            onLevelSelect = onGoLevelSelect,
            onHome = onGoHome
        )
    }

    if (game.status == GameStatus.WON) {
        WinDialog(
            game = game,
            hasNextLevel = game.mode == GameMode.CAMPAIGN &&
                game.levelConfig.id < LevelRepository.campaignLevels.size,
            onNextLevel = onNextLevel,
            onReplay = onRestart,
            onLevelSelect = onGoLevelSelect
        )
    } else if (game.status == GameStatus.LOST) {
        LoseDialog(
            game = game,
            onRetry = onRestart,
            onBack = if (game.mode == GameMode.CAMPAIGN) onGoLevelSelect else onGoHome
        )
    }
}

@Composable
private fun HudPanel(game: ActiveGameState) {
    val lowMoves = game.movesLeft <= 5
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GamePalette.CardSurface.copy(alpha = 0.9f))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Moves Counter
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (lowMoves) GamePalette.Coral.copy(alpha = 0.24f) else Color(0x22FFFFFF))
                .border(
                    width = 1.dp,
                    color = if (lowMoves) GamePalette.Coral else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "步数",
                color = if (lowMoves) GamePalette.Coral else GamePalette.TextMuted,
                fontSize = 11.sp
            )
            Text(
                text = "${game.movesLeft}",
                color = if (lowMoves) GamePalette.Coral else Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Objectives Chips
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            game.levelConfig.objectives.forEach { obj ->
                when (obj) {
                    is LevelObjective.ScoreTarget -> {
                        val done = game.score >= obj.targetScore
                        ObjectiveChip(
                            done = done,
                            text = if (done) "达标" else "${game.score}/${obj.targetScore}",
                            iconContent = {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = GamePalette.Gold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    is LevelObjective.ClearIce -> {
                        val done = game.iceRemaining <= 0
                        ObjectiveChip(
                            done = done,
                            text = if (done) "清零" else "冰 ${game.iceRemaining}",
                            iconContent = {
                                MiniIceBadge(modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                    is LevelObjective.CollectTiles -> {
                        obj.targets.entries.forEach { (type, target) ->
                            val have = (game.collectedCounts[type] ?: 0).coerceAtMost(target)
                            val done = have >= target
                            ObjectiveChip(
                                done = done,
                                text = "$have/$target",
                                iconContent = {
                                    MiniTileBadge(type = type, modifier = Modifier.size(18.dp))
                                }
                            )
                        }
                    }
                }
            }
        }

        // Score + 3-Star Progress Bar
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(86.dp)
        ) {
            Text(
                text = "得分",
                color = GamePalette.TextMuted,
                fontSize = 11.sp
            )
            Text(
                text = "${game.score}",
                color = GamePalette.Gold,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            val threeStarTarget = game.levelConfig.starScores.third.coerceAtLeast(1)
            val ratio = (game.score.toFloat() / threeStarTarget.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x33FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(listOf(GamePalette.Mint, GamePalette.Gold))
                        )
                )
            }
        }
    }
}

@Composable
private fun ObjectiveChip(
    done: Boolean,
    text: String,
    iconContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (done) GamePalette.Mint.copy(alpha = 0.22f) else Color(0x1EFFFFFF))
            .border(
                width = 1.dp,
                color = if (done) GamePalette.Mint.copy(alpha = 0.7f) else Color(0x28FFFFFF),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        iconContent()
        Spacer(modifier = Modifier.width(4.dp))
        if (done) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "完成",
                tint = GamePalette.Mint,
                modifier = Modifier.size(14.dp)
            )
        } else {
            Text(
                text = text,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BoosterButton(
    icon: ImageVector,
    label: String,
    badge: String,
    highlighted: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    highlighted -> accent.copy(alpha = 0.34f)
                    enabled -> Color(0x22FFFFFF)
                    else -> Color(0x11FFFFFF)
                }
            )
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accent else Color(0x2AFFFFFF),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Column {
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = badge,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PauseDialog(
    mode: GameMode,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onLevelSelect: () -> Unit,
    onHome: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onResume,
        containerColor = GamePalette.CardSurface,
        titleContentColor = Color.White,
        title = { Text("游戏暂停", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "进行中的棋局已自动保存，退出后可随时继续残局",
                    color = GamePalette.Mint,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GamePalette.Mint.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
                Button(
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GamePalette.Gold, contentColor = Color(0xFF281900))
                ) {
                    Text("继续游戏", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("重新开始", color = Color.White)
                }
                if (mode == GameMode.CAMPAIGN) {
                    OutlinedButton(onClick = onLevelSelect, modifier = Modifier.fillMaxWidth()) {
                        Text("保存并选关", color = Color.White)
                    }
                }
                TextButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
                    Text("保存并返回主页", color = GamePalette.TextMuted)
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun WinDialog(
    game: ActiveGameState,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onLevelSelect: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = GamePalette.CardSurface,
        titleContentColor = Color.White,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 1..3) {
                        Icon(
                            imageVector = if (i <= game.starsEarned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (i <= game.starsEarned) GamePalette.Gold else Color(0x55FFFFFF),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "第 ${game.levelConfig.id} 关通关！",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "最终得分：${game.score}",
                    color = GamePalette.Gold,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                if (game.moveBonusEarned > 0) {
                    Text(
                        text = "剩余步数奖励：+${game.moveBonusEarned}",
                        color = GamePalette.Mint,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasNextLevel) {
                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GamePalette.Gold, contentColor = Color(0xFF281900))
                    ) {
                        Text("下一关", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onReplay, modifier = Modifier.weight(1f)) {
                        Text("再玩一次", color = Color.White)
                    }
                    OutlinedButton(onClick = onLevelSelect, modifier = Modifier.weight(1f)) {
                        Text("关卡地图", color = Color.White)
                    }
                }
            }
        }
    )
}

@Composable
private fun LoseDialog(
    game: ActiveGameState,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = GamePalette.CardSurface,
        titleContentColor = Color.White,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (game.mode == GameMode.ENDLESS) "无尽挑战结束" else "步数用完啦",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "本局得分：${game.score}",
                    color = GamePalette.Gold,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                if (game.mode == GameMode.ENDLESS) {
                    Text(
                        text = "挑战到达第 ${game.endlessWave} 波",
                        color = GamePalette.SkyIce,
                        fontSize = 14.sp
                    )
                } else {
                    Text(
                        text = "差一点点就能过关，再来一局试试看！",
                        color = GamePalette.TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("返回", color = Color.White)
                }
                Button(
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = GamePalette.Gold, contentColor = Color(0xFF281900))
                ) {
                    Text("再来一局", fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}
