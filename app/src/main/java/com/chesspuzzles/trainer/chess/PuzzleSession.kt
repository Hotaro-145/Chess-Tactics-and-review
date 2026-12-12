package com.chesspuzzles.trainer.chess

enum class PuzzlePlayStatus {
    AWAITING_SETUP,
    PLAYER_TURN,
    AWAITING_OPPONENT_REPLY,
    SOLVED,
    VIEWING_SOLUTION
}

data class PlayedPly(
    val move: Move,
    val san: String,
    val boardAfter: BoardState
)

sealed interface MoveEvaluation {
    data class CorrectContinue(val playedMove: Move, val pendingOpponentReply: Move?) : MoveEvaluation
    data class Solved(val playedMove: Move, val cleanFirstTry: Boolean) : MoveEvaluation
    data class Wrong(val attemptedMove: Move) : MoveEvaluation
    data object Illegal : MoveEvaluation
}

/**
 * Pure state machine managing a single Lichess puzzle lifecycle.
 * Lichess contract:
 *  - `fen` is the position BEFORE `solutionUciMoves[0]`.
 *  - `solutionUciMoves[0]` is the opponent's setup blunder move.
 *  - `solutionUciMoves[1], [3], ...` are the player's required moves.
 *  - `solutionUciMoves[2], [4], ...` are the opponent's forced replies.
 *  - Exception: If the expected move delivers checkmate, any legal move delivering
 *    checkmate is accepted as solving the puzzle.
 */
class PuzzleSession(
    val initialFen: String,
    val solutionUciMoves: List<String>
) {
    init {
        require(solutionUciMoves.size >= 2) {
            "Puzzle must contain at least setup move + 1 player move"
        }
    }

    private val initialBoard: BoardState = ChessEngine.parseFen(initialFen)
    val playerColor: PieceColor = initialBoard.sideToMove.opposite()

    var boardState: BoardState = initialBoard
        private set

    var currentPlyIndex: Int = 0
        private set

    var status: PuzzlePlayStatus = PuzzlePlayStatus.AWAITING_SETUP
        private set

    var hintLevel: Int = 0 // 0 = none, 1 = source square, 2 = full move
        private set

    var hadMistake: Boolean = false
        private set

    var usedHint: Boolean = false
        private set

    var lastMove: Move? = null
        private set

    val history = mutableListOf<PlayedPly>()

    /**
     * Applies the opponent's setup move (`solutionUciMoves[0]`).
     */
    fun applySetupMove(): Move {
        check(status == PuzzlePlayStatus.AWAITING_SETUP) { "Setup already applied" }
        val setupMove = Move.fromUci(solutionUciMoves[0])
            ?: throw IllegalStateException("Invalid setup UCI: ${solutionUciMoves[0]}")
        val san = ChessEngine.toSan(boardState, setupMove)
        val next = ChessEngine.applyMove(boardState, setupMove)
            ?: throw IllegalStateException("Illegal setup move: ${solutionUciMoves[0]}")
        boardState = next
        lastMove = setupMove
        history.add(PlayedPly(setupMove, san, next))
        currentPlyIndex = 1
        status = PuzzlePlayStatus.PLAYER_TURN
        return setupMove
    }

    fun submitPlayerMove(move: Move): MoveEvaluation {
        if (status != PuzzlePlayStatus.PLAYER_TURN) return MoveEvaluation.Illegal
        val nextBoard = ChessEngine.applyMove(boardState, move) ?: return MoveEvaluation.Illegal

        val expectedMove = Move.fromUci(solutionUciMoves[currentPlyIndex])
            ?: return MoveEvaluation.Illegal

        val isExactMatch = move == expectedMove
        val isAltMateInOne = !isExactMatch && isExpectedMoveCheckmate() &&
            ChessEngine.gameStatus(nextBoard) == GameStatus.CHECKMATE

        if (!isExactMatch && !isAltMateInOne) {
            hadMistake = true
            return MoveEvaluation.Wrong(move)
        }

        val san = ChessEngine.toSan(boardState, move)
        boardState = nextBoard
        lastMove = move
        history.add(PlayedPly(move, san, nextBoard))
        hintLevel = 0
        currentPlyIndex++

        return if (currentPlyIndex >= solutionUciMoves.size || isAltMateInOne) {
            status = PuzzlePlayStatus.SOLVED
            MoveEvaluation.Solved(move, cleanFirstTry = !hadMistake && !usedHint)
        } else {
            val reply = Move.fromUci(solutionUciMoves[currentPlyIndex])
            status = PuzzlePlayStatus.AWAITING_OPPONENT_REPLY
            MoveEvaluation.CorrectContinue(move, reply)
        }
    }

    fun applyOpponentReply(): Move? {
        if (status != PuzzlePlayStatus.AWAITING_OPPONENT_REPLY) return null
        val reply = Move.fromUci(solutionUciMoves[currentPlyIndex]) ?: return null
        val san = ChessEngine.toSan(boardState, reply)
        val nextBoard = ChessEngine.applyMove(boardState, reply) ?: return null
        boardState = nextBoard
        lastMove = reply
        history.add(PlayedPly(reply, san, nextBoard))
        currentPlyIndex++
        status = if (currentPlyIndex >= solutionUciMoves.size) {
            PuzzlePlayStatus.SOLVED
        } else {
            PuzzlePlayStatus.PLAYER_TURN
        }
        return reply
    }

    fun requestHint(): Pair<Square, Square?>? {
        if (status != PuzzlePlayStatus.PLAYER_TURN) return null
        val expected = Move.fromUci(solutionUciMoves[currentPlyIndex]) ?: return null
        usedHint = true
        if (hintLevel < 2) hintLevel++
        return if (hintLevel == 1) {
            expected.from to null
        } else {
            expected.from to expected.to
        }
    }

    fun revealSolutionStep(): Move? {
        if (status == PuzzlePlayStatus.AWAITING_SETUP) {
            applySetupMove()
        }
        if (currentPlyIndex >= solutionUciMoves.size) {
            status = PuzzlePlayStatus.VIEWING_SOLUTION
            return null
        }
        hadMistake = true
        val move = Move.fromUci(solutionUciMoves[currentPlyIndex]) ?: return null
        val san = ChessEngine.toSan(boardState, move)
        val nextBoard = ChessEngine.applyMove(boardState, move) ?: return null
        boardState = nextBoard
        lastMove = move
        history.add(PlayedPly(move, san, nextBoard))
        currentPlyIndex++
        if (currentPlyIndex >= solutionUciMoves.size) {
            status = PuzzlePlayStatus.VIEWING_SOLUTION
        } else {
            status = PuzzlePlayStatus.VIEWING_SOLUTION
        }
        return move
    }

    fun expectedHintMove(): Move? {
        if (currentPlyIndex >= solutionUciMoves.size) return null
        return Move.fromUci(solutionUciMoves[currentPlyIndex])
    }

    fun boardAtHistoryIndex(index: Int): Pair<BoardState, Move?> {
        if (index < 0) return initialBoard to null
        val clamped = index.coerceAtMost(history.lastIndex)
        if (clamped < 0) return initialBoard to null
        val ply = history[clamped]
        return ply.boardAfter to ply.move
    }

    private fun isExpectedMoveCheckmate(): Boolean {
        val expected = Move.fromUci(solutionUciMoves[currentPlyIndex]) ?: return false
        val expectedNext = ChessEngine.applyMove(boardState, expected) ?: return false
        return ChessEngine.gameStatus(expectedNext) == GameStatus.CHECKMATE
    }
}
