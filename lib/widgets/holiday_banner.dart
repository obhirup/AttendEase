import 'package:flutter/material.dart';
import '../theme/claude_theme.dart';

class HolidayBanner extends StatelessWidget {
  final String holidayTitle;
  final bool isWeekly;
  final bool grantAttendance;
  final ValueChanged<bool>? onToggleGrantAttendance;
  final VoidCallback? onToggleHoliday;

  const HolidayBanner({
    super.key,
    required this.holidayTitle,
    this.isWeekly = false,
    this.grantAttendance = false,
    this.onToggleGrantAttendance,
    this.onToggleHoliday,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final accent = palette.holiday;

    final bannerBg = (palette.focusMode || palette.amoledMode)
        ? palette.surface
        : Color.alphaBlend(
            accent.withOpacity(isDark ? 0.14 : 0.08),
            palette.surface,
          );
    final borderColor = palette.focusMode
        ? palette.border
        : accent.withOpacity(isDark ? 0.45 : 0.55);

    return SizedBox(
      width: double.infinity,
      child: Material(
        color: bannerBg,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: BorderSide(color: borderColor, width: 1),
        ),
        clipBehavior: Clip.antiAlias,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 14, 8),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.center,
                children: [
                  Container(
                    padding: const EdgeInsets.all(9),
                    decoration: BoxDecoration(
                      color: accent.withOpacity(isDark ? 0.18 : 0.14),
                      shape: BoxShape.circle,
                    ),
                    child: Icon(
                      isWeekly ? Icons.weekend_outlined : Icons.celebration_outlined,
                      color: accent,
                      size: 20,
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Text(
                      holidayTitle,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontFamily: 'Lexend',
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                        color: palette.textPrimary,
                      ),
                    ),
                  ),
                  if (onToggleHoliday != null) ...[
                    const SizedBox(width: 4),
                    IconButton(
                      visualDensity: VisualDensity.compact,
                      tooltip: 'Edit Holiday',
                      icon: Icon(
                        Icons.edit_calendar_outlined,
                        size: 20,
                        color: palette.textMuted,
                      ),
                      onPressed: onToggleHoliday,
                    ),
                  ],
                ],
              ),
              if (onToggleGrantAttendance != null) ...[
                const SizedBox(height: 8),
                Divider(height: 1, color: borderColor),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  dense: true,
                  visualDensity: VisualDensity.compact,
                  activeThumbColor: palette.present.computeLuminance() > 0.5
                      ? Colors.black
                      : Colors.white,
                  activeTrackColor: palette.present,
                  title: Text(
                    'Grant attendance for this holiday',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: palette.textPrimary,
                    ),
                  ),
                  value: grantAttendance,
                  onChanged: onToggleGrantAttendance,
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}
