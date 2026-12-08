# ==============================================================================
# AttendEase Release R8 / ProGuard Rules (AGP 9.x R8 Full Mode)
# ==============================================================================

# Preserve annotations, generic signatures, and nested class metadata required
# by Compose runtime and Kotlinx Serialization.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault, Signature, InnerClasses, EnclosingMethod

# ------------------------------------------------------------------------------
# Manifest, Adaptive Icons & Android Entry Points
# ------------------------------------------------------------------------------
-keep class com.obhirup.attendease.AttendEaseApp
-keep class com.obhirup.attendease.MainActivity
-keep class com.obhirup.attendease.MainActivityIris
-keep class com.obhirup.attendease.MainActivityBlue
-keep class com.obhirup.attendease.MainActivityRed
-keep class com.obhirup.attendease.MainActivityPink
-keep class com.obhirup.attendease.MainActivityEmerald
-keep class com.obhirup.attendease.MainActivityAmber
-keep class com.obhirup.attendease.notifications.ReminderAlarmReceiver
-keep class com.obhirup.attendease.notifications.BootRescheduleReceiver
-keep class com.obhirup.attendease.widget.TodayScheduleWidgetProvider
-keep class com.obhirup.attendease.widget.TodayScheduleWidgetService
-keep class com.obhirup.attendease.widget.AttendanceOverviewWidgetProvider
-keep class com.obhirup.attendease.widget.ActivityHeatmapWidgetProvider
-keep class com.obhirup.attendease.widget.WidgetConfigActivity

# Keep all 6 adaptive icon & monochrome icon drawable resources when switching launcher aliases dynamically.
-keepclassmembers class com.obhirup.attendease.R$mipmap { *; }
-keepclassmembers class com.obhirup.attendease.R$drawable {
    public static int ic_launcher_*;
}

# ------------------------------------------------------------------------------
# Jetpack DataStore & Haze Glass Blur (allow shrinking unused library internals)
# ------------------------------------------------------------------------------
-keep,allowshrinking class androidx.datastore.preferences.** { *; }
-keep,allowshrinking class dev.chrisbanes.haze.** { *; }

# ------------------------------------------------------------------------------
# Kotlinx Serialization, Backup Models & WidgetConfig
# ------------------------------------------------------------------------------
# Keep backup/data models, widget config, and their generated serializers intact across R8 full mode
# while allowing unused GitHub updater DTOs to be stripped from the foss flavor.
-keep,includedescriptorclasses class com.obhirup.attendease.data.** { *; }
-keep class com.obhirup.attendease.data.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.obhirup.attendease.data.**$$serializer { *; }

-keep,includedescriptorclasses class com.obhirup.attendease.widget.WidgetConfig { *; }
-keep class com.obhirup.attendease.widget.WidgetConfig$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.obhirup.attendease.widget.WidgetConfig$$serializer { *; }

# Keep GitHub Releases DTOs & update models only when GithubAppUpdater is present (github flavor).
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep,includedescriptorclasses class com.obhirup.attendease.update.GitHubReleaseDto { *; }
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.GitHubReleaseDto$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.GitHubReleaseDto$$serializer { *; }
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep,includedescriptorclasses class com.obhirup.attendease.update.GitHubAssetDto { *; }
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.GitHubAssetDto$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.GitHubAssetDto$$serializer { *; }
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep,includedescriptorclasses class com.obhirup.attendease.update.UpdateReleaseInfo { *; }
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.UpdateReleaseInfo$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if class com.obhirup.attendease.update.GithubAppUpdater
-keep class com.obhirup.attendease.update.UpdateReleaseInfo$$serializer { *; }

# Keep persisted enum classes and constant names intact (DataStore .name lookup,
# JSON backup @SerialName mapping, widget config, and AlarmManager reminder wire names).
-keepclassmembers enum com.obhirup.attendease.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.obhirup.attendease.data.model.ThemeOption { *; }
-keep enum com.obhirup.attendease.data.model.AccentColor { *; }
-keep enum com.obhirup.attendease.data.model.AttendanceStatus { *; }
-keep enum com.obhirup.attendease.data.model.AbsenceReason { *; }
-keep enum com.obhirup.attendease.data.model.TimetableScheduleMode { *; }
-keep enum com.obhirup.attendease.widget.WidgetThemeOverride { *; }
-keep enum com.obhirup.attendease.widget.WidgetTimetableScopeMode { *; }
-keep enum com.obhirup.attendease.notifications.ReminderType { *; }
