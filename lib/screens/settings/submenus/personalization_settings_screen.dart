import 'package:flutter/material.dart';
import '../../../widgets/gradient_app_bar.dart';
import '../settings_menu_widgets.dart';
import 'app_icon_navigation_screen.dart';
import 'appearance_settings_screen.dart';

class PersonalizationSettingsScreen extends StatelessWidget {
  const PersonalizationSettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final items = [
      SettingsMenuItem(
        icon: Icons.palette_outlined,
        title: 'Appearance & Theme',
        subtitle: 'Theme mode (System, Light, Dark, AMOLED) and accent color palette',
        destinationBuilder: (_) => const AppearanceSettingsScreen(),
      ),
      SettingsMenuItem(
        icon: Icons.apps_rounded,
        title: 'App Icon & Navigation',
        subtitle: 'Launcher icon color and bottom navigation bar labels',
        destinationBuilder: (_) => const AppIconNavigationScreen(),
      ),
    ];

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Personalization',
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
