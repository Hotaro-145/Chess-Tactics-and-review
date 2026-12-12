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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onAppThemeChange: (AppThemeMode) -> Unit,
    onBoardThemeChange: (BoardThemeId) -> Unit,
    onPieceSetChange: (PieceSetId) -> Unit,
    onAnimationSpeedChange: (BoardAnimationSpeed) -> Unit,
    onShowCoordinatesChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium
        )

        // Chessboard & Animations
        SettingsCard(title = "Chessboard & Animations") {
            Text(
                text = "Piece Movement Animations",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                BoardAnimationSpeed.entries.forEachIndexed { idx, speed ->
                    SegmentedButton(
                        selected = settings.animationSpeed == speed,
                        onClick = { onAnimationSpeedChange(speed) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = BoardAnimationSpeed.entries.size
                        )
                    ) {
                        Text(
                            when (speed) {
                                BoardAnimationSpeed.NORMAL -> "Normal"
                                BoardAnimationSpeed.FAST -> "Fast"
                                BoardAnimationSpeed.OFF -> "Off"
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Board Palette",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoardThemeId.entries.forEach { id ->
                    val palette = BoardPalettes.get(id)
                    val selected = settings.boardThemeId == id
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            )
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = shape
                            )
                            .clickable { onBoardThemeChange(id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            Row(Modifier.weight(1f)) {
                                Box(Modifier.weight(1f).size(11.dp).background(palette.lightSquare))
                                Box(Modifier.weight(1f).size(11.dp).background(palette.darkSquare))
                            }
                            Row(Modifier.weight(1f)) {
                                Box(Modifier.weight(1f).size(11.dp).background(palette.darkSquare))
                                Box(Modifier.weight(1f).size(11.dp).background(palette.lightSquare))
                            }
                        }
                        Text(id.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Piece Style",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val pieceRows = PieceSetId.entries.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pieceRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { setId ->
                            val selected = settings.pieceSetId == setId
                            val shape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = shape
                                    )
                                    .clickable { onPieceSetChange(setId) }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(Modifier.size(38.dp)) {
                                    ChessPieceIcon(
                                        piece = Piece(PieceColor.WHITE, PieceType.KNIGHT),
                                        pieceSet = setId
                                    )
                                }
                                Text(setId.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // App Theme
        SettingsCard(title = "App Theme") {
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

        // Gameplay & Feedback
        SettingsCard(title = "Gameplay & Feedback") {
            SettingToggle(
                title = "Show Board Coordinates",
                subtitle = "Display rank (1–8) and file (a–h) labels",
                checked = settings.showCoordinates,
                onCheckedChange = onShowCoordinatesChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingToggle(
                title = "Auto-Advance Next Puzzle",
                subtitle = "Automatically load the next puzzle right after solving",
                checked = settings.autoAdvanceOnSolve,
                onCheckedChange = onAutoAdvanceChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingToggle(
                title = "Sound Effects",
                subtitle = "Play move, capture, check, and solve audio",
                checked = settings.soundEnabled,
                onCheckedChange = onSoundChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingToggle(
                title = "Vibrations",
                subtitle = "Distinct tactile patterns for moves, mistakes, solves, and drills",
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsChange
            )
        }

        // Creator Profile & Hidden Easter Egg
        val uriHandler = LocalUriHandler.current
        var versionTaps by remember { mutableIntStateOf(0) }
        SettingsCard(title = "Creator & About") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { uriHandler.openUri("https://github.com/Hotaro-145") }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Creator profile",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Creator: Hotaro-145",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "github.com/Hotaro-145",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open GitHub profile",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { versionTaps++ }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Chess: Tactics and review",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "v1.0.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (versionTaps >= 3) {
                Text(
                    text = "Secret unlocked: Built offline-first with Kotlin, Compose & Stockfish by Hotaro-145.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
