package com.chesspuzzles.trainer.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "user_settings")

val STREAK_MILESTONES = listOf(10, 20, 30, 50, 75, 100, 150, 200)

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

enum class BoardThemeId(val label: String) {
    CLASSIC_WOOD("Classic Wood"),
    TOURNAMENT_GREEN("Tournament Green"),
    LICHESS_BROWN("Lichess Brown"),
    SLATE_OCEAN("Slate Ocean"),
    WALNUT("Walnut"),
    MIDNIGHT_INDIGO("Midnight Indigo")
}

enum class PieceSetId(val label: String, val assetDir: String) {
    NEO("Neo", "neo"),
    CLASSIC("Classic", "classic"),
    CHESSNUT("Chessnut", "chessnut"),
    MERIDA("Merida", "merida"),
    CALIFORNIA("California", "california"),
    KOSAL("Kosal", "kosal")
}

enum class BoardAnimationSpeed(val label: String, val durationMs: Int) {
    NORMAL("Normal", 180),
    FAST("Fast", 90),
    OFF("Off (Instant)", 0)
}

data class UserSettings(
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val boardThemeId: BoardThemeId = BoardThemeId.TOURNAMENT_GREEN,
    val pieceSetId: PieceSetId = PieceSetId.NEO,
    val animationSpeed: BoardAnimationSpeed = BoardAnimationSpeed.NORMAL,
    val showCoordinates: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoAdvanceOnSolve: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val APP_THEME = stringPreferencesKey("app_theme")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val PIECE_SET = stringPreferencesKey("piece_set")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
        val UNLOCKED_MILESTONES = stringSetPreferencesKey("unlocked_streak_milestones")
    }

    val unlockedMilestones: Flow<Set<Int>> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.UNLOCKED_MILESTONES]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            appThemeMode = prefs[Keys.APP_THEME]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            boardThemeId = prefs[Keys.BOARD_THEME]?.let { runCatching { BoardThemeId.valueOf(it) }.getOrNull() }
                ?: BoardThemeId.TOURNAMENT_GREEN,
            pieceSetId = prefs[Keys.PIECE_SET]?.let { runCatching { PieceSetId.valueOf(it) }.getOrNull() }
                ?: PieceSetId.NEO,
            animationSpeed = prefs[Keys.ANIMATION_SPEED]?.let { runCatching { BoardAnimationSpeed.valueOf(it) }.getOrNull() }
                ?: BoardAnimationSpeed.NORMAL,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            autoAdvanceOnSolve = prefs[Keys.AUTO_ADVANCE] ?: true
        )
    }

    suspend fun unlockMilestone(milestone: Int) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.UNLOCKED_MILESTONES] ?: emptySet()
            prefs[Keys.UNLOCKED_MILESTONES] = current + milestone.toString()
        }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.APP_THEME] = mode.name }
    }

    suspend fun setBoardThemeId(id: BoardThemeId) {
        context.settingsDataStore.edit { it[Keys.BOARD_THEME] = id.name }
    }

    suspend fun setPieceSetId(id: PieceSetId) {
        context.settingsDataStore.edit { it[Keys.PIECE_SET] = id.name }
    }

    suspend fun setAnimationSpeed(speed: BoardAnimationSpeed) {
        context.settingsDataStore.edit { it[Keys.ANIMATION_SPEED] = speed.name }
    }

    suspend fun setShowCoordinates(show: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_COORDINATES] = show }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoAdvance(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_ADVANCE] = enabled }
    }
}
