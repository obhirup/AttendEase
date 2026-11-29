import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:attend_pulse/models/app_settings.dart';
import 'package:attend_pulse/models/attendance_record.dart';
import 'package:attend_pulse/providers/attendance_provider.dart';
import 'package:attend_pulse/providers/catalog_provider.dart';
import 'package:attend_pulse/providers/settings_provider.dart';
import 'package:attend_pulse/providers/timetable_provider.dart';
import 'package:attend_pulse/screens/home_navigation_screen.dart';
import 'package:attend_pulse/screens/settings/settings_screen.dart';
import 'package:attend_pulse/screens/settings/submenus/appearance_settings_screen.dart';
import 'package:attend_pulse/screens/settings/submenus/focus_settings_screen.dart';
import 'package:attend_pulse/services/storage_service.dart';
import 'package:attend_pulse/theme/claude_theme.dart';
import 'package:attend_pulse/widgets/claude_badge.dart';
import 'package:attend_pulse/widgets/claude_card.dart';
import 'package:attend_pulse/widgets/holiday_banner.dart';

bool _isMonochrome(Color c) {
  final r = (c.r * 255).round();
  final g = (c.g * 255).round();
  final b = (c.b * 255).round();
  return r == g && g == b;
}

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

  Widget wrapApp(Widget home) {
    return MultiProvider(
      providers: [
        ChangeNotifierProvider<SettingsProvider>.value(value: settingsProvider),
        ChangeNotifierProvider<TimetableProvider>.value(value: timetableProvider),
        ChangeNotifierProvider<AttendanceProvider>.value(value: attendanceProvider),
        ChangeNotifierProvider<CatalogProvider>.value(value: catalogProvider),
      ],
      child: Consumer<SettingsProvider>(
        builder: (context, settings, _) => MaterialApp(
          theme: ClaudeTheme.light(
            settings.activeColor,
            amoledMode: settings.amoledMode,
            focusMode: settings.focusMode,
          ),
          darkTheme: ClaudeTheme.dark(
            settings.activeColor,
            amoledMode: settings.amoledMode,
            focusMode: settings.focusMode,
          ),
          themeMode: settings.themeMode,
          themeAnimationDuration: settings.focusMode
              ? Duration.zero
              : const Duration(milliseconds: 220),
          home: home,
        ),
      ),
    );
  }

  test('AppSettings defaults and backward-compatible JSON round-trip for themeMode, amoledMode, and focusMode', () async {
    const defaults = AppSettings();
    expect(defaults.themeMode, ThemeMode.system);
    expect(defaults.amoledMode, isFalse);
    expect(defaults.focusMode, isFalse);
    expect(settingsProvider.themeMode, ThemeMode.system);

    final legacy = AppSettings.fromJson({
      'activeColor': AppColorOption.emerald.name,
      'themeMode': 'dark',
    });
    expect(legacy.amoledMode, isFalse);
    expect(legacy.focusMode, isFalse);

    await settingsProvider.setAmoledMode(true);
    await settingsProvider.setFocusMode(true);
    expect(settingsProvider.amoledMode, isTrue);
    expect(settingsProvider.focusMode, isTrue);

    final reloaded = SettingsProvider(storageService);
    expect(reloaded.amoledMode, isTrue);
    expect(reloaded.focusMode, isTrue);
    expect(reloaded.activeColor, AppColorOption.irisPastel);
  });

  test('ClaudeTheme configures AMOLED Pure Black surfaces and leaves Light theme bright', () {
    final amoledDark = ClaudeTheme.dark(
      AppColorOption.emerald,
      amoledMode: true,
      focusMode: false,
    );
    final amoledPalette = amoledDark.extension<AppPalette>()!;
    expect(amoledDark.scaffoldBackgroundColor, Colors.black);
    expect(amoledDark.colorScheme.surface, Colors.black);
    expect(amoledPalette.background, Colors.black);
    expect(amoledPalette.surface, Colors.black);
    expect(amoledPalette.surfaceSubtle, isNot(Colors.black));
    expect(amoledPalette.amoledMode, isTrue);
    expect(amoledPalette.animationsEnabled, isTrue);
    expect(amoledPalette.animDuration(const Duration(milliseconds: 240)), const Duration(milliseconds: 240));

    // SwitchThemeData maintains visible OFF track contrast & contrasting ON thumb on AMOLED #000000
    final offTrack = amoledDark.switchTheme.trackColor?.resolve({});
    final onTrack = amoledDark.switchTheme.trackColor?.resolve({WidgetState.selected});
    final onThumb = amoledDark.switchTheme.thumbColor?.resolve({WidgetState.selected});
    final offOutline = amoledDark.switchTheme.trackOutlineColor?.resolve({});
    expect(offTrack, isNot(Colors.black));
    expect(offOutline, isNotNull);
    expect(onTrack, isNot(Colors.black));
    expect(onThumb, isNot(onTrack));

    final regularDark = ClaudeTheme.dark(
      AppColorOption.emerald,
      amoledMode: false,
      focusMode: false,
    );
    expect(regularDark.scaffoldBackgroundColor, isNot(Colors.black));

    final lightWithAmoledFlag = ClaudeTheme.light(
      AppColorOption.emerald,
      amoledMode: true,
      focusMode: false,
    );
    expect(lightWithAmoledFlag.scaffoldBackgroundColor.computeLuminance(), greaterThan(0.8));
  });

  test('Focus Mode yields three distinct strictly monochrome themes with zero animations', () {
    final lightFocus = ClaudeTheme.light(
      AppColorOption.blue,
      amoledMode: false,
      focusMode: true,
    );
    final darkFocus = ClaudeTheme.dark(
      AppColorOption.blue,
      amoledMode: false,
      focusMode: true,
    );
    final amoledFocus = ClaudeTheme.dark(
      AppColorOption.blue,
      amoledMode: true,
      focusMode: true,
    );

    final palettes = [
      lightFocus.extension<AppPalette>()!,
      darkFocus.extension<AppPalette>()!,
      amoledFocus.extension<AppPalette>()!,
    ];

    for (final p in palettes) {
      expect(p.focusMode, isTrue);
      expect(p.animationsEnabled, isFalse);
      expect(p.animDuration(const Duration(milliseconds: 300)), Duration.zero);

      for (final color in [
        p.background,
        p.surface,
        p.surfaceSubtle,
        p.border,
        p.textPrimary,
        p.textSecondary,
        p.textMuted,
        p.accent,
        p.onAccent,
        p.present,
        p.late,
        p.absent,
        p.holiday,
        p.alert,
      ]) {
        expect(_isMonochrome(color), isTrue, reason: 'Expected monochrome $color in focus palette');
      }
    }

    // Light Focus vs Regular Dark Focus vs AMOLED Dark Focus are visibly distinct
    final lightP = palettes[0];
    final darkP = palettes[1];
    final amoledP = palettes[2];
    expect(lightP.background.computeLuminance(), greaterThan(0.85));
    expect(darkP.background, isNot(Colors.black));
    expect(darkP.background.computeLuminance(), lessThan(0.15));
    expect(amoledP.background, Colors.black);
    expect(amoledP.surface, Colors.black);
    expect(amoledP.accent, Colors.white);
    expect(amoledP.onAccent, Colors.black);
    expect(darkP.surface, isNot(amoledP.surface));
  });

  testWidgets('SettingsScreen opens Focus screen, toggles Focus Mode, and preserves selected accent color', (tester) async {
    await settingsProvider.setActiveColor(AppColorOption.pastelRed);
    await tester.pumpWidget(wrapApp(const SettingsScreen()));
    await tester.pumpAndSettle();

    expect(find.text('Focus'), findsOneWidget);
    await tester.tap(find.text('Focus'));
    await tester.pumpAndSettle();

    expect(find.byType(FocusSettingsScreen), findsOneWidget);
    expect(find.text('Focus Mode'), findsOneWidget);
    expect(find.text('Monochrome Palette'), findsNothing);
    expect(find.text('Zero Animations'), findsNothing);

    await tester.tap(find.byType(Switch));
    await tester.pump();

    expect(settingsProvider.focusMode, isTrue);
    expect(settingsProvider.activeColor, AppColorOption.pastelRed);

    await tester.tap(find.byType(Switch));
    await tester.pump();
    expect(settingsProvider.focusMode, isFalse);
    expect(settingsProvider.activeColor, AppColorOption.pastelRed);
  });

  testWidgets('AppearanceSettingsScreen provides unified 4-option Theme selector (System, Light, Dark, AMOLED)', (tester) async {
    tester.view.physicalSize = const Size(900, 1950);
    tester.view.devicePixelRatio = 2.5; // 360dp narrow viewport check
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });

    await tester.pumpWidget(wrapApp(const AppearanceSettingsScreen()));
    await tester.pumpAndSettle();

    expect(find.text('System'), findsOneWidget);
    expect(find.text('Light'), findsOneWidget);
    expect(find.text('Dark'), findsOneWidget);
    expect(find.text('AMOLED'), findsOneWidget);
    expect(find.text('AMOLED Pure Black'), findsNothing);

    await tester.tap(find.text('AMOLED'));
    await tester.pumpAndSettle();
    expect(settingsProvider.themeMode, ThemeMode.dark);
    expect(settingsProvider.amoledMode, isTrue);

    final materialCtx = tester.element(find.byType(Scaffold));
    final palette = AppPalette.of(materialCtx);
    expect(palette.background, Colors.black);
    expect(palette.surface, Colors.black);

    await tester.tap(find.text('Dark'));
    await tester.pumpAndSettle();
    expect(settingsProvider.themeMode, ThemeMode.dark);
    expect(settingsProvider.amoledMode, isFalse);

    await tester.tap(find.text('Light'));
    await tester.pumpAndSettle();
    expect(settingsProvider.themeMode, ThemeMode.light);
    expect(settingsProvider.amoledMode, isFalse);

    await tester.tap(find.text('System'));
    await tester.pumpAndSettle();
    expect(settingsProvider.themeMode, ThemeMode.system);
    expect(settingsProvider.amoledMode, isFalse);
  });

  testWidgets('AMOLED floating nav bar and Focus semantic widgets avoid color leakage and shadows', (tester) async {
    await settingsProvider.setThemeMode(ThemeMode.dark);
    await settingsProvider.setAmoledMode(true);
    await settingsProvider.setFocusMode(true);

    await tester.pumpWidget(wrapApp(const HomeNavigationScreen()));
    await tester.pump();

    final navBar = tester.widget<Container>(find.byKey(const ValueKey('floating_nav_bar')));
    final deco = navBar.decoration! as BoxDecoration;
    expect(deco.color, Colors.black);
    expect(deco.boxShadow, isEmpty);

    // Tab switching works instantly when focusMode is active
    await tester.tap(find.byKey(const ValueKey('nav_slot_2')));
    await tester.pump();
    expect(find.text('Dashboard & Statistics'), findsOneWidget);

    // Semantic badges and holiday banner turn strictly monochrome in Focus mode
    await tester.pumpWidget(
      wrapApp(
        Scaffold(
          body: Column(
            children: [
              ClaudeCard(
                child: ClaudeBadge.fromStatus(AttendanceStatus.present),
              ),
              const HolidayBanner(
                holidayTitle: 'Reading Day',
              ),
            ],
          ),
        ),
      ),
    );
    await tester.pump();

    final ctx = tester.element(find.byType(ClaudeBadge));
    final focusPalette = AppPalette.of(ctx);
    expect(_isMonochrome(focusPalette.present), isTrue);
    expect(_isMonochrome(focusPalette.holiday), isTrue);
  });
}
