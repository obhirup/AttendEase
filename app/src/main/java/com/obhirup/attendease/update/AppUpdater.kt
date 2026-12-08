package com.obhirup.attendease.update

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.io.File

interface AppUpdater {
    val isSupported: Boolean
    suspend fun checkForUpdates(includeBetaReleases: Boolean, currentVersion: String): UpdateCheckResult
    fun downloadUpdate(context: Context, release: UpdateReleaseInfo): Flow<UpdateDownloadState>
    fun canInstallPackages(context: Context): Boolean
    fun openUnknownSourcesSettings(context: Context)
    fun launchApkInstaller(context: Context, apkFile: File): Boolean
    fun cleanupStaleApks(context: Context)
}

object NoOpAppUpdater : AppUpdater {
    override val isSupported: Boolean = false

    override suspend fun checkForUpdates(
        includeBetaReleases: Boolean,
        currentVersion: String,
    ): UpdateCheckResult = UpdateCheckResult.Unsupported

    override fun downloadUpdate(
        context: Context,
        release: UpdateReleaseInfo,
    ): Flow<UpdateDownloadState> = flowOf(UpdateDownloadState.Failed("Updates are not supported in this build."))

    override fun canInstallPackages(context: Context): Boolean = false

    override fun openUnknownSourcesSettings(context: Context) = Unit

    override fun launchApkInstaller(context: Context, apkFile: File): Boolean = false

    override fun cleanupStaleApks(context: Context) = Unit
}
