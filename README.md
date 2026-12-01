<div align="center">

# AttendEase

**Offline-first Android attendance and weekly timetable tracker built with Kotlin & Jetpack Compose.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/oreo)
[![Release](https://img.shields.io/badge/Release-v0.3.6--beta-orange)](https://github.com/obhirup/AttendEase/releases/tag/v0.3.6-beta)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

</div>

---

## Overview

AttendEase helps students track daily class attendance, manage semester timetables, monitor subject thresholds, and predict safe bunks — completely offline with zero telemetry, zero ads, and full local JSON backups.

Starting with **v0.3.0-beta**, AttendEase has been rewritten from Flutter into native **Kotlin + Jetpack Compose (Material 3)** while keeping the same Android application ID (`com.obhirup.attendease`) and **100% compatibility with `v0.2.0-beta` JSON backups** for seamless upgrades.

---

## What's New in v0.3.6-beta

- **Cancelled Classes & Days:** Mark individual classes or an entire day as **Cancelled** from Daily Attendance, Log Editor, or History, with automatic exclusion from reminders and optional global, per-day, or per-class **Grant Attendance** credit.
- **Truthful Dashboard 2x2 Grid:** View **Conducted**, **Present**, **Absent**, and **Cancelled** counters side by side while granted cancelled classes accurately update the overall progress ring, percentages, subject breakdown, and Bunk Predictor.
- **Full-Year Activity Heatmap:** Inspect attendance across `Jan 1 - Dec 31` with month headers, theme-colored holiday markers, current-week auto-scroll, and pull-past-edge year switching.
- **Streamlined Settings & Navigation:** Reorganized 5-card Settings root (**Attendance**, **Timetable**, **Personalization**, **Focus**, **Backup & Restore**), collapsible holiday records, opt-in **Auto-Hide Navigation Bar**, selective popup blur on central modals, and notification taps routing directly to the Daily Attendance tab.

---

## Core Features

### Daily Attendance & Holiday Controls
- Mark timetable sessions as **Present**, **Late**, **Absent**, or **Cancelled** (individually or as a full **Day Cancelled** action), with optional attendance granting and reminder exclusion.
- **Optional Points System:** Configure custom percentage credit for late arrivals or opt out of weighted points completely.
- **Holidays:** Configure recurring weekly holidays, date-range/custom holidays, and per-holiday attendance grant overrides.
- Edit or backfill historical logs from both the Daily view and History screens.

### Timetable Management
- **Multi-Timetable Support:** Maintain separate timetables (e.g., per semester or lab batch), switch the active timetable, and archive older timetables to keep lists tidy.
- **Day & Week Views:** Browse `Mon–Sun` tabs or inspect the full timetable in a scrollable weekly calendar grid; tap any class card for a clean read-only overview or long-press to multi-select for batch copy/delete.
- **Flexible Copy & Back-to-Back Creation:** Copy single classes, selected slots, or full days across the same day or other weekdays (**Add** or **Replace** mode), or chain sessions with **Add Next Class** and configurable default duration.
- **Subjects & Teachers Catalog:** Organise subjects and multi-subject teachers alphabetically with built-in category icons, computed initials, and optional local custom teacher photos.

### Dashboard, Analytics & History
- **Overall Progress Ring:** Instant visual summary of attendance percentage against your target threshold alongside the symmetric 2x2 status grid (`Conducted`, `Present`, `Absent`, `Cancelled`).
- **Bunk Predictor & Goal Tracker:** Calculates how many classes you can safely skip without dropping below target, or how many consecutive classes you must attend to recover.
- **Full-Year Activity Heatmap & History:** Explore attendance across `Jan 1 - Dec 31` with holiday markers and pull-past-edge year switching, or browse logs by **List**, **Heatmap**, or **Calendar** views.

### Appearance, Focus & Customization
- **4 Theme Modes:** `System`, `Light`, `Dark`, `AMOLED`.
- **6 Accent Colors & 6 Adaptive App Icons:** `Iris Pastel`, `Blue`, `Pastel Red`, `Pink`, `Emerald`, and `Amber`, including dynamic launcher icon switching and Android 13+ monochrome themed icon layers.
- **Navigation & Focus Preferences:** Hideable navigation bar labels and opt-in **Auto-Hide Navigation Bar** (default off), independent **Disable Animations**, **Disable Translucency**, and **Monochrome Mode** toggles across liquid-glass navigation bar (`GlassNavBar`), plus selective background blur on central modal dialogs.

### Offline Privacy & Local Backup
- All timetables, attendance logs, settings, and teacher photos stay strictly on-device using Jetpack DataStore and local JSON storage.
- Export and import portable JSON backups via Android's Storage Access Framework (`v0.2.0-beta`, `v0.3.0-beta`, `v0.3.5-beta`, and `v0.3.6-beta` backups supported).

---

## Tech Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | `2.4.21` |
| UI Framework | Jetpack Compose (Material 3) | Compose BOM `2026.11.01` |
| Blur & Glass Effects | Haze & Kyant Backdrop | `2.1.0` / `2.0.1` |
| Local Persistence | Jetpack DataStore (`preferences`) | `1.1.3` |
| Serialization & Async | Kotlinx Serialization JSON / Coroutines | `1.11.0` / `1.10.2` |
| Scheduling | Android `AlarmManager` (`minSdk 26`, `targetSdk 36`, `compileSdk 37`) | Native SDK |
| Build System | Gradle / Android Gradle Plugin | `9.3.1` / `9.1.1` |

---

## Building from Source

### Prerequisites
- **JDK 17**
- **Android SDK** (Platform 37 / Build-Tools compatible with AGP `9.1.1`)

### Commands

```bash
git clone https://github.com/obhirup/AttendEase.git
cd AttendEase

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build release APK (falls back to debug signing automatically if key.properties is absent)
./gradlew assembleRelease
```

---

## Acknowledgments

- **Lexend** — Designed by Bonnie Shaver-Troup, Thomas Jockin, Santiago Orozco, Héctor Gómez, and Superunion. Licensed under the SIL Open Font License, Version 1.1.
- **Figtree** — Designed by Erik D. Kennedy ([github.com/erikdkennedy/figtree](https://github.com/erikdkennedy/figtree)). Licensed under the SIL Open Font License, Version 1.1.
- **YTXTube** ([Koustubh12345/YTXTube](https://github.com/Koustubh12345/YTXTube)) — Inspiration for the liquid glass floating navigation bar mechanics.

---

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
