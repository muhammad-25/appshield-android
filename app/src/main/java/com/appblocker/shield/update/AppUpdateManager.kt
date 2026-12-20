package com.appblocker.shield.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/**
 * Bank-Friendly update checker: checks GitHub Releases and opens the APK link
 * in the user's browser so the app does NOT declare REQUEST_INSTALL_PACKAGES.
 */
class AppUpdateManager(
    @Suppress("unused") context: Context,
    private val latestReleaseApiUrl: String = DEFAULT_LATEST_RELEASE_URL
) {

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

    fun buildOpenReleaseIntent(info: UpdateInfo): Intent {
        val targetUrl = info.apkDownloadUrl.ifBlank { info.htmlUrl }
        return Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        const val DEFAULT_LATEST_RELEASE_URL =
            "https://api.github.com/repos/muhammad-25/appshield-android/releases/latest"

        private const val USER_AGENT = "AppShield-Android"
        private const val TIMEOUT_MS = 10_000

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
