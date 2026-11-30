package com.obhirup.attendease.ui.screens.catalog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.AvatarStorage
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.FocusModeMedia
import com.obhirup.attendease.ui.components.TeacherAvatar
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTeacherDialog(
    subjects: List<Subject>,
    existing: Teacher? = null,
    prelinkedSubject: Subject? = null,
    onDismiss: () -> Unit,
    onCleanupAbandonedPhoto: (String?) -> Unit = {},
    onSave: (name: String, defaultIcon: String, imagePath: String?, subjectIds: List<String>) -> Unit,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var selectedIcon by remember(existing) {
        mutableStateOf(existing?.normalizedIcon ?: Teacher.ICON_MALE)
    }
    var selectedImagePath by remember(existing) { mutableStateOf(existing?.imagePath) }
    var selectedSubjectIds by remember(existing, prelinkedSubject) {
        mutableStateOf(
            when {
                existing != null -> existing.subjectIds.toSet()
                prelinkedSubject != null -> setOf(prelinkedSubject.id)
                else -> emptySet()
            },
        )
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var isSaved by remember { mutableStateOf(false) }
    val stagedPhotos = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = AvatarStorage.persistPickedPhoto(context, uri, prefix = "teacher")
                if (persisted != null) {
                    stagedPhotos.add(persisted)
                    selectedImagePath = persisted
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stagedPhotos.forEach { path ->
                if (!isSaved || path != selectedImagePath) {
                    onCleanupAbandonedPhoto(path)
                }
            }
        }
    }

    val previewTeacher = Teacher(
        id = existing?.id ?: "preview",
        name = name.trim(),
        defaultIcon = selectedIcon,
        imagePath = selectedImagePath,
        subjectIds = selectedSubjectIds.toList(),
    )

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 620.dp),
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (existing == null) "Add Teacher" else "Edit Teacher",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (nameError != null) nameError = null
                        },
                        singleLine = true,
                        label = { Text("Teacher Name") },
                        placeholder = { Text("e.g. Prof. R. Verma") },
                        isError = nameError != null,
                        supportingText = nameError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.accent,
                            unfocusedLabelColor = palette.textSecondary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Default Icon",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val maleSelected = selectedIcon == Teacher.ICON_MALE
                        FilterChip(
                            selected = maleSelected,
                            onClick = { selectedIcon = Teacher.ICON_MALE },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Man,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = "Male",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                selectedLeadingIconColor = palette.onAccent,
                                containerColor = palette.surfaceSubtle,
                                labelColor = palette.textPrimary,
                                iconColor = palette.accent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = maleSelected,
                                borderColor = palette.border,
                                selectedBorderColor = palette.accent,
                            ),
                            modifier = Modifier.weight(1f),
                        )

                        val femaleSelected = selectedIcon == Teacher.ICON_FEMALE
                        val femaleTint = if (palette.monochromeMode) palette.accent else AppColors.FemaleTeacherBadge
                        FilterChip(
                            selected = femaleSelected,
                            onClick = { selectedIcon = Teacher.ICON_FEMALE },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Woman,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = "Female",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                selectedLeadingIconColor = palette.onAccent,
                                containerColor = palette.surfaceSubtle,
                                labelColor = palette.textPrimary,
                                iconColor = femaleTint,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = femaleSelected,
                                borderColor = palette.border,
                                selectedBorderColor = palette.accent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Custom Photo (Optional)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PhotoPickerRow(
                        preview = { TeacherAvatar(teacher = previewTeacher, size = 44.dp) },
                        hasPhoto = selectedImagePath != null,
                        onPickPhoto = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRemovePhoto = { selectedImagePath = null },
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Assigned Subjects",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (subjects.isEmpty()) {
                        Text(
                            text = "Add subjects first to assign them to this teacher.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = palette.textMuted,
                        )
                    } else {
                        val sortedSubjects = remember(subjects) { subjects.sortedAlphabetically() }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            sortedSubjects.forEach { sub ->
                                val isSelected = sub.id in selectedSubjectIds
                                val rawColor = sub.colorValue?.let { Color(it.toInt()) } ?: palette.accent
                                val chipColor = FocusModeMedia.resolveSwatchColor(rawColor, palette)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedSubjectIds = if (isSelected) {
                                            selectedSubjectIds - sub.id
                                        } else {
                                            selectedSubjectIds + sub.id
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = sub.name,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipColor.copy(alpha = 0.20f),
                                        selectedLabelColor = palette.textPrimary,
                                        containerColor = palette.surfaceSubtle,
                                        labelColor = palette.textSecondary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = palette.border,
                                        selectedBorderColor = chipColor,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.isEmpty()) {
                                nameError = "Teacher name is required"
                                return@Button
                            }
                            isSaved = true
                            onSave(trimmed, selectedIcon, selectedImagePath, selectedSubjectIds.toList())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text(if (existing == null) "Add" else "Save")
                    }
                }
            }
    }
}
