package com.chesspuzzles.trainer.review

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chesspuzzles.trainer.chess.BoardState
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.ParsedPgnGame
import com.chesspuzzles.trainer.chess.PgnParser
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PieceType
import com.chesspuzzles.trainer.data.SavedGameEntity
import com.chesspuzzles.trainer.data.SettingsRepository
import com.chesspuzzles.trainer.data.UserProgressDb
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.ui.audio.HapticEngine
import com.chesspuzzles.trainer.ui.audio.SoundPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AnalysisDepthPreset(
    val label: String,
    val depth: Int,
    val maxMoveTimeMs: Int
) {
    FAST("Fast (D12)", 12, 160),
    BALANCED("Balanced (D14)", 14, 280),
    DEEP("Deep (D16)", 16, 550)
}

data class GradeSummaryCounts(
    val best: Int = 0,
    val good: Int = 0,
    val inaccuracy: Int = 0,
    val mistake: Int = 0,
    val blunder: Int = 0
)

data class ReviewUiState(
    val platform: GamePlatform = GamePlatform.CHESS_COM,
    val usernameInput: String = "",
    val savedChessComUser: String = "",
    val savedLichessUser: String = "",
    val isFetching: Boolean = false,
    val fetchedCountSoFar: Int = 0,
    val fetchError: String? = null,
    val fetchStatus: String? = null,
    val selectedGame: SavedGameEntity? = null,
    val parsedGame: ParsedPgnGame? = null,
    val analyzedMoves: List<AnalyzedMove> = emptyList(),
    val currentPly: Int = 0, // 0 = initial board, 1..N = after move[ply-1]
    val whiteAtBottom: Boolean = true,
    val showBestArrow: Boolean = true,
    val depthPreset: AnalysisDepthPreset = AnalysisDepthPreset.BALANCED,
    val isAnalyzing: Boolean = false,
    val analysisProgress: Int = 0,
    val analysisTotal: Int = 0,
    val analysisError: String? = null,
    val isEngineAvailable: Boolean = true,
    // Interactive "what-if" exploration branch
    val isExploring: Boolean = false,
    val exploreBoard: BoardState? = null,
    val exploreLastMove: Move? = null,
    val exploreScore: EngineScore? = null,
    val exploreBestMove: Move? = null,
    val exploreBestSan: String? = null,
    val isEvaluatingExplore: Boolean = false
)

class GameReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("review_prefs", Context.MODE_PRIVATE)
    private val savedGameDao = UserProgressDb.getInstance(application).savedGameDao()
    private val settingsRepo = SettingsRepository(application)
    private val stockfish = StockfishEngine(application)
    private val soundPlayer = SoundPlayer()
    private val hapticEngine = HapticEngine(application)

    private val settings: StateFlow<UserSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val savedGames: StateFlow<List<SavedGameEntity>> = savedGameDao.observeSavedGames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val initialPlatform = prefs.getString("last_platform", null)
        ?.let { runCatching { GamePlatform.valueOf(it) }.getOrNull() }
        ?: GamePlatform.CHESS_COM
    private val initialChessComUser = prefs.getString("user_chess_com", "") ?: ""
    private val initialLichessUser = prefs.getString("user_lichess", "") ?: ""

    private val _uiState = MutableStateFlow(
        ReviewUiState(
            platform = initialPlatform,
            usernameInput = if (initialPlatform == GamePlatform.CHESS_COM) initialChessComUser else initialLichessUser,
            savedChessComUser = initialChessComUser,
            savedLichessUser = initialLichessUser,
            isEngineAvailable = stockfish.isBinaryAvailable()
        )
    )
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    private var analysisJob: Job? = null
    private var exploreJob: Job? = null

    fun setPlatform(platform: GamePlatform) {
        prefs.edit().putString("last_platform", platform.name).apply()
        val remembered = if (platform == GamePlatform.CHESS_COM) {
            _uiState.value.savedChessComUser
        } else {
            _uiState.value.savedLichessUser
        }
        _uiState.update {
            it.copy(
                platform = platform,
                usernameInput = remembered,
                fetchError = null,
                fetchStatus = null
            )
        }
    }

    fun setUsernameInput(username: String) {
        _uiState.update { it.copy(usernameInput = username, fetchError = null) }
    }

    fun setDepthPreset(preset: AnalysisDepthPreset) {
        _uiState.update { it.copy(depthPreset = preset) }
    }

    fun toggleBestArrow() {
        _uiState.update { it.copy(showBestArrow = !it.showBestArrow) }
    }

    fun flipBoard() {
        _uiState.update { it.copy(whiteAtBottom = !it.whiteAtBottom) }
    }

    fun fetchGames() {
        val state = _uiState.value
        val user = state.usernameInput.trim()
        if (user.isEmpty()) {
            _uiState.update { it.copy(fetchError = "Enter a username first.") }
            return
        }

        val userKey = if (state.platform == GamePlatform.CHESS_COM) "user_chess_com" else "user_lichess"
        prefs.edit()
            .putString("last_platform", state.platform.name)
            .putString(userKey, user)
            .apply()

        _uiState.update {
            if (state.platform == GamePlatform.CHESS_COM) {
                it.copy(savedChessComUser = user)
            } else {
                it.copy(savedLichessUser = user)
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFetching = true,
                    fetchedCountSoFar = 0,
                    fetchError = null,
                    fetchStatus = null
                )
            }
            val (syncedCount, errMsg) = syncAccount(state.platform, user)
            if (errMsg != null) {
                _uiState.update { it.copy(isFetching = false, fetchError = errMsg) }
            } else {
                val statusMsg = if (syncedCount == 0) {
                    "Up to date — latest $MAX_CACHED_GAMES games already cached."
                } else {
                    "Added $syncedCount game(s) for $user (keeping latest $MAX_CACHED_GAMES)."
                }
                _uiState.update { it.copy(isFetching = false, fetchStatus = statusMsg) }
            }
        }
    }

    /**
     * Refreshes new games from all remembered accounts (Chess.com and/or Lichess),
     * keeping only the latest 100 games combined across platforms.
     */
    fun refreshNewGames() {
        val state = _uiState.value
        if (state.isFetching) return

        val accounts = buildList {
            if (state.savedChessComUser.isNotBlank()) {
                add(GamePlatform.CHESS_COM to state.savedChessComUser.trim())
            }
            if (state.savedLichessUser.isNotBlank()) {
                add(GamePlatform.LICHESS to state.savedLichessUser.trim())
            }
            if (isEmpty() && state.usernameInput.isNotBlank()) {
                add(state.platform to state.usernameInput.trim())
            }
        }

        if (accounts.isEmpty()) {
            _uiState.update { it.copy(fetchError = "Enter a username and fetch games first.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isFetching = true,
                    fetchedCountSoFar = 0,
                    fetchError = null,
                    fetchStatus = null
                )
            }
            var totalNew = 0
            var firstError: String? = null
            for ((platform, user) in accounts) {
                val (added, err) = syncAccount(platform, user)
                totalNew += added
                if (err != null && firstError == null) {
                    firstError = err
                }
            }
            if (firstError != null && totalNew == 0) {
                _uiState.update { it.copy(isFetching = false, fetchError = firstError) }
            } else {
                val statusMsg = if (totalNew == 0) {
                    "Up to date — no new games found."
                } else {
                    "Refreshed: $totalNew new game(s) added (keeping latest $MAX_CACHED_GAMES)."
                }
                _uiState.update { it.copy(isFetching = false, fetchStatus = statusMsg) }
            }
        }
    }

    private suspend fun syncAccount(platform: GamePlatform, user: String): Pair<Int, String?> {
        val archivesPrefKey = "archives_${user.lowercase()}"
        val cachedPastArchives = prefs.getStringSet(archivesPrefKey, emptySet()) ?: emptySet()
        val latestMs = savedGameDao.getLatestPlayedAt(platform.name, user) ?: 0L

        var syncedNew = 0
        val result = GameApiClient.fetchAllAvailableGames(
            platform = platform,
            username = user,
            cachedPastArchives = cachedPastArchives,
            latestTimestampMs = latestMs,
            maxGames = MAX_CACHED_GAMES,
            onBatchReady = { batch ->
                val entities = batch.map { g ->
                    SavedGameEntity(
                        gameId = g.gameId,
                        platform = g.platform.name,
                        queriedUsername = g.queriedUsername,
                        whiteName = g.whiteName,
                        blackName = g.blackName,
                        whiteElo = g.whiteElo,
                        blackElo = g.blackElo,
                        result = g.result,
                        timeClass = g.timeClass,
                        playedAtMs = g.playedAtMs,
                        opening = g.opening,
                        pgn = g.pgn
                    )
                }
                savedGameDao.insertNewGames(entities)
                syncedNew += entities.size
                _uiState.update { it.copy(fetchedCountSoFar = it.fetchedCountSoFar + entities.size) }
            }
        )

        return when (result) {
            is FetchGamesResult.Error -> 0 to result.message
            is FetchGamesResult.Success -> {
                if (result.completedArchiveUrls.isNotEmpty()) {
                    val merged = cachedPastArchives + result.completedArchiveUrls
                    prefs.edit().putStringSet(archivesPrefKey, merged).apply()
                }
                savedGameDao.trimToLatest(MAX_CACHED_GAMES)
                syncedNew to null
            }
        }
    }

    fun importCustomPgn(pgn: String) {
        val trimmed = pgn.trim()
        if (trimmed.isEmpty()) return
        val parsed = PgnParser.parse(trimmed)
        if (parsed.moves.isEmpty()) {
            _uiState.update { it.copy(fetchError = "Could not parse moves from that PGN.") }
            return
        }
        val id = "pgn_${System.currentTimeMillis()}"
        val entity = SavedGameEntity(
            gameId = id,
            platform = "PGN",
            queriedUsername = "",
            whiteName = parsed.headers["White"] ?: "White",
            blackName = parsed.headers["Black"] ?: "Black",
            whiteElo = parsed.headers["WhiteElo"]?.toIntOrNull() ?: 0,
            blackElo = parsed.headers["BlackElo"]?.toIntOrNull() ?: 0,
            result = parsed.headers["Result"] ?: "*",
            timeClass = parsed.headers["TimeControl"] ?: "custom",
            playedAtMs = System.currentTimeMillis(),
            opening = parsed.headers["Opening"] ?: parsed.headers["ECO"] ?: "",
            pgn = trimmed
        )
        viewModelScope.launch {
            savedGameDao.upsertGame(entity)
            savedGameDao.trimToLatest(MAX_CACHED_GAMES)
            openGame(entity)
        }
    }

    companion object {
        const val MAX_CACHED_GAMES = 100
    }

    fun deleteGame(gameId: String) {
        viewModelScope.launch {
            savedGameDao.deleteGame(gameId)
            if (_uiState.value.selectedGame?.gameId == gameId) {
                closeGame()
            }
        }
    }

    fun openGame(game: SavedGameEntity) {
        cancelAnalysis()
        val parsed = PgnParser.parse(game.pgn)
        val cachedMoves = if (game.analyzed) AnalysisJsonCodec.decode(game.analysisJson) else emptyList()
        val userPlayedBlack = game.queriedUsername.isNotBlank() &&
            game.blackName.equals(game.queriedUsername, ignoreCase = true)

        _uiState.update {
            it.copy(
                selectedGame = game,
                parsedGame = parsed,
                analyzedMoves = cachedMoves,
                currentPly = 0,
                whiteAtBottom = !userPlayedBlack,
                isAnalyzing = false,
                analysisProgress = 0,
                analysisTotal = 0,
                analysisError = null,
                isExploring = false,
                exploreBoard = null,
                exploreLastMove = null,
                exploreScore = null,
                exploreBestMove = null,
                exploreBestSan = null
            )
        }
    }

    fun closeGame() {
        cancelAnalysis()
        exploreJob?.cancel()
        _uiState.update {
            it.copy(
                selectedGame = null,
                parsedGame = null,
                analyzedMoves = emptyList(),
                currentPly = 0,
                isExploring = false,
                exploreBoard = null
            )
        }
    }

    fun runOfflineAnalysis() {
        val game = _uiState.value.selectedGame ?: return
        val parsed = _uiState.value.parsedGame ?: return
        if (!stockfish.isBinaryAvailable()) {
            _uiState.update {
                it.copy(analysisError = "Offline Stockfish binary is only available on ARM64 / ARMv7 devices.")
            }
            return
        }
        cancelAnalysis()
        val preset = _uiState.value.depthPreset

        analysisJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAnalyzing = true,
                    analysisError = null,
                    analysisProgress = 0,
                    analysisTotal = parsed.moves.size + 1
                )
            }
            runCatching {
                val result = stockfish.analyzeFullGame(
                    parsedGame = parsed,
                    depth = preset.depth,
                    maxMoveTimeMs = preset.maxMoveTimeMs
                ) { done, total ->
                    _uiState.update { st ->
                        st.copy(analysisProgress = done, analysisTotal = total)
                    }
                }
                val json = AnalysisJsonCodec.encode(result.moves)
                val updated = game.copy(
                    analyzed = true,
                    analysisDepth = preset.depth,
                    whiteAccuracy = result.whiteAccuracy,
                    blackAccuracy = result.blackAccuracy,
                    analysisJson = json
                )
                savedGameDao.upsertGame(updated)
                playSoundIfEnabled { soundPlayer.playSolve() }
                playHapticIfEnabled { hapticEngine.playDrillComplete() }
                _uiState.update {
                    it.copy(
                        selectedGame = updated,
                        analyzedMoves = result.moves,
                        isAnalyzing = false
                    )
                }
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            analysisError = err.message ?: "Engine analysis failed."
                        )
                    }
                }
            }
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        stockfish.stopSearch()
        _uiState.update { it.copy(isAnalyzing = false) }
    }

    fun goToPly(ply: Int) {
        val state = _uiState.value
        val parsed = state.parsedGame ?: return
        val clamped = ply.coerceIn(0, parsed.moves.size)
        val changed = clamped != state.currentPly || state.isExploring
        exploreJob?.cancel()

        if (changed && clamped > 0) {
            val gm = parsed.moves.getOrNull(clamped - 1)
            val analyzed = state.analyzedMoves.getOrNull(clamped - 1)
            if (gm != null) {
                val boardBefore = ChessEngine.parseFen(gm.fenBefore)
                val boardAfter = ChessEngine.parseFen(gm.fenAfter)
                playFeedbackForMove(boardBefore, gm.move, boardAfter, analyzed?.grade)
            }
        } else if (changed && clamped == 0) {
            playHapticIfEnabled { hapticEngine.playMove() }
        }

        _uiState.update {
            it.copy(
                currentPly = clamped,
                isExploring = false,
                exploreBoard = null,
                exploreLastMove = null,
                exploreScore = null,
                exploreBestMove = null,
                exploreBestSan = null,
                isEvaluatingExplore = false
            )
        }
    }

    fun stepPly(delta: Int) {
        goToPly(_uiState.value.currentPly + delta)
    }

    fun onBoardMove(move: Move) {
        val state = _uiState.value
        val parsed = state.parsedGame ?: return
        val baseBoard = if (state.isExploring && state.exploreBoard != null) {
            state.exploreBoard
        } else {
            boardAtGamePly(parsed, state.currentPly)
        }

        val nextBoard = ChessEngine.applyMove(baseBoard, move) ?: return
        playFeedbackForMove(baseBoard, move, nextBoard, grade = null)
        val nextFen = ChessEngine.toFen(nextBoard)

        _uiState.update {
            it.copy(
                isExploring = true,
                exploreBoard = nextBoard,
                exploreLastMove = move,
                exploreBestMove = null,
                exploreBestSan = null,
                isEvaluatingExplore = stockfish.isBinaryAvailable()
            )
        }

        if (!stockfish.isBinaryAvailable() || state.isAnalyzing) {
            _uiState.update { it.copy(isEvaluatingExplore = false) }
            return
        }

        exploreJob?.cancel()
        exploreJob = viewModelScope.launch {
            runCatching {
                val lines = stockfish.evaluatePosition(nextFen, depth = 13, multiPv = 1, maxMoveTimeMs = 240)
                val top = lines.firstOrNull()
                val bestM = top?.bestUci?.let { Move.fromUci(it) }
                val bestSan = bestM?.let { ChessEngine.toSan(nextBoard, it) }
                _uiState.update {
                    it.copy(
                        exploreScore = top?.score,
                        exploreBestMove = bestM,
                        exploreBestSan = bestSan,
                        isEvaluatingExplore = false
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isEvaluatingExplore = false) }
            }
        }
    }

    fun exitExploration() {
        exploreJob?.cancel()
        playHapticIfEnabled { hapticEngine.playMove() }
        _uiState.update {
            it.copy(
                isExploring = false,
                exploreBoard = null,
                exploreLastMove = null,
                exploreScore = null,
                exploreBestMove = null,
                exploreBestSan = null,
                isEvaluatingExplore = false
            )
        }
    }

    fun boardAtGamePly(parsed: ParsedPgnGame, ply: Int): BoardState {
        return if (ply <= 0 || parsed.moves.isEmpty()) {
            ChessEngine.parseFen(parsed.initialFen)
        } else {
            val idx = (ply - 1).coerceIn(0, parsed.moves.lastIndex)
            ChessEngine.parseFen(parsed.moves[idx].fenAfter)
        }
    }

    fun summarizeGrades(moves: List<AnalyzedMove>, color: PieceColor): GradeSummaryCounts {
        var be = 0; var gd = 0; var ina = 0; var mis = 0; var blu = 0
        for (m in moves) {
            if (m.moverColor != color) continue
            when (m.grade) {
                MoveGrade.BEST -> be++
                MoveGrade.GOOD -> gd++
                MoveGrade.INACCURACY -> ina++
                MoveGrade.MISTAKE -> mis++
                MoveGrade.BLUNDER -> blu++
            }
        }
        return GradeSummaryCounts(be, gd, ina, mis, blu)
    }

    private fun playFeedbackForMove(
        boardBefore: BoardState,
        move: Move,
        boardAfter: BoardState,
        grade: MoveGrade?
    ) {
        val isCapture = boardBefore.pieceAt(move.to) != null ||
            (boardBefore.pieceAt(move.from)?.type == PieceType.PAWN && move.to == boardBefore.enPassantTarget)
        val isCheck = ChessEngine.isInCheck(boardAfter)

        when {
            grade == MoveGrade.BLUNDER -> {
                playSoundIfEnabled { soundPlayer.playError() }
                playHapticIfEnabled { hapticEngine.playWrong() }
            }
            isCheck -> {
                playSoundIfEnabled { soundPlayer.playCheck() }
                playHapticIfEnabled { hapticEngine.playCapture() }
            }
            isCapture -> {
                playSoundIfEnabled { soundPlayer.playCapture() }
                playHapticIfEnabled { hapticEngine.playCapture() }
            }
            else -> {
                playSoundIfEnabled { soundPlayer.playMove() }
                playHapticIfEnabled { hapticEngine.playMove() }
            }
        }
    }

    private inline fun playSoundIfEnabled(action: () -> Unit) {
        if (settings.value.soundEnabled) action()
    }

    private inline fun playHapticIfEnabled(action: () -> Unit) {
        if (settings.value.hapticsEnabled) action()
    }

    override fun onCleared() {
        cancelAnalysis()
        exploreJob?.cancel()
        stockfish.close()
        super.onCleared()
    }
}
