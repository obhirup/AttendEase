package com.obhirup.attendease

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.ui.state.AttendEaseViewModel
import com.obhirup.attendease.update.AppUpdater
import com.obhirup.attendease.update.UpdateCheckResult
import com.obhirup.attendease.update.UpdateDownloadState
import com.obhirup.attendease.update.UpdateReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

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

    private class FakeAppUpdater(
        override val isSupported: Boolean = true,
        var nextCheckResult: UpdateCheckResult = UpdateCheckResult.UpToDate,
    ) : AppUpdater {
        var checkCallCount = 0

        override suspend fun checkForUpdates(
            includeBetaReleases: Boolean,
            currentVersion: String,
        ): UpdateCheckResult {
            checkCallCount += 1
            return nextCheckResult
        }

        override fun downloadUpdate(
            context: Context,
            release: UpdateReleaseInfo,
        ): Flow<UpdateDownloadState> = flowOf(UpdateDownloadState.Idle)

        override fun canInstallPackages(context: Context): Boolean = true
        override fun openUnknownSourcesSettings(context: Context) = Unit
        override fun launchApkInstaller(context: Context, apkFile: File): Boolean = true
        override fun cleanupStaleApks(context: Context) = Unit
    }

    private fun sampleRelease(tag: String = "v0.4.1"): UpdateReleaseInfo = UpdateReleaseInfo(
        tagName = tag,
        versionName = tag.removePrefix("v"),
        title = "AttendEase $tag",
        releaseNotes = "Release notes for $tag",
        downloadUrl = "https://example.com/AttendEase-github.apk",
        assetName = "AttendEase-github.apk",
        assetSizeBytes = 2_600_000L,
        htmlUrl = "https://example.com/releases/$tag",
        publishedAt = "2026-12-09T12:00:00Z",
        isPrerelease = tag.contains("-"),
    )

    @Test
    fun `launch check runs once per day shows dialog and Later vs Skip keep settings badge active`() = runTest(testDispatcher) {
        val dsFile = File(tempFolder.newFolder("ds1"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        val attendanceRepo = AttendanceRepository(
            storageDir = tempFolder.newFolder("store1"),
            ioDispatcher = testDispatcher,
        )

        val fakeUpdater = FakeAppUpdater(
            nextCheckResult = UpdateCheckResult.UpdateAvailable(sampleRelease("v0.4.1")),
        )
        val dayOne = LocalDate.of(2026, 12, 8)
        val vm1 = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            appUpdater = fakeUpdater,
            currentVersionName = "0.4.0-beta",
            todayProvider = { dayOne },
        )
        vm1.uiState.first { it.isStoreLoaded }

        assertEquals(1, fakeUpdater.checkCallCount)
        assertTrue(vm1.uiState.value.updateState.showUpdateDialog)
        assertTrue(vm1.uiState.value.updateState.hasAvailableUpdate)
        assertEquals("2026-12-08", vm1.uiState.value.updateState.lastUpdateCheckDate)

        // Tap Later: hides modal for session, keeps Settings badge active
        vm1.dismissUpdateDialogLater()
        assertFalse(vm1.uiState.value.updateState.showUpdateDialog)
        assertTrue(vm1.uiState.value.updateState.hasAvailableUpdate)

        // Second launch on the same calendar day: throttled (no network check), badge still cached
        val vmSameDay = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            appUpdater = fakeUpdater,
            currentVersionName = "0.4.0-beta",
            todayProvider = { dayOne },
        )
        vmSameDay.uiState.first { it.isStoreLoaded }
        assertEquals(1, fakeUpdater.checkCallCount)
        assertFalse(vmSameDay.uiState.value.updateState.showUpdateDialog)
        assertTrue(vmSameDay.uiState.value.updateState.hasAvailableUpdate)

        // Launch on next calendar day: check runs again and re-prompts since Later was used
        val vmNextDay = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            appUpdater = fakeUpdater,
            currentVersionName = "0.4.0-beta",
            todayProvider = { dayOne.plusDays(1) },
        )
        vmNextDay.uiState.first { it.isStoreLoaded }
        assertEquals(2, fakeUpdater.checkCallCount)
        assertTrue(vmNextDay.uiState.value.updateState.showUpdateDialog)

        // Tap Skip Version: persists skippedUpdateTag, hides modal, keeps Settings badge active
        vmNextDay.skipAvailableUpdate()
        assertFalse(vmNextDay.uiState.value.updateState.showUpdateDialog)
        assertTrue(vmNextDay.uiState.value.updateState.hasAvailableUpdate)
        assertEquals("v0.4.1", vmNextDay.uiState.value.updateState.skippedUpdateTag)

        // Launch on day 3: check runs, finds v0.4.1 again, does NOT pop dialog because tag is skipped
        val vmDayThree = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            appUpdater = fakeUpdater,
            currentVersionName = "0.4.0-beta",
            todayProvider = { dayOne.plusDays(2) },
        )
        vmDayThree.uiState.first { it.isStoreLoaded }
        assertEquals(3, fakeUpdater.checkCallCount)
        assertFalse(vmDayThree.uiState.value.updateState.showUpdateDialog)
        assertTrue(vmDayThree.uiState.value.updateState.hasAvailableUpdate)
    }

    @Test
    fun `backup restore does not overwrite device-local update preferences and manual connectivity states map cleanly`() = runTest(testDispatcher) {
        val dsFile = File(tempFolder.newFolder("ds2"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        val attendanceRepo = AttendanceRepository(
            storageDir = tempFolder.newFolder("store2"),
            ioDispatcher = testDispatcher,
        )

        val fakeUpdater = FakeAppUpdater(
            nextCheckResult = UpdateCheckResult.NoInternet,
        )
        val vm = AttendEaseViewModel(
            settingsRepository = settingsRepo,
            attendanceRepository = attendanceRepo,
            appUpdater = fakeUpdater,
            currentVersionName = "0.4.0-beta",
            todayProvider = { LocalDate.of(2026, 12, 8) },
        )
        vm.uiState.first { it.isStoreLoaded }

        // Silent auto-check failure must not surface status text or dialog
        assertFalse(vm.uiState.value.updateState.showUpdateDialog)
        assertNull(vm.uiState.value.updateState.manualStatusMessage)

        // Manual NoInternet surfaces plain status text
        vm.checkForUpdatesManually()
        assertEquals("Not connected to the internet.", vm.uiState.value.updateState.manualStatusMessage)

        // Manual GithubUnreachable surfaces plain status text
        fakeUpdater.nextCheckResult = UpdateCheckResult.GithubUnreachable
        vm.checkForUpdatesManually()
        assertEquals("GitHub is unreachable.", vm.uiState.value.updateState.manualStatusMessage)

        // Configure device-local update preferences and export/restore attendance backup
        vm.setAutoCheckUpdates(false)
        vm.setIncludeBetaUpdates(false)
        settingsRepo.setSkippedUpdateTag("v0.4.1")
        val backupJson = vm.generateBackupJson()
        assertFalse(backupJson.contains("autoCheckUpdates"))
        assertFalse(backupJson.contains("skippedUpdateTag"))

        val restoreResult = vm.restoreBackupSync(backupJson)
        assertTrue(restoreResult.isSuccess)
        assertFalse(vm.uiState.value.updateState.autoCheckUpdates)
        assertFalse(vm.uiState.value.updateState.includeBetaUpdates)
        assertEquals("v0.4.1", vm.uiState.value.updateState.skippedUpdateTag)

        // Subsequent manual UpToDate clears cached release and sets status message
        fakeUpdater.nextCheckResult = UpdateCheckResult.UpdateAvailable(sampleRelease("v0.4.2"))
        vm.checkForUpdatesManually()
        assertNotNull(vm.uiState.value.updateState.availableRelease)
        assertNull(vm.uiState.value.updateState.manualStatusMessage)

        fakeUpdater.nextCheckResult = UpdateCheckResult.UpToDate
        vm.checkForUpdatesManually()
        assertNull(vm.uiState.value.updateState.availableRelease)
        assertEquals("You are on the latest version.", vm.uiState.value.updateState.manualStatusMessage)
    }
}
