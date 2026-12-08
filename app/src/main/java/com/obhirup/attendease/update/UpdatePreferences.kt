package com.obhirup.attendease.update

import androidx.compose.runtime.Immutable
import com.obhirup.attendease.BuildConfig

/**
 * Device-local update preferences persisted outside [com.obhirup.attendease.data.model.AppSettings]
 * so attendance JSON backups remain 100% compatible across versions and devices.
 */
@Immutable
data class UpdatePreferences(
    val autoCheckUpdates: Boolean = true,
    val includeBetaUpdates: Boolean = BuildConfig.VERSION_NAME.contains("-"),
    val lastUpdateCheckDate: String? = null,
    val skippedUpdateTag: String? = null,
    val cachedRelease: UpdateReleaseInfo? = null,
)
