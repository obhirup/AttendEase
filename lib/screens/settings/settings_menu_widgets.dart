import 'package:flutter/material.dart';
import '../../theme/claude_theme.dart';
import '../../widgets/claude_card.dart';

class SettingsMenuItem {
  final IconData icon;
  final Color? iconColor;
  final String title;
  final String subtitle;
  final WidgetBuilder? destinationBuilder;
  final VoidCallback? onTap;

  const SettingsMenuItem({
    required this.icon,
    this.iconColor,
    required this.title,
    required this.subtitle,
    this.destinationBuilder,
    this.onTap,
  }) : assert(destinationBuilder != null || onTap != null);
}

class SettingsMenuCard extends StatelessWidget {
  final List<SettingsMenuItem> items;
  final double itemSpacing;

  const SettingsMenuCard({
    super.key,
    required this.items,
    this.itemSpacing = 14,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        for (int i = 0; i < items.length; i++) ...[
          if (i > 0) SizedBox(height: itemSpacing),
          _SettingsMenuTileCard(item: items[i]),
        ],
      ],
    );
  }
}

class _SettingsMenuTileCard extends StatelessWidget {
  final SettingsMenuItem item;

  const _SettingsMenuTileCard({required this.item});

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final accent = palette.focusMode
        ? palette.accent
        : (item.iconColor ?? palette.accent);

    return ClaudeCard(
      borderRadius: 18,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 18),
      onTap: item.onTap ??
          () {
            Navigator.push(
              context,
              MaterialPageRoute(builder: item.destinationBuilder!),
            );
          },
      child: Row(
        children: [
          Container(
            width: 42,
            height: 42,
            decoration: BoxDecoration(
              color: accent.withOpacity(0.12),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Icon(item.icon, color: accent, size: 22),
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  item.title,
                  style: const TextStyle(
                    fontFamily: ClaudeTheme.displayFont,
                    fontWeight: FontWeight.w700,
                    fontSize: 15.5,
                  ),
                ),
                const SizedBox(height: 4),
                Text(
                  item.subtitle,
                  style: TextStyle(
                    fontSize: 12.5,
                    height: 1.3,
                    color: palette.textSecondary,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          Icon(
            Icons.chevron_right_rounded,
            color: palette.textMuted,
          ),
        ],
      ),
    );
  }
}
