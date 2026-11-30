# Changelog

All notable changes to AttendEase are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.0-beta] - 2026-11-30

### Added
- Full native Android rewrite in **Kotlin** and **Jetpack Compose (Material 3)** while keeping package ID `com.obhirup.attendease` and `v0.2.0-beta` JSON backup compatibility.
- Liquid/frosted glass floating bottom navigation bar (`GlassNavBar`) with tactile drag-to-scrub physics, vertical-overflow auto-hide, and progressive Haze `2.1.0` bottom blur and darkening scrim.
- Scroll-reactive collapsing Settings header and prominent tonal top gradients.
- Focus & Performance settings tab with 3 independent toggles: **Disable Animations**, **Disable Translucency**, and **Monochrome Mode**.
- Live `6.dp` background blur behind dialogs and dropdown menus with uniform hairline popup borders.
- Native `AlarmManager` rolling 7-day holiday-aware class/reminder notification scheduler with exact-alarm guidance and `BOOT_COMPLETED` / `TIME_CHANGED` / `TIMEZONE_CHANGED` rescheduling.
- Native Android monochrome `<monochrome>` themed icon layers across all 6 adaptive launcher icon variants (`Iris Pastel`, `Blue`, `Pastel Red`, `Pink`, `Emerald`, `Amber`) for Material You and Nothing OS 4.0.
- Dedicated **Archived Timetables** screen inside **Settings → Attendance & Timetable**.
- Read-only **Class Overview** dialog when tapping class cards on the Timetable screen.
- Anchor-matched dropdown widths, pill-style tabs in Subjects & Teachers, alphabetical Subject/Teacher catalog sorting, and SAF backup folder location reporting.

### Changed
- Unified Timetable management into a single `Manage Timetables` flow and standardized "Timetable" terminology across tabs, settings, and dialogs.
- Refined AMOLED dark theme palette for softer contrast and lower glare.
- Replaced per-class copy from the 3-dot card menu with unified `Copy` routine actions.
- Renamed "Copy Day" action to **Copy** and replaced Material 3 sparkle ripples on custom nav bar slots.

### Fixed
- Fixed `GlassNavBar` drag-to-scrub stalling on continuous 60–120Hz pointer motion ("drag and hold" regression) via a conflated `snapTo` drag channel.
- Fixed dragging into and out of the `Settings` tab (slot 3), out-of-bounds pointer clamping/sync on drag release or cancel, and stale gesture lambdas after tab switches or menu interactions.
- Fixed Daily Attendance date pill width shifts across weekdays and multi-timetable reminder rescheduling when schedules or holidays change.
- Fixed Dashboard overall progress ring clipping and uneven stat tile alignment.
- Preserved `100%` `v0.2.0-beta` JSON backup import/export parity, including legacy preference keys and `latePoints`.

## [0.2.0-beta] - Legacy Flutter Release

### Summary
- Initial beta release built with Flutter (`provider`, `shared_preferences`, `intl`).
- Daily attendance tracking (Present / Late / Absent with custom late weighting and holidays), multi-timetable management with archiving, dashboard analytics with bunk predictor and goal tracker, 20-week heatmap, selectable light/dark/AMOLED accent themes, class reminders, and local JSON backup/restore.

[0.3.0-beta]: https://github.com/obhirup/AttendEase/compare/v0.2.0-beta...v0.3.0-beta
[0.2.0-beta]: https://github.com/obhirup/AttendEase/releases/tag/v0.2.0-beta
