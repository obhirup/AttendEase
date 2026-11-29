import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../models/class_session.dart';
import '../../models/subject.dart';
import '../../models/teacher.dart';
import '../../providers/catalog_provider.dart';
import '../../providers/settings_provider.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/catalog_icons.dart';
import '../../widgets/color_wheel_picker.dart';

class AddEditClassDialog extends StatefulWidget {
  final ClassSession? existingSession;
  final int initialDayOfWeek;
  final Function(ClassSession session) onSave;

  const AddEditClassDialog({
    super.key,
    this.existingSession,
    this.initialDayOfWeek = 1,
    required this.onSave,
  });

  @override
  State<AddEditClassDialog> createState() => _AddEditClassDialogState();
}

class _AddEditClassDialogState extends State<AddEditClassDialog> {
  static const String _legacySubjectSentinel = '__legacy_subject__';
  static const String _deletedTeacherSentinel = '__deleted_teacher__';
  static const String _headerAssignedSentinel = '__header_assigned__';
  static const String _headerOthersSentinel = '__header_others__';

  final _formKey = GlobalKey<FormState>();
  late TextEditingController _roomController;
  late int _dayOfWeek;
  late TimeOfDay _startTime;
  late TimeOfDay _endTime;
  late double _defaultPoints;
  late int _colorValue;
  late bool _hasCustomColorOverride;

  String? _selectedSubjectValue;
  String? _legacySubjectName;
  String? _selectedTeacherValue;
  String? _legacyTeacherName;

  final List<int> _colorOptions = const [
    0xFF818CF8, // Iris Pastel Purple
    0xFF38BDF8, // Sky Blue
    0xFFA5B4FC, // Periwinkle Iris
    0xFFF9A8D4, // Baby Pink
    0xFF10B981, // Emerald
    0xFFF59E0B, // Amber
    0xFF8B5CF6, // Violet
  ];

  @override
  void initState() {
    super.initState();
    final s = widget.existingSession;
    final catalog = context.read<CatalogProvider>();

    _roomController = TextEditingController(text: s?.room ?? '');
    _dayOfWeek = s?.dayOfWeek ?? widget.initialDayOfWeek;
    _startTime = s != null
        ? TimeOfDay(hour: s.startHour, minute: s.startMinute)
        : const TimeOfDay(hour: 9, minute: 0);
    _endTime = s != null
        ? TimeOfDay(hour: s.endHour, minute: s.endMinute)
        : const TimeOfDay(hour: 10, minute: 30);
    _defaultPoints = s?.defaultPoints ?? 1.0;
    _colorValue = s?.colorValue ?? _colorOptions.first;
    _hasCustomColorOverride = s != null;

    if (s != null) {
      final matchedSubject = catalog.findSubject(
        subjectId: s.subjectId,
        subjectName: s.subject,
      );
      if (matchedSubject != null) {
        _selectedSubjectValue = matchedSubject.id;
      } else if (s.subject.trim().isNotEmpty) {
        _legacySubjectName = s.subject.trim();
        _selectedSubjectValue = _legacySubjectSentinel;
      }

      if (s.teacherId != null && s.teacherId!.isNotEmpty) {
        final matchedTeacher = catalog.teacherById(s.teacherId!);
        if (matchedTeacher != null) {
          _selectedTeacherValue = matchedTeacher.id;
        } else if (s.teacherName != null && s.teacherName!.trim().isNotEmpty) {
          _legacyTeacherName = s.teacherName!.trim();
          _selectedTeacherValue = _deletedTeacherSentinel;
        }
      } else if (s.teacherName != null && s.teacherName!.trim().isNotEmpty) {
        final target = s.teacherName!.trim().toLowerCase();
        TeacherModel? byName;
        for (final t in catalog.teachers) {
          if (t.name.trim().toLowerCase() == target) {
            byName = t;
            break;
          }
        }
        if (byName != null) {
          _selectedTeacherValue = byName.id;
        } else {
          _legacyTeacherName = s.teacherName!.trim();
          _selectedTeacherValue = _deletedTeacherSentinel;
        }
      }
    }
  }

  @override
  void dispose() {
    _roomController.dispose();
    super.dispose();
  }

  String _formatTime(TimeOfDay t) {
    final period = t.period == DayPeriod.am ? 'AM' : 'PM';
    final h = t.hourOfPeriod == 0 ? 12 : t.hourOfPeriod;
    final m = t.minute.toString().padLeft(2, '0');
    return '$h:$m $period';
  }

  List<DropdownMenuItem<String>> _buildSubjectItems(
    CatalogProvider catalog,
    bool isDark,
  ) {
    final items = <DropdownMenuItem<String>>[];

    if (_legacySubjectName != null && _selectedSubjectValue == _legacySubjectSentinel) {
      final fallbackSub = SubjectModel(
        id: _legacySubjectSentinel,
        name: _legacySubjectName!,
        iconKey: 'general',
        colorValue: _colorValue,
      );
      items.add(
        DropdownMenuItem<String>(
          value: _legacySubjectSentinel,
          child: Row(
            children: [
              SubjectAvatar(subject: fallbackSub, size: 22, borderRadius: 6),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  '${_legacySubjectName!} (Legacy)',
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 13.5),
                ),
              ),
            ],
          ),
        ),
      );
    }

    for (final sub in catalog.subjects) {
      items.add(
        DropdownMenuItem<String>(
          value: sub.id,
          child: Row(
            children: [
              SubjectAvatar(subject: sub, size: 22, borderRadius: 6),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  sub.name,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 13.5),
                ),
              ),
            ],
          ),
        ),
      );
    }

    return items;
  }

  List<DropdownMenuItem<String?>> _buildTeacherItems(
    CatalogProvider catalog,
    SubjectModel? selectedSubject,
    AppPalette palette,
    Color primary,
  ) {
    final mutedColor = palette.textMuted;
    final items = <DropdownMenuItem<String?>>[
      DropdownMenuItem<String?>(
        value: null,
        child: Row(
          children: [
            Icon(Icons.person_off_outlined, size: 17, color: mutedColor),
            const SizedBox(width: 8),
            const Expanded(
              child: Text(
                'No teacher',
                overflow: TextOverflow.ellipsis,
                style: TextStyle(fontSize: 13.5),
              ),
            ),
          ],
        ),
      ),
    ];

    if (_legacyTeacherName != null && _selectedTeacherValue == _deletedTeacherSentinel) {
      items.add(
        DropdownMenuItem<String?>(
          value: _deletedTeacherSentinel,
          child: Row(
            children: [
              Icon(Icons.person_outline_rounded, size: 17, color: mutedColor),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  '${_legacyTeacherName!} (Removed)',
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 13.5),
                ),
              ),
            ],
          ),
        ),
      );
    }

    DropdownMenuItem<String?> buildTeacherRow(TeacherModel teacher) {
      return DropdownMenuItem<String?>(
        value: teacher.id,
        child: Row(
          children: [
            TeacherAvatar(teacher: teacher, size: 22),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                teacher.name,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 13.5),
              ),
            ),
          ],
        ),
      );
    }

    DropdownMenuItem<String?> buildHeader(String value, String label) {
      return DropdownMenuItem<String?>(
        value: value,
        enabled: false,
        child: Text(
          label,
          overflow: TextOverflow.ellipsis,
          style: TextStyle(
            fontSize: 11,
            fontWeight: FontWeight.w700,
            color: primary,
          ),
        ),
      );
    }

    final allTeachers = catalog.teachers;
    if (selectedSubject != null) {
      final assigned = allTeachers
          .where((t) => t.subjectIds.contains(selectedSubject.id))
          .toList();
      final others = allTeachers
          .where((t) => !t.subjectIds.contains(selectedSubject.id))
          .toList();

      if (assigned.isNotEmpty) {
        items.add(buildHeader(_headerAssignedSentinel, 'Assigned to ${selectedSubject.name}'));
        items.addAll(assigned.map(buildTeacherRow));
      }
      if (others.isNotEmpty) {
        if (assigned.isNotEmpty) {
          items.add(buildHeader(_headerOthersSentinel, 'Other Teachers'));
        }
        items.addAll(others.map(buildTeacherRow));
      }
    } else {
      items.addAll(allTeachers.map(buildTeacherRow));
    }

    return items;
  }

  Future<void> _showQuickAddSubjectDialog(
    BuildContext context,
    CatalogProvider catalog,
  ) async {
    final created = await showDialog<SubjectModel>(
      context: context,
      builder: (_) => _QuickAddSubjectDialog(catalog: catalog),
    );

    if (created != null && mounted) {
      setState(() {
        _selectedSubjectValue = created.id;
        _legacySubjectName = null;
        if (widget.existingSession == null && !_hasCustomColorOverride && created.colorValue != null) {
          _colorValue = created.colorValue!;
        }
      });
    }
  }

  Future<void> _showQuickAddTeacherDialog(
    BuildContext context,
    CatalogProvider catalog,
    SubjectModel? selectedSubject,
  ) async {
    final created = await showDialog<TeacherModel>(
      context: context,
      builder: (_) => _QuickAddTeacherDialog(
        catalog: catalog,
        selectedSubject: selectedSubject,
      ),
    );

    if (created != null && mounted) {
      setState(() {
        _selectedTeacherValue = created.id;
        _legacyTeacherName = null;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final catalog = context.watch<CatalogProvider>();
    final usePoints = context.watch<SettingsProvider>().usePointsSystem;
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;

    final subjectItems = _buildSubjectItems(catalog, isDark);
    final effectiveSubjectValue = subjectItems.any((item) => item.value == _selectedSubjectValue)
        ? _selectedSubjectValue
        : null;
    final selectedSubject = effectiveSubjectValue != null && effectiveSubjectValue != _legacySubjectSentinel
        ? catalog.subjectById(effectiveSubjectValue)
        : null;

    final teacherItems = _buildTeacherItems(catalog, selectedSubject, palette, primary);
    final effectiveTeacherValue = teacherItems.any(
      (item) => item.enabled && item.value == _selectedTeacherValue,
    )
        ? _selectedTeacherValue
        : null;

    const days = [
      MapEntry(1, 'Monday'),
      MapEntry(2, 'Tuesday'),
      MapEntry(3, 'Wednesday'),
      MapEntry(4, 'Thursday'),
      MapEntry(5, 'Friday'),
      MapEntry(6, 'Saturday'),
      MapEntry(7, 'Sunday'),
    ];

    return Dialog(
      insetPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24),
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Form(
          key: _formKey,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                widget.existingSession == null ? 'Add Class to Routine' : 'Edit Class',
                style: const TextStyle(
                  fontFamily: 'Lexend',
                  fontSize: 19,
                  fontWeight: FontWeight.w700,
                ),
              ),
              const SizedBox(height: 16),

              // Subject Selector
              DropdownButtonFormField<String>(
                value: effectiveSubjectValue,
                isExpanded: true,
                isDense: true,
                itemHeight: 48,
                menuMaxHeight: 320,
                borderRadius: BorderRadius.circular(16),
                dropdownColor: palette.surface,
                icon: const Icon(Icons.keyboard_arrow_down_rounded),
                decoration: InputDecoration(
                  labelText: 'Subject *',
                  hintText: catalog.subjects.isEmpty ? 'Tap + Add Subject below' : 'Select a subject',
                  isDense: true,
                  contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                ),
                items: subjectItems,
                onChanged: (val) {
                  setState(() {
                    _selectedSubjectValue = val;
                    if (val != null && val != _legacySubjectSentinel) {
                      final sub = catalog.subjectById(val);
                      if (widget.existingSession == null &&
                          !_hasCustomColorOverride &&
                          sub?.colorValue != null) {
                        _colorValue = sub!.colorValue!;
                      }
                    }
                  });
                },
                validator: (val) {
                  if (val == null || val.isEmpty) {
                    return 'Please select or add a subject';
                  }
                  return null;
                },
              ),
              Align(
                alignment: Alignment.centerRight,
                child: TextButton.icon(
                  style: TextButton.styleFrom(
                    visualDensity: VisualDensity.compact,
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                  ),
                  icon: const Icon(Icons.add_rounded, size: 16),
                  label: const Text('Add Subject', style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
                  onPressed: () => _showQuickAddSubjectDialog(context, catalog),
                ),
              ),
              const SizedBox(height: 6),

              // Teacher Selector (Optional)
              DropdownButtonFormField<String?>(
                value: effectiveTeacherValue,
                isExpanded: true,
                isDense: true,
                itemHeight: 48,
                menuMaxHeight: 320,
                borderRadius: BorderRadius.circular(16),
                dropdownColor: palette.surface,
                icon: const Icon(Icons.keyboard_arrow_down_rounded),
                decoration: InputDecoration(
                  labelText: 'Teacher (Optional)',
                  isDense: true,
                  contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                ),
                items: teacherItems,
                onChanged: (val) {
                  if (val == _headerAssignedSentinel || val == _headerOthersSentinel) return;
                  setState(() => _selectedTeacherValue = val);
                },
              ),
              Align(
                alignment: Alignment.centerRight,
                child: TextButton.icon(
                  style: TextButton.styleFrom(
                    visualDensity: VisualDensity.compact,
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                  ),
                  icon: const Icon(Icons.person_add_alt_1_rounded, size: 15),
                  label: const Text('Add Teacher', style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
                  onPressed: () => _showQuickAddTeacherDialog(context, catalog, selectedSubject),
                ),
              ),
              const SizedBox(height: 6),

              // Room / Location
              TextFormField(
                controller: _roomController,
                decoration: const InputDecoration(
                  labelText: 'Room / Hall (Optional)',
                  hintText: 'e.g. Hall 402, Lab 3',
                ),
              ),
              const SizedBox(height: 14),

              // Day of Week
              DropdownButtonFormField<int>(
                value: _dayOfWeek,
                isDense: true,
                itemHeight: 48,
                menuMaxHeight: 320,
                borderRadius: BorderRadius.circular(16),
                dropdownColor: palette.surface,
                icon: const Icon(Icons.keyboard_arrow_down_rounded),
                decoration: InputDecoration(
                  labelText: 'Day of Week',
                  isDense: true,
                  contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
                ),
                items: days.map((d) {
                  return DropdownMenuItem(value: d.key, child: Text(d.value));
                }).toList(),
                onChanged: (val) {
                  if (val != null) setState(() => _dayOfWeek = val);
                },
              ),
              const SizedBox(height: 14),

              // Timing (Start & End)
              Row(
                children: [
                  Expanded(
                    child: InkWell(
                      onTap: () async {
                        final picked = await showTimePicker(context: context, initialTime: _startTime);
                        if (picked != null) setState(() => _startTime = picked);
                      },
                      borderRadius: BorderRadius.circular(12),
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                        decoration: BoxDecoration(
                          color: palette.surfaceSubtle,
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(color: palette.border),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text('Start Time', style: TextStyle(fontSize: 11)),
                            const SizedBox(height: 2),
                            Text(_formatTime(_startTime), style: const TextStyle(fontWeight: FontWeight.w700)),
                          ],
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: InkWell(
                      onTap: () async {
                        final picked = await showTimePicker(context: context, initialTime: _endTime);
                        if (picked != null) setState(() => _endTime = picked);
                      },
                      borderRadius: BorderRadius.circular(12),
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                        decoration: BoxDecoration(
                          color: palette.surfaceSubtle,
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(color: palette.border),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text('End Time', style: TextStyle(fontSize: 11)),
                            const SizedBox(height: 2),
                            Text(_formatTime(_endTime), style: const TextStyle(fontWeight: FontWeight.w700)),
                          ],
                        ),
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 16),

              // Default Points / Weight (1 to 5)
              if (usePoints) ...[
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Expanded(
                      child: Text('Default Attendance Points', style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
                    ),
                    Text('${_defaultPoints.toInt()} pt${_defaultPoints > 1 ? "s" : ""}',
                        style: TextStyle(fontWeight: FontWeight.w700, color: primary)),
                  ],
                ),
                const SizedBox(height: 6),
                Row(
                  children: [1.0, 2.0, 3.0, 4.0, 5.0].map((pt) {
                    final isSel = _defaultPoints == pt;
                    return Expanded(
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 2),
                        child: ChoiceChip(
                          label: Center(child: Text('${pt.toInt()}')),
                          selected: isSel,
                          selectedColor: primary,
                          labelStyle: TextStyle(
                            color: isSel ? palette.onAccent : palette.textPrimary,
                            fontWeight: isSel ? FontWeight.w700 : FontWeight.w500,
                          ),
                          onSelected: (val) {
                            if (val) setState(() => _defaultPoints = pt);
                          },
                        ),
                      ),
                    );
                  }).toList(),
                ),
                const SizedBox(height: 16),
              ],

              // Color Tag & Color Picker Wheel
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  const Text('Color Accent', style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
                  TextButton.icon(
                    style: TextButton.styleFrom(
                      visualDensity: VisualDensity.compact,
                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                    ),
                    icon: const Icon(Icons.colorize_rounded, size: 15),
                    label: const Text('Color Wheel', style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
                    onPressed: () async {
                      final picked = await ColorWheelPicker.show(context, initialColor: Color(_colorValue));
                      if (picked != null) {
                        setState(() {
                          _colorValue = picked.value;
                          _hasCustomColorOverride = true;
                        });
                      }
                    },
                  ),
                ],
              ),
              const SizedBox(height: 8),
              Builder(
                builder: (context) {
                  final swatchWrap = Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      ..._colorOptions.map((c) {
                        final isSel = _colorValue == c;
                        return GestureDetector(
                          onTap: () => setState(() {
                            _colorValue = c;
                            _hasCustomColorOverride = true;
                          }),
                          child: Container(
                            width: 32,
                            height: 32,
                            decoration: BoxDecoration(
                              color: Color(c),
                              shape: BoxShape.circle,
                              border: Border.all(
                                color: isSel ? Colors.white : Colors.transparent,
                                width: 2.5,
                              ),
                              boxShadow: isSel
                                  ? [
                                      BoxShadow(
                                        color: Color(c).withOpacity(0.5),
                                        blurRadius: 6,
                                        spreadRadius: 1,
                                      )
                                    ]
                                  : null,
                            ),
                            child: isSel ? const Icon(Icons.check, size: 18, color: Colors.white) : null,
                          ),
                        );
                      }),
                      if (!_colorOptions.contains(_colorValue))
                        GestureDetector(
                          onTap: () async {
                            final picked = await ColorWheelPicker.show(context, initialColor: Color(_colorValue));
                            if (picked != null) {
                              setState(() {
                                _colorValue = picked.value;
                                _hasCustomColorOverride = true;
                              });
                            }
                          },
                          child: Container(
                            width: 32,
                            height: 32,
                            decoration: BoxDecoration(
                              color: Color(_colorValue),
                              shape: BoxShape.circle,
                              border: Border.all(
                                color: Colors.white,
                                width: 2.5,
                              ),
                              boxShadow: [
                                BoxShadow(
                                  color: Color(_colorValue).withOpacity(0.5),
                                  blurRadius: 6,
                                  spreadRadius: 1,
                                ),
                              ],
                            ),
                            child: const Icon(Icons.check, size: 18, color: Colors.white),
                          ),
                        ),
                      GestureDetector(
                        onTap: () async {
                          final picked = await ColorWheelPicker.show(context, initialColor: Color(_colorValue));
                          if (picked != null) {
                            setState(() {
                              _colorValue = picked.value;
                              _hasCustomColorOverride = true;
                            });
                          }
                        },
                        child: Container(
                          width: 32,
                          height: 32,
                          decoration: BoxDecoration(
                            gradient: const SweepGradient(
                              colors: [
                                Color(0xFFFF0000),
                                Color(0xFFFFFF00),
                                Color(0xFF00FF00),
                                Color(0xFF00FFFF),
                                Color(0xFF0000FF),
                                Color(0xFFFF00FF),
                                Color(0xFFFF0000),
                              ],
                            ),
                            shape: BoxShape.circle,
                            border: Border.all(
                              color: palette.border,
                              width: 1.5,
                            ),
                          ),
                          child: const Center(
                            child: Icon(Icons.palette_outlined, size: 16, color: Colors.white),
                          ),
                        ),
                      ),
                    ],
                  );
                  return palette.focusMode
                      ? ColorFiltered(colorFilter: AppPalette.grayscaleFilter, child: swatchWrap)
                      : swatchWrap;
                },
              ),
              const SizedBox(height: 20),

              // Actions
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(
                    onPressed: () => Navigator.of(context).pop(),
                    child: const Text('Cancel'),
                  ),
                  const SizedBox(width: 8),
                  ElevatedButton(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: primary,
                      foregroundColor: palette.onAccent,
                    ),
                    onPressed: () async {
                      if (!(_formKey.currentState?.validate() ?? false)) return;

                      late final String resolvedSubjectName;
                      String? resolvedSubjectId;

                      if (effectiveSubjectValue == _legacySubjectSentinel) {
                        resolvedSubjectName = _legacySubjectName ?? '';
                        resolvedSubjectId = null;
                      } else {
                        final subjectObj = catalog.subjectById(effectiveSubjectValue!);
                        if (subjectObj == null) return;
                        resolvedSubjectName = subjectObj.name;
                        resolvedSubjectId = subjectObj.id;
                      }

                      String? resolvedTeacherId;
                      String? resolvedTeacherName;

                      if (effectiveTeacherValue == _deletedTeacherSentinel) {
                        resolvedTeacherId = widget.existingSession?.teacherId;
                        resolvedTeacherName = _legacyTeacherName;
                      } else if (effectiveTeacherValue != null) {
                        final teacherObj = catalog.teacherById(effectiveTeacherValue);
                        if (teacherObj != null) {
                          resolvedTeacherId = teacherObj.id;
                          resolvedTeacherName = teacherObj.name;
                          if (resolvedSubjectId != null) {
                            await catalog.linkSubjectToTeacher(
                              teacherId: teacherObj.id,
                              subjectId: resolvedSubjectId,
                            );
                          }
                        }
                      }

                      final session = ClassSession(
                        id: widget.existingSession?.id ?? 'cs_${DateTime.now().millisecondsSinceEpoch}',
                        subject: resolvedSubjectName,
                        subjectId: resolvedSubjectId,
                        teacherId: resolvedTeacherId,
                        teacherName: resolvedTeacherName,
                        room: _roomController.text.trim(),
                        dayOfWeek: _dayOfWeek,
                        startHour: _startTime.hour,
                        startMinute: _startTime.minute,
                        endHour: _endTime.hour,
                        endMinute: _endTime.minute,
                        defaultPoints: _defaultPoints,
                        colorValue: _colorValue,
                      );
                      widget.onSave(session);
                      if (context.mounted) Navigator.of(context).pop();
                    },
                    child: Text(widget.existingSession == null ? 'Add Class' : 'Save Changes'),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _QuickAddSubjectDialog extends StatefulWidget {
  final CatalogProvider catalog;

  const _QuickAddSubjectDialog({required this.catalog});

  @override
  State<_QuickAddSubjectDialog> createState() => _QuickAddSubjectDialogState();
}

class _QuickAddSubjectDialogState extends State<_QuickAddSubjectDialog> {
  late final TextEditingController _nameController;
  String _selectedIconKey = CatalogIcons.subjectPresets.first.key;
  int? _selectedColorValue;
  String? _nameError;
  bool _isSaving = false;

  @override
  void initState() {
    super.initState();
    _nameController = TextEditingController();
  }

  @override
  void dispose() {
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    return AlertDialog(
      title: const Text(
        'Quick Add Subject',
        style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
      ),
      content: SizedBox(
        width: double.maxFinite,
        child: SingleChildScrollView(
          padding: const EdgeInsets.only(top: 8),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              TextField(
                controller: _nameController,
                autofocus: true,
                textCapitalization: TextCapitalization.words,
                decoration: InputDecoration(
                  labelText: 'Subject Name',
                  hintText: 'e.g. Operating Systems',
                  errorText: _nameError,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                onChanged: (_) {
                  if (_nameError != null) {
                    setState(() => _nameError = null);
                  }
                },
              ),
              const SizedBox(height: 14),
              const Text(
                'Icon',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 12),
              ),
              const SizedBox(height: 8),
              SubjectIconPicker(
                selectedIconKey: _selectedIconKey,
                colorValue: _selectedColorValue,
                onSelected: (key) => setState(() => _selectedIconKey = key),
              ),
              const SizedBox(height: 14),
              const Text(
                'Color (Optional)',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 12),
              ),
              const SizedBox(height: 8),
              Builder(
                builder: (context) {
                  final paletteWrap = Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: CatalogIcons.subjectColorPalette.map((hex) {
                      final isSel = _selectedColorValue == hex;
                      return GestureDetector(
                        onTap: () => setState(() {
                          _selectedColorValue = isSel ? null : hex;
                        }),
                        child: Container(
                          width: 26,
                          height: 26,
                          decoration: BoxDecoration(
                            color: Color(hex),
                            shape: BoxShape.circle,
                            border: Border.all(
                              color: isSel ? palette.textPrimary : Colors.transparent,
                              width: 2,
                            ),
                          ),
                          child: isSel
                              ? const Icon(Icons.check, size: 14, color: Colors.white)
                              : null,
                        ),
                      );
                    }).toList(),
                  );
                  return palette.focusMode
                      ? ColorFiltered(colorFilter: AppPalette.grayscaleFilter, child: paletteWrap)
                      : paletteWrap;
                },
              ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _isSaving ? null : () => Navigator.of(context).pop(),
          child: const Text('Cancel'),
        ),
        ElevatedButton(
          style: ElevatedButton.styleFrom(
            backgroundColor: primary,
            foregroundColor: palette.onAccent,
          ),
          onPressed: _isSaving
              ? null
              : () async {
                  final trimmed = _nameController.text.trim();
                  if (trimmed.isEmpty) {
                    setState(() => _nameError = 'Subject name is required');
                    return;
                  }
                  setState(() => _isSaving = true);
                  final sub = await widget.catalog.addSubject(
                    name: trimmed,
                    iconKey: _selectedIconKey,
                    colorValue: _selectedColorValue,
                  );
                  if (mounted) Navigator.of(context).pop(sub);
                },
          child: const Text('Add Subject'),
        ),
      ],
    );
  }
}

class _QuickAddTeacherDialog extends StatefulWidget {
  final CatalogProvider catalog;
  final SubjectModel? selectedSubject;

  const _QuickAddTeacherDialog({
    required this.catalog,
    this.selectedSubject,
  });

  @override
  State<_QuickAddTeacherDialog> createState() => _QuickAddTeacherDialogState();
}

class _QuickAddTeacherDialogState extends State<_QuickAddTeacherDialog> {
  late final TextEditingController _nameController;
  String _defaultIcon = 'male';
  String? _nameError;
  bool _isSaving = false;

  @override
  void initState() {
    super.initState();
    _nameController = TextEditingController();
  }

  @override
  void dispose() {
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    return AlertDialog(
      title: const Text(
        'Quick Add Teacher',
        style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
      ),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          TextField(
            controller: _nameController,
            autofocus: true,
            textCapitalization: TextCapitalization.words,
            decoration: InputDecoration(
              labelText: 'Teacher Name',
              hintText: 'e.g. Prof. R. Verma',
              errorText: _nameError,
              border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
            ),
            onChanged: (_) {
              if (_nameError != null) {
                setState(() => _nameError = null);
              }
            },
          ),
          const SizedBox(height: 14),
          const Text(
            'Default Icon',
            style: TextStyle(fontWeight: FontWeight.w700, fontSize: 12),
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: ChoiceChip(
                  showCheckmark: false,
                  avatar: Icon(
                    Icons.man_rounded,
                    size: 18,
                    color: _defaultIcon == 'male' ? palette.onAccent : primary,
                  ),
                  label: const Center(child: Text('Male')),
                  selected: _defaultIcon == 'male',
                  selectedColor: primary,
                  labelStyle: TextStyle(
                    fontWeight: FontWeight.w600,
                    color: _defaultIcon == 'male'
                        ? palette.onAccent
                        : palette.textPrimary,
                  ),
                  onSelected: (_) => setState(() => _defaultIcon = 'male'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: ChoiceChip(
                  showCheckmark: false,
                  avatar: Icon(
                    Icons.woman_rounded,
                    size: 18,
                    color: _defaultIcon == 'female'
                        ? palette.onAccent
                        : (palette.focusMode ? primary : const Color(0xFFF9A8D4)),
                  ),
                  label: const Center(child: Text('Female')),
                  selected: _defaultIcon == 'female',
                  selectedColor: primary,
                  labelStyle: TextStyle(
                    fontWeight: FontWeight.w600,
                    color: _defaultIcon == 'female'
                        ? palette.onAccent
                        : palette.textPrimary,
                  ),
                  onSelected: (_) => setState(() => _defaultIcon = 'female'),
                ),
              ),
            ],
          ),
          if (widget.selectedSubject != null) ...[
            const SizedBox(height: 10),
            Text(
              'Will be linked to "${widget.selectedSubject!.name}" automatically.',
              style: TextStyle(
                fontSize: 11.5,
                color: palette.textSecondary,
              ),
            ),
          ],
        ],
      ),
      actions: [
        TextButton(
          onPressed: _isSaving ? null : () => Navigator.of(context).pop(),
          child: const Text('Cancel'),
        ),
        ElevatedButton(
          style: ElevatedButton.styleFrom(
            backgroundColor: primary,
            foregroundColor: palette.onAccent,
          ),
          onPressed: _isSaving
              ? null
              : () async {
                  final trimmed = _nameController.text.trim();
                  if (trimmed.isEmpty) {
                    setState(() => _nameError = 'Teacher name is required');
                    return;
                  }
                  setState(() => _isSaving = true);
                  final teacher = await widget.catalog.addTeacher(
                    name: trimmed,
                    defaultIcon: _defaultIcon,
                    subjectIds: widget.selectedSubject != null ? [widget.selectedSubject!.id] : const [],
                  );
                  if (mounted) Navigator.of(context).pop(teacher);
                },
          child: const Text('Add Teacher'),
        ),
      ],
    );
  }
}
