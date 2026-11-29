import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:intl/intl.dart';
import '../../providers/attendance_provider.dart';
import '../../providers/catalog_provider.dart';
import '../../providers/timetable_provider.dart';
import '../../providers/settings_provider.dart';
import '../../models/attendance_record.dart';
import '../../models/class_session.dart';
import '../../models/absence_reason.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/catalog_icons.dart';
import '../../widgets/claude_card.dart';
import '../../widgets/gradient_app_bar.dart';
import '../../widgets/holiday_banner.dart';
import 'log_edit_dialog.dart';

class DailyAttendanceScreen extends StatefulWidget {
  const DailyAttendanceScreen({super.key});

  @override
  State<DailyAttendanceScreen> createState() => _DailyAttendanceScreenState();
}

class _DailyAttendanceScreenState extends State<DailyAttendanceScreen> {
  DateTime _selectedDate = DateTime.now();

  void _changeDate(int dayDelta) {
    setState(() {
      _selectedDate = _selectedDate.add(Duration(days: dayDelta));
    });
  }

  void _pickDate(BuildContext context) async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _selectedDate,
      firstDate: DateTime(2020),
      lastDate: DateTime(2035),
    );
    if (picked != null) {
      setState(() => _selectedDate = picked);
    }
  }

  @override
  Widget build(BuildContext context) {
    final attendance = context.watch<AttendanceProvider>();
    final timetable = context.watch<TimetableProvider>();
    final settings = context.watch<SettingsProvider>();

    final palette = AppPalette.of(context);
    final primary = palette.accent;

    final activeTimetable = timetable.activeTimetable;
    final isHoliday = attendance.isHolidayOnDate(_selectedDate, settings.settings);
    final holidayTitle = attendance.getHolidayTitle(_selectedDate, settings.settings);
    final isWeekly = settings.weeklyHolidays.contains(_selectedDate.weekday);
    final grantHolidayAttendance = isHoliday
        ? attendance.shouldGrantHolidayAttendance(_selectedDate, settings.settings)
        : false;
    final selectedDateStr = AttendanceProvider.formatDate(_selectedDate);

    final daySessions = activeTimetable != null
        ? timetable.getSessionsForDay(_selectedDate.weekday)
        : <ClassSession>[];

    final isToday = DateUtils.isSameDay(_selectedDate, DateTime.now());

    return Scaffold(
      appBar: GradientAppBar(
        title: const Text(
          'Daily Attendance',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        actions: [
          // Mark Day as Holiday
          IconButton(
            tooltip: isHoliday ? 'Edit or Unmark Holiday' : 'Mark as Holiday',
            icon: Icon(
              isHoliday ? Icons.beach_access : Icons.beach_access_outlined,
              color: isHoliday ? palette.holiday : null,
            ),
            onPressed: () => _showHolidayDialog(
              context,
              attendance,
              settings,
              isHoliday,
              holidayTitle,
              grantHolidayAttendance,
            ),
          ),
        ],
      ),
      body: Column(
        children: [
          // Date Navigator Bar with subtle hairline separation below
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 10),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                IconButton(
                  icon: const Icon(Icons.chevron_left_rounded),
                  tooltip: 'Previous Day',
                  onPressed: () => _changeDate(-1),
                ),
                GestureDetector(
                  onTap: () => _pickDate(context),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.center,
                    children: [
                      Row(
                        mainAxisSize: MainAxisSize.min,
                        crossAxisAlignment: CrossAxisAlignment.center,
                        children: [
                          Text(
                            isToday
                                ? 'Today, '
                                : (DateUtils.isSameDay(_selectedDate, DateTime.now().subtract(const Duration(days: 1)))
                                    ? 'Yesterday, '
                                    : (DateUtils.isSameDay(_selectedDate, DateTime.now().add(const Duration(days: 1)))
                                        ? 'Tomorrow, '
                                        : '')),
                            style: TextStyle(
                              fontFamily: 'Lexend',
                              fontSize: 16,
                              fontWeight: FontWeight.w700,
                              color: primary,
                            ),
                          ),
                          Text(
                            DateFormat('EEEE').format(_selectedDate),
                            style: const TextStyle(
                              fontFamily: 'Lexend',
                              fontSize: 16,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                          const SizedBox(width: 6),
                          Icon(Icons.calendar_today_outlined, size: 16, color: primary),
                        ],
                      ),
                      const SizedBox(height: 2),
                      Text(
                        DateFormat('MMMM d, yyyy').format(_selectedDate),
                        style: TextStyle(
                          fontSize: 12,
                          color: palette.textSecondary,
                        ),
                      ),
                    ],
                  ),
                ),
                IconButton(
                  icon: const Icon(Icons.chevron_right_rounded),
                  tooltip: 'Next Day',
                  onPressed: () => _changeDate(1),
                ),
              ],
            ),
          ),
          Container(
            height: 1,
            width: double.infinity,
            color: palette.border.withOpacity(0.55),
          ),

          // Scrollable Daily Body
          Expanded(
            child: ListView(
              padding: const EdgeInsets.fromLTRB(16, 16, 16, 104),
              children: [
                // 1. Holiday Notification Banner
                // "In the attendance section when scrolling through the days Notify the user that today is a holiday rather than just 'no classes today'."
                if (isHoliday) ...[
                  HolidayBanner(
                    holidayTitle: holidayTitle ?? 'Holiday',
                    isWeekly: isWeekly,
                    grantAttendance: grantHolidayAttendance,
                    onToggleGrantAttendance: (val) async {
                      await settings.setHolidayAttendanceOverride(selectedDateStr, val);
                      await attendance.setHolidayGrantFlag(_selectedDate, val);
                    },
                    onToggleHoliday: () => _showHolidayDialog(
                      context,
                      attendance,
                      settings,
                      isHoliday,
                      holidayTitle,
                      grantHolidayAttendance,
                    ),
                  ),
                  const SizedBox(height: 16),
                ],

                // 2. Class List for this day
                if (daySessions.isEmpty) ...[
                  if (!isHoliday)
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 40),
                      child: Center(
                        child: Column(
                          children: [
                            Icon(
                              Icons.calendar_today_outlined,
                              size: 48,
                              color: palette.textMuted,
                            ),
                            const SizedBox(height: 12),
                            const Text(
                              'No classes scheduled for this day',
                              style: TextStyle(fontFamily: 'Lexend', fontSize: 16, fontWeight: FontWeight.w700),
                            ),
                            const SizedBox(height: 4),
                            Text(
                              'You can add classes to your routine in the Timetable tab.',
                              style: TextStyle(
                                fontSize: 12,
                                color: palette.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                ] else ...[
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Flexible(
                        child: Text(
                          'Classes Scheduled (${daySessions.length})',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w700,
                            letterSpacing: 0.2,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Flexible(
                        child: Text(
                          isHoliday ? 'Holiday mode' : 'Tap a status to mark',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          textAlign: TextAlign.end,
                          style: TextStyle(
                            fontSize: 11,
                            color: palette.textMuted,
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),

                  // Session Cards
                  ...daySessions.map((session) {
                    final record = attendance.getRecordForSession(
                      timetableId: activeTimetable?.id ?? '',
                      session: session,
                      date: _selectedDate,
                      defaultLateWeight: settings.lateAttendanceWeight,
                    );

                    return Padding(
                      padding: const EdgeInsets.only(bottom: 12),
                      child: _buildSessionCard(
                        context,
                        session,
                        record,
                        attendance,
                        settings,
                        activeTimetable?.id ?? '',
                      ),
                    );
                  }),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildSessionCard(
    BuildContext context,
    ClassSession session,
    AttendanceRecord record,
    AttendanceProvider attendance,
    SettingsProvider settings,
    String timetableId,
  ) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final catalog = context.watch<CatalogProvider>();
    final resolvedSubjectName = catalog
            .findSubject(
              subjectId: session.subjectId,
              subjectName: session.subject,
            )
            ?.name ??
        session.subject;

    return ClaudeCard(
      padding: const EdgeInsets.all(16),
      onTap: () => _openDetailedEditDialog(context, session, record, attendance, settings, timetableId),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Header: Subject icon, Subject/Time/Points, and right-aligned Teacher
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              SessionSubjectAvatar(session: session, size: 40),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      resolvedSubjectName,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontFamily: 'Lexend',
                        fontSize: 15.5,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    const SizedBox(height: 3),
                    SessionTimeRoomRow(session: session, fontSize: 12),
                    if (settings.usePointsSystem) ...[
                      const SizedBox(height: 6),
                      InkWell(
                        onTap: () => _openDetailedEditDialog(context, session, record, attendance, settings, timetableId),
                        borderRadius: BorderRadius.circular(12),
                        child: Container(
                          padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                          decoration: BoxDecoration(
                            color: palette.surfaceSubtle,
                            borderRadius: BorderRadius.circular(12),
                            border: Border.all(color: palette.border),
                          ),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Text(
                                '${record.points.toStringAsFixed(0)} pt${record.points > 1 ? "s" : ""}',
                                style: TextStyle(
                                  fontSize: 11,
                                  fontWeight: FontWeight.w700,
                                  color: primary,
                                ),
                              ),
                              const SizedBox(width: 2),
                              const Icon(Icons.arrow_drop_down, size: 14),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(width: 10),
              SessionTeacherBadge(session: session),
            ],
          ),
          const SizedBox(height: 14),

          // Attendance Quick Action Buttons: Present, Late, Absent
          Row(
            children: [
              _buildQuickStatusButton(
                label: 'Present',
                isSelected: record.status == AttendanceStatus.present,
                color: palette.present,
                icon: Icons.check_circle_outline,
                onTap: () {
                  attendance.setAttendance(
                    timetableId: timetableId,
                    session: session,
                    date: _selectedDate,
                    status: AttendanceStatus.present,
                    points: record.points,
                    lateWeight: settings.lateAttendanceWeight,
                    note: record.note,
                  );
                },
              ),
              const SizedBox(width: 8),
              if (settings.usePointsSystem) ...[
                _buildQuickStatusButton(
                  label: 'Late',
                  isSelected: record.status == AttendanceStatus.late,
                  color: palette.late,
                  icon: Icons.access_time,
                  onTap: () {
                    attendance.setAttendance(
                      timetableId: timetableId,
                      session: session,
                      date: _selectedDate,
                      status: AttendanceStatus.late,
                      points: record.points,
                      lateWeight: settings.lateAttendanceWeight,
                      note: record.note,
                    );
                  },
                ),
                const SizedBox(width: 8),
              ],
              _buildQuickStatusButton(
                label: 'Absent',
                isSelected: record.status == AttendanceStatus.absent,
                color: palette.absent,
                icon: Icons.highlight_off,
                onTap: () {
                  // If tapping absent, prompt or log absent with reason option
                  attendance.setAttendance(
                    timetableId: timetableId,
                    session: session,
                    date: _selectedDate,
                    status: AttendanceStatus.absent,
                    points: record.points,
                    lateWeight: settings.lateAttendanceWeight,
                    absenceReason: record.absenceReason ?? AbsenceReason.personal,
                    note: record.note,
                  );
                },
              ),
            ],
          ),

          // Note & Absence Reason preview if recorded
          if (record.absenceReason != null || record.note.isNotEmpty) ...[
            const SizedBox(height: 10),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
              decoration: BoxDecoration(
                color: palette.surfaceSubtle,
                borderRadius: BorderRadius.circular(10),
              ),
              child: Row(
                children: [
                  if (record.absenceReason != null) ...[
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                      decoration: BoxDecoration(
                        color: palette.absent.withOpacity(0.12),
                        borderRadius: BorderRadius.circular(6),
                      ),
                      child: Text(
                        record.absenceReason!.label,
                        style: TextStyle(
                          fontSize: 10,
                          color: palette.absent,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                  ],
                  if (record.note.isNotEmpty)
                    Expanded(
                      child: Text(
                        'Note: "${record.note}"',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(
                          fontSize: 12,
                          fontStyle: FontStyle.italic,
                          color: palette.textSecondary,
                        ),
                      ),
                    ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildQuickStatusButton({
    required String label,
    required bool isSelected,
    required Color color,
    required IconData icon,
    required VoidCallback onTap,
  }) {
    final palette = AppPalette.of(context);

    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(10),
        child: AnimatedContainer(
          duration: palette.animDuration(const Duration(milliseconds: 150)),
          padding: const EdgeInsets.symmetric(vertical: 8),
          decoration: BoxDecoration(
            color: isSelected
                ? color.withOpacity(0.2)
                : palette.surfaceSubtle,
            borderRadius: BorderRadius.circular(10),
            border: Border.all(
              color: isSelected ? color : palette.border,
              width: isSelected ? 1.5 : 1,
            ),
          ),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(
                icon,
                size: 14,
                color: isSelected ? color : palette.textMuted,
              ),
              const SizedBox(width: 3),
              Flexible(
                child: Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 11.5,
                    fontWeight: isSelected ? FontWeight.w800 : FontWeight.w600,
                    color: isSelected ? color : palette.textPrimary,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _openDetailedEditDialog(
    BuildContext context,
    ClassSession session,
    AttendanceRecord record,
    AttendanceProvider attendance,
    SettingsProvider settings,
    String timetableId,
  ) {
    showDialog(
      context: context,
      builder: (_) => LogEditDialog(
        session: session,
        record: record,
        date: _selectedDate,
        defaultLateWeight: settings.lateAttendanceWeight,
        usePointsSystem: settings.usePointsSystem,
        onSave: ({required status, required points, required lateWeight, absenceReason, note}) {
          attendance.setAttendance(
            timetableId: timetableId,
            session: session,
            date: _selectedDate,
            status: status,
            points: points,
            lateWeight: lateWeight,
            absenceReason: absenceReason,
            note: note,
          );
        },
      ),
    );
  }

  void _showHolidayDialog(
    BuildContext context,
    AttendanceProvider attendance,
    SettingsProvider settings,
    bool isHoliday,
    String? holidayTitle,
    bool currentGrantAttendance,
  ) {
    showDialog<void>(
      context: context,
      builder: (_) => _HolidayEditorDialog(
        selectedDate: _selectedDate,
        attendance: attendance,
        settings: settings,
        isHoliday: isHoliday,
        holidayTitle: holidayTitle,
        currentGrantAttendance: currentGrantAttendance,
      ),
    );
  }
}

class _HolidayEditorDialog extends StatefulWidget {
  final DateTime selectedDate;
  final AttendanceProvider attendance;
  final SettingsProvider settings;
  final bool isHoliday;
  final String? holidayTitle;
  final bool currentGrantAttendance;

  const _HolidayEditorDialog({
    required this.selectedDate,
    required this.attendance,
    required this.settings,
    required this.isHoliday,
    required this.holidayTitle,
    required this.currentGrantAttendance,
  });

  @override
  State<_HolidayEditorDialog> createState() => _HolidayEditorDialogState();
}

class _HolidayEditorDialogState extends State<_HolidayEditorDialog> {
  late final TextEditingController _titleController;
  late final bool _hasHolidayEntry;
  late bool _grantForHoliday;

  @override
  void initState() {
    super.initState();
    final dateKey = AttendanceProvider.formatDate(widget.selectedDate);
    _hasHolidayEntry = widget.attendance.holidays.any((h) => h.date == dateKey);
    _titleController = TextEditingController(
      text: _hasHolidayEntry ? (widget.holidayTitle ?? '') : '',
    );
    _grantForHoliday = widget.isHoliday
        ? widget.currentGrantAttendance
        : widget.settings.grantAttendanceOnHolidays;
  }

  @override
  void dispose() {
    _titleController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final dateKey = AttendanceProvider.formatDate(widget.selectedDate);
    final displayDate = DateFormat('EEE, MMM d, yyyy').format(widget.selectedDate);

    return AlertDialog(
      title: Text(
        _hasHolidayEntry ? 'Edit or Remove Holiday' : 'Mark Date as Holiday',
        style: const TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
      ),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text('Date: $displayDate', style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
          const SizedBox(height: 12),
          TextField(
            controller: _titleController,
            decoration: const InputDecoration(
              labelText: 'Holiday Title',
              hintText: 'e.g. Sports Day, College Fest, Sick Leave',
            ),
          ),
          const SizedBox(height: 12),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text(
              'Grant attendance for this holiday',
              style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
            ),
            subtitle: const Text(
              'Count scheduled classes as Present instead of excluding this day',
              style: TextStyle(fontSize: 11),
            ),
            value: _grantForHoliday,
            onChanged: (val) => setState(() => _grantForHoliday = val),
          ),
        ],
      ),
      actions: [
        if (_hasHolidayEntry)
          TextButton(
            style: TextButton.styleFrom(
              foregroundColor: AppPalette.of(context).alert,
            ),
            onPressed: () async {
              await widget.attendance.toggleHoliday(widget.selectedDate);
              await widget.settings.setHolidayAttendanceOverride(dateKey, null);
              if (mounted) Navigator.of(context).pop();
            },
            child: const Text('Unmark Holiday'),
          ),
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('Cancel'),
        ),
        ElevatedButton(
          onPressed: () async {
            final title = _titleController.text.trim().isEmpty
                ? 'Holiday'
                : _titleController.text.trim();
            await widget.attendance.setCustomHoliday(
              widget.selectedDate,
              title: title,
              grantAttendance: _grantForHoliday,
              updateGrantAttendance: true,
            );
            await widget.settings.setHolidayAttendanceOverride(dateKey, _grantForHoliday);
            if (mounted) Navigator.of(context).pop();
          },
          child: Text(_hasHolidayEntry ? 'Update' : 'Mark Holiday'),
        ),
      ],
    );
  }
}
