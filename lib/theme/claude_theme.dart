import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/app_settings.dart';
import 'app_colors.dart';

/// App-wide semantic palette extension supporting Light, Dark, AMOLED Pure Black,
/// and Monochrome Focus Mode variants (plus global animation toggling).
class AppPalette extends ThemeExtension<AppPalette> {
  final Color background;
  final Color surface;
  final Color surfaceSubtle;
  final Color border;
  final Color textPrimary;
  final Color textSecondary;
  final Color textMuted;
  final Color accent;
  final Color onAccent;
  final Color present;
  final Color late;
  final Color absent;
  final Color holiday;
  final Color alert;
  final Color alertBg;
  final bool animationsEnabled;
  final bool focusMode;
  final bool amoledMode;

  const AppPalette({
    required this.background,
    required this.surface,
    required this.surfaceSubtle,
    required this.border,
    required this.textPrimary,
    required this.textSecondary,
    required this.textMuted,
    required this.accent,
    required this.onAccent,
    required this.present,
    required this.late,
    required this.absent,
    required this.holiday,
    required this.alert,
    required this.alertBg,
    required this.animationsEnabled,
    required this.focusMode,
    required this.amoledMode,
  });

  static const ColorFilter grayscaleFilter = ColorFilter.matrix(<double>[
    0.2126, 0.7152, 0.0722, 0, 0,
    0.2126, 0.7152, 0.0722, 0, 0,
    0.2126, 0.7152, 0.0722, 0, 0,
    0, 0, 0, 1, 0,
  ]);

  Duration animDuration(Duration duration) =>
      animationsEnabled ? duration : Duration.zero;

  static AppPalette of(BuildContext context) {
    final ext = Theme.of(context).extension<AppPalette>();
    if (ext != null) return ext;
    final isDark = Theme.of(context).brightness == Brightness.dark;
    return ClaudeTheme.resolvePalette(
      brightness: isDark ? Brightness.dark : Brightness.light,
      accentOption: AppColorOption.irisPastel,
    );
  }

  @override
  AppPalette copyWith({
    Color? background,
    Color? surface,
    Color? surfaceSubtle,
    Color? border,
    Color? textPrimary,
    Color? textSecondary,
    Color? textMuted,
    Color? accent,
    Color? onAccent,
    Color? present,
    Color? late,
    Color? absent,
    Color? holiday,
    Color? alert,
    Color? alertBg,
    bool? animationsEnabled,
    bool? focusMode,
    bool? amoledMode,
  }) {
    return AppPalette(
      background: background ?? this.background,
      surface: surface ?? this.surface,
      surfaceSubtle: surfaceSubtle ?? this.surfaceSubtle,
      border: border ?? this.border,
      textPrimary: textPrimary ?? this.textPrimary,
      textSecondary: textSecondary ?? this.textSecondary,
      textMuted: textMuted ?? this.textMuted,
      accent: accent ?? this.accent,
      onAccent: onAccent ?? this.onAccent,
      present: present ?? this.present,
      late: late ?? this.late,
      absent: absent ?? this.absent,
      holiday: holiday ?? this.holiday,
      alert: alert ?? this.alert,
      alertBg: alertBg ?? this.alertBg,
      animationsEnabled: animationsEnabled ?? this.animationsEnabled,
      focusMode: focusMode ?? this.focusMode,
      amoledMode: amoledMode ?? this.amoledMode,
    );
  }

  @override
  AppPalette lerp(ThemeExtension<AppPalette>? other, double t) {
    if (other is! AppPalette) return this;
    if (!animationsEnabled || !other.animationsEnabled) {
      return t < 0.5 ? this : other;
    }
    return AppPalette(
      background: Color.lerp(background, other.background, t)!,
      surface: Color.lerp(surface, other.surface, t)!,
      surfaceSubtle: Color.lerp(surfaceSubtle, other.surfaceSubtle, t)!,
      border: Color.lerp(border, other.border, t)!,
      textPrimary: Color.lerp(textPrimary, other.textPrimary, t)!,
      textSecondary: Color.lerp(textSecondary, other.textSecondary, t)!,
      textMuted: Color.lerp(textMuted, other.textMuted, t)!,
      accent: Color.lerp(accent, other.accent, t)!,
      onAccent: Color.lerp(onAccent, other.onAccent, t)!,
      present: Color.lerp(present, other.present, t)!,
      late: Color.lerp(late, other.late, t)!,
      absent: Color.lerp(absent, other.absent, t)!,
      holiday: Color.lerp(holiday, other.holiday, t)!,
      alert: Color.lerp(alert, other.alert, t)!,
      alertBg: Color.lerp(alertBg, other.alertBg, t)!,
      animationsEnabled: other.animationsEnabled,
      focusMode: other.focusMode,
      amoledMode: other.amoledMode,
    );
  }
}

/// Smooth Material 3 fade-through + subtle vertical slide route transition.
class _FluidFadeSlideTransitionsBuilder extends PageTransitionsBuilder {
  const _FluidFadeSlideTransitionsBuilder();

  @override
  Widget buildTransitions<T>(
    PageRoute<T> route,
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
    Widget child,
  ) {
    final curved = CurvedAnimation(
      parent: animation,
      curve: Curves.easeOutCubic,
      reverseCurve: Curves.easeInCubic,
    );
    return FadeTransition(
      opacity: curved,
      child: SlideTransition(
        position: Tween<Offset>(
          begin: const Offset(0, 0.03),
          end: Offset.zero,
        ).animate(curved),
        child: child,
      ),
    );
  }
}

/// Instant zero-animation route transition used when Focus Mode is active.
class _NoAnimationPageTransitionsBuilder extends PageTransitionsBuilder {
  const _NoAnimationPageTransitionsBuilder();

  @override
  Widget buildTransitions<T>(
    PageRoute<T> route,
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
    Widget child,
  ) {
    return child;
  }
}

class ClaudeTheme {
  static const String displayFont = 'Lexend';
  static const String bodyFont = 'Figtree';

  static ThemeData light(
    AppColorOption accentOption, {
    bool amoledMode = false,
    bool focusMode = false,
  }) =>
      _buildTheme(
        brightness: Brightness.light,
        accentOption: accentOption,
        amoledMode: amoledMode,
        focusMode: focusMode,
      );

  static ThemeData dark(
    AppColorOption accentOption, {
    bool amoledMode = false,
    bool focusMode = false,
  }) =>
      _buildTheme(
        brightness: Brightness.dark,
        accentOption: accentOption,
        amoledMode: amoledMode,
        focusMode: focusMode,
      );

  static AppPalette resolvePalette({
    required Brightness brightness,
    required AppColorOption accentOption,
    bool amoledMode = false,
    bool focusMode = false,
  }) {
    final isDark = brightness == Brightness.dark;
    final animationsEnabled = !focusMode;

    if (focusMode) {
      if (!isDark) {
        // Light + Focus: clean monochrome paper-light palette
        return AppPalette(
          background: const Color(0xFFFFFFFF),
          surface: const Color(0xFFF5F5F5),
          surfaceSubtle: const Color(0xFFEBEBEB),
          border: const Color(0xFFD4D4D4),
          textPrimary: const Color(0xFF141414),
          textSecondary: const Color(0xFF525252),
          textMuted: const Color(0xFF8A8A8A),
          accent: const Color(0xFF1A1A1A),
          onAccent: const Color(0xFFFFFFFF),
          present: const Color(0xFF262626),
          late: const Color(0xFF6B6B6B),
          absent: const Color(0xFFA3A3A3),
          holiday: const Color(0xFF525252),
          alert: const Color(0xFF1A1A1A),
          alertBg: const Color(0xFFE5E5E5),
          animationsEnabled: animationsEnabled,
          focusMode: true,
          amoledMode: false,
        );
      }
      if (amoledMode) {
        // AMOLED Dark + Focus: pure black (#000000) + high-contrast white/grayscale
        return const AppPalette(
          background: Color(0xFF000000),
          surface: Color(0xFF000000),
          surfaceSubtle: Color(0xFF141414),
          border: Color(0x47FFFFFF),
          textPrimary: Color(0xFFFFFFFF),
          textSecondary: Color(0xFFC2C2C2),
          textMuted: Color(0xFF888888),
          accent: Color(0xFFFFFFFF),
          onAccent: Color(0xFF000000),
          present: Color(0xFFFFFFFF),
          late: Color(0xFF9E9E9E),
          absent: Color(0xFF525252),
          holiday: Color(0xFFD4D4D4),
          alert: Color(0xFFFFFFFF),
          alertBg: Color(0xFF141414),
          animationsEnabled: false,
          focusMode: true,
          amoledMode: true,
        );
      }
      // Regular Dark + Focus: soft neutral dark-slate monochrome
      return const AppPalette(
        background: Color(0xFF141414),
        surface: Color(0xFF1E1E1E),
        surfaceSubtle: Color(0xFF282828),
        border: Color(0xFF3A3A3A),
        textPrimary: Color(0xFFEDEDED),
        textSecondary: Color(0xFFA3A3A3),
        textMuted: Color(0xFF737373),
        accent: Color(0xFFE5E5E5),
        onAccent: Color(0xFF141414),
        present: Color(0xFFD4D4D4),
        late: Color(0xFF8C8C8C),
        absent: Color(0xFF525252),
        holiday: Color(0xFFA3A3A3),
        alert: Color(0xFFD4D4D4),
        alertBg: Color(0xFF282828),
        animationsEnabled: false,
        focusMode: true,
        amoledMode: false,
      );
    }

    if (!isDark) {
      return AppPalette(
        background: AppColors.lightBg,
        surface: AppColors.lightSurface,
        surfaceSubtle: AppColors.lightSurfaceSubtle,
        border: AppColors.lightBorder,
        textPrimary: AppColors.lightTextPrimary,
        textSecondary: AppColors.lightTextSecondary,
        textMuted: AppColors.lightTextMuted,
        accent: accentOption.color,
        onAccent: Colors.white,
        present: AppColors.present,
        late: AppColors.late,
        absent: AppColors.absent,
        holiday: AppColors.holiday,
        alert: AppColors.alertRed,
        alertBg: AppColors.alertRedBg,
        animationsEnabled: animationsEnabled,
        focusMode: false,
        amoledMode: false,
      );
    }

    if (amoledMode) {
      // AMOLED Dark + Normal color accent: pure black surfaces & crisp white outlines
      return AppPalette(
        background: const Color(0xFF000000),
        surface: const Color(0xFF000000),
        surfaceSubtle: const Color(0xFF141414),
        border: const Color(0x47FFFFFF),
        textPrimary: const Color(0xFFFFFFFF),
        textSecondary: const Color(0xFFB8B8B8),
        textMuted: const Color(0xFF828282),
        accent: accentOption.color,
        onAccent: Colors.white,
        present: AppColors.present,
        late: AppColors.late,
        absent: AppColors.absent,
        holiday: AppColors.holiday,
        alert: AppColors.alertRed,
        alertBg: const Color(0xFF1A0A0A),
        animationsEnabled: animationsEnabled,
        focusMode: false,
        amoledMode: true,
      );
    }

    // Regular Warm Dark
    return AppPalette(
      background: AppColors.darkBg,
      surface: AppColors.darkSurface,
      surfaceSubtle: AppColors.darkSurfaceSubtle,
      border: AppColors.darkBorder,
      textPrimary: AppColors.darkTextPrimary,
      textSecondary: AppColors.darkTextSecondary,
      textMuted: AppColors.darkTextMuted,
      accent: accentOption.color,
      onAccent: Colors.white,
      present: AppColors.present,
      late: AppColors.late,
      absent: AppColors.absent,
      holiday: AppColors.holiday,
      alert: AppColors.alertRed,
      alertBg: AppColors.alertRedBgDark,
      animationsEnabled: animationsEnabled,
      focusMode: false,
      amoledMode: false,
    );
  }

  static TextTheme _buildTextTheme(Color textPrimary, Color textSecondary) {
    return TextTheme(
      displayLarge: TextStyle(fontFamily: displayFont, color: textPrimary),
      displayMedium: TextStyle(fontFamily: displayFont, color: textPrimary),
      displaySmall: TextStyle(fontFamily: displayFont, color: textPrimary),
      headlineLarge: TextStyle(fontFamily: displayFont, color: textPrimary),
      headlineMedium: TextStyle(fontFamily: displayFont, color: textPrimary),
      headlineSmall: TextStyle(fontFamily: displayFont, color: textPrimary),
      titleLarge: TextStyle(fontFamily: displayFont, fontWeight: FontWeight.w700, color: textPrimary),
      titleMedium: TextStyle(fontFamily: displayFont, fontWeight: FontWeight.w600, color: textPrimary),
      titleSmall: TextStyle(fontFamily: displayFont, fontWeight: FontWeight.w600, color: textPrimary),
      bodyLarge: TextStyle(fontFamily: bodyFont, color: textPrimary),
      bodyMedium: TextStyle(fontFamily: bodyFont, color: textPrimary),
      bodySmall: TextStyle(fontFamily: bodyFont, color: textSecondary),
      labelLarge: TextStyle(fontFamily: bodyFont, fontWeight: FontWeight.w600, color: textPrimary),
      labelMedium: TextStyle(fontFamily: bodyFont, color: textSecondary),
      labelSmall: TextStyle(fontFamily: bodyFont, color: textSecondary),
    );
  }

  static ThemeData _buildTheme({
    required Brightness brightness,
    required AppColorOption accentOption,
    bool amoledMode = false,
    bool focusMode = false,
  }) {
    final isDark = brightness == Brightness.dark;
    final palette = resolvePalette(
      brightness: brightness,
      accentOption: accentOption,
      amoledMode: amoledMode,
      focusMode: focusMode,
    );
    final primary = palette.accent;
    final onPrimary = palette.onAccent;
    final bg = palette.background;
    final surface = palette.surface;
    final surfaceSubtle = palette.surfaceSubtle;
    final border = palette.border;
    final textPrimary = palette.textPrimary;
    final textSecondary = palette.textSecondary;
    final textMuted = palette.textMuted;
    final dialBg = (isDark && amoledMode)
        ? const Color(0xFF000000)
        : (isDark && !focusMode ? const Color(0xFF322F2B) : surfaceSubtle);
    final selectedBgOpacity = isDark ? 0.22 : 0.16;

    final colorScheme = isDark
        ? ColorScheme.dark(
            primary: primary,
            onPrimary: onPrimary,
            secondary: primary.withOpacity(0.85),
            onSecondary: onPrimary,
            surface: surface,
            onSurface: textPrimary,
            error: palette.alert,
            onError: onPrimary,
          )
        : ColorScheme.light(
            primary: primary,
            onPrimary: onPrimary,
            secondary: primary.withOpacity(0.85),
            onSecondary: onPrimary,
            surface: surface,
            onSurface: textPrimary,
            error: palette.alert,
            onError: onPrimary,
          );

    final PageTransitionsBuilder transitionsBuilder = focusMode
        ? const _NoAnimationPageTransitionsBuilder()
        : const _FluidFadeSlideTransitionsBuilder();

    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: bg,
      canvasColor: bg,
      fontFamily: bodyFont,
      extensions: [palette],
      pageTransitionsTheme: PageTransitionsTheme(
        builders: {
          TargetPlatform.android: transitionsBuilder,
          TargetPlatform.iOS: transitionsBuilder,
          TargetPlatform.linux: transitionsBuilder,
          TargetPlatform.macOS: transitionsBuilder,
          TargetPlatform.windows: transitionsBuilder,
        },
      ),
      textTheme: _buildTextTheme(textPrimary, textSecondary),
      appBarTheme: AppBarTheme(
        backgroundColor: bg,
        foregroundColor: textPrimary,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        systemOverlayStyle: SystemUiOverlayStyle(
          statusBarColor: Colors.transparent,
          statusBarIconBrightness: isDark ? Brightness.light : Brightness.dark,
        ),
        titleTextStyle: TextStyle(
          fontFamily: displayFont,
          fontSize: 22,
          fontWeight: FontWeight.w700,
          color: textPrimary,
          letterSpacing: -0.3,
        ),
      ),
      cardTheme: CardThemeData(
        color: surface,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: BorderSide(color: border, width: 1),
        ),
        margin: EdgeInsets.zero,
      ),
      dividerTheme: DividerThemeData(
        color: border,
        thickness: 1,
        space: 1,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: surface,
        surfaceTintColor: Colors.transparent,
        titleTextStyle: TextStyle(
          fontFamily: displayFont,
          fontSize: 20,
          fontWeight: FontWeight.w700,
          color: textPrimary,
        ),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: BorderSide(color: border, width: 1),
        ),
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: surface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: const BorderRadius.vertical(top: Radius.circular(24)),
          side: BorderSide(color: border, width: 1),
        ),
      ),
      popupMenuTheme: PopupMenuThemeData(
        color: surface,
        surfaceTintColor: Colors.transparent,
        elevation: amoledMode ? 0 : 6,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(16),
          side: BorderSide(color: border, width: 1),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: amoledMode && isDark,
        fillColor: (amoledMode && isDark) ? const Color(0xFF000000) : null,
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide(color: border),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: BorderSide(color: primary, width: 1.6),
        ),
      ),
      bottomNavigationBarTheme: BottomNavigationBarThemeData(
        backgroundColor: surface,
        selectedItemColor: primary,
        unselectedItemColor: textMuted,
        elevation: 8,
        type: BottomNavigationBarType.fixed,
      ),
      floatingActionButtonTheme: FloatingActionButtonThemeData(
        backgroundColor: primary,
        foregroundColor: onPrimary,
        elevation: (amoledMode || focusMode) ? 0 : 2,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      sliderTheme: SliderThemeData(
        activeTrackColor: primary,
        inactiveTrackColor: border,
        thumbColor: primary,
        overlayColor: primary.withOpacity(isDark ? 0.2 : 0.15),
      ),
      switchTheme: SwitchThemeData(
        thumbColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.disabled)) {
            return textMuted;
          }
          if (states.contains(WidgetState.selected)) {
            return onPrimary;
          }
          return isDark ? const Color(0xFFD4D4D4) : textSecondary;
        }),
        trackColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) {
            return primary;
          }
          return isDark
              ? (amoledMode ? const Color(0xFF1E1E1E) : surfaceSubtle)
              : surfaceSubtle;
        }),
        trackOutlineColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) {
            return Colors.transparent;
          }
          return amoledMode ? const Color(0x66FFFFFF) : border;
        }),
        trackOutlineWidth: WidgetStateProperty.resolveWith(
          (states) => states.contains(WidgetState.selected) ? 0.0 : 1.4,
        ),
      ),
      timePickerTheme: TimePickerThemeData(
        backgroundColor: surface,
        dialBackgroundColor: dialBg,
        dialHandColor: primary,
        dialTextColor: WidgetStateColor.resolveWith(
          (states) => states.contains(WidgetState.selected) ? onPrimary : textPrimary,
        ),
        hourMinuteColor: WidgetStateColor.resolveWith(
          (states) => states.contains(WidgetState.selected)
              ? primary.withOpacity(selectedBgOpacity)
              : surfaceSubtle,
        ),
        hourMinuteTextColor: WidgetStateColor.resolveWith(
          (states) => states.contains(WidgetState.selected) ? primary : textPrimary,
        ),
        dayPeriodColor: WidgetStateColor.resolveWith(
          (states) => states.contains(WidgetState.selected)
              ? primary.withOpacity(selectedBgOpacity)
              : surfaceSubtle,
        ),
        dayPeriodTextColor: WidgetStateColor.resolveWith(
          (states) => states.contains(WidgetState.selected) ? primary : textSecondary,
        ),
        dayPeriodBorderSide: BorderSide(color: border),
        entryModeIconColor: textSecondary,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(24),
          side: BorderSide(color: border),
        ),
      ),
    );
  }
}
