import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/app_settings.dart';
import 'package:attend_pulse/models/attendance_record.dart';
import 'package:attend_pulse/models/class_session.dart';
import 'package:attend_pulse/providers/attendance_provider.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/services/storage_service.dart';

void main() {
  late StorageService storageService;
  late AttendanceProvider attendanceProvider;
  late SettingsProvider settingsProvider;

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    storageService = StorageService(prefs);
    attendanceProvider = AttendanceProvider(storageService);
    settingsProvider = SettingsProvider(storageService);
  });

  group('Points Opt-Out (usePointsSystem)', () {
    test('AppSettings.usePointsSystem defaults to true and serializes cleanly', () {
      final legacy = AppSettings.fromJson({'themeMode': 'light'});
      expect(legacy.usePointsSystem, isTrue);

      const optedOut = AppSettings(usePointsSystem: false);
      final roundTrip = AppSettings.fromJson(optedOut.toJson());
      expect(roundTrip.usePointsSystem, isFalse);
    });

    test('calculateStatistics counts multi-point classes equally as 1 when usePointsSystem is false', () async {
      const heavyLab = ClassSession(
        id: 'cs_lab',
        subject: 'Physics Lab',
        dayOfWeek: DateTime.monday,
        startHour: 10,
        startMinute: 0,
        endHour: 12,
        endMinute: 0,
        defaultPoints: 4.0,
      );
      const lecture = ClassSession(
        id: 'cs_lec',
        subject: 'Math',
        dayOfWeek: DateTime.tuesday,
        startHour: 9,
        startMinute: 0,
        endHour: 10,
        endMinute: 0,
        defaultPoints: 1.0,
      );

      // Present in 4-pt lab, Absent in 1-pt lecture, Late (0.5x) in 4-pt lab on another day
      await attendanceProvider.setAttendance(
        timetableId: 'tt_1',
        session: heavyLab,
        date: DateTime(2026, 11, 2),
        status: AttendanceStatus.present,
        points: 4.0,
      );
      await attendanceProvider.setAttendance(
        timetableId: 'tt_1',
        session: lecture,
        date: DateTime(2026, 11, 3),
        status: AttendanceStatus.absent,
        points: 1.0,
      );
      await attendanceProvider.setAttendance(
        timetableId: 'tt_1',
        session: heavyLab,
        date: DateTime(2026, 11, 9),
        status: AttendanceStatus.late,
        points: 4.0,
        lateWeight: 0.5,
      );

      // With points system enabled (default):
      // Earned = 4.0 + 0.0 + 2.0 = 6.0; Total = 4.0 + 1.0 + 4.0 = 9.0 -> 66.67%
      final withPoints = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: 'tt_1',
      );
      expect(withPoints.totalAttendedPoints, 6.0);
      expect(withPoints.totalConductedPoints, 9.0);
      expect(withPoints.overallPercentage, closeTo(66.67, 0.1));

      // With points system disabled: every class counts as 1 and legacy Late records
      // count as Present (1.0), so Earned = 1.0 + 0.0 + 1.0 = 2.0, Total = 3.0 -> 66.67%.
      await settingsProvider.setUsePointsSystem(false);
      final withoutPoints = attendanceProvider.calculateStatistics(
        settings: settingsProvider.settings,
        filterTimetableId: 'tt_1',
      );
      expect(withoutPoints.totalConductedClasses, 3);
      expect(withoutPoints.totalPresent, 2);
      expect(withoutPoints.totalLate, 0);
      expect(withoutPoints.totalAbsent, 1);
      expect(withoutPoints.totalAttendedPoints, 2.0);
      expect(withoutPoints.totalConductedPoints, 3.0);
      expect(withoutPoints.overallPercentage, closeTo(66.67, 0.1));

      final labStats = withoutPoints.subjectBreakdown.firstWhere((s) => s.subject == 'Physics Lab');
      expect(labStats.presentCount, 2);
      expect(labStats.lateCount, 0);
      expect(labStats.attendedPoints, 2.0);
      expect(labStats.conductedPoints, 2.0);
      expect(labStats.percentage, 100.0);
    });
  });
}
