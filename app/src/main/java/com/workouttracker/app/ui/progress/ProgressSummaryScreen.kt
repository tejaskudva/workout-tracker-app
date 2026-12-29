package com.workouttracker.app.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.workouttracker.app.domain.BodyMetricsCalculator
import com.workouttracker.app.domain.ChartRange
import com.workouttracker.app.domain.ExerciseProgressSummary
import com.workouttracker.app.domain.ExerciseTaxonomy
import com.workouttracker.app.domain.ProgressAnalytics
import com.workouttracker.app.domain.ProgressMetric
import com.workouttracker.app.domain.WeightFormatter
import com.workouttracker.app.ui.charts.MiniSparkline
import com.workouttracker.app.ui.charts.StockLineChart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressSummaryScreen(
    summaries: List<ExerciseProgressSummary>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("all") }
    var selectedExerciseId by remember { mutableStateOf<Long?>(null) }

    val selectedExercise = remember(summaries, selectedExerciseId) {
        summaries.firstOrNull { it.exerciseId == selectedExerciseId }
    }

    if (selectedExercise != null) {
        ExerciseProgressDetailScreen(
            summary = selectedExercise,
            onBack = { selectedExerciseId = null },
            modifier = modifier
        )
        return
    }

    val categories = remember(summaries) {
        listOf("all") + summaries.map { it.primaryTag }.distinct().sorted()
    }
    val visibleSummaries = remember(summaries, selectedCategory) {
        if (selectedCategory == "all") summaries
        else summaries.filter { it.primaryTag == selectedCategory }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Progressive Overload",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (summaries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "No workouts recorded yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Log weights on your daily workout screen to unlock progress charts and zoom ranges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories, key = { it }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(if (cat == "all") "All (${summaries.size})" else ExerciseTaxonomy.formatTag(cat))
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleSummaries, key = { it.exerciseId }) { summary ->
                    val delta = summary.overallDelta
                    val deltaColor = when {
                        delta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        delta.absoluteChange > 0 -> MaterialTheme.colorScheme.primary
                        delta.absoluteChange < 0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Card(
                        onClick = { selectedExerciseId = summary.exerciseId },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = summary.exerciseName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    add(ExerciseTaxonomy.formatTag(summary.primaryTag))
                                    add("${summary.sessionCount} ${if (summary.sessionCount == 1) "session" else "sessions"}")
                                }
                                Text(
                                    text = meta.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            MiniSparkline(
                                points = summary.weightSeries,
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(28.dp),
                                lineColor = deltaColor
                            )

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${WeightFormatter.formatWeight(summary.latestWeight)} ${summary.unit}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (delta != null) {
                                    val sign = if (delta.absoluteChange > 0) "+" else ""
                                    Text(
                                        text = "$sign${WeightFormatter.formatWeight(delta.absoluteChange)} ${summary.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = deltaColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                } else {
                                    Text(
                                        text = "1st log",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseProgressDetailScreen(
    summary: ExerciseProgressSummary,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMetric by remember { mutableStateOf(ProgressMetric.WEIGHT) }
    var selectedRange by remember { mutableStateOf(ChartRange.ALL) }
    var scrubbedIndex by remember { mutableStateOf<Int?>(null) }

    val fullSeries = remember(summary, selectedMetric) {
        when (selectedMetric) {
            ProgressMetric.WEIGHT -> summary.weightSeries
            ProgressMetric.EST_1RM -> summary.e1rmSeries
            ProgressMetric.VOLUME -> summary.volumeSeries
        }
    }
    val availableRanges = remember(fullSeries) {
        ProgressAnalytics.availableRanges(fullSeries)
    }
    val effectiveRange = if (selectedRange in availableRanges) selectedRange else ChartRange.ALL
    val filteredSeries = remember(fullSeries, effectiveRange) {
        ProgressAnalytics.filterByRange(fullSeries, effectiveRange)
    }
    val delta = remember(filteredSeries) {
        ProgressAnalytics.computeDelta(filteredSeries)
    }
    val scrubbedPoint = scrubbedIndex?.let { filteredSeries.getOrNull(it) }
    val headlinePoint = scrubbedPoint ?: filteredSeries.lastOrNull()

    val unitSuffix = when (selectedMetric) {
        ProgressMetric.VOLUME -> "${summary.unit}·rep"
        else -> summary.unit
    }
    val deltaColor: Color = when {
        delta == null -> MaterialTheme.colorScheme.onSurfaceVariant
        delta.absoluteChange > 0 -> MaterialTheme.colorScheme.primary
        delta.absoluteChange < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = summary.exerciseName,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ExerciseTaxonomy.formatTag(summary.primaryTag) +
                                (summary.equipment?.let { " · ${ExerciseTaxonomy.formatTag(it)}" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stock-ticker style header
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = headlinePoint?.let {
                                "${BodyMetricsCalculator.formatOneDecimal(it.value)} $unitSuffix"
                            } ?: "—",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (scrubbedPoint != null) {
                            Text(
                                text = WeightFormatter.formatDateLabel(scrubbedPoint.date) +
                                    if (scrubbedPoint.subtitle.isNotBlank()) " · ${scrubbedPoint.subtitle}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (delta != null) {
                            val sign = if (delta.absoluteChange > 0) "+" else ""
                            val pctText = delta.percentChange?.let {
                                " ($sign${BodyMetricsCalculator.formatOneDecimal(it)}%)"
                            }.orEmpty()
                            Text(
                                text = "$sign${BodyMetricsCalculator.formatOneDecimal(delta.absoluteChange)} $unitSuffix$pctText · ${effectiveRange.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = deltaColor,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "Log a second session to see progression delta",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Metric toggle (Top Weight / Est. 1RM / Volume)
            item {
                val metrics = ProgressMetric.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    metrics.forEachIndexed { index, metric ->
                        val enabled = metric != ProgressMetric.VOLUME || summary.hasSetBasedMetrics
                        SegmentedButton(
                            selected = selectedMetric == metric,
                            onClick = {
                                if (enabled) {
                                    selectedMetric = metric
                                    scrubbedIndex = null
                                }
                            },
                            enabled = enabled,
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = metrics.size)
                        ) {
                            Text(metric.label, maxLines = 1)
                        }
                    }
                }
            }

            // Main interactive Canvas chart
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StockLineChart(
                            points = filteredSeries,
                            unitSuffix = unitSuffix,
                            selectedIndex = scrubbedIndex,
                            onSelectIndex = { scrubbedIndex = it },
                            lineColor = deltaColor
                        )

                        // Zoom range chips (auto-unlocks as history grows)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ChartRange.entries.forEach { range ->
                                val unlocked = range in availableRanges
                                FilterChip(
                                    selected = effectiveRange == range,
                                    onClick = {
                                        if (unlocked) {
                                            selectedRange = range
                                            scrubbedIndex = null
                                        }
                                    },
                                    enabled = unlocked,
                                    label = { Text(range.label) }
                                )
                            }
                        }

                        if (availableRanges.size < ChartRange.entries.size) {
                            Text(
                                text = "Longer zoom ranges unlock automatically as your workout history spans more time. Touch or drag chart to inspect a point.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Entries in Range (${filteredSeries.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(filteredSeries.reversed()) { pt ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = WeightFormatter.formatDateLabel(pt.date),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (pt.subtitle.isNotBlank()) {
                                Text(
                                    text = pt.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${BodyMetricsCalculator.formatOneDecimal(pt.value)} $unitSuffix",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
