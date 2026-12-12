package com.chesspuzzles.trainer.rating

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

data class Glicko2Rating(
    val rating: Double = 1200.0,
    val rd: Double = 350.0,
    val volatility: Double = 0.06
)

enum class SkillTier(
    val title: String,
    val minRating: Int,
    val maxRatingExclusive: Int,
    val summary: String
) {
    NOVICE("Novice", 0, 1000, "Spot hanging pieces and 1-move checkmates."),
    BEGINNER("Beginner", 1000, 1200, "Master basic forks, pins, and back-rank mates."),
    CLUB("Club", 1200, 1500, "Calculate 2-move combinations, skewers, and discovered attacks."),
    STRONG_CLUB("Strong Club", 1500, 1800, "Combine sacrifices, deflections, and intermediate moves."),
    EXPERT("Expert", 1800, 2100, "Solve deep multi-move tactics, attraction, and quiet moves."),
    MASTER("Master", 2100, 2400, "Navigate zugzwang, subtle endgames, and 4+ move mates."),
    GRANDMASTER("Grandmaster", 2400, Int.MAX_VALUE, "Elite calculation across complex master-level positions.");

    val ratingRangeLabel: String
        get() = when {
            minRating == 0 -> "< 1000"
            maxRatingExclusive == Int.MAX_VALUE -> "2400+"
            else -> "$minRating – ${maxRatingExclusive - 1}"
        }

    companion object {
        fun forRating(rating: Int): SkillTier =
            entries.firstOrNull { rating >= it.minRating && rating < it.maxRatingExclusive }
                ?: GRANDMASTER

        fun progressInTier(rating: Int): Float {
            val tier = forRating(rating)
            if (tier == GRANDMASTER) return 1f
            val span = (tier.maxRatingExclusive - tier.minRating).toFloat().coerceAtLeast(1f)
            return ((rating - tier.minRating).toFloat() / span).coerceIn(0f, 1f)
        }

        fun nextTier(rating: Int): SkillTier? {
            val current = forRating(rating)
            val idx = entries.indexOf(current)
            return entries.getOrNull(idx + 1)
        }
    }
}

/**
 * Standard Mark Glickman Glicko-2 rating update for a single puzzle encounter.
 * During the first 5 placement puzzles (high RD), rating converges rapidly toward true skill.
 */
object Glicko2 {
    private const val SCALE = 173.7178
    private const val TAU = 0.5
    private const val EPSILON = 0.000001
    private const val MIN_RD = 45.0
    private const val MAX_RD = 350.0

    fun update(
        player: Glicko2Rating,
        puzzleRating: Int,
        puzzleRd: Double = 85.0,
        score: Double // 1.0 = solved cleanly, 0.0 = failed/hinted
    ): Glicko2Rating {
        val mu = (player.rating - 1500.0) / SCALE
        val phi = (player.rd / SCALE).coerceAtLeast(MIN_RD / SCALE)
        val sigma = player.volatility

        val muJ = (puzzleRating - 1500.0) / SCALE
        val phiJ = puzzleRd / SCALE

        val gPhiJ = g(phiJ)
        val eVal = e(mu, muJ, phiJ)

        val v = 1.0 / (gPhiJ * gPhiJ * eVal * (1.0 - eVal))
        val delta = v * gPhiJ * (score - eVal)

        val a = ln(sigma * sigma)
        var A = a
        var B = if (delta * delta > phi * phi + v) {
            ln(delta * delta - phi * phi - v)
        } else {
            var k = 1.0
            while (f(a - k * TAU, delta, phi, v, a) < 0.0) {
                k += 1.0
            }
            a - k * TAU
        }

        var fA = f(A, delta, phi, v, a)
        var fB = f(B, delta, phi, v, a)

        var iter = 0
        while (abs(B - A) > EPSILON && iter < 60) {
            val C = A + (A - B) * fA / (fB - fA)
            val fC = f(C, delta, phi, v, a)
            if (fC * fB <= 0.0) {
                A = B
                fA = fB
            } else {
                fA /= 2.0
            }
            B = C
            fB = fC
            iter++
        }

        val newSigma = exp(A / 2.0)
        val phiStar = sqrt(phi * phi + newSigma * newSigma)
        val newPhi = 1.0 / sqrt(1.0 / (phiStar * phiStar) + 1.0 / v)
        val newMu = mu + newPhi * newPhi * gPhiJ * (score - eVal)

        val newRating = (SCALE * newMu + 1500.0).coerceIn(400.0, 3200.0)
        val newRd = (SCALE * newPhi).coerceIn(MIN_RD, MAX_RD)

        return Glicko2Rating(
            rating = newRating,
            rd = newRd,
            volatility = newSigma
        )
    }

    private fun g(phi: Double): Double =
        1.0 / sqrt(1.0 + (3.0 * phi * phi) / (PI * PI))

    private fun e(mu: Double, muJ: Double, phiJ: Double): Double =
        1.0 / (1.0 + exp(-g(phiJ) * (mu - muJ)))

    private fun f(x: Double, delta: Double, phi: Double, v: Double, a: Double): Double {
        val ex = exp(x)
        val num1 = ex * (delta * delta - phi * phi - v - ex)
        val den1 = 2.0 * (phi * phi + v + ex).pow(2)
        return (num1 / den1) - ((x - a) / (TAU * TAU))
    }
}
