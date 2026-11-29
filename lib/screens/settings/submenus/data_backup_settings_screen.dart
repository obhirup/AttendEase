import 'package:flutter/material.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/gradient_app_bar.dart';
import '../../timetable/archive_timetables_dialog.dart';
import '../backup_restore_dialog.dart';
import '../settings_menu_widgets.dart';

class DataBackupSettingsScreen extends StatelessWidget {
  const DataBackupSettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final primary = palette.accent;

    final items = [
      SettingsMenuItem(
        icon: Icons.backup_outlined,
        iconColor: primary,
        title: 'Local Backup & Restore',
        subtitle: 'Export or import JSON backup of your attendance records',
        onTap: () {
          showDialog(
            context: context,
            builder: (_) => const BackupRestoreDialog(),
          );
        },
      ),
      SettingsMenuItem(
        icon: Icons.schedule_rounded,
        iconColor: palette.late,
        title: 'Manage Added Schedules',
        subtitle: 'View, switch, archive, or delete added schedules while keeping historical logs',
        onTap: () {
          showDialog(
            context: context,
            builder: (_) => const ArchiveTimetablesDialog(),
          );
        },
      ),
    ];

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Data & Storage',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
        children: [
          SettingsMenuCard(items: items),
        ],
      ),
    );
  }
}
