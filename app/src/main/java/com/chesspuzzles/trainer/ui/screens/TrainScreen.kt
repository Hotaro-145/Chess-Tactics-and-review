package com.chesspuzzles.trainer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PuzzlePlayStatus
import com.chesspuzzles.trainer.data.PlayerProfileEntity
import com.chesspuzzles.trainer.data.ThemeCatalog
import com.chesspuzzles.trainer.data.TrainingMode
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.rating.SkillTier
import com.chesspuzzles.trainer.ui.TrainUiState
import com.chesspuzzles.trainer.ui.board.ChessBoardView
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import com.chesspuzzles.trainer.ui.theme.WarningAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainScreen(
    state: TrainUiState,
    profile: PlayerProfileEntity,
    settings: UserSettings,
    onMoveAttempt: (Move) -> Unit,
    onHint: () -> Unit,
    onRevealSolution: () -> Unit,
    onRetry: () -> Unit,
    onFlipBoard: () -> Unit,
    onNextPuzzle: () -> Unit,
    onStepHistory: (Int) -> Unit,
    onReturnToRated: () -> Unit,
    onOpenAppearanceSheet: () -> Unit,
    onRestartRush: (TrainingMode) -> Unit,
    onDismissMilestone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playerRating = profile.rating.roundToInt()
    val tier = SkillTier.forRating(playerRating)
    val isCompleted = state.playStatus == PuzzlePlayStatus.SOLVED ||
        state.playStatus == PuzzlePlayStatus.VIEWING_SOLUTION

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        // Top Compact Header & Opponent/Turn Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val modeTitle = when {
                        state.mode == TrainingMode.RATED && profile.placementRemaining > 0 ->
                            "Placement ${6 - profile.placementRemaining}/5"
                        state.mode == TrainingMode.THEME && state.activeThemeSlug != null ->
                            ThemeCatalog.displayName(state.activeThemeSlug)
                        state.mode == TrainingMode.CUSTOM_RANGE ->
                            "${state.customMinRating}–${state.customMaxRating}"
                        else -> state.mode.label
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = modeTitle,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.mode != TrainingMode.RATED) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Back to Rated",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onReturnToRated() }
                                )
                            }
                        }
                    }

                    if (state.mode == TrainingMode.RATED && profile.currentSolveStreak >= 2) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${profile.currentSolveStreak}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$playerRating",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = tier.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val delta = state.outcome?.ratingDelta
                            if (delta != null && state.mode == TrainingMode.RATED) {
                                val sign = if (delta >= 0) "+" else ""
                                val deltaColor = if (delta >= 0) SuccessGreen else ErrorRed
                                Text(
                                    text = "$sign$delta",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = deltaColor
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenAppearanceSheet,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Appearance & Animations",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.rushState.active) {
                RushStatusBar(
                    score = state.rushState.score,
                    strikes = state.rushState.strikes,
                    maxStrikes = state.rushState.maxStrikes,
                    secondsRemaining = state.rushState.secondsRemaining,
                    isTimed = state.rushState.mode != TrainingMode.RUSH_SURVIVAL
                )
            }

            // Turn & Status Strip right above the board
            val puzzle = state.puzzle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val turnColor = if (state.playerColor == PieceColor.WHITE) Color.White else Color(0xFF1F1F1F)
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(turnColor)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )

                    val promptText = when {
                        state.isLoading -> "Loading puzzle..."
                        state.playStatus == PuzzlePlayStatus.SOLVED ->
                            if (state.hadMistake || state.usedHint) "Solved" else "Solved cleanly"
                        state.playStatus == PuzzlePlayStatus.VIEWING_SOLUTION -> "Solution revealed"
                        state.wrongMove != null -> "Not the best move — try again"
                        state.playerColor == PieceColor.WHITE -> "White to play"
                        else -> "Black to play"
                    }

                    val promptColor = when {
                        state.playStatus == PuzzlePlayStatus.SOLVED -> SuccessGreen
                        state.wrongMove != null -> ErrorRed
                        state.playStatus == PuzzlePlayStatus.VIEWING_SOLUTION -> WarningAmber
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Text(
                        text = promptText,
                        style = MaterialTheme.typography.titleSmall,
                        color = promptColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (puzzle != null) {
                    val showRating = isCompleted || state.mode != TrainingMode.RATED
                    if (showRating) {
                        Text(
                            text = "Puzzle ${puzzle.rating}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Full-Width Edge-to-Edge Chessboard
        if (state.emptyMessage != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = state.emptyMessage,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onReturnToRated) {
                        Text("Back to Rated Training")
                    }
                }
            }
        } else if (state.boardState != null) {
            val isInteractive = state.playStatus == PuzzlePlayStatus.PLAYER_TURN &&
                state.reviewPlyIndex == null &&
                !state.rushState.finished

            ChessBoardView(
                boardState = state.boardState,
                whiteAtBottom = state.whiteAtBottom,
                boardThemeId = settings.boardThemeId,
                pieceSetId = settings.pieceSetId,
                animationSpeed = settings.animationSpeed,
                showCoordinates = settings.showCoordinates,
                interactive = isInteractive,
                lastMove = state.lastMove,
                hintFrom = state.hintFrom,
                hintTo = state.hintTo,
                wrongMove = state.wrongMove,
                onMoveAttempt = onMoveAttempt,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        // Bottom Controls & Post-Solve Details
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.rushState.active) {
                if (!isCompleted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onHint,
                            enabled = state.playStatus == PuzzlePlayStatus.PLAYER_TURN,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hint")
                        }

                        OutlinedButton(
                            onClick = onRevealSolution,
                            enabled = state.playStatus == PuzzlePlayStatus.PLAYER_TURN,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Solution")
                        }

                        FilledTonalIconButton(
                            onClick = onFlipBoard,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip board")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = { onStepHistory(-1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous move")
                        }
                        FilledTonalIconButton(onClick = { onStepHistory(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next move")
                        }
                        FilledTonalIconButton(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry puzzle")
                        }
                        FilledTonalIconButton(onClick = onFlipBoard) {
                            Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip board")
                        }
                        Button(
                            onClick = onNextPuzzle,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Next Puzzle")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            val puzzle = state.puzzle
            AnimatedVisibility(
                visible = isCompleted && puzzle != null && !state.rushState.active,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (puzzle != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.history.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.history.forEachIndexed { idx, ply ->
                                        val isCurrent = state.reviewPlyIndex == idx ||
                                            (state.reviewPlyIndex == null && idx == state.history.lastIndex)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            }
                                        ) {
                                            Text(
                                                text = if (idx == 0) "Setup: ${ply.san}" else "${idx}. ${ply.san}",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                puzzle.themes.forEach { slug ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = ThemeCatalog.displayName(slug),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (state.rushState.finished) {
        DrillResultAnimationDialog(
            rushState = state.rushState,
            onPlayAgain = { onRestartRush(state.rushState.mode) },
            onBackToRated = onReturnToRated
        )
    }

    val milestone = state.activeMilestone
    if (milestone != null) {
        MilestoneCelebrationOverlay(
            milestone = milestone,
            onDismiss = onDismissMilestone
        )
    }
}

@Composable
private fun RushStatusBar(
    score: Int,
    strikes: Int,
    maxStrikes: Int,
    secondsRemaining: Int,
    isTimed: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Score",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen
                )
            }

            if (isTimed) {
                val mins = secondsRemaining / 60
                val secs = secondsRemaining % 60
                val timeColor = if (secondsRemaining <= 20) ErrorRed else MaterialTheme.colorScheme.onSurface
                Text(
                    text = "%d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = timeColor
                )
            } else {
                Text(
                    text = "Survival",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(maxStrikes) { idx ->
                    val failed = idx < strikes
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                if (failed) ErrorRed else MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (failed) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
