import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../models/app_settings.dart';
import '../../../providers/settings_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

enum _ThemeOptionChoice {
  system('System', Icons.settings_brightness_rounded),
  light('Light', Icons.light_mode_rounded),
  dark('Dark', Icons.dark_mode_rounded),
  amoled('AMOLED', Icons.contrast_rounded);

  final String label;
  final IconData icon;

  const _ThemeOptionChoice(this.label, this.icon);
}

class AppearanceSettingsScreen extends StatelessWidget {
  const AppearanceSettingsScreen({super.key});

  _ThemeOptionChoice _resolveChoice(SettingsProvider settings) {
    if (settings.themeMode == ThemeMode.dark) {
      return settings.amoledMode
          ? _ThemeOptionChoice.amoled
          : _ThemeOptionChoice.dark;
    }
    if (settings.themeMode == ThemeMode.light) {
      return _ThemeOptionChoice.light;
    }
    return _ThemeOptionChoice.system;
  }

  Future<void> _applyChoice(
    SettingsProvider settings,
    _ThemeOptionChoice choice,
  ) {
    switch (choice) {
      case _ThemeOptionChoice.system:
        return settings.setThemeSelection(
          themeMode: ThemeMode.system,
          amoledMode: false,
        );
      case _ThemeOptionChoice.light:
        return settings.setThemeSelection(
          themeMode: ThemeMode.light,
          amoledMode: false,
        );
      case _ThemeOptionChoice.dark:
        return settings.setThemeSelection(
          themeMode: ThemeMode.dark,
          amoledMode: false,
        );
      case _ThemeOptionChoice.amoled:
        return settings.setThemeSelection(
          themeMode: ThemeMode.dark,
          amoledMode: true,
        );
    }
  }

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);
    final selectedChoice = _resolveChoice(settings);

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'Appearance & Theme',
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
                  'Theme Mode',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 2),
                Text(
                  'Choose System, Light, Dark, or AMOLED appearance',
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textSecondary,
                  ),
                ),
                const SizedBox(height: 14),
                Row(
                  children: [
                    Expanded(
                      child: _buildThemeOptionTile(
                        choice: _ThemeOptionChoice.system,
                        isSelected: selectedChoice == _ThemeOptionChoice.system,
                        palette: palette,
                        onTap: () => _applyChoice(settings, _ThemeOptionChoice.system),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: _buildThemeOptionTile(
                        choice: _ThemeOptionChoice.light,
                        isSelected: selectedChoice == _ThemeOptionChoice.light,
                        palette: palette,
                        onTap: () => _applyChoice(settings, _ThemeOptionChoice.light),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 10),
                Row(
                  children: [
                    Expanded(
                      child: _buildThemeOptionTile(
                        choice: _ThemeOptionChoice.dark,
                        isSelected: selectedChoice == _ThemeOptionChoice.dark,
                        palette: palette,
                        onTap: () => _applyChoice(settings, _ThemeOptionChoice.dark),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: _buildThemeOptionTile(
                        choice: _ThemeOptionChoice.amoled,
                        isSelected: selectedChoice == _ThemeOptionChoice.amoled,
                        palette: palette,
                        onTap: () => _applyChoice(settings, _ThemeOptionChoice.amoled),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 18),
                const Divider(),
                const SizedBox(height: 16),
                const Text(
                  'Accent Color',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 4),
                Text(
                  palette.focusMode
                      ? 'Saved for when Focus Mode is turned off'
                      : 'Select your preferred accent theme',
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textSecondary,
                  ),
                ),
                const SizedBox(height: 12),
                Wrap(
                  spacing: 10,
                  runSpacing: 10,
                  children: AppColorOption.values.map((opt) {
                    final isSelected = settings.activeColor == opt;
                    final chipAccent = palette.focusMode ? palette.accent : opt.color;
                    return InkWell(
                      onTap: () => settings.setActiveColor(opt),
                      borderRadius: BorderRadius.circular(12),
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                        decoration: BoxDecoration(
                          color: isSelected
                              ? chipAccent.withOpacity(0.18)
                              : palette.surfaceSubtle,
                          borderRadius: BorderRadius.circular(12),
                          border: Border.all(
                            color: isSelected ? chipAccent : palette.border,
                            width: isSelected ? 2 : 1,
                          ),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            Container(
                              width: 14,
                              height: 14,
                              decoration: BoxDecoration(
                                color: chipAccent,
                                shape: BoxShape.circle,
                              ),
                            ),
                            const SizedBox(width: 8),
                            Text(
                              opt.label,
                              style: TextStyle(
                                fontSize: 13,
                                fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
                                color: isSelected ? chipAccent : palette.textPrimary,
                              ),
                            ),
                          ],
                        ),
                      ),
                    );
                  }).toList(),
                ),
                const SizedBox(height: 18),
                const Divider(),
                const SizedBox(height: 8),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Attendance Heatmap',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                  ),
                  subtitle: Text(
                    'Show the contribution-style attendance grid on Dashboard',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  ),
                  value: settings.showAttendanceHeatmap,
                  onChanged: (val) => settings.setShowAttendanceHeatmap(val),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildThemeOptionTile({
    required _ThemeOptionChoice choice,
    required bool isSelected,
    required AppPalette palette,
    required VoidCallback onTap,
  }) {
    final accent = palette.accent;
    return Semantics(
      button: true,
      selected: isSelected,
      label: choice.label,
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(12),
        child: AnimatedContainer(
          duration: palette.animDuration(const Duration(milliseconds: 160)),
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 11),
          decoration: BoxDecoration(
            color: isSelected
                ? accent.withOpacity(0.18)
                : palette.surfaceSubtle,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(
              color: isSelected ? accent : palette.border,
              width: isSelected ? 1.8 : 1,
            ),
          ),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(
                choice.icon,
                size: 17,
                color: isSelected ? accent : palette.textSecondary,
              ),
              const SizedBox(width: 7),
              Flexible(
                child: Text(
                  choice.label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: isSelected ? FontWeight.w700 : FontWeight.w600,
                    color: isSelected ? accent : palette.textPrimary,
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
