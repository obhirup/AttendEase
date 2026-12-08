package com.obhirup.attendease

import com.obhirup.attendease.update.GitHubAssetDto
import com.obhirup.attendease.update.GitHubReleaseDto
import com.obhirup.attendease.update.SemanticVersion
import com.obhirup.attendease.update.UpdatePolicy
import com.obhirup.attendease.update.UpdateReleaseInfo
import com.obhirup.attendease.update.UpdateReleaseSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicAndPolicyTest {

    @Test
    fun `semantic version parses with or without leading v and orders beta vs stable numerically`() {
        val v040Beta = SemanticVersion.parseOrNull("v0.4.0-beta")!!
        val v040Beta2 = SemanticVersion.parseOrNull("0.4.0-beta.2")!!
        val v040Beta10 = SemanticVersion.parseOrNull("v0.4.0-beta.10")!!
        val v040 = SemanticVersion.parseOrNull("0.4.0")!!
        val v041Beta = SemanticVersion.parseOrNull("v0.4.1-beta")!!

        assertTrue(v040Beta < v040Beta2)
        assertTrue(v040Beta2 < v040Beta10)
        assertTrue(v040Beta10 < v040)
        assertTrue(v040 < v041Beta)
        assertEquals(v040Beta, SemanticVersion.parseOrNull("0.4.0-beta"))
        assertNull(SemanticVersion.parseOrNull("not-a-version"))
        assertNull(SemanticVersion.parseOrNull(""))
    }

    @Test
    fun `release selector filters drafts and prereleases and picks highest version with compatible apk`() {
        val rawJson = """
            [
              {
                "tag_name": "v0.5.0",
                "name": "Draft Release",
                "draft": true,
                "prerelease": false,
                "assets": [
                  { "name": "AttendEase-github-release.apk", "browser_download_url": "https://example.com/draft.apk", "size": 100 }
                ]
              },
              {
                "tag_name": "v0.4.2-beta",
                "name": "Beta 0.4.2",
                "draft": false,
                "prerelease": true,
                "body": "Beta notes",
                "assets": [
                  { "name": "AttendEase-foss-release.apk", "browser_download_url": "https://example.com/foss.apk", "size": 100 },
                  { "name": "AttendEase-github-release.apk", "browser_download_url": "https://example.com/github.apk", "size": 2500000 }
                ]
              },
              {
                "tag_name": "v0.4.1",
                "name": "Stable 0.4.1",
                "draft": false,
                "prerelease": false,
                "body": "Stable notes",
                "assets": [
                  { "name": "AttendEase-universal.apk", "browser_download_url": "https://example.com/universal.apk", "size": 2400000 }
                ]
              },
              {
                "tag_name": "v0.4.3",
                "name": "No Compatible APK",
                "draft": false,
                "prerelease": false,
                "assets": [
                  { "name": "AttendEase-foss-release.apk", "browser_download_url": "https://example.com/foss-only.apk", "size": 2400000 }
                ]
              }
            ]
        """.trimIndent()

        val releases = UpdateReleaseSelector.parseReleases(rawJson)
        assertEquals(4, releases.size)

        // When beta updates are disabled, v0.4.2-beta is excluded and v0.4.3 has only foss APK -> picks v0.4.1
        val stablePick = UpdateReleaseSelector.selectBestUpdate(
            releases = releases,
            currentVersion = "0.4.0-beta",
            includeBetaReleases = false,
        )
        assertNotNull(stablePick)
        assertEquals("v0.4.1", stablePick!!.tagName)
        assertEquals("AttendEase-universal.apk", stablePick.assetName)

        // When beta updates are enabled, v0.4.2-beta > v0.4.1 and prefers github APK over foss APK
        val betaPick = UpdateReleaseSelector.selectBestUpdate(
            releases = releases,
            currentVersion = "0.4.0-beta",
            includeBetaReleases = true,
        )
        assertNotNull(betaPick)
        assertEquals("v0.4.2-beta", betaPick!!.tagName)
        assertEquals("AttendEase-github-release.apk", betaPick.assetName)
        assertEquals("https://example.com/github.apk", betaPick.downloadUrl)

        // When already on 0.4.2-beta with betas enabled, no newer release exists
        val upToDate = UpdateReleaseSelector.selectBestUpdate(
            releases = releases,
            currentVersion = "0.4.2-beta",
            includeBetaReleases = true,
        )
        assertNull(upToDate)
    }

    @Test
    fun `asset selector prefers github apk falls back to non-foss apk and skips foss-only`() {
        val withBoth = UpdateReleaseSelector.selectCompatibleApkAsset(
            listOf(
                GitHubAssetDto("app-foss-release.apk", "https://example.com/foss.apk"),
                GitHubAssetDto("app-release.apk", "https://example.com/generic.apk"),
                GitHubAssetDto("app-GitHub-release.apk", "https://example.com/gh.apk"),
            ),
        )
        assertEquals("app-GitHub-release.apk", withBoth?.name)

        val fallbackOnly = UpdateReleaseSelector.selectCompatibleApkAsset(
            listOf(
                GitHubAssetDto("checksums.txt", "https://example.com/sums.txt"),
                GitHubAssetDto("app-foss-release.apk", "https://example.com/foss.apk"),
                GitHubAssetDto("AttendEase-v0.4.1.apk", "https://example.com/generic.apk"),
            ),
        )
        assertEquals("AttendEase-v0.4.1.apk", fallbackOnly?.name)

        val fossOnly = UpdateReleaseSelector.selectCompatibleApkAsset(
            listOf(
                GitHubAssetDto("AttendEase-FOSS.apk", "https://example.com/foss.apk"),
            ),
        )
        assertNull(fossOnly)

        val noApk = UpdateReleaseSelector.selectCompatibleApkAsset(
            listOf(GitHubAssetDto("source.zip", "https://example.com/src.zip")),
        )
        assertNull(noApk)
    }

    @Test
    fun `update policy throttles once per day and respects skip vs session dismissal`() {
        val sampleRelease = UpdateReleaseInfo(
            tagName = "v0.4.1",
            versionName = "0.4.1",
            title = "v0.4.1",
            releaseNotes = "Fixes",
            downloadUrl = "https://example.com/app.apk",
            assetName = "app-github.apk",
            assetSizeBytes = 1024L,
            htmlUrl = "https://example.com/release",
            publishedAt = "2026-12-09T00:00:00Z",
            isPrerelease = false,
        )

        // Auto-check throttling
        assertFalse(UpdatePolicy.shouldRunAutoCheck(isSupported = false, autoCheckUpdates = true, lastUpdateCheckDate = null, todayIso = "2026-12-08"))
        assertFalse(UpdatePolicy.shouldRunAutoCheck(isSupported = true, autoCheckUpdates = false, lastUpdateCheckDate = null, todayIso = "2026-12-08"))
        assertFalse(UpdatePolicy.shouldRunAutoCheck(isSupported = true, autoCheckUpdates = true, lastUpdateCheckDate = "2026-12-08", todayIso = "2026-12-08"))
        assertTrue(UpdatePolicy.shouldRunAutoCheck(isSupported = true, autoCheckUpdates = true, lastUpdateCheckDate = "2026-12-07", todayIso = "2026-12-08"))
        assertTrue(UpdatePolicy.shouldRunAutoCheck(isSupported = true, autoCheckUpdates = true, lastUpdateCheckDate = null, todayIso = "2026-12-08"))

        // Dialog visibility: Later (dismissedThisSession) vs Skip Version (skippedUpdateTag)
        assertTrue(UpdatePolicy.shouldShowUpdateDialog(sampleRelease, skippedUpdateTag = null, dismissedThisSession = false))
        assertFalse(UpdatePolicy.shouldShowUpdateDialog(sampleRelease, skippedUpdateTag = "v0.4.1", dismissedThisSession = false))
        assertFalse(UpdatePolicy.shouldShowUpdateDialog(sampleRelease, skippedUpdateTag = null, dismissedThisSession = true))
        assertTrue(UpdatePolicy.shouldShowUpdateDialog(sampleRelease, skippedUpdateTag = "v0.4.0", dismissedThisSession = false))
        assertFalse(UpdatePolicy.shouldShowUpdateDialog(null, skippedUpdateTag = null, dismissedThisSession = false))

        // Cached release validity against currentVersion
        assertTrue(UpdatePolicy.shouldKeepCachedRelease(sampleRelease, "0.4.0-beta"))
        assertFalse(UpdatePolicy.shouldKeepCachedRelease(sampleRelease, "0.4.1"))
        assertFalse(UpdatePolicy.shouldKeepCachedRelease(sampleRelease, "0.5.0"))
    }
}
