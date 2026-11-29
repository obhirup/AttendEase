import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:intl/intl.dart';
import '../../providers/attendance_provider.dart';
import '../../providers/timetable_provider.dart';
import '../../providers/settings_provider.dart';
import '../../models/attendance_record.dart';
import '../../models/class_session.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/attendance_heatmap.dart';
import '../../widgets/claude_card.dart';
import '../../widgets/claude_badge.dart';
import '../../widgets/gradient_app_bar.dart';
import 'log_edit_dialog.dart';

enum _HistoryViewMode { list, heatmap, calendar }

class PastEntriesScreen extends StatefulWidget {
  const PastEntriesScreen({super.key});

  @override
  State<PastEntriesScreen> createState() => _PastEntriesScreenState();
}

class _PastEntriesScreenState extends State<PastEntriesScreen> {
  _HistoryViewMode _viewMode = _HistoryViewMode.list;
  String _selectedSubjectFilter = 'All';
  AttendanceStatus? _selectedStatusFilter;
  DateTime _calendarMonth = DateTime.now();
  DateTime? _selectedCalendarDate;
  DateTime? _selectedHeatmapDate;

  @override
  Widget build(BuildContext context) {
    final attendance = context.watch<AttendanceProvider>();
    final timetable = context.watch<TimetableProvider>();
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);

    final allRecords = attendance.records.where((r) => r.isConducted).toList();
    // Sort descending by date
    allRecords.sort((a, b) => b.date.compareTo(a.date));

    final usePoints = settings.usePointsSystem;
    AttendanceStatus effectiveStatus(AttendanceRecord r) =>
        (!usePoints && r.status == AttendanceStatus.late) ? AttendanceStatus.present : r.status;

    final effectiveStatusFilter = (!usePoints && _selectedStatusFilter == AttendanceStatus.late)
        ? null
        : _selectedStatusFilter;

    // Filter by subject
    var filteredRecords = allRecords;
    if (_selectedSubjectFilter != 'All') {
      filteredRecords = filteredRecords.where((r) => r.subject == _selectedSubjectFilter).toList();
    }
    // Filter by status
    if (effectiveStatusFilter != null) {
      filteredRecords = filteredRecords
          .where((r) => effectiveStatus(r) == effectiveStatusFilter)
          .toList();
    }

    final uniqueSubjects = ['All', ...allRecords.map((r) => r.subject).toSet().toList()..sort()];
    final isCalendar = _viewMode == _HistoryViewMode.calendar;

    return Scaffold(
      appBar: GradientAppBar(
        title: const Text(
          'Attendance History',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        actions: [
          // Switch between List and Calendar View
          IconButton(
            tooltip: isCalendar ? 'Switch to List View' : 'Switch to Calendar View',
            icon: Icon(isCalendar ? Icons.view_list_rounded : Icons.calendar_month_rounded),
            onPressed: () {
              setState(() {
                _viewMode = isCalendar ? _HistoryViewMode.list : _HistoryViewMode.calendar;
              });
            },
          ),
        ],
      ),
      body: Column(
        children: [
          // Organized 2-row filter header with clean 1px bottom separation
          Container(
            width: double.infinity,
            padding: const EdgeInsets.fromLTRB(16, 14, 16, 12),
            decoration: BoxDecoration(
              border: Border(
                bottom: BorderSide(
                  color: palette.border.withOpacity(0.55),
                  width: 1,
                ),
              ),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                // Row 1: View Mode toggle on left + Subject Dropdown on right
                Row(
                  children: [
                    _buildViewModeChip(
                      mode: _HistoryViewMode.list,
                      icon: Icons.view_list_rounded,
                      label: 'List',
                      palette: palette,
                    ),
                    const SizedBox(width: 8),
                    _buildViewModeChip(
                      mode: _HistoryViewMode.heatmap,
                      icon: Icons.grid_view_rounded,
                      label: 'Heatmap',
                      palette: palette,
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Align(
                        alignment: Alignment.centerRight,
                        child: ConstrainedBox(
                          constraints: const BoxConstraints(maxWidth: 190),
                          child: Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 5,
                            ),
                            decoration: BoxDecoration(
                              color: palette.surface,
                              borderRadius: BorderRadius.circular(14),
                              border: Border.all(
                                color: palette.border,
                                width: 1,
                              ),
                            ),
                            child: DropdownButtonHideUnderline(
                              child: DropdownButton<String>(
                                value: uniqueSubjects.contains(_selectedSubjectFilter)
                                    ? _selectedSubjectFilter
                                    : 'All',
                                isDense: true,
                                isExpanded: true,
                                dropdownColor: palette.surface,
                                borderRadius: BorderRadius.circular(16),
                                icon: const Icon(
                                  Icons.keyboard_arrow_down_rounded,
                                  size: 18,
                                ),
                                style: TextStyle(
                                  fontSize: 12.5,
                                  fontWeight: FontWeight.w600,
                                  color: palette.textPrimary,
                                ),
                                items: uniqueSubjects.map((s) {
                                  return DropdownMenuItem(
                                    value: s,
                                    child: Text(
                                      s == 'All' ? 'All Subjects' : s,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                    ),
                                  );
                                }).toList(),
                                onChanged: (val) {
                                  if (val != null) {
                                    setState(() => _selectedSubjectFilter = val);
                                  }
                                },
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ],
                ),

                // Row 2: Status filter row in List mode
                if (_viewMode == _HistoryViewMode.list) ...[
                  const SizedBox(height: 10),
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        _buildStatusFilterChip(
                          label: 'All',
                          isSelected: effectiveStatusFilter == null,
                          palette: palette,
                          onSelected: (_) {
                            setState(() => _selectedStatusFilter = null);
                          },
                        ),
                        const SizedBox(width: 8),
                        ...[
                          AttendanceStatus.present,
                          if (usePoints) AttendanceStatus.late,
                          AttendanceStatus.absent,
                        ].map((st) {
                          final isSel = effectiveStatusFilter == st;
                          return Padding(
                            padding: const EdgeInsets.only(right: 8),
                            child: _buildStatusFilterChip(
                              label: st.label,
                              isSelected: isSel,
                              palette: palette,
                              onSelected: (selected) {
                                setState(() {
                                  _selectedStatusFilter = selected ? st : null;
                                });
                              },
                            ),
                          );
                        }),
                      ],
                    ),
                  ),
                ],
              ],
            ),
          ),

          // Content: Calendar, Heatmap, or List View
          Expanded(
            child: _buildActiveView(context, filteredRecords, attendance, timetable, settings),
          ),
        ],
      ),
    );
  }

  Widget _buildViewModeChip({
    required _HistoryViewMode mode,
    required IconData icon,
    required String label,
    required AppPalette palette,
  }) {
    final primary = palette.accent;
    final isSelected = _viewMode == mode;
    return ChoiceChip(
      showCheckmark: false,
      label: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            icon,
            size: 16,
            color: isSelected ? primary : palette.textSecondary,
          ),
          const SizedBox(width: 4),
          Text(label),
        ],
      ),
      selected: isSelected,
      selectedColor: primary.withOpacity(0.18),
      side: BorderSide(
        color: isSelected ? primary : palette.border,
      ),
      labelStyle: TextStyle(
        fontSize: 12.5,
        fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
        color: isSelected ? primary : palette.textPrimary,
      ),
      onSelected: (_) {
        setState(() => _viewMode = mode);
      },
    );
  }

  Widget _buildStatusFilterChip({
    required String label,
    required bool isSelected,
    required AppPalette palette,
    required ValueChanged<bool> onSelected,
  }) {
    final primary = palette.accent;
    return FilterChip(
      label: Text(label),
      showCheckmark: false,
      selected: isSelected,
      selectedColor: primary.withOpacity(0.18),
      side: BorderSide(
        color: isSelected ? primary : palette.border,
      ),
      labelStyle: TextStyle(
        fontSize: 12,
        fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
        color: isSelected ? primary : palette.textPrimary,
      ),
      onSelected: onSelected,
    );
  }

  Widget _buildActiveView(
    BuildContext context,
    List<AttendanceRecord> filteredRecords,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    switch (_viewMode) {
      case _HistoryViewMode.calendar:
        return _buildCalendarView(context, attendance, timetable, settings);
      case _HistoryViewMode.heatmap:
        return _buildHeatmapView(context, attendance, timetable, settings);
      case _HistoryViewMode.list:
        return _buildListView(context, filteredRecords, attendance, timetable, settings);
    }
  }

  Widget _buildHeatmapView(
    BuildContext context,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    final usePoints = settings.usePointsSystem;
    AttendanceStatus effectiveStatus(AttendanceRecord r) =>
        (!usePoints && r.status == AttendanceStatus.late) ? AttendanceStatus.present : r.status;
    final effectiveStatusFilter = (!usePoints && _selectedStatusFilter == AttendanceStatus.late)
        ? null
        : _selectedStatusFilter;

    var effectiveRecords = attendance.getEffectiveConductedRecords(
      settings: settings.settings,
      timetables: timetable.timetables,
    );
    if (_selectedSubjectFilter != 'All') {
      effectiveRecords =
          effectiveRecords.where((r) => r.subject == _selectedSubjectFilter).toList();
    }
    if (effectiveStatusFilter != null) {
      effectiveRecords = effectiveRecords
          .where((r) => effectiveStatus(r) == effectiveStatusFilter)
          .toList();
    }

    return SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          AttendanceHeatmap(
            records: effectiveRecords,
            usePointsSystem: settings.usePointsSystem,
            onDateSelected: (dt) => setState(() => _selectedHeatmapDate = dt),
          ),
          if (_selectedHeatmapDate != null) ...[
            const SizedBox(height: 16),
            Text(
              'Logs for ${DateFormat('EEE, MMM d, yyyy').format(_selectedHeatmapDate!)}',
              style: const TextStyle(
                fontFamily: 'Lexend',
                fontSize: 16,
                fontWeight: FontWeight.w700,
              ),
            ),
            const SizedBox(height: 8),
            _buildSelectedDateLogs(
              context,
              _selectedHeatmapDate!,
              attendance,
              timetable,
              settings,
            ),
          ],
        ],
      ),
    );
  }

  Widget _buildListView(
    BuildContext context,
    List<AttendanceRecord> records,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    final palette = AppPalette.of(context);

    if (records.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(Icons.history_toggle_off, size: 54, color: palette.textMuted),
              const SizedBox(height: 12),
              const Text(
                'No past entries found',
                style: TextStyle(fontFamily: 'Lexend', fontSize: 18, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 6),
              Text(
                'Attendance records will show up here as you log classes.',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 13, color: palette.textSecondary),
              ),
            ],
          ),
        ),
      );
    }

    return ListView.separated(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
      itemCount: records.length,
      separatorBuilder: (_, __) => const SizedBox(height: 12),
      itemBuilder: (context, idx) {
        final rec = records[idx];
        final dt = DateTime.tryParse(rec.date) ?? DateTime.now();
        final isExcludedHoliday = attendance.isHolidayOnDate(dt, settings.settings) &&
            !attendance.shouldGrantHolidayAttendance(dt, settings.settings);

        return ClaudeCard(
          padding: const EdgeInsets.all(14),
          onTap: () => _openEditDialog(context, rec, attendance, timetable, settings),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              // Date Badge Column
              Container(
                width: 60,
                padding: const EdgeInsets.symmetric(vertical: 8),
                decoration: BoxDecoration(
                  color: palette.surfaceSubtle,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: palette.border),
                ),
                child: Column(
                  children: [
                    Text(
                      DateFormat('MMM').format(dt).toUpperCase(),
                      style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w700, letterSpacing: 0.5),
                    ),
                    Text(
                      DateFormat('d').format(dt),
                      style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
                    ),
                    Text(
                      DateFormat('EEE').format(dt),
                      style: TextStyle(fontSize: 10, color: palette.textMuted),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 12),

              // Subject & Details
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Expanded(
                          child: Text(
                            rec.subject,
                            style: const TextStyle(
                              fontFamily: 'Lexend',
                              fontSize: 15,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                        ClaudeBadge.fromStatus(
                          (!settings.usePointsSystem && rec.status == AttendanceStatus.late)
                              ? AttendanceStatus.present
                              : rec.status,
                        ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Wrap(
                      crossAxisAlignment: WrapCrossAlignment.center,
                      spacing: 8,
                      runSpacing: 4,
                      children: [
                        if (settings.usePointsSystem)
                          Text(
                            '${rec.points.toStringAsFixed(0)} pt${rec.points > 1 ? "s" : ""} • Earned: ${rec.earnedPoints.toStringAsFixed(1)}',
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w600,
                              color: palette.textSecondary,
                            ),
                          ),
                        if (isExcludedHoliday)
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                            decoration: BoxDecoration(
                              color: palette.holiday.withOpacity(0.14),
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              'Holiday (Excluded)',
                              style: TextStyle(
                                fontSize: 10,
                                color: palette.holiday,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ),
                        if (rec.absenceReason != null)
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                            decoration: BoxDecoration(
                              color: palette.absent.withOpacity(0.12),
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              rec.absenceReason!.label,
                              style: TextStyle(
                                fontSize: 10,
                                color: palette.absent,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ),
                      ],
                    ),
                    if (rec.note.isNotEmpty) ...[
                      const SizedBox(height: 6),
                      Container(
                        width: double.infinity,
                        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                        decoration: BoxDecoration(
                          color: palette.surfaceSubtle,
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: Text(
                          '"${rec.note}"',
                          style: TextStyle(
                            fontSize: 12,
                            fontStyle: FontStyle.italic,
                            color: palette.textSecondary,
                          ),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(width: 4),
              Icon(Icons.edit_outlined, size: 16, color: palette.textMuted),
            ],
          ),
        );
      },
    );
  }

  Widget _buildCalendarView(
    BuildContext context,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    final daysInMonth = DateTime(_calendarMonth.year, _calendarMonth.month + 1, 0).day;
    final firstDayOfWeek = DateTime(_calendarMonth.year, _calendarMonth.month, 1).weekday; // 1=Mon, 7=Sun

    return SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Month Selector Header
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                DateFormat('MMMM yyyy').format(_calendarMonth),
                style: const TextStyle(
                  fontFamily: 'Lexend',
                  fontSize: 18,
                  fontWeight: FontWeight.w700,
                ),
              ),
              Row(
                children: [
                  IconButton(
                    icon: const Icon(Icons.chevron_left),
                    onPressed: () {
                      setState(() {
                        _calendarMonth = DateTime(_calendarMonth.year, _calendarMonth.month - 1, 1);
                      });
                    },
                  ),
                  IconButton(
                    icon: const Icon(Icons.chevron_right),
                    onPressed: () {
                      setState(() {
                        _calendarMonth = DateTime(_calendarMonth.year, _calendarMonth.month + 1, 1);
                      });
                    },
                  ),
                ],
              ),
            ],
          ),
          const SizedBox(height: 8),

          // Day of week headers
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceAround,
            children: ['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((d) {
              return Expanded(
                child: Center(
                  child: Text(
                    d,
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w700,
                      color: palette.textMuted,
                    ),
                  ),
                ),
              );
            }).toList(),
          ),
          const SizedBox(height: 8),

          // Calendar Grid
          GridView.builder(
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            itemCount: 42, // 6 weeks * 7
            gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 7,
              childAspectRatio: 1.0,
              mainAxisSpacing: 4,
              crossAxisSpacing: 4,
            ),
            itemBuilder: (context, idx) {
              final dayOffset = idx - (firstDayOfWeek - 1);
              if (dayOffset < 0 || dayOffset >= daysInMonth) {
                return const SizedBox.shrink();
              }
              final dayNumber = dayOffset + 1;
              final dayDate = DateTime(_calendarMonth.year, _calendarMonth.month, dayNumber);
              final dateStr = DateFormat('yyyy-MM-dd').format(dayDate);

              final dayRecords = attendance.records.where((r) => r.date == dateStr && r.isConducted).toList();
              final isHoliday = attendance.isHolidayOnDate(dayDate, settings.settings);

              final isSelected = _selectedCalendarDate != null &&
                  _selectedCalendarDate!.year == dayDate.year &&
                  _selectedCalendarDate!.month == dayDate.month &&
                  _selectedCalendarDate!.day == dayDate.day;

              // Compute color indicators
              Color? indicatorColor;
              if (isHoliday) {
                indicatorColor = palette.holiday;
              } else if (dayRecords.isNotEmpty) {
                AttendanceStatus effStatus(AttendanceRecord r) =>
                    (!settings.usePointsSystem && r.status == AttendanceStatus.late)
                        ? AttendanceStatus.present
                        : r.status;
                if (dayRecords.every((r) => effStatus(r) == AttendanceStatus.present)) {
                  indicatorColor = palette.present;
                } else if (dayRecords.any((r) => effStatus(r) == AttendanceStatus.absent)) {
                  indicatorColor = palette.absent;
                } else if (dayRecords.any((r) => effStatus(r) == AttendanceStatus.late)) {
                  indicatorColor = palette.late;
                }
              }

              return InkWell(
                onTap: () {
                  setState(() {
                    _selectedCalendarDate = dayDate;
                  });
                },
                borderRadius: BorderRadius.circular(10),
                child: Container(
                  decoration: BoxDecoration(
                    color: isSelected
                        ? primary.withOpacity(0.2)
                        : palette.surface,
                    borderRadius: BorderRadius.circular(10),
                    border: Border.all(
                      color: isSelected
                          ? primary
                          : palette.border,
                      width: isSelected ? 1.5 : 1,
                    ),
                  ),
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Text(
                        '$dayNumber',
                        style: TextStyle(
                          fontSize: 13,
                          fontWeight: isSelected ? FontWeight.w800 : FontWeight.w500,
                          color: isSelected
                              ? primary
                              : palette.textPrimary,
                        ),
                      ),
                      if (indicatorColor != null) ...[
                        const SizedBox(height: 2),
                        Container(
                          width: 6,
                          height: 6,
                          decoration: BoxDecoration(
                            color: indicatorColor,
                            shape: BoxShape.circle,
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              );
            },
          ),
          const SizedBox(height: 16),

          // Selected Day Log Entries
          if (_selectedCalendarDate != null) ...[
            Text(
              'Logs for ${DateFormat('EEE, MMM d, yyyy').format(_selectedCalendarDate!)}',
              style: const TextStyle(
                fontFamily: 'Lexend',
                fontSize: 16,
                fontWeight: FontWeight.w700,
              ),
            ),
            const SizedBox(height: 8),
            _buildSelectedDateLogs(context, _selectedCalendarDate!, attendance, timetable, settings),
          ],
        ],
      ),
    );
  }

  Widget _buildSelectedDateLogs(
    BuildContext context,
    DateTime date,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    final palette = AppPalette.of(context);
    final dateStr = DateFormat('yyyy-MM-dd').format(date);
    final dayRecords = attendance.records.where((r) => r.date == dateStr).toList();

    if (dayRecords.isEmpty) {
      return Text(
        'No logs recorded for this day.',
        style: TextStyle(
          fontSize: 13,
          color: palette.textMuted,
        ),
      );
    }

    return Column(
      children: dayRecords.map((rec) {
        return Padding(
          padding: const EdgeInsets.only(bottom: 8),
          child: ClaudeCard(
            padding: const EdgeInsets.all(12),
            onTap: () => _openEditDialog(context, rec, attendance, timetable, settings),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      rec.subject,
                      style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                    ),
                    if (settings.usePointsSystem) ...[
                      const SizedBox(height: 2),
                      Text(
                        'Points: ${rec.points.toStringAsFixed(0)} • Earned: ${rec.earnedPoints.toStringAsFixed(1)}',
                        style: TextStyle(
                          fontSize: 11,
                          color: palette.textSecondary,
                        ),
                      ),
                    ],
                  ],
                ),
                Row(
                  children: [
                    ClaudeBadge.fromStatus(
                      (!settings.usePointsSystem && rec.status == AttendanceStatus.late)
                          ? AttendanceStatus.present
                          : rec.status,
                    ),
                    const SizedBox(width: 8),
                    const Icon(Icons.edit_outlined, size: 16),
                  ],
                ),
              ],
            ),
          ),
        );
      }).toList(),
    );
  }

  void _openEditDialog(
    BuildContext context,
    AttendanceRecord rec,
    AttendanceProvider attendance,
    TimetableProvider timetable,
    SettingsProvider settings,
  ) {
    final dt = DateTime.tryParse(rec.date) ?? DateTime.now();
    final daySessions = timetable.getSessionsForDay(dt.weekday);
    final session = daySessions.firstWhere(
      (s) => s.id == rec.classSessionId,
      orElse: () => ClassSession(
        id: rec.classSessionId,
        subject: rec.subject,
        dayOfWeek: dt.weekday,
        startHour: 9,
        startMinute: 0,
        endHour: 10,
        endMinute: 0,
        defaultPoints: rec.points,
      ),
    );

    showDialog(
      context: context,
      builder: (_) => LogEditDialog(
        session: session,
        record: rec,
        date: dt,
        defaultLateWeight: settings.lateAttendanceWeight,
        onSave: ({required status, required points, required lateWeight, absenceReason, note}) {
          attendance.updateExistingRecord(
            rec.copyWith(
              status: status,
              points: points,
              lateWeight: lateWeight,
              absenceReason: absenceReason,
              clearAbsenceReason: status != AttendanceStatus.absent,
              note: note ?? rec.note,
            ),
          );
        },
      ),
    );
  }
}
