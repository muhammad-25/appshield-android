package com.appblocker.shield.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

class AppUpdateManager(
    context: Context,
    private val latestReleaseApiUrl: String = DEFAULT_LATEST_RELEASE_URL
) {
    private val appContext = context.applicationContext

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(latestReleaseApiUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", USER_AGENT)
                }

                val code = connection.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckResult.Error(
                        "Belum ada rilis di GitHub Releases."
                    )
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error(
                        "Gagal memeriksa pembaruan (HTTP $code)."
                    )
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseReleaseJson(body, currentVersion)
            } catch (e: Exception) {
                UpdateCheckResult.Error(
                    "Tidak dapat terhubung ke GitHub. Periksa koneksi internet Anda."
                )
            } finally {
                connection?.disconnect()
            }
        }

    internal fun parseReleaseJson(jsonText: String, currentVersion: String): UpdateCheckResult {
        return Companion.parseReleaseJson(jsonText, currentVersion)
    }

    suspend fun downloadApk(
        url: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(appContext.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        val targetFile = File(updatesDir, UPDATE_APK_NAME)
        val tempFile = File(updatesDir, "$UPDATE_APK_NAME.part")

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(url)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Gagal mengunduh APK (HTTP $code).")
                )
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            var lastReported = -1

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReported) {
                                lastReported = percent
                                withContext(Dispatchers.Main) {
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            withContext(Dispatchers.Main) { onProgress(100) }
            Result.success(targetFile)
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = conn.responseCode
            if (code in 301..308 && code != 304) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect tanpa lokasi tujuan.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak redirect saat mengunduh APK.")
    }

    fun canInstallPackages(): Boolean {
        return appContext.packageManager.canRequestPackageInstalls()
    }

    fun buildInstallPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        )
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        const val DEFAULT_LATEST_RELEASE_URL =
            "https://api.github.com/repos/muhammad-25/appshield-android/releases/latest"

        private const val USER_AGENT = "AppShield-Android"
        private const val TIMEOUT_MS = 10_000
        private const val DOWNLOAD_TIMEOUT_MS = 60_000
        private const val MAX_REDIRECTS = 5
        private const val UPDATES_DIR_NAME = "updates"
        private const val UPDATE_APK_NAME = "appshield-update.apk"

        internal fun parseReleaseJson(jsonText: String, currentVersion: String): UpdateCheckResult {
            return try {
                val root = GitHubReleaseParser.parse(jsonText)
                val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
                if (tagName.isEmpty()) {
                    return UpdateCheckResult.Error("Informasi versi rilis tidak valid.")
                }

                val normalizedCandidate = tagName.removePrefix("v").removePrefix("V")
                if (!AppVersionComparator.isNewerVersion(currentVersion, normalizedCandidate)) {
                    return UpdateCheckResult.UpToDate(currentVersion)
                }

                val releaseNotes = (root["body"] as? String)?.trim().orEmpty()
                val htmlUrl = (root["html_url"] as? String)?.trim().orEmpty()

                @Suppress("UNCHECKED_CAST")
                val assets = root["assets"] as? List<Map<String, Any?>> ?: emptyList()
                val apkAsset = assets.firstOrNull { asset ->
                    val name = (asset["name"] as? String).orEmpty()
                    val url = (asset["browser_download_url"] as? String).orEmpty()
                    name.endsWith(".apk", ignoreCase = true) || url.endsWith(".apk", ignoreCase = true)
                }

                val downloadUrl = (apkAsset?.get("browser_download_url") as? String)?.trim().orEmpty()
                if (downloadUrl.isEmpty()) {
                    return UpdateCheckResult.Error(
                        "Versi v$normalizedCandidate tersedia, tetapi file APK belum dilampirkan."
                    )
                }

                val sizeBytes = (apkAsset?.get("size") as? Number)?.toLong() ?: 0L
                UpdateCheckResult.UpdateAvailable(
                    UpdateInfo(
                        versionName = normalizedCandidate,
                        releaseNotes = releaseNotes,
                        apkDownloadUrl = downloadUrl,
                        apkSizeBytes = sizeBytes,
                        htmlUrl = htmlUrl
                    )
                )
            } catch (e: Exception) {
                UpdateCheckResult.Error("Gagal membaca data pembaruan dari server.")
            }
        }
    }
}
