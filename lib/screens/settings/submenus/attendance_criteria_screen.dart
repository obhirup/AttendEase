import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../providers/settings_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class AttendanceCriteriaScreen extends StatelessWidget {
  const AttendanceCriteriaScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);
    final primary = palette.accent;
    final selectedLateFg =
        palette.late.computeLuminance() > 0.5 ? Colors.black : Colors.white;

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Attendance Criteria & Goals',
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
                // Minimum Attendance Slider
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Expanded(
                      child: Text(
                        'Minimum Attendance Required',
                        style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Text(
                      '${settings.minimumAttendance.toStringAsFixed(0)}%',
                      style: TextStyle(fontWeight: FontWeight.w800, color: primary, fontSize: 16),
                    ),
                  ],
                ),
                Slider(
                  value: settings.minimumAttendance,
                  min: 50.0,
                  max: 95.0,
                  divisions: 45,
                  label: '${settings.minimumAttendance.toStringAsFixed(0)}%',
                  onChanged: (val) => settings.setMinimumAttendance(val),
                ),
                Text(
                  'Falling below this rate will trigger bold red alerts across the dashboard and subject breakdown.',
                  style: TextStyle(
                    fontSize: 11,
                    color: palette.textMuted,
                  ),
                ),
                const SizedBox(height: 16),
                const Divider(),
                const SizedBox(height: 14),

                // Target Attendance Goal Slider
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Expanded(
                      child: Text(
                        'Target Attendance Goal',
                        style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Text(
                      '${settings.targetAttendance.toStringAsFixed(0)}%',
                      style: TextStyle(
                        fontWeight: FontWeight.w800,
                        color: palette.present,
                        fontSize: 16,
                      ),
                    ),
                  ],
                ),
                Slider(
                  value: settings.targetAttendance,
                  min: 60.0,
                  max: 100.0,
                  divisions: 40,
                  label: '${settings.targetAttendance.toStringAsFixed(0)}%',
                  onChanged: (val) => settings.setTargetAttendance(val),
                ),
                Text(
                  'Your personal aspiration goal shown on the dashboard progress tracker.',
                  style: TextStyle(
                    fontSize: 11,
                    color: palette.textMuted,
                  ),
                ),
                const SizedBox(height: 16),
                // Late Attendance Weight (only when Points System is enabled)
                if (settings.usePointsSystem) ...[
                  const SizedBox(height: 16),
                  const Divider(),
                  const SizedBox(height: 14),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              'Late Attendance Credit Weight',
                              style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              'Credit value when you mark a class as Late',
                              style: TextStyle(
                                fontSize: 11,
                                color: palette.textMuted,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 8),
                      Text(
                        '${settings.lateAttendanceWeight.toStringAsFixed(2)}x',
                        style: TextStyle(
                          fontWeight: FontWeight.w800,
                          color: palette.late,
                          fontSize: 16,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Row(
                    children: [0.25, 0.5, 0.75, 1.0].map((w) {
                      final isSel = settings.lateAttendanceWeight == w;
                      return Expanded(
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 3),
                          child: ChoiceChip(
                            showCheckmark: false,
                            visualDensity: VisualDensity.compact,
                            materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                            padding: const EdgeInsets.symmetric(horizontal: 2, vertical: 8),
                            labelPadding: EdgeInsets.zero,
                            label: Center(
                              child: Text(
                                '${w}x',
                                style: TextStyle(
                                  fontWeight: isSel ? FontWeight.w800 : FontWeight.w600,
                                  fontSize: 13,
                                  color: isSel ? selectedLateFg : palette.textPrimary,
                                ),
                              ),
                            ),
                            selected: isSel,
                            selectedColor: palette.late,
                            side: BorderSide(
                              color: isSel ? palette.late : palette.border,
                              width: 1,
                            ),
                            onSelected: (val) {
                              if (val) settings.setLateAttendanceWeight(w);
                            },
                          ),
                        ),
                      );
                    }).toList(),
                  ),
                ],
                const SizedBox(height: 16),
                const Divider(),
                const SizedBox(height: 14),

                // Use Points System Toggle
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Use Points System',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Turn off to count every class equally as 1',
                    style: TextStyle(
                      fontSize: 11,
                      color: palette.textMuted,
                    ),
                  ),
                  value: settings.usePointsSystem,
                  onChanged: (val) => settings.setUsePointsSystem(val),
                ),
                const SizedBox(height: 10),
                const Divider(),
                const SizedBox(height: 10),

                // Bunk / Skip Predictor Toggle
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Bunk / Attendance Predictor',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Predicts how many classes you can safely skip or must attend to recover',
                    style: TextStyle(
                      fontSize: 11,
                      color: palette.textMuted,
                    ),
                  ),
                  value: settings.showBunkPredictor,
                  onChanged: (val) => settings.setShowBunkPredictor(val),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
