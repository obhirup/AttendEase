package com.obhirup.attendease.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.ui.theme.LocalAppPalette

/**
 * Shared anchor-matched unblurred timetable switcher supporting Single, Selected subset, and
 * All Timetables modes. When only 1 active timetable exists, omits checkboxes and `All Timetables`.
 */
@Composable
fun MultiTimetableSelector(
    activeTimetables: List<Timetable>,
    selectedTimetables: List<Timetable>,
    viewAllTimetables: Boolean,
    onSelectSingle: (String) -> Unit,
    onToggleTimetable: (String) -> Unit,
    onToggleViewAll: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    verticalPadding: Dp = 10.dp,
    allTimetablesOrderSource: List<Timetable> = activeTimetables,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var anchorWidth by remember { mutableStateOf(0.dp) }

    val selectedIds = remember(selectedTimetables) {
        selectedTimetables.mapTo(hashSetOf()) { it.id }
    }
    val isAllSelected = activeTimetables.size >= 2 &&
        (viewAllTimetables || selectedIds.size == activeTimetables.size)

    val triggerLabel = when {
        activeTimetables.isEmpty() -> "Select a Timetable"
        selectedTimetables.size == 1 -> selectedTimetables.single().name
        isAllSelected -> "All Timetables"
        selectedTimetables.size >= 2 -> "${selectedTimetables.size} Timetables"
        else -> activeTimetables.first().name
    }

    val pillShape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier.onSizeChanged { size ->
            anchorWidth = with(density) { size.width.toDp() }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(palette.surface, pillShape)
                .border(1.dp, palette.border, pillShape)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedTimetables.size == 1 && activeTimetables.size >= 2) {
                    val single = selectedTimetables.single()
                    val orderIdx = allTimetablesOrderSource.indexOfFirst { it.id == single.id }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                palette.resolveTimetableColor(
                                    timetableId = single.id,
                                    colorKey = single.colorKey,
                                    orderIndex = orderIdx,
                                ),
                            ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = triggerLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (activeTimetables.isNotEmpty()) palette.textPrimary else palette.textMuted,
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Switch Timetable",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            anchorWidth = anchorWidth.takeIf { it > 0.dp },
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                if (activeTimetables.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "No active timetables",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (activeTimetables.size == 1) {
                    val only = activeTimetables.single()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                expanded = false
                                onSelectSingle(only.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = only.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.accent,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onToggleViewAll(!isAllSelected)
                                expanded = false
                            }
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "All Timetables",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isAllSelected) palette.accent else palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        SelectorCheckBox(
                            checked = isAllSelected,
                            enabled = true,
                            onClick = {
                                onToggleViewAll(!isAllSelected)
                                expanded = false
                            },
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        thickness = 1.dp,
                        color = palette.border.copy(alpha = 0.55f),
                    )

                    activeTimetables.forEach { tt ->
                        val isChecked = tt.id in selectedIds
                        val canUncheck = !isChecked || selectedIds.size > 1
                        val orderIdx = allTimetablesOrderSource.indexOfFirst { it.id == tt.id }
                        val dotColor = palette.resolveTimetableColor(
                            timetableId = tt.id,
                            colorKey = tt.colorKey,
                            orderIndex = orderIdx,
                        )
                        val isSingleActive = selectedTimetables.size == 1 && isChecked

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    expanded = false
                                    onSelectSingle(tt.id)
                                }
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = tt.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (isSingleActive) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (isSingleActive) palette.accent else palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SelectorCheckBox(
                                checked = isChecked,
                                enabled = canUncheck,
                                onClick = {
                                    if (canUncheck) {
                                        onToggleTimetable(tt.id)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorCheckBox(
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(6.dp)
    val bg = when {
        palette.monochromeMode && checked -> palette.textPrimary
        palette.monochromeMode -> palette.surfaceSubtle
        checked && enabled -> palette.accent
        checked && !enabled -> palette.accent.copy(alpha = 0.55f)
        else -> palette.surfaceSubtle
    }
    val borderColor = when {
        palette.monochromeMode && checked -> palette.textPrimary
        palette.monochromeMode -> palette.border
        checked -> palette.accent
        else -> palette.border
    }
    val checkTint = if (palette.monochromeMode) palette.surface else palette.onAccent

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(shape)
                .background(bg, shape)
                .border(
                    width = if (checked) 1.dp else 1.5.dp,
                    color = borderColor,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
