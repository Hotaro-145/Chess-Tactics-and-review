package com.chesspuzzles.trainer.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesspuzzles.trainer.data.AttemptRecordEntity
import com.chesspuzzles.trainer.data.MissedPuzzleEntity
import com.chesspuzzles.trainer.data.PlayerProfileEntity
import com.chesspuzzles.trainer.data.PuzzleRushScoreEntity
import com.chesspuzzles.trainer.data.ThemeCatalog
import com.chesspuzzles.trainer.data.ThemeStatsEntity
import com.chesspuzzles.trainer.data.TrainingMode
import com.chesspuzzles.trainer.rating.SkillTier
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import kotlin.math.roundToInt

private val RecentRowShape = RoundedCornerShape(12.dp)

@Immutable
private data class RecentAttemptUiModel(
    val id: Long,
    val lichessId: String,
    val title: String,
    val subtitle: String,
    val solvedCleanly: Boolean,
    val deltaText: String?,
    val deltaPositive: Boolean
)

@Composable
fun ProgressScreen(
    profile: PlayerProfileEntity,
    ratedProgression: List<AttemptRecordEntity>,
    recentAttempts: List<AttemptRecordEntity>,
    themeStats: List<ThemeStatsEntity>,
    activeMissed: List<MissedPuzzleEntity>,
    rushScores: List<PuzzleRushScoreEntity>,
    onDrillTheme: (String) -> Unit,
    onStartMissedReview: () -> Unit,
    onReplayPuzzle: (String) -> Unit,
    onOpenTierRoadmap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rating = profile.rating.roundToInt()
    val tier = SkillTier.forRating(rating)
    val nextTier = SkillTier.nextTier(rating)
    val tierProgress = SkillTier.progressInTier(rating)
    val accuracyPct = if (profile.totalAttempted > 0) {
        ((profile.totalSolvedClean * 100f) / profile.totalAttempted).roundToInt()
    } else {
        0
    }

    val meaningfulThemes = remember(themeStats) {
        themeStats.filter { it.attempted >= 3 }
    }
    val weakestThemes = remember(meaningfulThemes) {
        meaningfulThemes.sortedBy { it.estimatedRating }.take(4)
    }
    val strongestThemes = remember(meaningfulThemes) {
        meaningfulThemes.sortedByDescending { it.estimatedRating }.take(4)
    }

    val ratingPoints = remember(ratedProgression, rating) {
        if (ratedProgression.isEmpty()) {
            listOf(rating)
        } else {
            val pts = mutableListOf(ratedProgression.first().ratingBefore)
            ratedProgression.takeLast(80).forEach { pts.add(it.ratingAfter) }
            pts
        }
    }

    val recentRows = remember(recentAttempts) {
        recentAttempts.take(25).map { attempt ->
            val primaryThemes = attempt.themes.split(' ')
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString(" · ") { ThemeCatalog.displayName(it) }
            val delta = attempt.ratingAfter - attempt.ratingBefore
            val deltaStr = if (attempt.mode == TrainingMode.RATED.name) {
                val sign = if (delta >= 0) "+" else ""
                "$sign$delta"
            } else {
                null
            }
            RecentAttemptUiModel(
                id = attempt.id,
                lichessId = attempt.lichessId,
                title = primaryThemes.ifEmpty { "Tactic" },
                subtitle = "Puzzle ${attempt.puzzleRating} · ${attempt.mode.lowercase().replace('_', ' ')}",
                solvedCleanly = attempt.solvedCleanly,
                deltaText = deltaStr,
                deltaPositive = delta >= 0
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "progress_header", contentType = "header") {
            Text(
                text = "Your Progress",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // Hero Rating & Skill Level Card (tap to view Tier Roadmap)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenTierRoadmap)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "PUZZLE RATING",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$rating",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Peak: ${profile.peakRating}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tier.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "View tier roadmap",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "View tier roadmap",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { tierProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (profile.placementRemaining > 0) {
                                    "Placement calibration: ${profile.placementRemaining} puzzles left"
                                } else {
                                    "Current tier: ${tier.title}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (nextTier != null) {
                                Text(
                                    text = "${nextTier.minRating - rating} pts to ${nextTier.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Clean Accuracy",
                        value = "$accuracyPct%",
                        subtitle = "${profile.totalSolvedClean} / ${profile.totalAttempted} solved",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Daily Streak",
                        value = "${profile.dailyStreakDays}d",
                        subtitle = "${profile.dailySolvedCount} solved today",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Best Solve Streak",
                        value = "${profile.bestSolveStreak}",
                        subtitle = "Current: ${profile.currentSolveStreak}",
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = activeMissed.isNotEmpty()) { onStartMissedReview() }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Missed Queue",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${activeMissed.size}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (activeMissed.isNotEmpty()) {
                                    Icon(
                                        Icons.Rounded.Replay,
                                        contentDescription = "Review",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (activeMissed.isEmpty()) "All clear" else "Tap to review",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeMissed.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
            }
        }

        // Rating Progression Chart
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Rating Trend",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (ratingPoints.size < 2) {
                        Text(
                            text = "Solve a few rated puzzles to chart your rating progression.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        RatingLineChart(
                            points = ratingPoints,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                    }
                }
            }
        }

        // Puzzle Rush Best Scores
        if (rushScores.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Puzzle Rush Best", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                TrainingMode.RUSH_3M,
                                TrainingMode.RUSH_5M,
                                TrainingMode.RUSH_SURVIVAL
                            ).forEach { mode ->
                                val best = rushScores.firstOrNull { it.mode == mode.name }?.bestScore ?: 0
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(mode.label, style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "$best",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weakest vs Strongest Themes
        if (weakestThemes.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Focus Areas (Weakest Motifs)", style = MaterialTheme.typography.titleMedium)
                        weakestThemes.forEach { stat ->
                            ThemeMasteryRow(stat = stat, onDrill = { onDrillTheme(stat.themeSlug) })
                        }
                        Button(
                            onClick = { onDrillTheme(weakestThemes.first().themeSlug) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Drill Weakest: ${ThemeCatalog.displayName(weakestThemes.first().themeSlug)}")
                        }
                    }
                }
            }
        }

        if (strongestThemes.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Strongest Motifs", style = MaterialTheme.typography.titleMedium)
                        strongestThemes.forEach { stat ->
                            ThemeMasteryRow(stat = stat, onDrill = { onDrillTheme(stat.themeSlug) })
                        }
                    }
                }
            }
        }

        // Recent History
        if (recentRows.isNotEmpty()) {
            item(key = "recent_header", contentType = "section_header") {
                Text(
                    text = "Recent Puzzles",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(
                items = recentRows,
                key = { it.id },
                contentType = { "recent_row" }
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RecentRowShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onReplayPuzzle(row.lichessId) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (row.solvedCleanly) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.Close
                            },
                            contentDescription = null,
                            tint = if (row.solvedCleanly) SuccessGreen else ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = row.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (row.deltaText != null) {
                        Text(
                            text = row.deltaText,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (row.deltaPositive) SuccessGreen else ErrorRed
                        )
                    }
                }
            }
        }

        item(key = "progress_spacer", contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ThemeMasteryRow(
    stat: ThemeStatsEntity,
    onDrill: () -> Unit
) {
    val pct = if (stat.attempted > 0) ((stat.solvedClean * 100f) / stat.attempted).roundToInt() else 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ThemeCatalog.displayName(stat.themeSlug),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$pct% clean · Est. ${stat.estimatedRating} (${stat.attempted} played)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(
            onClick = onDrill,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text("Drill", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun RatingLineChart(
    points: List<Int>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val minR = (points.minOrNull() ?: 1200) - 25
    val maxR = (points.maxOrNull() ?: 1200) + 25
    val span = (maxR - minR).coerceAtLeast(50)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "$maxR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "$minR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val stepX = if (points.size <= 1) w else w / (points.size - 1).toFloat()

                // Subtle horizontal baseline grid
                for (i in 0..2) {
                    val y = h * (i / 2f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.45f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val path = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val normY = (value - minR).toFloat() / span.toFloat()
                    val y = h - (normY * h)
                    if (idx == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (idx == points.lastIndex) {
                        fillPath.lineTo(x, h)
                        fillPath.close()
                    }
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0f))
                    )
                )
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
