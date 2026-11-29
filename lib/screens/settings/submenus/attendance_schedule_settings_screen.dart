import 'package:flutter/material.dart';
import '../../../widgets/gradient_app_bar.dart';
import '../settings_menu_widgets.dart';
import 'attendance_criteria_screen.dart';
import 'holidays_settings_screen.dart';
import 'notifications_settings_screen.dart';
import 'subjects_teachers_screen.dart';

class AttendanceScheduleSettingsScreen extends StatelessWidget {
  const AttendanceScheduleSettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final items = [
      SettingsMenuItem(
        icon: Icons.rule_folder_outlined,
        title: 'Attendance Criteria & Goals',
        subtitle: 'Minimum %, target goal, points opt-out, late weight, and predictor',
        destinationBuilder: (_) => const AttendanceCriteriaScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.school_outlined,
        title: 'Subjects & Teachers',
        subtitle: 'Manage subjects, teachers, icons, and photos',
        destinationBuilder: (_) => const SubjectsTeachersScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.weekend_outlined,
        title: 'Weekly Holidays',
        subtitle: 'Configure recurring weekly off days and holiday attendance credit',
        destinationBuilder: (_) => const HolidaysSettingsScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.notifications_active_outlined,
        title: 'Notifications & Reminders',
        subtitle: 'Class start reminders, missed prompts, and holiday pause',
        destinationBuilder: (_) => const NotificationsSettingsScreen(),
      ),
    ];

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Attendance & Schedule',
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
