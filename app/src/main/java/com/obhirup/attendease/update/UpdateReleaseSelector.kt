package com.obhirup.attendease.update

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Pure release filtering and APK asset selection over GitHub Releases API payloads.
 */
object UpdateReleaseSelector {

    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun parseReleases(rawJson: String): List<GitHubReleaseDto> =
        json.decodeFromString(ListSerializer(GitHubReleaseDto.serializer()), rawJson)

    fun selectBestUpdate(
        releases: List<GitHubReleaseDto>,
        currentVersion: String,
        includeBetaReleases: Boolean,
    ): UpdateReleaseInfo? {
        val currentSemVer = SemanticVersion.parseOrNull(currentVersion) ?: return null

        var bestVersion: SemanticVersion? = null
        var bestInfo: UpdateReleaseInfo? = null

        for (release in releases) {
            if (release.draft) continue
            if (release.prerelease && !includeBetaReleases) continue

            val candidateVersion = SemanticVersion.parseOrNull(release.tagName) ?: continue
            if (candidateVersion <= currentSemVer) continue

            val compatibleAsset = selectCompatibleApkAsset(release.assets) ?: continue

            if (bestVersion == null || candidateVersion > bestVersion) {
                bestVersion = candidateVersion
                val cleanedTag = release.tagName.trim()
                val versionName = cleanedTag.removePrefix("v").removePrefix("V")
                bestInfo = UpdateReleaseInfo(
                    tagName = cleanedTag,
                    versionName = versionName,
                    title = release.name.trim().ifEmpty { cleanedTag },
                    releaseNotes = release.body.trim(),
                    downloadUrl = compatibleAsset.browserDownloadUrl.trim(),
                    assetName = compatibleAsset.name.trim(),
                    assetSizeBytes = compatibleAsset.size,
                    htmlUrl = release.htmlUrl.trim(),
                    publishedAt = release.publishedAt.trim(),
                    isPrerelease = release.prerelease,
                )
            }
        }

        return bestInfo
    }

    fun selectCompatibleApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
        val apkAssets = assets.filter { asset ->
            val name = asset.name.trim()
            name.endsWith(".apk", ignoreCase = true) && asset.browserDownloadUrl.isNotBlank()
        }
        if (apkAssets.isEmpty()) return null

        return apkAssets.firstOrNull { it.name.contains("github", ignoreCase = true) }
            ?: apkAssets.firstOrNull { !it.name.contains("foss", ignoreCase = true) }
    }
}
