package com.xiaoxiaole.game.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoxiaole.game.data.BackupDecodeResult
import com.xiaoxiaole.game.data.PlayerProgress
import com.xiaoxiaole.game.data.SavedGameSession
import com.xiaoxiaole.game.data.SavedSessionsState
import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import com.xiaoxiaole.game.ui.components.drawCandyTile
import com.xiaoxiaole.game.ui.theme.GamePalette

@Composable
fun HomeScreen(
    progress: PlayerProgress,
    savedSessions: SavedSessionsState,
    backupCode: String,
    backupFeedback: Pair<Boolean, String>?,
    onContinueCampaign: () -> Unit,
    onOpenLevelSelect: () -> Unit,
    onStartEndless: () -> Unit,
    onResumeSession: (GameMode) -> Unit,
    onDiscardSession: (GameMode) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onImportRawText: (String) -> BackupDecodeResult,
    onClearBackupFeedback: () -> Unit,
    onNotifyBackupMessage: (Boolean, String) -> Unit
) {
    var showRules by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var pendingDiscardMode by remember { mutableStateOf<GameMode?>(null) }
    var pendingOverwriteMode by remember { mutableStateOf<GameMode?>(null) }
    val latestSession = savedSessions.latest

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
        // Subtle ambient starry dots
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dots = listOf(
                Offset(0.14f, 0.12f) to 3f,
                Offset(0.84f, 0.10f) to 4f,
                Offset(0.24f, 0.28f) to 2.5f,
                Offset(0.90f, 0.34f) to 3f,
                Offset(0.12f, 0.72f) to 3.5f,
                Offset(0.85f, 0.80f) to 4f
            )
            dots.forEach { (norm, rad) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = rad.dp.toPx(),
                    center = Offset(size.width * norm.x, size.height * norm.y)
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minScreenHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minScreenHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Top badge
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x26FFFFFF),
                modifier = Modifier.border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
            ) {
                Text(
                    text = "离线单机 · 纯净畅玩 · 无广告",
                    color = GamePalette.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Hero emblem + title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroCandyPreview(TileType.RED_HEART, SpecialType.NONE, 46.dp)
                    HeroCandyPreview(TileType.GOLD_STAR, SpecialType.NONE, 62.dp)
                    HeroCandyPreview(TileType.BLUE_DIAMOND, SpecialType.NONE, 46.dp)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "星糖消消乐",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "指尖连消 · 奇幻糖果冒险",
                    color = GamePalette.Gold.copy(alpha = 0.92f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(22.dp))

                // Player stats strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GamePalette.CardSurface.copy(alpha = 0.86f))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatColumn(
                        label = "累计星数",
                        value = "${progress.totalStars} / ${LevelRepository.campaignLevels.size * 3}",
                        accent = GamePalette.Gold
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color(0x33FFFFFF))
                    )
                    StatColumn(
                        label = "无尽最高分",
                        value = "${progress.endlessBestScore}",
                        accent = GamePalette.Mint
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(Color(0x33FFFFFF))
                    )
                    StatColumn(
                        label = "已解锁关卡",
                        value = "第 ${progress.highestUnlockedLevel} 关",
                        accent = GamePalette.SkyIce
                    )
                }
            }

            // Action Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (latestSession != null) {
                    ResumeSessionCard(
                        session = latestSession,
                        onResume = { onResumeSession(latestSession.mode) },
                        onDiscard = { pendingDiscardMode = latestSession.mode }
                    )
                }

                Button(
                    onClick = {
                        if (savedSessions.campaign != null) {
                            pendingOverwriteMode = GameMode.CAMPAIGN
                        } else {
                            onContinueCampaign()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GamePalette.Gold,
                        contentColor = Color(0xFF281900)
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "开始闯关（第 ${progress.highestUnlockedLevel} 关）",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenLevelSelect,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = GamePalette.CardSurfaceLight.copy(alpha = 0.78f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("关卡地图", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (savedSessions.endless != null) {
                                pendingOverwriteMode = GameMode.ENDLESS
                            } else {
                                onStartEndless()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = GamePalette.CardSurfaceLight.copy(alpha = 0.78f),
                            contentColor = GamePalette.Mint
                        )
                    ) {
                        Icon(Icons.Rounded.AllInclusive, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("无尽模式", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onClearBackupFeedback()
                        showBackupDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GamePalette.CardSurface.copy(alpha = 0.72f),
                        contentColor = GamePalette.SkyIce
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("本地存档（导出 / 导入）", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Bottom quick settings + How to Play
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickSettingChip(
                    icon = if (progress.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (progress.soundEnabled) "音效开" else "音效关",
                    active = progress.soundEnabled,
                    onClick = onToggleSound
                )
                QuickSettingChip(
                    icon = Icons.Rounded.Vibration,
                    label = if (progress.hapticsEnabled) "震动开" else "震动关",
                    active = progress.hapticsEnabled,
                    onClick = onToggleHaptics
                )
                QuickSettingChip(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    label = "玩法说明",
                    active = true,
                    onClick = { showRules = true }
                )
            }
        }
        }
    }

    if (showRules) {
        HowToPlayDialog(onDismiss = { showRules = false })
    }

    pendingDiscardMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { pendingDiscardMode = null },
            containerColor = GamePalette.CardSurface,
            titleContentColor = Color.White,
            title = { Text("放弃当前残局？", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    text = if (mode == GameMode.ENDLESS) {
                        "将清除保存的无尽模式残局进度，已记录的最高分不受影响。"
                    } else {
                        "将清除保存的闯关残局进度，已通关星数和解锁关卡不受影响。"
                    },
                    color = GamePalette.TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDiscardMode = null
                        onDiscardSession(mode)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GamePalette.Coral,
                        contentColor = Color.White
                    )
                ) {
                    Text("确认放弃", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDiscardMode = null }) {
                    Text("保留", color = GamePalette.TextMuted)
                }
            }
        )
    }

    pendingOverwriteMode?.let { mode ->
        val existing = if (mode == GameMode.CAMPAIGN) savedSessions.campaign else savedSessions.endless
        if (existing != null) {
            val isCampaign = mode == GameMode.CAMPAIGN
            AlertDialog(
                onDismissRequest = { pendingOverwriteMode = null },
                containerColor = GamePalette.CardSurface,
                titleContentColor = Color.White,
                title = {
                    Text(
                        text = if (isCampaign) "发现闯关残局" else "发现无尽模式残局",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                text = {
                    Text(
                        text = if (isCampaign) {
                            "第 ${existing.levelId} 关有未完成进度（剩 ${existing.movesLeft} 步 · ${existing.score} 分）。是否继续残局？"
                        } else {
                            "无尽模式第 ${existing.endlessWave} 波有未完成进度（剩 ${existing.movesLeft} 步 · ${existing.score} 分）。是否继续残局？"
                        },
                        color = GamePalette.TextMuted,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                pendingOverwriteMode = null
                                onResumeSession(mode)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GamePalette.Mint,
                                contentColor = Color(0xFF04261B)
                            )
                        ) {
                            Text(
                                text = if (isCampaign) "继续第 ${existing.levelId} 关残局" else "继续无尽第 ${existing.endlessWave} 波残局",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingOverwriteMode = null
                                    if (isCampaign) onContinueCampaign() else onStartEndless()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isCampaign) "开启新局" else "重新开始",
                                    color = Color.White
                                )
                            }
                            TextButton(
                                onClick = { pendingOverwriteMode = null },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("取消", color = GamePalette.TextMuted)
                            }
                        }
                    }
                }
            )
        } else {
            pendingOverwriteMode = null
        }
    }

    if (showBackupDialog) {
        SaveBackupDialog(
            progress = progress,
            backupCode = backupCode,
            backupFeedback = backupFeedback,
            onExportFile = onExportFile,
            onImportFile = onImportFile,
            onImportRawText = onImportRawText,
            onNotifyBackupMessage = onNotifyBackupMessage,
            onDismiss = {
                onClearBackupFeedback()
                showBackupDialog = false
            }
        )
    }
}

@Composable
private fun ResumeSessionCard(
    session: SavedGameSession,
    onResume: () -> Unit,
    onDiscard: () -> Unit
) {
    val title = if (session.mode == GameMode.ENDLESS) {
        "继续残局 · 无尽模式 第 ${session.endlessWave} 波"
    } else {
        val levelTitle = LevelRepository.getLevel(session.levelId).title
        "继续残局 · 第 ${session.levelId} 关（$levelTitle）"
    }
    val subtitle = buildString {
        append("剩 ${session.movesLeft} 步 · ${session.score} 分")
        if (session.iceRemaining > 0) {
            append(" · 剩冰 ${session.iceRemaining}")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GamePalette.Mint.copy(alpha = 0.16f))
            .border(1.5.dp, GamePalette.Mint.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
            .clickable(onClick = onResume)
            .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(GamePalette.Mint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = Color(0xFF04261B),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = GamePalette.Mint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
        IconButton(
            onClick = onDiscard,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "放弃残局",
                tint = GamePalette.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HeroCandyPreview(
    type: TileType,
    special: SpecialType,
    sizeDp: androidx.compose.ui.unit.Dp
) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        drawCandyTile(
            tile = Tile(0L, type, special),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.minDimension * 0.43f,
            rainbowPhase = 0f,
            alpha = 1f
        )
    }
}

@Composable
private fun StatColumn(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = GamePalette.TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun QuickSettingChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color(0x28FFFFFF) else Color(0x14FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else GamePalette.TextMuted.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (active) Color.White else GamePalette.TextMuted.copy(alpha = 0.6f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun HowToPlayDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GamePalette.CardSurface,
        titleContentColor = Color.White,
        textContentColor = GamePalette.TextMuted,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = GamePalette.Gold)
                Spacer(modifier = Modifier.width(8.dp))
                Text("星糖消消乐 · 玩法说明", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RuleRow("基础消除", "滑动或点选交换相邻两颗糖果，连成 3 颗同色即可消除。")
                RuleRow("四连条纹糖", "4 颗同色直线消除可合成条纹糖，引爆可清除整行或整列。")
                RuleRow("L / T 爆炸糖", "L 型或 T 型 5 颗消除可合成包裹爆炸糖，引爆震碎周围 3×3 区域。")
                RuleRow("五连彩虹星", "5 颗同色直线消除生成彩虹星，与任意糖果交换即可消除全屏同色！")
                RuleRow("特效组合", "任意两颗特效糖果互换可触发超级连锁：双条纹十字、条纹+爆炸三行三列、双彩虹全屏清空！")
                RuleRow("冰层障碍", "消除冰格上的糖果可破除一层冰；双层厚冰需破除两次。")
                RuleRow("免费道具", "每局附赠 2 次小木锤（敲碎单格，不耗步数）与 2 次棋盘重排。")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了", color = GamePalette.Gold, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SaveBackupDialog(
    progress: PlayerProgress,
    backupCode: String,
    backupFeedback: Pair<Boolean, String>?,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onImportRawText: (String) -> BackupDecodeResult,
    onNotifyBackupMessage: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pasteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GamePalette.CardSurface,
        titleContentColor = Color.White,
        textContentColor = GamePalette.TextMuted,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Save, contentDescription = null, tint = GamePalette.SkyIce)
                Spacer(modifier = Modifier.width(8.dp))
                Text("本地存档备份与恢复", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "当前进度：第 ${progress.highestUnlockedLevel} 关 · 累计 ★${progress.totalStars} · 无尽最高 ${progress.endlessBestScore}",
                    color = GamePalette.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                // Method 1: Local JSON File (SAF)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x1EFFFFFF))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "方式一：导出/导入本地 .json 存档文件（防卸载丢失）",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportFile,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GamePalette.SkyIce,
                                contentColor = Color(0xFF071E30)
                            )
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导出文件", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onImportFile,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导入文件", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Method 2: Offline Save Code
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x1EFFFFFF))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "方式二：离线存档码（可复制到备忘录）",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33000000))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = backupCode,
                            color = GamePalette.Mint,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("星糖消消乐存档码", backupCode))
                            onNotifyBackupMessage(true, "已复制离线存档码，请粘贴到备忘录保存")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = GamePalette.Mint, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复制当前存档码", color = GamePalette.Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = pasteInput,
                        onValueChange = { pasteInput = it },
                        placeholder = {
                            Text("粘贴存档码或 JSON 内容", fontSize = 12.sp, color = GamePalette.TextMuted.copy(alpha = 0.6f))
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GamePalette.Gold,
                            unfocusedBorderColor = Color(0x44FFFFFF)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            when (val res = onImportRawText(pasteInput)) {
                                is BackupDecodeResult.Success -> {
                                    pasteInput = ""
                                    onNotifyBackupMessage(
                                        true,
                                        "恢复成功！已解锁至第 ${res.progress.highestUnlockedLevel} 关（★${res.progress.totalStars}）"
                                    )
                                }
                                is BackupDecodeResult.Failure -> {
                                    onNotifyBackupMessage(false, res.reason)
                                }
                            }
                        },
                        enabled = pasteInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GamePalette.Gold,
                            contentColor = Color(0xFF281900)
                        )
                    ) {
                        Text("恢复存档", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (backupFeedback != null) {
                    val (isOk, msg) = backupFeedback
                    Text(
                        text = msg,
                        color = if (isOk) GamePalette.Mint else GamePalette.Coral,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background((if (isOk) GamePalette.Mint else GamePalette.Coral).copy(alpha = 0.16f))
                            .padding(8.dp)
                    )
                }

                Text(
                    text = "提示：导入存档会覆盖当前本地进度，全过程无需联网。",
                    color = GamePalette.TextMuted.copy(alpha = 0.78f),
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = GamePalette.Gold, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun RuleRow(title: String, desc: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x1EFFFFFF))
            .padding(10.dp)
    ) {
        Text(text = title, color = GamePalette.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = desc, color = GamePalette.TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
