package com.obhirup.attendease.ui.screens.settings.submenus

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.obhirup.attendease.notifications.NotificationChannels
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.components.AppDialog
import com.obhirup.attendease.ui.components.GradientAppBar
import com.obhirup.attendease.ui.components.rememberCollapsingHeaderBehavior
import com.obhirup.attendease.ui.state.AttendEaseUiState
import com.obhirup.attendease.ui.theme.LocalAppPalette
import com.obhirup.attendease.ui.theme.appSwitchColors
import kotlinx.coroutines.launch

private val LeadMinutePresets = listOf(0, 5, 30)

@Composable
fun NotificationsSettingsScreen(
    uiState: AttendEaseUiState,
    hasRequestedNotificationPermission: Boolean,
    onBack: () -> Unit,
    onSetClassReminder: (enabled: Boolean, leadMinutes: Int) -> Unit,
    onSetMissedClassReminder: (enabled: Boolean, minutesAfter: Int) -> Unit,
    onSetPauseRemindersOnHolidays: (Boolean) -> Unit,
    onMarkPermissionRequested: () -> Unit,
    onResyncReminders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val settings = uiState.settings
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val collapseBehavior = rememberCollapsingHeaderBehavior(
        canScrollVertically = { scrollState.maxValue > 0 },
    )

    var notificationsEnabled by remember {
        mutableStateOf(NotificationChannels.hasPostNotificationPermission(context))
    }
    var exactAlarmsGranted by remember {
        mutableStateOf(NotificationChannels.canScheduleExactAlarms(context))
    }
    var showCustomMinutesDialog by remember { mutableStateOf(false) }

    fun refreshPermissions() {
        notificationsEnabled = NotificationChannels.hasPostNotificationPermission(context)
        exactAlarmsGranted = NotificationChannels.canScheduleExactAlarms(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
                onResyncReminders()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onMarkPermissionRequested()
        refreshPermissions()
        onResyncReminders()
        if (!granted && !NotificationChannels.hasPostNotificationPermission(context)) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    "Notification permission is disabled. Enable notifications in system settings to receive reminders.",
                )
            }
        }
    }

    fun requestNotificationAccess(openSettingsIfDenied: Boolean) {
        refreshPermissions()
        if (notificationsEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsGranted) {
                openExactAlarmSettings(context)
            }
            return
        }
        val activity = context.findActivity()
        val canPromptRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !openSettingsIfDenied &&
            activity != null &&
            (!hasRequestedNotificationPermission ||
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS,
                ))
        if (canPromptRuntime) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings(context)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(collapseBehavior.nestedScrollConnection),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            GradientAppBar(
                title = "Reminders",
                onNavigateBack = onBack,
                collapseState = collapseBehavior.state,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            if (!notificationsEnabled) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = palette.holiday.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.holiday.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = palette.holiday,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification Permission Required",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Grant Android notification access so class start alerts and missed attendance prompts can appear.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = palette.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { requestNotificationAccess(openSettingsIfDenied = false) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Grant Permission",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                                TextButton(
                                    onClick = { openAppNotificationSettings(context) },
                                ) {
                                    Text(
                                        text = "App Settings",
                                        color = palette.accent,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsGranted) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = palette.accent.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exact Alarms Recommended",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Exact alarms are off; Android Doze can delay or batch inexact reminders. Allow Alarms & Reminders for punctual class alerts.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = palette.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { openExactAlarmSettings(context) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.accent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Allow Exact Alarms",
                                    color = palette.accent,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                NotificationSwitchRow(
                    title = "Class Start Reminders",
                    subtitle = null,
                    titleMaxLines = 1,
                    checked = settings.enableClassReminder,
                    onCheckedChange = { enabled ->
                        onSetClassReminder(enabled, settings.classReminderLeadMinutes)
                        if (enabled && !notificationsEnabled) {
                            requestNotificationAccess(openSettingsIfDenied = false)
                        }
                    },
                )

                if (settings.enableClassReminder) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Reminder Time:",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.textPrimary,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accent.copy(alpha = 0.12f))
                                .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (settings.classReminderLeadMinutes == 0) {
                                    "At class start"
                                } else {
                                    "${settings.classReminderLeadMinutes} mins before"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.accent,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val isCustomSelected = settings.classReminderLeadMinutes !in LeadMinutePresets
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReminderOptionPill(
                                label = "At start",
                                selected = settings.classReminderLeadMinutes == 0,
                                onClick = { onSetClassReminder(true, 0) },
                                modifier = Modifier.weight(1f),
                            )
                            ReminderOptionPill(
                                label = "5m early",
                                selected = settings.classReminderLeadMinutes == 5,
                                onClick = { onSetClassReminder(true, 5) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReminderOptionPill(
                                label = "30m early",
                                selected = settings.classReminderLeadMinutes == 30,
                                onClick = { onSetClassReminder(true, 30) },
                                modifier = Modifier.weight(1f),
                            )
                            ReminderOptionPill(
                                label = "Custom",
                                icon = Icons.Rounded.Tune,
                                selected = isCustomSelected,
                                onClick = { showCustomMinutesDialog = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                NotificationSwitchRow(
                    title = "Missed Attendance Prompt",
                    subtitle = "e.g. \"Did you attend Physics at 10:00 AM?\" if left unmarked",
                    checked = settings.enableMissedClassReminder,
                    onCheckedChange = { enabled ->
                        onSetMissedClassReminder(enabled, settings.missedReminderMinutesAfter)
                        if (enabled && !notificationsEnabled) {
                            requestNotificationAccess(openSettingsIfDenied = false)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(10.dp))

                NotificationSwitchRow(
                    title = "Pause on Holidays & Breaks",
                    subtitle = null,
                    titleMaxLines = 1,
                    checked = settings.pauseRemindersOnHolidays,
                    onCheckedChange = onSetPauseRemindersOnHolidays,
                )
            }
        }
    }

    if (showCustomMinutesDialog) {
        CustomReminderMinutesDialog(
            initialMinutes = settings.classReminderLeadMinutes,
            onDismiss = { showCustomMinutesDialog = false },
            onSave = { minutes ->
                onSetClassReminder(true, minutes)
                showCustomMinutesDialog = false
            },
        )
    }
}

@Composable
private fun ReminderOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val palette = LocalAppPalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.accent else palette.surface,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) palette.onAccent else palette.accent,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) palette.onAccent else palette.textPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun NotificationSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    titleMaxLines: Int = Int.MAX_VALUE,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.textPrimary,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = palette.textMuted,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = appSwitchColors(palette),
        )
    }
}

@Composable
private fun CustomReminderMinutesDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val palette = LocalAppPalette.current
    var textValue by remember { mutableStateOf(initialMinutes.toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AppDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        horizontalMargin = 20.dp,
        maxWidth = 420.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Custom Reminder Time",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Enter how many minutes before class start time you want the notification to alert you (0 - 180 minutes):",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = palette.textSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        errorMessage = null
                    },
                    label = { Text("Minutes before class") },
                    placeholder = { Text("e.g. 20") },
                    suffix = { Text("mins", color = palette.textMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg ->
                        { Text(msg, color = palette.alert) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textSecondary,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(14.dp))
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
                            val parsed = textValue.trim().toIntOrNull()
                            if (parsed != null && parsed in 0..180) {
                                onSave(parsed)
                            } else {
                                errorMessage = "Please enter a valid number between 0 and 180 minutes"
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Throwable) {
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) {
            return
        }
    }
    openAppNotificationSettings(context)
}
