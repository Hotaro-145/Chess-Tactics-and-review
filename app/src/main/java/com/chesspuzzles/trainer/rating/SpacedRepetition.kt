package com.chesspuzzles.trainer.rating

import java.util.concurrent.TimeUnit

data class SpacedRepetitionState(
    val repetitions: Int,
    val intervalDays: Int,
    val easeFactor: Double,
    val nextReviewAtMs: Long,
    val graduated: Boolean
)

/**
 * SM-2-inspired spaced repetition scheduler for the Missed Puzzles queue.
 * Solving a missed puzzle cleanly advances its interval (1d -> 3d -> 7d -> graduated).
 * Failing again resets repetitions and brings it back soon.
 */
object SpacedRepetition {
    private const val MIN_EASE = 1.3

    fun initialFail(nowMs: Long): SpacedRepetitionState = SpacedRepetitionState(
        repetitions = 0,
        intervalDays = 0, // due immediately in review queue, or next session
        easeFactor = 2.3,
        nextReviewAtMs = nowMs + TimeUnit.MINUTES.toMillis(15),
        graduated = false
    )

    fun recordReview(
        current: SpacedRepetitionState,
        solvedCleanly: Boolean,
        nowMs: Long
    ): SpacedRepetitionState {
        if (!solvedCleanly) {
            return SpacedRepetitionState(
                repetitions = 0,
                intervalDays = 1,
                easeFactor = (current.easeFactor - 0.2).coerceAtLeast(MIN_EASE),
                nextReviewAtMs = nowMs + TimeUnit.HOURS.toMillis(6),
                graduated = false
            )
        }

        val nextReps = current.repetitions + 1
        val nextInterval = when (nextReps) {
            1 -> 1
            2 -> 3
            3 -> 7
            else -> (current.intervalDays * current.easeFactor).toInt().coerceAtLeast(7)
        }
        val nextEase = (current.easeFactor + 0.1).coerceAtMost(2.8)
        val graduated = nextReps >= 3

        return SpacedRepetitionState(
            repetitions = nextReps,
            intervalDays = nextInterval,
            easeFactor = nextEase,
            nextReviewAtMs = nowMs + TimeUnit.DAYS.toMillis(nextInterval.toLong()),
            graduated = graduated
        )
    }
}
