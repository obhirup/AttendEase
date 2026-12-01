package com.obhirup.attendease.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.obhirup.attendease.data.model.AttendanceRecord
import com.obhirup.attendease.data.model.AttendanceStatus
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Holiday
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.data.model.Timetable
import com.obhirup.attendease.domain.CopyMergeMode
import com.obhirup.attendease.domain.CopyRoutineResult
import com.obhirup.attendease.domain.DEFAULT_CLASS_DURATION_MINUTES
import com.obhirup.attendease.domain.HolidayPolicy
import com.obhirup.attendease.domain.NextClassResult
import com.obhirup.attendease.domain.RoutineCopier
import com.obhirup.attendease.domain.buildNextClassSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong

@Immutable
@Serializable
data class AttendanceStoreState(
    val timetables: List<Timetable> = emptyList(),
    val records: List<AttendanceRecord> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val teachers: List<Teacher> = emptyList(),
)

/**
 * Atomic JSON repository for timetables, attendance records, holidays, subjects, and teachers
 * stored on internal app storage, exposing immutable [StateFlow] state.
 */
class AttendanceRepository(
    private val storageDir: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        storageDir = File(context.applicationContext.filesDir, "attendease_data"),
        ioDispatcher = ioDispatcher,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val idCounter = AtomicLong(0L)
    private var loaded = false

    private val _state = MutableStateFlow(AttendanceStoreState())
    val state: StateFlow<AttendanceStoreState> = _state.asStateFlow()

    private val dataFile: File
        get() = File(storageDir, STORE_FILE_NAME)

    private val tempFile: File
        get() = File(storageDir, "$STORE_FILE_NAME.tmp")

    suspend fun load(): AttendanceStoreState = mutex.withLock {
        ensureLoadedLocked()
        _state.value
    }

    // --- Timetable CRUD ---

    suspend fun createTimetable(name: String): Timetable = mutate { current ->
        val resolvedName = name.trim().ifEmpty { "College Timetable" }
        val newTimetable = Timetable(
            id = nextId("tt"),
            name = resolvedName,
            isArchived = false,
            createdAt = nowIso(),
            sessions = emptyList(),
        )
        val next = current.copy(timetables = current.timetables + newTimetable)
        next to newTimetable
    }

    suspend fun renameTimetable(timetableId: String, newName: String) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map {
                    if (it.id == timetableId) it.copy(name = newName) else it
                },
            )
        }
    }

    suspend fun archiveTimetable(timetableId: String) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map {
                    if (it.id == timetableId) it.copy(isArchived = true) else it
                },
            )
        }
    }

    suspend fun unarchiveTimetable(timetableId: String) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map {
                    if (it.id == timetableId) it.copy(isArchived = false) else it
                },
            )
        }
    }

    suspend fun deleteTimetable(timetableId: String) {
        mutateUnit { current ->
            current.copy(timetables = current.timetables.filterNot { it.id == timetableId })
        }
    }

    suspend fun addClassSession(timetableId: String, session: ClassSession) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map { tt ->
                    if (tt.id == timetableId) tt.copy(sessions = tt.sessions + session) else tt
                },
            )
        }
    }

    suspend fun updateClassSession(timetableId: String, updatedSession: ClassSession) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map { tt ->
                    if (tt.id == timetableId) {
                        tt.copy(
                            sessions = tt.sessions.map { s ->
                                if (s.id == updatedSession.id) updatedSession else s
                            },
                        )
                    } else {
                        tt
                    }
                },
            )
        }
    }

    suspend fun deleteClassSession(timetableId: String, sessionId: String) {
        mutateUnit { current ->
            current.copy(
                timetables = current.timetables.map { tt ->
                    if (tt.id == timetableId) {
                        tt.copy(sessions = tt.sessions.filterNot { it.id == sessionId })
                    } else {
                        tt
                    }
                },
            )
        }
    }

    suspend fun deleteClassSessions(
        timetableId: String,
        sessionIds: Set<String>,
    ): Int {
        if (sessionIds.isEmpty()) return 0
        return mutate { current ->
            var removedCount = 0
            val updatedTimetables = current.timetables.map { tt ->
                if (tt.id == timetableId) {
                    val remaining = tt.sessions.filterNot { it.id in sessionIds }
                    removedCount = tt.sessions.size - remaining.size
                    if (removedCount > 0) tt.copy(sessions = remaining) else tt
                } else {
                    tt
                }
            }
            if (removedCount > 0) {
                current.copy(timetables = updatedTimetables) to removedCount
            } else {
                current to 0
            }
        }
    }

    suspend fun addNextClassSession(
        timetableId: String,
        sourceSession: ClassSession,
        defaultClassDurationMinutes: Int = DEFAULT_CLASS_DURATION_MINUTES,
    ): NextClassResult? = mutate { current ->
        var outcome: NextClassResult? = null
        val updatedTimetables = current.timetables.map { tt ->
            if (tt.id == timetableId) {
                val daySessions = tt.sessionsForDay(sourceSession.dayOfWeek)
                val allIds = tt.sessions.mapTo(mutableSetOf()) { it.id }
                val res = buildNextClassSession(
                    sourceSession = sourceSession,
                    existingDaySessions = daySessions,
                    defaultClassDurationMinutes = defaultClassDurationMinutes,
                    existingSessionIds = allIds,
                )
                outcome = res
                if (res is NextClassResult.Success) {
                    val sorted = (tt.sessions + res.session).sortedWith(
                        compareBy<ClassSession> { it.dayOfWeek }
                            .thenBy { it.startHour }
                            .thenBy { it.startMinute }
                            .thenBy { it.endHour }
                            .thenBy { it.endMinute },
                    )
                    tt.copy(sessions = sorted)
                } else {
                    tt
                }
            } else {
                tt
            }
        }
        current.copy(timetables = updatedTimetables) to outcome
    }

    suspend fun copySessionsToDays(
        targetTimetableId: String,
        sourceSessions: List<ClassSession>,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
        sourceDayOfWeek: Int? = null,
        sameDayCustomTime: Pair<Int, Int>? = null,
    ): Int = copySessionsWithReport(
        targetTimetableId = targetTimetableId,
        sourceSessions = sourceSessions,
        targetDays = targetDays,
        mode = mode,
        sourceDayOfWeek = sourceDayOfWeek,
        sameDayCustomTime = sameDayCustomTime,
    ).insertedCount

    suspend fun copySessionsWithReport(
        targetTimetableId: String,
        sourceSessions: List<ClassSession>,
        targetDays: Collection<Int>,
        mode: CopyMergeMode = CopyMergeMode.ADD,
        sourceDayOfWeek: Int? = null,
        sameDayCustomTime: Pair<Int, Int>? = null,
    ): CopyRoutineResult = mutate { current ->
        var copyResult = CopyRoutineResult(
            updatedTimetable = Timetable(id = targetTimetableId),
            insertedCount = 0,
        )
        val updatedTimetables = current.timetables.map { tt ->
            if (tt.id == targetTimetableId) {
                val result = RoutineCopier.copySessionsToDays(
                    targetTimetable = tt,
                    sourceSessions = sourceSessions,
                    targetDays = targetDays,
                    mode = mode,
                    sourceDayOfWeek = sourceDayOfWeek,
                    sameDayCustomTime = sameDayCustomTime,
                )
                val sorted = result.updatedTimetable.sessions.sortedWith(
                    compareBy<ClassSession> { it.dayOfWeek }
                        .thenBy { it.startHour }
                        .thenBy { it.startMinute }
                        .thenBy { it.endHour }
                        .thenBy { it.endMinute },
                )
                val sortedTt = result.updatedTimetable.copy(sessions = sorted)
                copyResult = result.copy(updatedTimetable = sortedTt)
                sortedTt
            } else {
                tt
            }
        }
        current.copy(timetables = updatedTimetables) to copyResult
    }

    // --- Attendance CRUD ---

    suspend fun setAttendance(
        timetableId: String,
        session: ClassSession,
        date: LocalDate,
        status: AttendanceStatus,
        points: Double? = null,
        lateWeight: Double? = null,
        note: String? = null,
        grantAttendanceOverride: Boolean? = null,
    ) {
        val dateStr = HolidayPolicy.formatDate(date)
        val resolvedPoints = points ?: session.defaultPoints
        val resolvedLateWeight = lateWeight ?: 0.5
        val resolvedGrantOverride = if (status == AttendanceStatus.CANCELLED) {
            grantAttendanceOverride
        } else {
            null
        }

        mutateUnit { current ->
            val idx = current.records.indexOfFirst {
                it.classSessionId == session.id && it.date == dateStr
            }
            val updatedRecords = current.records.toMutableList()
            if (idx != -1) {
                val existing = updatedRecords[idx]
                updatedRecords[idx] = existing.copy(
                    status = status,
                    points = resolvedPoints,
                    lateWeight = resolvedLateWeight,
                    note = note ?: existing.note,
                    updatedAt = nowIso(),
                    grantAttendanceOverride = resolvedGrantOverride,
                )
            } else {
                updatedRecords.add(
                    AttendanceRecord(
                        id = nextId("rec"),
                        timetableId = timetableId,
                        classSessionId = session.id,
                        date = dateStr,
                        subject = session.subject,
                        status = status,
                        points = resolvedPoints,
                        lateWeight = resolvedLateWeight,
                        note = note ?: "",
                        updatedAt = nowIso(),
                        grantAttendanceOverride = resolvedGrantOverride,
                    ),
                )
            }
            current.copy(records = updatedRecords)
        }
    }

    suspend fun updateRecord(updated: AttendanceRecord) {
        val sanitized = if (updated.status == AttendanceStatus.CANCELLED) {
            updated
        } else {
            updated.copy(grantAttendanceOverride = null)
        }
        mutateUnit { current ->
            val idx = current.records.indexOfFirst { it.id == sanitized.id }
            if (idx == -1) return@mutateUnit current
            val next = current.records.toMutableList()
            next[idx] = sanitized.copy(updatedAt = nowIso())
            current.copy(records = next)
        }
    }

    suspend fun deleteRecord(recordId: String) {
        mutateUnit { current ->
            current.copy(records = current.records.filterNot { it.id == recordId })
        }
    }

    /**
     * Sets a per-class attendance grant override on an existing `CANCELLED` record for
     * ([classSessionId], [date]) without altering other classes on that day.
     */
    suspend fun setCancelledClassGrantOverride(
        date: LocalDate,
        classSessionId: String,
        granted: Boolean,
    ) {
        val dateStr = HolidayPolicy.formatDate(date)
        mutateUnit { current ->
            var changed = false
            val timestamp = nowIso()
            val updatedRecords = current.records.map { record ->
                if (record.date == dateStr &&
                    record.classSessionId == classSessionId &&
                    record.status == AttendanceStatus.CANCELLED
                ) {
                    changed = true
                    record.copy(
                        grantAttendanceOverride = granted,
                        updatedAt = timestamp,
                    )
                } else {
                    record
                }
            }
            if (changed) current.copy(records = updatedRecords) else current
        }
    }

    /**
     * Clears any per-class cancelled grant overrides on [date] so a whole-day toggle controls
     * every cancelled class on that day uniformly.
     */
    suspend fun clearCancelledClassOverridesForDate(date: LocalDate) {
        val dateStr = HolidayPolicy.formatDate(date)
        mutateUnit { current ->
            var changed = false
            val timestamp = nowIso()
            val updatedRecords = current.records.map { record ->
                if (record.date == dateStr &&
                    record.status == AttendanceStatus.CANCELLED &&
                    record.grantAttendanceOverride != null
                ) {
                    changed = true
                    record.copy(
                        grantAttendanceOverride = null,
                        updatedAt = timestamp,
                    )
                } else {
                    record
                }
            }
            if (changed) current.copy(records = updatedRecords) else current
        }
    }

    /**
     * Atomically marks every scheduled session on [date] as [AttendanceStatus.CANCELLED]
     * in a single repository write.
     */
    suspend fun markDayCancelled(
        timetableId: String,
        sessions: List<ClassSession>,
        date: LocalDate,
        defaultLateWeight: Double = 0.5,
    ) {
        if (sessions.isEmpty()) return
        val dateStr = HolidayPolicy.formatDate(date)
        mutateUnit { current ->
            val updatedRecords = current.records.toMutableList()
            val timestamp = nowIso()
            for (session in sessions) {
                val idx = updatedRecords.indexOfFirst {
                    it.classSessionId == session.id && it.date == dateStr
                }
                if (idx != -1) {
                    val existing = updatedRecords[idx]
                    updatedRecords[idx] = existing.copy(
                        status = AttendanceStatus.CANCELLED,
                        grantAttendanceOverride = null,
                        updatedAt = timestamp,
                    )
                } else {
                    updatedRecords.add(
                        AttendanceRecord(
                            id = nextId("rec"),
                            timetableId = timetableId,
                            classSessionId = session.id,
                            date = dateStr,
                            subject = session.subject,
                            status = AttendanceStatus.CANCELLED,
                            points = session.defaultPoints,
                            lateWeight = defaultLateWeight,
                            note = "",
                            updatedAt = timestamp,
                            grantAttendanceOverride = null,
                        ),
                    )
                }
            }
            current.copy(records = updatedRecords)
        }
    }

    /**
     * Atomically clears [AttendanceStatus.CANCELLED] records for [sessions] on [date],
     * preserving non-empty user notes by resetting status to [AttendanceStatus.NOT_MARKED].
     */
    suspend fun unmarkDayCancelled(
        sessions: List<ClassSession>,
        date: LocalDate,
    ) {
        if (sessions.isEmpty()) return
        val dateStr = HolidayPolicy.formatDate(date)
        val targetSessionIds = sessions.mapTo(hashSetOf()) { it.id }
        mutateUnit { current ->
            val timestamp = nowIso()
            val updatedRecords = current.records.mapNotNull { record ->
                if (record.date == dateStr &&
                    record.classSessionId in targetSessionIds &&
                    record.status == AttendanceStatus.CANCELLED
                ) {
                    if (record.note.isBlank()) {
                        null
                    } else {
                        record.copy(
                            status = AttendanceStatus.NOT_MARKED,
                            grantAttendanceOverride = null,
                            updatedAt = timestamp,
                        )
                    }
                } else {
                    record
                }
            }
            current.copy(records = updatedRecords)
        }
    }

    suspend fun removeHolidayByDate(date: LocalDate) {
        val dateStr = HolidayPolicy.formatDate(date)
        mutateUnit { current ->
            current.copy(holidays = current.holidays.filterNot { it.date == dateStr })
        }
    }

    // --- Holidays CRUD ---

    suspend fun setCustomHoliday(
        date: LocalDate,
        title: String,
        grantAttendance: Boolean? = null,
        updateGrantAttendance: Boolean = false,
    ) {
        val dateStr = HolidayPolicy.formatDate(date)
        val resolvedTitle = title.trim().ifEmpty { "Holiday" }
        mutateUnit { current ->
            val idx = current.holidays.indexOfFirst { it.date == dateStr }
            val nextHolidays = current.holidays.toMutableList()
            if (idx != -1) {
                val existing = nextHolidays[idx]
                nextHolidays[idx] = existing.copy(
                    title = resolvedTitle,
                    grantAttendance = if (updateGrantAttendance) grantAttendance else existing.grantAttendance,
                )
            } else {
                nextHolidays.add(
                    Holiday(
                        id = nextId("h"),
                        date = dateStr,
                        title = resolvedTitle,
                        isPublic = false,
                        isCustom = true,
                        grantAttendance = grantAttendance,
                    ),
                )
            }
            current.copy(holidays = nextHolidays)
        }
    }

    suspend fun setHolidayGrantFlag(date: LocalDate, grantAttendance: Boolean?) {
        val dateStr = HolidayPolicy.formatDate(date)
        mutateUnit { current ->
            val idx = current.holidays.indexOfFirst { it.date == dateStr }
            if (idx == -1) return@mutateUnit current
            val next = current.holidays.toMutableList()
            next[idx] = next[idx].copy(grantAttendance = grantAttendance)
            current.copy(holidays = next)
        }
    }

    suspend fun toggleHoliday(date: LocalDate, title: String = "Holiday") {
        val dateStr = HolidayPolicy.formatDate(date)
        val resolvedTitle = title.trim().ifEmpty { "Holiday" }
        mutateUnit { current ->
            val idx = current.holidays.indexOfFirst { it.date == dateStr }
            val next = current.holidays.toMutableList()
            if (idx != -1) {
                next.removeAt(idx)
            } else {
                next.add(
                    Holiday(
                        id = nextId("h"),
                        date = dateStr,
                        title = resolvedTitle,
                        isPublic = false,
                        isCustom = true,
                    ),
                )
            }
            current.copy(holidays = next)
        }
    }

    suspend fun addPublicHoliday(dateStr: String, title: String) {
        mutateUnit { current ->
            current.copy(
                holidays = current.holidays + Holiday(
                    id = nextId("h"),
                    date = dateStr,
                    title = title,
                    isPublic = true,
                    isCustom = false,
                ),
            )
        }
    }

    suspend fun removeHoliday(holidayId: String) {
        mutateUnit { current ->
            current.copy(holidays = current.holidays.filterNot { it.id == holidayId })
        }
    }

    // --- Catalog CRUD (Subjects & Teachers) ---

    suspend fun addSubject(
        name: String,
        iconKey: String = "general",
        imagePath: String? = null,
        colorValue: Long? = null,
    ): Subject = mutate { current ->
        val subject = Subject(
            id = nextId("sub"),
            name = name.trim(),
            iconKey = iconKey,
            imagePath = imagePath,
            colorValue = colorValue,
        )
        current.copy(subjects = current.subjects + subject) to subject
    }

    suspend fun updateSubject(updated: Subject): String? = mutate { current ->
        val previousImage = current.subjects.firstOrNull { it.id == updated.id }?.imagePath
        val staleImage = if (previousImage != null && previousImage != updated.imagePath) {
            previousImage
        } else {
            null
        }
        current.copy(
            subjects = current.subjects.map { if (it.id == updated.id) updated else it },
        ) to staleImage
    }

    suspend fun deleteSubject(subjectId: String): String? = mutate { current ->
        val previousImage = current.subjects.firstOrNull { it.id == subjectId }?.imagePath
        current.copy(
            subjects = current.subjects.filterNot { it.id == subjectId },
            teachers = current.teachers.map { teacher ->
                if (subjectId in teacher.subjectIds) {
                    teacher.copy(subjectIds = teacher.subjectIds.filterNot { it == subjectId })
                } else {
                    teacher
                }
            },
        ) to previousImage
    }

    suspend fun addTeacher(
        name: String,
        defaultIcon: String = Teacher.ICON_MALE,
        imagePath: String? = null,
        subjectIds: List<String> = emptyList(),
    ): Teacher = mutate { current ->
        val teacher = Teacher(
            id = nextId("tch"),
            name = name.trim(),
            defaultIcon = Teacher.normalizeIconKey(defaultIcon),
            imagePath = imagePath,
            subjectIds = subjectIds.toList(),
        )
        current.copy(teachers = current.teachers + teacher) to teacher
    }

    suspend fun updateTeacher(updated: Teacher): String? {
        val normalized = updated.normalized()
        return mutate { current ->
            val previousImage = current.teachers.firstOrNull { it.id == normalized.id }?.imagePath
            val staleImage = if (previousImage != null && previousImage != normalized.imagePath) {
                previousImage
            } else {
                null
            }
            current.copy(
                teachers = current.teachers.map { if (it.id == normalized.id) normalized else it },
            ) to staleImage
        }
    }

    suspend fun deleteTeacher(teacherId: String): String? = mutate { current ->
        val previousImage = current.teachers.firstOrNull { it.id == teacherId }?.imagePath
        current.copy(
            teachers = current.teachers.filterNot { it.id == teacherId },
        ) to previousImage
    }

    suspend fun linkSubjectToTeacher(teacherId: String, subjectId: String) {
        mutateUnit { current ->
            current.copy(
                teachers = current.teachers.map { teacher ->
                    if (teacher.id == teacherId && subjectId !in teacher.subjectIds) {
                        teacher.copy(subjectIds = teacher.subjectIds + subjectId)
                    } else {
                        teacher
                    }
                },
            )
        }
    }

    suspend fun seedSubjectsFromTimetablesIfNeeded() {
        mutateUnit { current ->
            if (current.subjects.isNotEmpty()) return@mutateUnit current
            val seen = mutableSetOf<String>()
            val seeded = mutableListOf<Subject>()
            for (tt in current.timetables) {
                for (session in tt.sessions) {
                    val trimmed = session.subject.trim()
                    if (trimmed.isEmpty()) continue
                    if (seen.add(trimmed.lowercase())) {
                        seeded.add(
                            Subject(
                                id = nextId("sub_seed"),
                                name = trimmed,
                                iconKey = Subject.guessIconKey(trimmed),
                                colorValue = session.colorValue,
                            ),
                        )
                    }
                }
            }
            if (seeded.isEmpty()) current else current.copy(subjects = seeded)
        }
    }

    // --- Backup Restore ---

    suspend fun replaceAll(
        timetables: List<Timetable>,
        records: List<AttendanceRecord>,
        holidays: List<Holiday>,
        subjects: List<Subject>,
        teachers: List<Teacher>,
    ) {
        val validSubjectIds = subjects.mapTo(mutableSetOf()) { it.id }
        val sanitizedTeachers = teachers.map { t ->
            t.normalized().copy(
                subjectIds = t.subjectIds.filter { it in validSubjectIds },
            )
        }
        mutateUnit {
            AttendanceStoreState(
                timetables = timetables.toList(),
                records = records.toList(),
                holidays = holidays.toList(),
                subjects = subjects.toList(),
                teachers = sanitizedTeachers,
            )
        }
    }

    // --- Internals ---

    private suspend fun <T> mutate(block: (AttendanceStoreState) -> Pair<AttendanceStoreState, T>): T =
        mutex.withLock {
            ensureLoadedLocked()
            val (nextState, result) = block(_state.value)
            if (nextState != _state.value) {
                persistAtomicLocked(nextState)
                _state.value = nextState
            }
            result
        }

    private suspend fun mutateUnit(block: (AttendanceStoreState) -> AttendanceStoreState) {
        mutex.withLock {
            ensureLoadedLocked()
            val nextState = block(_state.value)
            if (nextState != _state.value) {
                persistAtomicLocked(nextState)
                _state.value = nextState
            }
        }
    }

    private suspend fun ensureLoadedLocked() {
        if (loaded) return
        val initial = withContext(ioDispatcher) {
            readFromDiskOrDefault()
        }
        _state.value = initial
        loaded = true
    }

    private fun readFromDiskOrDefault(): AttendanceStoreState {
        val file = dataFile
        if (!file.exists()) {
            return AttendanceStoreState(
                holidays = HolidayPolicy.defaultPublicHolidays(),
            )
        }
        return runCatching {
            val text = file.readText(Charsets.UTF_8)
            if (text.isBlank()) {
                AttendanceStoreState(holidays = HolidayPolicy.defaultPublicHolidays())
            } else {
                val decoded = json.decodeFromString(AttendanceStoreState.serializer(), text)
                decoded.copy(
                    timetables = decoded.timetables.filterNot { it.id == LEGACY_DEFAULT_TIMETABLE_ID },
                    teachers = decoded.teachers.map { it.normalized() },
                )
            }
        }.getOrElse {
            AttendanceStoreState(holidays = HolidayPolicy.defaultPublicHolidays())
        }
    }

    private suspend fun persistAtomicLocked(state: AttendanceStoreState) {
        withContext(ioDispatcher) {
            if (!storageDir.exists()) {
                storageDir.mkdirs()
            }
            val payload = json.encodeToString(AttendanceStoreState.serializer(), state)
            val tmp = tempFile
            FileOutputStream(tmp).use { fos ->
                fos.write(payload.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(
                    tmp.toPath(),
                    dataFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    tmp.toPath(),
                    dataFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
        }
    }

    private fun nextId(prefix: String): String =
        "${prefix}_${System.nanoTime() / 1_000L}_${idCounter.getAndIncrement()}"

    private fun nowIso(): String =
        LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    companion object {
        private const val STORE_FILE_NAME = "attendease_store.json"
        private const val LEGACY_DEFAULT_TIMETABLE_ID = "tt_semester_default"
    }
}
