package com.chesspuzzles.trainer.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

class PuzzleDatabaseHelper(private val context: Context) {

    private val dbFile: File
        get() = context.getDatabasePath(DB_NAME)

    @Volatile
    private var db: SQLiteDatabase? = null
    private val lock = Any()

    private fun ensureOpen(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        synchronized(lock) {
            db?.let { if (it.isOpen) return it }
            copyAssetIfNeeded()
            val opened = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            db = opened
            return opened
        }
    }

    private fun copyAssetIfNeeded() {
        val target = dbFile
        val prefs = context.getSharedPreferences("puzzle_db_meta", Context.MODE_PRIVATE)
        val installedVersion = prefs.getInt("db_version", 0)
        if (target.exists() && target.length() > 1_000_000L && installedVersion == DB_ASSET_VERSION) {
            return
        }

        target.parentFile?.mkdirs()
        val tempFile = File(target.parentFile, "$DB_NAME.tmp")
        if (tempFile.exists()) tempFile.delete()

        context.assets.open(DB_NAME).use { input ->
            FileOutputStream(tempFile).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.fd.sync()
            }
        }
        if (target.exists()) target.delete()
        check(tempFile.renameTo(target)) { "Failed to move puzzles.db into place" }
        prefs.edit().putInt("db_version", DB_ASSET_VERSION).apply()
    }

    suspend fun getNextAdaptivePuzzle(
        targetRating: Int,
        excludeUids: Set<Long> = emptySet(),
        spread: Int = 110
    ): Puzzle? = withContext(Dispatchers.IO) {
        val database = ensureOpen()
        val windows = listOf(spread, spread * 2, spread * 4, 1500)
        for (delta in windows) {
            val minR = (targetRating - delta).coerceAtLeast(300)
            val maxR = (targetRating + delta).coerceAtMost(3500)
            val picked = queryRandomInRatingRange(database, minR, maxR, excludeUids)
            if (picked != null) return@withContext picked
        }
        queryRandomInRatingRange(database, 0, 4000, emptySet())
    }

    suspend fun getPuzzleByThemeAndRating(
        themeSlug: String,
        minRating: Int,
        maxRating: Int,
        excludeUids: Set<Long> = emptySet()
    ): Puzzle? = withContext(Dispatchers.IO) {
        val database = ensureOpen()
        val themeId = getThemeId(database, themeSlug) ?: return@withContext null

        val safeMin = minOf(minRating, maxRating)
        val safeMax = maxOf(minRating, maxRating)
        val windows = listOf(
            safeMin to safeMax,
            (safeMin - 200).coerceAtLeast(300) to (safeMax + 200).coerceAtMost(3500),
            0 to 4000
        )

        for ((low, high) in windows) {
            val count = database.rawQuery(
                "SELECT COUNT(*) FROM puzzle_themes WHERE theme_id = ? AND rating BETWEEN ? AND ?",
                arrayOf(themeId.toString(), low.toString(), high.toString())
            ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

            if (count <= 0) continue

            val offset = if (count > 15) Random.nextInt(count - 10) else 0
            database.rawQuery(
                """
                SELECT p.uid, p.lichess_id, p.fen, p.moves, p.rating, p.popularity, p.themes
                FROM puzzle_themes pt
                JOIN puzzles p ON p.uid = pt.puzzle_uid
                WHERE pt.theme_id = ? AND pt.rating BETWEEN ? AND ?
                LIMIT 20 OFFSET ?
                """.trimIndent(),
                arrayOf(themeId.toString(), low.toString(), high.toString(), offset.toString())
            ).use { c ->
                var fallback: Puzzle? = null
                while (c.moveToNext()) {
                    val p = cursorToPuzzle(c)
                    if (fallback == null) fallback = p
                    if (p.uid !in excludeUids) return@withContext p
                }
                if (fallback != null && windows.last() == (low to high)) return@withContext fallback
            }
        }
        null
    }

    suspend fun getPuzzleByLichessId(lichessId: String): Puzzle? = withContext(Dispatchers.IO) {
        val database = ensureOpen()
        database.rawQuery(
            "SELECT uid, lichess_id, fen, moves, rating, popularity, themes FROM puzzles WHERE lichess_id = ? LIMIT 1",
            arrayOf(lichessId)
        ).use { c ->
            if (c.moveToFirst()) cursorToPuzzle(c) else null
        }
    }

    suspend fun getThemeCounts(): Map<String, Int> = withContext(Dispatchers.IO) {
        val database = ensureOpen()
        val map = LinkedHashMap<String, Int>()
        database.rawQuery("SELECT slug, puzzle_count FROM themes", null).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getInt(1)
            }
        }
        map
    }

    suspend fun getTotalPuzzleCount(): Int = withContext(Dispatchers.IO) {
        val database = ensureOpen()
        database.rawQuery("SELECT COUNT(*) FROM puzzles", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private fun queryRandomInRatingRange(
        database: SQLiteDatabase,
        minRating: Int,
        maxRating: Int,
        excludeUids: Set<Long>
    ): Puzzle? {
        val count = database.rawQuery(
            "SELECT COUNT(*) FROM puzzles WHERE rating BETWEEN ? AND ?",
            arrayOf(minRating.toString(), maxRating.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

        if (count <= 0) return null
        val offset = if (count > 20) Random.nextInt(count - 15) else 0

        database.rawQuery(
            """
            SELECT uid, lichess_id, fen, moves, rating, popularity, themes
            FROM puzzles
            WHERE rating BETWEEN ? AND ?
            LIMIT 25 OFFSET ?
            """.trimIndent(),
            arrayOf(minRating.toString(), maxRating.toString(), offset.toString())
        ).use { c ->
            val candidates = ArrayList<Puzzle>(25)
            while (c.moveToNext()) {
                val p = cursorToPuzzle(c)
                if (p.uid !in excludeUids) {
                    candidates.add(p)
                }
            }
            if (candidates.isNotEmpty()) {
                return candidates[Random.nextInt(candidates.size)]
            }
        }
        return null
    }

    private fun getThemeId(database: SQLiteDatabase, slug: String): Int? {
        database.rawQuery("SELECT id FROM themes WHERE slug = ? LIMIT 1", arrayOf(slug)).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else null
        }
    }

    private fun cursorToPuzzle(c: android.database.Cursor): Puzzle = Puzzle(
        uid = c.getLong(0),
        lichessId = c.getString(1),
        fen = c.getString(2),
        moves = c.getString(3).split(' '),
        rating = c.getInt(4),
        popularity = c.getInt(5),
        themes = c.getString(6).split(' ').filter { it.isNotBlank() }
    )

    companion object {
        private const val DB_NAME = "puzzles.db"
        private const val DB_ASSET_VERSION = 1
    }
}
