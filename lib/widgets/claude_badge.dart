import 'package:flutter/material.dart';
import '../models/attendance_record.dart';
import '../theme/claude_theme.dart';

class ClaudeBadge extends StatelessWidget {
  final String label;
  final Color? color;
  final AttendanceStatus? _status;
  final bool _isAlert;
  final Color? textColor;
  final IconData? icon;
  final double fontSize;
  final EdgeInsetsGeometry padding;

  const ClaudeBadge({
    super.key,
    required this.label,
    required Color this.color,
    this.textColor,
    this.icon,
    this.fontSize = 12,
    this.padding = const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
  })  : _status = null,
        _isAlert = false;

  const ClaudeBadge._semantic({
    required this.label,
    AttendanceStatus? status,
    bool isAlert = false,
    this.icon,
  })  : color = null,
        _status = status,
        _isAlert = isAlert,
        textColor = null,
        fontSize = 12,
        padding = const EdgeInsets.symmetric(horizontal: 10, vertical: 4);

  factory ClaudeBadge.fromStatus(AttendanceStatus status) {
    switch (status) {
      case AttendanceStatus.present:
        return const ClaudeBadge._semantic(
          label: 'Present',
          status: AttendanceStatus.present,
          icon: Icons.check_circle_outline,
        );
      case AttendanceStatus.late:
        return const ClaudeBadge._semantic(
          label: 'Late',
          status: AttendanceStatus.late,
          icon: Icons.access_time,
        );
      case AttendanceStatus.absent:
        return const ClaudeBadge._semantic(
          label: 'Absent',
          status: AttendanceStatus.absent,
          icon: Icons.highlight_off,
        );
      case AttendanceStatus.notMarked:
        return const ClaudeBadge._semantic(
          label: 'Pending',
          status: AttendanceStatus.notMarked,
          icon: Icons.radio_button_unchecked,
        );
    }
  }

  factory ClaudeBadge.alert({required String text}) {
    return ClaudeBadge._semantic(
      label: text,
      isAlert: true,
      icon: Icons.warning_amber_rounded,
    );
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final resolvedColor = color ??
        (_isAlert
            ? palette.alert
            : switch (_status) {
                AttendanceStatus.present => palette.present,
                AttendanceStatus.late => palette.late,
                AttendanceStatus.absent => palette.absent,
                AttendanceStatus.notMarked || null => palette.textMuted,
              });
    final bg = resolvedColor.withOpacity(isDark ? 0.18 : 0.12);
    final border = resolvedColor.withOpacity(0.35);
    final textCol =
        textColor ?? (isDark ? resolvedColor.withOpacity(0.95) : resolvedColor);

    return Container(
      padding: padding,
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: border, width: 1),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: fontSize + 2, color: textCol),
            const SizedBox(width: 4),
          ],
          Text(
            label,
            style: TextStyle(
              fontSize: fontSize,
              fontWeight: FontWeight.w600,
              color: textCol,
              letterSpacing: 0.1,
            ),
          ),
        ],
      ),
    );
  }
}
