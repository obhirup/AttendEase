import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'package:provider/provider.dart';
import '../../../models/subject.dart';
import '../../../models/teacher.dart';
import '../../../providers/catalog_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/catalog_icons.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class SubjectsTeachersScreen extends StatefulWidget {
  const SubjectsTeachersScreen({super.key});

  @override
  State<SubjectsTeachersScreen> createState() => _SubjectsTeachersScreenState();
}

class _SubjectsTeachersScreenState extends State<SubjectsTeachersScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tabController;
  final ImagePicker _picker = ImagePicker();

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this)
      ..addListener(() {
        if (mounted) setState(() {});
      });
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  Future<String?> _pickAndPersistPhoto(
    BuildContext context,
    CatalogProvider catalog, {
    required String prefix,
  }) async {
    try {
      final picked = await _picker.pickImage(
        source: ImageSource.gallery,
        maxWidth: 512,
        maxHeight: 512,
        imageQuality: 85,
      );
      if (picked == null) return null;
      return await catalog.persistPickedImage(picked, prefix: prefix);
    } catch (e) {
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Could not pick image: $e')),
        );
      }
      return null;
    }
  }

  void _openSubjectDialog(BuildContext context, CatalogProvider catalog, {SubjectModel? existing}) {
    showDialog<void>(
      context: context,
      builder: (_) => _SubjectEditorDialog(
        catalog: catalog,
        existing: existing,
        onPickPhoto: (dialogContext) => _pickAndPersistPhoto(dialogContext, catalog, prefix: 'subject'),
      ),
    );
  }

  void _openTeacherDialog(BuildContext context, CatalogProvider catalog, {TeacherModel? existing}) {
    showDialog<void>(
      context: context,
      builder: (_) => _TeacherEditorDialog(
        catalog: catalog,
        existing: existing,
        onPickPhoto: (dialogContext) => _pickAndPersistPhoto(dialogContext, catalog, prefix: 'teacher'),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final catalog = context.watch<CatalogProvider>();
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final isSubjectsTab = _tabController.index == 0;

    return Scaffold(
      appBar: GradientAppBar(
        title: const Text(
          'Subjects & Teachers',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        bottom: TabBar(
          controller: _tabController,
          labelColor: primary,
          unselectedLabelColor: palette.textSecondary,
          indicatorColor: primary,
          dividerColor: Colors.transparent,
          dividerHeight: 0,
          labelStyle: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
          tabs: const [
            Tab(icon: Icon(Icons.menu_book_rounded, size: 18), text: 'Subjects'),
            Tab(icon: Icon(Icons.people_alt_rounded, size: 18), text: 'Teachers'),
          ],
        ),
      ),
      body: TabBarView(
        controller: _tabController,
        children: [
          _buildSubjectsTab(context, catalog, palette, primary),
          _buildTeachersTab(context, catalog, palette, primary),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () {
          if (isSubjectsTab) {
            _openSubjectDialog(context, catalog);
          } else {
            _openTeacherDialog(context, catalog);
          }
        },
        icon: const Icon(Icons.add_rounded),
        label: Text(isSubjectsTab ? 'Add Subject' : 'Add Teacher'),
      ),
    );
  }

  Widget _buildSubjectsTab(
    BuildContext context,
    CatalogProvider catalog,
    AppPalette palette,
    Color primary,
  ) {
    final subjects = catalog.subjects;

    if (subjects.isEmpty) {
      return _buildEmptyState(
        context,
        icon: Icons.menu_book_rounded,
        title: 'No Subjects Yet',
        subtitle: 'Add your courses with custom icons, colors, or photos to organize teachers and schedules.',
        actionLabel: 'Add First Subject',
        onAction: () => _openSubjectDialog(context, catalog),
      );
    }

    return ListView.separated(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 96),
      itemCount: subjects.length,
      separatorBuilder: (_, __) => const SizedBox(height: 12),
      itemBuilder: (context, index) {
        final subject = subjects[index];
        final assignedTeachers = catalog.teachersForSubject(subject.id);
        final teacherSummary = assignedTeachers.isEmpty
            ? 'No teacher assigned'
            : '${assignedTeachers.length} ${assignedTeachers.length == 1 ? 'teacher' : 'teachers'}: '
                '${assignedTeachers.map((t) => t.name).join(', ')}';

        return ClaudeCard(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Row(
            children: [
              SubjectAvatar(subject: subject, size: 48),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      subject.name,
                      style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                    ),
                    const SizedBox(height: 3),
                    Text(
                      teacherSummary,
                      style: TextStyle(
                        fontSize: 12,
                        color: palette.textSecondary,
                      ),
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                ),
              ),
              IconButton(
                tooltip: 'Edit subject',
                icon: Icon(Icons.edit_outlined, color: primary, size: 20),
                onPressed: () => _openSubjectDialog(context, catalog, existing: subject),
              ),
              IconButton(
                tooltip: 'Delete subject',
                icon: Icon(Icons.delete_outline_rounded, color: palette.alert, size: 20),
                onPressed: () => _confirmDeleteSubject(context, catalog, subject),
              ),
            ],
          ),
        );
      },
    );
  }

  Widget _buildTeachersTab(
    BuildContext context,
    CatalogProvider catalog,
    AppPalette palette,
    Color primary,
  ) {
    final teachers = catalog.teachers;

    if (teachers.isEmpty) {
      return _buildEmptyState(
        context,
        icon: Icons.people_alt_rounded,
        title: 'No Teachers Yet',
        subtitle: 'Add instructors with a default icon or photo and assign one or more subjects.',
        actionLabel: 'Add First Teacher',
        onAction: () => _openTeacherDialog(context, catalog),
      );
    }

    return ListView.separated(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 96),
      itemCount: teachers.length,
      separatorBuilder: (_, __) => const SizedBox(height: 12),
      itemBuilder: (context, index) {
        final teacher = teachers[index];
        final assignedSubjects = catalog.subjectsForTeacher(teacher);

        return ClaudeCard(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  TeacherAvatar(teacher: teacher, size: 48),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          teacher.name,
                          style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                        ),
                        const SizedBox(height: 2),
                        Text(
                          assignedSubjects.isEmpty
                              ? 'No subjects assigned'
                              : '${assignedSubjects.length} ${assignedSubjects.length == 1 ? 'subject' : 'subjects'} assigned',
                          style: TextStyle(
                            fontSize: 12,
                            color: palette.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    tooltip: 'Edit teacher',
                    icon: Icon(Icons.edit_outlined, color: primary, size: 20),
                    onPressed: () => _openTeacherDialog(context, catalog, existing: teacher),
                  ),
                  IconButton(
                    tooltip: 'Delete teacher',
                    icon: Icon(Icons.delete_outline_rounded, color: palette.alert, size: 20),
                    onPressed: () => _confirmDeleteTeacher(context, catalog, teacher),
                  ),
                ],
              ),
              if (assignedSubjects.isNotEmpty) ...[
                const SizedBox(height: 10),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: assignedSubjects.map((sub) {
                    final chipColor = palette.focusMode
                        ? primary
                        : (sub.colorValue != null ? Color(sub.colorValue!) : primary);
                    return Container(
                      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                      decoration: BoxDecoration(
                        color: chipColor.withOpacity(0.14),
                        borderRadius: BorderRadius.circular(10),
                        border: Border.all(color: chipColor.withOpacity(0.35), width: 1),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(
                            CatalogIcons.subjectIconForKey(sub.iconKey),
                            size: 13,
                            color: chipColor,
                          ),
                          const SizedBox(width: 5),
                          Text(
                            sub.name,
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w600,
                              color: palette.textPrimary,
                            ),
                          ),
                        ],
                      ),
                    );
                  }).toList(),
                ),
              ],
            ],
          ),
        );
      },
    );
  }

  Widget _buildEmptyState(
    BuildContext context, {
    required IconData icon,
    required String title,
    required String subtitle,
    required String actionLabel,
    required VoidCallback onAction,
  }) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: ClaudeCard(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 56,
                height: 56,
                decoration: BoxDecoration(
                  color: primary.withOpacity(0.12),
                  shape: BoxShape.circle,
                ),
                child: Icon(icon, color: primary, size: 28),
              ),
              const SizedBox(height: 14),
              Text(
                title,
                style: const TextStyle(fontFamily: 'Lexend', fontSize: 17, fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 6),
              Text(
                subtitle,
                textAlign: TextAlign.center,
                style: TextStyle(
                  fontSize: 13,
                  color: palette.textSecondary,
                ),
              ),
              const SizedBox(height: 18),
              ElevatedButton.icon(
                style: ElevatedButton.styleFrom(
                  backgroundColor: primary,
                  foregroundColor: palette.onAccent,
                ),
                onPressed: onAction,
                icon: const Icon(Icons.add_rounded, size: 18),
                label: Text(actionLabel),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _confirmDeleteSubject(
    BuildContext context,
    CatalogProvider catalog,
    SubjectModel subject,
  ) async {
    final assignedCount = catalog.teachersForSubject(subject.id).length;
    final extraNote = assignedCount > 0
        ? ' It will also be unassigned from $assignedCount ${assignedCount == 1 ? 'teacher' : 'teachers'}.'
        : '';

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text(
          'Delete Subject?',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        content: Text('Delete "${subject.name}"?$extraNote'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: const Text('Cancel'),
          ),
          ElevatedButton(
            style: ElevatedButton.styleFrom(
              backgroundColor: AppPalette.of(ctx).alert,
              foregroundColor: AppPalette.of(ctx).alert.computeLuminance() > 0.5
                  ? Colors.black
                  : Colors.white,
            ),
            onPressed: () => Navigator.of(ctx).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      await catalog.deleteSubject(subject.id);
    }
  }

  Future<void> _confirmDeleteTeacher(
    BuildContext context,
    CatalogProvider catalog,
    TeacherModel teacher,
  ) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text(
          'Delete Teacher?',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
        content: Text('Remove "${teacher.name}" from your teachers list?'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: const Text('Cancel'),
          ),
          ElevatedButton(
            style: ElevatedButton.styleFrom(
              backgroundColor: AppPalette.of(ctx).alert,
              foregroundColor: AppPalette.of(ctx).alert.computeLuminance() > 0.5
                  ? Colors.black
                  : Colors.white,
            ),
            onPressed: () => Navigator.of(ctx).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      await catalog.deleteTeacher(teacher.id);
    }
  }
}

class _SubjectEditorDialog extends StatefulWidget {
  final CatalogProvider catalog;
  final SubjectModel? existing;
  final Future<String?> Function(BuildContext dialogContext) onPickPhoto;

  const _SubjectEditorDialog({
    required this.catalog,
    required this.onPickPhoto,
    this.existing,
  });

  @override
  State<_SubjectEditorDialog> createState() => _SubjectEditorDialogState();
}

class _SubjectEditorDialogState extends State<_SubjectEditorDialog> {
  late final TextEditingController _nameController;
  late String _selectedIconKey;
  String? _selectedImagePath;
  int? _selectedColorValue;
  final List<String> _stagedTempImages = [];
  bool _saved = false;
  bool _isSaving = false;
  String? _nameError;

  @override
  void initState() {
    super.initState();
    _nameController = TextEditingController(text: widget.existing?.name ?? '');
    _selectedIconKey = widget.existing?.iconKey ?? CatalogIcons.subjectPresets.first.key;
    _selectedImagePath = widget.existing?.imagePath;
    _selectedColorValue = widget.existing?.colorValue;
  }

  @override
  void dispose() {
    for (final tempPath in _stagedTempImages) {
      if (!_saved || tempPath != _selectedImagePath) {
        widget.catalog.deleteManagedImage(tempPath);
      }
    }
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final previewSubject = SubjectModel(
      id: widget.existing?.id ?? 'preview',
      name: _nameController.text.trim(),
      iconKey: _selectedIconKey,
      imagePath: _selectedImagePath,
      colorValue: _selectedColorValue,
    );

    return AlertDialog(
      title: Text(
        widget.existing == null ? 'Add Subject' : 'Edit Subject',
        style: const TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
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
                autofocus: widget.existing == null,
                textCapitalization: TextCapitalization.words,
                decoration: InputDecoration(
                  labelText: 'Subject Name',
                  hintText: 'e.g. Data Structures',
                  errorText: _nameError,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                onChanged: (_) {
                  if (_nameError != null) {
                    setState(() => _nameError = null);
                  }
                },
              ),
              const SizedBox(height: 16),
              _PhotoPickerRow(
                preview: SubjectAvatar(subject: previewSubject, size: 52),
                hasPhoto: CatalogIcons.hasValidImageFile(_selectedImagePath),
                onPickPhoto: () async {
                  final newPath = await widget.onPickPhoto(context);
                  if (newPath != null && mounted) {
                    _stagedTempImages.add(newPath);
                    setState(() => _selectedImagePath = newPath);
                  }
                },
                onRemovePhoto: () {
                  setState(() => _selectedImagePath = null);
                },
              ),
              const SizedBox(height: 16),
              const Text(
                'Default Icon',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
              ),
              const SizedBox(height: 8),
              SubjectIconPicker(
                selectedIconKey: _selectedIconKey,
                colorValue: _selectedColorValue,
                onSelected: (key) => setState(() => _selectedIconKey = key),
              ),
              const SizedBox(height: 16),
              const Text(
                'Accent Color (Optional)',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
              ),
              const SizedBox(height: 8),
              Builder(
                builder: (context) {
                  final colorWrap = Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      ChoiceChip(
                        showCheckmark: false,
                        label: const Text('Default', style: TextStyle(fontSize: 12)),
                        selected: _selectedColorValue == null,
                        onSelected: (_) => setState(() => _selectedColorValue = null),
                      ),
                      ...CatalogIcons.subjectColorPalette.map((hex) {
                        final isSelected = _selectedColorValue == hex;
                        final color = Color(hex);
                        return InkWell(
                          onTap: () => setState(() => _selectedColorValue = hex),
                          borderRadius: BorderRadius.circular(16),
                          child: Container(
                            width: 28,
                            height: 28,
                            decoration: BoxDecoration(
                              color: color,
                              shape: BoxShape.circle,
                              border: Border.all(
                                color: isSelected ? palette.textPrimary : Colors.transparent,
                                width: 2.5,
                              ),
                            ),
                            child: isSelected
                                ? const Icon(Icons.check, size: 15, color: Colors.white)
                                : null,
                          ),
                        );
                      }),
                    ],
                  );
                  return palette.focusMode
                      ? ColorFiltered(colorFilter: AppPalette.grayscaleFilter, child: colorWrap)
                      : colorWrap;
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
                    setState(() => _nameError = 'Please enter a subject name');
                    return;
                  }

                  setState(() => _isSaving = true);
                  _saved = true;

                  if (widget.existing == null) {
                    await widget.catalog.addSubject(
                      name: trimmed,
                      iconKey: _selectedIconKey,
                      imagePath: _selectedImagePath,
                      colorValue: _selectedColorValue,
                    );
                  } else {
                    await widget.catalog.updateSubject(
                      widget.existing!.copyWith(
                        name: trimmed,
                        iconKey: _selectedIconKey,
                        imagePath: _selectedImagePath,
                        clearImagePath: _selectedImagePath == null,
                        colorValue: _selectedColorValue,
                        clearColorValue: _selectedColorValue == null,
                      ),
                    );
                  }

                  if (mounted) Navigator.of(context).pop();
                },
          child: Text(widget.existing == null ? 'Add' : 'Save'),
        ),
      ],
    );
  }
}

class _TeacherEditorDialog extends StatefulWidget {
  final CatalogProvider catalog;
  final TeacherModel? existing;
  final Future<String?> Function(BuildContext dialogContext) onPickPhoto;

  const _TeacherEditorDialog({
    required this.catalog,
    required this.onPickPhoto,
    this.existing,
  });

  @override
  State<_TeacherEditorDialog> createState() => _TeacherEditorDialogState();
}

class _TeacherEditorDialogState extends State<_TeacherEditorDialog> {
  late final TextEditingController _nameController;
  late String _selectedDefaultIcon;
  String? _selectedImagePath;
  late final Set<String> _selectedSubjectIds;
  final List<String> _stagedTempImages = [];
  bool _saved = false;
  bool _isSaving = false;
  String? _nameError;

  @override
  void initState() {
    super.initState();
    _nameController = TextEditingController(text: widget.existing?.name ?? '');
    _selectedDefaultIcon = widget.existing?.defaultIcon ?? 'male';
    _selectedImagePath = widget.existing?.imagePath;
    _selectedSubjectIds = Set<String>.from(widget.existing?.subjectIds ?? const <String>[]);
  }

  @override
  void dispose() {
    for (final tempPath in _stagedTempImages) {
      if (!_saved || tempPath != _selectedImagePath) {
        widget.catalog.deleteManagedImage(tempPath);
      }
    }
    _nameController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final allSubjects = widget.catalog.subjects;
    final previewTeacher = TeacherModel(
      id: widget.existing?.id ?? 'preview',
      name: _nameController.text.trim(),
      defaultIcon: _selectedDefaultIcon,
      imagePath: _selectedImagePath,
      subjectIds: _selectedSubjectIds.toList(),
    );

    return AlertDialog(
      title: Text(
        widget.existing == null ? 'Add Teacher' : 'Edit Teacher',
        style: const TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
      ),
      content: SizedBox(
        width: double.maxFinite,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              TextField(
                controller: _nameController,
                autofocus: widget.existing == null,
                textCapitalization: TextCapitalization.words,
                decoration: InputDecoration(
                  labelText: 'Teacher Name',
                  hintText: 'e.g. Dr. Anita Sharma',
                  errorText: _nameError,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                onChanged: (_) {
                  if (_nameError != null) {
                    setState(() => _nameError = null);
                  }
                },
              ),
              const SizedBox(height: 16),
              _PhotoPickerRow(
                preview: TeacherAvatar(teacher: previewTeacher, size: 52),
                hasPhoto: CatalogIcons.hasValidImageFile(_selectedImagePath),
                onPickPhoto: () async {
                  final newPath = await widget.onPickPhoto(context);
                  if (newPath != null && mounted) {
                    _stagedTempImages.add(newPath);
                    setState(() => _selectedImagePath = newPath);
                  }
                },
                onRemovePhoto: () {
                  setState(() => _selectedImagePath = null);
                },
              ),
              const SizedBox(height: 16),
              const Text(
                'Default Icon',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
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
                        color: _selectedDefaultIcon == 'male' ? palette.onAccent : primary,
                      ),
                      label: const Center(child: Text('Male')),
                      selected: _selectedDefaultIcon == 'male',
                      selectedColor: primary,
                      labelStyle: TextStyle(
                        fontWeight: FontWeight.w600,
                        color: _selectedDefaultIcon == 'male'
                            ? palette.onAccent
                            : palette.textPrimary,
                      ),
                      onSelected: (_) => setState(() => _selectedDefaultIcon = 'male'),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: ChoiceChip(
                      showCheckmark: false,
                      avatar: Icon(
                        Icons.woman_rounded,
                        size: 18,
                        color: _selectedDefaultIcon == 'female'
                            ? palette.onAccent
                            : (palette.focusMode ? primary : const Color(0xFFF9A8D4)),
                      ),
                      label: const Center(child: Text('Female')),
                      selected: _selectedDefaultIcon == 'female',
                      selectedColor: primary,
                      labelStyle: TextStyle(
                        fontWeight: FontWeight.w600,
                        color: _selectedDefaultIcon == 'female'
                            ? palette.onAccent
                            : palette.textPrimary,
                      ),
                      onSelected: (_) => setState(() => _selectedDefaultIcon = 'female'),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 16),
              const Text(
                'Assigned Subjects',
                style: TextStyle(fontWeight: FontWeight.w700, fontSize: 13),
              ),
              const SizedBox(height: 6),
              if (allSubjects.isEmpty)
                Text(
                  'No subjects added yet. Add subjects in the Subjects tab to assign them here.',
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textMuted,
                  ),
                )
              else
                Wrap(
                  spacing: 8,
                  runSpacing: 6,
                  children: allSubjects.map((sub) {
                    final isSelected = _selectedSubjectIds.contains(sub.id);
                    final chipColor = palette.focusMode
                        ? primary
                        : (sub.colorValue != null ? Color(sub.colorValue!) : primary);
                    return FilterChip(
                      label: Text(sub.name),
                      selected: isSelected,
                      selectedColor: chipColor.withOpacity(0.2),
                      checkmarkColor: chipColor,
                      side: BorderSide(
                        color: isSelected ? chipColor : palette.border,
                      ),
                      labelStyle: TextStyle(
                        fontSize: 12,
                        fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
                        color: isSelected ? palette.textPrimary : palette.textSecondary,
                      ),
                      onSelected: (val) {
                        setState(() {
                          if (val) {
                            _selectedSubjectIds.add(sub.id);
                          } else {
                            _selectedSubjectIds.remove(sub.id);
                          }
                        });
                      },
                    );
                  }).toList(),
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
                    setState(() => _nameError = 'Please enter a teacher name');
                    return;
                  }

                  setState(() => _isSaving = true);
                  _saved = true;

                  if (widget.existing == null) {
                    await widget.catalog.addTeacher(
                      name: trimmed,
                      defaultIcon: _selectedDefaultIcon,
                      imagePath: _selectedImagePath,
                      subjectIds: _selectedSubjectIds.toList(),
                    );
                  } else {
                    await widget.catalog.updateTeacher(
                      widget.existing!.copyWith(
                        name: trimmed,
                        defaultIcon: _selectedDefaultIcon,
                        imagePath: _selectedImagePath,
                        clearImagePath: _selectedImagePath == null,
                        subjectIds: _selectedSubjectIds.toList(),
                      ),
                    );
                  }

                  if (mounted) Navigator.of(context).pop();
                },
          child: Text(widget.existing == null ? 'Add' : 'Save'),
        ),
      ],
    );
  }
}

class _PhotoPickerRow extends StatelessWidget {
  final Widget preview;
  final bool hasPhoto;
  final VoidCallback onPickPhoto;
  final VoidCallback onRemovePhoto;

  const _PhotoPickerRow({
    required this.preview,
    required this.hasPhoto,
    required this.onPickPhoto,
    required this.onRemovePhoto,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);

    return Row(
      children: [
        preview,
        const SizedBox(width: 12),
        Expanded(
          child: Wrap(
            spacing: 8,
            runSpacing: 6,
            children: [
              OutlinedButton.icon(
                style: OutlinedButton.styleFrom(
                  visualDensity: VisualDensity.compact,
                  side: BorderSide(color: palette.border),
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
                ),
                onPressed: onPickPhoto,
                icon: const Icon(Icons.photo_library_outlined, size: 16),
                label: Text(hasPhoto ? 'Change Photo' : 'Choose Photo', style: const TextStyle(fontSize: 12)),
              ),
              if (hasPhoto)
                TextButton.icon(
                  style: TextButton.styleFrom(
                    visualDensity: VisualDensity.compact,
                    foregroundColor: palette.alert,
                  ),
                  onPressed: onRemovePhoto,
                  icon: const Icon(Icons.close_rounded, size: 16),
                  label: const Text('Remove photo', style: TextStyle(fontSize: 12)),
                ),
            ],
          ),
        ),
      ],
    );
  }
}
