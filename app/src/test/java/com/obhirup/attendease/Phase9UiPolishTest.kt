package com.obhirup.attendease

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.navigation.resolveCapsulePositionForDrag
import com.obhirup.attendease.ui.navigation.resolveTabIndexForDrag
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.resolveAppPalette
import com.obhirup.attendease.ui.theme.toAmoledColor
import com.obhirup.attendease.ui.theme.toColor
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class Phase9UiPolishTest {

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
    fun `glass nav bar drag reaches slot 3 settings cleanly and reverses across all slots`() {
        val barWidth = 420f
        val pad = 10f // usableWidth = 400f -> 100f per slot across 4 tabs

        // Slot boundaries in LTR:
        // slot 0: [10..110), slot 1: [110..210), slot 2: [210..310), slot 3 (Settings): [310..410]
        assertEquals(0, resolveTabIndexForDrag(pointerX = -20f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(0, resolveTabIndexForDrag(pointerX = 60f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(1, resolveTabIndexForDrag(pointerX = 150f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(2, resolveTabIndexForDrag(pointerX = 260f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(3, resolveTabIndexForDrag(pointerX = 315f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(3, resolveTabIndexForDrag(pointerX = 365f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(3, resolveTabIndexForDrag(pointerX = 460f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))

        // Dragging smoothly right from slot 2 into slot 3 maps capsule past center 2.5 to 3.0
        val posEnteringSettings = resolveCapsulePositionForDrag(pointerX = 360f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4)
        assertEquals(3.0f, posEnteringSettings, 0.01f)
        val posLeftEdge = resolveCapsulePositionForDrag(pointerX = 5f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4)
        assertEquals(0.0f, posLeftEdge, 0.01f)

        // Reverse drag from Settings back to Dashboard/Timetable/Daily
        assertEquals(2, resolveTabIndexForDrag(pointerX = 290f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(1, resolveTabIndexForDrag(pointerX = 180f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))
        assertEquals(0, resolveTabIndexForDrag(pointerX = 40f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4))

        // RTL mirrors cleanly so dragging left reaches slot 3 (Settings)
        assertEquals(3, resolveTabIndexForDrag(pointerX = 30f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4, isLtr = false))
        assertEquals(0, resolveTabIndexForDrag(pointerX = 390f, barWidthPx = barWidth, horizontalPaddingPx = pad, tabCount = 4, isLtr = false))
    }

    @Test
    fun `nav tab uses Timetable wording and calmed amoled palette dials back brightness`() {
        assertEquals("Timetable", AppTab.ROUTINE.navLabel)
        assertEquals("Timetable", AppTab.ROUTINE.screenTitle)

        // Every AMOLED accent variant is calmer (lower relative luminance) than its standard counterpart
        for (accent in AccentColor.entries) {
            assertTrue(
                "Expected calm AMOLED accent luminance < standard for $accent",
                accent.toAmoledColor().luminance() < accent.toColor().luminance(),
            )
        }

        val amoled = resolveAppPalette(
            themeOption = ThemeOption.AMOLED,
            systemDarkTheme = true,
            accentColor = AccentColor.BLUE,
            monochromeMode = false,
        )
        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertTrue(amoled.textPrimary.luminance() < 0.85f)
        assertTrue(amoled.border.alpha < 0.25f)
        assertTrue(amoled.dialogBorder.alpha > amoled.border.alpha)

        // Standard Light and Dark remain untouched
        val light = resolveAppPalette(
            themeOption = ThemeOption.LIGHT,
            systemDarkTheme = false,
            accentColor = AccentColor.BLUE,
        )
        val dark = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = true,
            accentColor = AccentColor.BLUE,
        )
        assertEquals(AppColors.SkyBlue, light.accent)
        assertEquals(AppColors.SkyBlue, dark.accent)
        assertNotEquals(dark.accent, amoled.accent)
    }

    @Test
    fun `unified timetable lifecycle supports create switch rename archive restore delete preserving records`() =
        runTest(testDispatcher) {
            val dsDir = tempFolder.newFolder("phase9_ds")
            val storeDir = tempFolder.newFolder("phase9_store")
            val ds = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(dsDir, "settings.preferences_pb") },
            )
            val vm = AttendEaseViewModel(
                settingsRepository = SettingsRepository(ds),
                attendanceRepository = AttendanceRepository(storageDir = storeDir, ioDispatcher = testDispatcher),
            )
            vm.uiState.first { it.isStoreLoaded }

            vm.createTimetable("Semester 3")
            val tt1 = vm.uiState.value.activeTimetable!!
            vm.createTimetable("Semester 4")
            val tt2 = vm.uiState.value.activeTimetable!!
            assertEquals("Semester 4", tt2.name)

            // Switch active back to tt1 then tt2
            vm.switchActiveTimetable(tt1.id)
            assertEquals(tt1.id, vm.uiState.value.activeTimetable?.id)
            vm.switchActiveTimetable(tt2.id)
            assertEquals(tt2.id, vm.uiState.value.activeTimetable?.id)

            // Inline rename
            vm.renameTimetable(tt2.id, "Semester 4 Honors")
            assertEquals("Semester 4 Honors", vm.uiState.value.activeTimetable?.name)

            // Record attendance against tt1 before archiving/deleting
            val session = ClassSession(id = "s_legacy", subject = "Operating Systems", dayOfWeek = 1)
            vm.addClassSession(session, timetableId = tt1.id)
            vm.setAttendance(
                timetableId = tt1.id,
                session = session,
                date = LocalDate.of(2026, 9, 14),
                status = AttendanceStatus.PRESENT,
            )

            // Archive -> Restore -> Delete tt1
            vm.archiveTimetable(tt1.id)
            assertEquals(1, vm.uiState.value.archivedTimetables.size)
            assertEquals(1, vm.uiState.value.activeTimetables.size)

            vm.unarchiveTimetable(tt1.id)
            assertEquals(0, vm.uiState.value.archivedTimetables.size)
            assertEquals(2, vm.uiState.value.activeTimetables.size)

            vm.deleteTimetable(tt1.id)
            assertEquals(1, vm.uiState.value.store.timetables.size)
            assertEquals(tt2.id, vm.uiState.value.activeTimetable?.id)
            assertEquals(1, vm.uiState.value.store.records.size)
        }

    @Test
    fun `legacy backup json v0_2_0-beta serialization keys remain intact after timetable wording sweep`() {
        val legacyJson = """
            {
              "timetables": [
                {
                  "id": "tt_old",
                  "name": "Semester 1",
                  "isArchived": false,
                  "createdAt": "2025-08-01T09:00:00",
                  "sessions": []
                }
              ],
              "settings": {
                "themeOption": "amoled",
                "accentColor": "irisPastel",
                "activeTimetableId": "tt_old"
              }
            }
        """.trimIndent()

        val payload = BackupSerializer.parseBackupJson(legacyJson)
        assertFalse(payload.timetables.isEmpty())
        assertEquals("Semester 1", payload.timetables.first().name)
        assertEquals(ThemeOption.AMOLED, payload.settings.themeOption)
        assertEquals(AccentColor.IRIS_PASTEL, payload.settings.accentColor)
        assertEquals("tt_old", payload.settings.activeTimetableId)

        val reencoded = BackupSerializer.exportBackupJson(payload)
        assertTrue(reencoded.contains("\"timetables\""))
        assertTrue(reencoded.contains("\"activeTimetableId\""))
    }
}
