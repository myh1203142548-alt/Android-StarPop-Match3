package com.xiaoxiaole.game.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xiaoxiaole.game.audio.SoundEngine
import com.xiaoxiaole.game.data.BackupDecodeResult
import com.xiaoxiaole.game.data.PlayerProgress
import com.xiaoxiaole.game.data.ProgressBackupCodec
import com.xiaoxiaole.game.data.ProgressRepository
import com.xiaoxiaole.game.data.SavedGameCodec
import com.xiaoxiaole.game.data.SavedSessionsState
import com.xiaoxiaole.game.engine.LevelRepository
import com.xiaoxiaole.game.engine.Match3Engine
import com.xiaoxiaole.game.engine.SwapOutcome
import com.xiaoxiaole.game.model.BlastCue
import com.xiaoxiaole.game.model.Board
import com.xiaoxiaole.game.model.FallMove
import com.xiaoxiaole.game.model.GameMode
import com.xiaoxiaole.game.model.GameStatus
import com.xiaoxiaole.game.model.LevelConfig
import com.xiaoxiaole.game.model.LevelObjective
import com.xiaoxiaole.game.model.PopStep
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.TileType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen {
    HOME,
    LEVEL_SELECT,
    GAME
}

data class SwapAnim(
    val from: Pos,
    val to: Pos,
    val reverting: Boolean = false
)

data class ActiveGameState(
    val mode: GameMode,
    val levelConfig: LevelConfig,
    val endlessWave: Int = 1,
    val board: Board,
    val score: Int = 0,
    val movesLeft: Int,
    val collectedCounts: Map<TileType, Int> = emptyMap(),
    val iceRemaining: Int,
    val status: GameStatus = GameStatus.PLAYING,
    val selectedPos: Pos? = null,
    val hintPair: Pair<Pos, Pos>? = null,
    val isAnimating: Boolean = false,
    val isHammerMode: Boolean = false,
    val hammersLeft: Int = 2,
    val shufflesLeft: Int = 2,
    val comboCount: Int = 0,
    val comboBannerText: String? = null,
    val activeSwap: SwapAnim? = null,
    val popPositions: Set<Pos> = emptySet(),
    val blastCues: List<BlastCue> = emptyList(),
    val fallMoves: List<FallMove> = emptyList(),
    val fallGeneration: Int = 0,
    val statusToast: String? = null,
    val showPauseDialog: Boolean = false,
    val moveBonusEarned: Int = 0,
    val starsEarned: Int = 0,
    val hapticPulseId: Int = 0
)

data class AppUiState(
    val screen: Screen = Screen.HOME,
    val progress: PlayerProgress = PlayerProgress(),
    val savedSessions: SavedSessionsState = SavedSessionsState(),
    val game: ActiveGameState? = null
)

class GameViewModel(
    private val repository: ProgressRepository,
    private val soundEngine: SoundEngine,
    private val engine: Match3Engine = Match3Engine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AppUiState(
            screen = Screen.HOME,
            progress = repository.loadProgress(),
            savedSessions = repository.loadAllSavedSessions()
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var cascadeJob: Job? = null
    private var idleHintJob: Job? = null
    private var toastJob: Job? = null

    init {
        soundEngine.enabled = _uiState.value.progress.soundEnabled
    }

    fun navigateToHome() {
        cancelGameJobs()
        _uiState.update { it.copy(screen = Screen.HOME, game = null) }
    }

    fun navigateToLevelSelect() {
        soundEngine.playClick()
        cancelGameJobs()
        _uiState.update { it.copy(screen = Screen.LEVEL_SELECT, game = null) }
    }

    fun startNextUnlockedCampaignLevel(clearExisting: Boolean = false) {
        val nextLevelId = _uiState.value.progress.highestUnlockedLevel
        startCampaignLevel(nextLevelId, clearExisting = clearExisting)
    }

    fun startCampaignLevel(levelId: Int, clearExisting: Boolean = false) {
        soundEngine.playClick()
        if (clearExisting) {
            val sessions = repository.clearSession(GameMode.CAMPAIGN)
            _uiState.update { it.copy(savedSessions = sessions) }
        }
        val config = LevelRepository.getLevel(levelId)
        startGame(GameMode.CAMPAIGN, config)
    }

    fun startEndlessMode(clearExisting: Boolean = false) {
        soundEngine.playClick()
        if (clearExisting) {
            val sessions = repository.clearSession(GameMode.ENDLESS)
            _uiState.update { it.copy(savedSessions = sessions) }
        }
        val config = LevelRepository.endlessConfig(wave = 1)
        startGame(GameMode.ENDLESS, config)
    }

    fun resumeSavedSession(mode: GameMode) {
        val session = repository.loadSavedSession(mode)
            ?: when (mode) {
                GameMode.CAMPAIGN -> _uiState.value.savedSessions.campaign
                GameMode.ENDLESS -> _uiState.value.savedSessions.endless
            }
            ?: return
        soundEngine.playClick()
        cancelGameJobs()
        val config = when (session.mode) {
            GameMode.CAMPAIGN -> LevelRepository.getLevel(session.levelId)
            GameMode.ENDLESS -> LevelRepository.endlessConfig(session.endlessWave)
        }
        var board = SavedGameCodec.toBoard(session) { engine.nextTileId() }
        if (!engine.hasValidMoves(board)) {
            board = engine.shuffleBoard(board)
        }
        val resumed = ActiveGameState(
            mode = session.mode,
            levelConfig = config,
            endlessWave = session.endlessWave,
            board = board,
            score = session.score,
            movesLeft = session.movesLeft,
            collectedCounts = session.collectedCounts,
            iceRemaining = board.iceRemaining(),
            hammersLeft = session.hammersLeft,
            shufflesLeft = session.shufflesLeft
        )
        _uiState.update {
            it.copy(
                screen = Screen.GAME,
                game = resumed
            )
        }
        showTransientToast("已恢复上次残局！")
        scheduleIdleHint()
    }

    fun discardSavedSession(mode: GameMode) {
        soundEngine.playClick()
        val updated = repository.clearSession(mode)
        _uiState.update { it.copy(savedSessions = updated) }
    }

    fun restartCurrentGame() {
        val current = _uiState.value.game ?: return
        soundEngine.playClick()
        val sessions = repository.clearSession(current.mode)
        _uiState.update { it.copy(savedSessions = sessions) }
        if (current.mode == GameMode.ENDLESS) {
            startGame(GameMode.ENDLESS, LevelRepository.endlessConfig(wave = 1))
        } else {
            startGame(GameMode.CAMPAIGN, current.levelConfig)
        }
    }

    fun startNextLevel() {
        val current = _uiState.value.game ?: return
        if (current.mode == GameMode.CAMPAIGN) {
            val nextId = current.levelConfig.id + 1
            if (nextId <= LevelRepository.campaignLevels.size) {
                startCampaignLevel(nextId)
            } else {
                navigateToLevelSelect()
            }
        }
    }

    private fun startGame(mode: GameMode, config: LevelConfig) {
        cancelGameJobs()
        val initialBoard = engine.createInitialBoard(config)
        val initialGame = ActiveGameState(
            mode = mode,
            levelConfig = config,
            endlessWave = 1,
            board = initialBoard,
            movesLeft = config.maxMoves,
            iceRemaining = initialBoard.iceRemaining()
        )
        _uiState.update {
            it.copy(
                screen = Screen.GAME,
                game = initialGame
            )
        }
        scheduleIdleHint()
    }

    fun toggleSound() {
        val newValue = !_uiState.value.progress.soundEnabled
        soundEngine.enabled = newValue
        val updatedProgress = repository.setSoundEnabled(newValue)
        _uiState.update { it.copy(progress = updatedProgress) }
        if (newValue) soundEngine.playClick()
    }

    fun toggleHaptics() {
        val newValue = !_uiState.value.progress.hapticsEnabled
        val updatedProgress = repository.setHapticsEnabled(newValue)
        _uiState.update { it.copy(progress = updatedProgress) }
        soundEngine.playClick()
    }

    fun exportBackupJson(): String =
        ProgressBackupCodec.encodeToJson(_uiState.value.progress)

    fun exportBackupCode(): String =
        ProgressBackupCodec.encodeToCode(_uiState.value.progress)

    fun importBackupContent(rawText: String): BackupDecodeResult {
        return when (val decoded = ProgressBackupCodec.decodeAny(rawText, LevelRepository.campaignLevels.size)) {
            is BackupDecodeResult.Success -> {
                val updated = repository.replaceProgress(decoded.progress)
                soundEngine.enabled = updated.soundEnabled
                _uiState.update { it.copy(progress = updated) }
                soundEngine.playWin()
                BackupDecodeResult.Success(updated)
            }
            is BackupDecodeResult.Failure -> {
                soundEngine.playInvalid()
                decoded
            }
        }
    }

    fun setPauseDialogVisible(visible: Boolean) {
        soundEngine.playClick()
        _uiState.update { state ->
            val g = state.game ?: return@update state
            if (g.status != GameStatus.PLAYING) return@update state
            state.copy(game = g.copy(showPauseDialog = visible))
        }
    }

    fun onTileTapped(pos: Pos) {
        val g = _uiState.value.game ?: return
        if (g.status != GameStatus.PLAYING || g.isAnimating || g.showPauseDialog) return
        if (!g.board.inBounds(pos) || !g.board.cellAt(pos).playable) return

        if (g.isHammerMode) {
            triggerHammerAt(pos)
            return
        }

        if (g.board.cellAt(pos).tile == null) return

        val selected = g.selectedPos
        when {
            selected == null -> {
                soundEngine.playClick()
                _uiState.update {
                    it.copy(game = g.copy(selectedPos = pos, hintPair = null))
                }
                scheduleIdleHint()
            }
            selected == pos -> {
                soundEngine.playClick()
                _uiState.update {
                    it.copy(game = g.copy(selectedPos = null))
                }
                scheduleIdleHint()
            }
            selected.isAdjacentTo(pos) -> {
                attemptSwap(selected, pos)
            }
            else -> {
                soundEngine.playClick()
                _uiState.update {
                    it.copy(game = g.copy(selectedPos = pos, hintPair = null))
                }
                scheduleIdleHint()
            }
        }
    }

    fun onSwipeSwap(from: Pos, to: Pos) {
        val g = _uiState.value.game ?: return
        if (g.status != GameStatus.PLAYING || g.isAnimating || g.showPauseDialog) return
        if (g.isHammerMode) {
            triggerHammerAt(from)
            return
        }
        if (!from.isAdjacentTo(to)) return
        if (!g.board.inBounds(from) || !g.board.inBounds(to)) return
        if (!g.board.cellAt(from).playable || !g.board.cellAt(to).playable) return
        if (g.board.cellAt(from).tile == null || g.board.cellAt(to).tile == null) return

        attemptSwap(from, to)
    }

    fun requestHint() {
        val g = _uiState.value.game ?: return
        if (g.status != GameStatus.PLAYING || g.isAnimating || g.showPauseDialog) return
        soundEngine.playClick()
        val hint = engine.findHint(g.board)
        if (hint != null) {
            _uiState.update {
                it.copy(game = g.copy(hintPair = hint, selectedPos = null, isHammerMode = false))
            }
        } else {
            showTransientToast("无可消除组合，尝试使用重排")
        }
    }

    fun toggleHammerMode() {
        val g = _uiState.value.game ?: return
        if (g.status != GameStatus.PLAYING || g.isAnimating || g.showPauseDialog) return
        if (g.hammersLeft <= 0) {
            soundEngine.playInvalid()
            showTransientToast("小木锤已用完")
            return
        }
        soundEngine.playClick()
        val nextMode = !g.isHammerMode
        _uiState.update {
            it.copy(
                game = g.copy(
                    isHammerMode = nextMode,
                    selectedPos = null,
                    hintPair = null
                )
            )
        }
        if (nextMode) {
            showTransientToast("点击任意糖果即可敲碎（不消耗步数）")
        }
    }

    fun useShuffleBooster() {
        val g = _uiState.value.game ?: return
        if (g.status != GameStatus.PLAYING || g.isAnimating || g.showPauseDialog) return
        if (g.shufflesLeft <= 0) {
            soundEngine.playInvalid()
            showTransientToast("重排次数已用完")
            return
        }
        soundEngine.playSwap()
        val shuffled = engine.shuffleBoard(g.board)
        val updatedGame = g.copy(
            board = shuffled,
            shufflesLeft = g.shufflesLeft - 1,
            selectedPos = null,
            hintPair = null,
            isHammerMode = false
        )
        _uiState.update {
            it.copy(game = updatedGame)
        }
        persistSettledSession(updatedGame)
        showTransientToast("棋盘已重排！")
        scheduleIdleHint()
    }

    private fun triggerHammerAt(pos: Pos) {
        val current = _uiState.value.game ?: return
        val outcome = engine.resolveHammer(current.board, pos, combo = 1)
        if (!outcome.valid || outcome.popStep == null) {
            soundEngine.playInvalid()
            return
        }

        idleHintJob?.cancel()
        cascadeJob?.cancel()
        cascadeJob = viewModelScope.launch {
            _uiState.update { state ->
                val g = state.game ?: return@update state
                state.copy(
                    game = g.copy(
                        isAnimating = true,
                        isHammerMode = false,
                        hammersLeft = (g.hammersLeft - 1).coerceAtLeast(0),
                        selectedPos = null,
                        hintPair = null
                    )
                )
            }
            runCascadeLoop(
                boardAfterFirstPop = outcome.boardAfterPop,
                firstPopStep = outcome.popStep,
                movesConsumed = 0
            )
        }
    }

    private fun attemptSwap(from: Pos, to: Pos) {
        val current = _uiState.value.game ?: return
        idleHintJob?.cancel()
        cascadeJob?.cancel()

        cascadeJob = viewModelScope.launch {
            soundEngine.playSwap()
            _uiState.update { state ->
                val g = state.game ?: return@update state
                state.copy(
                    game = g.copy(
                        isAnimating = true,
                        selectedPos = null,
                        hintPair = null,
                        activeSwap = SwapAnim(from = from, to = to, reverting = false)
                    )
                )
            }
            delay(150L)

            val latestGame = _uiState.value.game ?: return@launch
            when (val outcome = engine.evaluateSwap(latestGame.board, from, to, combo = 1)) {
                is SwapOutcome.Invalid -> {
                    soundEngine.playInvalid()
                    _uiState.update { state ->
                        val g = state.game ?: return@update state
                        state.copy(
                            game = g.copy(
                                activeSwap = SwapAnim(from = from, to = to, reverting = true)
                            )
                        )
                    }
                    delay(160L)
                    _uiState.update { state ->
                        val g = state.game ?: return@update state
                        state.copy(
                            game = g.copy(
                                isAnimating = false,
                                activeSwap = null
                            )
                        )
                    }
                    scheduleIdleHint()
                }
                is SwapOutcome.Valid -> {
                    // Commit swapped tiles visually before popping
                    _uiState.update { state ->
                        val g = state.game ?: return@update state
                        val swappedVisualBoard = swapVisualCells(g.board, from, to)
                        state.copy(
                            game = g.copy(
                                board = swappedVisualBoard,
                                activeSwap = null
                            )
                        )
                    }
                    runCascadeLoop(
                        boardAfterFirstPop = outcome.boardAfterPop,
                        firstPopStep = outcome.popStep,
                        movesConsumed = 1
                    )
                }
            }
        }
    }

    private fun swapVisualCells(board: Board, from: Pos, to: Pos): Board {
        val c1 = board.cellAt(from)
        val c2 = board.cellAt(to)
        return board.withUpdatedCells(
            mapOf(
                from to c1.copy(tile = c2.tile),
                to to c2.copy(tile = c1.tile)
            )
        )
    }

    private suspend fun runCascadeLoop(
        boardAfterFirstPop: Board,
        firstPopStep: PopStep,
        movesConsumed: Int
    ) {
        var currentBoard = boardAfterFirstPop
        var currentStep: PopStep? = firstPopStep
        var firstIteration = true

        while (currentStep != null) {
            val step = currentStep
            if (step.blastCues.isNotEmpty()) {
                soundEngine.playSpecialBlast()
            } else {
                soundEngine.playMatch(step.combo)
            }

            // Show pop effects & update counters
            _uiState.update { state ->
                val g = state.game ?: return@update state
                val updatedCollected = mergeCollected(g.collectedCounts, step.collectedDelta)
                val nextMoves = if (firstIteration) (g.movesLeft - movesConsumed).coerceAtLeast(0) else g.movesLeft
                val banner = comboBannerFor(step.combo)
                val nextPulse = if (state.progress.hapticsEnabled && (step.combo >= 2 || step.blastCues.isNotEmpty())) {
                    g.hapticPulseId + 1
                } else {
                    g.hapticPulseId
                }

                state.copy(
                    game = g.copy(
                        board = currentBoard,
                        score = g.score + step.scoreDelta,
                        movesLeft = nextMoves,
                        collectedCounts = updatedCollected,
                        iceRemaining = currentBoard.iceRemaining(),
                        comboCount = step.combo,
                        comboBannerText = banner,
                        popPositions = step.clearedPositions,
                        blastCues = step.blastCues,
                        hapticPulseId = nextPulse
                    )
                )
            }
            firstIteration = false
            delay(230L)

            // Apply gravity + refill
            val colorCount = _uiState.value.game?.levelConfig?.colorCount ?: 6
            val gravity = engine.applyGravityAndRefill(currentBoard, colorCount)
            currentBoard = gravity.board

            _uiState.update { state ->
                val g = state.game ?: return@update state
                state.copy(
                    game = g.copy(
                        board = currentBoard,
                        popPositions = emptySet(),
                        blastCues = emptyList(),
                        fallMoves = gravity.moves,
                        fallGeneration = g.fallGeneration + 1
                    )
                )
            }
            delay(210L)

            val nextGroups = engine.findMatchGroups(currentBoard)
            if (nextGroups.isNotEmpty()) {
                val nextCombo = step.combo + 1
                val (afterNextPop, nextPopStep) = engine.resolveMatches(
                    board = currentBoard,
                    groups = nextGroups,
                    combo = nextCombo
                )
                currentBoard = afterNextPop
                currentStep = nextPopStep
            } else {
                currentStep = null
            }
        }

        // Board settled: clear transient effects and evaluate win/loss/wave/deadlock
        val settled = _uiState.value.game ?: return
        if (settled.mode == GameMode.CAMPAIGN) {
            if (areCampaignObjectivesMet(settled)) {
                val moveBonus = settled.movesLeft * 200
                val finalScore = settled.score + moveBonus
                val stars = calculateStars(settled.levelConfig.starScores, finalScore)
                val updatedProgress = repository.recordLevelWin(
                    levelId = settled.levelConfig.id,
                    stars = stars,
                    score = finalScore
                )
                val updatedSessions = repository.clearSession(GameMode.CAMPAIGN)
                soundEngine.playWin()
                _uiState.update { state ->
                    val g = state.game ?: return@update state
                    state.copy(
                        progress = updatedProgress,
                        savedSessions = updatedSessions,
                        game = g.copy(
                            score = finalScore,
                            moveBonusEarned = moveBonus,
                            starsEarned = stars,
                            status = GameStatus.WON,
                            isAnimating = false,
                            comboBannerText = null,
                            fallMoves = emptyList()
                        )
                    )
                }
                return
            } else if (settled.movesLeft <= 0) {
                val updatedSessions = repository.clearSession(GameMode.CAMPAIGN)
                soundEngine.playLose()
                _uiState.update { state ->
                    val g = state.game ?: return@update state
                    state.copy(
                        savedSessions = updatedSessions,
                        game = g.copy(
                            status = GameStatus.LOST,
                            isAnimating = false,
                            comboBannerText = null,
                            fallMoves = emptyList()
                        )
                    )
                }
                return
            }
        } else {
            // Endless mode progression
            var wave = settled.endlessWave
            var moves = settled.movesLeft
            var waveIncreased = false
            while (settled.score >= LevelRepository.endlessWaveTarget(wave)) {
                wave++
                moves += 10
                waveIncreased = true
            }
            val updatedProgress = repository.recordEndless(settled.score, wave)
            if (waveIncreased) {
                val nextConfig = LevelRepository.endlessConfig(wave)
                soundEngine.playWin()
                _uiState.update { state ->
                    val g = state.game ?: return@update state
                    state.copy(
                        progress = updatedProgress,
                        game = g.copy(
                            levelConfig = nextConfig,
                            endlessWave = wave,
                            movesLeft = moves
                        )
                    )
                }
                showTransientToast("进入第 $wave 波！奖励 +10 步")
            } else {
                _uiState.update { it.copy(progress = updatedProgress) }
            }

            val afterWave = _uiState.value.game ?: return
            if (afterWave.movesLeft <= 0) {
                val updatedSessions = repository.clearSession(GameMode.ENDLESS)
                soundEngine.playLose()
                _uiState.update { state ->
                    val g = state.game ?: return@update state
                    state.copy(
                        savedSessions = updatedSessions,
                        game = g.copy(
                            status = GameStatus.LOST,
                            isAnimating = false,
                            comboBannerText = null,
                            fallMoves = emptyList()
                        )
                    )
                }
                return
            }
        }

        // Check deadlock; auto-shuffle without costing moves or boosters
        val active = _uiState.value.game ?: return
        var readyBoard = active.board
        if (!engine.hasValidMoves(readyBoard)) {
            showTransientToast("无可消除组合，自动重排！")
            delay(360L)
            readyBoard = engine.shuffleBoard(readyBoard)
        }

        val settledGame = active.copy(
            board = readyBoard,
            isAnimating = false,
            comboBannerText = null,
            fallMoves = emptyList()
        )
        _uiState.update { state ->
            state.copy(game = settledGame)
        }
        persistSettledSession(settledGame)
        scheduleIdleHint()
    }

    private fun persistSettledSession(game: ActiveGameState) {
        if (game.status != GameStatus.PLAYING || game.movesLeft <= 0) return
        val hasProgress = game.score > 0 ||
            game.movesLeft < game.levelConfig.maxMoves ||
            game.hammersLeft < 2 ||
            game.shufflesLeft < 2 ||
            game.endlessWave > 1
        if (!hasProgress) return

        val session = SavedGameCodec.fromActiveBoard(
            mode = game.mode,
            levelId = game.levelConfig.id,
            endlessWave = game.endlessWave,
            board = game.board,
            score = game.score,
            movesLeft = game.movesLeft,
            hammersLeft = game.hammersLeft,
            shufflesLeft = game.shufflesLeft,
            collectedCounts = game.collectedCounts
        ) ?: return

        val updatedSessions = repository.saveSession(session)
        _uiState.update { it.copy(savedSessions = updatedSessions) }
    }

    private fun areCampaignObjectivesMet(game: ActiveGameState): Boolean {
        for (obj in game.levelConfig.objectives) {
            when (obj) {
                is LevelObjective.ScoreTarget -> {
                    if (game.score < obj.targetScore) return false
                }
                is LevelObjective.ClearIce -> {
                    if (game.iceRemaining > 0) return false
                }
                is LevelObjective.CollectTiles -> {
                    for ((type, target) in obj.targets) {
                        if ((game.collectedCounts[type] ?: 0) < target) return false
                    }
                }
            }
        }
        return true
    }

    private fun calculateStars(starScores: Triple<Int, Int, Int>, score: Int): Int = when {
        score >= starScores.third -> 3
        score >= starScores.second -> 2
        else -> 1
    }

    private fun mergeCollected(
        base: Map<TileType, Int>,
        delta: Map<TileType, Int>
    ): Map<TileType, Int> {
        if (delta.isEmpty()) return base
        val merged = base.toMutableMap()
        for ((type, count) in delta) {
            merged[type] = (merged[type] ?: 0) + count
        }
        return merged
    }

    private fun comboBannerFor(combo: Int): String? = when {
        combo <= 1 -> null
        combo == 2 -> "连消 x2!"
        combo == 3 -> "连消 x3 · 太棒了!"
        combo == 4 -> "超级连消 x4!"
        else -> "不可思议 x$combo!"
    }

    private fun scheduleIdleHint() {
        idleHintJob?.cancel()
        idleHintJob = viewModelScope.launch {
            delay(6000L)
            val g = _uiState.value.game ?: return@launch
            if (g.status == GameStatus.PLAYING && !g.isAnimating && !g.showPauseDialog && !g.isHammerMode) {
                val hint = engine.findHint(g.board)
                if (hint != null) {
                    _uiState.update { state ->
                        val curr = state.game ?: return@update state
                        state.copy(game = curr.copy(hintPair = hint))
                    }
                }
            }
        }
    }

    private fun showTransientToast(message: String) {
        toastJob?.cancel()
        _uiState.update { state ->
            val g = state.game ?: return@update state
            state.copy(game = g.copy(statusToast = message))
        }
        toastJob = viewModelScope.launch {
            delay(2200L)
            _uiState.update { state ->
                val g = state.game ?: return@update state
                if (g.statusToast == message) {
                    state.copy(game = g.copy(statusToast = null))
                } else {
                    state
                }
            }
        }
    }

    private fun cancelGameJobs() {
        cascadeJob?.cancel()
        idleHintJob?.cancel()
        toastJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        cancelGameJobs()
        soundEngine.release()
    }

    class Factory(
        private val repository: ProgressRepository,
        private val soundEngine: SoundEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(repository, soundEngine) as T
        }
    }
}
