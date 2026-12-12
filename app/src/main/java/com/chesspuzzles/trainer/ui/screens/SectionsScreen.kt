package com.chesspuzzles.trainer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.runtime.Immutable
import com.chesspuzzles.trainer.data.MissedPuzzleEntity
import com.chesspuzzles.trainer.data.ThemeCatalog
import com.chesspuzzles.trainer.data.ThemeCategory
import com.chesspuzzles.trainer.data.ThemeDefinition
import com.chesspuzzles.trainer.data.ThemeStatsEntity
import com.chesspuzzles.trainer.data.TrainingMode
import java.text.NumberFormat
import kotlin.math.roundToInt

private val ThemeCardShape = RoundedCornerShape(14.dp)

@Immutable
private data class ThemeRowUiModel(
    val theme: ThemeDefinition,
    val countLabel: String?,
    val accuracyLabel: String?
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SectionsScreen(
    playerRating: Int,
    themeCounts: Map<String, Int>,
    themeStats: List<ThemeStatsEntity>,
    activeMissed: List<MissedPuzzleEntity>,
    onStartThemeAdaptive: (String) -> Unit,
    onStartCustomRange: (minRating: Int, maxRating: Int, themeSlug: String?) -> Unit,
    onStartMissedReview: () -> Unit,
    onStartPuzzleRush: (TrainingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ThemeCategory?>(null) }
    var customSliderExpanded by remember { mutableStateOf(false) }
    var customMinRating by remember { mutableStateOf(800) }
    var customMaxRating by remember { mutableStateOf(1800) }
    var sheetTheme by remember { mutableStateOf<ThemeDefinition?>(null) }
    var sheetMinRating by remember { mutableStateOf(800) }
    var sheetMaxRating by remember { mutableStateOf(1800) }

    val intFormat = remember { NumberFormat.getIntegerInstance() }
    val statsBySlug = remember(themeStats) { themeStats.associateBy { it.themeSlug } }

    val groupedRows = remember(searchQuery, selectedCategory, themeCounts, statsBySlug) {
        val q = searchQuery.trim()
        ThemeCatalog.allThemes
            .asSequence()
            .filter { theme ->
                val count = themeCounts[theme.slug] ?: 0
                val matchesCount = themeCounts.isEmpty() || count > 0
                val matchesCat = selectedCategory == null || theme.category == selectedCategory
                val matchesSearch = q.isEmpty() ||
                    theme.title.contains(q, ignoreCase = true) ||
                    theme.description.contains(q, ignoreCase = true) ||
                    theme.slug.contains(q, ignoreCase = true)
                matchesCount && matchesCat && matchesSearch
            }
            .map { theme ->
                val count = themeCounts[theme.slug] ?: 0
                val stat = statsBySlug[theme.slug]
                ThemeRowUiModel(
                    theme = theme,
                    countLabel = if (count > 0) "${intFormat.format(count)} puzzles" else null,
                    accuracyLabel = if (stat != null && stat.attempted > 0) {
                        val pct = ((stat.solvedClean * 100f) / stat.attempted).roundToInt()
                        "$pct% (${stat.estimatedRating})"
                    } else {
                        null
                    }
                )
            }
            .groupBy { it.theme.category }
    }

    val openThemeSheet: (ThemeDefinition) -> Unit = remember(playerRating) {
        { theme ->
            sheetMinRating = ((playerRating - 200) / 50 * 50).coerceIn(400, 2800)
            sheetMaxRating = ((playerRating + 200) / 50 * 50).coerceIn(sheetMinRating, 2800)
            sheetTheme = theme
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "screen_title", contentType = "screen_title") {
            Text(
                text = "Training Sections",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // Quick modes: Missed Review + Puzzle Rush + Custom Range
        item(key = "quick_modes", contentType = "quick_modes") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onStartMissedReview() }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Replay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Missed Queue",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = if (activeMissed.isEmpty()) "0 pending" else "${activeMissed.size} to master",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { customSliderExpanded = !customSliderExpanded }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Custom Range",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "$customMinRating–$customMaxRating",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Custom Rating Range Card (when expanded)
                if (customSliderExpanded) {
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
                                Text("Unrated Practice Range", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "$customMinRating – $customMaxRating",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            RatingRangeControls(
                                minRating = customMinRating,
                                maxRating = customMaxRating,
                                onRangeChange = { newMin, newMax ->
                                    customMinRating = newMin
                                    customMaxRating = newMax
                                }
                            )
                            Button(
                                onClick = {
                                    onStartCustomRange(customMinRating, customMaxRating, null)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Start Custom Practice")
                            }
                        }
                    }
                }

                // Puzzle Rush Row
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
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Puzzle Rush", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Ramps from 600+",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onStartPuzzleRush(TrainingMode.RUSH_3M) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) { Text("3 Min") }
                            FilledTonalButton(
                                onClick = { onStartPuzzleRush(TrainingMode.RUSH_5M) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) { Text("5 Min") }
                            FilledTonalButton(
                                onClick = { onStartPuzzleRush(TrainingMode.RUSH_SURVIVAL) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) { Text("Survival") }
                        }
                    }
                }
            }
        }

        // Search & Category Chips
        item(key = "search_filters", contentType = "search_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search mate in 2, attraction, zugzwang...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") }
                    )
                    ThemeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = {
                                Text(
                                    when (cat) {
                                        ThemeCategory.CHECKMATES -> "Checkmates"
                                        ThemeCategory.TACTICS -> "Tactics"
                                        ThemeCategory.PHASES_ENDGAMES -> "Endgames"
                                        ThemeCategory.LENGTH_GOAL -> "Length & Goal"
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }

        // Categorized Sections
        ThemeCategory.entries.forEach { category ->
            val itemsInCat = groupedRows[category].orEmpty()
            if (itemsInCat.isNotEmpty()) {
                item(key = "header_${category.name}", contentType = "header") {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(
                    items = itemsInCat,
                    key = { it.theme.slug },
                    contentType = { "theme_row" }
                ) { model ->
                    ThemeRowCard(
                        model = model,
                        onThemeClick = openThemeSheet
                    )
                }
            }
        }

        item(key = "bottom_spacer", contentType = "spacer") { Spacer(Modifier.height(16.dp)) }
    }

    // Section launch sheet: Adaptive vs Custom Difficulty Range
    val chosen = sheetTheme
    if (chosen != null) {
        ModalBottomSheet(
            onDismissRequest = { sheetTheme = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(chosen.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    chosen.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val count = themeCounts[chosen.slug] ?: 0
                if (count > 0) {
                    Text(
                        text = "%,d puzzles available offline".format(count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = {
                        val slug = chosen.slug
                        sheetTheme = null
                        onStartThemeAdaptive(slug)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Train at My Level (~$playerRating)")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom Rating Range", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "$sheetMinRating – $sheetMaxRating",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                RatingRangeControls(
                    minRating = sheetMinRating,
                    maxRating = sheetMaxRating,
                    onRangeChange = { newMin, newMax ->
                        sheetMinRating = newMin
                        sheetMaxRating = newMax
                    }
                )
                OutlinedButton(
                    onClick = {
                        val slug = chosen.slug
                        sheetTheme = null
                        onStartCustomRange(sheetMinRating, sheetMaxRating, slug)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Practice Selected Range")
                }
            }
        }
    }
}

@Composable
private fun RatingRangeControls(
    minRating: Int,
    maxRating: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SingleBoundSliderRow(
            label = "Min",
            value = minRating,
            onValueChange = { next ->
                val clamped = next.coerceIn(400, 2800)
                onRangeChange(clamped, maxOf(maxRating, clamped))
            }
        )
        SingleBoundSliderRow(
            label = "Max",
            value = maxRating,
            onValueChange = { next ->
                val clamped = next.coerceIn(400, 2800)
                onRangeChange(minOf(minRating, clamped), clamped)
            }
        )
    }
}

@Composable
private fun SingleBoundSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(68.dp)
        )
        FilledTonalIconButton(
            onClick = { onValueChange((value - 50).coerceAtLeast(400)) },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(16.dp))
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / 50f).roundToInt() * 50).coerceIn(400, 2800)
                onValueChange(snapped)
            },
            valueRange = 400f..2800f,
            modifier = Modifier.weight(1f)
        )
        FilledTonalIconButton(
            onClick = { onValueChange((value + 50).coerceAtMost(2800)) },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ThemeRowCard(
    model: ThemeRowUiModel,
    onThemeClick: (ThemeDefinition) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onThemeClick(model.theme) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = model.theme.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = model.theme.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (model.countLabel != null || model.accuracyLabel != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (model.countLabel != null) {
                        Text(
                            text = model.countLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (model.accuracyLabel != null) {
                        Text(
                            text = model.accuracyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
