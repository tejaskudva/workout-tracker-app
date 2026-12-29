package com.workouttracker.app.ui.splits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.workouttracker.app.domain.ExerciseTaxonomy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagChipPicker(
    options: List<String>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { tag ->
            val selected = tag in selectedTags
            FilterChip(
                selected = selected,
                onClick = { onToggleTag(tag) },
                label = {
                    Text(
                        text = ExerciseTaxonomy.formatTag(tag),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}
