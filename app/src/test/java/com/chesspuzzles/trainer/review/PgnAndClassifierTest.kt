package com.chesspuzzles.trainer.review

import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.PgnParser
import com.chesspuzzles.trainer.chess.PieceColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnAndClassifierTest {

    @Test
    fun pgnParserHandlesHeadersCommentsVariationsCastlingAndPromotion() {
        val pgn = """
            [Event "Test Game"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 {King pawn} e5 (1... c5 2. Nf3) 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 1-0
        """.trimIndent()

        val parsed = PgnParser.parse(pgn)
        assertEquals("Alice", parsed.headers["White"])
        assertEquals("Bob", parsed.headers["Black"])
        assertEquals(10, parsed.moves.size)
        assertEquals("e4", parsed.moves[0].san)
        assertEquals("O-O", parsed.moves[8].san)
        assertEquals("e1g1", parsed.moves[8].uci)
        assertEquals("Be7", parsed.moves[9].san)
    }

    @Test
    fun pgnParserHandlesPromotionAndDisambiguation() {
        val validPgn = """
            [FEN "6k1/4P3/8/8/8/8/8/R3R1K1 w - - 0 1"]
            [SetUp "1"]

            1. e8=Q+ Kh7 2. Rad1 1-0
        """.trimIndent()
        val parsed = PgnParser.parse(validPgn)
        assertEquals(3, parsed.moves.size)
        assertEquals("e7e8q", parsed.moves[0].uci)
        assertEquals("a1d1", parsed.moves[2].uci)
    }

    @Test
    fun winPercentAndAccuracyBehaveCorrectly() {
        assertEquals(50.0, MoveClassifier.winPercentForWhite(EngineScore(0, null)), 0.01)
        assertEquals(100.0, MoveClassifier.winPercentForWhite(EngineScore(10_000, 2)), 0.01)
        assertEquals(0.0, MoveClassifier.winPercentForWhite(EngineScore(-10_000, -1)), 0.01)
        assertTrue(MoveClassifier.winPercentForWhite(EngineScore(300, null)) > 70.0)
        assertTrue(MoveClassifier.moveAccuracy(0.0) >= 99.0)
        assertTrue(MoveClassifier.moveAccuracy(35.0) < 30.0)
    }

    @Test
    fun classifiesBestGreatBrilliantAndBlunder() {
        val start = ChessEngine.parseFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        val e4 = Move.fromUci("e2e4")!!

        val (bestGrade, _, _) = MoveClassifier.classifyMove(
            boardBefore = start,
            playedMove = e4,
            moverColor = PieceColor.WHITE,
            topLineBefore = EvaluatedLine(EngineScore(30, null), "e2e4", listOf("e2e4")),
            secondLineBefore = null,
            evalAfter = EngineScore(30, null)
        )
        assertEquals(MoveGrade.BEST, bestGrade)

        val (goodGrade, _, _) = MoveClassifier.classifyMove(
            boardBefore = start,
            playedMove = e4,
            moverColor = PieceColor.WHITE,
            topLineBefore = EvaluatedLine(EngineScore(40, null), "d2d4", listOf("d2d4")),
            secondLineBefore = null,
            evalAfter = EngineScore(20, null)
        )
        assertEquals(MoveGrade.GOOD, goodGrade)

        val (inaccuracyGrade, _, _) = MoveClassifier.classifyMove(
            boardBefore = start,
            playedMove = e4,
            moverColor = PieceColor.WHITE,
            topLineBefore = EvaluatedLine(EngineScore(100, null), "d2d4", listOf("d2d4")),
            secondLineBefore = null,
            evalAfter = EngineScore(20, null)
        )
        assertEquals(MoveGrade.INACCURACY, inaccuracyGrade)

        val (blunderGrade, _, _) = MoveClassifier.classifyMove(
            boardBefore = start,
            playedMove = e4,
            moverColor = PieceColor.WHITE,
            topLineBefore = EvaluatedLine(EngineScore(300, null), "d2d4", listOf("d2d4")),
            secondLineBefore = null,
            evalAfter = EngineScore(-400, null)
        )
        assertEquals(MoveGrade.BLUNDER, blunderGrade)
    }

    @Test
    fun analysisJsonCodecRoundTripsCleanly() {
        val sample = listOf(
            AnalyzedMove(
                ply = 1,
                moverColor = PieceColor.WHITE,
                san = "e4",
                uci = "e2e4",
                fenBefore = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                fenAfter = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
                evalBefore = EngineScore(25, null),
                evalAfter = EngineScore(22, null),
                bestMoveUci = "e2e4",
                bestMoveSan = "e4",
                pvUci = listOf("e2e4", "e7e5"),
                grade = MoveGrade.BEST,
                winPercentAfterForMover = 52.0,
                winLoss = 0.2,
                accuracy = 99.1
            )
        )
        val encoded = AnalysisJsonCodec.encode(sample)
        val decoded = AnalysisJsonCodec.decode(encoded)
        assertEquals(sample, decoded)
    }
}
