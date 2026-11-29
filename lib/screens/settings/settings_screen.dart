import 'package:flutter/material.dart';
import '../../widgets/gradient_app_bar.dart';
import 'settings_menu_widgets.dart';
import 'submenus/attendance_schedule_settings_screen.dart';
import 'submenus/data_backup_settings_screen.dart';
import 'submenus/focus_settings_screen.dart';
import 'submenus/personalization_settings_screen.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final categories = [
      SettingsMenuItem(
        icon: Icons.palette_outlined,
        title: 'Personalization',
        subtitle: 'Theme mode, accent colors, app icon, and navigation bar',
        destinationBuilder: (_) => const PersonalizationSettingsScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.event_note_outlined,
        title: 'Attendance & Schedule',
        subtitle: 'Criteria & goals, subjects, teachers, holidays, and reminders',
        destinationBuilder: (_) => const AttendanceScheduleSettingsScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.storage_outlined,
        title: 'Data & Storage',
        subtitle: 'Local JSON backup & restore and added schedules',
        destinationBuilder: (_) => const DataBackupSettingsScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.filter_b_and_w_rounded,
        title: 'Focus',
        subtitle: 'Monochrome palette with zero animations',
        destinationBuilder: (_) => const FocusSettingsScreen(),
      ),
    ];

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Settings & Preferences',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 108),
        children: [
          SettingsMenuCard(items: categories),
        ],
      ),
    );
  }
}
