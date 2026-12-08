package com.obhirup.attendease

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.notifications.NotificationScheduler
import com.obhirup.attendease.ui.components.LocalPopupBlurController
import com.obhirup.attendease.ui.components.PopupBlurContainer
import com.obhirup.attendease.ui.components.PopupBlurController
import com.obhirup.attendease.ui.navigation.HomeNavigationScreen
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.obhirup.attendease.ui.theme.AttendEaseTheme
import com.obhirup.attendease.widget.WidgetUpdater

class MainActivity : ComponentActivity() {

    private var pendingNotificationTab by mutableStateOf<AppTab?>(null)
    private var pendingNotificationNonce by mutableIntStateOf(0)
    private var pendingHeatmapYear by mutableStateOf<Int?>(null)
    private var pendingHeatmapFocusNonce by mutableIntStateOf(0)

    private fun handleNotificationIntent(incoming: Intent?) {
        val requestedHeatmapYear = NotificationScheduler.consumeRequestedHeatmapYear(incoming)
        val requestedTab = NotificationScheduler.consumeRequestedTab(incoming) ?: return
        pendingNotificationTab = requestedTab
        pendingNotificationNonce += 1
        if (requestedTab == AppTab.DASHBOARD && requestedHeatmapYear != null) {
            pendingHeatmapYear = requestedHeatmapYear
            pendingHeatmapFocusNonce += 1
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleNotificationIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            val app = application as AttendEaseApp
            val factory = remember(app) { AttendEaseViewModel.Factory(app) }
            val attendEaseViewModel: AttendEaseViewModel = viewModel(factory = factory)
            val uiState by attendEaseViewModel.uiState.collectAsStateWithLifecycle()
            val hasRequestedNotifPermission by attendEaseViewModel
                .hasRequestedNotificationPermission
                .collectAsStateWithLifecycle()

            var notificationResetNonce by remember { mutableIntStateOf(0) }
            LaunchedEffect(pendingNotificationNonce) {
                val targetTab = pendingNotificationTab
                if (pendingNotificationNonce > 0 && targetTab != null) {
                    attendEaseViewModel.selectTab(targetTab)
                    notificationResetNonce += 1
                    pendingNotificationTab = null
                }
            }

            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            var startupPermissionChecked by rememberSaveable { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) {
                attendEaseViewModel.resyncReminders()
            }

            DisposableEffect(lifecycleOwner, uiState.isStoreLoaded) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME && uiState.isStoreLoaded) {
                        attendEaseViewModel.resyncReminders()
                        attendEaseViewModel.refreshInstallPermissionState()
                        WidgetUpdater.refreshAllAsync(app)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(uiState.isStoreLoaded, hasRequestedNotifPermission) {
                val alreadyRequested = hasRequestedNotifPermission ?: return@LaunchedEffect
                if (!uiState.isStoreLoaded || startupPermissionChecked) return@LaunchedEffect
                startupPermissionChecked = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val remindersActive = uiState.settings.enableClassReminder ||
                        uiState.settings.enableMissedClassReminder
                    if (remindersActive && !alreadyRequested) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        attendEaseViewModel.markNotificationPermissionRequested()
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.settings.themeOption) {
                ThemeOption.SYSTEM -> systemDark
                ThemeOption.LIGHT -> false
                ThemeOption.DARK, ThemeOption.AMOLED -> true
            }

            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

            val popupBlurController = remember { PopupBlurController() }

            AttendEaseTheme(
                themeOption = uiState.settings.themeOption,
                accentColor = uiState.settings.accentColor,
                monochromeMode = uiState.settings.monochromeMode,
                disableAnimations = uiState.settings.disableAnimations,
                disableTranslucency = uiState.settings.disableTranslucency,
                systemDarkTheme = systemDark,
            ) {
                CompositionLocalProvider(LocalPopupBlurController provides popupBlurController) {
                    PopupBlurContainer(controller = popupBlurController) {
                        HomeNavigationScreen(
                            uiState = uiState,
                            viewModel = attendEaseViewModel,
                            notificationResetNonce = notificationResetNonce,
                            heatmapFocusYear = pendingHeatmapYear,
                            heatmapFocusNonce = pendingHeatmapFocusNonce,
                        )
                    }
                }
            }
        }
    }
}
