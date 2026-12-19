package com.appblocker.shield

import com.appblocker.shield.update.AppUpdateManager
import com.appblocker.shield.update.AppVersionComparator
import com.appblocker.shield.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun isNewerVersion_handlesStandardAndPrefixedVersions() {
        assertTrue(AppVersionComparator.isNewerVersion("1.0.0", "1.0.1"))
        assertTrue(AppVersionComparator.isNewerVersion("1.0.0", "v1.1.0"))
        assertTrue(AppVersionComparator.isNewerVersion("1.2.0", "1.10.0"))
        assertTrue(AppVersionComparator.isNewerVersion("1.1.0", "2.0.0"))
        assertTrue(AppVersionComparator.isNewerVersion("1.1", "1.1.1"))

        assertFalse(AppVersionComparator.isNewerVersion("1.1.0", "1.1.0"))
        assertFalse(AppVersionComparator.isNewerVersion("1.1.0", "v1.1.0"))
        assertFalse(AppVersionComparator.isNewerVersion("1.2.0", "1.1.9"))
        assertFalse(AppVersionComparator.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppVersionComparator.isNewerVersion("1.1.0", "1.1.0-beta1"))
        assertFalse(AppVersionComparator.isNewerVersion("1.1.0", ""))
    }

    @Test
    fun parseReleaseJson_returnsUpdateAvailableWhenNewerApkExists() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "html_url": "https://github.com/muhammad-25/appshield-android/releases/tag/v1.2.0",
              "body": "Perbaikan bug\n- Tambah fitur auto update",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt",
                  "size": 128
                },
                {
                  "name": "AppShield-v1.2.0.apk",
                  "browser_download_url": "https://example.com/AppShield-v1.2.0.apk",
                  "size": 12345678
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateManager.parseReleaseJson(sampleJson, "1.1.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val info = (result as UpdateCheckResult.UpdateAvailable).info
        assertEquals("1.2.0", info.versionName)
        assertEquals("Perbaikan bug\n- Tambah fitur auto update", info.releaseNotes)
        assertEquals("https://example.com/AppShield-v1.2.0.apk", info.apkDownloadUrl)
        assertEquals(12345678L, info.apkSizeBytes)
    }

    @Test
    fun parseReleaseJson_returnsUpToDateWhenVersionMatches() {
        val sampleJson = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/muhammad-25/appshield-android/releases/tag/v1.1.0",
              "body": "Initial auto update",
              "assets": []
            }
        """.trimIndent()

        val result = AppUpdateManager.parseReleaseJson(sampleJson, "1.1.0")
        assertTrue(result is UpdateCheckResult.UpToDate)
    }

    @Test
    fun parseReleaseJson_returnsErrorWhenApkAssetMissing() {
        val sampleJson = """
            {
              "tag_name": "v1.3.0",
              "html_url": "https://github.com/muhammad-25/appshield-android/releases/tag/v1.3.0",
              "body": "No apk yet",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt",
                  "size": 42
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateManager.parseReleaseJson(sampleJson, "1.1.0")
        assertTrue(result is UpdateCheckResult.Error)
    }
}
