package com.chesspuzzles.trainer.chess

data class ParsedGameMove(
    val ply: Int,
    val move: Move,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val moverColor: PieceColor
)

data class ParsedPgnGame(
    val headers: Map<String, String>,
    val initialFen: String,
    val moves: List<ParsedGameMove>
)

object PgnParser {
    private const val STANDARD_START_FEN =
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private val headerRegex = Regex("""^\s*\[([A-Za-z0-9_]+)\s+"(.*)"\]\s*$""")
    private val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parse(pgn: String): ParsedPgnGame {
        val headers = LinkedHashMap<String, String>()
        val movetextLines = StringBuilder()

        for (line in pgn.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val match = headerRegex.matchEntire(trimmed)
            if (match != null) {
                headers[match.groupValues[1]] = match.groupValues[2].replace("\\\"", "\"")
            } else {
                movetextLines.append(' ').append(trimmed)
            }
        }

        val initialFen = headers["FEN"]?.takeIf { it.isNotBlank() } ?: STANDARD_START_FEN
        var state = ChessEngine.parseFen(initialFen)
        val tokens = tokenizeMovetext(movetextLines.toString())

        val parsedMoves = ArrayList<ParsedGameMove>(tokens.size)
        var ply = 1
        for (rawToken in tokens) {
            if (rawToken in resultTokens) break
            val move = resolveSanMove(state, rawToken) ?: break
            val fenBefore = ChessEngine.toFen(state)
            val moverColor = state.sideToMove
            val cleanSan = ChessEngine.toSan(state, move)
            val nextState = ChessEngine.applyMove(state, move) ?: break
            val fenAfter = ChessEngine.toFen(nextState)

            parsedMoves.add(
                ParsedGameMove(
                    ply = ply,
                    move = move,
                    san = cleanSan,
                    uci = move.toUci(),
                    fenBefore = fenBefore,
                    fenAfter = fenAfter,
                    moverColor = moverColor
                )
            )
            state = nextState
            ply++
        }

        return ParsedPgnGame(
            headers = headers,
            initialFen = initialFen,
            moves = parsedMoves
        )
    }

    private fun tokenizeMovetext(raw: String): List<String> {
        val tokens = ArrayList<String>()
        val sb = StringBuilder()
        var braceDepth = 0
        var parenDepth = 0
        var inLineComment = false

        fun flush() {
            if (sb.isEmpty()) return
            var tok = sb.toString().trim()
            sb.clear()
            if (tok.isEmpty()) return
            // Strip leading move numbers like "1." or "12..."
            val dotIdx = tok.lastIndexOf('.')
            if (dotIdx >= 0) {
                val prefix = tok.substring(0, dotIdx).replace(".", "")
                if (prefix.isEmpty() || prefix.all { it.isDigit() }) {
                    tok = tok.substring(dotIdx + 1)
                }
            }
            if (tok.isEmpty()) return
            if (tok.startsWith("$") && tok.drop(1).all { it.isDigit() }) return
            tokens.add(tok)
        }

        for (ch in raw) {
            if (inLineComment) {
                if (ch == '\n') inLineComment = false
                continue
            }
            when (ch) {
                '{' -> {
                    flush()
                    braceDepth++
                }
                '}' -> if (braceDepth > 0) braceDepth--
                '(' -> {
                    flush()
                    parenDepth++
                }
                ')' -> if (parenDepth > 0) parenDepth--
                ';' -> if (braceDepth == 0 && parenDepth == 0) {
                    flush()
                    inLineComment = true
                }
                else -> {
                    if (braceDepth == 0 && parenDepth == 0) {
                        if (ch.isWhitespace()) {
                            flush()
                        } else {
                            sb.append(ch)
                        }
                    }
                }
            }
        }
        flush()
        return tokens
    }

    private fun resolveSanMove(state: BoardState, rawSan: String): Move? {
        val san = rawSan
            .trimEnd('+', '#', '!', '?')
            .replace("0", "O")

        val legal = ChessEngine.legalMoves(state)
        if (san == "O-O" || san == "O-O-O") {
            val targetFile = if (san == "O-O") 6 else 2
            return legal.firstOrNull { m ->
                state.pieceAt(m.from)?.type == PieceType.KING &&
                    kotlin.math.abs(m.to.file - m.from.file) == 2 &&
                    m.to.file == targetFile
            }
        }

        // Fast exact SAN match if simple
        var body = san
        var promoType: PieceType? = null
        val eqIdx = body.indexOf('=')
        if (eqIdx >= 0 && eqIdx + 1 < body.length) {
            promoType = PieceType.fromPromoChar(body[eqIdx + 1])
            body = body.substring(0, eqIdx)
        } else if (body.length >= 3 && body.last().uppercaseChar() in charArrayOf('Q', 'R', 'B', 'N') && body[body.lastIndex - 1].isDigit()) {
            // Handle PGNs omitting '=' like e8Q
            promoType = PieceType.fromPromoChar(body.last())
            body = body.dropLast(1)
        }

        if (body.length < 2) return null
        val destSq = Square.fromAlgebraic(body.takeLast(2)) ?: return null
        val prefix = body.dropLast(2).replace("x", "")

        val pieceType: PieceType
        val disambig: String
        if (prefix.isNotEmpty() && prefix[0] in charArrayOf('K', 'Q', 'R', 'B', 'N')) {
            pieceType = when (prefix[0]) {
                'K' -> PieceType.KING
                'Q' -> PieceType.QUEEN
                'R' -> PieceType.ROOK
                'B' -> PieceType.BISHOP
                else -> PieceType.KNIGHT
            }
            disambig = prefix.drop(1)
        } else {
            pieceType = PieceType.PAWN
            disambig = prefix
        }

        val candidates = legal.filter { m ->
            val p = state.pieceAt(m.from) ?: return@filter false
            p.type == pieceType && m.to == destSq && m.promotion == promoType
        }
        if (candidates.size == 1) return candidates.first()

        var fileFilter: Int? = null
        var rankFilter: Int? = null
        for (ch in disambig) {
            if (ch in 'a'..'h') fileFilter = ch - 'a'
            if (ch in '1'..'8') rankFilter = ch - '1'
        }

        return candidates.firstOrNull { m ->
            (fileFilter == null || m.from.file == fileFilter) &&
                (rankFilter == null || m.from.rank == rankFilter)
        }
    }
}
