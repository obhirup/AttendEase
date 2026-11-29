import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:intl/intl.dart';
import '../../providers/timetable_provider.dart';
import '../../providers/attendance_provider.dart';
import '../../providers/catalog_provider.dart';
import '../../providers/settings_provider.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/catalog_icons.dart';
import '../../widgets/claude_card.dart';
import '../../widgets/gradient_app_bar.dart';
import 'copy_routine_dialog.dart';

class TimetableCalendarView extends StatefulWidget {
  const TimetableCalendarView({super.key});

  @override
  State<TimetableCalendarView> createState() => _TimetableCalendarViewState();
}

class _TimetableCalendarViewState extends State<TimetableCalendarView> {
  DateTime _calendarMonth = DateTime.now();
  late DateTime _selectedDate;

  @override
  void initState() {
    super.initState();
    _selectedDate = DateTime.now();
  }

  @override
  Widget build(BuildContext context) {
    final timetable = context.watch<TimetableProvider>();
    final attendance = context.watch<AttendanceProvider>();
    final catalog = context.watch<CatalogProvider>();
    final settings = context.watch<SettingsProvider>();

    final palette = AppPalette.of(context);
    final primary = palette.accent;

    final activeTimetable = timetable.activeTimetable;
    final daysInMonth = DateTime(_calendarMonth.year, _calendarMonth.month + 1, 0).day;
    final firstDayOfWeek = DateTime(_calendarMonth.year, _calendarMonth.month, 1).weekday;

    final selectedDaySessions = timetable.getSessionsForDay(_selectedDate.weekday);
    final isSelectedDayHoliday = attendance.isHolidayOnDate(_selectedDate, settings.settings);
    final selectedHolidayTitle = attendance.getHolidayTitle(_selectedDate, settings.settings);

    return Scaffold(
      appBar: GradientAppBar(
        title: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              'Timetable Calendar',
              style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
            ),
            if (activeTimetable != null)
              Text(
                activeTimetable.name,
                style: TextStyle(
                  fontSize: 11,
                  color: palette.textSecondary,
                ),
              ),
          ],
        ),
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Month Header Controls
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  DateFormat('MMMM yyyy').format(_calendarMonth),
                  style: const TextStyle(
                    fontFamily: 'Lexend',
                    fontSize: 20,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                Row(
                  children: [
                    IconButton(
                      icon: const Icon(Icons.chevron_left_rounded),
                      onPressed: () {
                        setState(() {
                          _calendarMonth = DateTime(_calendarMonth.year, _calendarMonth.month - 1, 1);
                        });
                      },
                    ),
                    IconButton(
                      icon: const Icon(Icons.chevron_right_rounded),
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
            const SizedBox(height: 10),

            // Weekday Headers
            Row(
              children: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map((day) {
                return Expanded(
                  child: Center(
                    child: Text(
                      day,
                      style: TextStyle(
                        fontSize: 11,
                        fontWeight: FontWeight.w700,
                        color: palette.textMuted,
                      ),
                    ),
                  ),
                );
              }).toList(),
            ),
            const SizedBox(height: 10),

            // Calendar Grid
            GridView.builder(
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              itemCount: 42,
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 7,
                childAspectRatio: 0.9,
                mainAxisSpacing: 6,
                crossAxisSpacing: 6,
              ),
              itemBuilder: (context, idx) {
                final dayOffset = idx - (firstDayOfWeek - 1);
                if (dayOffset < 0 || dayOffset >= daysInMonth) {
                  return const SizedBox.shrink();
                }
                final dayNumber = dayOffset + 1;
                final cellDate = DateTime(_calendarMonth.year, _calendarMonth.month, dayNumber);
                final sessions = timetable.getSessionsForDay(cellDate.weekday);
                final isHoliday = attendance.isHolidayOnDate(cellDate, settings.settings);

                final isSelected = _selectedDate.year == cellDate.year &&
                    _selectedDate.month == cellDate.month &&
                    _selectedDate.day == cellDate.day;
                final isToday = DateUtils.isSameDay(cellDate, DateTime.now());

                return InkWell(
                  onTap: () {
                    setState(() {
                      _selectedDate = cellDate;
                    });
                  },
                  borderRadius: BorderRadius.circular(10),
                  child: AnimatedContainer(
                    duration: palette.animDuration(const Duration(milliseconds: 150)),
                    decoration: BoxDecoration(
                      color: isSelected
                          ? primary.withOpacity(0.18)
                          : palette.surface,
                      borderRadius: BorderRadius.circular(10),
                      border: Border.all(
                        color: isSelected
                            ? primary
                            : (isToday ? primary.withOpacity(0.5) : palette.border),
                        width: isSelected ? 2 : (isToday ? 1.5 : 1),
                      ),
                    ),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Text(
                          '$dayNumber',
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: (isSelected || isToday) ? FontWeight.w800 : FontWeight.w500,
                            color: isSelected ? primary : palette.textPrimary,
                          ),
                        ),
                        const SizedBox(height: 2),
                        // Dot indicators for classes or holiday
                        if (isHoliday)
                          Container(
                            width: 6,
                            height: 6,
                            decoration: BoxDecoration(
                              color: palette.holiday,
                              shape: BoxShape.circle,
                            ),
                          )
                        else if (sessions.isNotEmpty)
                          Row(
                            mainAxisSize: MainAxisSize.min,
                            children: sessions.take(3).map((s) {
                              return Container(
                                margin: const EdgeInsets.symmetric(horizontal: 1),
                                width: 4,
                                height: 4,
                                decoration: BoxDecoration(
                                  color: palette.focusMode
                                      ? palette.accent
                                      : Color(s.colorValue),
                                  shape: BoxShape.circle,
                                ),
                              );
                            }).toList(),
                          )
                        else
                          const SizedBox(height: 6),
                      ],
                    ),
                  ),
                );
              },
            ),
            const SizedBox(height: 20),
            const Divider(),
            const SizedBox(height: 16),

            // Selected Day Routine Schedule Details
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        DateFormat('EEEE, MMMM d').format(_selectedDate),
                        style: const TextStyle(
                          fontFamily: 'Lexend',
                          fontSize: 18,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        isSelectedDayHoliday
                            ? 'Holiday: $selectedHolidayTitle (Classes paused)'
                            : '${selectedDaySessions.length} classes scheduled',
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w500,
                          color: isSelectedDayHoliday
                              ? palette.holiday
                              : palette.textSecondary,
                        ),
                      ),
                    ],
                  ),
                ),
                if (selectedDaySessions.isNotEmpty)
                  OutlinedButton.icon(
                    style: OutlinedButton.styleFrom(
                      visualDensity: VisualDensity.compact,
                      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                      side: BorderSide(color: primary.withOpacity(0.4)),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                    ),
                    icon: const Icon(Icons.copy_all_rounded, size: 15),
                    label: Text(
                      'Copy ${DateFormat('EEE').format(_selectedDate)}',
                      style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                    ),
                    onPressed: () {
                      CopyRoutineDialog.showDayCopy(
                        context,
                        sourceDayOfWeek: _selectedDate.weekday,
                        daySessions: selectedDaySessions,
                      );
                    },
                  ),
              ],
            ),
            const SizedBox(height: 12),

            if (selectedDaySessions.isEmpty) ...[
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 24),
                child: Center(
                  child: Text(
                    'No classes scheduled for this day of the week.',
                    style: TextStyle(
                      fontSize: 13,
                      color: palette.textMuted,
                    ),
                  ),
                ),
              ),
            ] else ...[
              ...selectedDaySessions.map((session) {
                final resolvedSubjectName = catalog
                        .findSubject(
                          subjectId: session.subjectId,
                          subjectName: session.subject,
                        )
                        ?.name ??
                    session.subject;

                return Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: ClaudeCard(
                    padding: const EdgeInsets.all(14),
                    child: Row(
                      children: [
                        SessionSubjectAvatar(session: session, size: 38),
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
                                  fontWeight: FontWeight.w700,
                                  fontSize: 14.5,
                                ),
                              ),
                              const SizedBox(height: 2),
                              Text(
                                '${session.timeFormatted} • ${session.room.isNotEmpty ? session.room : "No hall specified"}',
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: TextStyle(
                                  fontSize: 12,
                                  color: palette.textSecondary,
                                ),
                              ),
                              if (settings.usePointsSystem) ...[
                                const SizedBox(height: 5),
                                Container(
                                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                                  decoration: BoxDecoration(
                                    color: primary.withOpacity(0.12),
                                    borderRadius: BorderRadius.circular(10),
                                  ),
                                  child: Text(
                                    '${session.defaultPoints.toStringAsFixed(0)} pt${session.defaultPoints > 1 ? "s" : ""}',
                                    style: TextStyle(
                                      fontSize: 11,
                                      fontWeight: FontWeight.w700,
                                      color: primary,
                                    ),
                                  ),
                                ),
                              ],
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
                );
              }),
            ],
          ],
        ),
      ),
    );
  }
}
