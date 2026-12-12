package com.chesspuzzles.trainer.rating

import com.chesspuzzles.trainer.data.STREAK_MILESTONES
import com.chesspuzzles.trainer.data.TrainingMode
import com.chesspuzzles.trainer.ui.RushEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingAndSpacedRepetitionTest {

    @Test
    fun glicko2IncreasesOnWinAndDecreasesOnLoss() {
        val start = Glicko2Rating(rating = 1200.0, rd = 350.0, volatility = 0.06)
        val afterWin = Glicko2.update(start, puzzleRating = 1250, score = 1.0)
        assertTrue(afterWin.rating > start.rating)
        assertTrue(afterWin.rd < start.rd)

        val afterLoss = Glicko2.update(start, puzzleRating = 1150, score = 0.0)
        assertTrue(afterLoss.rating < start.rating)
    }

    @Test
    fun skillTiersAndRoadmapMetadataMapCorrectly() {
        assertEquals(SkillTier.NOVICE, SkillTier.forRating(850))
        assertEquals("< 1000", SkillTier.NOVICE.ratingRangeLabel)
        assertEquals(SkillTier.CLUB, SkillTier.forRating(1350))
        assertEquals("1200 – 1499", SkillTier.CLUB.ratingRangeLabel)
        assertEquals(SkillTier.GRANDMASTER, SkillTier.forRating(2550))
        assertEquals("2400+", SkillTier.GRANDMASTER.ratingRangeLabel)
        assertTrue(SkillTier.entries.all { it.summary.isNotBlank() })
    }

    @Test
    fun rushEvaluatorDistinguishesWinAndLoss() {
        // 3m/5m: surviving clock with < 3 strikes & >0 score = Win; 3 strikes = Loss
        assertTrue(RushEvaluator.didWinDrill(TrainingMode.RUSH_3M, score = 8, strikes = 1, maxStrikes = 3, isNewBest = false))
        assertFalse(RushEvaluator.didWinDrill(TrainingMode.RUSH_3M, score = 8, strikes = 3, maxStrikes = 3, isNewBest = true))
        assertFalse(RushEvaluator.didWinDrill(TrainingMode.RUSH_5M, score = 0, strikes = 0, maxStrikes = 3, isNewBest = false))

        // Survival: 10+ or new personal best = Win; low strikeout without record = Loss
        assertTrue(RushEvaluator.didWinDrill(TrainingMode.RUSH_SURVIVAL, score = 12, strikes = 3, maxStrikes = 3, isNewBest = false))
        assertTrue(RushEvaluator.didWinDrill(TrainingMode.RUSH_SURVIVAL, score = 6, strikes = 3, maxStrikes = 3, isNewBest = true))
        assertFalse(RushEvaluator.didWinDrill(TrainingMode.RUSH_SURVIVAL, score = 4, strikes = 3, maxStrikes = 3, isNewBest = false))
    }

    @Test
    fun streakMilestonesContainExpectedFirstTimeTargets() {
        assertTrue(10 in STREAK_MILESTONES)
        assertTrue(20 in STREAK_MILESTONES)
    }

    @Test
    fun spacedRepetitionGraduatesAfterThreeCleanReviews() {
        var state = SpacedRepetition.initialFail(nowMs = 1_000_000L)
        assertFalse(state.graduated)

        state = SpacedRepetition.recordReview(state, solvedCleanly = true, nowMs = 2_000_000L)
        assertEquals(1, state.intervalDays)
        assertFalse(state.graduated)

        state = SpacedRepetition.recordReview(state, solvedCleanly = true, nowMs = 3_000_000L)
        assertEquals(3, state.intervalDays)
        assertFalse(state.graduated)

        state = SpacedRepetition.recordReview(state, solvedCleanly = true, nowMs = 4_000_000L)
        assertEquals(7, state.intervalDays)
        assertTrue(state.graduated)
    }
}
