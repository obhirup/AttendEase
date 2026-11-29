import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../models/class_session.dart';
import '../../providers/catalog_provider.dart';
import '../../providers/timetable_provider.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/catalog_icons.dart';

class CopyRoutineDialog extends StatefulWidget {
  final int sourceDayOfWeek;
  final List<ClassSession> daySessions;
  final ClassSession? singleSession;

  const CopyRoutineDialog({
    super.key,
    required this.sourceDayOfWeek,
    required this.daySessions,
    this.singleSession,
  });

  static Future<void> showDayCopy(
    BuildContext context, {
    required int sourceDayOfWeek,
    required List<ClassSession> daySessions,
  }) {
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (_) => CopyRoutineDialog(
        sourceDayOfWeek: sourceDayOfWeek,
        daySessions: daySessions,
      ),
    );
  }

  static Future<void> showSingleClassCopy(
    BuildContext context, {
    required ClassSession session,
  }) {
    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (_) => CopyRoutineDialog(
        sourceDayOfWeek: session.dayOfWeek,
        daySessions: [session],
        singleSession: session,
      ),
    );
  }

  @override
  State<CopyRoutineDialog> createState() => _CopyRoutineDialogState();
}

class _CopyRoutineDialogState extends State<CopyRoutineDialog> {
  static const List<MapEntry<int, String>> _dayEntries = [
    MapEntry(1, 'Mon'),
    MapEntry(2, 'Tue'),
    MapEntry(3, 'Wed'),
    MapEntry(4, 'Thu'),
    MapEntry(5, 'Fri'),
    MapEntry(6, 'Sat'),
    MapEntry(7, 'Sun'),
  ];

  static const Map<int, String> _fullDayNames = {
    1: 'Monday',
    2: 'Tuesday',
    3: 'Wednesday',
    4: 'Thursday',
    5: 'Friday',
    6: 'Saturday',
    7: 'Sunday',
  };

  late final Set<String> _selectedSessionIds;
  late final Set<int> _selectedTargetDays;
  CopyTargetMode _copyMode = CopyTargetMode.addToExisting;
  bool _isSaving = false;

  bool get _isSingleMode => widget.singleSession != null;
  int get _nextDay => (widget.sourceDayOfWeek % 7) + 1;

  @override
  void initState() {
    super.initState();
    if (_isSingleMode) {
      _selectedSessionIds = {widget.singleSession!.id};
      _selectedTargetDays = {_nextDay};
    } else {
      _selectedSessionIds = widget.daySessions.map((s) => s.id).toSet();
      _selectedTargetDays = <int>{};
    }
  }

  @override
  Widget build(BuildContext context) {
    final timetable = context.watch<TimetableProvider>();
    final catalog = context.watch<CatalogProvider>();
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final surfaceSubtle = palette.surfaceSubtle;
    final borderColor = palette.border;

    final sourceDayName = _fullDayNames[widget.sourceDayOfWeek] ?? 'Day';
    final nextDayName = _fullDayNames[_nextDay] ?? 'Next Day';
    final allSelected =
        widget.daySessions.isNotEmpty && _selectedSessionIds.length == widget.daySessions.length;

    final selectedSessions = _isSingleMode
        ? [widget.singleSession!]
        : widget.daySessions.where((s) => _selectedSessionIds.contains(s.id)).toList();

    final hasTargetWithExistingClasses = _selectedTargetDays.any(
      (d) => timetable.getSessionsForDay(d).isNotEmpty,
    );

    final canSubmit = !_isSaving && selectedSessions.isNotEmpty && _selectedTargetDays.isNotEmpty;

    return Padding(
      padding: EdgeInsets.only(
        bottom: MediaQuery.of(context).viewInsets.bottom,
      ),
      child: ConstrainedBox(
        constraints: BoxConstraints(
          maxHeight: MediaQuery.of(context).size.height * 0.85,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Drag handle
            Center(
              child: Container(
                margin: const EdgeInsets.only(top: 10, bottom: 6),
                width: 38,
                height: 4,
                decoration: BoxDecoration(
                  color: palette.textMuted,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),

            // Title & Close
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 4, 12, 8),
              child: Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _isSingleMode ? 'Copy Class' : 'Copy $sourceDayName Routine',
                          style: const TextStyle(
                            fontFamily: 'Lexend',
                            fontSize: 18,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          _isSingleMode
                              ? 'Duplicate this class to another day of the week'
                              : 'Select classes and choose target day(s)',
                          style: TextStyle(
                            fontSize: 12,
                            color: palette.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    icon: const Icon(Icons.close_rounded),
                    onPressed: () => Navigator.of(context).pop(),
                  ),
                ],
              ),
            ),

            const Divider(height: 1),

            Flexible(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(20, 14, 20, 12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    // Class selection (single summary or day checklist)
                    if (_isSingleMode) ...[
                      _buildSingleClassPreview(
                        context,
                        widget.singleSession!,
                        catalog,
                        surfaceSubtle,
                        borderColor,
                        palette,
                      ),
                    ] else ...[
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            'Classes (${_selectedSessionIds.length}/${widget.daySessions.length})',
                            style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
                          ),
                          TextButton(
                            style: TextButton.styleFrom(
                              visualDensity: VisualDensity.compact,
                              padding: const EdgeInsets.symmetric(horizontal: 8),
                            ),
                            onPressed: () {
                              setState(() {
                                if (allSelected) {
                                  _selectedSessionIds.clear();
                                } else {
                                  _selectedSessionIds
                                    ..clear()
                                    ..addAll(widget.daySessions.map((s) => s.id));
                                }
                              });
                            },
                            child: Text(
                              allSelected ? 'Deselect all' : 'Select all',
                              style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 6),
                      Container(
                        decoration: BoxDecoration(
                          color: surfaceSubtle,
                          borderRadius: BorderRadius.circular(14),
                          border: Border.all(color: borderColor),
                        ),
                        child: Column(
                          children: [
                            for (int i = 0; i < widget.daySessions.length; i++) ...[
                              if (i > 0) const Divider(height: 1),
                              _buildSessionChecklistTile(
                                context,
                                widget.daySessions[i],
                                catalog,
                                palette,
                              ),
                            ],
                          ],
                        ),
                      ),
                    ],

                    const SizedBox(height: 18),

                    // Target days header + Quick Next Day chip
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        const Text(
                          'Copy To',
                          style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
                        ),
                        ActionChip(
                          visualDensity: VisualDensity.compact,
                          avatar: Icon(
                            Icons.arrow_forward_rounded,
                            size: 15,
                            color: _selectedTargetDays.contains(_nextDay) ? palette.onAccent : primary,
                          ),
                          backgroundColor: _selectedTargetDays.contains(_nextDay)
                              ? primary
                              : primary.withOpacity(0.12),
                          side: BorderSide(color: primary.withOpacity(0.4)),
                          label: Text(
                            'Next Day ($nextDayName)',
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w700,
                              color: _selectedTargetDays.contains(_nextDay) ? palette.onAccent : primary,
                            ),
                          ),
                          onPressed: () {
                            setState(() {
                              if (_selectedTargetDays.contains(_nextDay)) {
                                _selectedTargetDays.remove(_nextDay);
                              } else {
                                _selectedTargetDays.add(_nextDay);
                              }
                            });
                          },
                        ),
                      ],
                    ),
                    const SizedBox(height: 10),

                    // Multi-select Mon-Sun chips (source day disabled)
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: _dayEntries.map((entry) {
                        final isSource = entry.key == widget.sourceDayOfWeek;
                        final isSelected = _selectedTargetDays.contains(entry.key);
                        return FilterChip(
                          label: Text(entry.value),
                          selected: isSelected,
                          showCheckmark: false,
                          selectedColor: primary.withOpacity(0.2),
                          side: BorderSide(
                            color: isSource
                                ? borderColor.withOpacity(0.5)
                                : (isSelected ? primary : borderColor),
                          ),
                          labelStyle: TextStyle(
                            fontSize: 12.5,
                            fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
                            color: isSource
                                ? palette.textMuted
                                : (isSelected ? primary : palette.textPrimary),
                          ),
                          onSelected: isSource
                              ? null
                              : (val) {
                                  setState(() {
                                    if (val) {
                                      _selectedTargetDays.add(entry.key);
                                    } else {
                                      _selectedTargetDays.remove(entry.key);
                                    }
                                  });
                                },
                        );
                      }).toList(),
                    ),

                    if (!_isSingleMode) ...[
                      const SizedBox(height: 18),
                      const Text(
                        'If Target Day Has Classes',
                        style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
                      ),
                      const SizedBox(height: 8),
                      SizedBox(
                        width: double.infinity,
                        child: SegmentedButton<CopyTargetMode>(
                          style: SegmentedButton.styleFrom(
                            selectedBackgroundColor: primary.withOpacity(0.18),
                            selectedForegroundColor: primary,
                            side: BorderSide(color: borderColor),
                          ),
                          segments: const [
                            ButtonSegment(
                              value: CopyTargetMode.addToExisting,
                              icon: Icon(Icons.playlist_add_rounded, size: 16),
                              label: Text('Add to existing'),
                            ),
                            ButtonSegment(
                              value: CopyTargetMode.replaceExisting,
                              icon: Icon(Icons.sync_rounded, size: 16),
                              label: Text('Replace target'),
                            ),
                          ],
                          selected: {_copyMode},
                          onSelectionChanged: (sel) {
                            setState(() => _copyMode = sel.first);
                          },
                        ),
                      ),
                      if (_copyMode == CopyTargetMode.replaceExisting &&
                          hasTargetWithExistingClasses) ...[
                        const SizedBox(height: 8),
                        Container(
                          width: double.infinity,
                          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
                          decoration: BoxDecoration(
                            color: palette.holiday.withOpacity(0.12),
                            borderRadius: BorderRadius.circular(10),
                            border: Border.all(color: palette.holiday.withOpacity(0.4)),
                          ),
                          child: Row(
                            children: [
                              Icon(Icons.warning_amber_rounded, size: 16, color: palette.holiday),
                              const SizedBox(width: 8),
                              const Expanded(
                                child: Text(
                                  'Existing classes on the selected target day(s) will be replaced.',
                                  style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w600),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ],
                    ],
                  ],
                ),
              ),
            ),

            // Bottom Action Bar
            const Divider(height: 1),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 12, 20, 16),
              child: Row(
                children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () => Navigator.of(context).pop(),
                      child: const Text('Cancel'),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    flex: 2,
                    child: ElevatedButton.icon(
                      style: ElevatedButton.styleFrom(
                        backgroundColor: primary,
                        foregroundColor: palette.onAccent,
                        padding: const EdgeInsets.symmetric(vertical: 12),
                      ),
                      onPressed: canSubmit
                          ? () => _executeCopy(context, timetable, selectedSessions)
                          : null,
                      icon: const Icon(Icons.content_copy_rounded, size: 17),
                      label: Text(
                        _isSingleMode
                            ? 'Copy Class'
                            : 'Copy ${selectedSessions.length} ${selectedSessions.length == 1 ? 'Class' : 'Classes'}',
                        style: const TextStyle(fontWeight: FontWeight.w700),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildSingleClassPreview(
    BuildContext context,
    ClassSession session,
    CatalogProvider catalog,
    Color surfaceSubtle,
    Color borderColor,
    AppPalette palette,
  ) {
    final resolvedSubjectName = catalog
            .findSubject(subjectId: session.subjectId, subjectName: session.subject)
            ?.name ??
        session.subject;

    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: surfaceSubtle,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: borderColor),
      ),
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
                  session.room.isNotEmpty
                      ? '${session.timeFormatted} • ${session.room}'
                      : session.timeFormatted,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textSecondary,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          SessionTeacherBadge(session: session, avatarSize: 36),
        ],
      ),
    );
  }

  Widget _buildSessionChecklistTile(
    BuildContext context,
    ClassSession session,
    CatalogProvider catalog,
    AppPalette palette,
  ) {
    final primary = palette.accent;
    final isSelected = _selectedSessionIds.contains(session.id);
    final resolvedSubjectName = catalog
            .findSubject(subjectId: session.subjectId, subjectName: session.subject)
            ?.name ??
        session.subject;

    return CheckboxListTile(
      value: isSelected,
      activeColor: primary,
      contentPadding: const EdgeInsets.symmetric(horizontal: 10, vertical: 2),
      controlAffinity: ListTileControlAffinity.leading,
      secondary: SessionSubjectAvatar(session: session, size: 34),
      title: Text(
        resolvedSubjectName,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 14),
      ),
      subtitle: Text(
        session.room.isNotEmpty
            ? '${session.timeFormatted} • ${session.room}'
            : session.timeFormatted,
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
        style: TextStyle(
          fontSize: 11.5,
          color: palette.textSecondary,
        ),
      ),
      onChanged: (checked) {
        setState(() {
          if (checked == true) {
            _selectedSessionIds.add(session.id);
          } else {
            _selectedSessionIds.remove(session.id);
          }
        });
      },
    );
  }

  Future<void> _executeCopy(
    BuildContext context,
    TimetableProvider timetable,
    List<ClassSession> selectedSessions,
  ) async {
    setState(() => _isSaving = true);

    final sortedDays = _selectedTargetDays.toList()..sort();
    final mode = _isSingleMode ? CopyTargetMode.addToExisting : _copyMode;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);

    await timetable.copySessionsToDays(
      sourceSessions: selectedSessions,
      targetDays: sortedDays,
      mode: mode,
    );

    final dayNamesText = sortedDays.map((d) => _fullDayNames[d] ?? 'Day $d').join(', ');
    final classCount = selectedSessions.length;
    final classLabel = classCount == 1 ? '1 class' : '$classCount classes';
    final verb = mode == CopyTargetMode.replaceExisting ? 'Replaced target & copied' : 'Copied';

    if (mounted) {
      navigator.pop();
    }
    messenger.showSnackBar(
      SnackBar(
        content: Text('$verb $classLabel to $dayNamesText.'),
      ),
    );
  }
}
