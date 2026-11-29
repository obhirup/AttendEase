import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../providers/settings_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class FocusSettingsScreen extends StatelessWidget {
  const FocusSettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Focus',
          style: TextStyle(fontFamily: 'Lexend', fontWeight: FontWeight.w700),
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
        children: [
          ClaudeCard(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: SwitchListTile(
              secondary: Icon(
                Icons.filter_b_and_w_rounded,
                color: palette.accent,
              ),
              title: const Text(
                'Focus Mode',
                style: TextStyle(fontWeight: FontWeight.w600),
              ),
              subtitle: Text(
                'Calm monochrome palette with zero animations across the app',
                style: TextStyle(color: palette.textSecondary),
              ),
              value: settings.focusMode,
              onChanged: (value) => settings.setFocusMode(value),
            ),
          ),
        ],
      ),
    );
  }
}
