package com.chesspuzzles.trainer.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val rating: Double = 1200.0,
    val rd: Double = 350.0,
    val volatility: Double = 0.06,
    val peakRating: Int = 1200,
    val placementRemaining: Int = 5,
    val totalAttempted: Int = 0,
    val totalSolvedClean: Int = 0,
    val currentSolveStreak: Int = 0,
    val bestSolveStreak: Int = 0,
    val dailySolvedCount: Int = 0,
    val lastActiveDayEpoch: Long = 0L,
    val dailyStreakDays: Int = 0
)

@Entity(tableName = "attempt_history")
data class AttemptRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val puzzleUid: Long,
    val lichessId: String,
    val puzzleRating: Int,
    val themes: String,
    val solvedCleanly: Boolean,
    val usedHint: Boolean,
    val ratingBefore: Int,
    val ratingAfter: Int,
    val timeSpentMs: Long,
    val mode: String,
    val timestampMs: Long
)

@Entity(tableName = "missed_puzzles")
data class MissedPuzzleEntity(
    @PrimaryKey val lichessId: String,
    val puzzleUid: Long,
    val puzzleRating: Int,
    val themes: String,
    val repetitions: Int,
    val intervalDays: Int,
    val easeFactor: Double,
    val nextReviewAtMs: Long,
    val graduated: Boolean,
    val lastAttemptMs: Long
)

@Entity(tableName = "theme_stats")
data class ThemeStatsEntity(
    @PrimaryKey val themeSlug: String,
    val attempted: Int,
    val solvedClean: Int,
    val estimatedRating: Int
)

@Entity(tableName = "puzzle_rush_scores")
data class PuzzleRushScoreEntity(
    @PrimaryKey val mode: String,
    val bestScore: Int,
    val achievedAtMs: Long
)

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey val gameId: String,
    val platform: String,
    val queriedUsername: String,
    val whiteName: String,
    val blackName: String,
    val whiteElo: Int,
    val blackElo: Int,
    val result: String,
    val timeClass: String,
    val playedAtMs: Long,
    val opening: String,
    val pgn: String,
    val analyzed: Boolean = false,
    val analysisDepth: Int = 0,
    val whiteAccuracy: Double = 0.0,
    val blackAccuracy: Double = 0.0,
    val analysisJson: String = ""
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Insert
    suspend fun insertAttempt(attempt: AttemptRecordEntity)

    @Query("SELECT * FROM attempt_history ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecentAttempts(limit: Int = 100): Flow<List<AttemptRecordEntity>>

    @Query("SELECT * FROM attempt_history WHERE mode = 'RATED' ORDER BY timestampMs ASC")
    fun observeRatedProgression(): Flow<List<AttemptRecordEntity>>

    @Query("SELECT * FROM theme_stats")
    fun observeThemeStats(): Flow<List<ThemeStatsEntity>>

    @Query("SELECT * FROM theme_stats WHERE themeSlug = :slug LIMIT 1")
    suspend fun getThemeStat(slug: String): ThemeStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThemeStats(stats: List<ThemeStatsEntity>)

    @Query("SELECT * FROM missed_puzzles WHERE graduated = 0 ORDER BY nextReviewAtMs ASC")
    fun observeActiveMissed(): Flow<List<MissedPuzzleEntity>>

    @Query("SELECT * FROM missed_puzzles WHERE graduated = 0 AND nextReviewAtMs <= :nowMs ORDER BY nextReviewAtMs ASC LIMIT 1")
    suspend fun getNextDueMissed(nowMs: Long): MissedPuzzleEntity?

    @Query("SELECT * FROM missed_puzzles WHERE graduated = 0 ORDER BY nextReviewAtMs ASC LIMIT 1")
    suspend fun getAnyActiveMissed(): MissedPuzzleEntity?

    @Query("SELECT * FROM missed_puzzles WHERE lichessId = :lichessId LIMIT 1")
    suspend fun getMissedById(lichessId: String): MissedPuzzleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissed(item: MissedPuzzleEntity)

    @Query("SELECT * FROM puzzle_rush_scores")
    fun observeRushScores(): Flow<List<PuzzleRushScoreEntity>>

    @Query("SELECT * FROM puzzle_rush_scores WHERE mode = :mode LIMIT 1")
    suspend fun getRushScore(mode: String): PuzzleRushScoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRushScore(score: PuzzleRushScoreEntity)
}

@Dao
interface SavedGameDao {
    @Query("SELECT * FROM saved_games ORDER BY playedAtMs DESC")
    fun observeSavedGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT * FROM saved_games WHERE gameId = :gameId LIMIT 1")
    suspend fun getGameById(gameId: String): SavedGameEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewGames(games: List<SavedGameEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: SavedGameEntity)

    @Query("SELECT MAX(playedAtMs) FROM saved_games WHERE platform = :platform AND LOWER(queriedUsername) = LOWER(:username)")
    suspend fun getLatestPlayedAt(platform: String, username: String): Long?

    @Query("DELETE FROM saved_games WHERE gameId = :gameId")
    suspend fun deleteGame(gameId: String)

    @Query(
        "DELETE FROM saved_games WHERE gameId NOT IN (" +
            "SELECT gameId FROM saved_games ORDER BY playedAtMs DESC LIMIT :maxCount" +
        ")"
    )
    suspend fun trimToLatest(maxCount: Int = 100)
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        AttemptRecordEntity::class,
        MissedPuzzleEntity::class,
        ThemeStatsEntity::class,
        PuzzleRushScoreEntity::class,
        SavedGameEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class UserProgressDb : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
    abstract fun savedGameDao(): SavedGameDao

    companion object {
        @Volatile
        private var INSTANCE: UserProgressDb? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_games (
                        gameId TEXT NOT NULL PRIMARY KEY,
                        platform TEXT NOT NULL,
                        queriedUsername TEXT NOT NULL,
                        whiteName TEXT NOT NULL,
                        blackName TEXT NOT NULL,
                        whiteElo INTEGER NOT NULL,
                        blackElo INTEGER NOT NULL,
                        result TEXT NOT NULL,
                        timeClass TEXT NOT NULL,
                        playedAtMs INTEGER NOT NULL,
                        opening TEXT NOT NULL,
                        pgn TEXT NOT NULL,
                        analyzed INTEGER NOT NULL DEFAULT 0,
                        analysisDepth INTEGER NOT NULL DEFAULT 0,
                        whiteAccuracy REAL NOT NULL DEFAULT 0.0,
                        blackAccuracy REAL NOT NULL DEFAULT 0.0,
                        analysisJson TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): UserProgressDb {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserProgressDb::class.java,
                    "user_progress.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
