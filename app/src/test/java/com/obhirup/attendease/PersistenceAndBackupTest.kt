package com.obhirup.attendease

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.obhirup.attendease.data.AppIconManager
import com.obhirup.attendease.data.AttendanceRepository
import com.obhirup.attendease.data.BackupData
import com.obhirup.attendease.data.BackupSerializer
import com.obhirup.attendease.data.SettingsRepository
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
import com.obhirup.attendease.data.model.TimetableScheduleMode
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
        assertEquals("Traffic", parsed.attendanceRecords[0].note)
        assertEquals(AttendanceStatus.ABSENT, parsed.attendanceRecords[1].status)
        assertEquals("Algorithms", parsed.attendanceRecords[1].subject)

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
    fun `legacy backups with absenceReason values deserialize cleanly without error`() {
        val legacyJson = """
            {
              "version": "1.1.0",
              "exportedAt": "2026-11-28 08:15:00",
              "attendanceRecords": [
                {
                  "id": "rec_med",
                  "timetableId": "tt_1",
                  "classSessionId": "cs_1",
                  "date": "2026-11-20",
                  "subject": "Networks",
                  "status": "absent",
                  "points": 1.0,
                  "lateWeight": 0.5,
                  "absenceReason": "medical",
                  "note": "Clinic"
                },
                {
                  "id": "rec_duty",
                  "timetableId": "tt_1",
                  "classSessionId": "cs_2",
                  "date": "2026-11-21",
                  "subject": "Compilers",
                  "status": "absent",
                  "absenceReason": "officialDuty"
                },
                {
                  "id": "rec_personal",
                  "timetableId": "tt_1",
                  "classSessionId": "cs_3",
                  "date": "2026-11-22",
                  "subject": "OS",
                  "status": "absent",
                  "absenceReason": "personal"
                },
                {
                  "id": "rec_other",
                  "timetableId": "tt_1",
                  "classSessionId": "cs_4",
                  "date": "2026-11-23",
                  "subject": "AI",
                  "status": "absent",
                  "absenceReason": "other"
                }
              ]
            }
        """.trimIndent()

        val parsed = BackupSerializer.parseBackupJson(legacyJson)
        assertEquals(4, parsed.attendanceRecords.size)
        assertTrue(parsed.attendanceRecords.all { it.status == AttendanceStatus.ABSENT })
        assertEquals("Clinic", parsed.attendanceRecords[0].note)
    }

    @Test
    fun `cancelled status serializes with cancelled wireName and round-trips cleanly`() {
        val backup = BackupData(
            version = "1.1.0",
            exportedAt = "2026-12-01 12:00:00",
            attendanceRecords = listOf(
                AttendanceRecord(
                    id = "rec_cancel_1",
                    timetableId = "tt_1",
                    classSessionId = "cs_1",
                    date = "2026-12-01",
                    subject = "Algorithms",
                    status = AttendanceStatus.CANCELLED,
                    points = 2.0,
                    lateWeight = 0.5,
                    note = "Snow day",
                    updatedAt = "2026-12-01T08:00:00",
                ),
            ),
        )

        val encoded = BackupSerializer.exportBackupJson(backup)
        assertTrue(encoded.contains("\"status\": \"cancelled\""))
        val decoded = BackupSerializer.parseBackupJson(encoded)
        assertEquals(backup, decoded)
        assertEquals(AttendanceStatus.CANCELLED, decoded.attendanceRecords.single().status)

        val uppercasePayload = """
            {
              "attendanceRecords": [
                {
                  "id": "rec_upper",
                  "date": "2026-12-01",
                  "subject": "OS",
                  "status": "CANCELLED"
                }
              ]
            }
        """.trimIndent()
        val parsedUpper = BackupSerializer.parseBackupJson(uppercasePayload)
        assertEquals(AttendanceStatus.CANCELLED, parsedUpper.attendanceRecords.single().status)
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

    @Test
    fun `Phase 4 settings serialize, persist via DataStore, and default safely for legacy JSON`() = runTest {
        // Default values
        val defaults = AppSettings()
        assertFalse(defaults.grantAttendanceOnCancelledDays)
        assertTrue(defaults.cancelledDayOverrides.isEmpty())
        assertFalse(defaults.autoHideNavBar)

        // Backup JSON round-trip
        val configured = AppSettings(
            grantAttendanceOnCancelledDays = true,
            cancelledDayOverrides = mapOf("2026-11-09" to false, "2026-11-10" to true),
            autoHideNavBar = true,
        )
        val backup = BackupData(
            version = "1.2.0",
            exportedAt = "2026-12-01 15:00:00",
            settings = configured,
        )
        val encoded = BackupSerializer.exportBackupJson(backup)
        val decoded = BackupSerializer.parseBackupJson(encoded)
        assertEquals(configured, decoded.settings)
        assertTrue(decoded.settings.grantAttendanceOnCancelledDays)
        assertEquals(mapOf("2026-11-09" to false, "2026-11-10" to true), decoded.settings.cancelledDayOverrides)
        assertTrue(decoded.settings.autoHideNavBar)

        // Legacy backup omitting Phase 4 fields defaults to false / emptyMap()
        val legacyJson = """
            {
              "version": "1.0.0",
              "exportedAt": "2026-10-01 09:00:00",
              "settings": {
                "themeOption": "dark",
                "usePointsSystem": true
              }
            }
        """.trimIndent()
        val legacyDecoded = BackupSerializer.parseBackupJson(legacyJson)
        assertFalse(legacyDecoded.settings.grantAttendanceOnCancelledDays)
        assertTrue(legacyDecoded.settings.cancelledDayOverrides.isEmpty())
        assertFalse(legacyDecoded.settings.autoHideNavBar)

        // DataStore persistence
        val dsFile = File(tempFolder.newFolder("ds_phase4"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val repo = SettingsRepository(dataStore)
        repo.setGrantAttendanceOnCancelledDays(true)
        repo.setCancelledDayOverride("2026-11-09", false)
        repo.setCancelledDayOverride("2026-11-10", true)
        repo.setAutoHideNavBar(true)

        val persisted = repo.getCurrentSettings()
        assertTrue(persisted.grantAttendanceOnCancelledDays)
        assertEquals(mapOf("2026-11-09" to false, "2026-11-10" to true), persisted.cancelledDayOverrides)
        assertTrue(persisted.autoHideNavBar)

        // Clearing single override leaves remaining override intact
        repo.setCancelledDayOverride("2026-11-09", null)
        val afterClear = repo.getCurrentSettings()
        assertEquals(mapOf("2026-11-10" to true), afterClear.cancelledDayOverrides)
    }

    @Test
    fun `AttendanceRecord grantAttendanceOverride serializes cleanly and defaults to null on legacy backups`() {
        val records = listOf(
            AttendanceRecord(
                id = "rec_ov_true",
                timetableId = "tt_1",
                classSessionId = "cs_1",
                date = "2026-12-01",
                subject = "Math",
                status = AttendanceStatus.CANCELLED,
                grantAttendanceOverride = true,
            ),
            AttendanceRecord(
                id = "rec_ov_false",
                timetableId = "tt_1",
                classSessionId = "cs_2",
                date = "2026-12-01",
                subject = "OS",
                status = AttendanceStatus.CANCELLED,
                grantAttendanceOverride = false,
            ),
            AttendanceRecord(
                id = "rec_ov_null",
                timetableId = "tt_1",
                classSessionId = "cs_3",
                date = "2026-12-01",
                subject = "Lab",
                status = AttendanceStatus.CANCELLED,
                grantAttendanceOverride = null,
            ),
        )
        val backup = BackupData(
            version = "1.2.0",
            exportedAt = "2026-12-01 16:00:00",
            attendanceRecords = records,
        )
        val encoded = BackupSerializer.exportBackupJson(backup)
        val decoded = BackupSerializer.parseBackupJson(encoded)
        assertEquals(records, decoded.attendanceRecords)
        assertEquals(true, decoded.attendanceRecords[0].grantAttendanceOverride)
        assertEquals(false, decoded.attendanceRecords[1].grantAttendanceOverride)
        assertNull(decoded.attendanceRecords[2].grantAttendanceOverride)

        val legacyRecordJson = """
            {
              "version": "1.0.0",
              "exportedAt": "2026-10-01 09:00:00",
              "attendanceRecords": [
                {
                  "id": "rec_legacy",
                  "date": "2026-10-01",
                  "subject": "Physics",
                  "status": "cancelled"
                }
              ]
            }
        """.trimIndent()
        val legacyParsed = BackupSerializer.parseBackupJson(legacyRecordJson)
        assertEquals(AttendanceStatus.CANCELLED, legacyParsed.attendanceRecords.single().status)
        assertNull(legacyParsed.attendanceRecords.single().grantAttendanceOverride)
    }

    @Test
    fun `v0_3_7-beta backup deserializes cleanly and v0_3_8 bounds and selection fields round-trip`() = runTest {
        val v037Json = """
            {
              "version": "1.1.0",
              "exportedAt": "2026-12-05 18:00:00",
              "timetables": [
                {
                  "id": "tt_v037",
                  "name": "Sem 7",
                  "isArchived": false,
                  "createdAt": "2026-08-10T09:00:00",
                  "sessions": [
                    {
                      "id": "cs_1",
                      "subject": "Distributed Systems",
                      "dayOfWeek": 1,
                      "startHour": 10,
                      "startMinute": 0,
                      "endHour": 11,
                      "endMinute": 0
                    }
                  ]
                }
              ],
              "attendanceRecords": [
                {
                  "id": "rec_1",
                  "timetableId": "tt_v037",
                  "classSessionId": "cs_1",
                  "date": "2026-08-10",
                  "subject": "Distributed Systems",
                  "status": "present"
                }
              ],
              "settings": {
                "themeMode": "dark",
                "activeColor": "emerald",
                "minimumAttendance": 75.0,
                "targetAttendance": 85.0,
                "activeTimetableId": "tt_v037"
              }
            }
        """.trimIndent()

        val legacyParsed = BackupSerializer.parseBackupJson(v037Json)
        val legacyTt = legacyParsed.timetables.single()
        assertEquals(TimetableScheduleMode.ONGOING, legacyTt.scheduleMode)
        assertNull(legacyTt.scheduleStartDate)
        assertNull(legacyTt.scheduleEndDate)
        assertNull(legacyTt.scheduleYearMonth)
        assertNull(legacyTt.targetClassCount)
        assertNull(legacyTt.minAttendancePercentage)
        assertNull(legacyTt.targetAttendancePercentage)
        assertEquals(emptySet<String>(), legacyParsed.settings.selectedTimetableIds)
        assertFalse(legacyParsed.settings.viewAllTimetables)
        assertEquals("tt_v037", legacyParsed.settings.activeTimetableId)
        assertEquals(1, legacyParsed.attendanceRecords.size)

        val boundedTimetables = listOf(
            Timetable(
                id = "tt_ongoing",
                name = "Regular Sem",
                scheduleMode = TimetableScheduleMode.ONGOING,
                targetAttendancePercentage = null,
            ),
            Timetable(
                id = "tt_month",
                name = "Feb Workshop",
                scheduleMode = TimetableScheduleMode.SPECIFIC_MONTH,
                scheduleYearMonth = "2024-02",
                minAttendancePercentage = 80.0,
                targetAttendancePercentage = 90.0,
            ),
            Timetable(
                id = "tt_range",
                name = "Spring Lab",
                scheduleMode = TimetableScheduleMode.DATE_RANGE,
                scheduleStartDate = "2026-01-05",
                scheduleEndDate = "2026-04-30",
                minAttendancePercentage = 70.0,
                targetAttendancePercentage = 80.0,
            ),
            Timetable(
                id = "tt_fixed",
                name = "Bootcamp",
                scheduleMode = TimetableScheduleMode.FIXED_CLASS_COUNT,
                scheduleStartDate = "2026-03-02",
                targetClassCount = 24,
                minAttendancePercentage = 85.0,
                targetAttendancePercentage = 95.0,
            ),
        )
        val multiSettings = AppSettings(
            activeTimetableId = "tt_month",
            selectedTimetableIds = setOf("tt_month", "tt_fixed"),
            viewAllTimetables = true,
        )
        val jsonOut = BackupSerializer.generateBackupJson(
            timetables = boundedTimetables,
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            settings = multiSettings,
            exportedAt = "2026-12-07 13:00:00",
        )
        val roundTripped = BackupSerializer.parseBackupJson(jsonOut)
        assertEquals(boundedTimetables, roundTripped.timetables)
        assertEquals(setOf("tt_month", "tt_fixed"), roundTripped.settings.selectedTimetableIds)
        assertTrue(roundTripped.settings.viewAllTimetables)
        assertEquals("tt_month", roundTripped.settings.activeTimetableId)

        // DataStore persistence for selectedTimetableIds & viewAllTimetables
        val dsFile = File(tempFolder.newFolder("ds_v038"), "settings.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dsFile },
        )
        val settingsRepo = SettingsRepository(dataStore)
        settingsRepo.setTimetableSelection(
            selectedIds = setOf("tt_month", "tt_fixed"),
            viewAll = true,
            activeTimetableId = "tt_month",
        )
        val persisted = repoSettingsGetCheck(settingsRepo)
        assertEquals(setOf("tt_month", "tt_fixed"), persisted.selectedTimetableIds)
        assertTrue(persisted.viewAllTimetables)
        assertEquals("tt_month", persisted.activeTimetableId)
    }

    private suspend fun repoSettingsGetCheck(repo: SettingsRepository) = repo.getCurrentSettings()

    @Test
    fun `v038 phase 5 Subject excludeFromGrantAttendance and Timetable colorKey preserve v037 backup compatibility`() {
        val legacyJson = """
            {
              "version": "v0.3.7-beta",
              "exportedAt": "2026-12-01 10:00:00",
              "timetables": [
                {
                  "id": "tt_legacy",
                  "name": "Sem 5",
                  "isArchived": false,
                  "createdAt": "2026-08-01T08:00:00",
                  "sessions": []
                }
              ],
              "subjects": [
                {
                  "id": "sub_legacy",
                  "name": "Physics Lab",
                  "iconKey": "physics"
                }
              ]
            }
        """.trimIndent()
        val parsedLegacy = BackupSerializer.parseBackupJson(legacyJson)
        assertEquals(1, parsedLegacy.timetables.size)
        assertNull(parsedLegacy.timetables.single().colorKey)
        assertEquals(1, parsedLegacy.subjects.size)
        assertFalse(parsedLegacy.subjects.single().excludeFromGrantAttendance)

        val configuredTimetable = Timetable(
            id = "tt_colored",
            name = "Robotics Minor",
            colorKey = "teal",
        )
        val configuredSubject = Subject(
            id = "sub_excluded",
            name = "Audit Seminar",
            iconKey = "general",
            excludeFromGrantAttendance = true,
        )
        val jsonOut = BackupSerializer.generateBackupJson(
            timetables = listOf(configuredTimetable),
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            subjects = listOf(configuredSubject),
            settings = AppSettings(),
            exportedAt = "2026-12-08 14:30:00",
        )
        val roundTripped = BackupSerializer.parseBackupJson(jsonOut)
        assertEquals("teal", roundTripped.timetables.single().colorKey)
        assertTrue(roundTripped.subjects.single().excludeFromGrantAttendance)
    }
}
