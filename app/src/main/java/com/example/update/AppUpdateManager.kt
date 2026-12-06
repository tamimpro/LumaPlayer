package com.example.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.util.LumaCrashGuard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val releaseHtmlUrl: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data class Checking(val isManual: Boolean) : AppUpdateState
    data class UpToDate(val currentVersion: String, val isManual: Boolean) : AppUpdateState
    data class UpdateAvailable(
        val release: GitHubReleaseInfo,
        val isManual: Boolean
    ) : AppUpdateState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float,
        val speedBytesPerSec: Long
    ) : AppUpdateState
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean
    ) : AppUpdateState
    data class Error(
        val message: String,
        val isManual: Boolean,
        val retryRelease: GitHubReleaseInfo? = null,
        val fallbackReleaseUrl: String = AppUpdateManager.GITHUB_RELEASES_PAGE
    ) : AppUpdateState
}

/**
 * GitHub Releases self-updater for Luma Player (tamimpro/LumaPlayer).
 * Handles connectivity detection, semantic version comparison, smooth throttled OkHttp APK
 * streaming with atomic file writes, Unknown App Sources permission check, and FileProvider install.
 */
class AppUpdateManager(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var activeDownloadCall: Call? = null

    fun isInternetConnected(): Boolean {
        return LumaCrashGuard.safely("checkInternet", false) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@safely false
            val network = cm.activeNetwork ?: return@safely false
            val caps = cm.getNetworkCapabilities(network) ?: return@safely false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }
    }

    fun canInstallUnknownApps(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            LumaCrashGuard.safely("canRequestPackageInstalls", false) {
                context.packageManager.canRequestPackageInstalls()
            }
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun launchApkInstaller(apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return LumaCrashGuard.safely("launchApkInstaller", false) {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, false)
            }
            context.startActivity(installIntent)
            true
        }
    }

    suspend fun fetchLatestRelease(): Result<GitHubReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = mutableListOf<GitHubReleaseInfo>()

            // 1. Check GitHub's /releases/latest pointer with cache bypassed
            runCatching { fetchJsonObject(GITHUB_LATEST_RELEASE_API) }
                .getOrNull()
                ?.let { obj ->
                    if (!obj.optBoolean("draft", false)) {
                        parseReleaseJson(obj)?.let { candidates.add(it) }
                    }
                }

            // 2. Also scan recent releases so a newly published tag (e.g. v3.2.0) is found
            // immediately even if /releases/latest lags or isn't flagged latest yet.
            runCatching { fetchJsonArray(GITHUB_RELEASES_LIST_API) }
                .getOrNull()
                ?.let { listArray ->
                    for (i in 0 until listArray.length()) {
                        val obj = listArray.optJSONObject(i) ?: continue
                        if (obj.optBoolean("draft", false)) continue
                        parseReleaseJson(obj)?.let { candidates.add(it) }
                    }
                }

            // Pick the release with the highest semantic version that contains a valid APK asset
            candidates.maxWithOrNull { a, b -> compareVersions(a.versionName, b.versionName) }
        }
    }

    suspend fun downloadReleaseApk(
        release: GitHubReleaseInfo,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, progress: Float, speedBytesPerSec: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = release.apkFileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "LumaPlayer-v${release.versionName}.apk" }
        val finalApk = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        // If exact APK is already fully downloaded and verified on disk, reuse it immediately
        if (finalApk.exists() && release.apkSizeBytes > 0L && finalApk.length() == release.apkSizeBytes) {
            onProgress(release.apkSizeBytes, release.apkSizeBytes, 1f, 0L)
            return@withContext Result.success(finalApk)
        }

        // Remove stale APKs / partial files from earlier versions so cache stays clean
        updatesDir.listFiles()?.forEach { old ->
            if (old.name != partFile.name) {
                runCatching { old.delete() }
            }
        }
        runCatching { if (partFile.exists()) partFile.delete() }

        try {
            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("User-Agent", "LumaPlayer/${BuildConfig.VERSION_NAME}")
                .header("Accept", "application/octet-stream")
                .build()

            val call = client.newCall(request)
            activeDownloadCall = call

            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (HTTP ${response.code})")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty download response"))

                val contentLength = body.contentLength()
                val totalBytes = when {
                    contentLength > 0L -> contentLength
                    release.apkSizeBytes > 0L -> release.apkSizeBytes
                    else -> -1L
                }

                var downloaded = 0L
                var lastEmitTimeMs = 0L
                var lastSpeedSampleTimeMs = System.nanoTime() / 1_000_000L
                var lastSpeedSampleBytes = 0L
                var smoothedSpeed = 0L

                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val nowMs = System.nanoTime() / 1_000_000L
                            val speedElapsed = nowMs - lastSpeedSampleTimeMs
                            if (speedElapsed >= 350L) {
                                val deltaBytes = downloaded - lastSpeedSampleBytes
                                val instantSpeed = (deltaBytes * 1000L) / speedElapsed.coerceAtLeast(1L)
                                smoothedSpeed = if (smoothedSpeed == 0L) {
                                    instantSpeed
                                } else {
                                    ((smoothedSpeed * 65L) + (instantSpeed * 35L)) / 100L
                                }
                                lastSpeedSampleTimeMs = nowMs
                                lastSpeedSampleBytes = downloaded
                            }

                            if (nowMs - lastEmitTimeMs >= 60L) {
                                lastEmitTimeMs = nowMs
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.995f)
                                } else {
                                    -1f
                                }
                                onProgress(downloaded, totalBytes, progress, smoothedSpeed)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded <= 0L) {
                    runCatching { partFile.delete() }
                    return@withContext Result.failure(IllegalStateException("Downloaded APK file is empty"))
                }

                if (finalApk.exists()) {
                    runCatching { finalApk.delete() }
                }
                if (!partFile.renameTo(finalApk)) {
                    partFile.copyTo(finalApk, overwrite = true)
                    runCatching { partFile.delete() }
                }

                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded, 1f, smoothedSpeed)
                Result.success(finalApk)
            }
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            Result.failure(t)
        } finally {
            activeDownloadCall = null
        }
    }

    fun cancelDownload() {
        LumaCrashGuard.safelyRun("cancelApkDownload") {
            activeDownloadCall?.cancel()
            activeDownloadCall = null
        }
    }

    private fun fetchJsonObject(url: String): JSONObject? {
        val request = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Cache-Control", "no-cache")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LumaPlayer/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) return null
            return JSONObject(text)
        }
    }

    private fun fetchJsonArray(url: String): JSONArray? {
        val request = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Cache-Control", "no-cache")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LumaPlayer/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) return null
            return JSONArray(text)
        }
    }

    private fun parseReleaseJson(obj: JSONObject): GitHubReleaseInfo? {
        val tagName = obj.optString("tag_name").trim()
        if (tagName.isBlank()) return null
        val versionName = normalizeVersion(tagName)
        val title = obj.optString("name").trim().ifBlank { "Luma Player $tagName" }
        val body = obj.optString("body").trim()
        val htmlUrl = obj.optString("html_url").trim().ifBlank { GITHUB_RELEASES_PAGE }

        val assets = obj.optJSONArray("assets")
        var apkUrl = ""
        var apkName = ""
        var apkSize = 0L

        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim()
                val downloadUrl = asset.optString("browser_download_url").trim()
                val size = asset.optLong("size", 0L)
                if (name.lowercase().endsWith(".apk") && downloadUrl.isNotBlank()) {
                    apkName = name
                    apkUrl = downloadUrl
                    apkSize = size
                    break
                }
            }
        }

        if (apkUrl.isBlank()) return null

        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = title,
            releaseNotes = body,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize,
            releaseHtmlUrl = htmlUrl
        )
    }

    companion object {
        const val GITHUB_OWNER = "tamimpro"
        const val GITHUB_REPO = "LumaPlayer"
        const val GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val GITHUB_RELEASES_LIST_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
        const val GITHUB_RELEASES_PAGE = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

        fun normalizeVersion(raw: String): String {
            return raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
        }

        fun compareVersions(a: String, b: String): Int {
            val aParts = normalizeVersion(a)
                .split('.')
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val bParts = normalizeVersion(b)
                .split('.')
                .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }

            val maxLen = maxOf(aParts.size, bParts.size)
            for (i in 0 until maxLen) {
                val av = aParts.getOrElse(i) { 0 }
                val bv = bParts.getOrElse(i) { 0 }
                if (av != bv) return av.compareTo(bv)
            }
            return 0
        }

        fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
            return compareVersions(remoteVersion, currentVersion) > 0
        }
    }
}
