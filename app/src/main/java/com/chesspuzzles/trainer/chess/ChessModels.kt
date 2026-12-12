package com.chesspuzzles.trainer.chess

enum class PieceColor {
    WHITE,
    BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val fenChar: Char, val uciPromoChar: Char?, val sanLetter: String) {
    PAWN('p', null, ""),
    KNIGHT('n', 'n', "N"),
    BISHOP('b', 'b', "B"),
    ROOK('r', 'r', "R"),
    QUEEN('q', 'q', "Q"),
    KING('k', null, "K");

    companion object {
        fun fromFenChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> null
        }

        fun fromPromoChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

data class Piece(
    val color: PieceColor,
    val type: PieceType
) {
    val fenChar: Char
        get() = if (color == PieceColor.WHITE) type.fenChar.uppercaseChar() else type.fenChar
}

/**
 * Square index 0..63 where 0 = a8, 7 = h8, 56 = a1, 63 = h1 (FEN rank-major order).
 */
@JvmInline
value class Square(val index: Int) {
    val file: Int get() = index and 7 // 0 = a .. 7 = h
    val rank: Int get() = 7 - (index ushr 3) // 0 = rank 1 .. 7 = rank 8
    val rowFromTop: Int get() = index ushr 3 // 0 = rank 8 .. 7 = rank 1

    fun toAlgebraic(): String {
        val fileChar = ('a' + file)
        val rankChar = ('1' + rank)
        return "$fileChar$rankChar"
    }

    companion object {
        fun of(file: Int, rank: Int): Square = Square(((7 - rank) shl 3) or file)

        fun fromAlgebraic(alg: String): Square? {
            if (alg.length != 2) return null
            val f = alg[0] - 'a'
            val r = alg[1] - '1'
            if (f !in 0..7 || r !in 0..7) return null
            return of(f, r)
        }
    }
}

data class Move(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null
) {
    fun toUci(): String = buildString {
        append(from.toAlgebraic())
        append(to.toAlgebraic())
        if (promotion?.uciPromoChar != null) {
            append(promotion.uciPromoChar)
        }
    }

    companion object {
        fun fromUci(uci: String): Move? {
            if (uci.length < 4) return null
            val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
            val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
            val promo = if (uci.length >= 5) PieceType.fromPromoChar(uci[4]) else null
            return Move(from, to, promo)
        }
    }
}

data class CastlingRights(
    val whiteKingSide: Boolean = false,
    val whiteQueenSide: Boolean = false,
    val blackKingSide: Boolean = false,
    val blackQueenSide: Boolean = false
) {
    fun toFen(): String = buildString {
        if (whiteKingSide) append('K')
        if (whiteQueenSide) append('Q')
        if (blackKingSide) append('k')
        if (blackQueenSide) append('q')
        if (isEmpty()) append('-')
    }

    companion object {
        fun fromFen(s: String): CastlingRights {
            if (s == "-") return CastlingRights()
            return CastlingRights(
                whiteKingSide = 'K' in s,
                whiteQueenSide = 'Q' in s,
                blackKingSide = 'k' in s,
                blackQueenSide = 'q' in s
            )
        }
    }
}

data class BoardState(
    val squares: List<Piece?>, // size 64
    val sideToMove: PieceColor,
    val castling: CastlingRights,
    val enPassantTarget: Square?,
    val halfMoveClock: Int,
    val fullMoveNumber: Int
) {
    fun pieceAt(square: Square): Piece? = squares[square.index]

    fun findKing(color: PieceColor): Square? {
        for (i in 0 until 64) {
            val p = squares[i]
            if (p != null && p.color == color && p.type == PieceType.KING) {
                return Square(i)
            }
        }
        return null
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE,
    STALEMATE
}
