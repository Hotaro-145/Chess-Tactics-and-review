package com.chesspuzzles.trainer.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleSessionTest {

    @Test
    fun lichessSamplePuzzleSolvesCleanly() {
        // Real sample from database.lichess.org (#00sHx)
        val session = PuzzleSession(
            initialFen = "q3k1nr/1pp1nQpp/3p4/1P2p3/4P3/B1PP1b2/B5PP/5K2 b k - 0 17",
            solutionUciMoves = listOf("e8d7", "a2e6", "d7d8", "f7f8")
        )
        assertEquals(PieceColor.WHITE, session.playerColor)

        val setup = session.applySetupMove()
        assertEquals("e8d7", setup.toUci())
        assertEquals(PuzzlePlayStatus.PLAYER_TURN, session.status)

        val firstEval = session.submitPlayerMove(Move.fromUci("a2e6")!!)
        assertTrue(firstEval is MoveEvaluation.CorrectContinue)
        assertEquals(PuzzlePlayStatus.AWAITING_OPPONENT_REPLY, session.status)

        val reply = session.applyOpponentReply()
        assertEquals("d7d8", reply?.toUci())
        assertEquals(PuzzlePlayStatus.PLAYER_TURN, session.status)

        val secondEval = session.submitPlayerMove(Move.fromUci("f7f8")!!)
        assertTrue(secondEval is MoveEvaluation.Solved)
        assertTrue((secondEval as MoveEvaluation.Solved).cleanFirstTry)
        assertEquals(PuzzlePlayStatus.SOLVED, session.status)
    }

    @Test
    fun alternativeCheckmateInOneIsAccepted() {
        // After ...Kh8, both Qb8# and Ra8# are back-rank checkmates in 1
        val doubleMate = PuzzleSession(
            initialFen = "6k1/5ppp/8/8/8/8/R6Q/6K1 b - - 0 1",
            solutionUciMoves = listOf("g8h8", "h2b8")
        )
        doubleMate.applySetupMove()
        val altMate = doubleMate.submitPlayerMove(Move.fromUci("a2a8")!!)
        assertTrue(altMate is MoveEvaluation.Solved)
    }

    @Test
    fun wrongMoveMarksMistakeWithoutAdvancingPly() {
        val session = PuzzleSession(
            initialFen = "q3k1nr/1pp1nQpp/3p4/1P2p3/4P3/B1PP1b2/B5PP/5K2 b k - 0 17",
            solutionUciMoves = listOf("e8d7", "a2e6", "d7d8", "f7f8")
        )
        session.applySetupMove()

        val wrong = session.submitPlayerMove(Move.fromUci("f7g7")!!)
        assertTrue(wrong is MoveEvaluation.Wrong)
        assertEquals(PuzzlePlayStatus.PLAYER_TURN, session.status)
        assertTrue(session.hadMistake)

        session.submitPlayerMove(Move.fromUci("a2e6")!!)
        session.applyOpponentReply()
        val finalEval = session.submitPlayerMove(Move.fromUci("f7f8")!!)
        assertTrue(finalEval is MoveEvaluation.Solved)
        assertEquals(false, (finalEval as MoveEvaluation.Solved).cleanFirstTry)
    }

    @Test
    fun blackToPlaySetsPlayerColorToBlack() {
        // Real sample from database.lichess.org (#00sJ9): FEN has 'w', so White plays e3g3 setup and Black solves!
        val session = PuzzleSession(
            initialFen = "r3r1k1/p4ppp/2p2n2/1p6/3P1qb1/2NQR3/PPB2PP1/R1B3K1 w - - 5 18",
            solutionUciMoves = listOf("e3g3", "e8e1", "g1h2", "e1c1")
        )
        assertEquals(PieceColor.BLACK, session.playerColor)
        session.applySetupMove()
        assertEquals(PieceColor.BLACK, session.boardState.sideToMove)
    }
}
