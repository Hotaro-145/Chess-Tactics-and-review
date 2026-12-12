package com.chesspuzzles.trainer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesspuzzles.trainer.chess.Piece
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PieceType
import com.chesspuzzles.trainer.data.AppThemeMode
import com.chesspuzzles.trainer.data.BoardAnimationSpeed
import com.chesspuzzles.trainer.data.BoardThemeId
import com.chesspuzzles.trainer.data.PieceSetId
import com.chesspuzzles.trainer.data.UserSettings
import com.chesspuzzles.trainer.ui.board.ChessPieceIcon
import com.chesspuzzles.trainer.ui.theme.BoardPalettes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceBottomSheet(
    settings: UserSettings,
    onDismiss: () -> Unit,
    onAnimationSpeedChange: (BoardAnimationSpeed) -> Unit,
    onAppThemeChange: (AppThemeMode) -> Unit,
    onBoardThemeChange: (BoardThemeId) -> Unit,
    onPieceSetChange: (PieceSetId) -> Unit,
    onShowCoordinatesChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Board & Appearance",
                style = MaterialTheme.typography.headlineSmall
            )

            // Board Animations
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Piece Animations",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val speeds = BoardAnimationSpeed.entries
                    speeds.forEachIndexed { index, speed ->
                        SegmentedButton(
                            selected = settings.animationSpeed == speed,
                            onClick = { onAnimationSpeedChange(speed) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = speeds.size)
                        ) {
                            Text(
                                text = when (speed) {
                                    BoardAnimationSpeed.NORMAL -> "Normal"
                                    BoardAnimationSpeed.FAST -> "Fast"
                                    BoardAnimationSpeed.OFF -> "Off"
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Board Color Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Board Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BoardThemeId.entries.forEach { id ->
                        val palette = BoardPalettes.get(id)
                        val selected = settings.boardThemeId == id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onBoardThemeChange(id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                ) {
                                    Row(modifier = Modifier.weight(1f)) {
                                        Box(Modifier.weight(1f).size(12.dp).background(palette.lightSquare))
                                        Box(Modifier.weight(1f).size(12.dp).background(palette.darkSquare))
                                    }
                                    Row(modifier = Modifier.weight(1f)) {
                                        Box(Modifier.weight(1f).size(12.dp).background(palette.darkSquare))
                                        Box(Modifier.weight(1f).size(12.dp).background(palette.lightSquare))
                                    }
                                }
                                Text(
                                    text = id.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            // Piece Set Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Piece Style",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val rows = PieceSetId.entries.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { setId ->
                                val selected = settings.pieceSetId == setId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (selected) 2.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onPieceSetChange(setId) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(modifier = Modifier.size(38.dp)) {
                                            ChessPieceIcon(
                                                piece = Piece(PieceColor.WHITE, PieceType.KNIGHT),
                                                pieceSet = setId
                                            )
                                        }
                                        Text(
                                            text = setId.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // App Theme
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "App Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.appThemeMode == mode,
                            onClick = { onAppThemeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            QuickToggleRow("Board Coordinates", settings.showCoordinates, onShowCoordinatesChange)
            QuickToggleRow("Sound Effects", settings.soundEnabled, onSoundChange)
            QuickToggleRow("Vibrations", settings.hapticsEnabled, onHapticsChange)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun QuickToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
