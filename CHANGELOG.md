# Changelog

All notable changes to AttendEase are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.7-beta] - 2026-12-01

### Added
- **1:1 Live-Gliding GlassNavBar:** Bound `Daily`, `Timetable`, `Dashboard`, and `Settings` to a warm `HorizontalPager` (`beyondViewportPageCount = 3`) with absolute-X pointer tracking, catch-up glide on remote hold/drag, M3 Expressive spring settle, and draw-phase-only 120Hz updates.
- **Vertical Spring Overscroll:** Added vertical-only spring overscroll bounce (`SpringOverscrollEffect` via `LocalOverscrollFactory`) across scrollable screens, strictly gated to actual top and bottom edges.
- **Predictive Back & Shared Axis X Navigation:** Enabled Android Predictive Back (`android:enableOnBackInvokedCallback="true"`) with edge-aware Shared Axis X horizontal slide transitions (`Depth 0 <-> 1 <-> 2`) and zero luminance dip across forward, tap-back, and predictive back gestures.
- **Focus Mode Bypass:** Automatically bypasses spring overscroll, predictive back scrubbing, and Shared Axis motion when **Disable Animations** is active.

## [0.3.6-beta] - 2026-12-01

### Added
- Individual class and whole-day **Cancelled** attendance status across Daily Attendance, Log Editor, and History, with automatic exclusion from Class Start Reminders and Missed Attendance Prompts.
- Attendance granting for cancelled classes: global **Grant Attendance on Cancelled Days** toggle (**Settings -> Attendance -> Criteria & Goals**), per-day **Grant Attendance** toggle on the **Day Cancelled** banner, and per-class **Grant Attendance** toggle for mixed days and individual classes.
- **Cancelled** stat tile in a symmetric 2x2 Dashboard **Overall Attendance** grid (`Conducted`, `Present`, `Absent`, `Cancelled`) keeping raw held and cancelled counts truthful while crediting granted cancelled classes in attendance percentage, progress ring, subject breakdown, and Bunk Predictor.
- Full-year (`Jan 1 - Dec 31`) Activity Heatmap with month headers, compact year pill, current-week auto-scroll, smooth pull-past-edge year switching, and theme-colored Holiday markers across the displayed year.
- **Auto-Hide Navigation Bar** toggle under **Settings -> Personalization -> App Icon & Navigation** (disabled by default so the navigation bar stays visible unless enabled).
- Direct notification tap routing to the **Daily Attendance** tab on both cold start and warm app resume.

### Changed
- Reorganized Settings into a streamlined 5-card root (**Attendance**, **Timetable**, **Personalization**, **Focus**, **Backup & Restore**), splitting **Attendance** (**Criteria & Goals**, **Holidays**, **Reminders**) and **Timetable** (**Manage Timetables**, **Archived Timetables**, **Subjects & Teachers**, **Default Class Duration**).
- Decluttered Settings, Focus, and dialog screens by removing redundant explanatory subtitles, renaming **Notifications & Reminders** to **Reminders**, collapsing **Custom & Public Holidays** by default, and reorganizing reminder presets into a symmetric 2x2 grid.
- Applied selective popup blur: retained background blur for central modal dialogs and removed background blur from compact anchored dropdowns and overflow menus while boosting surface and border contrast.
- Removed **Manage Timetables** from the Timetable selector dropdown and removed Absence Reason from active UI while retaining backward-compatible JSON backup import for `v0.2.0-beta` through `v0.3.5-beta`.

### Fixed
- Fixed vertically squished **Update** button in the **Edit or Remove Holiday** dialog and hardened multi-action dialog footers against narrow-width wrapping.
- Fixed Dashboard progress ring label truncation and removed the redundant red predictor warning below the goal bar.
- Fixed single-line preset row and duplicate range wording in the **Default Class Duration** dialog, and resolved title cutoff on **Default Class Duration** and **Custom & Public Holidays**.

## [0.3.5-beta] - 2026-11-30

### Added
- **Default Class Duration Setting:** Configurable default class length under **Settings → Attendance & Timetable** (`45 min` default) that automatically fills the end time when choosing a start time in the Add/Edit Class editor, with full JSON backup compatibility (`v0.2.0-beta` / `v0.3.0-beta` / `v0.3.5-beta`).
- **Teacher Initials on Class Cards:** Displays computed teacher initials badges on timetable class cards and weekly calendar slots for quick visual identification.
- **Back-to-Back Add Next Class:** Added `"Add Next Class"` to class card overflow menus to immediately schedule a consecutive session starting at the previous class end time using the default duration.
- **Same-Day Copy:** Extended the **Copy** dialog to support copying one or more classes onto the same weekday (within the active timetable or across timetables) with custom or auto-shifted target start times and conflict awareness.
- **Timetable Long-Press Multi-Select & Batch Actions:** Long-press any class card in List or Calendar view to enter multi-select mode with a contextual top bar (`Select All`, batch **Copy**, and atomic batch **Delete**) honoring `disableAnimations`, `disableTranslucency`, and `monochromeMode`.

### Changed
- **Timetable Terminology Unification:** Audited and standardized all user-facing strings across screens, dialogs, snackbars, and settings to consistently use `"Timetable"` / `"Timetables"` / `"College Timetable"`.
- **Compose & Codebase Cleanup:** Removed dead helpers, annotated immutable models with `@Immutable`, added `LazyColumn` `contentType` keys, and reduced redundant allocations and recompositions across Timetable, Dashboard, Catalog, and History views.
- **Release Hardening & APK Optimization:** Enabled R8 full-mode code minification (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), redundant `META-INF` / `DebugProbesKt.bin` packaging exclusions, and targeted ProGuard/R8 rules for Kotlinx Serialization, persisted enums, and manifest components (`versionCode = 4`).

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

[0.3.6-beta]: https://github.com/obhirup/AttendEase/compare/v0.3.5-beta...v0.3.6-beta
[0.3.5-beta]: https://github.com/obhirup/AttendEase/compare/v0.3.0-beta...v0.3.5-beta
[0.3.0-beta]: https://github.com/obhirup/AttendEase/compare/v0.2.0-beta...v0.3.0-beta
[0.2.0-beta]: https://github.com/obhirup/AttendEase/releases/tag/v0.2.0-beta
