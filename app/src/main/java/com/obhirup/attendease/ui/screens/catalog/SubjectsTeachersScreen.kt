package com.obhirup.attendease.ui.screens.catalog

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.obhirup.attendease.domain.sortedAlphabetically
import com.obhirup.attendease.ui.components.AppAlertDialog
import com.obhirup.attendease.ui.components.AppTransitions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.CatalogIcons
import com.obhirup.attendease.ui.components.FocusModeMedia
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.SubjectAvatar
import com.obhirup.attendease.ui.components.TeacherAvatar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsTeachersScreen(
    uiState: AttendEaseUiState,
    onBack: () -> Unit,
    onAddSubject: (
        name: String,
        iconKey: String,
        imagePath: String?,
        colorValue: Long?,
        excludeFromGrantAttendance: Boolean,
    ) -> Unit,
    onUpdateSubject: (Subject) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onAddTeacher: (name: String, defaultIcon: String, imagePath: String?, subjectIds: List<String>) -> Unit,
    onUpdateTeacher: (Teacher) -> Unit,
    onDeleteTeacher: (String) -> Unit,
    onCleanupAbandonedPhoto: (String?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val isSubjectsTab = pagerState.currentPage == 0
    val subjectsListState = rememberLazyListState()
    val teachersListState = rememberLazyListState()
    val canActivePageScroll = if (isSubjectsTab) {
        subjectsListState.canScrollForward || subjectsListState.canScrollBackward
    } else {
        teachersListState.canScrollForward || teachersListState.canScrollBackward
    }
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { canActivePageScroll },
        compact = true,
    )

    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }
    var deletingSubject by remember { mutableStateOf<Subject?>(null) }

    var showTeacherDialog by remember { mutableStateOf(false) }
    var editingTeacher by remember { mutableStateOf<Teacher?>(null) }
    var deletingTeacher by remember { mutableStateOf<Teacher?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .nestedScroll(collapseBehavior.nestedScrollConnection),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GradientAppBar(
                title = "Subjects & Teachers",
                onNavigateBack = onBack,
                collapseState = collapseBehavior.state,
            )

            // Floating Pill Segmented Control (Subjects / Teachers)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = palette.surfaceSubtle,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val segmentTabs = listOf(
                        Triple(0, "Subjects", Icons.AutoMirrored.Rounded.MenuBook),
                        Triple(1, "Teachers", Icons.Rounded.PeopleAlt),
                    )
                    segmentTabs.forEach { (pageIdx, label, tabIcon) ->
                        val selected = pagerState.currentPage == pageIdx
                        val targetBg = if (selected) {
                            palette.accent.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        }
                        val targetFg = if (selected) {
                            palette.accent
                        } else {
                            palette.textSecondary
                        }
                        val bgColor by animateColorAsState(
                            targetValue = targetBg,
                            animationSpec = AppTransitions.tweenSpec(
                                disableAnimations = palette.disableAnimations,
                                normalMillis = 180,
                            ),
                            label = "CatalogPillBg_$pageIdx",
                        )
                        val fgColor by animateColorAsState(
                            targetValue = targetFg,
                            animationSpec = AppTransitions.tweenSpec(
                                disableAnimations = palette.disableAnimations,
                                normalMillis = 180,
                            ),
                            label = "CatalogPillFg_$pageIdx",
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgColor, RoundedCornerShape(14.dp))
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = palette.accent.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) {
                                    scope.launch {
                                        if (palette.disableAnimations) {
                                            pagerState.scrollToPage(pageIdx)
                                        } else {
                                            pagerState.animateScrollToPage(
                                                page = pageIdx,
                                                animationSpec = com.obhirup.attendease.ui.theme.AppMotion.spatialSpec(false),
                                            )
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = tabIcon,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = fgColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                if (page == 0) {
                    val subjects = remember(uiState.store.subjects) {
                        uiState.store.subjects.sortedAlphabetically()
                    }
                    val teachersBySubjectId = remember(uiState.store.teachers) {
                        val sortedTeachers = uiState.store.teachers.sortedAlphabetically()
                        val grouped = HashMap<String, MutableList<Teacher>>()
                        for (teacher in sortedTeachers) {
                            for (subjectId in teacher.subjectIds) {
                                grouped.getOrPut(subjectId) { mutableListOf() }.add(teacher)
                            }
                        }
                        grouped
                    }
                    if (subjects.isEmpty()) {
                        CatalogEmptyState(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            title = "No Subjects Yet",
                            subtitle = "Add your courses with custom icons, colors, or photos to organize teachers and timetables.",
                            actionLabel = "Add First Subject",
                            onAction = {
                                editingSubject = null
                                showSubjectDialog = true
                            },
                        )
                    } else {
                        LazyColumn(
                            state = subjectsListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = subjects,
                                key = { it.id },
                                contentType = { "subject_item" },
                            ) { subject ->
                                val assigned = teachersBySubjectId[subject.id].orEmpty()
                                val summary = if (assigned.isEmpty()) {
                                    "No teacher assigned"
                                } else {
                                    "${assigned.size} ${if (assigned.size == 1) "teacher" else "teachers"}: " +
                                        assigned.joinToString(", ") { it.name }
                                }
                                AppCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        editingSubject = subject
                                        showSubjectDialog = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SubjectAvatar(subject = subject, size = 48.dp)
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = subject.name,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (subject.excludeFromGrantAttendance) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = palette.surfaceSubtle,
                                                        border = BorderStroke(1.dp, palette.border),
                                                    ) {
                                                        Text(
                                                            text = "Excluded",
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                            ),
                                                            color = palette.textSecondary,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = summary,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = palette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingSubject = subject
                                                showSubjectDialog = true
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit subject",
                                                tint = palette.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(onClick = { deletingSubject = subject }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Delete subject",
                                                tint = palette.alert,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val teachers = remember(uiState.store.teachers) {
                        uiState.store.teachers.sortedAlphabetically()
                    }
                    val subjectsById = remember(uiState.store.subjects) {
                        uiState.store.subjects.associateBy { it.id }
                    }
                    if (teachers.isEmpty()) {
                        CatalogEmptyState(
                            icon = Icons.Rounded.PeopleAlt,
                            title = "No Teachers Yet",
                            subtitle = "Add instructors with a default icon or photo and assign one or more subjects.",
                            actionLabel = "Add First Teacher",
                            onAction = {
                                editingTeacher = null
                                showTeacherDialog = true
                            },
                        )
                    } else {
                        LazyColumn(
                            state = teachersListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = teachers,
                                key = { it.id },
                                contentType = { "teacher_item" },
                            ) { teacher ->
                                val assignedSubjects = remember(teacher.subjectIds, subjectsById) {
                                    teacher.subjectIds
                                        .mapNotNull { subjectsById[it] }
                                        .sortedAlphabetically()
                                }
                                AppCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        editingTeacher = teacher
                                        showTeacherDialog = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TeacherAvatar(teacher = teacher, size = 48.dp)
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = teacher.name,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = if (assignedSubjects.isEmpty()) {
                                                    "No subjects assigned"
                                                } else {
                                                    "${assignedSubjects.size} ${if (assignedSubjects.size == 1) "subject" else "subjects"} assigned"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = palette.textSecondary,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingTeacher = teacher
                                                showTeacherDialog = true
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit teacher",
                                                tint = palette.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(onClick = { deletingTeacher = teacher }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Delete teacher",
                                                tint = palette.alert,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    if (assignedSubjects.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            assignedSubjects.forEach { sub ->
                                                val rawColor = sub.colorValue?.let { Color(it.toInt()) } ?: palette.accent
                                                val chipColor = FocusModeMedia.resolveSwatchColor(rawColor, palette)
                                                val chipShape = RoundedCornerShape(10.dp)
                                                Row(
                                                    modifier = Modifier
                                                        .clip(chipShape)
                                                        .background(chipColor.copy(alpha = 0.14f), chipShape)
                                                        .border(1.dp, chipColor.copy(alpha = 0.35f), chipShape)
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(
                                                        imageVector = CatalogIcons.subjectIconForKey(sub.iconKey),
                                                        contentDescription = null,
                                                        tint = chipColor,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = sub.name,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                                        color = palette.textPrimary,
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
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                if (isSubjectsTab) {
                    editingSubject = null
                    showSubjectDialog = true
                } else {
                    editingTeacher = null
                    showTeacherDialog = true
                }
            },
            containerColor = palette.accent,
            contentColor = palette.onAccent,
            shape = RoundedCornerShape(16.dp),
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) 0.dp else 4.dp,
            ),
            icon = { Icon(imageVector = Icons.Rounded.Add, contentDescription = null) },
            text = {
                Text(
                    text = if (isSubjectsTab) "Add Subject" else "Add Teacher",
                    fontWeight = FontWeight.Bold,
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
        )
    }

    if (showSubjectDialog) {
        val currentEditing = editingSubject
        AddEditSubjectDialog(
            existing = currentEditing,
            onDismiss = {
                showSubjectDialog = false
                editingSubject = null
            },
            onCleanupAbandonedPhoto = onCleanupAbandonedPhoto,
            onSave = { name, iconKey, imagePath, colorValue, excludeFromGrantAttendance ->
                if (currentEditing == null) {
                    onAddSubject(name, iconKey, imagePath, colorValue, excludeFromGrantAttendance)
                } else {
                    onUpdateSubject(
                        currentEditing.copy(
                            name = name,
                            iconKey = iconKey,
                            imagePath = imagePath,
                            colorValue = colorValue,
                            excludeFromGrantAttendance = excludeFromGrantAttendance,
                        ),
                    )
                }
                showSubjectDialog = false
                editingSubject = null
            },
        )
    }

    if (showTeacherDialog) {
        val currentEditing = editingTeacher
        AddEditTeacherDialog(
            subjects = uiState.store.subjects.sortedAlphabetically(),
            existing = currentEditing,
            onDismiss = {
                showTeacherDialog = false
                editingTeacher = null
            },
            onCleanupAbandonedPhoto = onCleanupAbandonedPhoto,
            onSave = { name, defaultIcon, imagePath, subjectIds ->
                if (currentEditing == null) {
                    onAddTeacher(name, defaultIcon, imagePath, subjectIds)
                } else {
                    onUpdateTeacher(
                        currentEditing.copy(
                            name = name,
                            defaultIcon = defaultIcon,
                            imagePath = imagePath,
                            subjectIds = subjectIds,
                        ),
                    )
                }
                showTeacherDialog = false
                editingTeacher = null
            },
        )
    }

    deletingSubject?.let { target ->
        val assignedCount = uiState.teachersForSubject(target.id).size
        val extra = if (assignedCount > 0) {
            " It will also be unassigned from $assignedCount ${if (assignedCount == 1) "teacher" else "teachers"}."
        } else {
            ""
        }
        AppAlertDialog(
            onDismissRequest = { deletingSubject = null },
            title = {
                Text(
                    text = "Delete Subject?",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Delete \"${target.name}\"?$extra",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubject(target.id)
                        deletingSubject = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.alert,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSubject = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }

    deletingTeacher?.let { target ->
        AppAlertDialog(
            onDismissRequest = { deletingTeacher = null },
            title = {
                Text(
                    text = "Delete Teacher?",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                )
            },
            text = {
                Text(
                    text = "Remove \"${target.name}\" from your teachers list?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTeacher(target.id)
                        deletingTeacher = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.alert,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTeacher = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun CatalogEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(52.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = palette.textSecondary,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
                border = if (palette.amoledMode) BorderStroke(1.dp, palette.border) else null,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
