package com.obhirup.attendease.update

/**
 * Pure policy rules governing update check throttling, update modal presentation,
 * and cached update invalidation.
 */
object UpdatePolicy {

    fun shouldRunAutoCheck(
        isSupported: Boolean,
        autoCheckUpdates: Boolean,
        lastUpdateCheckDate: String?,
        todayIso: String,
    ): Boolean = isSupported && autoCheckUpdates && lastUpdateCheckDate != todayIso

    fun shouldShowUpdateDialog(
        availableRelease: UpdateReleaseInfo?,
        skippedUpdateTag: String?,
        dismissedThisSession: Boolean,
    ): Boolean = availableRelease != null &&
        availableRelease.tagName != skippedUpdateTag &&
        !dismissedThisSession

    fun shouldKeepCachedRelease(
        cachedRelease: UpdateReleaseInfo?,
        currentVersion: String,
    ): Boolean {
        if (cachedRelease == null) return false
        val cachedSemVer = SemanticVersion.parseOrNull(cachedRelease.tagName) ?: return false
        val currentSemVer = SemanticVersion.parseOrNull(currentVersion) ?: return false
        return cachedSemVer > currentSemVer
    }
}
