package com.obhirup.attendease

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.ui.components.DefaultPopupBlurRadius
import com.obhirup.attendease.ui.components.gradientAppBarCollapsedSurfaceColor
import com.obhirup.attendease.ui.components.gradientAppBarTopColor
import com.obhirup.attendease.ui.components.resolveEffectivePopupBlurRadius
import com.obhirup.attendease.ui.navigation.resolveCapsulePositionForDrag
import com.obhirup.attendease.ui.navigation.resolveTabIndexForDrag
import com.obhirup.attendease.ui.screens.settings.resolveBackupFolderName
import com.obhirup.attendease.ui.state.AppTab
import com.obhirup.attendease.ui.theme.resolveAppPalette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class Phase10StabilizationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `nav bar out-of-bounds drag strictly clamps capsule position and active slot across all four tabs`() {
        val barWidth = 420f
        val pad = 10f

        // Extreme left & right out-of-bounds drags still clamp squarely onto slots 0 and 3 (Settings)
        assertEquals(AppTab.DAILY.index, resolveTabIndexForDrag(-1200f, barWidth, pad, 4))
        assertEquals(0f, resolveCapsulePositionForDrag(-1200f, barWidth, pad, 4), 0.001f)

        assertEquals(AppTab.SETTINGS.index, resolveTabIndexForDrag(5000f, barWidth, pad, 4))
        assertEquals(3f, resolveCapsulePositionForDrag(5000f, barWidth, pad, 4), 0.001f)

        // Sweeping continuously left-to-right covers every slot monotonically without skipping Settings
        val sampleXs = listOf(10f, 60f, 120f, 170f, 220f, 280f, 320f, 390f)
        val resolvedSlots = sampleXs.map { resolveTabIndexForDrag(it, barWidth, pad, 4) }
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 3, 3), resolvedSlots)

        // Reverse drag out of Settings back through Dashboard -> Timetable -> Daily
        val reverseXs = listOf(390f, 290f, 180f, 40f, -100f)
        assertEquals(listOf(3, 2, 1, 0, 0), reverseXs.map { resolveTabIndexForDrag(it, barWidth, pad, 4) })

        // RTL clamping symmetrically keeps slot [0..3] valid
        assertEquals(3, resolveTabIndexForDrag(-300f, barWidth, pad, 4, isLtr = false))
        assertEquals(0, resolveTabIndexForDrag(900f, barWidth, pad, 4, isLtr = false))
    }

    @Test
    fun `three focus toggles act independently across palette without cross-toggling`() {
        // 1. Only monochromeMode enabled -> grayscale colors, animations & translucency remain enabled
        val onlyMono = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = true,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = true,
            disableAnimations = false,
            disableTranslucency = false,
        )
        assertTrue(onlyMono.monochromeMode)
        assertTrue(onlyMono.animationsEnabled)
        assertFalse(onlyMono.disableAnimations)
        assertFalse(onlyMono.disableTranslucency)

        // 2. Only disableAnimations enabled -> instant transitions, colored palette, translucency intact
        val onlyNoAnim = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = true,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = false,
            disableAnimations = true,
            disableTranslucency = false,
        )
        assertFalse(onlyNoAnim.monochromeMode)
        assertTrue(onlyNoAnim.disableAnimations)
        assertFalse(onlyNoAnim.disableTranslucency)
        assertEquals(0, onlyNoAnim.animDurationMillis(240))

        // 3. Only disableTranslucency enabled -> solid opaque surfaces, colored palette, animations intact
        val onlyOpaque = resolveAppPalette(
            themeOption = ThemeOption.DARK,
            systemDarkTheme = true,
            accentColor = AccentColor.IRIS_PASTEL,
            monochromeMode = false,
            disableAnimations = false,
            disableTranslucency = true,
        )
        assertFalse(onlyOpaque.monochromeMode)
        assertFalse(onlyOpaque.disableAnimations)
        assertTrue(onlyOpaque.disableTranslucency)
        assertEquals(240, onlyOpaque.animDurationMillis(240))
    }

    @Test
    fun `DataStore migrates legacy focus_mode and performance_mode keys when new keys are absent`() =
        runTest {
            // Case A: legacy focus_mode = true
            val dsFileA = File(tempFolder.newFolder("mig_a"), "settings_a.preferences_pb")
            val dsA = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { dsFileA })
            dsA.edit { prefs ->
                prefs[booleanPreferencesKey("focus_mode")] = true
                prefs[booleanPreferencesKey("performance_mode")] = false
            }
            val repoA = SettingsRepository(dsA)
            val migratedA = repoA.getCurrentSettings()
            assertTrue(migratedA.disableAnimations)
            assertTrue(migratedA.monochromeMode)
            assertFalse(migratedA.disableTranslucency)

            // Updating one toggle writes the 3 new keys and lets user turn disableAnimations back off independently
            repoA.setDisableAnimations(false)
            val afterUpdateA = repoA.getCurrentSettings()
            assertFalse(afterUpdateA.disableAnimations)
            assertTrue(afterUpdateA.monochromeMode)
            assertFalse(afterUpdateA.disableTranslucency)

            // Case B: legacy performance_mode = true
            val dsFileB = File(tempFolder.newFolder("mig_b"), "settings_b.preferences_pb")
            val dsB = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { dsFileB })
            dsB.edit { prefs ->
                prefs[booleanPreferencesKey("focus_mode")] = false
                prefs[booleanPreferencesKey("performance_mode")] = true
            }
            val repoB = SettingsRepository(dsB)
            val migratedB = repoB.getCurrentSettings()
            assertTrue(migratedB.disableAnimations)
            assertTrue(migratedB.disableTranslucency)
            assertFalse(migratedB.monochromeMode)
        }

    @Test
    fun `BackupSerializer imports legacy v0_2_0-beta focusMode and Phase 8 performanceMode cleanly`() {
        val legacyFocusJson = """
            {
              "settings": {
                "themeMode": "dark",
                "activeColor": "emerald",
                "focusMode": true
              }
            }
        """.trimIndent()
        val parsedFocus = BackupSerializer.parseBackupJson(legacyFocusJson).settings
        assertTrue(parsedFocus.disableAnimations)
        assertTrue(parsedFocus.monochromeMode)
        assertFalse(parsedFocus.disableTranslucency)

        val reencoded = BackupSerializer.generateBackupJson(
            timetables = emptyList(),
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            settings = AppSettings(
                disableAnimations = true,
                disableTranslucency = false,
                monochromeMode = true,
            ),
        )
        assertTrue(reencoded.contains("\"disableAnimations\": true"))
        assertTrue(reencoded.contains("\"disableTranslucency\": false"))
        assertTrue(reencoded.contains("\"monochromeMode\": true"))
    }

    @Test
    fun `popup blur uses subtle 6dp radius and gradient app bar top tint is prominent when translucent`() {
        assertEquals(6.dp, DefaultPopupBlurRadius)
        assertEquals(6.dp, resolveEffectivePopupBlurRadius(isBlurred = true, disableTranslucency = false, progress = 1f, supportsHardwareBlur = true))
        assertEquals(0.dp, resolveEffectivePopupBlurRadius(isBlurred = true, disableTranslucency = true, progress = 1f, supportsHardwareBlur = true))

        val light = resolveAppPalette(ThemeOption.LIGHT, systemDarkTheme = false, accentColor = AccentColor.IRIS_PASTEL)
        val dark = resolveAppPalette(ThemeOption.DARK, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL)
        val amoled = resolveAppPalette(ThemeOption.AMOLED, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL)
        val darkOpaque = resolveAppPalette(ThemeOption.DARK, systemDarkTheme = true, accentColor = AccentColor.IRIS_PASTEL, disableTranslucency = true)

        assertNotEquals(light.background, gradientAppBarTopColor(light))
        assertTrue(gradientAppBarTopColor(dark).luminance() > dark.background.luminance())
        assertTrue(gradientAppBarTopColor(amoled).luminance() > 0f)
        assertTrue(gradientAppBarTopColor(amoled).luminance() > gradientAppBarCollapsedSurfaceColor(amoled).luminance())
        assertEquals(darkOpaque.background, gradientAppBarTopColor(darkOpaque))
        assertEquals(darkOpaque.background, gradientAppBarCollapsedSurfaceColor(darkOpaque))
    }

    @Test
    fun `SAF backup folder extraction resolves Download Documents subfolders and opaque fallbacks`() {
        assertEquals(
            "Downloads",
            resolveBackupFolderName(
                documentId = "primary:Download/attendease_backup_2026-11-30.json",
                authority = "com.android.externalstorage.documents",
                path = "/document/primary:Download/attendease_backup_2026-11-30.json",
            ),
        )
        assertEquals(
            "Backups",
            resolveBackupFolderName(
                documentId = "primary:Documents/Backups/attendease.json",
                authority = "com.android.externalstorage.documents",
                path = "/document/primary:Documents/Backups/attendease.json",
            ),
        )
        assertEquals(
            "Documents",
            resolveBackupFolderName(
                documentId = "primary:Documents/attendease.json",
                authority = "com.android.externalstorage.documents",
                path = null,
            ),
        )
        assertEquals(
            "AttendEase",
            resolveBackupFolderName(
                documentId = "primary:AttendEase/attendease.json",
                authority = "com.android.externalstorage.documents",
                path = null,
            ),
        )
        assertEquals(
            "Downloads",
            resolveBackupFolderName(
                documentId = "msf:10492",
                authority = "com.android.providers.downloads.documents",
                path = "/document/msf:10492",
            ),
        )
        assertEquals(
            "selected folder",
            resolveBackupFolderName(
                documentId = null,
                authority = "com.example.provider",
                path = "/item/998877",
            ),
        )
        assertEquals(
            "selected folder",
            resolveBackupFolderName(
                documentId = null,
                authority = null,
                path = null,
            ),
        )
    }
}
