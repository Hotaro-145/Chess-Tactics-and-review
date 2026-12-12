package com.chesspuzzles.trainer.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.data.SavedGameEntity
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.review.AnalysisDepthPreset
import com.chesspuzzles.trainer.review.AnalyzedMove
import com.chesspuzzles.trainer.review.EngineScore
import com.chesspuzzles.trainer.review.GradeSummaryCounts
import com.chesspuzzles.trainer.review.MoveClassifier
import com.chesspuzzles.trainer.review.MoveGrade
import com.chesspuzzles.trainer.chess.ParsedPgnGame
import com.chesspuzzles.trainer.review.ReviewUiState
import com.chesspuzzles.trainer.ui.board.ChessBoardView
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import com.chesspuzzles.trainer.ui.theme.WarningAmber
import kotlin.math.roundToInt

/**
 * Learning-focused Game Review workspace with player strips, horizontal evaluation gauge,
 * sandbox exploration, and a 3-tab panel (Overview, Key Moments, Moves).
 */
@Composable
internal fun GameAnalysisWorkspace(
    state: ReviewUiState,
    game: SavedGameEntity,
    settings: UserSettings,
    onCloseGame: () -> Unit,
    onDepthChange: (AnalysisDepthPreset) -> Unit,
    onRunAnalysis: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onGoToPly: (Int) -> Unit,
    onStepPly: (Int) -> Unit,
    onFlipBoard: () -> Unit,
    onToggleBestArrow: () -> Unit,
    onBoardMove: (Move) -> Unit,
    onExitExploration: () -> Unit,
    summarizeGrades: (List<AnalyzedMove>, PieceColor) -> GradeSummaryCounts,
    modifier: Modifier = Modifier
) {
    val parsed = state.parsedGame ?: return
    val currentMove = if (!state.isExploring && state.currentPly > 0) {
        parsed.moves.getOrNull(state.currentPly - 1)
    } else {
        null
    }
    val analyzedMove = if (!state.isExploring && state.currentPly > 0) {
        state.analyzedMoves.getOrNull(state.currentPly - 1)
    } else {
        null
    }

    val boardToShow = if (state.isExploring && state.exploreBoard != null) {
        state.exploreBoard
    } else {
        val fen = if (state.currentPly <= 0 || parsed.moves.isEmpty()) {
            parsed.initialFen
        } else {
            parsed.moves[(state.currentPly - 1).coerceIn(0, parsed.moves.lastIndex)].fenAfter
        }
        remember(fen) { ChessEngine.parseFen(fen) }
    }

    val lastMove = if (state.isExploring) state.exploreLastMove else currentMove?.move

    val currentScore = when {
        state.isExploring -> state.exploreScore
        state.currentPly == 0 -> state.analyzedMoves.firstOrNull()?.evalBefore
        else -> analyzedMove?.evalAfter
    } ?: EngineScore(0, null)

    val bestArrow: Move? = remember(
        state.showBestArrow,
        state.isExploring,
        state.exploreBestMove,
        analyzedMove,
        state.analyzedMoves,
        state.currentPly
    ) {
        if (!state.showBestArrow) {
            null
        } else if (state.isExploring) {
            state.exploreBestMove
        } else {
            val nextMoveAnalysis = state.analyzedMoves.getOrNull(state.currentPly)
            if (analyzedMove != null && analyzedMove.grade in setOf(MoveGrade.INACCURACY, MoveGrade.MISTAKE, MoveGrade.BLUNDER)) {
                analyzedMove.bestMoveUci?.let { Move.fromUci(it) }
            } else {
                nextMoveAnalysis?.bestMoveUci?.let { Move.fromUci(it) }
            }
        }
    }

    var activeTab by remember { mutableStateOf(0) } // 0 = Overview, 1 = Key Moments, 2 = Moves
    var momentFilter by remember { mutableStateOf(0) } // 0 = All, 1 = White, 2 = Black
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    fun scrollToBoardAndGoToPly(ply: Int) {
        coroutineScope.launch {
            if (scrollState.value > 0) {
                scrollState.animateScrollTo(0)
                delay(120)
            }
            onGoToPly(ply)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onCloseGame) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to games")
                }
                Column {
                    Text(
                        text = "${game.whiteName} vs ${game.blackName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Result ${game.result} · ${(parsed.moves.size + 1) / 2} moves",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleBestArrow) {
                    Icon(
                        Icons.Rounded.NearMe,
                        contentDescription = "Toggle best move arrow",
                        tint = if (state.showBestArrow) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onFlipBoard) {
                    Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = "Flip board")
                }
            }
        }

        // Top Player Strip
        val topIsWhite = !state.whiteAtBottom
        PlayerStripBar(
            name = if (topIsWhite) game.whiteName else game.blackName,
            elo = if (topIsWhite) game.whiteElo else game.blackElo,
            isWhitePiece = topIsWhite,
            accuracy = if (game.analyzed) (if (topIsWhite) game.whiteAccuracy else game.blackAccuracy) else null,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        // Full-Width Interactive Board
        ChessBoardView(
            boardState = boardToShow,
            whiteAtBottom = state.whiteAtBottom,
            boardThemeId = settings.boardThemeId,
            pieceSetId = settings.pieceSetId,
            animationSpeed = settings.animationSpeed,
            showCoordinates = settings.showCoordinates,
            interactive = !state.isAnalyzing,
            lastMove = lastMove,
            hintFrom = null,
            hintTo = null,
            wrongMove = null,
            onMoveAttempt = onBoardMove,
            bestMoveArrow = bestArrow,
            modifier = Modifier.fillMaxWidth()
        )

        // Bottom Player Strip
        val bottomIsWhite = state.whiteAtBottom
        PlayerStripBar(
            name = if (bottomIsWhite) game.whiteName else game.blackName,
            elo = if (bottomIsWhite) game.whiteElo else game.blackElo,
            isWhitePiece = bottomIsWhite,
            accuracy = if (game.analyzed) (if (bottomIsWhite) game.whiteAccuracy else game.blackAccuracy) else null,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        // Horizontal Evaluation Gauge
        if (state.analyzedMoves.isNotEmpty() || state.isExploring) {
            HorizontalEvalGauge(
                score = currentScore,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Playback Controls
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onGoToPly(0) }, enabled = state.currentPly > 0 || state.isExploring) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = "Start")
                    }
                    IconButton(onClick = { onStepPly(-1) }, enabled = state.currentPly > 0 || state.isExploring) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    Text(
                        text = if (state.isExploring) "Sandbox" else "${state.currentPly} / ${parsed.moves.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.isExploring) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { onStepPly(1) },
                        enabled = !state.isExploring && state.currentPly < parsed.moves.size
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                    }
                    IconButton(
                        onClick = { onGoToPly(parsed.moves.size) },
                        enabled = !state.isExploring && state.currentPly < parsed.moves.size
                    ) {
                        Icon(Icons.Rounded.FastForward, contentDescription = "End")
                    }
                }
            }

            // Sandbox Exploration or Move Insight Coaching Card
            if (state.isExploring) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sandbox Line · ${currentScore.formatShort()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                            val replyText = when {
                                state.isEvaluatingExplore -> "Calculating best reply..."
                                state.exploreBestSan != null -> "Engine suggests: ${state.exploreBestSan}"
                                else -> "Move pieces to test variations"
                            }
                            Text(
                                text = replyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        FilledTonalButton(onClick = onExitExploration) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Back")
                        }
                    }
                }
            } else if (analyzedMove != null) {
                MoveInsightCard(
                    move = analyzedMove,
                    onTryBetter = { onGoToPly((analyzedMove.ply - 1).coerceAtLeast(0)) }
                )
            }

            // 3-Tab Learning Workspace
            val tabs = listOf("Overview", "Key Moments", "Moves")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size)
                    ) {
                        Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    if (state.isAnalyzing) {
                        AnalysisProgressCard(
                            presetLabel = state.depthPreset.label,
                            progress = state.analysisProgress,
                            total = state.analysisTotal,
                            onCancel = onCancelAnalysis
                        )
                    } else {
                        if (state.analyzedMoves.isNotEmpty()) {
                            val wCounts = remember(state.analyzedMoves) {
                                summarizeGrades(state.analyzedMoves, PieceColor.WHITE)
                            }
                            val bCounts = remember(state.analyzedMoves) {
                                summarizeGrades(state.analyzedMoves, PieceColor.BLACK)
                            }
                            ReviewSummaryCard(
                                whiteName = game.whiteName,
                                blackName = game.blackName,
                                whiteAccuracy = game.whiteAccuracy,
                                blackAccuracy = game.blackAccuracy,
                                whiteCounts = wCounts,
                                blackCounts = bCounts,
                                moves = state.analyzedMoves,
                                currentPly = state.currentPly,
                                onSelectPly = ::scrollToBoardAndGoToPly
                            )
                        }

                        EngineTriggerCard(
                            depthPreset = state.depthPreset,
                            hasAnalysis = state.analyzedMoves.isNotEmpty(),
                            isEngineAvailable = state.isEngineAvailable,
                            analysisError = state.analysisError,
                            onDepthChange = onDepthChange,
                            onRunAnalysis = onRunAnalysis
                        )
                    }
                }

                1 -> {
                    if (state.analyzedMoves.isEmpty()) {
                        EmptyReviewTabCard("Run an analysis in the Overview tab to surface your key turning points and mistakes.")
                    } else {
                        val moments = remember(state.analyzedMoves, momentFilter) {
                            state.analyzedMoves.filter { m ->
                                val isError = m.grade in setOf(MoveGrade.INACCURACY, MoveGrade.MISTAKE, MoveGrade.BLUNDER)
                                val matchesColor = when (momentFilter) {
                                    1 -> m.moverColor == PieceColor.WHITE
                                    2 -> m.moverColor == PieceColor.BLACK
                                    else -> true
                                }
                                isError && matchesColor
                            }
                        }

                        val filterLabels = listOf("All", "White", "Black")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            filterLabels.forEachIndexed { idx, label ->
                                SegmentedButton(
                                    selected = momentFilter == idx,
                                    onClick = { momentFilter = idx },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = filterLabels.size)
                                ) {
                                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (moments.isEmpty()) {
                            EmptyReviewTabCard("No inaccuracies, mistakes, or blunders found for this filter.")
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                moments.forEach { m ->
                                    KeyMomentCard(
                                        move = m,
                                        playerName = if (m.moverColor == PieceColor.WHITE) game.whiteName else game.blackName,
                                        isSelected = state.currentPly == m.ply || state.currentPly == m.ply - 1,
                                        onPracticeBefore = { scrollToBoardAndGoToPly((m.ply - 1).coerceAtLeast(0)) },
                                        onInspectAfter = { scrollToBoardAndGoToPly(m.ply) }
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    MoveNotationTable(
                        parsed = parsed,
                        analyzedMoves = state.analyzedMoves,
                        currentPly = if (state.isExploring) -1 else state.currentPly,
                        onSelectPly = ::scrollToBoardAndGoToPly
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PlayerStripBar(
    name: String,
    elo: Int,
    isWhitePiece: Boolean,
    accuracy: Double?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isWhitePiece) Color(0xFFF3F4F0) else Color(0xFF232524))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
            )
            Text(
                text = if (elo > 0) "$name ($elo)" else name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (accuracy != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "%.1f%%".format(accuracy),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HorizontalEvalGauge(
    score: EngineScore,
    modifier: Modifier = Modifier
) {
    val targetWhiteFrac = MoveClassifier.evalBarFractionWhite(score)
    val animatedFrac by animateFloatAsState(
        targetValue = targetWhiteFrac,
        animationSpec = tween(durationMillis = 260),
        label = "horizEval"
    )
    val label = score.formatShort()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF232524))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFrac)
                    .background(Color(0xFFF3F4F0))
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MoveInsightCard(
    move: AnalyzedMove,
    onTryBetter: () -> Unit
) {
    val color = gradeColor(move.grade)
    val moveNum = (move.ply + 1) / 2
    val notation = if (move.moverColor == PieceColor.WHITE) "$moveNum. ${move.san}" else "$moveNum... ${move.san}"
    val isSuboptimal = move.grade in setOf(MoveGrade.INACCURACY, MoveGrade.MISTAKE, MoveGrade.BLUNDER)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = move.grade.badge,
                        style = MaterialTheme.typography.titleSmall,
                        color = color,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$notation · ${move.grade.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isSuboptimal && move.bestMoveSan != null && move.bestMoveUci != move.uci) {
                        Text(
                            text = "Stronger move: ${move.bestMoveSan} (${move.evalBefore.formatShort()} → ${move.evalAfter.formatShort()})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Eval: ${move.evalAfter.formatShort()} · Accuracy ${move.accuracy.roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (isSuboptimal && move.bestMoveSan != null) {
                FilledTonalButton(
                    onClick = onTryBetter,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Try", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AnalysisProgressCard(
    presetLabel: String,
    progress: Int,
    total: Int,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Analyzing ($presetLabel)...", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "$progress / $total",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val frac = if (total > 0) progress.toFloat() / total.toFloat() else 0f
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun EngineTriggerCard(
    depthPreset: AnalysisDepthPreset,
    hasAnalysis: Boolean,
    isEngineAvailable: Boolean,
    analysisError: String?,
    onDepthChange: (AnalysisDepthPreset) -> Unit,
    onRunAnalysis: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (hasAnalysis) "Re-Analyze Depth" else "Offline Stockfish Review",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AnalysisDepthPreset.entries.forEachIndexed { idx, preset ->
                    SegmentedButton(
                        selected = depthPreset == preset,
                        onClick = { onDepthChange(preset) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = AnalysisDepthPreset.entries.size
                        )
                    ) {
                        Text(preset.label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Button(
                onClick = onRunAnalysis,
                enabled = isEngineAvailable,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (hasAnalysis) "Re-Analyze Game" else "Analyze Game Offline")
            }
            if (!isEngineAvailable) {
                Text(
                    text = "Stockfish native binary requires an ARM64 or ARMv7 device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
            } else if (analysisError != null) {
                Text(
                    text = analysisError,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed
                )
            }
        }
    }
}

@Composable
private fun ReviewSummaryCard(
    whiteName: String,
    blackName: String,
    whiteAccuracy: Double,
    blackAccuracy: Double,
    whiteCounts: GradeSummaryCounts,
    blackCounts: GradeSummaryCounts,
    moves: List<AnalyzedMove>,
    currentPly: Int,
    onSelectPly: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayerAccuracyCard(
                    player = whiteName,
                    sideLabel = "White",
                    accuracy = whiteAccuracy,
                    counts = whiteCounts,
                    modifier = Modifier.weight(1f)
                )
                PlayerAccuracyCard(
                    player = blackName,
                    sideLabel = "Black",
                    accuracy = blackAccuracy,
                    counts = blackCounts,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Advantage Timeline (tap to jump)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EvalTimelineChart(
                    moves = moves,
                    currentPly = currentPly,
                    onSelectPly = onSelectPly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                )
            }

            MoveQualityTable(
                whiteCounts = whiteCounts,
                blackCounts = blackCounts
            )
        }
    }
}

@Composable
private fun MoveQualityTable(
    whiteCounts: GradeSummaryCounts,
    blackCounts: GradeSummaryCounts
) {
    val rows = listOf(
        Triple(MoveGrade.BEST, whiteCounts.best, blackCounts.best),
        Triple(MoveGrade.GOOD, whiteCounts.good, blackCounts.good),
        Triple(MoveGrade.INACCURACY, whiteCounts.inaccuracy, blackCounts.inaccuracy),
        Triple(MoveGrade.MISTAKE, whiteCounts.mistake, blackCounts.mistake),
        Triple(MoveGrade.BLUNDER, whiteCounts.blunder, blackCounts.blunder)
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "White",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.22f)
                )
                Text(
                    text = "Move Quality",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(0.56f)
                )
                Text(
                    text = "Black",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.weight(0.22f)
                )
            }

            rows.forEach { (grade, wCount, bCount) ->
                val color = gradeColor(grade)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = wCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (wCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (wCount > 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.22f)
                    )
                    Row(
                        modifier = Modifier.weight(0.56f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(color.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = grade.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = grade.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = bCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (bCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (bCount > 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(0.22f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerAccuracyCard(
    player: String,
    sideLabel: String,
    accuracy: Double,
    counts: GradeSummaryCounts,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "$sideLabel · $player",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "%.1f%%".format(accuracy),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            LinearProgressIndicator(
                progress = { (accuracy / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = "★ ${counts.best}  ✓ ${counts.good}  ?! ${counts.inaccuracy}  ? ${counts.mistake}  ?? ${counts.blunder}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EvalTimelineChart(
    moves: List<AnalyzedMove>,
    currentPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val baseline = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(moves.size) {
                detectTapGestures { offset ->
                    if (moves.isNotEmpty() && size.width > 0) {
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val ply = (frac * moves.size).roundToInt().coerceIn(0, moves.size)
                        onSelectPly(ply)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        drawLine(
            color = baseline,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        if (moves.isEmpty()) return@Canvas
        val stepX = w / moves.size.toFloat()

        val linePath = Path()
        val fillPath = Path()
        val firstWin = (MoveClassifier.winPercentForWhite(moves.first().evalBefore) / 100.0).toFloat()
        val firstY = h * (1f - firstWin)
        linePath.moveTo(0f, firstY)
        fillPath.moveTo(0f, h)
        fillPath.lineTo(0f, firstY)

        moves.forEachIndexed { idx, m ->
            val x = (idx + 1) * stepX
            val winFrac = (MoveClassifier.winPercentForWhite(m.evalAfter) / 100.0).toFloat()
            val y = h * (1f - winFrac)
            linePath.lineTo(x, y)
            fillPath.lineTo(x, y)
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(path = fillPath, color = primary.copy(alpha = 0.16f))
        drawPath(
            path = linePath,
            color = primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        val curX = (currentPly.coerceIn(0, moves.size)) * stepX
        drawLine(
            color = WarningAmber,
            start = Offset(curX, 0f),
            end = Offset(curX, h),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
private fun KeyMomentCard(
    move: AnalyzedMove,
    playerName: String,
    isSelected: Boolean,
    onPracticeBefore: () -> Unit,
    onInspectAfter: () -> Unit
) {
    val color = gradeColor(move.grade)
    val moveNum = (move.ply + 1) / 2
    val notation = if (move.moverColor == PieceColor.WHITE) "$moveNum. ${move.san}" else "$moveNum... ${move.san}"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(onClick = onPracticeBefore)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(color)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = move.grade.badge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "$notation · ${move.grade.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$playerName · Eval ${move.evalBefore.formatShort()} → ${move.evalAfter.formatShort()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "-${move.winLoss.roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bestText = if (move.bestMoveSan != null) "Play instead: ${move.bestMoveSan}" else "Inspect position"
                Text(
                    text = bestText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = SuccessGreen
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onInspectAfter,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("See Move", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = onPracticeBefore,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Try Best", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveNotationTable(
    parsed: ParsedPgnGame,
    analyzedMoves: List<AnalyzedMove>,
    currentPly: Int,
    onSelectPly: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val totalPlies = parsed.moves.size
            var idx = 0
            while (idx < totalPlies) {
                val whiteMove = parsed.moves[idx]
                val whiteAnalyzed = analyzedMoves.getOrNull(idx)
                val blackMove = parsed.moves.getOrNull(idx + 1)
                val blackAnalyzed = analyzedMoves.getOrNull(idx + 1)
                val moveNumber = (idx / 2) + 1

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$moveNumber.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp)
                    )
                    MoveCell(
                        san = whiteMove.san,
                        grade = whiteAnalyzed?.grade,
                        selected = currentPly == whiteMove.ply,
                        onClick = { onSelectPly(whiteMove.ply) },
                        modifier = Modifier.weight(1f)
                    )
                    if (blackMove != null) {
                        MoveCell(
                            san = blackMove.san,
                            grade = blackAnalyzed?.grade,
                            selected = currentPly == blackMove.ply,
                            onClick = { onSelectPly(blackMove.ply) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
                idx += 2
            }
        }
    }
}

@Composable
private fun MoveCell(
    san: String,
    grade: MoveGrade?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradeCol = grade?.let { gradeColor(it) }
    val showBadge = grade in setOf(MoveGrade.INACCURACY, MoveGrade.MISTAKE, MoveGrade.BLUNDER)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = san,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        )
        if (showBadge && grade != null && gradeCol != null) {
            Text(
                text = grade.badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = gradeCol
            )
        }
    }
}

@Composable
private fun EmptyReviewTabCard(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}

private fun gradeColor(grade: MoveGrade): Color = when (grade) {
    MoveGrade.BEST -> SuccessGreen
    MoveGrade.GOOD -> Color(0xFF66BB6A)
    MoveGrade.INACCURACY -> WarningAmber
    MoveGrade.MISTAKE -> Color(0xFFEA7B2A)
    MoveGrade.BLUNDER -> ErrorRed
}
