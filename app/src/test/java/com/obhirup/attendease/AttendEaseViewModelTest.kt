package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.state.AttendEaseViewModel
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class AttendEaseViewModelTest {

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
    fun `tab switching settings persistence and theme focus propagation work reactively`() = runTest(testDispatcher) {
        val dsFile = File(tempFolder.newFolder("vm_ds"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        val attendanceRepo = AttendanceRepository(
            storageDir = tempFolder.newFolder("vm_store"),
            ioDispatcher = testDispatcher,
        )

        val appliedIcons = mutableListOf<AccentColor>()
        val vm = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            onAppIconChanged = { appliedIcons.add(it) },
        )

        val loadedState = vm.uiState.first { it.isStoreLoaded }
        assertTrue(loadedState.isStoreLoaded)
        assertEquals(AppTab.DAILY.index, vm.activeTabIndex.value)

        // Tab switching & clamping
        vm.selectTab(AppTab.DASHBOARD)
        assertEquals(2, vm.uiState.value.activeTabIndex)
        assertEquals(AppTab.DASHBOARD, vm.uiState.value.activeTab)

        vm.selectTab(99)
        assertEquals(AppTab.SETTINGS.index, vm.uiState.value.activeTabIndex)

        vm.selectTab(-5)
        assertEquals(AppTab.DAILY.index, vm.uiState.value.activeTabIndex)

        // Settings toggles propagate into combined uiState and resolved palette
        vm.setThemeOption(ThemeOption.AMOLED)
        vm.setAccentColor(AccentColor.EMERALD)
        vm.setAppIconColor(AccentColor.BLUE)
        vm.setMonochromeMode(true)
        vm.setDisableAnimations(true)
        vm.setHideNavBarLabels(true)
        vm.setUsePointsSystem(false)
        vm.setShowAttendanceHeatmap(false)

        val current = vm.uiState.value.settings
        assertEquals(ThemeOption.AMOLED, current.themeOption)
        assertEquals(AccentColor.EMERALD, current.accentColor)
        assertEquals(AccentColor.BLUE, current.appIconColor)
        assertEquals(listOf(AccentColor.BLUE), appliedIcons)
        assertTrue(current.monochromeMode)
        assertTrue(current.disableAnimations)
        assertFalse(current.disableTranslucency)
        assertTrue(current.hideNavBarLabels)
        assertFalse(current.usePointsSystem)
        assertFalse(current.showAttendanceHeatmap)

        val palette = resolveAppPalette(
            themeOption = current.themeOption,
            systemDarkTheme = false,
            accentColor = current.accentColor,
            monochromeMode = current.monochromeMode,
            disableAnimations = current.disableAnimations,
            disableTranslucency = current.disableTranslucency,
        )
        assertTrue(palette.amoledMode)
        assertTrue(palette.monochromeMode)
        assertFalse(palette.animationsEnabled)

        // Active timetable resolution from store
        val tt = attendanceRepo.createTimetable("Sem 6")
        vm.setActiveTimetableId(tt.id)
        val activeTt = vm.uiState.value.activeTimetable
        assertNotNull(activeTt)
        assertEquals("Sem 6", activeTt?.name)
    }
}
