import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../providers/attendance_provider.dart';
import '../../../providers/settings_provider.dart';
import '../../../providers/timetable_provider.dart';
import '../../../services/notification_service.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class NotificationsSettingsScreen extends StatefulWidget {
  const NotificationsSettingsScreen({super.key});

  @override
  State<NotificationsSettingsScreen> createState() =>
      _NotificationsSettingsScreenState();
}

class _NotificationsSettingsScreenState
    extends State<NotificationsSettingsScreen> with WidgetsBindingObserver {
  NotificationPermissionStatus _permStatus = const NotificationPermissionStatus(
    isSupported: false,
    notificationsGranted: false,
    exactAlarmsGranted: false,
  );
  bool _permLoaded = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshPermissions();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshPermissions();
    }
  }

  Future<void> _refreshPermissions() async {
    final status = await NotificationService.instance.getPermissionStatus();
    if (!mounted) return;
    setState(() {
      _permStatus = status;
      _permLoaded = true;
    });
  }

  Future<void> _resyncIfAvailable() async {
    try {
      final settings = context.read<SettingsProvider>().settings;
      final timetable = context.read<TimetableProvider>().activeTimetable;
      final attendance = context.read<AttendanceProvider>();
      await NotificationService.instance.syncReminders(
        activeTimetable: timetable,
        records: attendance.records,
        settings: settings,
        holidays: attendance.holidays,
      );
    } catch (_) {
      // Optional providers may be absent in isolated widget tests.
    }
  }

  Future<void> _handleGrantPermission({bool requestExactAlarms = true}) async {
    final granted = await NotificationService.instance.requestPermissions(
      requestExactAlarms: requestExactAlarms,
    );
    await _refreshPermissions();
    await _resyncIfAvailable();
    if (!mounted) return;
    if (!granted) {
      ScaffoldMessenger.of(context)
        ..clearSnackBars()
        ..showSnackBar(
          const SnackBar(
            content: Text(
              'Notification permission is disabled. Enable notifications in system settings to receive reminders.',
            ),
          ),
        );
    }
  }

  Future<void> _toggleClassReminder(SettingsProvider settings, bool val) async {
    await settings.setClassReminder(
      enabled: val,
      leadMinutes: settings.classReminderLeadMinutes,
    );
    if (val) {
      await _handleGrantPermission();
    } else {
      await _resyncIfAvailable();
    }
  }

  Future<void> _toggleMissedReminder(SettingsProvider settings, bool val) async {
    await settings.setMissedClassReminder(
      enabled: val,
      minutesAfter: settings.missedReminderMinutesAfter,
    );
    if (val) {
      await _handleGrantPermission();
    } else {
      await _resyncIfAvailable();
    }
  }

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final showMissingPermBanner =
        _permLoaded && !_permStatus.notificationsGranted;
    final showExactAlarmBanner = _permLoaded &&
        _permStatus.isSupported &&
        _permStatus.notificationsGranted &&
        !_permStatus.exactAlarmsGranted;

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Notifications & Reminders',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
        children: [
          if (showMissingPermBanner) ...[
            ClaudeCard(
              padding: const EdgeInsets.all(16),
              borderColor: palette.holiday.withOpacity(0.55),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Container(
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(
                      color: palette.holiday.withOpacity(0.14),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Icon(
                      Icons.notifications_off_outlined,
                      color: palette.holiday,
                      size: 22,
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text(
                          'Notification Permission Required',
                          style: TextStyle(
                            fontFamily: 'Lexend',
                            fontWeight: FontWeight.w700,
                            fontSize: 14,
                          ),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          'Grant Android notification access so class start alerts and missed attendance prompts can appear.',
                          style: TextStyle(
                            fontSize: 12,
                            color: palette.textSecondary,
                          ),
                        ),
                        const SizedBox(height: 10),
                        ElevatedButton.icon(
                          style: ElevatedButton.styleFrom(
                            backgroundColor: primary,
                            foregroundColor: palette.onAccent,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 14,
                              vertical: 8,
                            ),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12),
                            ),
                          ),
                          icon: const Icon(Icons.notifications_active_outlined, size: 16),
                          label: const Text(
                            'Grant Permission',
                            style: TextStyle(fontSize: 12.5, fontWeight: FontWeight.w700),
                          ),
                          onPressed: _handleGrantPermission,
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 14),
          ] else if (showExactAlarmBanner) ...[
            ClaudeCard(
              padding: const EdgeInsets.all(14),
              borderColor: primary.withOpacity(0.35),
              child: Row(
                children: [
                  Icon(Icons.schedule_outlined, color: primary, size: 22),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Text(
                      'Exact alarms are off; reminders use battery-friendly timing. Enable Alarms & Reminders for exact timing.',
                      style: TextStyle(
                        fontSize: 12,
                        color: palette.textSecondary,
                      ),
                    ),
                  ),
                  TextButton(
                    onPressed: () => _handleGrantPermission(requestExactAlarms: true),
                    child: const Text('Allow'),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 14),
          ],

          ClaudeCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Class Start Reminder
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Class Start Reminders',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Notify before scheduled class start time',
                    style: TextStyle(
                      fontSize: 11,
                      color: palette.textMuted,
                    ),
                  ),
                  value: settings.enableClassReminder,
                  onChanged: (val) => _toggleClassReminder(settings, val),
                ),
                if (settings.enableClassReminder) ...[
                  const SizedBox(height: 8),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      const Text(
                        'Reminder Time:',
                        style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                      ),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                        decoration: BoxDecoration(
                          color: primary.withOpacity(0.12),
                          borderRadius: BorderRadius.circular(8),
                          border: Border.all(color: primary.withOpacity(0.3)),
                        ),
                        child: Text(
                          settings.classReminderLeadMinutes == 0
                              ? 'At class start'
                              : '${settings.classReminderLeadMinutes} mins before',
                          style: TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w700,
                            color: primary,
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [0, 5, 30].map((m) {
                      final isSel = settings.classReminderLeadMinutes == m;
                      final label = m == 0 ? 'At start' : '${m}m early';
                      return ChoiceChip(
                        showCheckmark: false,
                        label: Text(label),
                        selected: isSel,
                        selectedColor: primary,
                        side: BorderSide(
                          color: isSel ? primary : palette.border,
                          width: 1,
                        ),
                        labelStyle: TextStyle(
                          fontSize: 12,
                          fontWeight: isSel ? FontWeight.w700 : FontWeight.w500,
                          color: isSel ? palette.onAccent : palette.textPrimary,
                        ),
                        onSelected: (val) async {
                          if (val) {
                            await settings.setClassReminder(
                              enabled: true,
                              leadMinutes: m,
                            );
                            await _resyncIfAvailable();
                          }
                        },
                      );
                    }).toList(),
                  ),
                  const SizedBox(height: 10),
                  Align(
                    alignment: Alignment.centerLeft,
                    child: OutlinedButton.icon(
                      style: OutlinedButton.styleFrom(
                        visualDensity: VisualDensity.compact,
                        side: BorderSide(color: palette.border),
                        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                      ),
                      icon: const Icon(Icons.tune_rounded, size: 14),
                      label: const Text('Custom minutes', style: TextStyle(fontSize: 12)),
                      onPressed: () => _showExactMinutesDialog(context, settings),
                    ),
                  ),
                  const SizedBox(height: 8),
                ],
                const Divider(),
                const SizedBox(height: 10),

                // Missed Log Reminder
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Missed Attendance Prompt',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'e.g. "Did you attend Physics at 10:00 AM?" if left unmarked',
                    style: TextStyle(
                      fontSize: 11,
                      color: palette.textMuted,
                    ),
                  ),
                  value: settings.enableMissedClassReminder,
                  onChanged: (val) => _toggleMissedReminder(settings, val),
                ),
                const Divider(),
                const SizedBox(height: 10),

                // Pause on Holidays
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Pause Reminders on Holidays & Breaks',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Automatically silences class reminders on weekly off days and public breaks',
                    style: TextStyle(
                      fontSize: 11,
                      color: palette.textMuted,
                    ),
                  ),
                  value: settings.pauseRemindersOnHolidays,
                  onChanged: (val) async {
                    await settings.setPauseRemindersOnHolidays(val);
                    await _resyncIfAvailable();
                  },
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  void _showExactMinutesDialog(BuildContext context, SettingsProvider settings) {
    showDialog<void>(
      context: context,
      builder: (_) => _CustomReminderMinutesDialog(
        settings: settings,
        onSaved: _resyncIfAvailable,
      ),
    );
  }
}

class _CustomReminderMinutesDialog extends StatefulWidget {
  final SettingsProvider settings;
  final Future<void> Function() onSaved;

  const _CustomReminderMinutesDialog({
    required this.settings,
    required this.onSaved,
  });

  @override
  State<_CustomReminderMinutesDialog> createState() =>
      _CustomReminderMinutesDialogState();
}

class _CustomReminderMinutesDialogState
    extends State<_CustomReminderMinutesDialog> {
  late final TextEditingController _controller;

  @override
  void initState() {
    super.initState();
    _controller = TextEditingController(
      text: '${widget.settings.classReminderLeadMinutes}',
    );
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    return AlertDialog(
      title: const Text(
        'Custom Reminder Time',
        style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
      ),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            'Enter how many minutes before class start time you want the notification to alert you (0 - 120 minutes):',
            style: TextStyle(
              fontSize: 13,
              color: palette.textSecondary,
            ),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _controller,
            keyboardType: TextInputType.number,
            autofocus: true,
            decoration: InputDecoration(
              labelText: 'Minutes before class',
              hintText: 'e.g. 20',
              suffixText: 'mins',
              border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
            ),
          ),
        ],
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('Cancel'),
        ),
        ElevatedButton(
          style: ElevatedButton.styleFrom(
            backgroundColor: primary,
            foregroundColor: palette.onAccent,
          ),
          onPressed: () async {
            final val = int.tryParse(_controller.text.trim());
            if (val != null && val >= 0 && val <= 180) {
              await widget.settings.setClassReminder(
                enabled: true,
                leadMinutes: val,
              );
              await widget.onSaved();
              if (context.mounted) Navigator.of(context).pop();
            } else {
              ScaffoldMessenger.of(context).showSnackBar(
                const SnackBar(
                  content: Text('Please enter a valid number between 0 and 180 minutes'),
                ),
              );
            }
          },
          child: const Text('Save'),
        ),
      ],
    );
  }
}
