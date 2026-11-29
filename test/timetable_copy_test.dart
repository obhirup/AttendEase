import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/class_session.dart';
import 'package:attend_pulse/providers/timetable_provider.dart';
import 'package:attend_pulse/services/storage_service.dart';

void main() {
  late StorageService storageService;
  late TimetableProvider provider;

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    storageService = StorageService(prefs);
    provider = TimetableProvider(storageService);
    await provider.createTimetable('Spring Semester');
  });

  group('TimetableProvider.copySessionsToDays', () {
    test('copies sessions to multiple days with unique IDs and preserved fields', () async {
      const monday1 = ClassSession(
        id: 'cs_orig_1',
        subject: 'Algorithms',
        subjectId: 'sub_algo',
        teacherId: 'tch_smith',
        teacherName: 'Dr. Smith',
        room: 'Hall 101',
        dayOfWeek: 1,
        startHour: 9,
        startMinute: 0,
        endHour: 10,
        endMinute: 30,
        defaultPoints: 2.0,
        colorValue: 0xFF8764B8,
      );
      const monday2 = ClassSession(
        id: 'cs_orig_2',
        subject: 'Physics',
        subjectId: 'sub_phys',
        teacherId: 'tch_rao',
        teacherName: 'Prof. Rao',
        room: 'Lab B',
        dayOfWeek: 1,
        startHour: 11,
        startMinute: 0,
        endHour: 12,
        endMinute: 0,
        defaultPoints: 1.0,
        colorValue: 0xFF38BDF8,
      );

      await provider.addClassSession(monday1);
      await provider.addClassSession(monday2);

      final inserted = await provider.copySessionsToDays(
        sourceSessions: const [monday1, monday2],
        targetDays: const [2, 4],
      );

      expect(inserted, 4);

      final tuesday = provider.getSessionsForDay(2);
      final thursday = provider.getSessionsForDay(4);
      expect(tuesday.length, 2);
      expect(thursday.length, 2);

      // All 6 sessions in active timetable must have unique IDs.
      final allIds = provider.activeTimetable!.sessions.map((s) => s.id).toSet();
      expect(allIds.length, 6);

      // Verify all fields preserved on copied sessions.
      final copiedAlgo = tuesday.firstWhere((s) => s.subject == 'Algorithms');
      expect(copiedAlgo.id, isNot(monday1.id));
      expect(copiedAlgo.dayOfWeek, 2);
      expect(copiedAlgo.subjectId, 'sub_algo');
      expect(copiedAlgo.teacherId, 'tch_smith');
      expect(copiedAlgo.teacherName, 'Dr. Smith');
      expect(copiedAlgo.room, 'Hall 101');
      expect(copiedAlgo.startHour, 9);
      expect(copiedAlgo.startMinute, 0);
      expect(copiedAlgo.endHour, 10);
      expect(copiedAlgo.endMinute, 30);
      expect(copiedAlgo.defaultPoints, 2.0);
      expect(copiedAlgo.colorValue, 0xFF8764B8);

      // Verify persistence via StorageService reload.
      final reloaded = TimetableProvider(
        storageService,
        initialActiveId: provider.activeTimetableId,
      );
      expect(reloaded.getSessionsForDay(2).length, 2);
      expect(reloaded.getSessionsForDay(4).length, 2);
    });

    test('addToExisting appends to existing target day sessions', () async {
      const mondayClass = ClassSession(
        id: 'cs_mon_1',
        subject: 'Math',
        dayOfWeek: 1,
        startHour: 8,
        startMinute: 0,
        endHour: 9,
        endMinute: 0,
      );
      const existingTuesdayClass = ClassSession(
        id: 'cs_tue_existing',
        subject: 'Chemistry',
        dayOfWeek: 2,
        startHour: 14,
        startMinute: 0,
        endHour: 15,
        endMinute: 0,
      );

      await provider.addClassSession(mondayClass);
      await provider.addClassSession(existingTuesdayClass);

      await provider.copySessionsToDays(
        sourceSessions: const [mondayClass],
        targetDays: const [2],
        mode: CopyTargetMode.addToExisting,
      );

      final tuesday = provider.getSessionsForDay(2);
      expect(tuesday.length, 2);
      expect(tuesday.map((s) => s.subject), containsAll(['Math', 'Chemistry']));
      expect(tuesday.any((s) => s.id == 'cs_tue_existing'), isTrue);
    });

    test('replaceExisting clears target day before inserting without affecting other days', () async {
      const mondayClass = ClassSession(
        id: 'cs_mon_1',
        subject: 'Math',
        subjectId: 'sub_math',
        dayOfWeek: 1,
        startHour: 8,
        startMinute: 0,
        endHour: 9,
        endMinute: 0,
      );
      const existingTuesdayClass = ClassSession(
        id: 'cs_tue_old',
        subject: 'Old Tuesday Subject',
        dayOfWeek: 2,
        startHour: 14,
        startMinute: 0,
        endHour: 15,
        endMinute: 0,
      );
      const existingWednesdayClass = ClassSession(
        id: 'cs_wed_keep',
        subject: 'Keep Wednesday',
        dayOfWeek: 3,
        startHour: 10,
        startMinute: 0,
        endHour: 11,
        endMinute: 0,
      );

      await provider.addClassSession(mondayClass);
      await provider.addClassSession(existingTuesdayClass);
      await provider.addClassSession(existingWednesdayClass);

      await provider.copySessionsToDays(
        sourceSessions: const [mondayClass],
        targetDays: const [2],
        mode: CopyTargetMode.replaceExisting,
      );

      final tuesday = provider.getSessionsForDay(2);
      expect(tuesday.length, 1);
      expect(tuesday.first.subject, 'Math');
      expect(tuesday.first.subjectId, 'sub_math');
      expect(tuesday.first.id, isNot('cs_tue_old'));
      expect(tuesday.first.id, isNot('cs_mon_1'));

      // Source Monday and untouched Wednesday remain intact.
      expect(provider.getSessionsForDay(1).length, 1);
      expect(provider.getSessionsForDay(3).length, 1);
      expect(provider.getSessionsForDay(3).first.id, 'cs_wed_keep');
    });
  });
}
