package com.chesspuzzles.trainer.data

import android.content.Context
import com.chesspuzzles.trainer.rating.Glicko2
import com.chesspuzzles.trainer.rating.Glicko2Rating
import com.chesspuzzles.trainer.rating.SpacedRepetition
import com.chesspuzzles.trainer.rating.SpacedRepetitionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class TrainingMode(val label: String) {
    RATED("Rated"),
    THEME("Theme"),
    CUSTOM_RANGE("Custom"),
    MISSED_REVIEW("Review"),
    RUSH_3M("Rush 3m"),
    RUSH_5M("Rush 5m"),
    RUSH_SURVIVAL("Survival")
}

data class PuzzleOutcomeResult(
    val ratingBefore: Int,
    val ratingAfter: Int,
    val ratingDelta: Int,
    val placementRemaining: Int,
    val newSolveStreak: Int
)

class TrainingRepository(context: Context) {

    private val puzzleDb = PuzzleDatabaseHelper(context.applicationContext)
    private val progressDao = UserProgressDb.getInstance(context.applicationContext).progressDao()

    val profileFlow: Flow<PlayerProfileEntity> = progressDao.observeProfile().map {
        it ?: PlayerProfileEntity()
    }

    val recentAttemptsFlow: Flow<List<AttemptRecordEntity>> = progressDao.observeRecentAttempts(100)
    val ratedProgressionFlow: Flow<List<AttemptRecordEntity>> = progressDao.observeRatedProgression()
    val themeStatsFlow: Flow<List<ThemeStatsEntity>> = progressDao.observeThemeStats()
    val activeMissedFlow: Flow<List<MissedPuzzleEntity>> = progressDao.observeActiveMissed()
    val rushScoresFlow: Flow<List<PuzzleRushScoreEntity>> = progressDao.observeRushScores()

    suspend fun ensureProfileInitialized(): PlayerProfileEntity {
        val existing = progressDao.getProfileOnce()
        if (existing != null) return existing
        val fresh = PlayerProfileEntity()
        progressDao.upsertProfile(fresh)
        return fresh
    }

    suspend fun fetchNextRatedPuzzle(excludeUids: Set<Long>): Puzzle? {
        val profile = ensureProfileInitialized()
        val target = profile.rating.roundToInt()
        // During placement (high RD), widen spread slightly to calibrate quickly
        val spread = if (profile.placementRemaining > 0) 200 else 110
        return puzzleDb.getNextAdaptivePuzzle(target, excludeUids, spread)
    }

    suspend fun fetchThemePuzzle(
        themeSlug: String,
        minRating: Int,
        maxRating: Int,
        excludeUids: Set<Long>
    ): Puzzle? = puzzleDb.getPuzzleByThemeAndRating(themeSlug, minRating, maxRating, excludeUids)

    suspend fun fetchCustomRangePuzzle(
        minRating: Int,
        maxRating: Int,
        themeSlug: String?,
        excludeUids: Set<Long>
    ): Puzzle? {
        val safeMin = minOf(minRating, maxRating)
        val safeMax = maxOf(minRating, maxRating)
        return if (!themeSlug.isNullOrBlank()) {
            puzzleDb.getPuzzleByThemeAndRating(themeSlug, safeMin, safeMax, excludeUids)
        } else {
            val mid = (safeMin + safeMax) / 2
            val halfSpan = ((safeMax - safeMin) / 2).coerceAtLeast(15)
            puzzleDb.getNextAdaptivePuzzle(mid, excludeUids, halfSpan)
        }
    }

    suspend fun fetchNextMissedPuzzle(): Pair<Puzzle, MissedPuzzleEntity>? {
        val now = System.currentTimeMillis()
        val due = progressDao.getNextDueMissed(now) ?: progressDao.getAnyActiveMissed() ?: return null
        val puzzle = puzzleDb.getPuzzleByLichessId(due.lichessId) ?: return null
        return puzzle to due
    }

    suspend fun fetchPuzzleById(lichessId: String): Puzzle? =
        puzzleDb.getPuzzleByLichessId(lichessId)

    suspend fun getThemeCounts(): Map<String, Int> = puzzleDb.getThemeCounts()

    suspend fun getTotalPuzzleCount(): Int = puzzleDb.getTotalPuzzleCount()

    suspend fun recordPuzzleResult(
        puzzle: Puzzle,
        solvedCleanly: Boolean,
        usedHint: Boolean,
        timeSpentMs: Long,
        mode: TrainingMode
    ): PuzzleOutcomeResult {
        val now = System.currentTimeMillis()
        val profile = ensureProfileInitialized()
        val ratingBefore = profile.rating.roundToInt()

        var newProfile = profile
        var ratingAfter = ratingBefore

        val affectsRating = mode == TrainingMode.RATED
        if (affectsRating) {
            val score = if (solvedCleanly && !usedHint) 1.0 else 0.0
            val updated = Glicko2.update(
                player = Glicko2Rating(profile.rating, profile.rd, profile.volatility),
                puzzleRating = puzzle.rating,
                score = score
            )
            ratingAfter = updated.rating.roundToInt()

            val todayEpoch = TimeUnit.MILLISECONDS.toDays(now)
            val (nextDailyCount, nextDailyStreak) = when {
                profile.lastActiveDayEpoch == todayEpoch ->
                    (profile.dailySolvedCount + (if (solvedCleanly) 1 else 0)) to
                        profile.dailyStreakDays.coerceAtLeast(if (solvedCleanly) 1 else 0)
                profile.lastActiveDayEpoch == todayEpoch - 1 ->
                    (if (solvedCleanly) 1 else 0) to
                        (if (solvedCleanly) profile.dailyStreakDays + 1 else profile.dailyStreakDays)
                else ->
                    (if (solvedCleanly) 1 else 0) to (if (solvedCleanly) 1 else 0)
            }

            val nextStreak = if (solvedCleanly && !usedHint) profile.currentSolveStreak + 1 else 0
            newProfile = profile.copy(
                rating = updated.rating,
                rd = updated.rd,
                volatility = updated.volatility,
                peakRating = maxOf(profile.peakRating, ratingAfter),
                placementRemaining = (profile.placementRemaining - 1).coerceAtLeast(0),
                totalAttempted = profile.totalAttempted + 1,
                totalSolvedClean = profile.totalSolvedClean + (if (solvedCleanly && !usedHint) 1 else 0),
                currentSolveStreak = nextStreak,
                bestSolveStreak = maxOf(profile.bestSolveStreak, nextStreak),
                dailySolvedCount = nextDailyCount,
                lastActiveDayEpoch = todayEpoch,
                dailyStreakDays = nextDailyStreak
            )
            progressDao.upsertProfile(newProfile)
        } else {
            val todayEpoch = TimeUnit.MILLISECONDS.toDays(now)
            val nextDailyCount = if (profile.lastActiveDayEpoch == todayEpoch) {
                profile.dailySolvedCount + (if (solvedCleanly) 1 else 0)
            } else {
                if (solvedCleanly) 1 else 0
            }
            val nextDailyStreak = when {
                profile.lastActiveDayEpoch == todayEpoch ->
                    profile.dailyStreakDays.coerceAtLeast(if (solvedCleanly) 1 else 0)
                profile.lastActiveDayEpoch == todayEpoch - 1 ->
                    if (solvedCleanly) profile.dailyStreakDays + 1 else profile.dailyStreakDays
                else -> if (solvedCleanly) 1 else 0
            }
            val nextStreak = if (solvedCleanly && !usedHint) profile.currentSolveStreak + 1 else 0
            newProfile = profile.copy(
                totalAttempted = profile.totalAttempted + 1,
                totalSolvedClean = profile.totalSolvedClean + (if (solvedCleanly && !usedHint) 1 else 0),
                currentSolveStreak = nextStreak,
                bestSolveStreak = maxOf(profile.bestSolveStreak, nextStreak),
                dailySolvedCount = nextDailyCount,
                lastActiveDayEpoch = todayEpoch,
                dailyStreakDays = nextDailyStreak
            )
            progressDao.upsertProfile(newProfile)
        }

        // Record history
        progressDao.insertAttempt(
            AttemptRecordEntity(
                puzzleUid = puzzle.uid,
                lichessId = puzzle.lichessId,
                puzzleRating = puzzle.rating,
                themes = puzzle.themes.joinToString(" "),
                solvedCleanly = solvedCleanly && !usedHint,
                usedHint = usedHint,
                ratingBefore = ratingBefore,
                ratingAfter = ratingAfter,
                timeSpentMs = timeSpentMs,
                mode = mode.name,
                timestampMs = now
            )
        )

        // Update per-theme stats
        val updatedThemeStats = mutableListOf<ThemeStatsEntity>()
        for (slug in puzzle.themes) {
            val existing = progressDao.getThemeStat(slug)
            val prevAttempted = existing?.attempted ?: 0
            val prevSolved = existing?.solvedClean ?: 0
            val prevThemeRating = existing?.estimatedRating ?: ratingBefore

            val clean = solvedCleanly && !usedHint
            val updatedThemeGlicko = Glicko2.update(
                player = Glicko2Rating(prevThemeRating.toDouble(), if (prevAttempted < 5) 250.0 else 120.0, 0.06),
                puzzleRating = puzzle.rating,
                score = if (clean) 1.0 else 0.0
            )

            updatedThemeStats.add(
                ThemeStatsEntity(
                    themeSlug = slug,
                    attempted = prevAttempted + 1,
                    solvedClean = prevSolved + (if (clean) 1 else 0),
                    estimatedRating = updatedThemeGlicko.rating.roundToInt()
                )
            )
        }
        if (updatedThemeStats.isNotEmpty()) {
            progressDao.upsertThemeStats(updatedThemeStats)
        }

        // Update Missed Puzzles spaced-repetition queue
        val existingMissed = progressDao.getMissedById(puzzle.lichessId)
        val clean = solvedCleanly && !usedHint
        if (mode == TrainingMode.MISSED_REVIEW && existingMissed != null) {
            val nextSr = SpacedRepetition.recordReview(
                current = SpacedRepetitionState(
                    repetitions = existingMissed.repetitions,
                    intervalDays = existingMissed.intervalDays,
                    easeFactor = existingMissed.easeFactor,
                    nextReviewAtMs = existingMissed.nextReviewAtMs,
                    graduated = existingMissed.graduated
                ),
                solvedCleanly = clean,
                nowMs = now
            )
            progressDao.upsertMissed(
                existingMissed.copy(
                    repetitions = nextSr.repetitions,
                    intervalDays = nextSr.intervalDays,
                    easeFactor = nextSr.easeFactor,
                    nextReviewAtMs = nextSr.nextReviewAtMs,
                    graduated = nextSr.graduated,
                    lastAttemptMs = now
                )
            )
        } else if (!clean) {
            val sr = if (existingMissed != null) {
                SpacedRepetition.recordReview(
                    SpacedRepetitionState(
                        existingMissed.repetitions,
                        existingMissed.intervalDays,
                        existingMissed.easeFactor,
                        existingMissed.nextReviewAtMs,
                        existingMissed.graduated
                    ),
                    solvedCleanly = false,
                    nowMs = now
                )
            } else {
                SpacedRepetition.initialFail(now)
            }
            progressDao.upsertMissed(
                MissedPuzzleEntity(
                    lichessId = puzzle.lichessId,
                    puzzleUid = puzzle.uid,
                    puzzleRating = puzzle.rating,
                    themes = puzzle.themes.joinToString(" "),
                    repetitions = sr.repetitions,
                    intervalDays = sr.intervalDays,
                    easeFactor = sr.easeFactor,
                    nextReviewAtMs = sr.nextReviewAtMs,
                    graduated = sr.graduated,
                    lastAttemptMs = now
                )
            )
        }

        return PuzzleOutcomeResult(
            ratingBefore = ratingBefore,
            ratingAfter = ratingAfter,
            ratingDelta = ratingAfter - ratingBefore,
            placementRemaining = newProfile.placementRemaining,
            newSolveStreak = newProfile.currentSolveStreak
        )
    }

    suspend fun recordPuzzleRushBest(mode: TrainingMode, score: Int) {
        val existing = progressDao.getRushScore(mode.name)
        if (existing == null || score > existing.bestScore) {
            progressDao.upsertRushScore(
                PuzzleRushScoreEntity(
                    mode = mode.name,
                    bestScore = score,
                    achievedAtMs = System.currentTimeMillis()
                )
            )
        }
    }
}
