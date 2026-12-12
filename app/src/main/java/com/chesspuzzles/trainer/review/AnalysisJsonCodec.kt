package com.chesspuzzles.trainer.review

import com.chesspuzzles.trainer.chess.PieceColor

/**
 * Pure-Kotlin line-delimited codec for storing analyzed moves offline in Room.
 * Works identically on Android runtime and JVM unit tests with zero external dependencies.
 */
object AnalysisJsonCodec {

    private const val SEP = "\t"

    fun encode(moves: List<AnalyzedMove>): String = buildString {
        for (m in moves) {
            append(m.ply).append(SEP)
            append(m.moverColor.name).append(SEP)
            append(m.san).append(SEP)
            append(m.uci).append(SEP)
            append(m.fenBefore).append(SEP)
            append(m.fenAfter).append(SEP)
            append(m.evalBefore.cpWhite).append(SEP)
            append(m.evalBefore.mateWhite?.toString() ?: "").append(SEP)
            append(m.evalAfter.cpWhite).append(SEP)
            append(m.evalAfter.mateWhite?.toString() ?: "").append(SEP)
            append(m.bestMoveUci ?: "").append(SEP)
            append(m.bestMoveSan ?: "").append(SEP)
            append(m.pvUci.joinToString(" ")).append(SEP)
            append(m.grade.name).append(SEP)
            append(m.winPercentAfterForMover).append(SEP)
            append(m.winLoss).append(SEP)
            append(m.accuracy)
            append('\n')
        }
    }

    fun decode(encoded: String): List<AnalyzedMove> {
        if (encoded.isBlank()) return emptyList()
        return runCatching {
            val list = ArrayList<AnalyzedMove>()
            for (line in encoded.lineSequence()) {
                if (line.isBlank()) continue
                val parts = line.split(SEP)
                if (parts.size < 17) continue
                val pvRaw = parts[12]
                list.add(
                    AnalyzedMove(
                        ply = parts[0].toInt(),
                        moverColor = PieceColor.valueOf(parts[1]),
                        san = parts[2],
                        uci = parts[3],
                        fenBefore = parts[4],
                        fenAfter = parts[5],
                        evalBefore = EngineScore(parts[6].toInt(), parts[7].toIntOrNull()),
                        evalAfter = EngineScore(parts[8].toInt(), parts[9].toIntOrNull()),
                        bestMoveUci = parts[10].ifBlank { null },
                        bestMoveSan = parts[11].ifBlank { null },
                        pvUci = if (pvRaw.isBlank()) emptyList() else pvRaw.split(' '),
                        grade = MoveClassifier.decodeGrade(parts[13]),
                        winPercentAfterForMover = parts[14].toDouble(),
                        winLoss = parts[15].toDouble(),
                        accuracy = parts[16].toDouble()
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
