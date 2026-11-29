import 'dart:io';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../models/class_session.dart';
import '../models/subject.dart';
import '../models/teacher.dart';
import '../providers/catalog_provider.dart';
import '../theme/claude_theme.dart';

class SubjectIconOption {
  final String key;
  final String label;
  final IconData icon;

  const SubjectIconOption({
    required this.key,
    required this.label,
    required this.icon,
  });
}

class CatalogIcons {
  static const List<SubjectIconOption> subjectPresets = [
    SubjectIconOption(key: 'general', label: 'General', icon: Icons.menu_book_rounded),
    SubjectIconOption(key: 'math', label: 'Math', icon: Icons.calculate_rounded),
    SubjectIconOption(key: 'science', label: 'Science', icon: Icons.science_rounded),
    SubjectIconOption(key: 'coding', label: 'Coding', icon: Icons.computer_rounded),
    SubjectIconOption(key: 'language', label: 'Language', icon: Icons.translate_rounded),
    SubjectIconOption(key: 'history', label: 'History', icon: Icons.history_edu_rounded),
    SubjectIconOption(key: 'economics', label: 'Finance', icon: Icons.account_balance_rounded),
    SubjectIconOption(key: 'arts', label: 'Arts', icon: Icons.palette_rounded),
    SubjectIconOption(key: 'biology', label: 'Biology', icon: Icons.biotech_rounded),
    SubjectIconOption(key: 'sports', label: 'Sports', icon: Icons.sports_basketball_rounded),
  ];

  static final Map<String, SubjectIconOption> _subjectMap = {
    for (final opt in subjectPresets) opt.key: opt,
  };

  static IconData subjectIconForKey(String key) {
    return (_subjectMap[key] ?? subjectPresets.first).icon;
  }

  static String subjectLabelForKey(String key) {
    return (_subjectMap[key] ?? subjectPresets.first).label;
  }

  static IconData teacherIconForKey(String key) {
    return key == 'female' ? Icons.woman_rounded : Icons.man_rounded;
  }

  static const List<int> subjectColorPalette = [
    0xFF8764B8, // Iris Pastel
    0xFF38BDF8, // Sky Blue
    0xFF10B981, // Emerald
    0xFFF59E0B, // Amber
    0xFFF87171, // Pastel Red
    0xFFF9A8D4, // Baby Pink
    0xFF818CF8, // Indigo
    0xFF14B8A6, // Teal
  ];

  static bool hasValidImageFile(String? imagePath) {
    if (imagePath == null || imagePath.isEmpty) return false;
    return File(imagePath).existsSync();
  }
}

class SubjectAvatar extends StatelessWidget {
  final SubjectModel subject;
  final double size;
  final double borderRadius;

  const SubjectAvatar({
    super.key,
    required this.subject,
    this.size = 44,
    this.borderRadius = 12,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final badgeColor = palette.focusMode
        ? palette.accent
        : (subject.colorValue != null ? Color(subject.colorValue!) : palette.accent);
    final hasImage = CatalogIcons.hasValidImageFile(subject.imagePath);

    if (hasImage) {
      Widget image = Image.file(
        File(subject.imagePath!),
        width: size,
        height: size,
        fit: BoxFit.cover,
        errorBuilder: (_, __, ___) => _buildIconBadge(badgeColor),
      );
      if (palette.focusMode) {
        image = ColorFiltered(
          colorFilter: AppPalette.grayscaleFilter,
          child: image,
        );
      }
      return Container(
        width: size,
        height: size,
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(borderRadius),
          border: Border.all(color: badgeColor.withOpacity(0.45), width: 1.5),
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(borderRadius - 1.5),
          child: image,
        ),
      );
    }

    return _buildIconBadge(badgeColor);
  }

  Widget _buildIconBadge(Color badgeColor) {
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: badgeColor.withOpacity(0.14),
        borderRadius: BorderRadius.circular(borderRadius),
        border: Border.all(color: badgeColor.withOpacity(0.35), width: 1),
      ),
      child: Icon(
        CatalogIcons.subjectIconForKey(subject.iconKey),
        color: badgeColor,
        size: size * 0.52,
      ),
    );
  }
}

class TeacherAvatar extends StatelessWidget {
  final TeacherModel teacher;
  final double size;

  const TeacherAvatar({
    super.key,
    required this.teacher,
    this.size = 44,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;
    final hasImage = CatalogIcons.hasValidImageFile(teacher.imagePath);

    if (hasImage) {
      Widget image = Image.file(
        File(teacher.imagePath!),
        width: size,
        height: size,
        fit: BoxFit.cover,
        errorBuilder: (_, __, ___) => _buildIconBadge(palette, isDark),
      );
      if (palette.focusMode) {
        image = ColorFiltered(
          colorFilter: AppPalette.grayscaleFilter,
          child: image,
        );
      }
      return Container(
        width: size,
        height: size,
        decoration: BoxDecoration(
          shape: BoxShape.circle,
          border: Border.all(color: primary.withOpacity(0.45), width: 1.5),
        ),
        child: ClipOval(child: image),
      );
    }

    return _buildIconBadge(palette, isDark);
  }

  Widget _buildIconBadge(AppPalette palette, bool isDark) {
    final primary = palette.accent;
    final isFemale = teacher.defaultIcon == 'female';
    final badgeColor = (!palette.focusMode && isFemale)
        ? const Color(0xFFF9A8D4)
        : primary;
    final iconColor = (!palette.focusMode && isFemale)
        ? (isDark ? const Color(0xFFF9A8D4) : const Color(0xFFBE185D))
        : primary;

    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: badgeColor.withOpacity(0.16),
        shape: BoxShape.circle,
        border: Border.all(color: badgeColor.withOpacity(0.4), width: 1),
      ),
      child: Icon(
        CatalogIcons.teacherIconForKey(teacher.defaultIcon),
        color: iconColor,
        size: size * 0.56,
      ),
    );
  }
}

/// Resolves and displays the subject avatar + teacher badge for a [ClassSession],
/// staying synced with [CatalogProvider] updates while falling back gracefully
/// if the subject or teacher has been deleted or was never added to the catalog.
class SessionSubjectAvatar extends StatelessWidget {
  final ClassSession session;
  final double size;
  final double borderRadius;

  const SessionSubjectAvatar({
    super.key,
    required this.session,
    this.size = 38,
    this.borderRadius = 10,
  });

  @override
  Widget build(BuildContext context) {
    final catalog = context.watch<CatalogProvider>();
    final resolvedSubject = catalog.findSubject(
      subjectId: session.subjectId,
      subjectName: session.subject,
    );

    final displaySubject = resolvedSubject ??
        SubjectModel(
          id: session.subjectId ?? '',
          name: session.subject,
          iconKey: 'general',
          colorValue: session.colorValue,
        );

    return SubjectAvatar(
      subject: displaySubject,
      size: size,
      borderRadius: borderRadius,
    );
  }
}

class SessionTeacherBadge extends StatelessWidget {
  final ClassSession session;
  final double avatarSize;
  final double maxWidth;

  const SessionTeacherBadge({
    super.key,
    required this.session,
    this.avatarSize = 38.0,
    this.maxWidth = 76.0,
  });

  @override
  Widget build(BuildContext context) {
    final catalog = context.watch<CatalogProvider>();
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = Theme.of(context).colorScheme.primary;
    final resolvedTeacher = session.teacherId != null
        ? catalog.teacherById(session.teacherId!)
        : null;
    final teacherName = resolvedTeacher?.name ??
        (session.teacherName != null && session.teacherName!.trim().isNotEmpty
            ? session.teacherName!.trim()
            : null);

    if (teacherName == null) {
      return const SizedBox.shrink();
    }

    return ConstrainedBox(
      constraints: BoxConstraints(minWidth: avatarSize, maxWidth: maxWidth),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          if (resolvedTeacher != null)
            Container(
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                boxShadow: (AppPalette.of(context).amoledMode ||
                        AppPalette.of(context).focusMode)
                    ? const []
                    : [
                        BoxShadow(
                          color: Colors.black.withOpacity(isDark ? 0.25 : 0.08),
                          blurRadius: 6,
                          offset: const Offset(0, 2),
                        ),
                      ],
              ),
              child: TeacherAvatar(teacher: resolvedTeacher, size: avatarSize),
            )
          else
            Container(
              width: avatarSize,
              height: avatarSize,
              decoration: BoxDecoration(
                color: primary.withOpacity(0.10),
                shape: BoxShape.circle,
                border: Border.all(
                  color: primary.withOpacity(0.38),
                  width: 1.5,
                ),
              ),
              child: Icon(
                Icons.person_outline_rounded,
                size: avatarSize * 0.54,
                color: primary,
              ),
            ),
          const SizedBox(height: 4),
          Text(
            teacherName,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 11,
              fontWeight: FontWeight.w600,
              color: AppPalette.of(context).textSecondary,
            ),
          ),
        ],
      ),
    );
  }
}

/// Renders a session's formatted time range and optional room on one line
/// without horizontal overflow on narrow viewports or large text scales.
class SessionTimeRoomRow extends StatelessWidget {
  final ClassSession session;
  final double fontSize;

  const SessionTimeRoomRow({
    super.key,
    required this.session,
    this.fontSize = 11.5,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final mutedColor = palette.textMuted;
    final secondaryColor = palette.textSecondary;

    return Row(
      children: [
        Icon(
          Icons.access_time_rounded,
          size: 13,
          color: mutedColor,
        ),
        const SizedBox(width: 4),
        Flexible(
          child: Text.rich(
            TextSpan(
              children: [
                TextSpan(
                  text: session.timeFormatted,
                  style: TextStyle(
                    fontSize: fontSize,
                    fontWeight: FontWeight.w500,
                    color: secondaryColor,
                  ),
                ),
                if (session.room.isNotEmpty) ...[
                  TextSpan(
                    text: '  •  ',
                    style: TextStyle(
                      color: mutedColor,
                      fontSize: 11,
                    ),
                  ),
                  TextSpan(
                    text: session.room,
                    style: TextStyle(
                      fontSize: fontSize,
                      color: secondaryColor,
                    ),
                  ),
                ],
              ],
            ),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
        ),
      ],
    );
  }
}

/// Collapsible single-row subject icon selector showing 3 presets + a "More"
/// toggle by default, expanding to all presets with a "Less" toggle.
class SubjectIconPicker extends StatefulWidget {
  final String selectedIconKey;
  final int? colorValue;
  final ValueChanged<String> onSelected;

  const SubjectIconPicker({
    super.key,
    required this.selectedIconKey,
    this.colorValue,
    required this.onSelected,
  });

  @override
  State<SubjectIconPicker> createState() => _SubjectIconPickerState();
}

class _SubjectIconPickerState extends State<SubjectIconPicker> {
  static const int _collapsedCount = 3;
  static const int _columns = 4;

  late bool _expanded;

  @override
  void initState() {
    super.initState();
    final idx = CatalogIcons.subjectPresets.indexWhere(
      (opt) => opt.key == widget.selectedIconKey,
    );
    _expanded = idx >= _collapsedCount;
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;
    final accent = palette.focusMode
        ? primary
        : (widget.colorValue != null ? Color(widget.colorValue!) : primary);

    Widget content;
    if (!_expanded) {
      final firstPresets = CatalogIcons.subjectPresets.take(_collapsedCount).toList();
      content = Row(
        children: [
          for (int i = 0; i < firstPresets.length; i++) ...[
            Expanded(
              child: _buildPresetTile(firstPresets[i], accent, palette),
            ),
            const SizedBox(width: 6),
          ],
          Expanded(
            child: _buildToggleTile(
              icon: Icons.expand_more_rounded,
              label: 'More',
              isDark: isDark,
              accent: primary,
              onTap: () => setState(() => _expanded = true),
            ),
          ),
        ],
      );
    } else {
      final List<Widget> tiles = [
        for (final opt in CatalogIcons.subjectPresets)
          _buildPresetTile(opt, accent, palette),
        _buildToggleTile(
          icon: Icons.expand_less_rounded,
          label: 'Less',
          isDark: isDark,
          accent: primary,
          onTap: () => setState(() => _expanded = false),
        ),
      ];

      final List<Widget> rows = [];
      for (int start = 0; start < tiles.length; start += _columns) {
        final end = (start + _columns).clamp(0, tiles.length);
        final slice = tiles.sublist(start, end);
        rows.add(
          Row(
            children: [
              for (int col = 0; col < _columns; col++) ...[
                if (col > 0) const SizedBox(width: 6),
                Expanded(
                  child: col < slice.length ? slice[col] : const SizedBox.shrink(),
                ),
              ],
            ],
          ),
        );
        if (end < tiles.length) {
          rows.add(const SizedBox(height: 6));
        }
      }

      content = Column(
        mainAxisSize: MainAxisSize.min,
        children: rows,
      );
    }

    return AnimatedSize(
      duration: palette.animDuration(const Duration(milliseconds: 220)),
      curve: Curves.easeOutCubic,
      alignment: Alignment.topCenter,
      child: content,
    );
  }

  Widget _buildPresetTile(
    SubjectIconOption opt,
    Color accent,
    AppPalette palette,
  ) {
    final isSelected = widget.selectedIconKey == opt.key;
    return InkWell(
      onTap: () => widget.onSelected(opt.key),
      borderRadius: BorderRadius.circular(10),
      child: AnimatedContainer(
        duration: palette.animDuration(const Duration(milliseconds: 150)),
        padding: const EdgeInsets.symmetric(vertical: 7, horizontal: 4),
        decoration: BoxDecoration(
          color: isSelected
              ? accent.withOpacity(0.16)
              : palette.surfaceSubtle,
          borderRadius: BorderRadius.circular(10),
          border: Border.all(
            color: isSelected ? accent : palette.border,
            width: isSelected ? 1.6 : 1,
          ),
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(
              opt.icon,
              size: 19,
              color: isSelected ? accent : palette.textPrimary,
            ),
            const SizedBox(height: 3),
            Text(
              opt.label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 10,
                fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildToggleTile({
    required IconData icon,
    required String label,
    required bool isDark,
    required Color accent,
    required VoidCallback onTap,
  }) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(10),
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 7, horizontal: 4),
        decoration: BoxDecoration(
          color: accent.withOpacity(isDark ? 0.14 : 0.08),
          borderRadius: BorderRadius.circular(10),
          border: Border.all(
            color: accent.withOpacity(0.4),
            width: 1,
          ),
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 19, color: accent),
            const SizedBox(height: 3),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(
                fontSize: 10,
                fontWeight: FontWeight.w700,
                color: accent,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
