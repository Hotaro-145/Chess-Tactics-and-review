package com.chesspuzzles.trainer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chesspuzzles.trainer.chess.BoardState
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.MoveEvaluation
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PlayedPly
import com.chesspuzzles.trainer.chess.PuzzlePlayStatus
import com.chesspuzzles.trainer.chess.PuzzleSession
import com.chesspuzzles.trainer.chess.Square
import com.chesspuzzles.trainer.data.AppThemeMode
import com.chesspuzzles.trainer.data.AttemptRecordEntity
import com.chesspuzzles.trainer.data.BoardAnimationSpeed
import com.chesspuzzles.trainer.data.BoardThemeId
import com.chesspuzzles.trainer.data.MissedPuzzleEntity
import com.chesspuzzles.trainer.data.PieceSetId
import com.chesspuzzles.trainer.data.PlayerProfileEntity
import com.chesspuzzles.trainer.data.Puzzle
import com.chesspuzzles.trainer.data.PuzzleOutcomeResult
import com.chesspuzzles.trainer.data.PuzzleRushScoreEntity
import com.chesspuzzles.trainer.data.STREAK_MILESTONES
import com.chesspuzzles.trainer.data.SettingsRepository
import com.chesspuzzles.trainer.data.ThemeStatsEntity
import com.chesspuzzles.trainer.data.TrainingMode
import com.chesspuzzles.trainer.data.TrainingRepository
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.ui.audio.HapticEngine
import com.chesspuzzles.trainer.ui.audio.SoundPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

object RushEvaluator {
    fun didWinDrill(
        mode: TrainingMode,
        score: Int,
        strikes: Int,
        maxStrikes: Int,
        isNewBest: Boolean
    ): Boolean = when (mode) {
        TrainingMode.RUSH_3M, TrainingMode.RUSH_5M ->
            strikes < maxStrikes && score > 0
        TrainingMode.RUSH_SURVIVAL ->
            (isNewBest && score > 0) || score >= 10
        else -> score > 0
    }
}

data class RushState(
    val active: Boolean = false,
    val finished: Boolean = false,
    val won: Boolean = false,
    val mode: TrainingMode = TrainingMode.RUSH_3M,
    val score: Int = 0,
    val strikes: Int = 0,
    val maxStrikes: Int = 3,
    val secondsRemaining: Int = 180,
    val currentTargetRating: Int = 600,
    val isNewBest: Boolean = false
)

data class TrainUiState(
    val isLoading: Boolean = true,
    val emptyMessage: String? = null,
    val mode: TrainingMode = TrainingMode.RATED,
    val activeThemeSlug: String? = null,
    val customMinRating: Int = 800,
    val customMaxRating: Int = 2000,
    val puzzle: Puzzle? = null,
    val boardState: BoardState? = null,
    val playerColor: PieceColor = PieceColor.WHITE,
    val whiteAtBottom: Boolean = true,
    val playStatus: PuzzlePlayStatus = PuzzlePlayStatus.AWAITING_SETUP,
    val lastMove: Move? = null,
    val wrongMove: Move? = null,
    val hintFrom: Square? = null,
    val hintTo: Square? = null,
    val usedHint: Boolean = false,
    val hadMistake: Boolean = false,
    val outcome: PuzzleOutcomeResult? = null,
    val activeMilestone: Int? = null,
    val history: List<PlayedPly> = emptyList(),
    val reviewPlyIndex: Int? = null,
    val rushState: RushState = RushState()
)

class TrainerViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = TrainingRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val soundPlayer = SoundPlayer()
    private val hapticEngine = HapticEngine(application)

    val settings: StateFlow<UserSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val unlockedMilestones: StateFlow<Set<Int>> = settingsRepo.unlockedMilestones.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    val profile: StateFlow<PlayerProfileEntity> = repo.profileFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PlayerProfileEntity()
    )

    val recentAttempts: StateFlow<List<AttemptRecordEntity>> = repo.recentAttemptsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val ratedProgression: StateFlow<List<AttemptRecordEntity>> = repo.ratedProgressionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val themeStats: StateFlow<List<ThemeStatsEntity>> = repo.themeStatsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeMissed: StateFlow<List<MissedPuzzleEntity>> = repo.activeMissedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val rushScores: StateFlow<List<PuzzleRushScoreEntity>> = repo.rushScoresFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _themeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val themeCounts: StateFlow<Map<String, Int>> = _themeCounts.asStateFlow()

    private val _totalPuzzleCount = MutableStateFlow(250_000)
    val totalPuzzleCount: StateFlow<Int> = _totalPuzzleCount.asStateFlow()

    private val _trainState = MutableStateFlow(TrainUiState())
    val trainState: StateFlow<TrainUiState> = _trainState.asStateFlow()

    private var activeSession: PuzzleSession? = null
    private var puzzleStartMs: Long = 0L
    private val recentUids = ArrayDeque<Long>()
    private var rushTimerJob: Job? = null
    private var setupJob: Job? = null

    init {
        viewModelScope.launch {
            repo.ensureProfileInitialized()
            loadNextPuzzleInternal(TrainingMode.RATED)
        }
        viewModelScope.launch {
            _themeCounts.value = repo.getThemeCounts()
            _totalPuzzleCount.value = repo.getTotalPuzzleCount()
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            com.chesspuzzles.trainer.ui.board.PieceBitmapCache.preloadSet(app, settings.value.pieceSetId)
            com.chesspuzzles.trainer.ui.board.PieceBitmapCache.preloadAllSetPreviews(app)
        }
    }

    fun startRatedMode() {
        cancelRushTimer()
        _trainState.update {
            it.copy(
                mode = TrainingMode.RATED,
                activeThemeSlug = null,
                rushState = RushState()
            )
        }
        viewModelScope.launch { loadNextPuzzleInternal(TrainingMode.RATED) }
    }

    fun startThemeMode(
        themeSlug: String,
        adaptive: Boolean = true,
        minRating: Int = 600,
        maxRating: Int = 2800
    ) {
        cancelRushTimer()
        val playerRating = profile.value.rating.toInt()
        val effectiveMin = if (adaptive) (playerRating - 180).coerceAtLeast(400) else minRating
        val effectiveMax = if (adaptive) (playerRating + 180).coerceAtMost(3200) else maxRating
        _trainState.update {
            it.copy(
                mode = TrainingMode.THEME,
                activeThemeSlug = themeSlug,
                customMinRating = effectiveMin,
                customMaxRating = effectiveMax,
                rushState = RushState()
            )
        }
        viewModelScope.launch { loadNextPuzzleInternal(TrainingMode.THEME) }
    }

    fun startCustomPractice(minRating: Int, maxRating: Int, themeSlug: String?) {
        cancelRushTimer()
        _trainState.update {
            it.copy(
                mode = TrainingMode.CUSTOM_RANGE,
                activeThemeSlug = themeSlug,
                customMinRating = minRating,
                customMaxRating = maxRating,
                rushState = RushState()
            )
        }
        viewModelScope.launch { loadNextPuzzleInternal(TrainingMode.CUSTOM_RANGE) }
    }

    fun startMissedReviewMode() {
        cancelRushTimer()
        _trainState.update {
            it.copy(
                mode = TrainingMode.MISSED_REVIEW,
                activeThemeSlug = null,
                rushState = RushState()
            )
        }
        viewModelScope.launch { loadNextPuzzleInternal(TrainingMode.MISSED_REVIEW) }
    }

    fun startPuzzleRush(rushMode: TrainingMode) {
        cancelRushTimer()
        val initialSeconds = when (rushMode) {
            TrainingMode.RUSH_3M -> 180
            TrainingMode.RUSH_5M -> 300
            else -> 0
        }
        val rush = RushState(
            active = true,
            finished = false,
            mode = rushMode,
            score = 0,
            strikes = 0,
            maxStrikes = 3,
            secondsRemaining = initialSeconds,
            currentTargetRating = 600
        )
        _trainState.update {
            it.copy(
                mode = rushMode,
                activeThemeSlug = null,
                rushState = rush
            )
        }

        if (rushMode != TrainingMode.RUSH_SURVIVAL) {
            rushTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    val cur = _trainState.value.rushState
                    if (!cur.active || cur.finished) break
                    val nextSec = cur.secondsRemaining - 1
                    if (nextSec <= 0) {
                        finishPuzzleRush()
                        break
                    } else {
                        _trainState.update { st ->
                            st.copy(rushState = st.rushState.copy(secondsRemaining = nextSec))
                        }
                    }
                }
            }
        }
        viewModelScope.launch { loadNextPuzzleInternal(rushMode) }
    }

    fun loadSpecificPuzzle(lichessId: String) {
        cancelRushTimer()
        viewModelScope.launch {
            _trainState.update { it.copy(isLoading = true, emptyMessage = null, rushState = RushState()) }
            val puzzle = repo.fetchPuzzleById(lichessId)
            if (puzzle == null) {
                _trainState.update { it.copy(isLoading = false, emptyMessage = "Puzzle not found.") }
                return@launch
            }
            _trainState.update { it.copy(mode = TrainingMode.CUSTOM_RANGE, activeThemeSlug = null) }
            bindPuzzle(puzzle)
        }
    }

    fun nextPuzzle() {
        val currentMode = _trainState.value.mode
        viewModelScope.launch { loadNextPuzzleInternal(currentMode) }
    }

    fun retryCurrentPuzzle() {
        val puzzle = _trainState.value.puzzle ?: return
        viewModelScope.launch { bindPuzzle(puzzle) }
    }

    fun flipBoard() {
        _trainState.update { it.copy(whiteAtBottom = !it.whiteAtBottom) }
    }

    fun onMoveAttempt(move: Move) {
        val session = activeSession ?: return
        val state = _trainState.value
        if (state.reviewPlyIndex != null) return

        val isCapture = session.boardState.pieceAt(move.to) != null ||
            (session.boardState.pieceAt(move.from)?.type == com.chesspuzzles.trainer.chess.PieceType.PAWN &&
                move.to == session.boardState.enPassantTarget)

        when (val eval = session.submitPlayerMove(move)) {
            MoveEvaluation.Illegal -> Unit

            is MoveEvaluation.Wrong -> {
                playSoundIfEnabled { soundPlayer.playError() }
                playHapticIfEnabled { hapticEngine.playWrong() }
                _trainState.update {
                    it.copy(wrongMove = eval.attemptedMove, hadMistake = true)
                }

                if (state.rushState.active && !state.rushState.finished) {
                    handleRushMistake()
                }
            }

            is MoveEvaluation.CorrectContinue -> {
                val isCheck = ChessEngine.isInCheck(session.boardState)
                if (isCheck) {
                    playSoundIfEnabled { soundPlayer.playCheck() }
                    playHapticIfEnabled { hapticEngine.playCapture() }
                } else if (isCapture) {
                    playSoundIfEnabled { soundPlayer.playCapture() }
                    playHapticIfEnabled { hapticEngine.playCapture() }
                } else {
                    playSoundIfEnabled { soundPlayer.playMove() }
                    playHapticIfEnabled { hapticEngine.playMove() }
                }

                _trainState.update {
                    it.copy(
                        boardState = session.boardState,
                        playStatus = session.status,
                        lastMove = eval.playedMove,
                        wrongMove = null,
                        hintFrom = null,
                        hintTo = null,
                        history = session.history.toList()
                    )
                }

                viewModelScope.launch {
                    val replyDelay = when {
                        state.rushState.active -> 100L
                        settings.value.animationSpeed == BoardAnimationSpeed.OFF -> 110L
                        else -> 210L
                    }
                    delay(replyDelay)
                    val reply = session.applyOpponentReply()
                    if (reply != null) {
                        val replyCapture = session.history.getOrNull(session.history.lastIndex - 1)
                            ?.boardAfter?.pieceAt(reply.to) != null
                        if (ChessEngine.isInCheck(session.boardState)) {
                            playSoundIfEnabled { soundPlayer.playCheck() }
                        } else if (replyCapture) {
                            playSoundIfEnabled { soundPlayer.playCapture() }
                        } else {
                            playSoundIfEnabled { soundPlayer.playMove() }
                        }
                        _trainState.update {
                            it.copy(
                                boardState = session.boardState,
                                playStatus = session.status,
                                lastMove = reply,
                                history = session.history.toList()
                            )
                        }
                    }
                }
            }

            is MoveEvaluation.Solved -> {
                playSoundIfEnabled { soundPlayer.playSolve() }
                playHapticIfEnabled { hapticEngine.playSolved() }
                _trainState.update {
                    it.copy(
                        boardState = session.boardState,
                        playStatus = session.status,
                        lastMove = eval.playedMove,
                        wrongMove = null,
                        hintFrom = null,
                        hintTo = null,
                        history = session.history.toList()
                    )
                }
                onPuzzleCompleted(solvedCleanly = eval.cleanFirstTry)
            }
        }
    }

    fun requestHint() {
        val session = activeSession ?: return
        val hint = session.requestHint() ?: return
        playHapticIfEnabled { hapticEngine.playMove() }
        _trainState.update {
            it.copy(
                hintFrom = hint.first,
                hintTo = hint.second,
                usedHint = true
            )
        }
    }

    fun revealSolution() {
        val session = activeSession ?: return
        val puzzle = _trainState.value.puzzle ?: return
        if (session.status == PuzzlePlayStatus.SOLVED || session.status == PuzzlePlayStatus.VIEWING_SOLUTION) return

        viewModelScope.launch {
            val wasFirstFinish = _trainState.value.outcome == null
            if (wasFirstFinish) {
                val timeSpent = (System.currentTimeMillis() - puzzleStartMs).coerceAtLeast(0L)
                val outcome = repo.recordPuzzleResult(
                    puzzle = puzzle,
                    solvedCleanly = false,
                    usedHint = true,
                    timeSpentMs = timeSpent,
                    mode = _trainState.value.mode
                )
                _trainState.update { it.copy(outcome = outcome, hadMistake = true) }
            }

            while (session.currentPlyIndex < session.solutionUciMoves.size) {
                val step = session.revealSolutionStep() ?: break
                playSoundIfEnabled { soundPlayer.playMove() }
                _trainState.update {
                    it.copy(
                        boardState = session.boardState,
                        playStatus = PuzzlePlayStatus.VIEWING_SOLUTION,
                        lastMove = step,
                        hintFrom = null,
                        hintTo = null,
                        history = session.history.toList()
                    )
                }
                delay(420L)
            }
        }
    }

    fun stepHistory(delta: Int) {
        val session = activeSession ?: return
        val state = _trainState.value
        if (state.playStatus != PuzzlePlayStatus.SOLVED &&
            state.playStatus != PuzzlePlayStatus.VIEWING_SOLUTION
        ) {
            return
        }
        val currentIdx = state.reviewPlyIndex ?: session.history.lastIndex
        val nextIdx = (currentIdx + delta).coerceIn(-1, session.history.lastIndex)
        val (board, move) = session.boardAtHistoryIndex(nextIdx)
        _trainState.update {
            it.copy(
                boardState = board,
                lastMove = move,
                reviewPlyIndex = if (nextIdx == session.history.lastIndex) null else nextIdx
            )
        }
    }

    // Settings mutations
    fun setAppThemeMode(mode: AppThemeMode) = viewModelScope.launch { settingsRepo.setAppThemeMode(mode) }
    fun setBoardThemeId(id: BoardThemeId) = viewModelScope.launch { settingsRepo.setBoardThemeId(id) }
    fun setPieceSetId(id: PieceSetId) = viewModelScope.launch { settingsRepo.setPieceSetId(id) }
    fun setAnimationSpeed(speed: BoardAnimationSpeed) = viewModelScope.launch { settingsRepo.setAnimationSpeed(speed) }
    fun setShowCoordinates(show: Boolean) = viewModelScope.launch { settingsRepo.setShowCoordinates(show) }
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setSoundEnabled(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    fun setAutoAdvance(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoAdvance(enabled) }

    private fun handleRushMistake() {
        val puzzle = _trainState.value.puzzle ?: return
        val curRush = _trainState.value.rushState
        val nextStrikes = curRush.strikes + 1
        viewModelScope.launch {
            repo.recordPuzzleResult(
                puzzle = puzzle,
                solvedCleanly = false,
                usedHint = false,
                timeSpentMs = System.currentTimeMillis() - puzzleStartMs,
                mode = curRush.mode
            )
        }
        if (nextStrikes >= curRush.maxStrikes) {
            _trainState.update {
                it.copy(rushState = curRush.copy(strikes = nextStrikes))
            }
            finishPuzzleRush()
        } else {
            _trainState.update {
                it.copy(rushState = curRush.copy(strikes = nextStrikes))
            }
            viewModelScope.launch {
                delay(320L)
                loadNextPuzzleInternal(curRush.mode)
            }
        }
    }

    private fun onPuzzleCompleted(solvedCleanly: Boolean) {
        val state = _trainState.value
        val puzzle = state.puzzle ?: return
        val timeSpent = (System.currentTimeMillis() - puzzleStartMs).coerceAtLeast(0L)
        val prevPlacement = profile.value.placementRemaining

        viewModelScope.launch {
            val outcome = repo.recordPuzzleResult(
                puzzle = puzzle,
                solvedCleanly = solvedCleanly && !state.hadMistake && !state.usedHint,
                usedHint = state.usedHint,
                timeSpentMs = timeSpent,
                mode = state.mode
            )
            _trainState.update { it.copy(outcome = outcome) }

            if (state.rushState.active && !state.rushState.finished) {
                val nextScore = state.rushState.score + 1
                val nextTarget = (state.rushState.currentTargetRating + 55).coerceAtMost(2700)
                _trainState.update {
                    it.copy(
                        rushState = it.rushState.copy(
                            score = nextScore,
                            currentTargetRating = nextTarget
                        )
                    )
                }
                delay(150L)
                loadNextPuzzleInternal(state.mode)
            } else {
                val streak = outcome.newSolveStreak
                val hitNewMilestone = streak in STREAK_MILESTONES && streak !in unlockedMilestones.value
                if (hitNewMilestone) {
                    settingsRepo.unlockMilestone(streak)
                    playSoundIfEnabled { soundPlayer.playSolve() }
                    playHapticIfEnabled { hapticEngine.playDrillComplete() }
                    _trainState.update { it.copy(activeMilestone = streak) }
                    return@launch
                }

                if (settings.value.autoAdvanceOnSolve) {
                    if (state.mode == TrainingMode.RATED && prevPlacement == 1 &&
                        outcome.placementRemaining == 0
                    ) {
                        playHapticIfEnabled { hapticEngine.playDrillComplete() }
                    }
                    val advanceDelay = if (settings.value.animationSpeed == BoardAnimationSpeed.OFF) 75L else 160L
                    delay(advanceDelay)
                    if (_trainState.value.puzzle?.uid == puzzle.uid &&
                        _trainState.value.playStatus == PuzzlePlayStatus.SOLVED
                    ) {
                        loadNextPuzzleInternal(_trainState.value.mode)
                    }
                }
            }
        }
    }

    fun dismissMilestone() {
        val currentStatus = _trainState.value.playStatus
        _trainState.update { it.copy(activeMilestone = null) }
        if (settings.value.autoAdvanceOnSolve && currentStatus == PuzzlePlayStatus.SOLVED) {
            viewModelScope.launch { loadNextPuzzleInternal(_trainState.value.mode) }
        }
    }

    private fun finishPuzzleRush() {
        cancelRushTimer()
        val rush = _trainState.value.rushState
        if (!rush.active || rush.finished) return
        viewModelScope.launch {
            val prevBest = rushScores.value.firstOrNull { it.mode == rush.mode.name }?.bestScore ?: 0
            val isNewBest = rush.score > prevBest
            val won = RushEvaluator.didWinDrill(
                mode = rush.mode,
                score = rush.score,
                strikes = rush.strikes,
                maxStrikes = rush.maxStrikes,
                isNewBest = isNewBest
            )
            if (won) {
                playSoundIfEnabled { soundPlayer.playSolve() }
                playHapticIfEnabled { hapticEngine.playDrillComplete() }
            } else {
                playSoundIfEnabled { soundPlayer.playError() }
                playHapticIfEnabled { hapticEngine.playDrillLost() }
            }
            repo.recordPuzzleRushBest(rush.mode, rush.score)
            _trainState.update {
                it.copy(
                    rushState = it.rushState.copy(
                        finished = true,
                        won = won,
                        isNewBest = isNewBest
                    )
                )
            }
        }
    }

    private suspend fun loadNextPuzzleInternal(mode: TrainingMode) {
        _trainState.update { it.copy(isLoading = true, emptyMessage = null) }
        val excluded = recentUids.toSet()

        val puzzle: Puzzle? = when (mode) {
            TrainingMode.RATED -> repo.fetchNextRatedPuzzle(excluded)
            TrainingMode.THEME -> {
                val slug = _trainState.value.activeThemeSlug ?: "fork"
                val st = _trainState.value
                repo.fetchThemePuzzle(slug, st.customMinRating, st.customMaxRating, excluded)
            }
            TrainingMode.CUSTOM_RANGE -> {
                val st = _trainState.value
                repo.fetchCustomRangePuzzle(st.customMinRating, st.customMaxRating, st.activeThemeSlug, excluded)
            }
            TrainingMode.MISSED_REVIEW -> {
                repo.fetchNextMissedPuzzle()?.first
            }
            TrainingMode.RUSH_3M, TrainingMode.RUSH_5M, TrainingMode.RUSH_SURVIVAL -> {
                val target = _trainState.value.rushState.currentTargetRating
                repo.fetchCustomRangePuzzle((target - 90).coerceAtLeast(400), target + 90, null, excluded)
            }
        }

        if (puzzle == null) {
            val msg = if (mode == TrainingMode.MISSED_REVIEW) {
                "All missed puzzles mastered! Play Rated or Themes to keep improving."
            } else {
                "No puzzles matched this filter."
            }
            _trainState.update {
                it.copy(isLoading = false, puzzle = null, emptyMessage = msg)
            }
            return
        }

        bindPuzzle(puzzle)
    }

    private fun bindPuzzle(puzzle: Puzzle) {
        setupJob?.cancel()
        if (recentUids.size >= 40) recentUids.removeFirst()
        recentUids.addLast(puzzle.uid)

        val session = PuzzleSession(puzzle.fen, puzzle.moves)
        activeSession = session

        _trainState.update {
            it.copy(
                isLoading = false,
                emptyMessage = null,
                puzzle = puzzle,
                boardState = session.boardState,
                playerColor = session.playerColor,
                whiteAtBottom = session.playerColor == PieceColor.WHITE,
                playStatus = session.status,
                lastMove = null,
                wrongMove = null,
                hintFrom = null,
                hintTo = null,
                usedHint = false,
                hadMistake = false,
                outcome = null,
                history = emptyList(),
                reviewPlyIndex = null
            )
        }

        setupJob = viewModelScope.launch {
            val setupDelay = when {
                _trainState.value.rushState.active -> 45L
                settings.value.animationSpeed == BoardAnimationSpeed.OFF -> 45L
                else -> 70L
            }
            delay(setupDelay)
            val setupMove = session.applySetupMove()
            playSoundIfEnabled { soundPlayer.playMove() }
            puzzleStartMs = System.currentTimeMillis()
            _trainState.update {
                it.copy(
                    boardState = session.boardState,
                    playStatus = session.status,
                    lastMove = setupMove,
                    history = session.history.toList()
                )
            }
        }
    }

    private fun cancelRushTimer() {
        rushTimerJob?.cancel()
        rushTimerJob = null
    }

    private inline fun playSoundIfEnabled(action: () -> Unit) {
        if (settings.value.soundEnabled) action()
    }

    private inline fun playHapticIfEnabled(action: () -> Unit) {
        if (settings.value.hapticsEnabled) action()
    }

    override fun onCleared() {
        cancelRushTimer()
        setupJob?.cancel()
        super.onCleared()
    }
}
