import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../../models/app_settings.dart';
import '../../../providers/settings_provider.dart';
import '../../../theme/claude_theme.dart';
import '../../../widgets/claude_card.dart';
import '../../../widgets/gradient_app_bar.dart';

class AppIconNavigationScreen extends StatelessWidget {
  const AppIconNavigationScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = context.watch<SettingsProvider>();
    final palette = AppPalette.of(context);

    return Scaffold(
      appBar: const GradientAppBar(
        title: Text(
          'App Icon & Navigation',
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
                  'App Icon',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 4),
                Text(
                  'Customize your home screen launcher icon in Material 3 Expressive style',
                  style: TextStyle(
                    fontSize: 12,
                    color: palette.textSecondary,
                  ),
                ),
                const SizedBox(height: 14),
                GridView.builder(
                  shrinkWrap: true,
                  physics: const NeverScrollableScrollPhysics(),
                  itemCount: AppColorOption.values.length,
                  gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                    crossAxisCount: 3,
                    mainAxisSpacing: 12,
                    crossAxisSpacing: 10,
                    childAspectRatio: 0.92,
                  ),
                  itemBuilder: (context, idx) {
                    final opt = AppColorOption.values[idx];
                    final isSelected = settings.appIconColor == opt;
                    final tileAccent = palette.focusMode ? palette.accent : opt.color;
                    final preview = _ExpressiveAppIconPreview(option: opt, size: 52);

                    return InkWell(
                      onTap: () async {
                        if (isSelected) return;
                        await settings.setAppIconColor(opt);
                        if (context.mounted) {
                          ScaffoldMessenger.of(context)
                            ..clearSnackBars()
                            ..showSnackBar(
                              SnackBar(
                                content: Text(
                                  'Launcher icon updated to ${opt.label}. Your home screen may take a moment to refresh.',
                                ),
                              ),
                            );
                        }
                      },
                      borderRadius: BorderRadius.circular(16),
                      child: AnimatedContainer(
                        duration: palette.animDuration(const Duration(milliseconds: 160)),
                        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 8),
                        decoration: BoxDecoration(
                          color: isSelected
                              ? tileAccent.withOpacity(0.14)
                              : palette.surfaceSubtle,
                          borderRadius: BorderRadius.circular(16),
                          border: Border.all(
                            color: isSelected ? tileAccent : palette.border,
                            width: isSelected ? 2 : 1,
                          ),
                        ),
                        child: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            Stack(
                              clipBehavior: Clip.none,
                              children: [
                                palette.focusMode
                                    ? ColorFiltered(
                                        colorFilter: AppPalette.grayscaleFilter,
                                        child: preview,
                                      )
                                    : preview,
                                if (isSelected)
                                  Positioned(
                                    right: -4,
                                    bottom: -4,
                                    child: Container(
                                      width: 20,
                                      height: 20,
                                      decoration: BoxDecoration(
                                        color: tileAccent,
                                        shape: BoxShape.circle,
                                        border: Border.all(
                                          color: palette.surface,
                                          width: 2,
                                        ),
                                      ),
                                      child: Icon(
                                        Icons.check_rounded,
                                        size: 12,
                                        color: palette.focusMode ? palette.onAccent : Colors.white,
                                      ),
                                    ),
                                  ),
                              ],
                            ),
                            const SizedBox(height: 8),
                            Text(
                              opt.label,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(
                                fontSize: 11.5,
                                fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
                                color: isSelected ? tileAccent : palette.textPrimary,
                              ),
                            ),
                          ],
                        ),
                      ),
                    );
                  },
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          ClaudeCard(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'Navigation Bar',
                  style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                ),
                const SizedBox(height: 4),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text(
                    'Hide Navigation Bar Labels',
                    style: TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                  ),
                  subtitle: Text(
                    'Show icons only in the bottom navigation bar',
                    style: TextStyle(
                      fontSize: 12,
                      color: palette.textSecondary,
                    ),
                  ),
                  value: settings.hideNavBarLabels,
                  onChanged: (val) => settings.setHideNavBarLabels(val),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _ExpressiveAppIconPreview extends StatelessWidget {
  final AppColorOption option;
  final double size;

  const _ExpressiveAppIconPreview({
    required this.option,
    this.size = 52,
  });

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(size * 0.28),
      child: SizedBox(
        width: size,
        height: size,
        child: CustomPaint(
          painter: _ExpressiveAppIconPainter(
            backgroundColor: option.color,
            foregroundAccent: option.iconForegroundColor,
          ),
        ),
      ),
    );
  }
}

class _ExpressiveAppIconPainter extends CustomPainter {
  final Color backgroundColor;
  final Color foregroundAccent;

  _ExpressiveAppIconPainter({
    required this.backgroundColor,
    required this.foregroundAccent,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final scale = size.width / 108.0;

    final bgPaint = Paint()..color = backgroundColor;
    canvas.drawRect(Offset.zero & size, bgPaint);

    canvas.save();
    canvas.scale(scale);

    final squircleRect = RRect.fromRectAndRadius(
      const Rect.fromLTWH(30, 30, 48, 48),
      const Radius.circular(14),
    );
    canvas.drawRRect(squircleRect, Paint()..color = const Color(0xFFFAF8F4));

    final sparkPath = Path()
      ..moveTo(40.5, 36.2)
      ..quadraticBezierTo(40.5, 41.0, 45.3, 41.0)
      ..quadraticBezierTo(40.5, 41.0, 40.5, 45.8)
      ..quadraticBezierTo(40.5, 41.0, 35.7, 41.0)
      ..quadraticBezierTo(40.5, 41.0, 40.5, 36.2)
      ..close();
    canvas.drawPath(sparkPath, Paint()..color = backgroundColor);

    final checkPaint = Paint()
      ..color = foregroundAccent
      ..style = PaintingStyle.stroke
      ..strokeWidth = 6.0
      ..strokeCap = StrokeCap.round
      ..strokeJoin = StrokeJoin.round;

    final checkPath = Path()
      ..moveTo(41.5, 55.5)
      ..lineTo(50.0, 64.0)
      ..lineTo(66.5, 45.5);
    canvas.drawPath(checkPath, checkPaint);

    canvas.restore();
  }

  @override
  bool shouldRepaint(covariant _ExpressiveAppIconPainter oldDelegate) {
    return oldDelegate.backgroundColor != backgroundColor ||
        oldDelegate.foregroundAccent != foregroundAccent;
  }
}
