import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../theme/claude_theme.dart';

enum KeyCategory {
  number,
  operator,
  action,
  memory,
  tax,
  review,
  clear,
}

class CalculatorKeyButton extends StatelessWidget {
  final String label;
  final String? subLabel;
  final IconData? icon;
  final KeyCategory category;
  final VoidCallback onTap;
  final VoidCallback? onLongPress;
  final int flex;
  final bool isHighlighted;

  const CalculatorKeyButton({
    super.key,
    required this.label,
    this.subLabel,
    this.icon,
    this.category = KeyCategory.number,
    required this.onTap,
    this.onLongPress,
    this.flex = 1,
    this.isHighlighted = false,
  });

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;

    Color bg;
    Color border;
    Color textColor;
    double fontSize = 20;
    FontWeight fontWeight = FontWeight.w600;

    switch (category) {
      case KeyCategory.number:
        bg = palette.surface;
        border = palette.border;
        textColor = palette.textPrimary;
        fontSize = 22;
        fontWeight = FontWeight.w700;
        break;

      case KeyCategory.operator:
        bg = isHighlighted
            ? primary
            : (isDark ? primary.withOpacity(0.22) : primary.withOpacity(0.12));
        border = primary.withOpacity(0.4);
        textColor = isHighlighted
            ? palette.onAccent
            : (isDark ? primary.withOpacity(0.95) : primary);
        fontSize = 24;
        fontWeight = FontWeight.w700;
        break;

      case KeyCategory.action:
        bg = palette.surfaceSubtle;
        border = palette.border;
        textColor = palette.textPrimary;
        fontSize = 18;
        break;

      case KeyCategory.memory:
        final memColor = palette.focusMode
            ? palette.textSecondary
            : const Color(0xFF38BDF8);
        bg = memColor.withOpacity(isDark ? 0.16 : 0.10);
        border = memColor.withOpacity(0.3);
        textColor = palette.focusMode
            ? palette.textPrimary
            : (isDark ? const Color(0xFF38BDF8) : const Color(0xFF0284C7));
        fontSize = 15;
        fontWeight = FontWeight.w700;
        break;

      case KeyCategory.tax:
        final taxColor = palette.absent;
        bg = taxColor.withOpacity(isDark ? 0.16 : 0.10);
        border = taxColor.withOpacity(0.3);
        textColor = palette.focusMode
            ? palette.textPrimary
            : (isDark ? taxColor : const Color(0xFFDC2626));
        fontSize = 14;
        fontWeight = FontWeight.w700;
        break;

      case KeyCategory.review:
        final revColor = palette.accent;
        bg = revColor.withOpacity(isDark ? 0.16 : 0.10);
        border = revColor.withOpacity(0.3);
        textColor = palette.focusMode
            ? palette.textPrimary
            : (isDark ? revColor : const Color(0xFF7C3AED));
        fontSize = 11;
        fontWeight = FontWeight.w700;
        break;

      case KeyCategory.clear:
        final clrColor = palette.holiday;
        bg = clrColor.withOpacity(isDark ? 0.16 : 0.12);
        border = clrColor.withOpacity(0.35);
        textColor = palette.focusMode
            ? palette.textPrimary
            : (isDark ? clrColor : const Color(0xFFD97706));
        fontSize = 18;
        fontWeight = FontWeight.w700;
        break;
    }

    if (isHighlighted && category != KeyCategory.operator) {
      bg = primary;
      textColor = palette.onAccent;
    }

    return Expanded(
      flex: flex,
      child: Padding(
        padding: const EdgeInsets.all(2.5),
        child: Material(
          color: bg,
          borderRadius: BorderRadius.circular(12),
          child: InkWell(
            onTap: () {
              HapticFeedback.lightImpact();
              onTap();
            },
            onLongPress: onLongPress != null
                ? () {
                    HapticFeedback.mediumImpact();
                    onLongPress!();
                  }
                : null,
            borderRadius: BorderRadius.circular(12),
            child: Container(
              height: 52,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: border, width: 1),
              ),
              child: Center(
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    if (icon != null)
                      Icon(icon, size: fontSize, color: textColor)
                    else
                      Text(
                        label,
                        style: TextStyle(
                          fontSize: fontSize,
                          fontWeight: fontWeight,
                          color: textColor,
                          letterSpacing: -0.2,
                        ),
                      ),
                    if (subLabel != null)
                      Text(
                        subLabel!,
                        style: TextStyle(
                          fontSize: 8,
                          fontWeight: FontWeight.w700,
                          color: textColor.withOpacity(0.7),
                          letterSpacing: 0.1,
                        ),
                      ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
