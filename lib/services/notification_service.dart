import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:flutter_timezone/flutter_timezone.dart';
import 'package:intl/intl.dart';
import 'package:timezone/data/latest_all.dart' as tzdata;
import 'package:timezone/timezone.dart' as tz;
import '../models/app_settings.dart';
import '../models/attendance_record.dart';
import '../models/class_session.dart';
import '../models/holiday.dart';
import '../models/timetable.dart';
import '../providers/attendance_provider.dart';
import '../providers/settings_provider.dart';
import '../providers/timetable_provider.dart';
import 'holiday_service.dart';
import 'storage_service.dart';

class ScheduledReminder {
  final String id;
  final String title;
  final String body;
  final DateTime scheduledTime;
  final String type; // 'class_start' or 'missed_mark'

  ScheduledReminder({
    required this.id,
    required this.title,
    required this.body,
    required this.scheduledTime,
    required this.type,
  });
}

class NotificationPermissionStatus {
  final bool isSupported;
  final bool notificationsGranted;
  final bool exactAlarmsGranted;

  const NotificationPermissionStatus({
    required this.isSupported,
    required this.notificationsGranted,
    required this.exactAlarmsGranted,
  });
}

class NotificationService {
  static final NotificationService instance = NotificationService._internal();
  NotificationService._internal();

  static const String _classChannelId = 'attendease_class_reminders';
  static const String _classChannelName = 'Class Start Reminders';
  static const String _classChannelDesc =
      'Alerts before scheduled classes start';

  static const String _missedChannelId = 'attendease_missed_prompts';
  static const String _missedChannelName = 'Missed Attendance Prompts';
  static const String _missedChannelDesc =
      'Follow-up reminders for unmarked classes';

  final FlutterLocalNotificationsPlugin _plugin =
      FlutterLocalNotificationsPlugin();

  final List<ScheduledReminder> _activeReminders = [];
  bool _initialized = false;
  bool _timezoneInitialized = false;
  bool _isPluginAvailable = false;

  SettingsProvider? _boundSettings;
  TimetableProvider? _boundTimetable;
  AttendanceProvider? _boundAttendance;
  Timer? _syncDebounce;

  List<ScheduledReminder> get activeReminders =>
      List.unmodifiable(_activeReminders);

  bool get isPluginAvailable => _isPluginAvailable;

  NotificationDetails get _classDetails => const NotificationDetails(
        android: AndroidNotificationDetails(
          _classChannelId,
          _classChannelName,
          channelDescription: _classChannelDesc,
          importance: Importance.high,
          priority: Priority.high,
          icon: '@drawable/ic_notification',
        ),
      );

  NotificationDetails get _missedDetails => const NotificationDetails(
        android: AndroidNotificationDetails(
          _missedChannelId,
          _missedChannelName,
          channelDescription: _missedChannelDesc,
          importance: Importance.high,
          priority: Priority.high,
          icon: '@drawable/ic_notification',
        ),
      );

  /// Initializes timezone database (using device local timezone) and the
  /// local notifications plugin + channels safely across real devices and tests.
  Future<void> init() async {
    if (!_timezoneInitialized) {
      await _initLocalTimezone();
      _timezoneInitialized = true;
    }

    if (_initialized) return;
    _initialized = true;

    if (kIsWeb || defaultTargetPlatform != TargetPlatform.android) {
      _isPluginAvailable = false;
      return;
    }

    try {
      const androidInit = AndroidInitializationSettings('@drawable/ic_notification');
      const initSettings = InitializationSettings(android: androidInit);
      final ok = await _plugin.initialize(settings: initSettings);
      _isPluginAvailable = ok ?? true;

      final androidPlugin = _androidPlugin;
      if (androidPlugin != null) {
        await androidPlugin.createNotificationChannel(
          const AndroidNotificationChannel(
            _classChannelId,
            _classChannelName,
            description: _classChannelDesc,
            importance: Importance.high,
          ),
        );
        await androidPlugin.createNotificationChannel(
          const AndroidNotificationChannel(
            _missedChannelId,
            _missedChannelName,
            description: _missedChannelDesc,
            importance: Importance.high,
          ),
        );
      }
    } on MissingPluginException {
      _isPluginAvailable = false;
    } on UnimplementedError {
      _isPluginAvailable = false;
    } catch (_) {
      _isPluginAvailable = false;
    }
  }

  Future<void> _initLocalTimezone() async {
    try {
      tzdata.initializeTimeZones();
      String? identifier;
      try {
        final tzInfo = await FlutterTimezone.getLocalTimezone();
        identifier = tzInfo.identifier;
      } catch (_) {
        identifier = null;
      }

      if (identifier != null && identifier.isNotEmpty) {
        try {
          tz.setLocalLocation(tz.getLocation(identifier));
          return;
        } catch (_) {
          // Fall through to UTC fallback.
        }
      }
      tz.setLocalLocation(tz.UTC);
    } catch (_) {
      // Ignore timezone init failures in headless environments.
    }
  }

  AndroidFlutterLocalNotificationsPlugin? get _androidPlugin {
    if (kIsWeb || defaultTargetPlatform != TargetPlatform.android) return null;
    try {
      return _plugin.resolvePlatformSpecificImplementation<
          AndroidFlutterLocalNotificationsPlugin>();
    } catch (_) {
      return null;
    }
  }

  Future<bool> areNotificationsEnabled() async {
    await init();
    if (!_isPluginAvailable) return false;
    try {
      return (await _androidPlugin?.areNotificationsEnabled()) ?? false;
    } catch (_) {
      return false;
    }
  }

  Future<bool> canScheduleExactAlarms() async {
    await init();
    if (!_isPluginAvailable) return false;
    try {
      return (await _androidPlugin?.canScheduleExactNotifications()) ?? false;
    } catch (_) {
      return false;
    }
  }

  Future<NotificationPermissionStatus> getPermissionStatus() async {
    await init();
    if (!_isPluginAvailable) {
      return const NotificationPermissionStatus(
        isSupported: false,
        notificationsGranted: false,
        exactAlarmsGranted: false,
      );
    }
    final notifOk = await areNotificationsEnabled();
    final exactOk = await canScheduleExactAlarms();
    return NotificationPermissionStatus(
      isSupported: true,
      notificationsGranted: notifOk,
      exactAlarmsGranted: exactOk,
    );
  }

  /// Requests Android 13+ notification permission (and optionally Android 12+
  /// exact alarm permission) safely. Returns whether notifications are enabled.
  Future<bool> requestPermissions({
    bool requestExactAlarms = true,
    StorageService? storageService,
  }) async {
    await init();
    if (storageService != null) {
      await storageService.markNotificationPermissionRequested();
    }
    if (!_isPluginAvailable) return false;

    final androidPlugin = _androidPlugin;
    if (androidPlugin == null) return false;

    try {
      await androidPlugin.requestNotificationsPermission();
      final notifOk = await areNotificationsEnabled();
      if (notifOk && requestExactAlarms) {
        final exactOk = await canScheduleExactAlarms();
        if (!exactOk) {
          await androidPlugin.requestExactAlarmsPermission();
        }
      }
      return await areNotificationsEnabled();
    } catch (_) {
      return false;
    }
  }

  /// Prompts on app startup only when reminders are active, permission is not
  /// yet granted, and startup permission has not already been requested before.
  Future<bool> requestPermissionsOnStartupIfNeeded({
    required AppSettings settings,
    required StorageService storageService,
  }) async {
    if (!settings.enableClassReminder && !settings.enableMissedClassReminder) {
      return false;
    }
    if (storageService.hasRequestedNotificationPermission) {
      return await areNotificationsEnabled();
    }
    final alreadyEnabled = await areNotificationsEnabled();
    if (alreadyEnabled) {
      await storageService.markNotificationPermissionRequested();
      return true;
    }
    return await requestPermissions(
      requestExactAlarms: false,
      storageService: storageService,
    );
  }

  /// Sends an immediate test notification so the user can verify alerts work.
  Future<bool> sendTestNotification() async {
    await init();
    if (!_isPluginAvailable) return false;

    var enabled = await areNotificationsEnabled();
    if (!enabled) {
      enabled = await requestPermissions(requestExactAlarms: false);
    }
    if (!enabled) return false;

    try {
      await _plugin.show(
        id: 999001,
        title: 'AttendEase Reminders Active',
        body: 'Class alerts and missed attendance prompts are working properly.',
        notificationDetails: _classDetails,
      );
      return true;
    } catch (_) {
      return false;
    }
  }

  /// Attaches ChangeNotifier listeners so timetable, attendance, holiday, or
  /// settings mutations automatically reschedule local notifications.
  void bindProviders({
    required SettingsProvider settingsProvider,
    required TimetableProvider timetableProvider,
    required AttendanceProvider attendanceProvider,
  }) {
    unbindProviders();
    _boundSettings = settingsProvider;
    _boundTimetable = timetableProvider;
    _boundAttendance = attendanceProvider;

    settingsProvider.addListener(_scheduleDebouncedSync);
    timetableProvider.addListener(_scheduleDebouncedSync);
    attendanceProvider.addListener(_scheduleDebouncedSync);

    syncFromBoundProviders();
  }

  void unbindProviders() {
    _syncDebounce?.cancel();
    _syncDebounce = null;
    _boundSettings?.removeListener(_scheduleDebouncedSync);
    _boundTimetable?.removeListener(_scheduleDebouncedSync);
    _boundAttendance?.removeListener(_scheduleDebouncedSync);
    _boundSettings = null;
    _boundTimetable = null;
    _boundAttendance = null;
  }

  void _scheduleDebouncedSync() {
    _syncDebounce?.cancel();
    _syncDebounce = Timer(const Duration(milliseconds: 80), () {
      syncFromBoundProviders();
    });
  }

  Future<void> syncFromBoundProviders() async {
    final s = _boundSettings;
    final tt = _boundTimetable;
    final att = _boundAttendance;
    if (s == null || tt == null || att == null) return;
    await syncReminders(
      activeTimetable: tt.activeTimetable,
      records: att.records,
      settings: s.settings,
      holidays: att.holidays,
    );
  }

  /// Reschedules real upcoming notifications up to [horizonDays] ahead in local
  /// timezone while updating in-memory [activeReminders] for today.
  Future<void> syncReminders({
    required Timetable? activeTimetable,
    required List<AttendanceRecord> records,
    required AppSettings settings,
    required List<Holiday> holidays,
    int horizonDays = 7,
    DateTime? nowOverride,
  }) async {
    await init();

    final now = nowOverride ?? DateTime.now();
    final todaySessions = activeTimetable == null
        ? const <ClassSession>[]
        : activeTimetable.sessions
            .where((s) => s.dayOfWeek == now.weekday)
            .toList();

    computeReminders(
      todaySessions: todaySessions,
      todayRecords: records,
      settings: settings,
      holidays: holidays,
      simulatedNow: now,
    );

    if (!_isPluginAvailable) return;

    try {
      await _plugin.cancelAll();
    } catch (_) {
      return;
    }

    if ((!settings.enableClassReminder && !settings.enableMissedClassReminder) ||
        activeTimetable == null ||
        activeTimetable.sessions.isEmpty) {
      return;
    }

    final exactAllowed = await canScheduleExactAlarms();
    final preferredMode = exactAllowed
        ? AndroidScheduleMode.exactAllowWhileIdle
        : AndroidScheduleMode.inexactAllowWhileIdle;
    final nowTz = tz.TZDateTime.from(now, tz.local);

    for (int dayOffset = 0; dayOffset < horizonDays; dayOffset++) {
      final targetDate = DateTime(now.year, now.month, now.day)
          .add(Duration(days: dayOffset));

      final isHoliday = HolidayService.isHoliday(
        date: targetDate,
        settings: settings,
        holidays: holidays,
      );
      if (settings.pauseRemindersOnHolidays && isHoliday) {
        continue;
      }

      final dateStr = DateFormat('yyyy-MM-dd').format(targetDate);
      final daySessions = activeTimetable.sessions
          .where((s) => s.dayOfWeek == targetDate.weekday);

      for (final session in daySessions) {
        if (settings.enableClassReminder) {
          final startTz = tz.TZDateTime(
            tz.local,
            targetDate.year,
            targetDate.month,
            targetDate.day,
            session.startHour,
            session.startMinute,
          ).subtract(Duration(minutes: settings.classReminderLeadMinutes));

          if (startTz.isAfter(nowTz)) {
            final leadText = settings.classReminderLeadMinutes == 0
                ? 'starts now'
                : 'starts in ${settings.classReminderLeadMinutes} minutes';
            await _scheduleSafe(
              id: _stableId('start|${session.id}|$dateStr'),
              title: 'Upcoming Class: ${session.subject}',
              body:
                  '${session.subject} in ${session.room.isNotEmpty ? session.room : "assigned hall"} $leadText (${session.startTimeFormatted}).',
              scheduledDate: startTz,
              details: _classDetails,
              preferredMode: preferredMode,
            );
          }
        }

        if (settings.enableMissedClassReminder) {
          final existing = records.firstWhere(
            (r) => r.classSessionId == session.id && r.date == dateStr,
            orElse: () => AttendanceRecord(
              id: '',
              timetableId: '',
              classSessionId: session.id,
              date: dateStr,
              subject: session.subject,
              status: AttendanceStatus.notMarked,
              updatedAt: now,
            ),
          );

          if (existing.status == AttendanceStatus.notMarked) {
            final missedTz = tz.TZDateTime(
              tz.local,
              targetDate.year,
              targetDate.month,
              targetDate.day,
              session.endHour,
              session.endMinute,
            ).add(Duration(minutes: settings.missedReminderMinutesAfter));

            if (missedTz.isAfter(nowTz)) {
              await _scheduleSafe(
                id: _stableId('missed|${session.id}|$dateStr'),
                title: 'Class Completed: Attendance Check',
                body:
                    'Did you attend ${session.subject} at ${session.startTimeFormatted}? Tap to log your status.',
                scheduledDate: missedTz,
                details: _missedDetails,
                preferredMode: preferredMode,
              );
            }
          }
        }
      }
    }
  }

  Future<void> _scheduleSafe({
    required int id,
    required String title,
    required String body,
    required tz.TZDateTime scheduledDate,
    required NotificationDetails details,
    required AndroidScheduleMode preferredMode,
  }) async {
    try {
      await _plugin.zonedSchedule(
        id: id,
        title: title,
        body: body,
        scheduledDate: scheduledDate,
        notificationDetails: details,
        androidScheduleMode: preferredMode,
      );
    } on PlatformException {
      if (preferredMode == AndroidScheduleMode.exactAllowWhileIdle) {
        try {
          await _plugin.zonedSchedule(
            id: id,
            title: title,
            body: body,
            scheduledDate: scheduledDate,
            notificationDetails: details,
            androidScheduleMode: AndroidScheduleMode.inexactAllowWhileIdle,
          );
        } catch (_) {}
      }
    } catch (_) {}
  }

  int _stableId(String key) {
    int hash = 0x811c9dc5;
    for (int i = 0; i < key.length; i++) {
      hash ^= key.codeUnitAt(i);
      hash = (hash * 0x01000193) & 0x7fffffff;
    }
    return hash == 0 ? 1 : hash;
  }

  /// Computes reminders based on today's sessions, attendance status, and holidays
  void computeReminders({
    required List<ClassSession> todaySessions,
    required List<AttendanceRecord> todayRecords,
    required AppSettings settings,
    required List<Holiday> holidays,
    DateTime? simulatedNow,
  }) {
    _activeReminders.clear();

    final now = simulatedNow ?? DateTime.now();

    // Check if reminders should be paused
    final isHolidayToday = HolidayService.isHoliday(
      date: now,
      settings: settings,
      holidays: holidays,
    );

    if (settings.pauseRemindersOnHolidays && isHolidayToday) {
      // Reminders are automatically paused during holidays/breaks
      return;
    }

    final dateStr = DateFormat('yyyy-MM-dd').format(now);

    for (final session in todaySessions) {
      // 1. Class Start Reminder
      if (settings.enableClassReminder) {
        final startDateTime = DateTime(
          now.year,
          now.month,
          now.day,
          session.startHour,
          session.startMinute,
        );

        final reminderTime = startDateTime.subtract(
          Duration(minutes: settings.classReminderLeadMinutes),
        );

        final leadText = settings.classReminderLeadMinutes == 0
            ? 'starts now'
            : 'starts in ${settings.classReminderLeadMinutes} minutes';

        _activeReminders.add(
          ScheduledReminder(
            id: 'reminder_start_${session.id}',
            title: 'Upcoming Class: ${session.subject}',
            body:
                '${session.subject} in ${session.room.isNotEmpty ? session.room : "assigned hall"} $leadText (${session.startTimeFormatted}).',
            scheduledTime: reminderTime,
            type: 'class_start',
          ),
        );
      }

      // 2. Missed Log Reminder
      if (settings.enableMissedClassReminder) {
        final endDateTime = DateTime(
          now.year,
          now.month,
          now.day,
          session.endHour,
          session.endMinute,
        );

        final missedCheckTime = endDateTime.add(
          Duration(minutes: settings.missedReminderMinutesAfter),
        );

        final existingRecord = todayRecords.firstWhere(
          (r) => r.classSessionId == session.id && r.date == dateStr,
          orElse: () => AttendanceRecord(
            id: '',
            timetableId: '',
            classSessionId: session.id,
            date: dateStr,
            subject: session.subject,
            status: AttendanceStatus.notMarked,
            updatedAt: now,
          ),
        );

        if (existingRecord.status == AttendanceStatus.notMarked) {
          _activeReminders.add(
            ScheduledReminder(
              id: 'reminder_missed_${session.id}',
              title: 'Class Completed: Attendance Check',
              body:
                  'Did you attend ${session.subject} at ${session.startTimeFormatted}? Tap to log your status.',
              scheduledTime: missedCheckTime,
              type: 'missed_mark',
            ),
          );
        }
      }
    }
  }

  /// Finds any active notifications that should fire right now
  List<ScheduledReminder> getPendingAlerts(DateTime now) {
    return _activeReminders.where((r) {
      final diff = r.scheduledTime.difference(now).inMinutes;
      return diff >= -15 && diff <= 5;
    }).toList();
  }
}
