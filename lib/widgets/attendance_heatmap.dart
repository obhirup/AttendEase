import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/attendance_record.dart';
import '../providers/attendance_provider.dart';
import '../theme/claude_theme.dart';
import 'claude_card.dart';

class HeatmapDaySummary {
  final String dateKey;
  final int presentCount;
  final int lateCount;
  final int absentCount;
  final double earnedPoints;
  final double maxPoints;

  const HeatmapDaySummary({
    required this.dateKey,
    this.presentCount = 0,
    this.lateCount = 0,
    this.absentCount = 0,
    this.earnedPoints = 0.0,
    this.maxPoints = 0.0,
  });

  int get totalConducted => presentCount + lateCount + absentCount;

  double get attendanceRatio =>
      maxPoints > 0 ? (earnedPoints / maxPoints).clamp(0.0, 1.0) : 0.0;
}

class AttendanceHeatmap extends StatefulWidget {
  final List<AttendanceRecord> records;
  final bool usePointsSystem;
  final int weekCount;
  final DateTime? referenceDate;
  final ValueChanged<DateTime?>? onDateSelected;

  const AttendanceHeatmap({
    super.key,
    required this.records,
    this.usePointsSystem = true,
    this.weekCount = 20,
    this.referenceDate,
    this.onDateSelected,
  });

  @override
  State<AttendanceHeatmap> createState() => _AttendanceHeatmapState();
}

class _AttendanceHeatmapState extends State<AttendanceHeatmap> {
  static const double _cellSize = 17.0;
  static const double _cellSpacing = 4.0;
  static const double _axisHeight = 26.0;
  static const List<String> _dayLetters = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];

  late final ScrollController _scrollController;
  DateTime? _selectedDate;

  @override
  void initState() {
    super.initState();
    _scrollController = ScrollController();
    _scrollToLatestWeek();
  }

  @override
  void didUpdateWidget(covariant AttendanceHeatmap oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.weekCount != widget.weekCount) {
      _scrollToLatestWeek();
    }
  }

  void _scrollToLatestWeek() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted && _scrollController.hasClients) {
        _scrollController.jumpTo(_scrollController.position.maxScrollExtent);
      }
    });
  }

  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  Map<String, HeatmapDaySummary> _buildDailyMap() {
    final Map<String, List<AttendanceRecord>> grouped = {};
    for (final rec in widget.records) {
      if (!rec.isConducted) continue;
      grouped.putIfAbsent(rec.date, () => []).add(rec);
    }

    final Map<String, HeatmapDaySummary> summaries = {};
    for (final entry in grouped.entries) {
      int present = 0;
      int late = 0;
      int absent = 0;
      double earned = 0.0;
      double maxPts = 0.0;

      for (final rec in entry.value) {
        switch (rec.status) {
          case AttendanceStatus.present:
            present++;
            earned += widget.usePointsSystem ? rec.points : 1.0;
            maxPts += widget.usePointsSystem ? rec.points : 1.0;
            break;
          case AttendanceStatus.late:
            if (widget.usePointsSystem) {
              late++;
              earned += rec.earnedPoints;
              maxPts += rec.points;
            } else {
              // When points system is disabled, legacy Late records count as Present (1.0).
              present++;
              earned += 1.0;
              maxPts += 1.0;
            }
            break;
          case AttendanceStatus.absent:
            absent++;
            maxPts += widget.usePointsSystem ? rec.points : 1.0;
            break;
          case AttendanceStatus.notMarked:
            break;
        }
      }

      summaries[entry.key] = HeatmapDaySummary(
        dateKey: entry.key,
        presentCount: present,
        lateCount: late,
        absentCount: absent,
        earnedPoints: earned,
        maxPoints: maxPts,
      );
    }
    return summaries;
  }

  Color _cellFillColor({
    required HeatmapDaySummary? summary,
    required AppPalette palette,
    required bool isDark,
  }) {
    final emptyBg = palette.surfaceSubtle;
    if (summary == null || summary.totalConducted == 0) {
      return emptyBg;
    }

    // All Present: clean tint, richer full shade for 2+ classes or 100% multi-session day
    if (summary.absentCount == 0 && summary.lateCount == 0) {
      return summary.presentCount >= 2
          ? palette.present
          : palette.present.withOpacity(isDark ? 0.78 : 0.80);
    }

    // All Absent: muted alert/coral tailored to surface contrast
    if (summary.presentCount == 0 && summary.lateCount == 0) {
      return Color.lerp(emptyBg, palette.absent, isDark ? 0.72 : 0.75) ??
          palette.absent;
    }

    // Mixed or Late day: amber/midtone blended smoothly toward present/absent by attendance ratio
    final ratio = summary.attendanceRatio;
    if (summary.absentCount == 0) {
      return Color.lerp(palette.late, palette.present, (ratio * 0.55).clamp(0.15, 0.55)) ??
          palette.late;
    }
    if (ratio >= 0.5) {
      return Color.lerp(palette.late, palette.present, (ratio - 0.5) * 1.4) ??
          palette.late;
    }
    return Color.lerp(palette.absent, palette.late, ratio * 1.6) ?? palette.late;
  }

  Color _cellBorderColor({
    required HeatmapDaySummary? summary,
    required bool isSelected,
    required AppPalette palette,
    required bool isDark,
  }) {
    if (isSelected) return palette.accent;
    if (summary == null || summary.totalConducted == 0) {
      return palette.border;
    }
    if (summary.absentCount == 0 && summary.lateCount == 0) {
      return palette.present.withOpacity(isDark ? 0.9 : 0.75);
    }
    if (summary.presentCount == 0 && summary.lateCount == 0) {
      return palette.absent.withOpacity(isDark ? 0.65 : 0.55);
    }
    return palette.late.withOpacity(isDark ? 0.75 : 0.65);
  }

  void _selectDate(DateTime date) {
    final normalized = DateTime(date.year, date.month, date.day);
    setState(() {
      if (_selectedDate != null && DateUtils.isSameDay(_selectedDate, normalized)) {
        _selectedDate = null;
      } else {
        _selectedDate = normalized;
      }
    });
    widget.onDateSelected?.call(_selectedDate);
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;
    final now = widget.referenceDate ?? DateTime.now();
    final today = DateTime(now.year, now.month, now.day);

    final endWeekMonday = today.subtract(Duration(days: today.weekday - DateTime.monday));
    final startMonday = endWeekMonday.subtract(Duration(days: (widget.weekCount - 1) * 7));
    final summaries = _buildDailyMap();

    final gridWidth =
        widget.weekCount * _cellSize + (widget.weekCount - 1) * _cellSpacing;

    final selectedKey =
        _selectedDate != null ? AttendanceProvider.formatDate(_selectedDate!) : null;
    final selectedSummary = selectedKey != null ? summaries[selectedKey] : null;

    return ClaudeCard(
      padding: const EdgeInsets.all(18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Header + compact color legend
          Row(
            children: [
              const Expanded(
                child: Text(
                  'Activity',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontFamily: ClaudeTheme.displayFont,
                    fontSize: 16,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ),
              const SizedBox(width: 8),
              _buildLegendChip(
                color: Color.lerp(
                      palette.surfaceSubtle,
                      palette.absent,
                      isDark ? 0.72 : 0.75,
                    ) ??
                    palette.absent,
                label: 'Missed',
                palette: palette,
              ),
              const SizedBox(width: 6),
              _buildLegendChip(
                color: palette.late,
                label: 'Mixed',
                palette: palette,
              ),
              const SizedBox(width: 6),
              _buildLegendChip(
                color: palette.present,
                label: 'Present',
                palette: palette,
              ),
            ],
          ),
          const SizedBox(height: 14),

          // Day labels pinned on left + horizontally scrollable N-week grid & bottom date axis
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.only(right: 8, bottom: _axisHeight),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    for (int r = 0; r < 7; r++) ...[
                      SizedBox(
                        width: 14,
                        height: _cellSize,
                        child: Center(
                          child: Text(
                            _dayLetters[r],
                            style: TextStyle(
                              fontSize: 10,
                              fontWeight: FontWeight.w600,
                              color: palette.textMuted,
                            ),
                          ),
                        ),
                      ),
                      if (r < 6) const SizedBox(height: _cellSpacing),
                    ],
                  ],
                ),
              ),
              Expanded(
                child: SingleChildScrollView(
                  controller: _scrollController,
                  scrollDirection: Axis.horizontal,
                  padding: const EdgeInsets.only(left: 2, right: 24),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      // 7 x N week grid
                      Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          for (int w = 0; w < widget.weekCount; w++) ...[
                            Column(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                for (int r = 0; r < 7; r++) ...[
                                  _buildDayCell(
                                    date: startMonday.add(Duration(days: w * 7 + r)),
                                    today: today,
                                    summaries: summaries,
                                    palette: palette,
                                    isDark: isDark,
                                  ),
                                  if (r < 6) const SizedBox(height: _cellSpacing),
                                ],
                              ],
                            ),
                            if (w < widget.weekCount - 1)
                              const SizedBox(width: _cellSpacing),
                          ],
                        ],
                      ),
                      const SizedBox(height: 4),

                      // Bottom date axis every 3 weeks with upward caret + concise date
                      SizedBox(
                        width: gridWidth,
                        height: _axisHeight - 4,
                        child: Stack(
                          clipBehavior: Clip.none,
                          children: [
                            for (int w = 0; w < widget.weekCount; w++)
                              if ((widget.weekCount - 1 - w) % 3 == 0)
                                _buildAxisTick(
                                  weekIndex: w,
                                  startMonday: startMonday,
                                  today: today,
                                  palette: palette,
                                ),
                          ],
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),

          // Compact inline detail strip
          Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 9),
            decoration: BoxDecoration(
              color: palette.surfaceSubtle,
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: palette.border),
            ),
            child: _selectedDate == null
                ? Text(
                    'Tap on any square to inspect',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  )
                : Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Expanded(
                        child: Text(
                          DateFormat('EEE, d MMM yyyy').format(_selectedDate!),
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 12.5,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      if (selectedSummary == null || selectedSummary.totalConducted == 0)
                        Text(
                          'No classes logged',
                          textAlign: TextAlign.right,
                          style: TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                            color: palette.textMuted,
                          ),
                        )
                      else
                        Text(
                          widget.usePointsSystem
                              ? 'P: ${selectedSummary.presentCount}  L: ${selectedSummary.lateCount}  A: ${selectedSummary.absentCount}'
                              : 'P: ${selectedSummary.presentCount}  A: ${selectedSummary.absentCount}',
                          maxLines: 1,
                          textAlign: TextAlign.right,
                          style: TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w700,
                            color: primary,
                          ),
                        ),
                    ],
                  ),
          ),
        ],
      ),
    );
  }

  Widget _buildDayCell({
    required DateTime date,
    required DateTime today,
    required Map<String, HeatmapDaySummary> summaries,
    required AppPalette palette,
    required bool isDark,
  }) {
    if (date.isAfter(today)) {
      return const SizedBox(width: _cellSize, height: _cellSize);
    }

    final key = AttendanceProvider.formatDate(date);
    final summary = summaries[key];
    final isSelected = _selectedDate != null && DateUtils.isSameDay(_selectedDate, date);
    final fill = _cellFillColor(
      summary: summary,
      palette: palette,
      isDark: isDark,
    );
    final rawBorder = _cellBorderColor(
      summary: summary,
      isSelected: isSelected,
      palette: palette,
      isDark: isDark,
    );
    final isBrightFill = fill.computeLuminance() > 0.7;
    final border = (isSelected && isBrightFill && rawBorder.computeLuminance() > 0.7)
        ? palette.onAccent
        : rawBorder;

    final tooltipMsg = summary == null || summary.totalConducted == 0
        ? '${DateFormat('d MMM').format(date)}: No classes logged'
        : (widget.usePointsSystem
            ? '${DateFormat('d MMM').format(date)}: P ${summary.presentCount}, L ${summary.lateCount}, A ${summary.absentCount}'
            : '${DateFormat('d MMM').format(date)}: P ${summary.presentCount}, A ${summary.absentCount}');

    return Tooltip(
      message: tooltipMsg,
      child: GestureDetector(
        key: ValueKey('heatmap_cell_$key'),
        onTap: () => _selectDate(date),
        child: Container(
          width: _cellSize,
          height: _cellSize,
          decoration: BoxDecoration(
            color: fill,
            borderRadius: BorderRadius.circular(5),
            border: Border.all(
              color: border,
              width: isSelected ? 2.0 : 1.0,
            ),
            boxShadow: (isSelected && isBrightFill && palette.amoledMode)
                ? [
                    BoxShadow(
                      color: palette.accent.withOpacity(0.7),
                      spreadRadius: 1.0,
                    ),
                  ]
                : null,
          ),
        ),
      ),
    );
  }

  Widget _buildAxisTick({
    required int weekIndex,
    required DateTime startMonday,
    required DateTime today,
    required AppPalette palette,
  }) {
    final weekEndSunday = startMonday.add(Duration(days: weekIndex * 7 + 6));
    final tickDate = weekEndSunday.isAfter(today) ? today : weekEndSunday;
    final label = DateFormat('d MMM').format(tickDate);
    final tickColor = palette.textMuted;
    final centerX = weekIndex * (_cellSize + _cellSpacing) + (_cellSize / 2);

    return Positioned(
      left: centerX - 24,
      top: 0,
      width: 48,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          CustomPaint(
            size: const Size(8, 4),
            painter: _UpwardCaretPainter(color: tickColor),
          ),
          const SizedBox(height: 2),
          Text(
            label,
            maxLines: 1,
            softWrap: false,
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 9.5,
              fontWeight: FontWeight.w600,
              color: tickColor,
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildLegendChip({
    required Color color,
    required String label,
    required AppPalette palette,
  }) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Container(
          width: 9,
          height: 9,
          decoration: BoxDecoration(
            color: color,
            borderRadius: BorderRadius.circular(2.5),
          ),
        ),
        const SizedBox(width: 3),
        Text(
          label,
          style: TextStyle(
            fontSize: 10,
            fontWeight: FontWeight.w500,
            color: palette.textSecondary,
          ),
        ),
      ],
    );
  }
}

class _UpwardCaretPainter extends CustomPainter {
  final Color color;

  const _UpwardCaretPainter({required this.color});

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = color
      ..style = PaintingStyle.fill;
    final path = Path()
      ..moveTo(size.width / 2, 0)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();
    canvas.drawPath(path, paint);
  }

  @override
  bool shouldRepaint(covariant _UpwardCaretPainter oldDelegate) =>
      oldDelegate.color != color;
}
