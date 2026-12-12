package com.chesspuzzles.trainer.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chesspuzzles.trainer.data.TrainingMode
import com.chesspuzzles.trainer.ui.RushState
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import com.chesspuzzles.trainer.ui.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ParticleSpec(
    val angleRad: Float,
    val distanceFactor: Float,
    val radiusDp: Float,
    val color: Color,
    val isRect: Boolean,
    val spinDeg: Float
)

@Composable
fun DrillResultAnimationDialog(
    rushState: RushState,
    onPlayAgain: () -> Unit,
    onBackToRated: () -> Unit
) {
    val won = rushState.won
    val badgeScale = remember { Animatable(0.35f) }
    val burstProgress = remember { Animatable(0f) }
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(rushState.finished, won) {
        if (won) {
            badgeScale.snapTo(0.35f)
            burstProgress.snapTo(0f)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            badgeScale.snapTo(0.6f)
            badgeScale.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
            val offsets = listOf(-16f, 16f, -12f, 12f, -6f, 6f, 0f)
            for (x in offsets) {
                shakeX.animateTo(x, tween(45))
            }
        }
    }

    LaunchedEffect(rushState.finished) {
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing))
    }

    val particles = remember(won) {
        val palette = if (won) {
            listOf(SuccessGreen, Color(0xFF4ADE80), WarningAmber, Color(0xFFFACC15), Color(0xFF38BDF8))
        } else {
            listOf(ErrorRed, Color(0xFFF87171), WarningAmber)
        }
        List(26) { i ->
            val angle = (i.toFloat() / 26f) * 2f * PI.toFloat() + (i % 3) * 0.14f
            ParticleSpec(
                angleRad = angle,
                distanceFactor = 0.55f + (i % 5) * 0.12f,
                radiusDp = 4f + (i % 3) * 2.2f,
                color = palette[i % palette.size],
                isRect = i % 2 == 0,
                spinDeg = (i * 45f)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "drillPulse")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloScale"
    )

    Dialog(
        onDismissRequest = onBackToRated,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            // Animated burst behind card
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f - 40.dp.toPx())
                val p = burstProgress.value
                if (won && p > 0f && p < 1f) {
                    val maxRadius = size.minDimension * 0.48f
                    val alpha = (1f - p).coerceIn(0f, 1f)
                    for (part in particles) {
                        val r = maxRadius * p * part.distanceFactor
                        val px = center.x + cos(part.angleRad) * r
                        val py = center.y + sin(part.angleRad) * r
                        val radPx = part.radiusDp.dp.toPx()
                        if (part.isRect) {
                            rotate(part.spinDeg * p, pivot = Offset(px, py)) {
                                drawRect(
                                    color = part.color.copy(alpha = alpha),
                                    topLeft = Offset(px - radPx, py - radPx * 0.6f),
                                    size = Size(radPx * 2f, radPx * 1.2f)
                                )
                            }
                        } else {
                            drawCircle(
                                color = part.color.copy(alpha = alpha),
                                radius = radPx,
                                center = Offset(px, py)
                            )
                        }
                    }
                } else if (!won && p > 0f && p < 1f) {
                    // Expanding warning shockwave rings for loss
                    val alpha = (1f - p).coerceIn(0f, 0.7f)
                    val ringR = size.minDimension * 0.36f * p
                    drawCircle(
                        color = ErrorRed.copy(alpha = alpha),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = 4.dp.toPx() * (1f - p * 0.6f))
                    )
                    drawCircle(
                        color = ErrorRed.copy(alpha = alpha * 0.5f),
                        radius = ringR * 0.68f,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeX.value.dp.roundToPx(), 0) }
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val accent = if (won) SuccessGreen else ErrorRed
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .scale(haloScale)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f))
                        )
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .scale(badgeScale.value)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (won) Icons.Rounded.EmojiEvents else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    val headline = when {
                        won && rushState.isNewBest -> "New Record!"
                        won && rushState.mode == TrainingMode.RUSH_SURVIVAL -> "Survival Mastered!"
                        won -> "Drill Survived!"
                        rushState.strikes >= rushState.maxStrikes -> "Struck Out"
                        else -> "Time's Up"
                    }

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (won) SuccessGreen else ErrorRed
                    )

                    Text(
                        text = "${rushState.mode.label} · ${if (won) "Victory" else "Attempt Finished"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DrillStatChip("Score", "${rushState.score}", Modifier.weight(1f))
                        DrillStatChip("Strikes", "${rushState.strikes}/${rushState.maxStrikes}", Modifier.weight(1f))
                        DrillStatChip("Peak", "${rushState.currentTargetRating}", Modifier.weight(1f))
                    }

                    if (rushState.isNewBest && rushState.score > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SuccessGreen.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "New Personal Best",
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessGreen,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    Button(
                        onClick = onPlayAgain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (won) MaterialTheme.colorScheme.primary else ErrorRed
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (won) "Play Again" else "Retry Drill")
                    }

                    TextButton(
                        onClick = onBackToRated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to Rated")
                    }
                }
            }
        }
    }
}

@Composable
private fun DrillStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MilestoneCelebrationOverlay(
    milestone: Int,
    onDismiss: () -> Unit
) {
    val cardScale = remember { Animatable(0.7f) }
    val burst = remember { Animatable(0f) }

    LaunchedEffect(milestone) {
        cardScale.snapTo(0.7f)
        cardScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(milestone) {
        burst.snapTo(0f)
        burst.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
    }

    val particles = remember(milestone) {
        val colors = listOf(WarningAmber, Color(0xFFFACC15), SuccessGreen, Color(0xFF4ADE80))
        List(24) { i ->
            ParticleSpec(
                angleRad = (i.toFloat() / 24f) * 2f * PI.toFloat(),
                distanceFactor = 0.6f + (i % 4) * 0.14f,
                radiusDp = 4.5f + (i % 3) * 1.8f,
                color = colors[i % colors.size],
                isRect = i % 2 == 1,
                spinDeg = i * 35f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "milestoneGlow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f - 24.dp.toPx())
            val p = burst.value
            if (p > 0f && p < 1f) {
                val maxR = size.minDimension * 0.45f
                val alpha = (1f - p).coerceIn(0f, 1f)
                for (part in particles) {
                    val r = maxR * p * part.distanceFactor
                    val px = center.x + cos(part.angleRad) * r
                    val py = center.y + sin(part.angleRad) * r
                    val rad = part.radiusDp.dp.toPx()
                    if (part.isRect) {
                        rotate(part.spinDeg * p, pivot = Offset(px, py)) {
                            drawRect(
                                color = part.color.copy(alpha = alpha),
                                topLeft = Offset(px - rad, py - rad * 0.6f),
                                size = Size(rad * 2f, rad * 1.2f)
                            )
                        }
                    } else {
                        drawCircle(
                            color = part.color.copy(alpha = alpha),
                            radius = rad,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 8.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .scale(cardScale.value)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(pulse)
                            .clip(CircleShape)
                            .background(WarningAmber.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(WarningAmber),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "FIRST-TIME MILESTONE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "$milestone Puzzle Streak!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "You solved $milestone puzzles cleanly in a row for the very first time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Keep Going")
                }
            }
        }
    }
}
