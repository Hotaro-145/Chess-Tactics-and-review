package com.chesspuzzles.trainer.review

import android.content.Context
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.ParsedPgnGame
import com.chesspuzzles.trainer.chess.PieceColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import kotlin.coroutines.coroutineContext

data class GameAnalysisResult(
    val moves: List<AnalyzedMove>,
    val whiteAccuracy: Double,
    val blackAccuracy: Double
)

class StockfishEngine(private val context: Context) {

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var reader: BufferedReader? = null

    fun isBinaryAvailable(): Boolean = resolveBinaryFile() != null

    private fun resolveBinaryFile(): File? {
        val nativeDir = context.applicationInfo.nativeLibraryDir ?: return null
        val file = File(nativeDir, "libstockfish.so")
        return if (file.exists() && file.canExecute()) file else null
    }

    private fun startIfNeeded(multiPv: Int = 2) {
        if (process?.isAlive == true) return
        val bin = resolveBinaryFile()
            ?: throw IllegalStateException("Stockfish engine binary is not available on this CPU architecture.")

        val proc = ProcessBuilder(bin.absolutePath)
            .redirectErrorStream(true)
            .start()

        val w = BufferedWriter(OutputStreamWriter(proc.outputStream))
        val r = BufferedReader(InputStreamReader(proc.inputStream))
        process = proc
        writer = w
        reader = r

        sendCommand("uci")
        waitForPrefix("uciok")
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 2)
        sendCommand("setoption name Threads value $threads")
        sendCommand("setoption name Hash value 32")
        sendCommand("setoption name MultiPV value $multiPv")
        sendCommand("isready")
        waitForPrefix("readyok")
    }

    suspend fun evaluatePosition(
        fen: String,
        depth: Int = 14,
        multiPv: Int = 2,
        maxMoveTimeMs: Int = 300
    ): List<EvaluatedLine> = withContext(Dispatchers.IO) {
        startIfNeeded(multiPv = multiPv)
        val board = ChessEngine.parseFen(fen)
        val sideToMove = board.sideToMove

        sendCommand("setoption name MultiPV value $multiPv")
        sendCommand("position fen $fen")
        sendCommand("go depth $depth movetime $maxMoveTimeMs")

        val linesByPv = LinkedHashMap<Int, EvaluatedLine>()
        val r = reader ?: return@withContext emptyList()

        while (true) {
            coroutineContext.ensureActive()
            val line = r.readLine() ?: break
            if (line.startsWith("info ") && " pv " in line && " score " in line) {
                parseInfoLine(line, sideToMove)?.let { (pvIdx, evalLine) ->
                    linesByPv[pvIdx] = evalLine
                }
            } else if (line.startsWith("bestmove")) {
                break
            }
        }

        (1..multiPv).mapNotNull { linesByPv[it] }
    }

    suspend fun analyzeFullGame(
        parsedGame: ParsedPgnGame,
        depth: Int = 14,
        maxMoveTimeMs: Int = 280,
        onProgress: (completedPositions: Int, totalPositions: Int) -> Unit
    ): GameAnalysisResult = withContext(Dispatchers.IO) {
        if (parsedGame.moves.isEmpty()) {
            return@withContext GameAnalysisResult(emptyList(), 100.0, 100.0)
        }

        startIfNeeded(multiPv = 1)
        sendCommand("ucinewgame")
        sendCommand("isready")
        waitForPrefix("readyok")

        val totalPositions = parsedGame.moves.size + 1
        val positionEvals = ArrayList<List<EvaluatedLine>>(totalPositions)

        onProgress(0, totalPositions)
        positionEvals.add(
            evaluatePosition(parsedGame.initialFen, depth = depth, multiPv = 1, maxMoveTimeMs = maxMoveTimeMs)
        )
        onProgress(1, totalPositions)

        for ((idx, move) in parsedGame.moves.withIndex()) {
            coroutineContext.ensureActive()
            positionEvals.add(
                evaluatePosition(move.fenAfter, depth = depth, multiPv = 1, maxMoveTimeMs = maxMoveTimeMs)
            )
            onProgress(idx + 2, totalPositions)
        }

        val analyzedMoves = ArrayList<AnalyzedMove>(parsedGame.moves.size)
        var whiteAccSum = 0.0
        var whiteCount = 0
        var blackAccSum = 0.0
        var blackCount = 0

        for (i in parsedGame.moves.indices) {
            val gm = parsedGame.moves[i]
            val beforeLines = positionEvals[i]
            val afterLines = positionEvals[i + 1]

            val topBefore = beforeLines.firstOrNull() ?: EvaluatedLine(
                score = EngineScore(0, null),
                bestUci = gm.uci,
                pvUci = listOf(gm.uci)
            )
            val secondBefore = beforeLines.getOrNull(1)
            val evalAfter = afterLines.firstOrNull()?.score ?: inferTerminalScore(gm.fenAfter, gm.moverColor)

            val boardBefore = ChessEngine.parseFen(gm.fenBefore)
            val (grade, winLoss, acc) = MoveClassifier.classifyMove(
                boardBefore = boardBefore,
                playedMove = gm.move,
                moverColor = gm.moverColor,
                topLineBefore = topBefore,
                secondLineBefore = secondBefore,
                evalAfter = evalAfter
            )

            val bestSan = topBefore.bestUci?.let { uci ->
                Move.fromUci(uci)?.let { m -> ChessEngine.toSan(boardBefore, m) }
            }

            if (gm.moverColor == PieceColor.WHITE) {
                whiteAccSum += acc
                whiteCount++
            } else {
                blackAccSum += acc
                blackCount++
            }

            analyzedMoves.add(
                AnalyzedMove(
                    ply = gm.ply,
                    moverColor = gm.moverColor,
                    san = gm.san,
                    uci = gm.uci,
                    fenBefore = gm.fenBefore,
                    fenAfter = gm.fenAfter,
                    evalBefore = topBefore.score,
                    evalAfter = evalAfter,
                    bestMoveUci = topBefore.bestUci,
                    bestMoveSan = bestSan,
                    pvUci = topBefore.pvUci,
                    grade = grade,
                    winPercentAfterForMover = MoveClassifier.winPercentFor(evalAfter, gm.moverColor),
                    winLoss = winLoss,
                    accuracy = acc
                )
            )
        }

        val whiteAcc = if (whiteCount > 0) whiteAccSum / whiteCount else 100.0
        val blackAcc = if (blackCount > 0) blackAccSum / blackCount else 100.0
        GameAnalysisResult(
            moves = analyzedMoves,
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc
        )
    }

    fun stopSearch() {
        runCatching { sendCommand("stop") }
    }

    fun close() {
        runCatching {
            sendCommand("quit")
            writer?.close()
            reader?.close()
            process?.destroy()
        }
        process = null
        writer = null
        reader = null
    }

    private fun inferTerminalScore(fenAfter: String, moverColor: PieceColor): EngineScore {
        val board = ChessEngine.parseFen(fenAfter)
        return when (ChessEngine.gameStatus(board)) {
            com.chesspuzzles.trainer.chess.GameStatus.CHECKMATE ->
                if (moverColor == PieceColor.WHITE) EngineScore(10_000, 0) else EngineScore(-10_000, 0)
            com.chesspuzzles.trainer.chess.GameStatus.STALEMATE -> EngineScore(0, null)
            else -> EngineScore(0, null)
        }
    }

    private fun sendCommand(cmd: String) {
        val w = writer ?: return
        w.write(cmd)
        w.newLine()
        w.flush()
    }

    private fun waitForPrefix(prefix: String) {
        val r = reader ?: return
        while (true) {
            val line = r.readLine() ?: break
            if (line.startsWith(prefix)) break
        }
    }

    private fun parseInfoLine(line: String, sideToMove: PieceColor): Pair<Int, EvaluatedLine>? {
        val tokens = line.split(' ')
        var pvIdx = 1
        var cpRaw: Int? = null
        var mateRaw: Int? = null
        var pvStart = -1

        var i = 0
        while (i < tokens.size) {
            when (tokens[i]) {
                "multipv" -> if (i + 1 < tokens.size) pvIdx = tokens[i + 1].toIntOrNull() ?: 1
                "score" -> {
                    if (i + 2 < tokens.size) {
                        when (tokens[i + 1]) {
                            "cp" -> cpRaw = tokens[i + 2].toIntOrNull()
                            "mate" -> mateRaw = tokens[i + 2].toIntOrNull()
                        }
                    }
                }
                "pv" -> {
                    pvStart = i + 1
                    break
                }
            }
            i++
        }

        if (pvStart < 0 || pvStart >= tokens.size) return null
        if (cpRaw == null && mateRaw == null) return null

        val pvMoves = tokens.subList(pvStart, tokens.size).filter { it.isNotBlank() }
        if (pvMoves.isEmpty()) return null

        val sign = if (sideToMove == PieceColor.WHITE) 1 else -1
        val mateWhite = mateRaw?.let { it * sign }
        val cpWhite = when {
            mateWhite != null -> if (mateWhite > 0) 10_000 else -10_000
            else -> (cpRaw ?: 0) * sign
        }

        return pvIdx to EvaluatedLine(
            score = EngineScore(cpWhite = cpWhite, mateWhite = mateWhite),
            bestUci = pvMoves.firstOrNull(),
            pvUci = pvMoves.take(8)
        )
    }
}
