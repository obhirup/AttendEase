# ==============================================================================
# AttendEase Release R8 / ProGuard Rules (AGP 9.x R8 Full Mode)
# ==============================================================================

# Preserve annotations, generic signatures, and nested class metadata required
# by Compose runtime and Kotlinx Serialization.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault, Signature, InnerClasses, EnclosingMethod

# ------------------------------------------------------------------------------
# Manifest & Android Entry Points
# ------------------------------------------------------------------------------
-keep class com.obhirup.attendease.AttendEaseApp
-keep class com.obhirup.attendease.MainActivity
-keep class com.obhirup.attendease.notifications.ReminderAlarmReceiver
-keep class com.obhirup.attendease.notifications.BootRescheduleReceiver

# ------------------------------------------------------------------------------
# Kotlinx Serialization & DataStore Backup Models
# ------------------------------------------------------------------------------
# Keep @Serializable models, companions, custom KSerializers, and generated
# $$serializer classes intact so v0.2.0-beta / v0.3.0-beta / v0.3.5-beta
# JSON backup import/export and DataStore state survive R8 full mode.
-keep,includedescriptorclasses @kotlinx.serialization.Serializable class com.obhirup.attendease.** { *; }
-keep class com.obhirup.attendease.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.obhirup.attendease.**$$serializer { *; }
-keep class com.obhirup.attendease.** implements kotlinx.serialization.KSerializer { *; }

# Keep persisted enum classes and constant names intact (DataStore .name lookup,
# JSON backup @SerialName mapping, and AlarmManager reminder wire names).
-keepclassmembers enum com.obhirup.attendease.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.obhirup.attendease.data.model.ThemeOption { *; }
-keep enum com.obhirup.attendease.data.model.AccentColor { *; }
-keep enum com.obhirup.attendease.data.model.AttendanceStatus { *; }
-keep enum com.obhirup.attendease.data.model.AbsenceReason { *; }
-keep enum com.obhirup.attendease.data.model.TimetableScheduleMode { *; }
-keep enum com.obhirup.attendease.notifications.ReminderType { *; }
