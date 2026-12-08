package com.obhirup.attendease.ui.screens.catalog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.AvatarStorage
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.FocusModeMedia
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.components.SubjectIconPicker
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditSubjectDialog(
    existing: Subject? = null,
    onDismiss: () -> Unit,
    onCleanupAbandonedPhoto: (String?) -> Unit = {},
    onSave: (
        name: String,
        iconKey: String,
        imagePath: String?,
        colorValue: Long?,
        excludeFromGrantAttendance: Boolean,
    ) -> Unit,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var selectedIconKey by remember(existing) {
        mutableStateOf(existing?.iconKey ?: CatalogIcons.ICON_KEY_GENERAL)
    }
    var selectedImagePath by remember(existing) { mutableStateOf(existing?.imagePath) }
    var selectedColorValue by remember(existing) { mutableStateOf(existing?.colorValue) }
    var excludeFromGrantAttendance by remember(existing) {
        mutableStateOf(existing?.excludeFromGrantAttendance ?: false)
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var isSaved by remember { mutableStateOf(false) }
    val stagedPhotos = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = AvatarStorage.persistPickedPhoto(context, uri, prefix = "subject")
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

    val previewSubject = Subject(
        id = existing?.id ?: "preview",
        name = name.trim(),
        iconKey = selectedIconKey,
        imagePath = selectedImagePath,
        colorValue = selectedColorValue,
        excludeFromGrantAttendance = excludeFromGrantAttendance,
    )

    AppDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 620.dp),
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (existing == null) "Add Subject" else "Edit Subject",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (nameError != null) nameError = null
                        },
                        singleLine = true,
                        label = { Text("Subject Name") },
                        placeholder = { Text("e.g. Data Structures") },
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
                        text = "Subject Icon",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SubjectIconPicker(
                        selectedIconKey = selectedIconKey,
                        colorValue = selectedColorValue,
                        onSelected = { selectedIconKey = it },
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppColors.SubjectColorPalette.forEach { argb ->
                            val isSelected = selectedColorValue == argb
                            val rawColor = Color(argb.toInt())
                            val swatchColor = FocusModeMedia.resolveSwatchColor(rawColor, palette)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor, CircleShape)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) palette.textPrimary else palette.border,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        selectedColorValue = if (isSelected) null else argb
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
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
                        preview = { SubjectAvatar(subject = previewSubject, size = 44.dp) },
                        hasPhoto = selectedImagePath != null,
                        onPickPhoto = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onRemovePhoto = { selectedImagePath = null },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    val toggleShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(toggleShape)
                            .background(palette.surfaceSubtle, toggleShape)
                            .border(width = 1.dp, color = palette.border, shape = toggleShape)
                            .clickable { excludeFromGrantAttendance = !excludeFromGrantAttendance }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Exclude from Attendance",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = excludeFromGrantAttendance,
                            onCheckedChange = { excludeFromGrantAttendance = it },
                            colors = appSwitchColors(palette),
                        )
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
                                nameError = "Subject name is required"
                                return@Button
                            }
                            isSaved = true
                            onSave(
                                trimmed,
                                selectedIconKey,
                                selectedImagePath,
                                selectedColorValue,
                                excludeFromGrantAttendance,
                            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoPickerRow(
    preview: @Composable () -> Unit,
    hasPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        preview()
        Spacer(modifier = Modifier.width(12.dp))
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedButton(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasPhoto) "Change Photo" else "Choose Photo",
                    fontSize = 12.sp,
                )
            }
            if (hasPhoto) {
                TextButton(
                    onClick = onRemovePhoto,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = palette.alert,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Remove photo",
                        fontSize = 12.sp,
                        color = palette.alert,
                    )
                }
            }
        }
    }
}
