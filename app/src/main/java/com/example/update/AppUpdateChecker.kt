package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@IgnoreExtraProperties
data class AppReleaseConfig(
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val downloadUrl: String = "",
    val githubRepo: String = "",
    val releaseNotes: String = ""
)

data class AvailableUpdate(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val source: String
)

object AppUpdateChecker {
    private const val TAG = "AppUpdateChecker"
    private val REPO_PATTERN = Regex("^[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+$")

    /**
     * Checks GitHub Releases API for the latest APK release.
     * Supports tag formats like "v1.1", "v1.1.0", "1.2", or "v1.2+build5".
     */
    suspend fun checkGitHubRelease(
        repo: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        val cleanRepo = repo.trim().removePrefix("https://github.com/").trim('/')
        if (!REPO_PATTERN.matches(cleanRepo)) {
            return@withContext Result.failure(IllegalArgumentException("Enter repo as owner/repo (e.g. username/bill-softwere)"))
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$cleanRepo/releases/latest")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SmartShopPOS-Android")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext Result.success(null)
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("GitHub API returned HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val htmlUrl = json.optString("html_url", "").trim()
            val notes = json.optString("body", "").trim()

            // Prefer the first .apk asset attached to the release
            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && dl.startsWith("https://")) {
                        apkUrl = dl
                        break
                    }
                }
            }
            val finalUrl = apkUrl.ifBlank { htmlUrl }.takeIf { it.startsWith("https://") } ?: ""
            if (finalUrl.isBlank() || tagName.isBlank()) {
                return@withContext Result.success(null)
            }

            val remoteClean = tagName.removePrefix("v").removePrefix("V")
            val isNewer = isRemoteVersionNewer(remoteClean, currentVersionName)
            if (isNewer) {
                Result.success(
                    AvailableUpdate(
                        latestVersionCode = (currentVersionCode + 1).toLong(),
                        latestVersionName = remoteClean,
                        downloadUrl = finalUrl,
                        releaseNotes = notes.ifBlank { "New SmartShop POS update is ready on GitHub." },
                        source = "GitHub Releases"
                    )
                )
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "GitHub update check failed: ${e.message}")
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Checks Firestore-broadcast release config published by Super Admin.
     */
    fun evaluateCloudConfig(
        config: AppReleaseConfig,
        currentVersionCode: Int
    ): AvailableUpdate? {
        if (config.latestVersionCode <= currentVersionCode) return null
        val safeUrl = config.downloadUrl.trim()
        if (!safeUrl.startsWith("https://")) return null
        return AvailableUpdate(
            latestVersionCode = config.latestVersionCode,
            latestVersionName = config.latestVersionName.ifBlank { "v${config.latestVersionCode}" },
            downloadUrl = safeUrl,
            releaseNotes = config.releaseNotes.ifBlank { "A newer version of SmartShop POS is available." },
            source = "SmartShop Update"
        )
    }

    fun isRemoteVersionNewer(remote: String, current: String): Boolean {
        val rParts = remote.substringBefore('+').substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val cParts = current.substringBefore('+').substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun openDownloadUrl(context: Context, url: String): Result<Unit> {
        val clean = url.trim()
        if (!clean.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Only secure https:// download links are allowed."))
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
