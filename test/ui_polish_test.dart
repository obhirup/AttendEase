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
import 'package:attend_pulse/screens/home_navigation_screen.dart';
import 'package:attend_pulse/screens/settings/settings_screen.dart';
import 'package:attend_pulse/screens/settings/submenus/attendance_criteria_screen.dart';
import 'package:attend_pulse/screens/settings/submenus/notifications_settings_screen.dart';
import 'package:attend_pulse/screens/timetable/add_edit_class_dialog.dart';
import 'package:attend_pulse/screens/timetable/add_edit_timetable_dialog.dart';
import 'package:attend_pulse/screens/timetable/timetable_calendar_view.dart';
import 'package:attend_pulse/screens/timetable/timetable_screen.dart';
import 'package:attend_pulse/services/holiday_service.dart';
import 'package:attend_pulse/services/notification_service.dart';
import 'package:attend_pulse/services/storage_service.dart';
import 'package:attend_pulse/theme/claude_theme.dart';
import 'package:attend_pulse/widgets/attendance_progress_ring.dart';
import 'package:attend_pulse/widgets/catalog_icons.dart';
import 'package:attend_pulse/widgets/claude_card.dart';
import 'package:attend_pulse/widgets/gradient_app_bar.dart';
import 'package:attend_pulse/widgets/holiday_banner.dart';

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

  testWidgets('Dashboard merges status & goal compactly into top card without separate cards', (tester) async {
    await timetableProvider.createTimetable('Sem 1');
    const session = ClassSession(
      id: 'cs_1',
      subject: 'Algorithms',
      dayOfWeek: DateTime.monday,
      startHour: 9,
      startMinute: 0,
      endHour: 10,
      endMinute: 0,
      defaultPoints: 1.0,
    );
    await timetableProvider.addClassSession(session);
    await attendanceProvider.setAttendance(
      timetableId: timetableProvider.activeTimetableId!,
      session: session,
      date: DateTime(2026, 11, 2),
      status: AttendanceStatus.present,
    );

    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();

    expect(find.text('Overall Attendance'), findsOneWidget);
    expect(find.text('Goal 85%'), findsOneWidget);
    expect(find.byType(LinearProgressIndicator), findsOneWidget);
    expect(find.text('1.0 / 1 pts'), findsOneWidget);

    // Decluttered UI: no top-right status pill, no min-req line, no points earned subtitle, no bulky cards
    expect(find.textContaining('On Track'), findsNothing);
    expect(find.textContaining('points earned'), findsNothing);
    expect(find.textContaining('Next absence drops below par'), findsNothing);
    expect(find.text('Target Attendance Goal'), findsNothing);
    expect(find.text('Attendance On Track'), findsNothing);
    expect(find.text('Bunk / Skip Safe Zone'), findsNothing);

    // Switching off points system updates ring subtitle to class count
    await settingsProvider.setUsePointsSystem(false);
    await tester.pumpAndSettle();
    expect(find.text('1 / 1 classes'), findsOneWidget);
  });

  testWidgets('SettingsScreen uses 3 category pages navigating to sub-menus', (tester) async {
    await tester.pumpWidget(wrapProviders(const SettingsScreen()));
    await tester.pumpAndSettle();

    expect(find.text('Personalization'), findsOneWidget);
    expect(find.text('Attendance & Schedule'), findsOneWidget);
    expect(find.text('Data & Storage'), findsOneWidget);
    expect(find.text('Focus'), findsOneWidget);
    expect(find.text('Appearance & Theme'), findsNothing);
    expect(find.text('Subjects & Teachers'), findsNothing);

    await tester.tap(find.text('Personalization'));
    await tester.pumpAndSettle();
    expect(find.text('Appearance & Theme'), findsOneWidget);
    expect(find.text('App Icon & Navigation'), findsOneWidget);

    await tester.pageBack();
    await tester.pumpAndSettle();

    await tester.tap(find.text('Attendance & Schedule'));
    await tester.pumpAndSettle();
    expect(find.text('Attendance Criteria & Goals'), findsOneWidget);
    expect(find.text('Subjects & Teachers'), findsOneWidget);
    expect(find.text('Weekly Holidays'), findsOneWidget);
    expect(find.text('Notifications & Reminders'), findsOneWidget);
  });

  testWidgets('Floating nav bar supports hideNavBarLabels, full-slot indicator, and Timetable FAB clearance', (tester) async {
    tester.view.physicalSize = const Size(1080, 2220);
    tester.view.devicePixelRatio = 2.5;
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });

    await tester.pumpWidget(wrapProviders(const HomeNavigationScreen()));
    await tester.pumpAndSettle();

    final navBarFinder = find.byKey(const ValueKey('floating_nav_bar'));
    expect(navBarFinder, findsOneWidget);

    // Verify labels visible by default
    expect(find.descendant(of: navBarFinder, matching: find.text('Attendance')), findsOneWidget);
    expect(find.descendant(of: navBarFinder, matching: find.text('Timetable')), findsOneWidget);

    final navBarRectBefore = tester.getRect(navBarFinder);

    // Switch to Timetable tab and ensure Add Class FAB sits strictly above floating nav bar with >= 12px gap
    await tester.tap(find.text('Timetable'));
    await tester.pumpAndSettle();

    // Verify slot-filling rounded selection indicator on active slot 1 (Timetable)
    final slot1Finder = find.byKey(const ValueKey('nav_slot_1'));
    final slot1Rect = tester.getRect(slot1Finder);
    expect(slot1Rect.height, greaterThanOrEqualTo(navBarRectBefore.height - 14.0));
    expect(slot1Rect.width, greaterThanOrEqualTo((navBarRectBefore.width - 14.0) / 4 - 2.0));
    final slot1Decor = tester.widget<AnimatedContainer>(slot1Finder).decoration as BoxDecoration;
    expect(slot1Decor.borderRadius, BorderRadius.circular(23));
    expect(slot1Decor.color, isNot(Colors.transparent));

    // Verify Routine header cleanup & subtle 1px TabBar divider
    expect(find.textContaining('total classes'), findsNothing);
    expect(find.byTooltip('View Timetable Calendar'), findsOneWidget);
    expect(find.byTooltip('Schedule Options'), findsOneWidget);
    final tabBar = tester.widget<TabBar>(find.byType(TabBar));
    expect(tabBar.dividerHeight, 1.0);
    expect(tabBar.dividerColor, isNot(Colors.transparent));

    final fabRect = tester.getRect(find.byType(FloatingActionButton));
    expect(navBarRectBefore.top - fabRect.bottom, greaterThanOrEqualTo(12.0));

    // Verify default icon size is 24.0 before hiding labels
    final iconBefore = tester.widget<Icon>(
      find.descendant(of: slot1Finder, matching: find.byType(Icon)),
    );
    expect(iconBefore.size, 24.0);

    // Enable hideNavBarLabels
    await settingsProvider.setHideNavBarLabels(true);
    await tester.pumpAndSettle();

    expect(find.descendant(of: navBarFinder, matching: find.text('Attendance')), findsNothing);
    expect(find.descendant(of: navBarFinder, matching: find.text('Timetable')), findsNothing);

    // Icon-only mode enlarges icons while keeping floating bar dimensions unchanged
    final iconAfter = tester.widget<Icon>(
      find.descendant(of: slot1Finder, matching: find.byType(Icon)),
    );
    expect(iconAfter.size, greaterThanOrEqualTo(28.0));

    final navBarRectAfter = tester.getRect(navBarFinder);
    expect(navBarRectAfter.height, navBarRectBefore.height);
    expect(navBarRectAfter.width, navBarRectBefore.width);
  });

  testWidgets('Floating nav bar auto-hides on vertical scroll down and ignores horizontal scroll', (tester) async {
    tester.view.physicalSize = const Size(1080, 2220);
    tester.view.devicePixelRatio = 2.5;
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });

    await timetableProvider.createTimetable('Sem 5');
    for (int i = 0; i < 12; i++) {
      await timetableProvider.addClassSession(
        ClassSession(
          id: 'cs_scroll_$i',
          subject: 'Subject $i',
          dayOfWeek: DateTime.now().weekday,
          startHour: 8 + (i % 8),
          startMinute: 0,
          endHour: 9 + (i % 8),
          endMinute: 0,
        ),
      );
    }

    await tester.pumpWidget(wrapProviders(const HomeNavigationScreen()));
    await tester.pumpAndSettle();

    AnimatedOpacity navOpacity() => tester.widget<AnimatedOpacity>(
          find.ancestor(
            of: find.byKey(const ValueKey('floating_nav_bar')),
            matching: find.byType(AnimatedOpacity),
          ).first,
        );

    expect(navOpacity().opacity, 1.0);

    // Horizontal drag on Timetable weekday tab bar should NOT hide nav bar
    await tester.tap(find.text('Timetable'));
    await tester.pumpAndSettle();
    await tester.drag(find.byType(TabBar), const Offset(-200, 0));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 1.0);

    // Vertical scroll down hides nav bar
    await tester.drag(find.byType(ListView).first, const Offset(0, -350));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 0.0);

    // Vertical scroll up reveals nav bar
    await tester.drag(find.byType(ListView).first, const Offset(0, 350));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 1.0);
  });

  testWidgets('AddEditTimetableDialog uses shortened hint text', (tester) async {
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: AddEditTimetableDialog(onSave: (_) {}),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('e.g. Semester 5'), findsOneWidget);
    expect(find.textContaining('Lab Schedule'), findsNothing);
  });

  testWidgets('HolidayService and HolidayBanner render concise title without badge pill or excluded/granted text', (tester) async {
    const settings = AppSettings(weeklyHolidays: {7});
    final sunday = DateTime(2026, 11, 8);
    expect(sunday.weekday, DateTime.sunday);

    final title = HolidayService.getHolidayName(
      date: sunday,
      settings: settings,
      holidays: const [],
    );
    expect(title, 'Weekly Holiday');

    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(
          body: HolidayBanner(
            holidayTitle: title!,
            isWeekly: true,
            grantAttendance: false,
            onToggleGrantAttendance: (_) {},
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Weekly Holiday'), findsOneWidget);
    expect(find.text('WEEKLY HOLIDAY'), findsNothing);
    expect(find.text('HOLIDAY'), findsNothing);
    expect(find.text('Grant attendance for this holiday'), findsOneWidget);
    expect(find.text('Holiday — excluded from attendance'), findsNothing);
    expect(find.text('Holiday — attendance granted'), findsNothing);
    expect(find.textContaining('Reminders are paused'), findsNothing);
  });

  testWidgets('Floating nav bar stays visible on non-scrollable pages when dragged downward', (tester) async {
    tester.view.physicalSize = const Size(1080, 2220);
    tester.view.devicePixelRatio = 2.5;
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });

    await tester.pumpWidget(wrapProviders(const HomeNavigationScreen()));
    await tester.pumpAndSettle();

    AnimatedOpacity navOpacity() => tester.widget<AnimatedOpacity>(
          find.ancestor(
            of: find.byKey(const ValueKey('floating_nav_bar')),
            matching: find.byType(AnimatedOpacity),
          ).first,
        );

    // Switch to Settings (only 3 spaced cards, non-scrollable on 888dp viewport)
    await tester.tap(find.text('Settings'));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 1.0);

    // Attempt downward scroll gesture on non-scrollable Settings ListView
    await tester.drag(find.byType(ListView).last, const Offset(0, -300));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 1.0);

    // Also verify single-class non-scrollable Timetable day keeps nav bar visible
    await timetableProvider.createTimetable('Short Sem');
    await timetableProvider.addClassSession(
      ClassSession(
        id: 'cs_short',
        subject: 'Signals',
        dayOfWeek: DateTime.now().weekday,
        startHour: 9,
        startMinute: 0,
        endHour: 10,
        endMinute: 0,
      ),
    );
    await tester.tap(find.text('Timetable'));
    await tester.pumpAndSettle();
    await tester.drag(find.byType(ListView).first, const Offset(0, -250));
    await tester.pumpAndSettle();
    expect(navOpacity().opacity, 1.0);
  });

  testWidgets('No hardcoded UI emojis in holiday messages and calendar view', (tester) async {
    final emojiRegex = RegExp(r'[\u{1F300}-\u{1FAFF}\u2600-\u27BF]', unicode: true);

    const settings = AppSettings(weeklyHolidays: {7});
    final bannerText = HolidayService.getHolidayBannerText(
      date: DateTime(2026, 11, 8),
      settings: settings,
      holidays: const [],
    );
    expect(emojiRegex.hasMatch(bannerText), isFalse);
    expect(bannerText, contains('Today is a Holiday: Weekly Holiday'));

    // Also test calendar view on a custom holiday date (today)
    await timetableProvider.createTimetable('Sem 5');
    await attendanceProvider.setCustomHoliday(
      DateTime.now(),
      title: 'Founders Day',
    );

    await tester.pumpWidget(wrapProviders(const TimetableCalendarView()));
    await tester.pumpAndSettle();

    final holidayTextFinder = find.text('Holiday: Founders Day (Classes paused)');
    expect(holidayTextFinder, findsOneWidget);
    final renderedText = tester.widget<Text>(holidayTextFinder).data!;
    expect(emojiRegex.hasMatch(renderedText), isFalse);
  });

  testWidgets('DailyAttendance removes AppBar subtitle, places enlarged teacher badge on right, and removes color bar', (tester) async {
    await timetableProvider.createTimetable('Semester 3');
    await timetableProvider.addClassSession(
      ClassSession(
        id: 'cs_teacher_right',
        subject: 'Computer Networks',
        teacherName: 'Dr. Roy',
        dayOfWeek: DateTime.now().weekday,
        startHour: 10,
        startMinute: 0,
        endHour: 11,
        endMinute: 0,
        colorValue: 0xFF3B82F6,
      ),
    );

    await tester.pumpWidget(wrapProviders(const DailyAttendanceScreen()));
    await tester.pumpAndSettle();

    // Subtitle underneath Daily Attendance is removed
    expect(find.text('Daily Attendance'), findsOneWidget);
    expect(
      find.descendant(of: find.byType(AppBar), matching: find.text('Semester 3')),
      findsNothing,
    );

    // Teacher badge sits on right side of subject title with >= 36px circular avatar
    final subjectRect = tester.getRect(find.text('Computer Networks'));
    final teacherBadgeFinder = find.byType(SessionTeacherBadge);
    expect(teacherBadgeFinder, findsOneWidget);
    final teacherRect = tester.getRect(teacherBadgeFinder);
    expect(teacherRect.center.dx, greaterThan(subjectRect.center.dx));

    final badgeWidget = tester.widget<SessionTeacherBadge>(teacherBadgeFinder);
    expect(badgeWidget.avatarSize, greaterThanOrEqualTo(36.0));
  });

  testWidgets('SettingsScreen renders standalone spaced cards and ClaudeTheme configures Lexend/Figtree and rounded PopupMenu', (tester) async {
    await tester.pumpWidget(wrapProviders(const SettingsScreen()));
    await tester.pumpAndSettle();

    // 4 separate standalone ClaudeCards rather than 1 joined box with Dividers
    expect(find.byType(ClaudeCard), findsNWidgets(4));
    expect(find.byType(Divider), findsNothing);

    for (final theme in [
      ClaudeTheme.light(AppColorOption.irisPastel),
      ClaudeTheme.dark(AppColorOption.irisPastel),
    ]) {
      expect(theme.appBarTheme.titleTextStyle?.fontFamily, 'Lexend');
      expect(theme.textTheme.headlineMedium?.fontFamily, 'Lexend');
      expect(theme.textTheme.bodyMedium?.fontFamily, 'Figtree');
      final popupShape = theme.popupMenuTheme.shape as RoundedRectangleBorder;
      expect(popupShape.borderRadius, BorderRadius.circular(16));
    }
  });

  testWidgets('Quick Add Subject shows single-row icon picker with More toggle and expands to 10 icons', (tester) async {
    await tester.pumpWidget(
      wrapProviders(
        Scaffold(
          body: Builder(
            builder: (context) => ElevatedButton(
              onPressed: () {
                showDialog<void>(
                  context: context,
                  builder: (_) => AddEditClassDialog(onSave: (_) {}),
                );
              },
              child: const Text('Open Class Dialog'),
            ),
          ),
        ),
      ),
    );

    await tester.tap(find.text('Open Class Dialog'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Add Subject'));
    await tester.pumpAndSettle();

    // Collapsed single row: first 3 icons + More button aligned on same row
    expect(find.text('General'), findsOneWidget);
    expect(find.text('Math'), findsOneWidget);
    expect(find.text('Science'), findsOneWidget);
    expect(find.text('More'), findsOneWidget);
    expect(find.text('Coding'), findsNothing);
    expect(find.text('Sports'), findsNothing);

    final generalTop = tester.getRect(find.text('General')).top;
    final moreTop = tester.getRect(find.text('More')).top;
    expect((generalTop - moreTop).abs(), lessThan(2.0));

    // Expand to all 10 icons + Less button
    await tester.tap(find.text('More'));
    await tester.pumpAndSettle();

    for (final preset in CatalogIcons.subjectPresets) {
      expect(find.text(preset.label), findsOneWidget);
    }
    expect(find.text('Less'), findsOneWidget);

    // Collapse back
    await tester.tap(find.text('Less'));
    await tester.pumpAndSettle();
    expect(find.text('Coding'), findsNothing);
    expect(find.text('More'), findsOneWidget);
  });

  testWidgets('Late buttons, filter chips, counters, and settings hide when usePointsSystem is false', (tester) async {
    await timetableProvider.createTimetable('Sem 5');
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    var nonHoliday = today;
    while (settingsProvider.weeklyHolidays.contains(nonHoliday.weekday)) {
      nonHoliday = nonHoliday.subtract(const Duration(days: 1));
    }

    final session = ClassSession(
      id: 'cs_late_toggle',
      subject: 'Databases',
      dayOfWeek: nonHoliday.weekday,
      startHour: 9,
      startMinute: 0,
      endHour: 10,
      endMinute: 0,
    );
    await timetableProvider.addClassSession(session);
    await attendanceProvider.setAttendance(
      timetableId: timetableProvider.activeTimetableId!,
      session: session,
      date: nonHoliday,
      status: AttendanceStatus.present,
    );

    // 1. DailyAttendanceScreen when points = true vs false (using today's weekday)
    await timetableProvider.addClassSession(
      ClassSession(
        id: 'cs_today_late',
        subject: 'Networks',
        dayOfWeek: today.weekday,
        startHour: 11,
        startMinute: 0,
        endHour: 12,
        endMinute: 0,
      ),
    );
    await settingsProvider.updateSettings(
      settingsProvider.settings.copyWith(weeklyHolidays: const {}),
    );
    await tester.pumpWidget(wrapProviders(const DailyAttendanceScreen()));
    await tester.pumpAndSettle();
    expect(find.text('Late'), findsAtLeastNWidgets(1));

    await settingsProvider.setUsePointsSystem(false);
    await tester.pumpAndSettle();
    expect(find.text('Late'), findsNothing);
    expect(find.text('Present'), findsAtLeastNWidgets(1));
    expect(find.text('Absent'), findsAtLeastNWidgets(1));

    // 2. PastEntriesScreen omits Late chip when points = false
    await tester.pumpWidget(wrapProviders(const PastEntriesScreen()));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(FilterChip, 'Late'), findsNothing);

    await settingsProvider.setUsePointsSystem(true);
    await tester.pumpAndSettle();
    expect(find.widgetWithText(FilterChip, 'Late'), findsOneWidget);

    // 3. AttendanceCriteriaScreen hides Late Attendance Credit Weight when points = false
    await tester.pumpWidget(wrapProviders(const AttendanceCriteriaScreen()));
    await tester.pumpAndSettle();
    expect(find.text('Late Attendance Credit Weight'), findsOneWidget);

    await settingsProvider.setUsePointsSystem(false);
    await tester.pumpAndSettle();
    expect(find.text('Late Attendance Credit Weight'), findsNothing);

    // 4. CombinedDashboardScreen omits Late counter & L: count when points = false
    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();
    final mainScrollable = find.byType(Scrollable).first;
    expect(find.text('Late'), findsNothing);
    await tester.scrollUntilVisible(
      find.text('P: 1 • A: 0'),
      150,
      scrollable: mainScrollable,
    );
    expect(find.text('P: 1 • A: 0'), findsOneWidget);

    await settingsProvider.setUsePointsSystem(true);
    await tester.pumpAndSettle();
    await tester.drag(find.byType(ListView).first, const Offset(0, 400));
    await tester.pumpAndSettle();
    expect(find.text('Late'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('P: 1 • L: 0 • A: 0'),
      150,
      scrollable: mainScrollable,
    );
    expect(find.text('P: 1 • L: 0 • A: 0'), findsOneWidget);
  });

  testWidgets('CombinedDashboardScreen renders compact Overall card (ring <= 120px) and GradientAppBar cleanly', (tester) async {
    tester.view.physicalSize = const Size(900, 1950);
    tester.view.devicePixelRatio = 2.5; // 360dp narrow viewport
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });

    await timetableProvider.createTimetable('Sem 5');
    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();

    expect(find.byType(GradientAppBar), findsOneWidget);
    final appBar = tester.widget<GradientAppBar>(find.byType(GradientAppBar));
    expect(appBar.preferredSize.height, greaterThanOrEqualTo(72.0));
    final ring = tester.widget<AttendanceProgressRing>(find.byType(AttendanceProgressRing));
    expect(ring.size, lessThanOrEqualTo(120.0));
  });

  testWidgets('Overall Attendance heading and Absent tile are centered with vertical gap when usePointsSystem is false', (tester) async {
    await settingsProvider.setUsePointsSystem(false);
    await timetableProvider.createTimetable('Sem 5');

    await tester.pumpWidget(wrapProviders(const CombinedDashboardScreen()));
    await tester.pumpAndSettle();

    final overallCard = find.byType(ClaudeCard).first;
    final titleRect = tester.getRect(find.descendant(of: overallCard, matching: find.text('Overall Attendance')));
    final conductedTileRect = tester.getRect(
      find.ancestor(
        of: find.descendant(of: overallCard, matching: find.text('Conducted')),
        matching: find.byType(Container),
      ).first,
    );
    final presentTileRect = tester.getRect(
      find.ancestor(
        of: find.descendant(of: overallCard, matching: find.text('Present')),
        matching: find.byType(Container),
      ).first,
    );
    final absentTileRect = tester.getRect(
      find.ancestor(
        of: find.descendant(of: overallCard, matching: find.text('Absent')),
        matching: find.byType(Container),
      ).first,
    );

    final rowMidX = (conductedTileRect.center.dx + presentTileRect.center.dx) / 2.0;
    expect((titleRect.center.dx - rowMidX).abs(), lessThan(2.0));
    expect(conductedTileRect.top - titleRect.bottom, greaterThanOrEqualTo(12.0));
    expect((absentTileRect.center.dx - rowMidX).abs(), lessThan(2.0));
    expect((absentTileRect.width - conductedTileRect.width).abs(), lessThan(1.5));
  });

  testWidgets('DailyAttendance date header has subtle 1px divider, Routine TabBar has subtle divider and empty state omits removed subtitle', (tester) async {
    await tester.pumpWidget(wrapProviders(const TimetableScreen()));
    await tester.pumpAndSettle();
    expect(find.text('No Routine Created'), findsOneWidget);
    expect(
      find.text('Create a routine to add your college classes and track daily attendance.'),
      findsNothing,
    );

    await timetableProvider.createTimetable('Sem 5');
    await tester.pumpWidget(wrapProviders(const DailyAttendanceScreen()));
    await tester.pumpAndSettle();

    final prevBtnFinder = find.byTooltip('Previous Day');
    expect(prevBtnFinder, findsOneWidget);
    final prevRect = tester.getRect(prevBtnFinder);
    final hairlineDividers = tester.widgetList<Container>(find.byType(Container)).where((c) {
      final box = tester.getSize(find.byWidget(c));
      return box.height == 1.0 && box.width > 200.0;
    }).toList();
    expect(hairlineDividers, isNotEmpty);
    final dividerRect = tester.getRect(find.byWidget(hairlineDividers.first));
    expect(dividerRect.top, greaterThanOrEqualTo(prevRect.bottom - 1.0));

    await tester.pumpWidget(wrapProviders(const TimetableScreen()));
    await tester.pumpAndSettle();
    final tabBar = tester.widget<TabBar>(find.byType(TabBar));
    expect(tabBar.dividerHeight, 1.0);
    expect(tabBar.dividerColor, isNot(Colors.transparent));
  });

  testWidgets('NotificationsSettingsScreen renders permission banner without test notification card', (tester) async {
    await tester.runAsync(() => NotificationService.instance.init());
    await tester.pumpWidget(wrapProviders(const NotificationsSettingsScreen()));
    await tester.pumpAndSettle();

    expect(find.text('Notification Permission Required'), findsOneWidget);
    expect(find.text('Grant Permission'), findsOneWidget);
    expect(find.text('Verify Notifications'), findsNothing);
    expect(find.text('Send Test Notification'), findsNothing);

    await tester.tap(find.text('Grant Permission'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Notification permission is disabled'), findsOneWidget);

    ScaffoldMessenger.of(tester.element(find.byType(NotificationsSettingsScreen))).clearSnackBars();
    await tester.pumpAndSettle();

    // Safe headless NotificationService startup and scheduling calls
    await tester.runAsync(() async {
      await NotificationService.instance.requestPermissionsOnStartupIfNeeded(
        settings: settingsProvider.settings,
        storageService: storageService,
      );
    });
    expect(storageService.hasRequestedNotificationPermission, isTrue);
  });
}
