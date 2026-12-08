package com.obhirup.attendease.update

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type")
    val contentType: String = "",
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at")
    val publishedAt: String = "",
    @SerialName("html_url")
    val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Immutable
@Serializable
data class UpdateReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val assetSizeBytes: Long,
    val htmlUrl: String,
    val publishedAt: String,
    val isPrerelease: Boolean,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: UpdateReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Unsupported : UpdateCheckResult
    data object NoInternet : UpdateCheckResult
    data object GithubUnreachable : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val bytesRead: Long,
        val totalBytes: Long,
        val progress: Float?,
    ) : UpdateDownloadState
    data class Downloaded(val file: File) : UpdateDownloadState
    data class Failed(val message: String) : UpdateDownloadState
}
