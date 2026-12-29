package com.workouttracker.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.workouttracker.app.data.local.AppPreferences
import com.workouttracker.app.data.local.UserProfilePrefs
import com.workouttracker.app.data.local.entity.BodyMeasurementEntity
import com.workouttracker.app.domain.BodyMetricsCalculator
import com.workouttracker.app.domain.ChartPoint
import com.workouttracker.app.domain.ChartRange
import com.workouttracker.app.domain.MeasurementGuide
import com.workouttracker.app.domain.ProgressAnalytics
import com.workouttracker.app.domain.WeightFormatter
import com.workouttracker.app.ui.charts.StockLineChart
import java.time.LocalDate

private enum class StatChartMetric(val label: String) {
    WEIGHT("Weight"),
    BODY_FAT("Body Fat %"),
    WAIST("Waist"),
    CHEST("Chest"),
    ARMS("Arms"),
    THIGH("Thigh"),
    NECK("Neck"),
    HIPS("Hips"),
    FOREARM("Forearm"),
    CALF("Calf")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyStatsScreen(
    profile: UserProfilePrefs,
    weightUnit: String,
    measurements: List<BodyMeasurementEntity>,
    onUpdateProfile: (heightCm: Double?, formulaSex: String, measureUnit: String) -> Unit,
    onSaveMeasurement: (BodyMeasurementEntity) -> Unit,
    onDeleteMeasurement: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLogDialog by remember { mutableStateOf(false) }
    var activeGuide by remember { mutableStateOf<MeasurementGuide?>(null) }
    var pendingDelete by remember { mutableStateOf<BodyMeasurementEntity?>(null) }
    var selectedMetric by remember { mutableStateOf(StatChartMetric.WEIGHT) }
    var selectedRange by remember { mutableStateOf(ChartRange.ALL) }
    var scrubbedIndex by remember { mutableStateOf<Int?>(null) }

    var heightText by remember(profile.heightCm, profile.measureUnit) {
        mutableStateOf(
            profile.heightCm?.let {
                BodyMetricsCalculator.formatOneDecimal(
                    BodyMetricsCalculator.cmToUnit(it, profile.measureUnit)
                )
            }.orEmpty()
        )
    }

    val latest = measurements.firstOrNull()
    val latestWeightKg = latest?.weight?.let { BodyMetricsCalculator.toKg(it, latest.weightUnit) }
    val bmi = remember(latestWeightKg, profile.heightCm) {
        BodyMetricsCalculator.calculateBmi(latestWeightKg, profile.heightCm)
    }
    val latestBodyFat = remember(latest, profile.heightCm, profile.formulaSex) {
        latest?.let {
            BodyMetricsCalculator.calculateBodyFatForEntry(it, profile.heightCm, profile.formulaSex)
        }
    }

    val ascending = remember(measurements) { measurements.sortedBy { it.date } }
    val chartUnit = when (selectedMetric) {
        StatChartMetric.WEIGHT -> weightUnit
        StatChartMetric.BODY_FAT -> "%"
        else -> profile.measureUnit
    }
    val chartSeries = remember(ascending, selectedMetric, weightUnit, profile) {
        ascending.mapNotNull { entry ->
            val value = when (selectedMetric) {
                StatChartMetric.WEIGHT -> entry.weight?.let {
                    BodyMetricsCalculator.kgToUnit(BodyMetricsCalculator.toKg(it, entry.weightUnit), weightUnit)
                }
                StatChartMetric.BODY_FAT -> BodyMetricsCalculator
                    .calculateBodyFatForEntry(entry, profile.heightCm, profile.formulaSex)?.percent
                StatChartMetric.WAIST -> entry.waistCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.CHEST -> entry.chestCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.ARMS -> {
                    val armCm = entry.rightArmCm ?: entry.leftArmCm
                    armCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                }
                StatChartMetric.THIGH -> entry.thighCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.NECK -> entry.neckCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.HIPS -> entry.hipsCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.FOREARM -> entry.forearmCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
                StatChartMetric.CALF -> entry.calfCm?.let { BodyMetricsCalculator.cmToUnit(it, profile.measureUnit) }
            }
            value?.let { ChartPoint(date = entry.date, value = it) }
        }
    }
    val availableRanges = remember(chartSeries) { ProgressAnalytics.availableRanges(chartSeries) }
    val effectiveRange = if (selectedRange in availableRanges) selectedRange else ChartRange.ALL
    val filteredSeries = remember(chartSeries, effectiveRange) {
        ProgressAnalytics.filterByRange(chartSeries, effectiveRange)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Personal Stats",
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
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showLogDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Log Check-In") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Snapshot: BMI, Body Fat %, Lean Mass
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Latest Composition Estimate",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile(
                                label = "BMI",
                                value = bmi?.let { BodyMetricsCalculator.formatOneDecimal(it.value) } ?: "—",
                                sub = bmi?.category ?: "Need height + weight"
                            )
                            MetricTile(
                                label = "Body Fat %",
                                value = latestBodyFat?.let { "${BodyMetricsCalculator.formatOneDecimal(it.percent)}%" } ?: "—",
                                sub = if (latestBodyFat != null) "US Navy est." else "Need tape + sex"
                            )
                            MetricTile(
                                label = "Lean Mass",
                                value = latestBodyFat?.leanMassKg?.let {
                                    "${BodyMetricsCalculator.formatOneDecimal(BodyMetricsCalculator.kgToUnit(it, weightUnit))} $weightUnit"
                                } ?: "—",
                                sub = "Estimated"
                            )
                        }
                        Text(
                            text = "Body fat % uses the US Navy circumference method (height, neck, waist" +
                                (if (profile.formulaSex == AppPreferences.SEX_FEMALE) ", hips" else "") +
                                "). It is an estimate (~3–4% typical error), best for tracking trends over time.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Profile Card (Height, Sex for formula, Tape unit)
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Profile Setup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { raw ->
                                    heightText = raw
                                    val parsed = WeightFormatter.parseWeightOrNull(raw)
                                    if (parsed != null && parsed > 0.0) {
                                        onUpdateProfile(
                                            BodyMetricsCalculator.unitToCm(parsed, profile.measureUnit),
                                            profile.formulaSex,
                                            profile.measureUnit
                                        )
                                    }
                                },
                                label = { Text("Height (${profile.measureUnit})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            val tapeUnits = listOf(AppPreferences.MEASURE_CM to "cm", AppPreferences.MEASURE_IN to "in")
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.width(120.dp)) {
                                tapeUnits.forEachIndexed { idx, (code, label) ->
                                    SegmentedButton(
                                        selected = profile.measureUnit == code,
                                        onClick = {
                                            onUpdateProfile(profile.heightCm, profile.formulaSex, code)
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, tapeUnits.size)
                                    ) {
                                        Text(label)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Body Fat Formula",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val sexOptions = listOf(
                            AppPreferences.SEX_MALE to "Male",
                            AppPreferences.SEX_FEMALE to "Female"
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            sexOptions.forEachIndexed { idx, (code, label) ->
                                SegmentedButton(
                                    selected = profile.formulaSex == code,
                                    onClick = {
                                        onUpdateProfile(profile.heightCm, code, profile.measureUnit)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, sexOptions.size)
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }

            // Trend chart reusing StockLineChart
            if (measurements.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Trends",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(StatChartMetric.entries) { metric ->
                                    FilterChip(
                                        selected = selectedMetric == metric,
                                        onClick = {
                                            selectedMetric = metric
                                            scrubbedIndex = null
                                        },
                                        label = { Text(metric.label) }
                                    )
                                }
                            }

                            val scrubbedPoint = scrubbedIndex?.let { filteredSeries.getOrNull(it) }
                            if (scrubbedPoint != null) {
                                Text(
                                    text = "${WeightFormatter.formatDateLabel(scrubbedPoint.date)}: ${
                                        BodyMetricsCalculator.formatOneDecimal(scrubbedPoint.value)
                                    } $chartUnit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            StockLineChart(
                                points = filteredSeries,
                                unitSuffix = chartUnit,
                                selectedIndex = scrubbedIndex,
                                onSelectIndex = { scrubbedIndex = it }
                            )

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
                        }
                    }
                }
            }

            // History list
            item {
                Text(
                    text = "Check-In History (${measurements.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (measurements.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No check-ins logged yet",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Tap + Log Check-In to record bodyweight and tape measurements.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(measurements, key = { it.id }) { entry ->
                    val bf = BodyMetricsCalculator.calculateBodyFatForEntry(entry, profile.heightCm, profile.formulaSex)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = WeightFormatter.formatDateLabel(entry.date),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val summaryParts = buildList {
                                    entry.weight?.let {
                                        add("${BodyMetricsCalculator.formatOneDecimal(it)} ${entry.weightUnit}")
                                    }
                                    bf?.let { add("BF ${BodyMetricsCalculator.formatOneDecimal(it.percent)}%") }
                                    entry.waistCm?.let {
                                        add("Waist ${BodyMetricsCalculator.formatOneDecimal(BodyMetricsCalculator.cmToUnit(it, profile.measureUnit))} ${profile.measureUnit}")
                                    }
                                    entry.chestCm?.let {
                                        add("Chest ${BodyMetricsCalculator.formatOneDecimal(BodyMetricsCalculator.cmToUnit(it, profile.measureUnit))} ${profile.measureUnit}")
                                    }
                                    (entry.rightArmCm ?: entry.leftArmCm)?.let {
                                        add("Arm ${BodyMetricsCalculator.formatOneDecimal(BodyMetricsCalculator.cmToUnit(it, profile.measureUnit))} ${profile.measureUnit}")
                                    }
                                }
                                Text(
                                    text = summaryParts.joinToString(" · ").ifEmpty { "Saved check-in" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { pendingDelete = entry }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete check-in"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        LogMeasurementDialog(
            weightUnit = weightUnit,
            measureUnit = profile.measureUnit,
            previous = latest,
            onShowGuide = { activeGuide = it },
            onDismiss = { showLogDialog = false },
            onSave = { entry ->
                onSaveMeasurement(entry)
                showLogDialog = false
            }
        )
    }

    activeGuide?.let { guide ->
        AlertDialog(
            onDismissRequest = { activeGuide = null },
            title = { Text("${guide.label} · ${guide.stateHint}") },
            text = { Text(guide.instruction) },
            confirmButton = {
                TextButton(onClick = { activeGuide = null }) {
                    Text("Got it")
                }
            }
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete check-in for ${entry.date}?") },
            text = { Text("This removes this measurement snapshot permanently from local storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMeasurement(entry.id)
                        pendingDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LogMeasurementDialog(
    weightUnit: String,
    measureUnit: String,
    previous: BodyMeasurementEntity?,
    onShowGuide: (MeasurementGuide) -> Unit,
    onDismiss: () -> Unit,
    onSave: (BodyMeasurementEntity) -> Unit
) {
    fun fmtCm(cm: Double?): String =
        cm?.let { BodyMetricsCalculator.formatOneDecimal(BodyMetricsCalculator.cmToUnit(it, measureUnit)) }.orEmpty()

    var weight by remember {
        mutableStateOf(
            previous?.weight?.let {
                BodyMetricsCalculator.formatOneDecimal(
                    BodyMetricsCalculator.kgToUnit(BodyMetricsCalculator.toKg(it, previous.weightUnit), weightUnit)
                )
            }.orEmpty()
        )
    }
    var neck by remember { mutableStateOf(fmtCm(previous?.neckCm)) }
    var chest by remember { mutableStateOf(fmtCm(previous?.chestCm)) }
    var waist by remember { mutableStateOf(fmtCm(previous?.waistCm)) }
    var hips by remember { mutableStateOf(fmtCm(previous?.hipsCm)) }
    var leftArm by remember { mutableStateOf(fmtCm(previous?.leftArmCm)) }
    var rightArm by remember { mutableStateOf(fmtCm(previous?.rightArmCm)) }
    var forearm by remember { mutableStateOf(fmtCm(previous?.forearmCm)) }
    var thigh by remember { mutableStateOf(fmtCm(previous?.thighCm)) }
    var calf by remember { mutableStateOf(fmtCm(previous?.calfCm)) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Check-In (${LocalDate.now()})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tap the info icon next to any measurement for flexed vs relaxed instructions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Bodyweight ($weightUnit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GuidedFieldRow("neck", neck, { neck = it }, measureUnit, onShowGuide)
                GuidedFieldRow("chest", chest, { chest = it }, measureUnit, onShowGuide)
                GuidedFieldRow("waist", waist, { waist = it }, measureUnit, onShowGuide)
                GuidedFieldRow("hips", hips, { hips = it }, measureUnit, onShowGuide)
                GuidedFieldRow("left_arm", leftArm, { leftArm = it }, measureUnit, onShowGuide)
                GuidedFieldRow("right_arm", rightArm, { rightArm = it }, measureUnit, onShowGuide)
                GuidedFieldRow("forearm", forearm, { forearm = it }, measureUnit, onShowGuide)
                GuidedFieldRow("thigh", thigh, { thigh = it }, measureUnit, onShowGuide)
                GuidedFieldRow("calf", calf, { calf = it }, measureUnit, onShowGuide)

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    fun toCmOrNull(raw: String): Double? =
                        WeightFormatter.parseWeightOrNull(raw)
                            ?.takeIf { it > 0.0 }
                            ?.let { BodyMetricsCalculator.unitToCm(it, measureUnit) }

                    onSave(
                        BodyMeasurementEntity(
                            date = LocalDate.now().toString(),
                            weight = WeightFormatter.parseWeightOrNull(weight)?.takeIf { it > 0.0 },
                            weightUnit = weightUnit,
                            neckCm = toCmOrNull(neck),
                            chestCm = toCmOrNull(chest),
                            waistCm = toCmOrNull(waist),
                            hipsCm = toCmOrNull(hips),
                            leftArmCm = toCmOrNull(leftArm),
                            rightArmCm = toCmOrNull(rightArm),
                            forearmCm = toCmOrNull(forearm),
                            thighCm = toCmOrNull(thigh),
                            calfCm = toCmOrNull(calf),
                            notes = notes.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun GuidedFieldRow(
    key: String,
    value: String,
    onValueChange: (String) -> Unit,
    measureUnit: String,
    onShowGuide: (MeasurementGuide) -> Unit
) {
    val guide = BodyMetricsCalculator.guideFor(key) ?: return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("${guide.label} · ${guide.stateHint} ($measureUnit)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        IconButton(
            onClick = { onShowGuide(guide) },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "How to measure ${guide.label}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
