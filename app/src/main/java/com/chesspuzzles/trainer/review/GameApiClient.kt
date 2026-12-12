package com.chesspuzzles.trainer.review

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class GamePlatform(val label: String) {
    CHESS_COM("Chess.com"),
    LICHESS("Lichess")
}

data class ImportedGamePayload(
    val gameId: String,
    val platform: GamePlatform,
    val queriedUsername: String,
    val whiteName: String,
    val blackName: String,
    val whiteElo: Int,
    val blackElo: Int,
    val result: String,
    val timeClass: String,
    val playedAtMs: Long,
    val opening: String,
    val pgn: String
)

sealed interface FetchGamesResult {
    data class Success(
        val games: List<ImportedGamePayload>,
        val completedArchiveUrls: Set<String> = emptySet()
    ) : FetchGamesResult

    data class Error(val message: String) : FetchGamesResult
}

object GameApiClient {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 22_000
    private const val USER_AGENT = "ChessPuzzleDemo/1.0 (offline-review-client)"

    suspend fun fetchAllAvailableGames(
        platform: GamePlatform,
        username: String,
        cachedPastArchives: Set<String>,
        latestTimestampMs: Long,
        maxGames: Int = 100,
        onBatchReady: suspend (List<ImportedGamePayload>) -> Unit
    ): FetchGamesResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty()) {
            return@withContext FetchGamesResult.Error("Please enter a username.")
        }
        runCatching {
            when (platform) {
                GamePlatform.CHESS_COM ->
                    fetchChessComArchives(cleanUser, cachedPastArchives, latestTimestampMs, maxGames, onBatchReady)
                GamePlatform.LICHESS ->
                    fetchLichessGames(cleanUser, latestTimestampMs, maxGames, onBatchReady)
            }
        }.getOrElse { err ->
            val msg = when {
                err is ApiHttpException && err.code == 404 ->
                    "User \"$cleanUser\" was not found on ${platform.label}."
                err is ApiHttpException && err.code == 429 ->
                    "${platform.label} rate limit reached. Wait a moment and try again."
                err is ApiHttpException ->
                    "${platform.label} returned HTTP ${err.code}."
                else ->
                    "Could not connect to ${platform.label}. Check your internet connection."
            }
            FetchGamesResult.Error(msg)
        }
    }

    private suspend fun fetchChessComArchives(
        username: String,
        cachedPastArchives: Set<String>,
        latestTimestampMs: Long,
        maxGames: Int,
        onBatchReady: suspend (List<ImportedGamePayload>) -> Unit
    ): FetchGamesResult {
        val encoded = URLEncoder.encode(username.lowercase(), "UTF-8")
        val archivesText = httpGet("https://api.chess.com/pub/player/$encoded/games/archives")
        val archivesJson = JSONObject(archivesText)
        val archivesArr = archivesJson.optJSONArray("archives") ?: JSONArray()
        if (archivesArr.length() == 0) {
            return FetchGamesResult.Success(emptyList())
        }

        val allCollected = ArrayList<ImportedGamePayload>()
        val newlyCompletedArchives = LinkedHashSet<String>()
        val latestIdx = archivesArr.length() - 1

        // Walk from newest to oldest; stop once maxGames collected or reached already-cached timestamps
        for (i in latestIdx downTo 0) {
            if (allCollected.size >= maxGames) break
            val archiveUrl = archivesArr.getString(i)
            val isLatestMonth = (i == latestIdx)
            if (!isLatestMonth && archiveUrl in cachedPastArchives) {
                continue
            }

            val monthJson = JSONObject(httpGet(archiveUrl))
            val gamesArr = monthJson.optJSONArray("games") ?: continue
            val monthGames = ArrayList<ImportedGamePayload>(gamesArr.length())
            var reachedKnownTimestamp = false

            for (gIdx in (gamesArr.length() - 1) downTo 0) {
                if (allCollected.size + monthGames.size >= maxGames) break
                val g = gamesArr.getJSONObject(gIdx)
                val endSec = g.optLong("end_time", 0L)
                val playedAtMs = endSec * 1000L
                if (latestTimestampMs > 0L && playedAtMs <= latestTimestampMs) {
                    reachedKnownTimestamp = true
                    break
                }
                if (g.optString("rules", "chess") != "chess") continue
                val pgn = g.optString("pgn", "")
                if (pgn.isBlank()) continue

                val whiteObj = g.optJSONObject("white")
                val blackObj = g.optJSONObject("black")
                val whiteName = whiteObj?.optString("username", "White") ?: "White"
                val blackName = blackObj?.optString("username", "Black") ?: "Black"
                val whiteElo = whiteObj?.optInt("rating", 0) ?: 0
                val blackElo = blackObj?.optInt("rating", 0) ?: 0
                val whiteRes = whiteObj?.optString("result", "") ?: ""
                val blackRes = blackObj?.optString("result", "") ?: ""
                val result = when {
                    whiteRes == "win" -> "1-0"
                    blackRes == "win" -> "0-1"
                    whiteRes.isNotBlank() && blackRes.isNotBlank() -> "1/2-1/2"
                    else -> "*"
                }

                val url = g.optString("url", "")
                val gameId = "chesscom_${url.substringAfterLast('/').ifBlank { "$endSec-$whiteName-$blackName" }}"
                val ecoUrl = g.optString("eco", "")
                val opening = ecoUrl.substringAfterLast('/').replace('-', ' ')
                    .ifBlank { extractPgnTag(pgn, "ECO") }

                monthGames.add(
                    ImportedGamePayload(
                        gameId = gameId,
                        platform = GamePlatform.CHESS_COM,
                        queriedUsername = username,
                        whiteName = whiteName,
                        blackName = blackName,
                        whiteElo = whiteElo,
                        blackElo = blackElo,
                        result = result,
                        timeClass = g.optString("time_class", "standard"),
                        playedAtMs = playedAtMs,
                        opening = opening,
                        pgn = pgn
                    )
                )
            }

            if (monthGames.isNotEmpty()) {
                onBatchReady(monthGames)
                allCollected.addAll(monthGames)
            }
            if (!isLatestMonth && !reachedKnownTimestamp && allCollected.size < maxGames) {
                newlyCompletedArchives.add(archiveUrl)
            }
            if (reachedKnownTimestamp || allCollected.size >= maxGames) break
        }

        return FetchGamesResult.Success(
            games = allCollected,
            completedArchiveUrls = newlyCompletedArchives
        )
    }

    private suspend fun fetchLichessGames(
        username: String,
        latestLichessTimestampMs: Long,
        maxGames: Int,
        onBatchReady: suspend (List<ImportedGamePayload>) -> Unit
    ): FetchGamesResult {
        val encoded = URLEncoder.encode(username, "UTF-8")
        val sinceParam = if (latestLichessTimestampMs > 0L) "&since=${latestLichessTimestampMs + 1}" else ""
        val url = "https://lichess.org/api/games/user/$encoded?max=$maxGames&pgnInJson=true&opening=true$sinceParam"
        val raw = httpGet(url, accept = "application/x-ndjson")
        val collected = ArrayList<ImportedGamePayload>()
        val batch = ArrayList<ImportedGamePayload>(30)

        for (line in raw.lineSequence()) {
            if (collected.size >= maxGames) break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val obj = JSONObject(trimmed)
            val variant = obj.optString("variant", "standard")
            if (variant != "standard") continue
            val pgn = obj.optString("pgn", "")
            if (pgn.isBlank()) continue

            val players = obj.optJSONObject("players") ?: continue
            val whiteObj = players.optJSONObject("white")
            val blackObj = players.optJSONObject("black")
            val whiteName = whiteObj?.optJSONObject("user")?.optString("name")
                ?: whiteObj?.optString("name")
                ?: "White"
            val blackName = blackObj?.optJSONObject("user")?.optString("name")
                ?: blackObj?.optString("name")
                ?: "Black"
            val whiteElo = whiteObj?.optInt("rating", 0) ?: 0
            val blackElo = blackObj?.optInt("rating", 0) ?: 0

            val winner = obj.optString("winner", "")
            val status = obj.optString("status", "")
            val result = when {
                winner == "white" -> "1-0"
                winner == "black" -> "0-1"
                status == "draw" || status == "stalemate" -> "1/2-1/2"
                else -> extractPgnTag(pgn, "Result").ifBlank { "*" }
            }

            val id = obj.optString("id", "")
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val opening = obj.optJSONObject("opening")?.optString("name", "") ?: ""

            val item = ImportedGamePayload(
                gameId = "lichess_$id",
                platform = GamePlatform.LICHESS,
                queriedUsername = username,
                whiteName = whiteName,
                blackName = blackName,
                whiteElo = whiteElo,
                blackElo = blackElo,
                result = result,
                timeClass = obj.optString("speed", "standard"),
                playedAtMs = createdAt,
                opening = opening,
                pgn = pgn
            )
            collected.add(item)
            batch.add(item)
            if (batch.size >= 30) {
                onBatchReady(batch.toList())
                batch.clear()
            }
        }
        if (batch.isNotEmpty()) {
            onBatchReady(batch)
        }
        return FetchGamesResult.Success(collected)
    }

    private fun extractPgnTag(pgn: String, tag: String): String {
        val prefix = "[$tag \""
        val start = pgn.indexOf(prefix)
        if (start < 0) return ""
        val valStart = start + prefix.length
        val end = pgn.indexOf("\"]", valStart)
        return if (end > valStart) pgn.substring(valStart, end) else ""
    }

    private fun httpGet(urlString: String, accept: String = "application/json"): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", accept)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw ApiHttpException(code)
            }
            return BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private class ApiHttpException(val code: Int) : RuntimeException("HTTP $code")
}
