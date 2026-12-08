package com.obhirup.attendease.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.obhirup.attendease.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * GitHub Releases OTA updater active exclusively in the `github` distribution flavor.
 */
class GithubAppUpdater(
    context: Context,
) : AppUpdater {

    private val appContext: Context = context.applicationContext

    override val isSupported: Boolean = true

    override suspend fun checkForUpdates(
        includeBetaReleases: Boolean,
        currentVersion: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!hasInternetCapability()) {
            return@withContext UpdateCheckResult.NoInternet
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", userAgent())
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return@withContext failureOutcomeFromNetworkState()
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val releases = UpdateReleaseSelector.parseReleases(body)
            val best = UpdateReleaseSelector.selectBestUpdate(
                releases = releases,
                currentVersion = currentVersion,
                includeBetaReleases = includeBetaReleases,
            )
            if (best != null) {
                UpdateCheckResult.UpdateAvailable(best)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: Exception) {
            failureOutcomeFromNetworkState()
        } finally {
            connection?.disconnect()
        }
    }

    private fun hasInternetCapability(): Boolean =
        hasConnectivityCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

    private fun isNetworkValidated(): Boolean =
        hasConnectivityCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private fun hasConnectivityCapability(capability: Int): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(capability)
    }

    private fun failureOutcomeFromNetworkState(): UpdateCheckResult =
        if (!isNetworkValidated()) {
            UpdateCheckResult.NoInternet
        } else {
            UpdateCheckResult.GithubUnreachable
        }

    override fun downloadUpdate(
        context: Context,
        release: UpdateReleaseInfo,
    ): Flow<UpdateDownloadState> = flow {
        val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME)
        cleanupDirectory(updatesDir)
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            emit(UpdateDownloadState.Failed("Unable to prepare update cache directory."))
            return@flow
        }

        val sanitizedName = sanitizeApkFileName(release.assetName)
        val finalFile = File(updatesDir, sanitizedName)
        val tempFile = File(updatesDir, "$sanitizedName.tmp")

        var connection: HttpURLConnection? = null
        try {
            emit(UpdateDownloadState.Downloading(bytesRead = 0L, totalBytes = release.assetSizeBytes, progress = null))
            connection = openDownloadConnectionWithRedirects(release.downloadUrl)
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                emit(UpdateDownloadState.Failed("Download failed (HTTP $responseCode)."))
                return@flow
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L }
                ?: release.assetSizeBytes.takeIf { it > 0L }
                ?: -1L

            var bytesReadTotal = 0L
            var lastEmitTimeMs = 0L
            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        bytesReadTotal += read

                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitTimeMs >= PROGRESS_EMIT_INTERVAL_MS ||
                            (totalBytes > 0L && bytesReadTotal >= totalBytes)
                        ) {
                            lastEmitTimeMs = nowMs
                            val progress = if (totalBytes > 0L) {
                                (bytesReadTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                null
                            }
                            emit(
                                UpdateDownloadState.Downloading(
                                    bytesRead = bytesReadTotal,
                                    totalBytes = totalBytes,
                                    progress = progress,
                                ),
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                Files.move(tempFile.toPath(), finalFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            emit(UpdateDownloadState.Downloaded(finalFile))
        } catch (e: Exception) {
            tempFile.delete()
            emit(
                UpdateDownloadState.Failed(
                    e.message?.takeIf { it.isNotBlank() } ?: "Update download failed.",
                ),
            )
        } finally {
            connection?.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    override fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    override fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    override fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.update.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    override fun cleanupStaleApks(context: Context) {
        runCatching {
            cleanupDirectory(File(context.cacheDir, UPDATES_DIR_NAME))
        }
    }

    private fun openDownloadConnectionWithRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", userAgent())
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                conn.disconnect()
                throw e
            }
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    error("Redirect missing Location header (HTTP $code).")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading update.")
    }

    private fun cleanupDirectory(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.deleteRecursively()
            } else {
                child.delete()
            }
        }
    }

    private fun sanitizeApkFileName(rawName: String): String {
        val base = rawName.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trimStart('.')
        val nonEmpty = base.ifEmpty { "AttendEase-update.apk" }
        return if (nonEmpty.endsWith(".apk", ignoreCase = true)) {
            nonEmpty
        } else {
            "$nonEmpty.apk"
        }
    }

    private fun userAgent(): String = "AttendEase/${BuildConfig.VERSION_NAME}"

    companion object {
        private const val RELEASES_API_URL =
            "https://api.github.com/repos/obhirup/AttendEase/releases?per_page=15"
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 5
        private const val PROGRESS_EMIT_INTERVAL_MS = 60L
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
