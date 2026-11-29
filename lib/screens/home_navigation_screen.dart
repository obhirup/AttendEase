import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:provider/provider.dart';
import '../providers/settings_provider.dart';
import '../theme/claude_theme.dart';
import 'attendance/daily_attendance_screen.dart';
import 'dashboard/combined_dashboard_screen.dart';
import 'settings/settings_screen.dart';
import 'timetable/timetable_screen.dart';

class HomeNavigationScreen extends StatefulWidget {
  const HomeNavigationScreen({super.key});

  @override
  State<HomeNavigationScreen> createState() => _HomeNavigationScreenState();
}

class _NavItemConfig {
  final IconData icon;
  final IconData selectedIcon;
  final String label;

  const _NavItemConfig({
    required this.icon,
    required this.selectedIcon,
    required this.label,
  });
}

class _HomeNavigationScreenState extends State<HomeNavigationScreen>
    with SingleTickerProviderStateMixin {
  int _currentIndex = 0;
  int _previousIndex = 0;
  int _slideDirection = 1;
  bool _isNavBarVisible = true;
  late final AnimationController _tabController = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 220),
    value: 1.0,
  );

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  static const List<_NavItemConfig> _navItems = [
    _NavItemConfig(
      icon: Icons.check_circle_outline,
      selectedIcon: Icons.check_circle,
      label: 'Attendance',
    ),
    _NavItemConfig(
      icon: Icons.calendar_today_outlined,
      selectedIcon: Icons.calendar_today,
      label: 'Timetable',
    ),
    _NavItemConfig(
      icon: Icons.analytics_outlined,
      selectedIcon: Icons.analytics,
      label: 'Dashboard',
    ),
    _NavItemConfig(
      icon: Icons.settings_outlined,
      selectedIcon: Icons.settings,
      label: 'Settings',
    ),
  ];

  final List<Widget> _screens = const [
    DailyAttendanceScreen(),
    TimetableScreen(),
    CombinedDashboardScreen(),
    SettingsScreen(),
  ];

  bool _handleScrollNotification(ScrollNotification notification) {
    if (notification.metrics.axis != Axis.vertical) {
      return false;
    }

    final isScrollable = notification.metrics.maxScrollExtent > 12.0;
    if (!isScrollable) {
      if (!_isNavBarVisible) {
        setState(() => _isNavBarVisible = true);
      }
      return false;
    }

    if (notification is UserScrollNotification) {
      if (notification.direction == ScrollDirection.reverse && _isNavBarVisible) {
        setState(() => _isNavBarVisible = false);
      } else if (notification.direction == ScrollDirection.forward && !_isNavBarVisible) {
        setState(() => _isNavBarVisible = true);
      }
    }
    return false;
  }

  @override
  Widget build(BuildContext context) {
    final palette = AppPalette.of(context);
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primary = palette.accent;
    final hideLabels = context.watch<SettingsProvider>().hideNavBarLabels;
    final iconSize = hideLabels ? 28.0 : 24.0;

    return Scaffold(
      extendBody: true,
      body: NotificationListener<ScrollNotification>(
        onNotification: _handleScrollNotification,
        child: AnimatedBuilder(
          animation: _tabController,
          builder: (context, _) {
            final t = Curves.easeOutCubic.transform(_tabController.value);
            final isAnimating = _tabController.isAnimating &&
                palette.animationsEnabled &&
                _previousIndex != _currentIndex;
            return Stack(
              fit: StackFit.expand,
              children: [
                for (int i = 0; i < _screens.length; i++)
                  _buildTabPage(
                    index: i,
                    child: _screens[i],
                    t: t,
                    isAnimating: isAnimating,
                  ),
              ],
            );
          },
        ),
      ),
      bottomNavigationBar: AnimatedSlide(
        offset: _isNavBarVisible ? Offset.zero : const Offset(0, 1.4),
        duration: palette.animDuration(const Duration(milliseconds: 220)),
        curve: Curves.easeOutCubic,
        child: AnimatedOpacity(
          opacity: _isNavBarVisible ? 1.0 : 0.0,
          duration: palette.animDuration(const Duration(milliseconds: 180)),
          child: IgnorePointer(
            ignoring: !_isNavBarVisible,
            child: SafeArea(
              top: false,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
                child: Container(
                  key: const ValueKey('floating_nav_bar'),
                  height: 66,
                  padding: const EdgeInsets.all(5),
                  decoration: BoxDecoration(
                    color: palette.surface,
                    borderRadius: BorderRadius.circular(28),
                    border: Border.all(
                      color: palette.border,
                      width: 1,
                    ),
                    boxShadow: (palette.amoledMode || palette.focusMode)
                        ? const []
                        : [
                            BoxShadow(
                              color: Colors.black.withOpacity(isDark ? 0.30 : 0.08),
                              blurRadius: 16,
                              offset: const Offset(0, 4),
                            ),
                          ],
                  ),
                  child: Row(
                    children: [
                      for (int i = 0; i < _navItems.length; i++)
                        Expanded(
                          child: _buildNavSlot(
                            item: _navItems[i],
                            index: i,
                            isSelected: _currentIndex == i,
                            hideLabels: hideLabels,
                            iconSize: iconSize,
                            primary: primary,
                            palette: palette,
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildTabPage({
    required int index,
    required Widget child,
    required double t,
    required bool isAnimating,
  }) {
    final isCurrent = index == _currentIndex;
    final isLeaving = isAnimating && index == _previousIndex;

    Widget content = child;
    if (isAnimating) {
      if (isCurrent) {
        content = Opacity(
          opacity: t.clamp(0.0, 1.0),
          child: Transform.translate(
            offset: Offset(18.0 * _slideDirection * (1.0 - t), 0),
            child: child,
          ),
        );
      } else if (isLeaving) {
        content = Opacity(
          opacity: (1.0 - t).clamp(0.0, 1.0),
          child: Transform.translate(
            offset: Offset(-18.0 * _slideDirection * t, 0),
            child: child,
          ),
        );
      }
    }

    return Offstage(
      offstage: !isCurrent && !isLeaving,
      child: TickerMode(
        enabled: isCurrent,
        child: IgnorePointer(
          ignoring: !isCurrent,
          child: content,
        ),
      ),
    );
  }

  Widget _buildNavSlot({
    required _NavItemConfig item,
    required int index,
    required bool isSelected,
    required bool hideLabels,
    required double iconSize,
    required Color primary,
    required AppPalette palette,
  }) {
    final color = isSelected ? primary : palette.textSecondary;

    final slot = Semantics(
      button: true,
      selected: isSelected,
      label: item.label,
      child: Material(
        type: MaterialType.transparency,
        child: InkWell(
          borderRadius: BorderRadius.circular(23),
          onTap: () {
            if (_currentIndex == index) {
              if (!_isNavBarVisible) {
                setState(() => _isNavBarVisible = true);
              }
              return;
            }
            if (!palette.animationsEnabled) {
              setState(() {
                _previousIndex = index;
                _currentIndex = index;
                _isNavBarVisible = true;
              });
              _tabController.value = 1.0;
              return;
            }
            setState(() {
              _slideDirection = index > _currentIndex ? 1 : -1;
              _previousIndex = _currentIndex;
              _currentIndex = index;
              _isNavBarVisible = true;
            });
            _tabController.forward(from: 0.0);
          },
          child: AnimatedContainer(
            key: ValueKey('nav_slot_$index'),
            duration: palette.animDuration(const Duration(milliseconds: 200)),
            curve: Curves.easeOutCubic,
            height: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 4),
            decoration: BoxDecoration(
              color: isSelected ? primary.withOpacity(0.18) : Colors.transparent,
              borderRadius: BorderRadius.circular(23),
            ),
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(
                  isSelected ? item.selectedIcon : item.icon,
                  size: iconSize,
                  color: color,
                ),
                if (!hideLabels) ...[
                  const SizedBox(height: 2),
                  Text(
                    item.label,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      fontSize: 11,
                      height: 1.1,
                      fontWeight: isSelected ? FontWeight.w700 : FontWeight.w500,
                      color: color,
                    ),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );

    return hideLabels ? Tooltip(message: item.label, child: slot) : slot;
  }
}
