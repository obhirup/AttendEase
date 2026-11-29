import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../theme/claude_theme.dart';

class AttendanceProgressRing extends StatelessWidget {
  final double percentage; // 0 to 100
  final double minimumRequired; // e.g. 75.0
  final double size;
  final double strokeWidth;
  final String? subtitle;

  const AttendanceProgressRing({
    super.key,
    required this.percentage,
    required this.minimumRequired,
    this.size = 150,
    this.strokeWidth = 10,
    this.subtitle,
  });

  bool get isBelowPar => percentage < minimumRequired;

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;

    // Highlight in bold alert color if below par (monochrome in Focus mode)
    final activeColor = isBelowPar ? palette.alert : palette.accent;
    final trackColor = isBelowPar
        ? palette.alertBg
        : (isDark ? palette.border : palette.surfaceSubtle);

    final clampedPct = percentage.clamp(0.0, 100.0);
    final targetProgress = clampedPct / 100.0;
    final innerHorizontalPadding = strokeWidth + (size * 0.08);
    final innerGap = size < 130 ? 2.0 : 4.0;
    final subtitleFontSize = math.max(9.0, size * 0.085);
    final ringDuration = palette.animDuration(const Duration(milliseconds: 550));

    return SizedBox(
      width: size,
      height: size,
      child: Stack(
        alignment: Alignment.center,
        children: [
          // Circular Progress Track & Fill with smooth sweep
          TweenAnimationBuilder<double>(
            tween: Tween<double>(
              begin: palette.animationsEnabled ? 0.0 : targetProgress,
              end: targetProgress,
            ),
            duration: ringDuration,
            curve: Curves.easeOutCubic,
            builder: (context, animatedProgress, _) {
              return CustomPaint(
                size: Size(size, size),
                painter: _RingPainter(
                  progress: animatedProgress,
                  trackColor: trackColor,
                  progressColor: activeColor,
                  strokeWidth: strokeWidth,
                ),
              );
            },
          ),
          // Center Text with generous inner breathing room
          Padding(
            padding: EdgeInsets.symmetric(horizontal: innerHorizontalPadding),
            child: FittedBox(
              fit: BoxFit.scaleDown,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    '${clampedPct.toStringAsFixed(1)}%',
                    style: TextStyle(
                      fontFamily: 'Lexend',
                      fontSize: size * 0.195,
                      fontWeight: FontWeight.w700,
                      color: isBelowPar ? palette.alert : palette.textPrimary,
                      letterSpacing: -0.5,
                    ),
                  ),
                  if (subtitle != null) ...[
                    SizedBox(height: innerGap),
                    Text(
                      subtitle!,
                      style: TextStyle(
                        fontSize: subtitleFontSize,
                        fontWeight: FontWeight.w600,
                        color: isBelowPar
                            ? palette.alert
                            : (isDark ? palette.textMuted : palette.textSecondary),
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _RingPainter extends CustomPainter {
  final double progress;
  final Color trackColor;
  final Color progressColor;
  final double strokeWidth;

  _RingPainter({
    required this.progress,
    required this.trackColor,
    required this.progressColor,
    required this.strokeWidth,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final radius = (size.width - strokeWidth) / 2;

    final trackPaint = Paint()
      ..color = trackColor
      ..strokeWidth = strokeWidth
      ..style = PaintingStyle.stroke
      ..strokeCap = StrokeCap.round;

    final progressPaint = Paint()
      ..color = progressColor
      ..strokeWidth = strokeWidth
      ..style = PaintingStyle.stroke
      ..strokeCap = StrokeCap.round;

    // Background circle
    canvas.drawCircle(center, radius, trackPaint);

    // Progress arc starting from top (-pi / 2)
    const startAngle = -math.pi / 2;
    final sweepAngle = 2 * math.pi * progress;

    if (progress > 0) {
      canvas.drawArc(
        Rect.fromCircle(center: center, radius: radius),
        startAngle,
        sweepAngle,
        false,
        progressPaint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _RingPainter oldDelegate) {
    return oldDelegate.progress != progress ||
        oldDelegate.progressColor != progressColor ||
        oldDelegate.trackColor != trackColor ||
        oldDelegate.strokeWidth != strokeWidth;
  }
}
