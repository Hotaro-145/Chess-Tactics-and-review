package com.chesspuzzles.trainer.ui.theme

import androidx.compose.ui.graphics.Color
import com.chesspuzzles.trainer.data.BoardThemeId

data class BoardPalette(
    val id: BoardThemeId,
    val lightSquare: Color,
    val darkSquare: Color,
    val lastMoveLight: Color,
    val lastMoveDark: Color,
    val selectedSquare: Color,
    val hintSource: Color,
    val hintTarget: Color,
    val coordinateOnLight: Color,
    val coordinateOnDark: Color
)

object BoardPalettes {
    val all: Map<BoardThemeId, BoardPalette> = mapOf(
        BoardThemeId.TOURNAMENT_GREEN to BoardPalette(
            id = BoardThemeId.TOURNAMENT_GREEN,
            lightSquare = Color(0xFFEEEED2),
            darkSquare = Color(0xFF769656),
            lastMoveLight = Color(0xFFF6F669),
            lastMoveDark = Color(0xFFBACA2B),
            selectedSquare = Color(0x99F5F682),
            hintSource = Color(0xAA4A90E2),
            hintTarget = Color(0xAA2E8B57),
            coordinateOnLight = Color(0xFF5D7A41),
            coordinateOnDark = Color(0xFFEEEED2)
        ),
        BoardThemeId.CLASSIC_WOOD to BoardPalette(
            id = BoardThemeId.CLASSIC_WOOD,
            lightSquare = Color(0xFFF0D9B5),
            darkSquare = Color(0xFFB58863),
            lastMoveLight = Color(0xFFCDD26A),
            lastMoveDark = Color(0xFFAAA23A),
            selectedSquare = Color(0x99E5C158),
            hintSource = Color(0xAA3A7CA5),
            hintTarget = Color(0xAA2E8B57),
            coordinateOnLight = Color(0xFF8C6239),
            coordinateOnDark = Color(0xFFF0D9B5)
        ),
        BoardThemeId.LICHESS_BROWN to BoardPalette(
            id = BoardThemeId.LICHESS_BROWN,
            lightSquare = Color(0xFFEBD3B0),
            darkSquare = Color(0xFF9C6E49),
            lastMoveLight = Color(0xFFD6CE66),
            lastMoveDark = Color(0xFFAF9E3B),
            selectedSquare = Color(0x99E8D258),
            hintSource = Color(0xAA3B82F6),
            hintTarget = Color(0xAA10B981),
            coordinateOnLight = Color(0xFF7A5234),
            coordinateOnDark = Color(0xFFEBD3B0)
        ),
        BoardThemeId.SLATE_OCEAN to BoardPalette(
            id = BoardThemeId.SLATE_OCEAN,
            lightSquare = Color(0xFFDEE3E6),
            darkSquare = Color(0xFF8CA2AD),
            lastMoveLight = Color(0xFFC5DCE6),
            lastMoveDark = Color(0xFF6B9BB5),
            selectedSquare = Color(0x9992C5EB),
            hintSource = Color(0xAA2563EB),
            hintTarget = Color(0xAA059669),
            coordinateOnLight = Color(0xFF5E737D),
            coordinateOnDark = Color(0xFFDEE3E6)
        ),
        BoardThemeId.WALNUT to BoardPalette(
            id = BoardThemeId.WALNUT,
            lightSquare = Color(0xFFE6D0B1),
            darkSquare = Color(0xFF7B5035),
            lastMoveLight = Color(0xFFD6C968),
            lastMoveDark = Color(0xFFA89438),
            selectedSquare = Color(0x99E5C158),
            hintSource = Color(0xAA4A90E2),
            hintTarget = Color(0xAA2E8B57),
            coordinateOnLight = Color(0xFF643F28),
            coordinateOnDark = Color(0xFFE6D0B1)
        ),
        BoardThemeId.MIDNIGHT_INDIGO to BoardPalette(
            id = BoardThemeId.MIDNIGHT_INDIGO,
            lightSquare = Color(0xFFCBD4E1),
            darkSquare = Color(0xFF475569),
            lastMoveLight = Color(0xFFA7C4DF),
            lastMoveDark = Color(0xFF5F7FA3),
            selectedSquare = Color(0x9980B3FF),
            hintSource = Color(0xAA38BDF8),
            hintTarget = Color(0xAA34D399),
            coordinateOnLight = Color(0xFF334155),
            coordinateOnDark = Color(0xFFCBD4E1)
        )
    )

    fun get(id: BoardThemeId): BoardPalette = all[id] ?: all.getValue(BoardThemeId.TOURNAMENT_GREEN)
}
