package com.chesspuzzles.trainer.review

import com.chesspuzzles.trainer.chess.BoardState
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PieceType
import kotlin.math.exp
import kotlin.math.max

enum class MoveGrade(
    val label: String,
    val badge: String
) {
    BEST("Best", "★"),
    GOOD("Good", "✓"),
    INACCURACY("Inaccuracy", "?!"),
    MISTAKE("Mistake", "?"),
    BLUNDER("Blunder", "??")
}

data class EngineScore(
    val cpWhite: Int,       // Centipawns from White's perspective (+ = White better)
    val mateWhite: Int?     // Mate in N from White's perspective (+ = White mates, - = Black mates)
) {
    fun formatShort(): String = when {
        mateWhite != null -> if (mateWhite > 0) "M$mateWhite" else "-M${kotlin.math.abs(mateWhite)}"
        else -> {
            val pawns = cpWhite / 100.0
            if (pawns >= 0) "+%.1f".format(pawns) else "%.1f".format(pawns)
        }
    }
}

data class EvaluatedLine(
    val score: EngineScore,
    val bestUci: String?,
    val pvUci: List<String>
)

data class AnalyzedMove(
    val ply: Int,
    val moverColor: PieceColor,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val evalBefore: EngineScore,
    val evalAfter: EngineScore,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val pvUci: List<String>,
    val grade: MoveGrade,
    val winPercentAfterForMover: Double,
    val winLoss: Double,
    val accuracy: Double
)

object MoveClassifier {

    /**
     * Converts an engine score (from White's perspective) into White's expected Win % [0..100].
     */
    fun winPercentForWhite(score: EngineScore): Double {
        val mate = score.mateWhite
        if (mate != null) {
            return if (mate > 0) 100.0 else 0.0
        }
        val cp = score.cpWhite.coerceIn(-2000, 2000)
        return (50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * cp)) - 1.0))
            .coerceIn(0.0, 100.0)
    }

    fun winPercentFor(score: EngineScore, color: PieceColor): Double {
        val whiteWin = winPercentForWhite(score)
        return if (color == PieceColor.WHITE) whiteWin else (100.0 - whiteWin)
    }

    /**
     * Normalized eval bar fraction [0f..1f] where 1f = full White advantage, 0f = full Black advantage.
     */
    fun evalBarFractionWhite(score: EngineScore): Float =
        (winPercentForWhite(score) / 100.0).toFloat().coerceIn(0.04f, 0.96f)

    fun moveAccuracy(winLoss: Double): Double {
        val clamped = winLoss.coerceAtLeast(0.0)
        return (103.1668 * exp(-0.04354 * clamped) - 3.1669).coerceIn(0.0, 100.0)
    }

    fun decodeGrade(raw: String): MoveGrade = when (raw) {
        "BEST", "BRILLIANT", "GREAT" -> MoveGrade.BEST
        "GOOD", "EXCELLENT" -> MoveGrade.GOOD
        "INACCURACY" -> MoveGrade.INACCURACY
        "MISTAKE" -> MoveGrade.MISTAKE
        "BLUNDER" -> MoveGrade.BLUNDER
        else -> MoveGrade.GOOD
    }

    fun classifyMove(
        @Suppress("UNUSED_PARAMETER") boardBefore: BoardState,
        playedMove: Move,
        moverColor: PieceColor,
        topLineBefore: EvaluatedLine,
        @Suppress("UNUSED_PARAMETER") secondLineBefore: EvaluatedLine?,
        evalAfter: EngineScore
    ): Triple<MoveGrade, Double, Double> {
        val winBeforeBest = winPercentFor(topLineBefore.score, moverColor)
        val winAfter = winPercentFor(evalAfter, moverColor)
        val winLoss = max(0.0, winBeforeBest - winAfter)
        val accuracy = moveAccuracy(winLoss)

        val playedUci = playedMove.toUci()
        val isEngineTopMove = topLineBefore.bestUci == playedUci

        val grade = when {
            isEngineTopMove || winLoss <= 0.8 -> MoveGrade.BEST
            winLoss <= 4.5 -> MoveGrade.GOOD
            winLoss <= 10.0 -> MoveGrade.INACCURACY
            winLoss <= 20.0 -> MoveGrade.MISTAKE
            else -> MoveGrade.BLUNDER
        }
        return Triple(grade, winLoss, accuracy)
    }
}
