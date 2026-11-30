package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AppIconManager
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.BackupData
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
import com.obhirup.attendease.data.model.AbsenceReason
import com.obhirup.attendease.data.model.AccentColor
import com.obhirup.attendease.data.model.AppSettings
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.ThemeOption
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.CopyMergeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class PersistenceAndBackupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parses Flutter v0_2_0-beta JSON backup payload with legacy keys and missing defaults`() {
        val flutterBackupJson = """
            {
              "version": "1.1.0",
              "exportedAt": "2026-11-15 10:30:00",
              "timetables": [
                {
                  "id": "tt_sem5",
                  "name": "Semester 5",
                  "isArchived": false,
                  "createdAt": "2026-08-01T09:00:00.000",
                  "sessions": [
                    {
                      "id": "cs_1",
                      "subject": "Algorithms",
                      "subjectId": "sub_1",
                      "teacherId": "tch_1",
                      "teacherName": "Dr. Roy",
                      "room": "C-204",
                      "dayOfWeek": 1,
                      "startHour": 9,
                      "startMinute": 30,
                      "endHour": 10,
                      "endMinute": 30,
                      "defaultPoints": 2.0,
                      "colorValue": 4287063224
                    }
                  ]
                }
              ],
              "attendanceRecords": [
                {
                  "id": "rec_1",
                  "timetableId": "tt_sem5",
                  "classSessionId": "cs_1",
                  "date": "2026-11-02",
                  "subject": "Algorithms",
                  "status": "late",
                  "points": 2.0,
                  "lateWeight": 0.75,
                  "absenceReason": null,
                  "note": "Traffic",
                  "updatedAt": "2026-11-02T09:35:00.000"
                },
                {
                  "id": "rec_2",
                  "timetableId": "tt_sem5",
                  "classSessionId": "cs_1",
                  "date": "2026-11-09",
                  "subject": "Algorithms",
                  "status": "absent",
                  "absenceReason": "officialDuty"
                }
              ],
              "holidays": [
                {
                  "id": "h_1",
                  "date": "2026-11-14",
                  "title": "Fest",
                  "isPublic": false,
                  "isCustom": true,
                  "grantAttendance": true
                },
                {
                  "id": "h_legacy",
                  "date": "2026-11-20",
                  "title": "Legacy Break"
                }
              ],
              "settings": {
                "themeMode": "dark",
                "activeColor": "terracotta",
                "appIconColor": "emerald",
                "weeklyHolidays": [6, 7],
                "minimumAttendance": 80.0,
                "targetAttendance": 90.0,
                "lateAttendanceWeight": 0.75,
                "grantAttendanceOnHolidays": true,
                "holidayAttendanceOverrides": {
                  "2026-11-14": false
                },
                "hideNavBarLabels": true,
                "usePointsSystem": false,
                "showAttendanceHeatmap": false,
                "amoledMode": true,
                "focusMode": true,
                "activeTimetableId": "tt_sem5"
              },
              "subjects": [
                {
                  "id": "sub_1",
                  "name": "Algorithms",
                  "iconKey": "coding",
                  "colorValue": 4287063224
                }
              ],
              "teachers": [
                {
                  "id": "tch_1",
                  "name": "Dr. Roy",
                  "defaultIcon": "unknown_legacy",
                  "subjectIds": ["sub_1"]
                }
              ]
            }
        """.trimIndent()

        val parsed = BackupSerializer.parseBackupJson(flutterBackupJson)
        assertEquals("1.1.0", parsed.version)
        assertEquals(1, parsed.timetables.size)
        assertEquals(0xFF8764B8L, parsed.timetables.first().sessions.first().colorValue)

        assertEquals(2, parsed.attendanceRecords.size)
        assertEquals(AttendanceStatus.LATE, parsed.attendanceRecords[0].status)
        assertEquals(0.75, parsed.attendanceRecords[0].lateWeight, 1e-6)
        assertNull(parsed.attendanceRecords[0].absenceReason)
        assertEquals(AttendanceStatus.ABSENT, parsed.attendanceRecords[1].status)
        assertEquals(AbsenceReason.OFFICIAL_DUTY, parsed.attendanceRecords[1].absenceReason)

        assertEquals(true, parsed.holidays[0].grantAttendance)
        assertNull(parsed.holidays[1].grantAttendance)

        val s = parsed.settings
        assertEquals(ThemeOption.AMOLED, s.themeOption)
        assertTrue(s.amoledMode)
        assertEquals(AccentColor.IRIS_PASTEL, s.accentColor) // "terracotta" fallback
        assertEquals(AccentColor.EMERALD, s.appIconColor)
        assertEquals(setOf(6, 7), s.weeklyHolidays)
        assertEquals(80.0, s.minAttendancePercent, 1e-6)
        assertEquals(90.0, s.goalAttendancePercent, 1e-6)
        assertEquals(0.75, s.lateWeight, 1e-6)
        assertTrue(s.grantAttendanceOnHolidays)
        assertEquals(mapOf("2026-11-14" to false), s.holidayAttendanceOverrides)
        assertTrue(s.hideNavBarLabels)
        assertFalse(s.usePointsSystem)
        assertFalse(s.showAttendanceHeatmap)
        assertTrue(s.monochromeMode)
        assertTrue(s.disableAnimations)
        assertFalse(s.disableTranslucency)
        assertEquals("tt_sem5", s.activeTimetableId)
        assertEquals(45, s.defaultClassDurationMinutes)

        assertEquals(Teacher.ICON_MALE, parsed.teachers.first().defaultIcon)
        assertEquals(listOf("sub_1"), parsed.teachers.first().subjectIds)
    }

    @Test
    fun `backup export and import round-trip preserves all fields and defaults missing sections`() {
        val minimal = BackupSerializer.parseBackupJson("{}")
        assertTrue(minimal.timetables.isEmpty())
        assertTrue(minimal.attendanceRecords.isEmpty())
        assertTrue(minimal.holidays.isEmpty())
        assertEquals(AppSettings(), minimal.settings)

        val original = BackupData(
            version = "1.1.0",
            exportedAt = "2026-11-29 19:00:00",
            timetables = listOf(
                Timetable(
                    id = "tt_1",
                    name = "Spring",
                    isArchived = true,
                    createdAt = "2026-01-10T08:00:00",
                    sessions = listOf(
                        ClassSession(
                            id = "cs_1",
                            subject = "OS",
                            dayOfWeek = 3,
                            startHour = 14,
                            startMinute = 0,
                            endHour = 15,
                            endMinute = 0,
                            defaultPoints = 3.0,
                            colorValue = 0xFF38BDF8L,
                        ),
                    ),
                ),
            ),
            attendanceRecords = listOf(
                AttendanceRecord(
                    id = "rec_1",
                    timetableId = "tt_1",
                    classSessionId = "cs_1",
                    date = "2026-02-04",
                    subject = "OS",
                    status = AttendanceStatus.ABSENT,
                    points = 3.0,
                    lateWeight = 0.25,
                    absenceReason = AbsenceReason.MEDICAL,
                    note = "Fever",
                    updatedAt = "2026-02-04T15:10:00",
                ),
            ),
            holidays = listOf(
                Holiday(
                    id = "h_1",
                    date = "2026-03-01",
                    title = "Break",
                    isPublic = false,
                    isCustom = true,
                    grantAttendance = false,
                ),
            ),
            settings = AppSettings(
                themeOption = ThemeOption.AMOLED,
                accentColor = AccentColor.PINK,
                appIconColor = AccentColor.AMBER,
                weeklyHolidays = emptySet(),
                minAttendancePercent = 70.0,
                goalAttendancePercent = 92.0,
                lateWeight = 0.25,
                showBunkPredictor = false,
                enableClassReminder = false,
                classReminderLeadMinutes = 15,
                enableMissedClassReminder = false,
                missedReminderMinutesAfter = 30,
                pauseRemindersOnHolidays = false,
                grantAttendanceOnHolidays = true,
                holidayAttendanceOverrides = mapOf("2026-03-01" to true),
                hideNavBarLabels = true,
                usePointsSystem = false,
                showAttendanceHeatmap = false,
                disableAnimations = true,
                disableTranslucency = true,
                monochromeMode = true,
                activeTimetableId = "tt_1",
                defaultClassDurationMinutes = 75,
            ),
            subjects = listOf(
                Subject(id = "sub_1", name = "OS", iconKey = "coding", imagePath = "/tmp/os.png", colorValue = 0xFF38BDF8L),
            ),
            teachers = listOf(
                Teacher(id = "tch_1", name = "Prof. Ada", defaultIcon = "female", imagePath = "/tmp/ada.png", subjectIds = listOf("sub_1")),
            ),
        )

        val encoded = BackupSerializer.exportBackupJson(original)
        val decoded = BackupSerializer.parseBackupJson(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `SettingsRepository persists preferences via DataStore including empty weeklyHolidays`() = runTest {
        val dsFile = File(tempFolder.newFolder("ds"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val repo = SettingsRepository(dataStore)

        // Default values
        assertEquals(AppSettings(), repo.settings.first())

        repo.setThemeOption(ThemeOption.AMOLED)
        repo.setAccentColor(AccentColor.PASTEL_RED)
        repo.setAppIconColor(AccentColor.BLUE)
        repo.toggleWeeklyHoliday(7) // unmark Sunday -> emptySet
        repo.setMonochromeMode(true)
        repo.setDisableAnimations(true)
        repo.setUsePointsSystem(false)
        repo.setHolidayAttendanceOverride("2026-11-09", true)
        repo.setActiveTimetableId("tt_5")
        repo.markNotificationPermissionRequested()

        val updated = repo.getCurrentSettings()
        assertEquals(ThemeOption.AMOLED, updated.themeOption)
        assertEquals(AccentColor.PASTEL_RED, updated.accentColor)
        assertEquals(AccentColor.BLUE, updated.appIconColor)
        assertEquals(emptySet<Int>(), updated.weeklyHolidays)
        assertTrue(updated.monochromeMode)
        assertTrue(updated.disableAnimations)
        assertFalse(updated.disableTranslucency)
        assertFalse(updated.usePointsSystem)
        assertEquals(mapOf("2026-11-09" to true), updated.holidayAttendanceOverrides)
        assertEquals("tt_5", updated.activeTimetableId)
        assertTrue(repo.hasRequestedNotificationPermission.first())

        // Clearing override and activeTimetableId
        repo.setHolidayAttendanceOverride("2026-11-09", null)
        repo.setActiveTimetableId(null)
        val afterClear = repo.getCurrentSettings()
        assertTrue(afterClear.holidayAttendanceOverrides.isEmpty())
        assertNull(afterClear.activeTimetableId)
    }

    @Test
    fun `AttendanceRepository performs atomic JSON persistence and exposes StateFlow`() = runTest {
        val dir = tempFolder.newFolder("att_store")
        val repo = AttendanceRepository(storageDir = dir)
        val initial = repo.load()
        assertTrue(initial.holidays.isNotEmpty()) // default public holidays seeded on first run

        val sub = repo.addSubject(name = "Algorithms", iconKey = "coding")
        val tch = repo.addTeacher(name = "Dr. Smith", defaultIcon = "male", subjectIds = listOf(sub.id, "orphan_sub"))
        val tt = repo.createTimetable("Sem 5")
        val session = ClassSession(
            id = "cs_algo",
            subject = sub.name,
            subjectId = sub.id,
            teacherId = tch.id,
            teacherName = tch.name,
            dayOfWeek = 1,
            startHour = 9,
            startMinute = 0,
            endHour = 10,
            endMinute = 0,
            defaultPoints = 2.0,
        )
        repo.addClassSession(tt.id, session)
        val copied = repo.copySessionsToDays(
            targetTimetableId = tt.id,
            sourceSessions = listOf(session),
            targetDays = listOf(3),
            mode = CopyMergeMode.ADD,
        )
        assertEquals(1, copied)

        repo.setAttendance(
            timetableId = tt.id,
            session = session,
            date = LocalDate.of(2026, 11, 2),
            status = AttendanceStatus.PRESENT,
        )
        repo.setCustomHoliday(LocalDate.of(2026, 11, 9), title = "Fest", grantAttendance = true, updateGrantAttendance = true)

        assertEquals(1, repo.state.value.records.size)
        assertEquals(2, repo.state.value.timetables.first().sessions.size)

        // Reload fresh repository instance from the same atomic storage directory
        val reloaded = AttendanceRepository(storageDir = dir)
        val reloadedState = reloaded.load()
        assertEquals(repo.state.value, reloadedState)

        // ReplaceAll strips orphaned teacher subjectIds
        reloaded.replaceAll(
            timetables = emptyList(),
            records = emptyList(),
            holidays = emptyList(),
            subjects = listOf(sub),
            teachers = listOf(tch),
        )
        val afterRestore = reloaded.state.value
        assertEquals(listOf(sub.id), afterRestore.teachers.first().subjectIds)
        assertTrue(afterRestore.holidays.isEmpty())
    }

    @Test
    fun `AppIconManager maps all six accent icon keys to Android manifest aliases`() {
        val expected = mapOf(
            "irisPastel" to "MainActivityIris",
            "blue" to "MainActivityBlue",
            "pastelRed" to "MainActivityRed",
            "pink" to "MainActivityPink",
            "emerald" to "MainActivityEmerald",
            "amber" to "MainActivityAmber",
        )
        assertEquals(expected.keys, AppIconManager.supportedIconKeys())
        expected.forEach { (key, alias) ->
            assertEquals(alias, AppIconManager.aliasForKey(key))
        }
        assertEquals(expected.keys, AccentColor.entries.map { it.wireName }.toSet())
    }
}
