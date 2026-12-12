package com.chesspuzzles.trainer.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.data.SavedGameEntity
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.review.AnalysisDepthPreset
import com.chesspuzzles.trainer.review.AnalyzedMove
import com.chesspuzzles.trainer.review.EngineScore
import com.chesspuzzles.trainer.review.GamePlatform
import com.chesspuzzles.trainer.review.GradeSummaryCounts
import com.chesspuzzles.trainer.review.MoveClassifier
import com.chesspuzzles.trainer.review.MoveGrade
import com.chesspuzzles.trainer.review.ReviewUiState
import com.chesspuzzles.trainer.ui.board.ChessBoardView
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import com.chesspuzzles.trainer.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val GameRowShape = RoundedCornerShape(14.dp)

private enum class MatchOutcome { WIN, LOSS, NEUTRAL }

@Immutable
private data class SavedGameUiModel(
    val entity: SavedGameEntity,
    val title: String,
    val metaLine: String,
    val accuracyLine: String?,
    val outcome: MatchOutcome
)

@Composable
fun ReviewScreen(
    state: ReviewUiState,
    savedGames: List<SavedGameEntity>,
    settings: UserSettings,
    onPlatformChange: (GamePlatform) -> Unit,
    onUsernameChange: (String) -> Unit,
    onFetchGames: () -> Unit,
    onRefreshGames: () -> Unit,
    onImportPgn: (String) -> Unit,
    onOpenGame: (SavedGameEntity) -> Unit,
    onDeleteGame: (String) -> Unit,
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
    val selected = state.selectedGame
    if (selected == null || state.parsedGame == null) {
        GamesHubContent(
            state = state,
            savedGames = savedGames,
            onPlatformChange = onPlatformChange,
            onUsernameChange = onUsernameChange,
            onFetchGames = onFetchGames,
            onRefreshGames = onRefreshGames,
            onImportPgn = onImportPgn,
            onOpenGame = onOpenGame,
            onDeleteGame = onDeleteGame,
            modifier = modifier
        )
    } else {
        GameAnalysisWorkspace(
            state = state,
            game = selected,
            settings = settings,
            onCloseGame = onCloseGame,
            onDepthChange = onDepthChange,
            onRunAnalysis = onRunAnalysis,
            onCancelAnalysis = onCancelAnalysis,
            onGoToPly = onGoToPly,
            onStepPly = onStepPly,
            onFlipBoard = onFlipBoard,
            onToggleBestArrow = onToggleBestArrow,
            onBoardMove = onBoardMove,
            onExitExploration = onExitExploration,
            summarizeGrades = summarizeGrades,
            modifier = modifier
        )
    }
}

@Composable
private fun GamesHubContent(
    state: ReviewUiState,
    savedGames: List<SavedGameEntity>,
    onPlatformChange: (GamePlatform) -> Unit,
    onUsernameChange: (String) -> Unit,
    onFetchGames: () -> Unit,
    onRefreshGames: () -> Unit,
    onImportPgn: (String) -> Unit,
    onOpenGame: (SavedGameEntity) -> Unit,
    onDeleteGame: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPgnDialog by remember { mutableStateOf(false) }
    var pgnInput by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    val gameRows = remember(savedGames) {
        savedGames.map { g ->
            val wElo = if (g.whiteElo > 0) " (${g.whiteElo})" else ""
            val bElo = if (g.blackElo > 0) " (${g.blackElo})" else ""
            val dateStr = if (g.playedAtMs > 0) dateFormat.format(Date(g.playedAtMs)) else ""
            val openingText = g.opening.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
            val q = g.queriedUsername.trim()
            val outcome = when {
                q.isNotEmpty() && g.whiteName.equals(q, ignoreCase = true) -> when (g.result) {
                    "1-0" -> MatchOutcome.WIN
                    "0-1" -> MatchOutcome.LOSS
                    else -> MatchOutcome.NEUTRAL
                }
                q.isNotEmpty() && g.blackName.equals(q, ignoreCase = true) -> when (g.result) {
                    "0-1" -> MatchOutcome.WIN
                    "1-0" -> MatchOutcome.LOSS
                    else -> MatchOutcome.NEUTRAL
                }
                else -> MatchOutcome.NEUTRAL
            }
            SavedGameUiModel(
                entity = g,
                title = "${g.whiteName}$wElo vs ${g.blackName}$bElo",
                metaLine = "${g.platform} · ${g.timeClass} · $dateStr$openingText",
                accuracyLine = if (g.analyzed) {
                    "Analyzed (D${g.analysisDepth}) · W ${g.whiteAccuracy.roundToInt()}% / B ${g.blackAccuracy.roundToInt()}%"
                } else {
                    null
                },
                outcome = outcome
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "review_title", contentType = "title") {
            Text(
                text = "Game Review",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        item(key = "import_card", contentType = "import_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Fetch Online Games & Review Offline",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        GamePlatform.entries.forEachIndexed { idx, plat ->
                            SegmentedButton(
                                selected = state.platform == plat,
                                onClick = { onPlatformChange(plat) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = GamePlatform.entries.size
                                )
                            ) {
                                Text(plat.label, maxLines = 1)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.usernameInput,
                        onValueChange = onUsernameChange,
                        label = { Text("${state.platform.label} Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onFetchGames,
                            enabled = !state.isFetching,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isFetching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            val fetchLabel = when {
                                state.isFetching && state.fetchedCountSoFar > 0 -> "Fetching (${state.fetchedCountSoFar})..."
                                state.isFetching -> "Fetching..."
                                else -> "Fetch Games"
                            }
                            Text(fetchLabel)
                        }

                        OutlinedButton(
                            onClick = { showPgnDialog = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PGN")
                        }
                    }

                    if (state.fetchError != null) {
                        Text(
                            text = state.fetchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed
                        )
                    } else if (state.fetchStatus != null) {
                        Text(
                            text = state.fetchStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen
                        )
                    }
                }
            }
        }

        item(key = "saved_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (gameRows.isEmpty()) "No Saved Games Yet" else "Saved Games (${gameRows.size}/100)",
                    style = MaterialTheme.typography.titleMedium
                )
                FilledTonalButton(
                    onClick = onRefreshGames,
                    enabled = !state.isFetching,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh new games",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        items(
            items = gameRows,
            key = { it.entity.gameId },
            contentType = { "saved_game_row" }
        ) { row ->
            SavedGameRow(
                row = row,
                onOpen = onOpenGame,
                onDelete = onDeleteGame
            )
        }

        item(key = "hub_spacer", contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }

    if (showPgnDialog) {
        AlertDialog(
            onDismissRequest = { showPgnDialog = false },
            title = { Text("Paste PGN") },
            text = {
                OutlinedTextField(
                    value = pgnInput,
                    onValueChange = { pgnInput = it },
                    placeholder = { Text("1. e4 e5 2. Nf3 Nc6 ...") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPgnDialog = false
                        onImportPgn(pgnInput)
                        pgnInput = ""
                    }
                ) { Text("Load Game") }
            },
            dismissButton = {
                TextButton(onClick = { showPgnDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private val ResultBadgeShape = RoundedCornerShape(8.dp)

@Composable
private fun SavedGameRow(
    row: SavedGameUiModel,
    onOpen: (SavedGameEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    val bgColor = when (row.outcome) {
        MatchOutcome.WIN -> SuccessGreen.copy(alpha = 0.13f)
        MatchOutcome.LOSS -> ErrorRed.copy(alpha = 0.12f)
        MatchOutcome.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when (row.outcome) {
        MatchOutcome.WIN -> SuccessGreen.copy(alpha = 0.45f)
        MatchOutcome.LOSS -> ErrorRed.copy(alpha = 0.40f)
        MatchOutcome.NEUTRAL -> Color.Transparent
    }
    val badgeBg = when (row.outcome) {
        MatchOutcome.WIN -> SuccessGreen.copy(alpha = 0.22f)
        MatchOutcome.LOSS -> ErrorRed.copy(alpha = 0.20f)
        MatchOutcome.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeTextColor = when (row.outcome) {
        MatchOutcome.WIN -> SuccessGreen
        MatchOutcome.LOSS -> ErrorRed
        MatchOutcome.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GameRowShape)
            .background(bgColor)
            .then(
                if (row.outcome != MatchOutcome.NEUTRAL) {
                    Modifier.border(1.dp, borderColor, GameRowShape)
                } else {
                    Modifier
                }
            )
            .clickable { onOpen(row.entity) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = row.metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (row.accuracyLine != null) {
                Text(
                    text = row.accuracyLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(ResultBadgeShape)
                .background(badgeBg)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = row.entity.result,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeTextColor
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(ResultBadgeShape)
                .clickable { onDelete(row.entity.gameId) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "Delete game",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
