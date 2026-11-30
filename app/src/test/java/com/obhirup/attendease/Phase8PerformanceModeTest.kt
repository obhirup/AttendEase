package com.obhirup.attendease

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.components.AppTransitions
import com.obhirup.attendease.ui.components.DefaultPopupBlurRadius
import com.obhirup.attendease.ui.components.PopupBlurController
import com.obhirup.attendease.ui.components.resolveEffectivePopupBlurRadius
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.resolveAppPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class Phase8PerformanceModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `three focus toggles default false persist independently via DataStore and ViewModel`() =
        runTest(testDispatcher) {
            val defaults = AppSettings()
            assertFalse(defaults.disableAnimations)
            assertFalse(defaults.disableTranslucency)
            assertFalse(defaults.monochromeMode)

            val dsDir = tempFolder.newFolder("perf_ds")
            val storeDir = tempFolder.newFolder("perf_store")
            val dsFile = File(dsDir, "settings.preferences_pb")
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { dsFile },
            )
            val settingsRepo = SettingsRepository(ds)
            val attendanceRepo = AttendanceRepository(
                storageDir = storeDir,
                ioDispatcher = testDispatcher,
            )

            val vm = AttendEaseViewModel(
                settingsRepository = settingsRepo,
                attendanceRepository = attendanceRepo,
            )
            val loaded = vm.uiState.first { it.isStoreLoaded }
            assertFalse(loaded.disableAnimations)
            assertFalse(loaded.disableTranslucency)
            assertFalse(loaded.monochromeMode)

            vm.setDisableAnimations(true)
            assertTrue(vm.uiState.value.disableAnimations)
            assertFalse(vm.uiState.value.disableTranslucency)
            assertFalse(vm.uiState.value.monochromeMode)

            vm.setDisableTranslucency(true)
            assertTrue(vm.uiState.value.disableTranslucency)
            assertFalse(vm.uiState.value.monochromeMode)

            vm.setMonochromeMode(true)
            val allOn = vm.uiState.value
            assertTrue(allOn.disableAnimations)
            assertTrue(allOn.disableTranslucency)
            assertTrue(allOn.monochromeMode)

            val persisted = settingsRepo.getCurrentSettings()
            assertTrue(persisted.disableAnimations)
            assertTrue(persisted.disableTranslucency)
            assertTrue(persisted.monochromeMode)

            vm.setDisableAnimations(false)
            vm.setDisableTranslucency(false)
            vm.setMonochromeMode(false)
            assertFalse(vm.uiState.value.disableAnimations)
            assertFalse(vm.uiState.value.disableTranslucency)
            assertFalse(vm.uiState.value.monochromeMode)
        }

    @Test
    fun `backup json migrates legacy focusMode and performanceMode keys and round-trips new toggles`() {
        val enabledSettings = AppSettings(
            themeOption = ThemeOption.DARK,
            accentColor = AccentColor.EMERALD,
            disableAnimations = true,
            disableTranslucency = true,
            monochromeMode = false,
        )
        val raw = BackupSerializer.generateBackupJson(
            timetables = emptyList(),
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            settings = enabledSettings,
        )
        val restored = BackupSerializer.parseBackupJson(raw)
        assertTrue(restored.settings.disableAnimations)
        assertTrue(restored.settings.disableTranslucency)
        assertFalse(restored.settings.monochromeMode)
        assertEquals(ThemeOption.DARK, restored.settings.themeOption)
        assertEquals(AccentColor.EMERALD, restored.settings.accentColor)

        val legacyPerformanceJson = """
            {
              "version": "1.0.0",
              "settings": {
                "themeMode": "light",
                "activeColor": "blue",
                "focusMode": false,
                "performanceMode": true
              }
            }
        """.trimIndent()
        val parsedPerf = BackupSerializer.parseBackupJson(legacyPerformanceJson)
        assertTrue(parsedPerf.settings.disableAnimations)
        assertTrue(parsedPerf.settings.disableTranslucency)
        assertFalse(parsedPerf.settings.monochromeMode)
        assertEquals(AccentColor.BLUE, parsedPerf.settings.accentColor)
    }

    @Test
    fun `disableAnimations and disableTranslucency work independently while keeping active color palette`() {
        val lightPerf = resolveAppPalette(
            themeOption = ThemeOption.LIGHT,
            systemDarkTheme = false,
            accentColor = AccentColor.BLUE,
            monochromeMode = false,
            disableAnimations = true,
            disableTranslucency = true,
        )
        assertTrue(lightPerf.disableTranslucency)
        assertTrue(lightPerf.disableAnimations)
        assertFalse(lightPerf.animationsEnabled)
        assertFalse(lightPerf.monochromeMode)
        assertEquals(0, lightPerf.animDurationMillis(240))
        assertEquals(AppColors.SkyBlue, lightPerf.accent)
        assertEquals(AppColors.Present, lightPerf.present)
        assertEquals(AppColors.Late, lightPerf.late)
        assertEquals(AppColors.Absent, lightPerf.absent)
        assertEquals(AppColors.Holiday, lightPerf.holiday)

        val amoledPerf = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = true,
            accentColor = AccentColor.AMBER,
            monochromeMode = false,
            disableAnimations = true,
            disableTranslucency = true,
        )
        assertTrue(amoledPerf.amoledMode)
        assertTrue(amoledPerf.disableAnimations)
        assertTrue(amoledPerf.disableTranslucency)
        assertEquals(AppColors.AmoledAmber, amoledPerf.accent)
        assertEquals(AppColors.AmoledBorder, amoledPerf.border)
        assertEquals(AppColors.AmoledPopupBorder, amoledPerf.dialogBorder)
    }

    @Test
    fun `AppTransitions returns instant zero-duration transitions when disableAnimations is true`() {
        assertEquals(0, AppTransitions.durationMillis(disableAnimations = true, normalMillis = 220))
        assertTrue(AppTransitions.tweenSpec<Float>(disableAnimations = true) is SnapSpec)
        assertEquals(
            EnterTransition.None,
            AppTransitions.tabEnterTransition(disableAnimations = true, direction = 1),
        )
        assertEquals(
            ExitTransition.None,
            AppTransitions.tabExitTransition(disableAnimations = true, direction = -1),
        )
        assertEquals(
            EnterTransition.None,
            AppTransitions.screenEnterTransition(disableAnimations = true),
        )
        assertEquals(
            ExitTransition.None,
            AppTransitions.screenExitTransition(disableAnimations = true),
        )
        assertEquals(
            EnterTransition.None,
            AppTransitions.navBarEnterTransition(disableAnimations = true),
        )
        assertEquals(
            ExitTransition.None,
            AppTransitions.navBarExitTransition(disableAnimations = true),
        )
    }

    @Test
    fun `popup blur radius uses 6dp and drops to 0dp when disableTranslucency is true`() {
        assertEquals(6.dp, DefaultPopupBlurRadius)
        val controller = PopupBlurController()
        controller.acquire()
        assertTrue(controller.isBlurred)

        assertEquals(
            0.dp,
            resolveEffectivePopupBlurRadius(
                isBlurred = controller.isBlurred,
                disableTranslucency = true,
                progress = 1f,
                supportsHardwareBlur = true,
            ),
        )
        assertEquals(
            6.dp,
            resolveEffectivePopupBlurRadius(
                isBlurred = controller.isBlurred,
                disableTranslucency = false,
                progress = 1f,
                supportsHardwareBlur = true,
            ),
        )
    }
}
