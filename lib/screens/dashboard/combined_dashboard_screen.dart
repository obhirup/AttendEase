import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../providers/attendance_provider.dart';
import '../../providers/timetable_provider.dart';
import '../../providers/settings_provider.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/claude_card.dart';
import '../../widgets/attendance_heatmap.dart';
import '../../widgets/attendance_progress_ring.dart';
import '../../widgets/gradient_app_bar.dart';
import '../attendance/past_entries_screen.dart';

class CombinedDashboardScreen extends StatefulWidget {
  const CombinedDashboardScreen({super.key});

  @override
  State<CombinedDashboardScreen> createState() => _CombinedDashboardScreenState();
}

class _CombinedDashboardScreenState extends State<CombinedDashboardScreen> {
  String? _selectedTimetableId;

  @override
  Widget build(BuildContext context) {
    final attendance = context.watch<AttendanceProvider>();
    final timetable = context.watch<TimetableProvider>();
    final settings = context.watch<SettingsProvider>();

    final palette = AppPalette.of(context);

    final allTimetables = timetable.timetables;
    final activeTimetable = timetable.activeTimetable;

    // Resolve current selected routine
    String? currentSelectedId = _selectedTimetableId;
    if (currentSelectedId != 'all' &&
        currentSelectedId != null &&
        !allTimetables.any((t) => t.id == currentSelectedId)) {
      currentSelectedId = null;
    }
    currentSelectedId ??= activeTimetable?.id ?? (allTimetables.isNotEmpty ? allTimetables.first.id : 'all');

    final effectiveFilterId = currentSelectedId == 'all' ? null : currentSelectedId;
    final stats = attendance.calculateStatistics(
      settings: settings.settings,
      filterTimetableId: effectiveFilterId,
      timetables: timetable.timetables,
    );

    final minReq = settings.minimumAttendance;
    final targetGoal = settings.targetAttendance;
    final usePoints = settings.usePointsSystem;

    String formatCount(double val) {
      return val == val.roundToDouble() ? '${val.toInt()}' : val.toStringAsFixed(1);
    }

    final ringSubtitle = usePoints
        ? '${stats.totalAttendedPoints.toStringAsFixed(1)} / ${stats.totalConductedPoints.toStringAsFixed(0)} pts'
        : '${formatCount(stats.totalAttendedPoints)} / ${stats.totalConductedClasses} classes';

    return Scaffold(
      appBar: GradientAppBar(
        title: const Text(
          'Dashboard & Statistics',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        actions: [
          IconButton(
            tooltip: 'Attendance History',
            icon: const Icon(Icons.history_rounded),
            onPressed: () {
              Navigator.of(context).push(
                MaterialPageRoute(builder: (_) => const PastEntriesScreen()),
              );
            },
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 104),
        children: [
          // 0. Routine Selector Dropdown matching the curved theme
          if (allTimetables.isNotEmpty) ...[
            Container(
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
                  value: currentSelectedId,
                  isExpanded: true,
                  dropdownColor: palette.surface,
                  borderRadius: BorderRadius.circular(16),
                  icon: const Icon(Icons.keyboard_arrow_down_rounded),
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w600,
                    color: palette.textPrimary,
                  ),
                  items: [
                    if (allTimetables.length > 1)
                      const DropdownMenuItem(
                        value: 'all',
                        child: Text('All Added Routines (Combined)'),
                      ),
                    ...allTimetables.map((tt) {
                      return DropdownMenuItem(
                        value: tt.id,
                        child: Text(
                          '${tt.name}${tt.isArchived ? " (Archived)" : ""}',
                          overflow: TextOverflow.ellipsis,
                        ),
                      );
                    }),
                  ],
                  onChanged: (id) {
                    if (id != null) {
                      setState(() {
                        _selectedTimetableId = id;
                      });
                    }
                  },
                ),
              ),
            ),
            const SizedBox(height: 16),
          ],

          // 1. Compact Overall Attendance Card
          ClaudeCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Row(
                  crossAxisAlignment: CrossAxisAlignment.center,
                  children: [
                    AttendanceProgressRing(
                      percentage: stats.overallPercentage,
                      minimumRequired: minReq,
                      size: 108,
                      strokeWidth: 9.5,
                      subtitle: ringSubtitle,
                    ),
                    const SizedBox(width: 14),
                    Expanded(
                      child: LayoutBuilder(
                        builder: (context, constraints) {
                          final tileWidth = ((constraints.maxWidth - 8) / 2).clamp(0.0, double.infinity);
                          return Column(
                            crossAxisAlignment: CrossAxisAlignment.center,
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Center(
                                child: Text(
                                  'Overall Attendance',
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  textAlign: TextAlign.center,
                                  style: TextStyle(
                                    fontFamily: 'Lexend',
                                    fontSize: 16,
                                    fontWeight: FontWeight.w700,
                                    color: palette.textPrimary,
                                  ),
                                ),
                              ),
                              const SizedBox(height: 14),
                              Row(
                                children: [
                                  Expanded(
                                    child: _buildCompactStatItem(
                                      'Conducted',
                                      '${stats.totalConductedClasses}',
                                      Icons.class_outlined,
                                      palette.textPrimary,
                                      palette,
                                    ),
                                  ),
                                  const SizedBox(width: 8),
                                  Expanded(
                                    child: _buildCompactStatItem(
                                      'Present',
                                      '${stats.totalPresent}',
                                      Icons.check_circle_outline,
                                      palette.present,
                                      palette,
                                    ),
                                  ),
                                ],
                              ),
                              const SizedBox(height: 8),
                              if (usePoints)
                                Row(
                                  children: [
                                    Expanded(
                                      child: _buildCompactStatItem(
                                        'Absent',
                                        '${stats.totalAbsent}',
                                        Icons.highlight_off,
                                        palette.absent,
                                        palette,
                                      ),
                                    ),
                                    const SizedBox(width: 8),
                                    Expanded(
                                      child: _buildCompactStatItem(
                                        'Late',
                                        '${stats.totalLate}',
                                        Icons.access_time,
                                        palette.late,
                                        palette,
                                      ),
                                    ),
                                  ],
                                )
                              else
                                Center(
                                  child: SizedBox(
                                    width: tileWidth,
                                    child: _buildCompactStatItem(
                                      'Absent',
                                      '${stats.totalAbsent}',
                                      Icons.highlight_off,
                                      palette.absent,
                                      palette,
                                    ),
                                  ),
                                ),
                            ],
                          );
                        },
                      ),
                    ),
                  ],
                ),
                if (stats.totalConductedPoints > 0) ...[
                  const SizedBox(height: 12),
                  const Divider(height: 1),
                  const SizedBox(height: 10),
                  _buildCompactGoalRow(
                    context,
                    stats,
                    targetGoal,
                    palette,
                  ),
                ],
              ],
            ),
          ),

          if (settings.showAttendanceHeatmap) ...[
            const SizedBox(height: 16),
            AttendanceHeatmap(
              records: attendance.getEffectiveConductedRecords(
                settings: settings.settings,
                filterTimetableId: effectiveFilterId,
                timetables: timetable.timetables,
              ),
              usePointsSystem: usePoints,
            ),
          ],
          const SizedBox(height: 20),

          // 2. Per-Subject Breakdown Section
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              const Flexible(
                child: Text(
                  'Subject Breakdown',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontFamily: 'Lexend',
                    fontSize: 18,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
              const SizedBox(width: 8),
              Text(
                '${stats.subjectBreakdown.length} Subjects',
                style: TextStyle(
                  fontSize: 12,
                  color: palette.textMuted,
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          if (stats.subjectBreakdown.isEmpty) ...[
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 30),
              child: Center(
                child: Text(
                  'No class records logged yet. Tick your classes in Attendance!',
                  style: TextStyle(
                    fontSize: 13,
                    color: palette.textSecondary,
                  ),
                ),
              ),
            ),
          ] else ...[
            ...stats.subjectBreakdown.map((subStat) {
              return Padding(
                padding: const EdgeInsets.only(bottom: 14),
                child: _buildSubjectCard(context, subStat, minReq, palette, usePoints),
              );
            }),
          ],
        ],
      ),
    );
  }

  Widget _buildCompactStatItem(
    String label,
    String value,
    IconData icon,
    Color color,
    AppPalette palette,
  ) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
      decoration: BoxDecoration(
        color: palette.surfaceSubtle,
        borderRadius: BorderRadius.circular(10),
        border: Border.all(
          color: palette.border,
        ),
      ),
      child: Row(
        children: [
          Icon(icon, size: 14, color: color),
          const SizedBox(width: 5),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  value,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontFamily: 'Lexend',
                    fontSize: 13.5,
                    fontWeight: FontWeight.w700,
                    color: color,
                    height: 1.1,
                  ),
                ),
                Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 10,
                    fontWeight: FontWeight.w500,
                    color: palette.textSecondary,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildCompactGoalRow(
    BuildContext context,
    AttendanceStatsSummary stats,
    double targetGoal,
    AppPalette palette,
  ) {
    final currentPct = stats.overallPercentage;
    final goalAchieved = currentPct >= targetGoal;
    final goalColor = goalAchieved ? palette.present : palette.accent;
    final safeSkipsForGoal = stats.overallSafeSkipsForGoal ?? 0;
    final neededForGoal = stats.overallNeededForGoal ?? 0;

    final String goalActionText = goalAchieved
        ? '$safeSkipsForGoal safe skip${safeSkipsForGoal == 1 ? '' : 's'}'
        : 'Need $neededForGoal class${neededForGoal == 1 ? '' : 'es'}';

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Icon(
                  goalAchieved ? Icons.military_tech_rounded : Icons.flag_rounded,
                  size: 15,
                  color: goalColor,
                ),
                const SizedBox(width: 6),
                Text(
                  'Goal ${targetGoal.toStringAsFixed(0)}%',
                  style: TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w700,
                    color: palette.textPrimary,
                  ),
                ),
              ],
            ),
            Text(
              goalActionText,
              style: TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w700,
                color: goalColor,
              ),
            ),
          ],
        ),
        const SizedBox(height: 6),
        ClipRRect(
          borderRadius: BorderRadius.circular(6),
          child: TweenAnimationBuilder<double>(
            tween: Tween<double>(
              begin: palette.animationsEnabled
                  ? 0.0
                  : (targetGoal > 0 ? (currentPct / targetGoal).clamp(0.0, 1.0) : 1.0),
              end: targetGoal > 0 ? (currentPct / targetGoal).clamp(0.0, 1.0) : 1.0,
            ),
            duration: palette.animDuration(const Duration(milliseconds: 420)),
            curve: Curves.easeOutCubic,
            builder: (_, val, __) => LinearProgressIndicator(
              value: val,
              minHeight: 5,
              backgroundColor: palette.border,
              valueColor: AlwaysStoppedAnimation<Color>(goalColor),
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildSubjectCard(
    BuildContext context,
    SubjectAttendanceStats stat,
    double minReq,
    AppPalette palette,
    bool usePoints,
  ) {
    final isBelow = stat.isBelowPar;
    final primary = palette.accent;

    return ClaudeCard(
      padding: const EdgeInsets.all(16),
      borderColor: isBelow ? palette.alert.withOpacity(0.4) : null,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            crossAxisAlignment: CrossAxisAlignment.center,
            children: [
              Expanded(
                child: Text(
                  stat.subject,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    fontFamily: 'Lexend',
                    fontSize: 16,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
              const SizedBox(width: 10),
              // Percentage Badge
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                decoration: BoxDecoration(
                  color: isBelow
                      ? palette.alert.withOpacity(0.15)
                      : primary.withOpacity(0.12),
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(
                    color: isBelow ? palette.alert : primary.withOpacity(0.3),
                    width: 1,
                  ),
                ),
                child: Text(
                  '${stat.percentage.toStringAsFixed(1)}%',
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w800,
                    color: isBelow ? palette.alert : primary,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),

          // Progress bar
          ClipRRect(
            borderRadius: BorderRadius.circular(6),
            child: TweenAnimationBuilder<double>(
              tween: Tween<double>(
                begin: palette.animationsEnabled
                    ? 0.0
                    : (stat.percentage / 100.0).clamp(0.0, 1.0),
                end: (stat.percentage / 100.0).clamp(0.0, 1.0),
              ),
              duration: palette.animDuration(const Duration(milliseconds: 420)),
              curve: Curves.easeOutCubic,
              builder: (_, val, __) => LinearProgressIndicator(
                value: val,
                minHeight: 6,
                backgroundColor: palette.border,
                valueColor: AlwaysStoppedAnimation<Color>(
                  isBelow
                      ? palette.alert
                      : (stat.percentage >= 85 ? palette.present : primary),
                ),
              ),
            ),
          ),
          const SizedBox(height: 10),

          // Count details & Bunk status
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                usePoints
                    ? 'P: ${stat.presentCount} • L: ${stat.lateCount} • A: ${stat.absentCount}'
                    : 'P: ${stat.presentCount} • A: ${stat.absentCount}',
                style: TextStyle(
                  fontSize: 11,
                  fontWeight: FontWeight.w600,
                  color: palette.textSecondary,
                ),
              ),
              const SizedBox(width: 8),
              Flexible(
                child: Text(
                  stat.isBelowPar
                      ? 'Need ${stat.classesNeededToRecover ?? 1} for par'
                      : (stat.isBelowGoal
                          ? 'Need ${stat.classesNeededForGoal ?? 1} for goal'
                          : 'Can skip ${stat.safeSkips ?? 0}'),
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 11,
                    color: stat.isBelowPar
                        ? palette.alert
                        : (stat.isBelowGoal ? primary : palette.present),
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}
