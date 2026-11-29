import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../providers/settings_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class HolidaysSettingsScreen extends StatelessWidget {
  const HolidaysSettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Weekly Holidays',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
        children: [
          ClaudeCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'Configure Weekly Off Days',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 4),
                Text(
                  'Select which days count as recurring weekly holidays. You can unmark Sunday or mark any other days (Saturday, Friday, etc.).',
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textSecondary,
                  ),
                ),
                const SizedBox(height: 14),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: const [
                    MapEntry(1, 'Mon'),
                    MapEntry(2, 'Tue'),
                    MapEntry(3, 'Wed'),
                    MapEntry(4, 'Thu'),
                    MapEntry(5, 'Fri'),
                    MapEntry(6, 'Sat'),
                    MapEntry(7, 'Sun'),
                  ].map((entry) {
                    final isHoliday = settings.weeklyHolidays.contains(entry.key);
                    return FilterChip(
                      label: Text(entry.value),
                      selected: isHoliday,
                      showCheckmark: false,
                      selectedColor: primary.withOpacity(0.2),
                      side: BorderSide(
                        color: isHoliday ? primary : palette.border,
                        width: 1,
                      ),
                      labelStyle: TextStyle(
                        fontSize: 13,
                        fontWeight: isHoliday ? FontWeight.w700 : FontWeight.w500,
                        color: isHoliday ? primary : palette.textPrimary,
                      ),
                      onSelected: (_) {
                        settings.toggleWeeklyHoliday(entry.key);
                      },
                    );
                  }).toList(),
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          ClaudeCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'Holiday Attendance Behavior',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 4),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Grant Attendance on Holidays',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Automatically count scheduled classes on holidays as Present instead of excluding them',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  ),
                  value: settings.grantAttendanceOnHolidays,
                  onChanged: (val) => settings.setGrantAttendanceOnHolidays(val),
                ),
                const SizedBox(height: 6),
                Text(
                  'When disabled (default), holidays are excluded from attendance so unmarked classes never count as missed. You can also override individual holidays on the Daily Attendance screen.',
                  style: TextStyle(
                    fontSize: 11.5,
                    color: palette.textMuted,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
