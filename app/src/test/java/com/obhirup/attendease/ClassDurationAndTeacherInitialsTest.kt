package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.BackupData
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.domain.DEFAULT_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.MAX_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.MIN_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.clampClassDurationMinutes
import com.obhirup.attendease.domain.computeDefaultEndMinutes
import com.obhirup.attendease.domain.computeDefaultEndTime
import com.obhirup.attendease.domain.formatDurationMinutes
import com.obhirup.attendease.domain.formatTeacherInitials
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime

class ClassDurationAndTeacherInitialsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `defaultClassDurationMinutes defaults to 45 and clamps bounds`() {
        assertEquals(45, DEFAULT_CLASS_DURATION_MINUTES)
        assertEquals(5, MIN_CLASS_DURATION_MINUTES)
        assertEquals(480, MAX_CLASS_DURATION_MINUTES)
        assertEquals(45, AppSettings().defaultClassDurationMinutes)

        assertEquals(5, clampClassDurationMinutes(-10))
        assertEquals(5, clampClassDurationMinutes(0))
        assertEquals(5, clampClassDurationMinutes(4))
        assertEquals(5, clampClassDurationMinutes(5))
        assertEquals(45, clampClassDurationMinutes(45))
        assertEquals(90, clampClassDurationMinutes(90))
        assertEquals(480, clampClassDurationMinutes(480))
        assertEquals(480, clampClassDurationMinutes(481))
        assertEquals(480, clampClassDurationMinutes(9999))
    }

    @Test
    fun `computeDefaultEndTime adds duration and clamps at 23_59 without wrapping`() {
        assertEquals(9 to 45, computeDefaultEndTime(9, 0, 45))
        assertEquals(11 to 30, computeDefaultEndTime(10, 0, 90))
        assertEquals(LocalTime.of(10, 15), computeDefaultEndTime(LocalTime.of(9, 0), 75))

        // Midnight boundary clamping
        assertEquals(23 to 59, computeDefaultEndTime(23, 30, 45))
        assertEquals(23 to 59, computeDefaultEndTime(23, 59, 45))
        assertEquals(LocalTime.of(23, 59), computeDefaultEndTime(LocalTime.of(23, 30), 45))
        assertEquals(LocalTime.of(23, 59), computeDefaultEndTime(LocalTime.of(23, 59), 45))
        assertEquals(23 * 60 + 59, computeDefaultEndMinutes(23 * 60 + 30, 45))
        assertEquals(23 * 60 + 59, computeDefaultEndMinutes(23 * 60 + 59, 45))

        // Out-of-bounds duration still clamped before adding
        assertEquals(9 to 5, computeDefaultEndTime(9, 0, 1))
        assertEquals(17 to 0, computeDefaultEndTime(9, 0, 600))
    }

    @Test
    fun `formatDurationMinutes formats minutes and hours cleanly`() {
        assertEquals("", formatDurationMinutes(0))
        assertEquals("45 min", formatDurationMinutes(45))
        assertEquals("1 hr", formatDurationMinutes(60))
        assertEquals("1 hr 15 min", formatDurationMinutes(75))
        assertEquals("2 hr", formatDurationMinutes(120))
    }

    @Test
    fun `DataStore persistence clamps and stores defaultClassDurationMinutes`() = runTest {
        val dsFile = File(tempFolder.newFolder("ds_duration"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val repo = SettingsRepository(dataStore)

        assertEquals(45, repo.settings.first().defaultClassDurationMinutes)

        repo.setDefaultClassDurationMinutes(60)
        assertEquals(60, repo.getCurrentSettings().defaultClassDurationMinutes)

        repo.setDefaultClassDurationMinutes(1)
        assertEquals(5, repo.getCurrentSettings().defaultClassDurationMinutes)

        repo.setDefaultClassDurationMinutes(900)
        assertEquals(480, repo.getCurrentSettings().defaultClassDurationMinutes)
    }

    @Test
    fun `backup JSON round-trip preserves custom duration and clamps legacy or out-of-range values`() {
        val customBackup = BackupData(
            settings = AppSettings(defaultClassDurationMinutes = 90),
        )
        val encoded = BackupSerializer.exportBackupJson(customBackup)
        val decoded = BackupSerializer.parseBackupJson(encoded)
        assertEquals(90, decoded.settings.defaultClassDurationMinutes)

        val legacyV030Json = """
            {
              "version": "1.1.0",
              "settings": {
                "themeMode": "dark",
                "activeColor": "irisPastel",
                "minimumAttendance": 75.0,
                "targetAttendance": 85.0,
                "lateAttendanceWeight": 0.5
              }
            }
        """.trimIndent()
        val legacyDecoded = BackupSerializer.parseBackupJson(legacyV030Json)
        assertEquals(45, legacyDecoded.settings.defaultClassDurationMinutes)

        val outOfBoundsJson = """
            {
              "version": "1.1.0",
              "settings": {
                "defaultClassDurationMinutes": 999
              }
            }
        """.trimIndent()
        val clampedHigh = BackupSerializer.parseBackupJson(outOfBoundsJson)
        assertEquals(480, clampedHigh.settings.defaultClassDurationMinutes)

        val tooLowJson = """
            {
              "version": "1.1.0",
              "settings": {
                "defaultClassDurationMinutes": 2
              }
            }
        """.trimIndent()
        val clampedLow = BackupSerializer.parseBackupJson(tooLowJson)
        assertEquals(5, clampedLow.settings.defaultClassDurationMinutes)
    }

    @Test
    fun `formatTeacherInitials handles multi-word names honorifics dots hyphens and edge cases`() {
        // Multi-word full names & middle names
        assertEquals("JD", formatTeacherInitials("John Doe"))
        assertEquals("AKM", formatTeacherInitials("Arun Kumar Mondal"))
        assertEquals("AD", formatTeacherInitials("  ananya   das  "))

        // Honorifics
        assertEquals("AS", formatTeacherInitials("Dr. Arindam Sen"))
        assertEquals("SKB", formatTeacherInitials("Prof. S. K. Banerjee"))
        assertEquals("MN", formatTeacherInitials("Mrs. Meera Nair"))
        assertEquals("RK", formatTeacherInitials("Mr. Rajesh Khanna"))
        assertEquals("PD", formatTeacherInitials("Ms Priya Dey"))
        assertEquals("AS", formatTeacherInitials("Miss Anjali Sharma"))
        assertEquals("BC", formatTeacherInitials("Sir Bikram Chatterjee"))
        assertEquals("RG", formatTeacherInitials("Shri Ramesh Gupta"))
        assertEquals("KD", formatTeacherInitials("Smt. Kavita Das"))
        assertEquals("AS", formatTeacherInitials("Prof. Dr. Arindam Sen"))

        // Single-word honorific-only edge cases
        assertEquals("D", formatTeacherInitials("Dr."))
        assertEquals("DR", formatTeacherInitials("Dr"))

        // Dotted initials and hyphenated names
        assertEquals("AKV", formatTeacherInitials("A.K. Verma"))
        assertEquals("JLP", formatTeacherInitials("Jean-Luc Picard"))
        assertEquals("JL", formatTeacherInitials("Jean-Luc"))
        assertEquals("AK", formatTeacherInitials("A.K."))

        // Single-word surname vs short codes
        assertEquals("S", formatTeacherInitials("Sharma"))
        assertEquals("AB", formatTeacherInitials("AB"))
        assertEquals("RKS", formatTeacherInitials("rks"))
        assertEquals("S", formatTeacherInitials("S"))

        // Blank / whitespace
        assertEquals("", formatTeacherInitials(""))
        assertEquals("", formatTeacherInitials("   \t\n  "))
    }
}
