package com.xiaoxiaole.game

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoxiaole.game.audio.SoundEngine
import com.xiaoxiaole.game.data.BackupDecodeResult
import com.xiaoxiaole.game.data.ProgressRepository
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.GameStatus
import com.xiaoxiaole.game.ui.screens.GameScreen
import com.xiaoxiaole.game.ui.screens.HomeScreen
import com.xiaoxiaole.game.ui.screens.LevelSelectScreen
import com.xiaoxiaole.game.ui.theme.XiaoXiaoLeTheme
import com.xiaoxiaole.game.viewmodel.GameViewModel
import com.xiaoxiaole.game.viewmodel.Screen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val repository = ProgressRepository(applicationContext)
        val soundEngine = SoundEngine()
        val factory = GameViewModel.Factory(repository, soundEngine)

        setContent {
            XiaoXiaoLeTheme {
                val vm: GameViewModel = viewModel(factory = factory)
                val state by vm.uiState.collectAsStateWithLifecycle()
                var backupFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

                val exportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    runCatching {
                        val jsonBytes = vm.exportBackupJson().toByteArray(Charsets.UTF_8)
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(jsonBytes)
                            out.flush()
                        } ?: error("无法打开写入流")
                    }.onSuccess {
                        backupFeedback = true to "存档文件已导出，卸载重装后可通过“导入文件”恢复"
                    }.onFailure { err ->
                        backupFeedback = false to "导出失败：${err.localizedMessage ?: "未知错误"}"
                    }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    runCatching {
                        val bytes = contentResolver.openInputStream(uri)?.use { input ->
                            val maxBytes = 256 * 1024
                            val out = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(4096)
                            var total = 0
                            while (true) {
                                val read = input.read(chunk)
                                if (read < 0) break
                                total += read
                                if (total > maxBytes) error("文件过大，不是有效的星糖存档")
                                out.write(chunk, 0, read)
                            }
                            out.toByteArray()
                        } ?: error("无法读取该文件")
                        bytes.toString(Charsets.UTF_8)
                    }.onSuccess { rawText ->
                        backupFeedback = when (val res = vm.importBackupContent(rawText)) {
                            is BackupDecodeResult.Success ->
                                true to "文件恢复成功！已解锁至第 ${res.progress.highestUnlockedLevel} 关（★${res.progress.totalStars}）"
                            is BackupDecodeResult.Failure ->
                                false to res.reason
                        }
                    }.onFailure { err ->
                        backupFeedback = false to "导入失败：${err.localizedMessage ?: "读取出错"}"
                    }
                }

                BackHandler(enabled = state.screen != Screen.HOME) {
                    when (state.screen) {
                        Screen.LEVEL_SELECT -> vm.navigateToHome()
                        Screen.GAME -> {
                            val g = state.game
                            if (g != null && g.status == GameStatus.PLAYING) {
                                vm.setPauseDialogVisible(!g.showPauseDialog)
                            } else if (g?.mode == GameMode.CAMPAIGN) {
                                vm.navigateToLevelSelect()
                            } else {
                                vm.navigateToHome()
                            }
                        }
                        Screen.HOME -> Unit
                    }
                }

                when (state.screen) {
                    Screen.HOME -> HomeScreen(
                        progress = state.progress,
                        savedSessions = state.savedSessions,
                        backupCode = vm.exportBackupCode(),
                        backupFeedback = backupFeedback,
                        onContinueCampaign = { vm.startNextUnlockedCampaignLevel(clearExisting = true) },
                        onOpenLevelSelect = vm::navigateToLevelSelect,
                        onStartEndless = { vm.startEndlessMode(clearExisting = true) },
                        onResumeSession = vm::resumeSavedSession,
                        onDiscardSession = vm::discardSavedSession,
                        onToggleSound = vm::toggleSound,
                        onToggleHaptics = vm::toggleHaptics,
                        onExportFile = { exportLauncher.launch("星糖消消乐_存档.json") },
                        onImportFile = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        onImportRawText = vm::importBackupContent,
                        onClearBackupFeedback = { backupFeedback = null },
                        onNotifyBackupMessage = { ok, msg -> backupFeedback = ok to msg }
                    )
                    Screen.LEVEL_SELECT -> LevelSelectScreen(
                        progress = state.progress,
                        savedCampaignSession = state.savedSessions.campaign,
                        onBack = vm::navigateToHome,
                        onSelectLevel = { levelId, clearExisting ->
                            vm.startCampaignLevel(levelId, clearExisting = clearExisting)
                        },
                        onResumeCampaignSession = {
                            vm.resumeSavedSession(GameMode.CAMPAIGN)
                        }
                    )
                    Screen.GAME -> {
                        val activeGame = state.game
                        if (activeGame != null) {
                            GameScreen(
                                game = activeGame,
                                soundEnabled = state.progress.soundEnabled,
                                hapticsEnabled = state.progress.hapticsEnabled,
                                onTileTap = vm::onTileTapped,
                                onSwipeSwap = vm::onSwipeSwap,
                                onHintClick = vm::requestHint,
                                onHammerClick = vm::toggleHammerMode,
                                onShuffleClick = vm::useShuffleBooster,
                                onToggleSound = vm::toggleSound,
                                onOpenPause = { vm.setPauseDialogVisible(true) },
                                onDismissPause = { vm.setPauseDialogVisible(false) },
                                onRestart = vm::restartCurrentGame,
                                onNextLevel = vm::startNextLevel,
                                onGoLevelSelect = vm::navigateToLevelSelect,
                                onGoHome = vm::navigateToHome
                            )
                        }
                    }
                }
            }
        }
    }
}
