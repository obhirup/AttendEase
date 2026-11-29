import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/app_settings.dart';
import 'package:attend_pulse/models/attendance_record.dart';
import 'package:attend_pulse/models/class_session.dart';
import 'package:attend_pulse/models/holiday.dart';
import 'package:attend_pulse/models/timetable.dart';
import 'package:attend_pulse/providers/attendance_provider.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/services/storage_service.dart';

void main() {
  late StorageService storageService;
  late AttendanceProvider attendanceProvider;
  late SettingsProvider settingsProvider;

  // 2026-11-02 is Monday, 2026-11-08 is Sunday (weekly holiday), 2026-11-09 is Monday
  final timetable = Timetable(
    id: 'tt_1',
    name: 'Fall Term',
    createdAt: DateTime(2026, 11, 1),
    sessions: const [
      ClassSession(
        id: 'cs_mon_math',
        subject: 'Math',
        dayOfWeek: DateTime.monday,
        startHour: 9,
        startMinute: 0,
        endHour: 10,
        endMinute: 0,
        defaultPoints: 2.0,
      ),
      ClassSession(
        id: 'cs_sun_lab',
        subject: 'Lab',
        dayOfWeek: DateTime.sunday,
        startHour: 10,
        startMinute: 0,
        endHour: 11,
        endMinute: 0,
        defaultPoints: 1.0,
      ),
    ],
  );

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    storageService = StorageService(prefs);
    attendanceProvider = AttendanceProvider(storageService);
    settingsProvider = SettingsProvider(storageService);
  });

  group('Holiday Attendance Calculation & Overrides', () {
    test('default behavior excludes custom and weekly holidays from missed/absent and %', () async {
      // Mark Monday 2026-11-02 as Present (2.0 pts).
      await attendanceProvider.setAttendance(
        timetableId: timetable.id,
        session: timetable.sessions.first,
        date: DateTime(2026, 11, 2),
        status: AttendanceStatus.present,
      );

      // Mark Monday 2026-11-09 as a custom holiday.
      await attendanceProvider.setCustomHoliday(
        DateTime(2026, 11, 9),
        title: 'College Fest',
      );

      // Even if an absent record exists on that custom holiday or on Sunday 2026-11-08 (weekly holiday),
      // default settings (grantAttendanceOnHolidays == false) must exclude them so they never penalize the user.
      await attendanceProvider.setAttendance(
        timetableId: timetable.id,
        session: timetable.sessions.first,
        date: DateTime(2026, 11, 9),
        status: AttendanceStatus.absent,
      );
      await attendanceProvider.setAttendance(
        timetableId: timetable.id,
        session: timetable.sessions.last,
        date: DateTime(2026, 11, 8),
        status: AttendanceStatus.absent,
      );

      final stats = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: timetable.id,
        timetables: [timetable],
        referenceDate: DateTime(2026, 11, 10),
      );

      expect(stats.totalPresent, 1);
      expect(stats.totalAbsent, 0);
      expect(stats.totalConductedClasses, 1);
      expect(stats.totalAttendedPoints, 2.0);
      expect(stats.totalConductedPoints, 2.0);
      expect(stats.overallPercentage, 100.0);
    });

    test('global grantAttendanceOnHolidays = true grants credit up to referenceDate and ignores future holidays', () async {
      // Regular class attended on Monday 2026-11-02 (2.0 pts).
      await attendanceProvider.setAttendance(
        timetableId: timetable.id,
        session: timetable.sessions.first,
        date: DateTime(2026, 11, 2),
        status: AttendanceStatus.present,
      );

      // Custom holiday in the past/today window: Monday 2026-11-09 (Math, 2.0 pts)
      await attendanceProvider.setCustomHoliday(
        DateTime(2026, 11, 9),
        title: 'Founders Day',
      );
      // Future custom holiday: Monday 2026-11-16 (should NOT be counted when referenceDate is 2026-11-10)
      await attendanceProvider.setCustomHoliday(
        DateTime(2026, 11, 16),
        title: 'Future Break',
      );

      await settingsProvider.setGrantAttendanceOnHolidays(true);

      final stats = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: timetable.id,
        timetables: [timetable],
        referenceDate: DateTime(2026, 11, 10),
      );

      // Counted dates between 2026-11-01 and 2026-11-10:
      // - 2026-11-01 (Sun, weekly holiday): Lab (1.0 pt, granted)
      // - 2026-11-02 (Mon, regular): Math (2.0 pts, explicit Present)
      // - 2026-11-08 (Sun, weekly holiday): Lab (1.0 pt, granted)
      // - 2026-11-09 (Mon, custom holiday): Math (2.0 pts, granted)
      // - 2026-11-16 (Mon, future holiday): NOT counted
      // Note: StorageService also seeds 2026-11-01 Diwali Break (Sun, same day).
      expect(stats.totalPresent, 4);
      expect(stats.totalAbsent, 0);
      expect(stats.totalAttendedPoints, 6.0);
      expect(stats.totalConductedPoints, 6.0);
      expect(stats.overallPercentage, 100.0);
    });

    test('manual per-holiday override true works for custom and weekly holidays when global is false', () async {
      await attendanceProvider.setCustomHoliday(
        DateTime(2026, 11, 9),
        title: 'Cultural Day',
      );

      // App-wide is false, override true for custom holiday 2026-11-09 (Math 2.0 pts)
      // and weekly holiday Sunday 2026-11-08 (Lab 1.0 pt).
      await settingsProvider.setHolidayAttendanceOverride('2026-11-09', true);
      await settingsProvider.setHolidayAttendanceOverride('2026-11-08', true);

      final stats = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: timetable.id,
        timetables: [timetable],
        referenceDate: DateTime(2026, 11, 10),
      );

      // 2026-11-01 (Sun, no override -> excluded), 2026-11-08 (Sun, override true -> 1.0 pt),
      // 2026-11-09 (Mon, override true -> 2.0 pts).
      expect(stats.totalPresent, 2);
      expect(stats.totalConductedClasses, 2);
      expect(stats.totalAttendedPoints, 3.0);
      expect(stats.totalConductedPoints, 3.0);
      expect(stats.overallPercentage, 100.0);
    });

    test('manual per-holiday override false excludes custom and weekly holidays when global is true', () async {
      await attendanceProvider.setCustomHoliday(
        DateTime(2026, 11, 9),
        title: 'Excluded Fest',
      );
      await settingsProvider.setGrantAttendanceOnHolidays(true);

      // Explicitly disable attendance grant for both 2026-11-08 (weekly Sun) and 2026-11-09 (custom Mon).
      await settingsProvider.setHolidayAttendanceOverride('2026-11-08', false);
      await settingsProvider.setHolidayAttendanceOverride('2026-11-09', false);

      final stats = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: timetable.id,
        timetables: [timetable],
        referenceDate: DateTime(2026, 11, 10),
      );

      // Only 2026-11-01 (Sun, global true, no false override) is granted -> 1 class (1.0 pt).
      expect(stats.totalPresent, 1);
      expect(stats.totalConductedClasses, 1);
      expect(stats.totalAttendedPoints, 1.0);
      expect(stats.totalConductedPoints, 1.0);
    });

    test('AppSettings and Holiday JSON deserialization remains backward compatible', () {
      final legacySettings = AppSettings.fromJson({
        'themeMode': 'dark',
        'weeklyHolidays': [7],
      });
      expect(legacySettings.grantAttendanceOnHolidays, isFalse);
      expect(legacySettings.holidayAttendanceOverrides, isEmpty);

      final legacyHoliday = Holiday.fromJson({
        'id': 'h_1',
        'date': '2026-11-09',
        'title': 'Holiday',
      });
      expect(legacyHoliday.grantAttendance, isNull);
    });
  });
}
