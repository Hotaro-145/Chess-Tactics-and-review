package com.chesspuzzles.trainer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chesspuzzles.trainer.data.AppStatusService
import com.chesspuzzles.trainer.review.GameReviewViewModel
import com.chesspuzzles.trainer.ui.screens.AppearanceBottomSheet
import com.chesspuzzles.trainer.ui.screens.ProgressScreen
import com.chesspuzzles.trainer.ui.screens.ReviewScreen
import com.chesspuzzles.trainer.ui.screens.SectionsScreen
import com.chesspuzzles.trainer.ui.screens.SettingsScreen
import com.chesspuzzles.trainer.ui.screens.TierRoadmapScreen
import com.chesspuzzles.trainer.ui.screens.TrainScreen
import com.chesspuzzles.trainer.ui.theme.ChessTrainerTheme
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import kotlin.math.roundToInt

private const val ROUTE_TIER_ROADMAP = "tier_roadmap"

private enum class AppTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    TRAIN("train", "Train", Icons.Rounded.Extension),
    SECTIONS("sections", "Sections", Icons.Rounded.GridView),
    REVIEW("review", "Review", Icons.Rounded.AutoAwesome),
    PROGRESS("progress", "Progress", Icons.Rounded.Insights),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun AppRoot(
    viewModel: TrainerViewModel,
    reviewViewModel: GameReviewViewModel
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var statusState by remember { mutableStateOf(AppStatusService.cached(context)) }
    LaunchedEffect(Unit) {
        statusState = AppStatusService.refresh(context)
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppTab.TRAIN.route
    var showAppearanceSheet by remember { mutableStateOf(false) }

    fun navigateToTrain() {
        navController.navigate(AppTab.TRAIN.route) {
            popUpTo(AppTab.TRAIN.route) { inclusive = false }
            launchSingleTop = true
        }
    }

    ChessTrainerTheme(appThemeMode = settings.appThemeMode) {
        if (statusState.restricted) {
            val uriHandler = LocalUriHandler.current
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Warning",
                                tint = ErrorRed,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "App Blocked",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = ErrorRed
                            )
                            Text(
                                text = statusState.message.ifBlank {
                                    "Warning: You cannot use this app. It is blocked by the owner."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (statusState.storeUrl.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { uriHandler.openUri(statusState.storeUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Get Latest Version")
                                }
                            }
                        }
                    }
                }
            }
            return@ChessTrainerTheme
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (currentRoute != ROUTE_TIER_ROADMAP) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(AppTab.TRAIN.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = AppTab.TRAIN.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(AppTab.TRAIN.route) {
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    val trainState by viewModel.trainState.collectAsStateWithLifecycle()
                    TrainScreen(
                        state = trainState,
                        profile = profile,
                        settings = settings,
                        onMoveAttempt = viewModel::onMoveAttempt,
                        onHint = viewModel::requestHint,
                        onRevealSolution = viewModel::revealSolution,
                        onRetry = viewModel::retryCurrentPuzzle,
                        onFlipBoard = viewModel::flipBoard,
                        onNextPuzzle = viewModel::nextPuzzle,
                        onStepHistory = viewModel::stepHistory,
                        onReturnToRated = viewModel::startRatedMode,
                        onOpenAppearanceSheet = { showAppearanceSheet = true },
                        onRestartRush = viewModel::startPuzzleRush,
                        onDismissMilestone = viewModel::dismissMilestone
                    )
                }

                composable(AppTab.SECTIONS.route) {
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    val themeCounts by viewModel.themeCounts.collectAsStateWithLifecycle()
                    val themeStats by viewModel.themeStats.collectAsStateWithLifecycle()
                    val activeMissed by viewModel.activeMissed.collectAsStateWithLifecycle()
                    SectionsScreen(
                        playerRating = profile.rating.roundToInt(),
                        themeCounts = themeCounts,
                        themeStats = themeStats,
                        activeMissed = activeMissed,
                        onStartThemeAdaptive = { slug ->
                            viewModel.startThemeMode(slug, adaptive = true)
                            navigateToTrain()
                        },
                        onStartCustomRange = { minR, maxR, slug ->
                            viewModel.startCustomPractice(minR, maxR, slug)
                            navigateToTrain()
                        },
                        onStartMissedReview = {
                            viewModel.startMissedReviewMode()
                            navigateToTrain()
                        },
                        onStartPuzzleRush = { rushMode ->
                            viewModel.startPuzzleRush(rushMode)
                            navigateToTrain()
                        }
                    )
                }

                composable(AppTab.REVIEW.route) {
                    val reviewState by reviewViewModel.uiState.collectAsStateWithLifecycle()
                    val savedGames by reviewViewModel.savedGames.collectAsStateWithLifecycle()
                    ReviewScreen(
                        state = reviewState,
                        savedGames = savedGames,
                        settings = settings,
                        onPlatformChange = reviewViewModel::setPlatform,
                        onUsernameChange = reviewViewModel::setUsernameInput,
                        onFetchGames = reviewViewModel::fetchGames,
                        onRefreshGames = reviewViewModel::refreshNewGames,
                        onImportPgn = reviewViewModel::importCustomPgn,
                        onOpenGame = reviewViewModel::openGame,
                        onDeleteGame = reviewViewModel::deleteGame,
                        onCloseGame = reviewViewModel::closeGame,
                        onDepthChange = reviewViewModel::setDepthPreset,
                        onRunAnalysis = reviewViewModel::runOfflineAnalysis,
                        onCancelAnalysis = reviewViewModel::cancelAnalysis,
                        onGoToPly = reviewViewModel::goToPly,
                        onStepPly = reviewViewModel::stepPly,
                        onFlipBoard = reviewViewModel::flipBoard,
                        onToggleBestArrow = reviewViewModel::toggleBestArrow,
                        onBoardMove = reviewViewModel::onBoardMove,
                        onExitExploration = reviewViewModel::exitExploration,
                        summarizeGrades = reviewViewModel::summarizeGrades
                    )
                }

                composable(AppTab.PROGRESS.route) {
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    val ratedProgression by viewModel.ratedProgression.collectAsStateWithLifecycle()
                    val recentAttempts by viewModel.recentAttempts.collectAsStateWithLifecycle()
                    val themeStats by viewModel.themeStats.collectAsStateWithLifecycle()
                    val activeMissed by viewModel.activeMissed.collectAsStateWithLifecycle()
                    val rushScores by viewModel.rushScores.collectAsStateWithLifecycle()
                    ProgressScreen(
                        profile = profile,
                        ratedProgression = ratedProgression,
                        recentAttempts = recentAttempts,
                        themeStats = themeStats,
                        activeMissed = activeMissed,
                        rushScores = rushScores,
                        onDrillTheme = { slug ->
                            viewModel.startThemeMode(slug, adaptive = true)
                            navigateToTrain()
                        },
                        onStartMissedReview = {
                            viewModel.startMissedReviewMode()
                            navigateToTrain()
                        },
                        onReplayPuzzle = { lichessId ->
                            viewModel.loadSpecificPuzzle(lichessId)
                            navigateToTrain()
                        },
                        onOpenTierRoadmap = {
                            navController.navigate(ROUTE_TIER_ROADMAP) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(ROUTE_TIER_ROADMAP) {
                    val profile by viewModel.profile.collectAsStateWithLifecycle()
                    TierRoadmapScreen(
                        currentRating = profile.rating.roundToInt(),
                        peakRating = profile.peakRating,
                        onBack = { navController.popBackStack() },
                        onTrainNow = {
                            viewModel.startRatedMode()
                            navigateToTrain()
                        }
                    )
                }

                composable(AppTab.SETTINGS.route) {
                    SettingsScreen(
                        settings = settings,
                        onAppThemeChange = viewModel::setAppThemeMode,
                        onBoardThemeChange = viewModel::setBoardThemeId,
                        onPieceSetChange = viewModel::setPieceSetId,
                        onAnimationSpeedChange = viewModel::setAnimationSpeed,
                        onShowCoordinatesChange = viewModel::setShowCoordinates,
                        onSoundChange = viewModel::setSoundEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onAutoAdvanceChange = viewModel::setAutoAdvance
                    )
                }
            }

            if (showAppearanceSheet) {
                AppearanceBottomSheet(
                    settings = settings,
                    onDismiss = { showAppearanceSheet = false },
                    onAnimationSpeedChange = viewModel::setAnimationSpeed,
                    onAppThemeChange = viewModel::setAppThemeMode,
                    onBoardThemeChange = viewModel::setBoardThemeId,
                    onPieceSetChange = viewModel::setPieceSetId,
                    onShowCoordinatesChange = viewModel::setShowCoordinates,
                    onSoundChange = viewModel::setSoundEnabled,
                    onHapticsChange = viewModel::setHapticsEnabled
                )
            }
        }
    }
}
