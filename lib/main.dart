import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'services/storage_service.dart';
import 'services/notification_service.dart';
import 'providers/settings_provider.dart';
import 'providers/timetable_provider.dart';
import 'providers/attendance_provider.dart';
import 'providers/catalog_provider.dart';
import 'theme/claude_theme.dart';
import 'screens/home_navigation_screen.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final storageService = await StorageService.init();
  final settingsProvider = SettingsProvider(storageService);
  final timetableProvider = TimetableProvider(
    storageService,
    initialActiveId: settingsProvider.activeTimetableId,
  );
  final attendanceProvider = AttendanceProvider(storageService);
  final catalogProvider = CatalogProvider(storageService);

  await NotificationService.instance.init();
  NotificationService.instance.bindProviders(
    settingsProvider: settingsProvider,
    timetableProvider: timetableProvider,
    attendanceProvider: attendanceProvider,
  );

  runApp(
    MultiProvider(
      providers: [
        ChangeNotifierProvider.value(value: settingsProvider),
        ChangeNotifierProvider.value(value: timetableProvider),
        ChangeNotifierProvider.value(value: attendanceProvider),
        ChangeNotifierProvider.value(value: catalogProvider),
      ],
      child: _StartupPermissionHost(
        storageService: storageService,
        child: const MyApp(),
      ),
    ),
  );
}

class _StartupPermissionHost extends StatefulWidget {
  final StorageService storageService;
  final Widget child;

  const _StartupPermissionHost({
    required this.storageService,
    required this.child,
  });

  @override
  State<_StartupPermissionHost> createState() => _StartupPermissionHostState();
}

class _StartupPermissionHostState extends State<_StartupPermissionHost> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      if (!mounted) return;
      final settings = context.read<SettingsProvider>().settings;
      await NotificationService.instance.requestPermissionsOnStartupIfNeeded(
        settings: settings,
        storageService: widget.storageService,
      );
      await NotificationService.instance.syncFromBoundProviders();
    });
  }

  @override
  Widget build(BuildContext context) => widget.child;
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();

    return MaterialApp(
      title: 'Attendance Tracker',
      debugShowCheckedModeBanner: false,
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
      home: const HomeNavigationScreen(),
    );
  }
}
