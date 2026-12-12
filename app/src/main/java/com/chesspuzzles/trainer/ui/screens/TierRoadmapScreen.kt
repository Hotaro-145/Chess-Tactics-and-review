package com.chesspuzzles.trainer.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.chesspuzzles.trainer.rating.SkillTier
import com.chesspuzzles.trainer.ui.theme.SuccessGreen
import kotlin.math.roundToInt

private val PATH_OFFSETS = listOf(0f, 0.24f, 0f, -0.24f, 0f, 0.24f, 0f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TierRoadmapScreen(
    currentRating: Int,
    peakRating: Int,
    onBack: () -> Unit,
    onTrainNow: () -> Unit
) {
    val tiers = SkillTier.entries
    val currentTier = SkillTier.forRating(currentRating)
    val currentIdx = tiers.indexOf(currentTier)
    val tierProgress = SkillTier.progressInTier(currentRating)
    val nextTier = SkillTier.nextTier(currentRating)

    var selectedTier by remember { mutableStateOf(currentTier) }
    val listState = rememberLazyListState()

    LaunchedEffect(currentIdx) {
        listState.scrollToItem(index = (currentIdx - 1).coerceAtLeast(0))
    }

    val infiniteTransition = rememberInfiniteTransition(label = "currentTierHalo")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Skill Tier Roadmap") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = "$currentRating · ${currentTier.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedTier.title} (${selectedTier.ratingRangeLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedTier.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onTrainNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (nextTier != null) {
                                "Train Now (${nextTier.minRating - currentRating} pts to ${nextTier.title})"
                            } else {
                                "Train Now (Grandmaster Tier)"
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val containerWidth = maxWidth
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "roadmap_header", contentType = "header") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Your Progression Path",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Current: $currentRating · Peak: $peakRating",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${currentIdx + 1} / ${tiers.size}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = tiers,
                    key = { _, t -> t.name },
                    contentType = { _, _ -> "tier_node" }
                ) { idx, tier ->
                    val isCompleted = idx < currentIdx
                    val isCurrent = idx == currentIdx
                    val isLocked = idx > currentIdx
                    val offsetFrac = PATH_OFFSETS.getOrElse(idx) { 0f }
                    val xShift = (containerWidth - 32.dp) * offsetFrac

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .offset(x = xShift)
                                .clickable { selectedTier = tier },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isCurrent) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                ) {
                                    Text(
                                        text = "CURRENT TIER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(if (isCurrent) 96.dp else 78.dp)
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(92.dp)
                                            .scale(haloScale)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    )
                                    val arcColor = MaterialTheme.colorScheme.primary
                                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    Canvas(modifier = Modifier.size(86.dp)) {
                                        drawArc(
                                            color = trackColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = arcColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f * tierProgress,
                                            useCenter = false,
                                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }

                                val nodeSize = if (isCurrent) 68.dp else 64.dp
                                val nodeBg = when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    isCompleted -> SuccessGreen
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                                val borderColor = if (selectedTier == tier && !isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                }

                                Box(
                                    modifier = Modifier
                                        .size(nodeSize)
                                        .clip(CircleShape)
                                        .background(nodeBg)
                                        .border(2.dp, borderColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val icon = when {
                                        tier == SkillTier.GRANDMASTER -> Icons.Rounded.EmojiEvents
                                        isCompleted -> Icons.Rounded.Check
                                        isCurrent -> Icons.Rounded.Star
                                        else -> Icons.Rounded.Lock
                                    }
                                    val tint = if (isLocked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        Color.White
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tier.title,
                                        tint = tint,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Text(
                                text = tier.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isLocked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = tier.ratingRangeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        // Winding connector curve to next tier
                        if (idx < tiers.lastIndex) {
                            val nextOffsetFrac = PATH_OFFSETS.getOrElse(idx + 1) { 0f }
                            val connectorColor = if (idx < currentIdx) {
                                SuccessGreen
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                            val isDashed = idx >= currentIdx

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                val startX = size.width * (0.5f + offsetFrac)
                                val endX = size.width * (0.5f + nextOffsetFrac)
                                val path = Path().apply {
                                    moveTo(startX, 0f)
                                    cubicTo(
                                        startX, size.height * 0.55f,
                                        endX, size.height * 0.45f,
                                        endX, size.height
                                    )
                                }
                                drawPath(
                                    path = path,
                                    color = connectorColor,
                                    style = Stroke(
                                        width = 4.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = if (isDashed) {
                                            PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                                        } else {
                                            null
                                        }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
