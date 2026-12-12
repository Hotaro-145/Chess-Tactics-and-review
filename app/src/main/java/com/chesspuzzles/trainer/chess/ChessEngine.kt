package com.chesspuzzles.trainer.chess

object ChessEngine {

    private val knightDeltas = arrayOf(
        -2 to -1, -2 to 1, -1 to -2, -1 to 2,
        1 to -2, 1 to 2, 2 to -1, 2 to 1
    )

    private val bishopDirs = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    private val rookDirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val kingDirs = arrayOf(
        -1 to -1, -1 to 0, -1 to 1,
        0 to -1, 0 to 1,
        1 to -1, 1 to 0, 1 to 1
    )

    fun parseFen(fen: String): BoardState {
        val parts = fen.trim().split(Regex("\\s+"))
        require(parts.size >= 4) { "Invalid FEN: $fen" }

        val board = MutableList<Piece?>(64) { null }
        val ranks = parts[0].split('/')
        require(ranks.size == 8) { "Invalid FEN board ranks: $fen" }

        for (row in 0 until 8) {
            var file = 0
            for (ch in ranks[row]) {
                if (ch.isDigit()) {
                    file += ch.digitToInt()
                } else {
                    val type = PieceType.fromFenChar(ch)
                        ?: throw IllegalArgumentException("Invalid FEN piece char '$ch' in $fen")
                    val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
                    val sq = Square((row shl 3) or file)
                    board[sq.index] = Piece(color, type)
                    file++
                }
            }
            require(file == 8) { "Invalid FEN rank width in row $row: $fen" }
        }

        val sideToMove = if (parts[1] == "b") PieceColor.BLACK else PieceColor.WHITE
        val castling = CastlingRights.fromFen(parts[2])
        val enPassant = if (parts[3] == "-") null else Square.fromAlgebraic(parts[3])
        val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val fullMove = parts.getOrNull(5)?.toIntOrNull() ?: 1

        return BoardState(
            squares = board,
            sideToMove = sideToMove,
            castling = castling,
            enPassantTarget = enPassant,
            halfMoveClock = halfMove,
            fullMoveNumber = fullMove
        )
    }

    fun toFen(state: BoardState): String = buildString {
        for (row in 0 until 8) {
            var empty = 0
            for (file in 0 until 8) {
                val piece = state.squares[(row shl 3) or file]
                if (piece == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    append(piece.fenChar)
                }
            }
            if (empty > 0) append(empty)
            if (row < 7) append('/')
        }
        append(' ')
        append(if (state.sideToMove == PieceColor.WHITE) 'w' else 'b')
        append(' ')
        append(state.castling.toFen())
        append(' ')
        append(state.enPassantTarget?.toAlgebraic() ?: "-")
        append(' ')
        append(state.halfMoveClock)
        append(' ')
        append(state.fullMoveNumber)
    }

    fun legalMoves(state: BoardState): List<Move> {
        val pseudo = generatePseudoLegalMoves(state)
        val us = state.sideToMove
        val legal = ArrayList<Move>(pseudo.size)
        for (move in pseudo) {
            val next = applyMoveUnchecked(state, move)
            val kingSq = next.findKing(us) ?: continue
            if (!isSquareAttacked(next, kingSq, us.opposite())) {
                legal.add(move)
            }
        }
        return legal
    }

    fun legalMovesFrom(state: BoardState, from: Square): List<Move> {
        val piece = state.pieceAt(from) ?: return emptyList()
        if (piece.color != state.sideToMove) return emptyList()
        return legalMoves(state).filter { it.from == from }
    }

    fun applyMove(state: BoardState, move: Move): BoardState? {
        val legal = legalMoves(state)
        val matched = legal.firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: return null
        return applyMoveUnchecked(state, matched)
    }

    fun applyUciMove(state: BoardState, uci: String): BoardState? {
        val move = Move.fromUci(uci) ?: return null
        return applyMove(state, move)
    }

    fun isInCheck(state: BoardState, color: PieceColor = state.sideToMove): Boolean {
        val kingSq = state.findKing(color) ?: return false
        return isSquareAttacked(state, kingSq, color.opposite())
    }

    fun gameStatus(state: BoardState): GameStatus {
        val hasMoves = legalMoves(state).isNotEmpty()
        val inCheck = isInCheck(state, state.sideToMove)
        return when {
            !hasMoves && inCheck -> GameStatus.CHECKMATE
            !hasMoves -> GameStatus.STALEMATE
            inCheck -> GameStatus.CHECK
            else -> GameStatus.IN_PROGRESS
        }
    }

    fun toSan(state: BoardState, move: Move): String {
        val piece = state.pieceAt(move.from) ?: return move.toUci()
        val next = applyMove(state, move) ?: return move.toUci()
        val status = gameStatus(next)
        val suffix = when (status) {
            GameStatus.CHECKMATE -> "#"
            GameStatus.CHECK -> "+"
            else -> ""
        }

        if (piece.type == PieceType.KING && kotlin.math.abs(move.to.file - move.from.file) == 2) {
            return (if (move.to.file == 6) "O-O" else "O-O-O") + suffix
        }

        val isEnPassantCapture = piece.type == PieceType.PAWN && move.to == state.enPassantTarget
        val isCapture = state.pieceAt(move.to) != null || isEnPassantCapture

        return buildString {
            if (piece.type == PieceType.PAWN) {
                if (isCapture) {
                    append('a' + move.from.file)
                    append('x')
                }
                append(move.to.toAlgebraic())
                if (move.promotion != null) {
                    append('=')
                    append(move.promotion.sanLetter)
                }
            } else {
                append(piece.type.sanLetter)
                val sameTypePeers = legalMoves(state).filter { other ->
                    other.from != move.from &&
                        other.to == move.to &&
                        state.pieceAt(other.from)?.type == piece.type
                }
                if (sameTypePeers.isNotEmpty()) {
                    val sameFile = sameTypePeers.any { it.from.file == move.from.file }
                    val sameRank = sameTypePeers.any { it.from.rank == move.from.rank }
                    if (!sameFile) {
                        append('a' + move.from.file)
                    } else if (!sameRank) {
                        append('1' + move.from.rank)
                    } else {
                        append(move.from.toAlgebraic())
                    }
                }
                if (isCapture) append('x')
                append(move.to.toAlgebraic())
            }
            append(suffix)
        }
    }

    fun isSquareAttacked(state: BoardState, target: Square, byColor: PieceColor): Boolean {
        val tf = target.file
        val tr = target.rank

        // Pawn attacks
        val pawnSourceRank = if (byColor == PieceColor.WHITE) tr - 1 else tr + 1
        if (pawnSourceRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = state.pieceAt(Square.of(pf, pawnSourceRank))
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for ((df, dr) in knightDeltas) {
            val nf = tf + df
            val nr = tr + dr
            if (nf in 0..7 && nr in 0..7) {
                val p = state.pieceAt(Square.of(nf, nr))
                if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for ((df, dr) in kingDirs) {
            val kf = tf + df
            val kr = tr + dr
            if (kf in 0..7 && kr in 0..7) {
                val p = state.pieceAt(Square.of(kf, kr))
                if (p != null && p.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // Bishop / Queen diagonal rays
        for ((df, dr) in bishopDirs) {
            var f = tf + df
            var r = tr + dr
            while (f in 0..7 && r in 0..7) {
                val p = state.pieceAt(Square.of(f, r))
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }

        // Rook / Queen orthogonal rays
        for ((df, dr) in rookDirs) {
            var f = tf + df
            var r = tr + dr
            while (f in 0..7 && r in 0..7) {
                val p = state.pieceAt(Square.of(f, r))
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                f += df
                r += dr
            }
        }

        return false
    }

    private fun generatePseudoLegalMoves(state: BoardState): List<Move> {
        val us = state.sideToMove
        val moves = ArrayList<Move>(48)

        for (idx in 0 until 64) {
            val piece = state.squares[idx] ?: continue
            if (piece.color != us) continue
            val from = Square(idx)
            when (piece.type) {
                PieceType.PAWN -> addPawnMoves(state, from, us, moves)
                PieceType.KNIGHT -> addStepMoves(state, from, us, knightDeltas, moves)
                PieceType.BISHOP -> addSlidingMoves(state, from, us, bishopDirs, moves)
                PieceType.ROOK -> addSlidingMoves(state, from, us, rookDirs, moves)
                PieceType.QUEEN -> {
                    addSlidingMoves(state, from, us, bishopDirs, moves)
                    addSlidingMoves(state, from, us, rookDirs, moves)
                }
                PieceType.KING -> {
                    addStepMoves(state, from, us, kingDirs, moves)
                    addCastlingMoves(state, from, us, moves)
                }
            }
        }
        return moves
    }

    private fun addPawnMoves(
        state: BoardState,
        from: Square,
        us: PieceColor,
        out: MutableList<Move>
    ) {
        val dir = if (us == PieceColor.WHITE) 1 else -1
        val startRank = if (us == PieceColor.WHITE) 1 else 6
        val promoRank = if (us == PieceColor.WHITE) 7 else 0
        val f = from.file
        val r = from.rank
        val nextR = r + dir

        if (nextR in 0..7) {
            val forward = Square.of(f, nextR)
            if (state.pieceAt(forward) == null) {
                addPawnStep(from, forward, nextR == promoRank, out)
                if (r == startRank) {
                    val doubleR = r + 2 * dir
                    val doubleSq = Square.of(f, doubleR)
                    if (state.pieceAt(doubleSq) == null) {
                        out.add(Move(from, doubleSq))
                    }
                }
            }

            for (df in intArrayOf(-1, 1)) {
                val cf = f + df
                if (cf in 0..7) {
                    val capSq = Square.of(cf, nextR)
                    val targetPiece = state.pieceAt(capSq)
                    if (targetPiece != null && targetPiece.color != us) {
                        addPawnStep(from, capSq, nextR == promoRank, out)
                    } else if (state.enPassantTarget == capSq) {
                        out.add(Move(from, capSq))
                    }
                }
            }
        }
    }

    private fun addPawnStep(from: Square, to: Square, isPromotion: Boolean, out: MutableList<Move>) {
        if (isPromotion) {
            out.add(Move(from, to, PieceType.QUEEN))
            out.add(Move(from, to, PieceType.ROOK))
            out.add(Move(from, to, PieceType.BISHOP))
            out.add(Move(from, to, PieceType.KNIGHT))
        } else {
            out.add(Move(from, to))
        }
    }

    private fun addStepMoves(
        state: BoardState,
        from: Square,
        us: PieceColor,
        deltas: Array<Pair<Int, Int>>,
        out: MutableList<Move>
    ) {
        for ((df, dr) in deltas) {
            val nf = from.file + df
            val nr = from.rank + dr
            if (nf in 0..7 && nr in 0..7) {
                val to = Square.of(nf, nr)
                val target = state.pieceAt(to)
                if (target == null || target.color != us) {
                    out.add(Move(from, to))
                }
            }
        }
    }

    private fun addSlidingMoves(
        state: BoardState,
        from: Square,
        us: PieceColor,
        dirs: Array<Pair<Int, Int>>,
        out: MutableList<Move>
    ) {
        for ((df, dr) in dirs) {
            var f = from.file + df
            var r = from.rank + dr
            while (f in 0..7 && r in 0..7) {
                val to = Square.of(f, r)
                val target = state.pieceAt(to)
                if (target == null) {
                    out.add(Move(from, to))
                } else {
                    if (target.color != us) {
                        out.add(Move(from, to))
                    }
                    break
                }
                f += df
                r += dr
            }
        }
    }

    private fun addCastlingMoves(
        state: BoardState,
        from: Square,
        us: PieceColor,
        out: MutableList<Move>
    ) {
        val homeRank = if (us == PieceColor.WHITE) 0 else 7
        if (from != Square.of(4, homeRank)) return
        val them = us.opposite()
        if (isSquareAttacked(state, from, them)) return

        val canKingSide = if (us == PieceColor.WHITE) state.castling.whiteKingSide else state.castling.blackKingSide
        if (canKingSide) {
            val fSq = Square.of(5, homeRank)
            val gSq = Square.of(6, homeRank)
            val rookSq = Square.of(7, homeRank)
            val rook = state.pieceAt(rookSq)
            if (rook?.type == PieceType.ROOK && rook.color == us &&
                state.pieceAt(fSq) == null && state.pieceAt(gSq) == null &&
                !isSquareAttacked(state, fSq, them) && !isSquareAttacked(state, gSq, them)
            ) {
                out.add(Move(from, gSq))
            }
        }

        val canQueenSide = if (us == PieceColor.WHITE) state.castling.whiteQueenSide else state.castling.blackQueenSide
        if (canQueenSide) {
            val dSq = Square.of(3, homeRank)
            val cSq = Square.of(2, homeRank)
            val bSq = Square.of(1, homeRank)
            val rookSq = Square.of(0, homeRank)
            val rook = state.pieceAt(rookSq)
            if (rook?.type == PieceType.ROOK && rook.color == us &&
                state.pieceAt(dSq) == null && state.pieceAt(cSq) == null && state.pieceAt(bSq) == null &&
                !isSquareAttacked(state, dSq, them) && !isSquareAttacked(state, cSq, them)
            ) {
                out.add(Move(from, cSq))
            }
        }
    }

    private fun applyMoveUnchecked(state: BoardState, move: Move): BoardState {
        val board = state.squares.toMutableList()
        val moving = board[move.from.index]
            ?: throw IllegalStateException("No piece at ${move.from.toAlgebraic()}")
        val captured = board[move.to.index]

        var isEnPassant = false
        if (moving.type == PieceType.PAWN && move.to == state.enPassantTarget) {
            isEnPassant = true
            val capturedPawnSq = Square.of(move.to.file, move.from.rank)
            board[capturedPawnSq.index] = null
        }

        board[move.from.index] = null
        board[move.to.index] = if (move.promotion != null) {
            Piece(moving.color, move.promotion)
        } else {
            moving
        }

        // Castling rook move
        if (moving.type == PieceType.KING && kotlin.math.abs(move.to.file - move.from.file) == 2) {
            val rank = move.from.rank
            if (move.to.file == 6) {
                val rookFrom = Square.of(7, rank)
                val rookTo = Square.of(5, rank)
                board[rookTo.index] = board[rookFrom.index]
                board[rookFrom.index] = null
            } else if (move.to.file == 2) {
                val rookFrom = Square.of(0, rank)
                val rookTo = Square.of(3, rank)
                board[rookTo.index] = board[rookFrom.index]
                board[rookFrom.index] = null
            }
        }

        // Update castling rights
        var cr = state.castling
        if (moving.type == PieceType.KING) {
            cr = if (moving.color == PieceColor.WHITE) {
                cr.copy(whiteKingSide = false, whiteQueenSide = false)
            } else {
                cr.copy(blackKingSide = false, blackQueenSide = false)
            }
        }
        if (moving.type == PieceType.ROOK) {
            cr = revokeRookRight(cr, move.from)
        }
        if (captured?.type == PieceType.ROOK) {
            cr = revokeRookRight(cr, move.to)
        }

        // En passant square
        val newEnPassant = if (
            moving.type == PieceType.PAWN &&
            kotlin.math.abs(move.to.rank - move.from.rank) == 2
        ) {
            Square.of(move.from.file, (move.from.rank + move.to.rank) / 2)
        } else {
            null
        }

        val resetClock = moving.type == PieceType.PAWN || captured != null || isEnPassant
        val nextHalf = if (resetClock) 0 else state.halfMoveClock + 1
        val nextFull = if (state.sideToMove == PieceColor.BLACK) state.fullMoveNumber + 1 else state.fullMoveNumber

        return BoardState(
            squares = board,
            sideToMove = state.sideToMove.opposite(),
            castling = cr,
            enPassantTarget = newEnPassant,
            halfMoveClock = nextHalf,
            fullMoveNumber = nextFull
        )
    }

    private fun revokeRookRight(cr: CastlingRights, sq: Square): CastlingRights = when (sq) {
        Square.of(7, 0) -> cr.copy(whiteKingSide = false)
        Square.of(0, 0) -> cr.copy(whiteQueenSide = false)
        Square.of(7, 7) -> cr.copy(blackKingSide = false)
        Square.of(0, 7) -> cr.copy(blackQueenSide = false)
        else -> cr
    }
}
