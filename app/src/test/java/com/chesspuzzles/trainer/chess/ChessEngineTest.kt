package com.chesspuzzles.trainer.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    private fun perft(state: BoardState, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = ChessEngine.legalMoves(state)
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (move in moves) {
            val next = ChessEngine.applyMove(state, move)!!
            nodes += perft(next, depth - 1)
        }
        return nodes
    }

    @Test
    fun startPositionPerftDepth1To3() {
        val start = ChessEngine.parseFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        assertEquals(20L, perft(start, 1))
        assertEquals(400L, perft(start, 2))
        assertEquals(8902L, perft(start, 3))
    }

    @Test
    fun fenRoundTripPreservesState() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        val parsed = ChessEngine.parseFen(fen)
        assertEquals(fen, ChessEngine.toFen(parsed))
        assertEquals(48L, perft(parsed, 1))
    }

    @Test
    fun enPassantCaptureRemovesCapturedPawn() {
        val state = ChessEngine.parseFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val epMove = Move.fromUci("e5d6")!!
        val next = ChessEngine.applyMove(state, epMove)
        assertNotNull(next)
        assertNull(next!!.pieceAt(Square.fromAlgebraic("d5")!!))
        assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), next.pieceAt(Square.fromAlgebraic("d6")!!))
    }

    @Test
    fun castlingForbiddenThroughAttackedSquare() {
        // Black rook on f8 attacks f1, preventing White O-O
        val state = ChessEngine.parseFen("5r2/8/8/8/8/8/8/4K2R w K - 0 1")
        val legal = ChessEngine.legalMoves(state).map { it.toUci() }
        assertTrue("e1g1" !in legal)
    }

    @Test
    fun promotionGeneratesAllFourPieceTypes() {
        val state = ChessEngine.parseFen("7k/4P3/8/8/8/8/8/4K3 w - - 0 1")
        val promoMoves = ChessEngine.legalMovesFrom(state, Square.fromAlgebraic("e7")!!)
        assertEquals(4, promoMoves.size)
        val sanQueen = ChessEngine.toSan(state, Move.fromUci("e7e8q")!!)
        assertTrue(sanQueen.startsWith("e8=Q"))
    }

    @Test
    fun detectsCheckmate() {
        val mateState = ChessEngine.parseFen("6k1/5ppp/8/8/8/8/8/R3K3 b - - 0 1")
        val next = ChessEngine.applyUciMove(
            ChessEngine.parseFen("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"),
            "a1a8"
        )!!
        assertEquals(GameStatus.CHECKMATE, ChessEngine.gameStatus(next))
    }
}
