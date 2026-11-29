import 'package:flutter/material.dart';
import '../theme/claude_theme.dart';

/// AppBar with a vertical tonal gradient blending from a subtle accent wash at
/// the top into [ThemeData.scaffoldBackgroundColor] at the bottom edge so the
/// header merges seamlessly into the screen body without a hard seam.
class GradientAppBar extends StatelessWidget implements PreferredSizeWidget {
  static const double toolbarClearanceHeight = 74.0;

  final Widget? title;
  final List<Widget>? actions;
  final PreferredSizeWidget? bottom;
  final Widget? leading;
  final double? titleSpacing;
  final bool automaticallyImplyLeading;
  final bool? centerTitle;

  const GradientAppBar({
    super.key,
    this.title,
    this.actions,
    this.bottom,
    this.leading,
    this.titleSpacing,
    this.automaticallyImplyLeading = true,
    this.centerTitle,
  });

  @override
  Size get preferredSize => Size.fromHeight(
        toolbarClearanceHeight + (bottom?.preferredSize.height ?? 0.0),
      );

  static Color topGradientColor(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    if (palette.focusMode && palette.amoledMode) {
      return palette.background;
    }
    return Color.alphaBlend(
      palette.accent.withOpacity(
        palette.focusMode ? (isDark ? 0.12 : 0.08) : (isDark ? 0.22 : 0.14),
      ),
      palette.background,
    );
  }

  @override
  Widget build(BuildContext context) {
    final bg = AppPalette.of(context).background;
    final topColor = topGradientColor(context);

    return AppBar(
      toolbarHeight: toolbarClearanceHeight,
      title: title != null
          ? Padding(
              padding: const EdgeInsets.only(top: 10, bottom: 6),
              child: title,
            )
          : null,
      actions: actions != null
          ? [
              for (final action in actions!)
                Padding(
                  padding: const EdgeInsets.only(top: 10, bottom: 6),
                  child: action,
                ),
            ]
          : null,
      bottom: bottom,
      leading: leading != null
          ? Padding(
              padding: const EdgeInsets.only(top: 10, bottom: 6),
              child: leading,
            )
          : null,
      titleSpacing: titleSpacing,
      automaticallyImplyLeading: automaticallyImplyLeading,
      centerTitle: centerTitle,
      backgroundColor: Colors.transparent,
      elevation: 0,
      scrolledUnderElevation: 0,
      surfaceTintColor: Colors.transparent,
      flexibleSpace: DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [topColor, bg],
          ),
        ),
      ),
    );
  }
}
