import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../providers/catalog_provider.dart';
import '../../providers/settings_provider.dart';
import '../../providers/timetable_provider.dart';
import '../../models/class_session.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/catalog_icons.dart';
import '../../widgets/claude_card.dart';
import '../../widgets/gradient_app_bar.dart';
import 'add_edit_class_dialog.dart';
import 'add_edit_timetable_dialog.dart';
import 'archive_timetables_dialog.dart';
import 'copy_routine_dialog.dart';
import 'timetable_calendar_view.dart';

class TimetableScreen extends StatefulWidget {
  const TimetableScreen({super.key});

  @override
  State<TimetableScreen> createState() => _TimetableScreenState();
}

class _TimetableScreenState extends State<TimetableScreen> with SingleTickerProviderStateMixin {
  late TabController _dayTabController;

  final List<String> _dayNames = [
    'Monday',
    'Tuesday',
    'Wednesday',
    'Thursday',
    'Friday',
    'Saturday',
    'Sunday',
  ];

  @override
  void initState() {
    super.initState();
    // Default to today's weekday tab (1=Mon, 7=Sun -> 0..6 index)
    final todayIndex = (DateTime.now().weekday - 1).clamp(0, 6);
    _dayTabController = TabController(length: 7, vsync: this, initialIndex: todayIndex);
  }

  @override
  void dispose() {
    _dayTabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final timetable = context.watch<TimetableProvider>();
    final catalog = context.watch<CatalogProvider>();
    final usePoints = context.watch<SettingsProvider>().usePointsSystem;
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    final activeTt = timetable.activeTimetable;
    final allActive = timetable.activeTimetables;

    return Scaffold(
      appBar: GradientAppBar(
        title: const Text(
          'Routine',
          style: TextStyle(
            fontFamily: 'Lexend',
            fontWeight: FontWeight.w700,
            fontSize: 20,
          ),
        ),
        actions: [
          IconButton(
            tooltip: 'View Timetable Calendar',
            icon: const Icon(Icons.calendar_month_rounded),
            onPressed: () {
              Navigator.of(context).push(
                MaterialPageRoute(builder: (_) => const TimetableCalendarView()),
              );
            },
          ),
        ],
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(104),
          child: Column(
            children: [
              // Routine Switcher & Combined Schedule Controls
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 10),
                child: Row(
                  children: [
                    Expanded(
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 2),
                        decoration: BoxDecoration(
                          color: palette.surface,
                          borderRadius: BorderRadius.circular(22),
                          border: Border.all(
                            color: palette.border,
                            width: 1,
                          ),
                        ),
                        child: DropdownButtonHideUnderline(
                          child: DropdownButton<String>(
                            value: activeTt?.id,
                            isExpanded: true,
                            dropdownColor: palette.surface,
                            borderRadius: BorderRadius.circular(16),
                            icon: const Icon(Icons.keyboard_arrow_down_rounded),
                            hint: const Text('Select a Routine'),
                            style: TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w600,
                              color: palette.textPrimary,
                            ),
                            items: allActive.map((tt) {
                              return DropdownMenuItem(
                                value: tt.id,
                                child: Text(tt.name),
                              );
                            }).toList(),
                            onChanged: (id) {
                              if (id != null) timetable.setActiveTimetable(id);
                            },
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 6),
                    IconButton(
                      visualDensity: VisualDensity.compact,
                      padding: const EdgeInsets.all(4),
                      constraints: const BoxConstraints(),
                      tooltip: 'Create New Routine',
                      icon: const Icon(Icons.add_circle_outline_rounded, size: 22),
                      color: primary,
                      onPressed: () {
                        showDialog(
                          context: context,
                          builder: (_) => AddEditTimetableDialog(
                            onSave: (name) {
                              timetable.createTimetable(name);
                            },
                          ),
                        );
                      },
                    ),
                    const SizedBox(width: 2),
                    PopupMenuButton<String>(
                      tooltip: 'Schedule Options',
                      padding: EdgeInsets.zero,
                      color: palette.surface,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(16),
                        side: BorderSide(
                          color: palette.border,
                          width: 1,
                        ),
                      ),
                      icon: Icon(
                        Icons.tune_rounded,
                        size: 20,
                        color: palette.textSecondary,
                      ),
                      onSelected: (action) {
                        if (action == 'rename' && activeTt != null) {
                          showDialog(
                            context: context,
                            builder: (_) => AddEditTimetableDialog(
                              initialName: activeTt.name,
                              isRename: true,
                              onSave: (newName) {
                                timetable.renameTimetable(activeTt.id, newName);
                              },
                            ),
                          );
                        } else if (action == 'manage') {
                          showDialog(
                            context: context,
                            builder: (_) => const ArchiveTimetablesDialog(),
                          );
                        }
                      },
                      itemBuilder: (_) => [
                        if (activeTt != null)
                          const PopupMenuItem(
                            value: 'rename',
                            child: Row(
                              children: [
                                Icon(Icons.drive_file_rename_outline_rounded, size: 18),
                                SizedBox(width: 10),
                                Text('Rename Routine'),
                              ],
                            ),
                          ),
                        const PopupMenuItem(
                          value: 'manage',
                          child: Row(
                            children: [
                              Icon(Icons.schedule_rounded, size: 18),
                              SizedBox(width: 10),
                              Text('Manage Added Schedules'),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),

              // Weekday Tab Bar
              TabBar(
                controller: _dayTabController,
                isScrollable: true,
                tabAlignment: TabAlignment.start,
                indicatorColor: primary,
                dividerColor: palette.border.withOpacity(0.6),
                dividerHeight: 1,
                labelColor: primary,
                unselectedLabelColor: palette.textMuted,
                labelStyle: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
                tabs: _dayNames.map((name) => Tab(text: name)).toList(),
              ),
            ],
          ),
        ),
      ),
      body: activeTt == null
          ? Center(
              child: Padding(
                padding: const EdgeInsets.all(32),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(
                      Icons.schedule_rounded,
                      size: 56,
                      color: palette.textMuted,
                    ),
                    const SizedBox(height: 16),
                    const Text(
                      'No Routine Created',
                      style: TextStyle(fontFamily: 'Lexend', fontSize: 20, fontWeight: FontWeight.w700),
                    ),
                    const SizedBox(height: 20),
                    ElevatedButton.icon(
                      style: ElevatedButton.styleFrom(
                        backgroundColor: primary,
                        foregroundColor: palette.onAccent,
                        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                      ),
                      icon: const Icon(Icons.add, size: 18),
                      label: const Text('Create Routine', style: TextStyle(fontWeight: FontWeight.w700)),
                      onPressed: () {
                        showDialog(
                          context: context,
                          builder: (_) => AddEditTimetableDialog(
                            onSave: (name) {
                              timetable.createTimetable(name);
                            },
                          ),
                        );
                      },
                    ),
                  ],
                ),
              ),
            )
          : TabBarView(
              controller: _dayTabController,
              children: List.generate(7, (idx) {
                final dayOfWeek = idx + 1; // 1 = Mon ... 7 = Sun
                final sessions = timetable.getSessionsForDay(dayOfWeek);

                if (sessions.isEmpty) {
                  return Center(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(
                          Icons.event_busy_rounded,
                          size: 48,
                          color: palette.textMuted,
                        ),
                        const SizedBox(height: 12),
                        Text(
                          'No classes on ${_dayNames[idx]}',
                          style: const TextStyle(
                            fontFamily: 'Lexend',
                            fontSize: 17,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        const SizedBox(height: 6),
                        Text(
                          'Tap the "+" button below to schedule a class.',
                          style: TextStyle(
                            fontSize: 12,
                            color: palette.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  );
                }

                return ListView.separated(
                  padding: const EdgeInsets.fromLTRB(16, 16, 16, 168),
                  itemCount: sessions.length + 1,
                  separatorBuilder: (_, index) => SizedBox(height: index == 0 ? 14 : 12),
                  itemBuilder: (ctx, itemIdx) {
                    if (itemIdx == 0) {
                      return Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            '${_dayNames[idx]} • ${sessions.length} ${sessions.length == 1 ? 'class' : 'classes'}',
                            style: TextStyle(
                              fontSize: 12.5,
                              fontWeight: FontWeight.w700,
                              color: palette.textSecondary,
                            ),
                          ),
                          OutlinedButton.icon(
                            style: OutlinedButton.styleFrom(
                              visualDensity: VisualDensity.compact,
                              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                              side: BorderSide(color: primary.withOpacity(0.4)),
                              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                            ),
                            icon: Icon(Icons.content_copy_rounded, size: 14, color: primary),
                            label: Text(
                              'Copy Day',
                              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: primary),
                            ),
                            onPressed: () {
                              CopyRoutineDialog.showDayCopy(
                                context,
                                sourceDayOfWeek: dayOfWeek,
                                daySessions: sessions,
                              );
                            },
                          ),
                        ],
                      );
                    }

                    final session = sessions[itemIdx - 1];
                    final resolvedSubjectName = catalog
                            .findSubject(
                              subjectId: session.subjectId,
                              subjectName: session.subject,
                            )
                            ?.name ??
                        session.subject;

                    return ClaudeCard(
                      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
                      child: Row(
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
                                    fontSize: 15,
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                                const SizedBox(height: 3),
                                SessionTimeRoomRow(session: session),
                                if (usePoints) ...[
                                  const SizedBox(height: 6),
                                  Container(
                                    padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                                    decoration: BoxDecoration(
                                      color: primary.withOpacity(0.12),
                                      borderRadius: BorderRadius.circular(8),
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
                          const SizedBox(width: 8),
                          SessionTeacherBadge(session: session),
                          PopupMenuButton<String>(
                            tooltip: 'Class actions',
                            padding: EdgeInsets.zero,
                            constraints: const BoxConstraints(minWidth: 32, minHeight: 36),
                            color: palette.surface,
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(16),
                              side: BorderSide(
                                color: palette.border,
                                width: 1,
                              ),
                            ),
                            icon: Icon(
                              Icons.more_vert_rounded,
                              size: 20,
                              color: palette.textSecondary,
                            ),
                            onSelected: (action) {
                              if (action == 'copy') {
                                CopyRoutineDialog.showSingleClassCopy(
                                  context,
                                  session: session,
                                );
                              } else if (action == 'edit') {
                                showDialog(
                                  context: context,
                                  builder: (_) => AddEditClassDialog(
                                    existingSession: session,
                                    initialDayOfWeek: dayOfWeek,
                                    onSave: (updated) {
                                      timetable.updateClassSession(updated);
                                    },
                                  ),
                                );
                              } else if (action == 'delete') {
                                _confirmDeleteClass(context, timetable, session);
                              }
                            },
                            itemBuilder: (_) => [
                              const PopupMenuItem(
                                value: 'copy',
                                child: Row(
                                  children: [
                                    Icon(Icons.content_copy_rounded, size: 18),
                                    SizedBox(width: 10),
                                    Text('Copy to day(s)'),
                                  ],
                                ),
                              ),
                              const PopupMenuItem(
                                value: 'edit',
                                child: Row(
                                  children: [
                                    Icon(Icons.edit_outlined, size: 18),
                                    SizedBox(width: 10),
                                    Text('Edit'),
                                  ],
                                ),
                              ),
                              PopupMenuItem(
                                value: 'delete',
                                child: Row(
                                  children: [
                                    Icon(Icons.delete_outline, size: 18, color: palette.alert),
                                    const SizedBox(width: 10),
                                    Text('Delete', style: TextStyle(color: palette.alert)),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ],
                      ),
                    );
                  },
                );
              }),
            ),
      floatingActionButton: Padding(
        padding: EdgeInsets.only(bottom: 94 + MediaQuery.viewPaddingOf(context).bottom),
        child: FloatingActionButton.extended(
          icon: const Icon(Icons.add),
          label: const Text('Add Class', style: TextStyle(fontWeight: FontWeight.w700)),
          onPressed: () {
            final currentDayOfWeek = _dayTabController.index + 1;
            showDialog(
              context: context,
              builder: (_) => AddEditClassDialog(
                initialDayOfWeek: currentDayOfWeek,
                onSave: (session) {
                  timetable.addClassSession(session);
                },
              ),
            );
          },
        ),
      ),
    );
  }

  void _confirmDeleteClass(BuildContext context, TimetableProvider timetable, ClassSession session) {
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Delete Class Session', style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700)),
        content: Text('Are you sure you want to remove "${session.subject}" from this routine?'),
        actions: [
          TextButton(onPressed: () => Navigator.of(ctx).pop(), child: const Text('Cancel')),
          ElevatedButton(
            style: ElevatedButton.styleFrom(
              backgroundColor: AppPalette.of(ctx).alert,
              foregroundColor: AppPalette.of(ctx).alert.computeLuminance() > 0.5
                  ? Colors.black
                  : Colors.white,
            ),
            onPressed: () {
              timetable.deleteClassSession(session.id);
              Navigator.of(ctx).pop();
            },
            child: const Text('Delete'),
          ),
        ],
      ),
    );
  }
}
