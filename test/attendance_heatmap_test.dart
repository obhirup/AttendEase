import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/app_settings.dart';
import 'package:attend_pulse/models/attendance_record.dart';
import 'package:attend_pulse/models/class_session.dart';
import 'package:attend_pulse/providers/attendance_provider.dart';
import 'package:attend_pulse/providers/catalog_provider.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/providers/timetable_provider.dart';
import 'package:attend_pulse/screens/attendance/daily_attendance_screen.dart';
import 'package:attend_pulse/screens/attendance/past_entries_screen.dart';
import 'package:attend_pulse/screens/dashboard/combined_dashboard_screen.dart';
import 'package:attend_pulse/screens/settings/submenus/appearance_settings_screen.dart';
import 'package:attend_pulse/services/storage_service.dart';
import 'package:attend_pulse/widgets/attendance_heatmap.dart';

void main() {
  late StorageService storageService;
  late SettingsProvider settingsProvider;
  late TimetableProvider timetableProvider;
  late AttendanceProvider attendanceProvider;
  late CatalogProvider catalogProvider;

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    storageService = StorageService(prefs);
    settingsProvider = SettingsProvider(storageService);
    timetableProvider = TimetableProvider(storageService);
    attendanceProvider = AttendanceProvider(storageService);
    catalogProvider = CatalogProvider(storageService);
  });

  Widget wrapProviders(Widget child) {
    return MultiProvider(
      providers: [
        ChangeNotifierProvider<SettingsProvider>.value(value: settingsProvider),
        ChangeNotifierProvider<TimetableProvider>.value(value: timetableProvider),
        ChangeNotifierProvider<AttendanceProvider>.value(value: attendanceProvider),
        ChangeNotifierProvider<CatalogProvider>.value(value: catalogProvider),
      ],
      child: MaterialApp(home: child),
    );
  }

  test('AppSettings.showAttendanceHeatmap defaults to true and persists across JSON', () async {
    final legacy = AppSettings.fromJson({'themeMode': 'dark'});
    expect(legacy.showAttendanceHeatmap, isTrue);
    expect(settingsProvider.showAttendanceHeatmap, isTrue);

    await settingsProvider.setShowAttendanceHeatmap(false);
    expect(settingsProvider.showAttendanceHeatmap, isFalse);

    final roundTrip = AppSettings.fromJson(settingsProvider.settings.toJson());
    expect(roundTrip.showAttendanceHeatmap, isFalse);
  });

  testWidgets('History button removed from DailyAttendance and moved to CombinedDashboard opening Attendance History', (tester) async {
    await tester.pumpWidget(wrapProviders(const DailyAttendanceScreen()));
    await tester.pumpAndSettle();

    expect(find.byIcon(Icons.history_rounded), findsNothing);

    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();

    final historyBtn = find.byTooltip('Attendance History');
    expect(historyBtn, findsOneWidget);
    expect(find.byIcon(Icons.history_rounded), findsOneWidget);

    await tester.tap(historyBtn);
    await tester.pumpAndSettle();

    expect(find.byType(PastEntriesScreen), findsOneWidget);
    expect(find.text('Attendance History'), findsOneWidget);
    expect(find.text('Past Attendance Entries'), findsNothing);
    expect(find.text('List'), findsOneWidget);
    expect(find.text('Heatmap'), findsOneWidget);
  });

  testWidgets('AttendanceHeatmap renders sample records, handles day cell taps, and respects showAttendanceHeatmap toggle', (tester) async {
    await timetableProvider.createTimetable('Sem 5');
    final now = DateTime.now();
    var cursor = DateTime(now.year, now.month, now.day);
    // Pick 3 recent non-holiday weekdays (default weeklyHolidays = {7}) so the test is date-independent.
    final List<DateTime> weekdays = [];
    while (weekdays.length < 3) {
      if (!settingsProvider.weeklyHolidays.contains(cursor.weekday)) {
        weekdays.add(cursor);
      }
      cursor = cursor.subtract(const Duration(days: 1));
    }
    final presentDay = weekdays[0];
    final absentDay = weekdays[1];
    final emptyDay = weekdays[2];

    final sessionA = ClassSession(
      id: 'cs_hm_1',
      subject: 'Algorithms',
      dayOfWeek: presentDay.weekday,
      startHour: 9,
      startMinute: 0,
      endHour: 10,
      endMinute: 0,
    );
    final sessionB = ClassSession(
      id: 'cs_hm_2',
      subject: 'Networks',
      dayOfWeek: absentDay.weekday,
      startHour: 11,
      startMinute: 0,
      endHour: 12,
      endMinute: 0,
    );
    await timetableProvider.addClassSession(sessionA);
    await timetableProvider.addClassSession(sessionB);

    await attendanceProvider.setAttendance(
      timetableId: timetableProvider.activeTimetableId!,
      session: sessionA,
      date: presentDay,
      status: AttendanceStatus.present,
    );
    await attendanceProvider.setAttendance(
      timetableId: timetableProvider.activeTimetableId!,
      session: sessionB,
      date: absentDay,
      status: AttendanceStatus.absent,
    );

    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();

    // Heatmap is visible by default on Dashboard
    expect(find.byType(AttendanceHeatmap), findsOneWidget);
    expect(find.text('Activity'), findsOneWidget);
    expect(find.text('Tap on any square to inspect'), findsOneWidget);

    // Scroll vertically to bring the heatmap cells into view and tap presentDay cell
    final presentKey = AttendanceProvider.formatDate(presentDay);
    final presentCell = find.byKey(ValueKey('heatmap_cell_$presentKey'));
    await tester.ensureVisible(presentCell);
    await tester.pumpAndSettle();
    await tester.tap(presentCell);
    await tester.pumpAndSettle();
    final countsFinder = find.text('P: 1  L: 0  A: 0');
    expect(countsFinder, findsOneWidget);
    expect(tester.widget<Text>(countsFinder).textAlign, TextAlign.right);

    // Turning off points system switches heatmap inspected day summary to P / A without L:
    await settingsProvider.setUsePointsSystem(false);
    await tester.pumpAndSettle();
    expect(find.text('P: 1  A: 0'), findsOneWidget);
    await settingsProvider.setUsePointsSystem(true);
    await tester.pumpAndSettle();

    // Tap absentDay cell and verify inline summary
    final absentKey = AttendanceProvider.formatDate(absentDay);
    final absentCell = find.byKey(ValueKey('heatmap_cell_$absentKey'));
    await tester.ensureVisible(absentCell);
    await tester.pumpAndSettle();
    await tester.tap(absentCell);
    await tester.pumpAndSettle();
    expect(find.text('P: 0  L: 0  A: 1'), findsOneWidget);

    // Tap an empty day cell and verify 'No classes logged'
    final emptyKey = AttendanceProvider.formatDate(emptyDay);
    final emptyCell = find.byKey(ValueKey('heatmap_cell_$emptyKey'));
    await tester.ensureVisible(emptyCell);
    await tester.pumpAndSettle();
    await tester.tap(emptyCell);
    await tester.pumpAndSettle();
    expect(find.text('No classes logged'), findsOneWidget);

    // Toggle showAttendanceHeatmap off and verify Dashboard hides it
    await settingsProvider.setShowAttendanceHeatmap(false);
    await tester.pumpAndSettle();
    expect(find.byType(AttendanceHeatmap), findsNothing);
  });

  testWidgets('PastEntriesScreen switches to Heatmap view cleanly and AppearanceSettingsScreen toggles heatmap', (tester) async {
    await timetableProvider.createTimetable('Sem 5');
    final today = DateTime.now();
    await attendanceProvider.setAttendance(
      timetableId: timetableProvider.activeTimetableId!,
      session: ClassSession(
        id: 'cs_past_1',
        subject: 'Compilers',
        dayOfWeek: today.weekday,
        startHour: 14,
        startMinute: 0,
        endHour: 15,
        endMinute: 0,
      ),
      date: today,
      status: AttendanceStatus.late,
    );

    await tester.pumpWidget(wrapProviders(const PastEntriesScreen()));
    await tester.pumpAndSettle();

    // Row 1 renders List, Heatmap, and 'All Subjects' dropdown above Row 2 status chips
    expect(find.text('All Subjects'), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'All'), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'Present'), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'Late'), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'Absent'), findsOneWidget);
    final heatmapBtnRect = tester.getRect(find.text('Heatmap'));
    final subjectsRect = tester.getRect(find.text('All Subjects'));
    final allChipRect = tester.getRect(find.widgetWithText(FilterChip, 'All'));
    expect((subjectsRect.center.dy - heatmapBtnRect.center.dy).abs(), lessThan(18.0));
    expect(allChipRect.top, greaterThan(heatmapBtnRect.bottom));

    await tester.tap(find.text('Heatmap'));
    await tester.pumpAndSettle();
    expect(find.byType(AttendanceHeatmap), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'Present'), findsNothing);

    // Check AppearanceSettingsScreen toggle updates SettingsProvider
    await tester.pumpWidget(wrapProviders(const AppearanceSettingsScreen()));
    await tester.pumpAndSettle();

    final toggleFinder = find.text('Attendance Heatmap');
    await tester.scrollUntilVisible(toggleFinder, 150);
    await tester.tap(toggleFinder);
    await tester.pumpAndSettle();
    expect(settingsProvider.showAttendanceHeatmap, isFalse);
  });
}
