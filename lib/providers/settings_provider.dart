import 'package:flutter/material.dart';
import '../models/app_settings.dart';
import '../services/app_icon_service.dart';
import '../services/storage_service.dart';

class SettingsProvider extends ChangeNotifier {
  final StorageService _storageService;
  late AppSettings _settings;

  SettingsProvider(this._storageService) {
    _settings = _storageService.loadSettings();
  }

  AppSettings get settings => _settings;

  ThemeMode get themeMode => _settings.themeMode;
  AppColorOption get activeColor => _settings.activeColor;
  AppColorOption get appIconColor => _settings.appIconColor;
  Set<int> get weeklyHolidays => _settings.weeklyHolidays;
  double get minimumAttendance => _settings.minimumAttendance;
  double get targetAttendance => _settings.targetAttendance;
  double get lateAttendanceWeight => _settings.lateAttendanceWeight;
  bool get showBunkPredictor => _settings.showBunkPredictor;
  bool get enableClassReminder => _settings.enableClassReminder;
  int get classReminderLeadMinutes => _settings.classReminderLeadMinutes;
  bool get enableMissedClassReminder => _settings.enableMissedClassReminder;
  int get missedReminderMinutesAfter => _settings.missedReminderMinutesAfter;
  bool get pauseRemindersOnHolidays => _settings.pauseRemindersOnHolidays;
  bool get grantAttendanceOnHolidays => _settings.grantAttendanceOnHolidays;
  Map<String, bool> get holidayAttendanceOverrides => _settings.holidayAttendanceOverrides;
  bool get hideNavBarLabels => _settings.hideNavBarLabels;
  bool get usePointsSystem => _settings.usePointsSystem;
  bool get showAttendanceHeatmap => _settings.showAttendanceHeatmap;
  bool get amoledMode => _settings.amoledMode;
  bool get focusMode => _settings.focusMode;
  String? get activeTimetableId => _settings.activeTimetableId;

  Future<void> updateSettings(AppSettings newSettings) async {
    final previousIcon = _settings.appIconColor;
    _settings = newSettings;
    notifyListeners();
    await _storageService.saveSettings(_settings);
    if (previousIcon != newSettings.appIconColor) {
      await AppIconService.setAppIcon(newSettings.appIconColor);
    }
  }

  Future<void> setThemeMode(ThemeMode mode) async {
    await updateSettings(_settings.copyWith(themeMode: mode));
  }

  Future<void> setThemeSelection({
    required ThemeMode themeMode,
    required bool amoledMode,
  }) async {
    await updateSettings(
      _settings.copyWith(
        themeMode: themeMode,
        amoledMode: themeMode == ThemeMode.dark ? amoledMode : false,
      ),
    );
  }

  Future<void> setActiveColor(AppColorOption color) async {
    await updateSettings(_settings.copyWith(activeColor: color));
  }

  Future<void> setAppIconColor(AppColorOption color) async {
    _settings = _settings.copyWith(appIconColor: color);
    notifyListeners();
    await _storageService.saveSettings(_settings);
    await AppIconService.setAppIcon(color);
  }

  /// Toggles a day of the week (1=Mon ... 7=Sun) as a weekly holiday.
  /// Allows unmarking Sunday (7) and natively marking Saturday (6) or any other day.
  Future<void> toggleWeeklyHoliday(int dayOfWeek) async {
    final updated = Set<int>.from(_settings.weeklyHolidays);
    if (updated.contains(dayOfWeek)) {
      updated.remove(dayOfWeek);
    } else {
      updated.add(dayOfWeek);
    }
    await updateSettings(_settings.copyWith(weeklyHolidays: updated));
  }

  Future<void> setMinimumAttendance(double value) async {
    await updateSettings(_settings.copyWith(minimumAttendance: value));
  }

  Future<void> setTargetAttendance(double value) async {
    await updateSettings(_settings.copyWith(targetAttendance: value));
  }

  Future<void> setLateAttendanceWeight(double weight) async {
    await updateSettings(_settings.copyWith(lateAttendanceWeight: weight));
  }

  Future<void> setShowBunkPredictor(bool show) async {
    await updateSettings(_settings.copyWith(showBunkPredictor: show));
  }

  Future<void> setClassReminder({
    required bool enabled,
    required int leadMinutes,
  }) async {
    await updateSettings(_settings.copyWith(
      enableClassReminder: enabled,
      classReminderLeadMinutes: leadMinutes,
    ));
  }

  Future<void> setMissedClassReminder({
    required bool enabled,
    required int minutesAfter,
  }) async {
    await updateSettings(_settings.copyWith(
      enableMissedClassReminder: enabled,
      missedReminderMinutesAfter: minutesAfter,
    ));
  }

  Future<void> setPauseRemindersOnHolidays(bool pause) async {
    await updateSettings(_settings.copyWith(pauseRemindersOnHolidays: pause));
  }

  Future<void> setGrantAttendanceOnHolidays(bool grant) async {
    await updateSettings(_settings.copyWith(grantAttendanceOnHolidays: grant));
  }

  Future<void> setHolidayAttendanceOverride(String dateStr, bool? grant) async {
    final updated = Map<String, bool>.from(_settings.holidayAttendanceOverrides);
    if (grant == null) {
      updated.remove(dateStr);
    } else {
      updated[dateStr] = grant;
    }
    await updateSettings(_settings.copyWith(holidayAttendanceOverrides: updated));
  }

  Future<void> setHideNavBarLabels(bool hide) async {
    await updateSettings(_settings.copyWith(hideNavBarLabels: hide));
  }

  Future<void> setUsePointsSystem(bool usePoints) async {
    await updateSettings(_settings.copyWith(usePointsSystem: usePoints));
  }

  Future<void> setShowAttendanceHeatmap(bool show) async {
    await updateSettings(_settings.copyWith(showAttendanceHeatmap: show));
  }

  Future<void> setAmoledMode(bool enabled) async {
    await updateSettings(_settings.copyWith(amoledMode: enabled));
  }

  Future<void> setFocusMode(bool enabled) async {
    await updateSettings(_settings.copyWith(focusMode: enabled));
  }

  Future<void> setActiveTimetableId(String? id) async {
    if (id == null) {
      await updateSettings(_settings.copyWith(clearActiveTimetable: true));
    } else {
      await updateSettings(_settings.copyWith(activeTimetableId: id));
    }
  }
}
