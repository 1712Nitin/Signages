package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val body: String,
    val publishedAt: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
    val sha256AssetUrl: String? = null,
    val htmlUrl: String = "",
)

data class UpdateSettings(
    val useCustomRepo: Boolean = false,
    val customRepoSlug: String = "",
    val autoCheckUpdates: Boolean = true,
    val lastCheckedAtMs: Long = 0L,
    val latestKnownTag: String? = null,
) {
    val activeRepoSlug: String
        get() = if (useCustomRepo && customRepoSlug.isNotBlank()) {
            normalizeRepoSlug(customRepoSlug)
        } else {
            BuildConfig.UPDATE_GITHUB_REPO
        }

    val isUsingFactory: Boolean
        get() = !useCustomRepo || customRepoSlug.isBlank()

    companion object {
        fun normalizeRepoSlug(raw: String): String {
            val cleaned = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .trimEnd('/')
                .removeSuffix(".git")
            return cleaned
        }

        fun isValidRepoSlug(raw: String): Boolean {
            val normalized = normalizeRepoSlug(raw)
            return Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$").matches(normalized)
        }
    }
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val checkedTag: String?, val repoSlug: String) : AppUpdateState
    data class UpdateAvailable(val release: ReleaseInfo, val repoSlug: String) : AppUpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val statusLabel: String = "Downloading update…",
    ) : AppUpdateState {
        val progress: Float?
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else null
    }
    data class PermissionRequired(val release: ReleaseInfo, val apkFile: File) : AppUpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String, val retryable: Boolean = true) : AppUpdateState
}

/**
 * Real GitHub Releases self-updater for sideloaded family APKs.
 * Streams APK directly over HTTPS into cacheDir/updates/, verifies SHA-256 when provided,
 * and hands off to the official Android system Package Installer via FileProvider (no DCL).
 */
class AppUpdateManager(
    private val context: Context,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    @Volatile
    private var activeCall: Call? = null
    private var activeJob: Job? = null

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    val factoryRepoSlug: String
        get() = BuildConfig.UPDATE_GITHUB_REPO

    suspend fun checkForUpdates(repoSlug: String, quiet: Boolean = false): ReleaseInfo? {
        val slug = UpdateSettings.normalizeRepoSlug(repoSlug)
        if (!UpdateSettings.isValidRepoSlug(slug)) {
            if (!quiet) {
                _state.value = AppUpdateState.Error("Enter a valid GitHub repository (owner/repo).")
            }
            return null
        }

        if (!quiet) _state.value = AppUpdateState.Checking
        return withContext(Dispatchers.IO) {
            try {
                val url = "https://api.github.com/repos/$slug/releases/latest"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Kinsfolk-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.code == 404) {
                        if (!quiet) {
                            _state.value = AppUpdateState.UpToDate(
                                checkedTag = null,
                                repoSlug = slug,
                            )
                        }
                        return@withContext null
                    }
                    if (!resp.isSuccessful) {
                        if (!quiet) {
                            val msg = when (resp.code) {
                                403 -> "GitHub rate limit reached. Try again in a minute."
                                else -> "Update check failed (HTTP ${resp.code})."
                            }
                            _state.value = AppUpdateState.Error(msg)
                        }
                        return@withContext null
                    }
                    val bodyStr = resp.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    val release = parseRelease(json)
                    if (release == null) {
                        if (!quiet) {
                            _state.value = AppUpdateState.Error("Latest release has no installable .apk asset yet.")
                        }
                        return@withContext null
                    }
                    val isNewer = compareVersions(release.versionName, BuildConfig.VERSION_NAME) > 0
                    if (isNewer) {
                        _state.value = AppUpdateState.UpdateAvailable(release, slug)
                        release
                    } else {
                        if (!quiet) {
                            _state.value = AppUpdateState.UpToDate(release.tagName, slug)
                        }
                        null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!quiet) {
                    _state.value = AppUpdateState.Error(
                        e.localizedMessage ?: "Could not reach GitHub Releases."
                    )
                }
                null
            }
        }
    }

    suspend fun downloadAndPrepareInstall(release: ReleaseInfo) {
        activeCall?.cancel()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale APKs before downloading
        updatesDir.listFiles()?.forEach { file ->
            if (file.extension.equals("apk", ignoreCase = true) || file.extension == "part") {
                file.delete()
            }
        }

        val partFile = File(updatesDir, "${release.apkName}.part")
        val finalFile = File(updatesDir, sanitizeFileName(release.apkName))

        _state.value = AppUpdateState.Downloading(release, 0L, release.apkSizeBytes)

        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url(release.apkDownloadUrl)
                    .header("User-Agent", "Kinsfolk-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                val call = client.newCall(req)
                activeCall = call

                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        _state.value = AppUpdateState.Error("Download failed (HTTP ${resp.code}).")
                        return@withContext
                    }
                    val body = resp.body ?: run {
                        _state.value = AppUpdateState.Error("Empty download response.")
                        return@withContext
                    }
                    val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastReportMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                digest.update(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 100L || downloaded == total) {
                                    lastReportMs = now
                                    _state.value = AppUpdateState.Downloading(release, downloaded, total)
                                }
                            }
                            output.flush()
                        }
                    }

                    // Verify SHA-256 if available from GitHub asset digest or .sha256 companion file
                    val expectedHash = release.expectedSha256?.takeIf { it.isNotBlank() }
                        ?: release.sha256AssetUrl?.let { fetchSha256Asset(it) }
                    if (!expectedHash.isNullOrBlank()) {
                        _state.value = AppUpdateState.Downloading(
                            release,
                            downloaded,
                            total,
                            statusLabel = "Verifying SHA-256 checksum…",
                        )
                        val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!actualHash.equals(expectedHash.trim(), ignoreCase = true)) {
                            partFile.delete()
                            _state.value = AppUpdateState.Error("Downloaded APK failed SHA-256 integrity check.")
                            return@withContext
                        }
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    if (canInstallPackages()) {
                        _state.value = AppUpdateState.ReadyToInstall(release, finalFile)
                        withContext(Dispatchers.Main) {
                            launchPackageInstaller(finalFile)
                        }
                    } else {
                        _state.value = AppUpdateState.PermissionRequired(release, finalFile)
                    }
                }
            } catch (e: CancellationException) {
                partFile.delete()
                _state.value = AppUpdateState.UpdateAvailable(release, BuildConfig.UPDATE_GITHUB_REPO)
                throw e
            } catch (e: Exception) {
                partFile.delete()
                if (activeCall?.isCanceled() == true) {
                    _state.value = AppUpdateState.UpdateAvailable(release, BuildConfig.UPDATE_GITHUB_REPO)
                } else {
                    _state.value = AppUpdateState.Error(e.localizedMessage ?: "Download interrupted.")
                }
            } finally {
                activeCall = null
            }
        }
    }

    fun cancelDownload(release: ReleaseInfo?, repoSlug: String) {
        activeCall?.cancel()
        activeJob?.cancel()
        _state.value = if (release != null) {
            AppUpdateState.UpdateAvailable(release, repoSlug)
        } else {
            AppUpdateState.Idle
        }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun recheckInstallPermissionAndInstall() {
        val current = _state.value
        val file = when (current) {
            is AppUpdateState.PermissionRequired -> current.apkFile
            is AppUpdateState.ReadyToInstall -> current.apkFile
            else -> return
        }
        val release = when (current) {
            is AppUpdateState.PermissionRequired -> current.release
            is AppUpdateState.ReadyToInstall -> current.release
            else -> return
        }
        if (canInstallPackages()) {
            _state.value = AppUpdateState.ReadyToInstall(release, file)
            launchPackageInstaller(file)
        }
    }

    fun launchPackageInstaller(apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            _state.value = AppUpdateState.Error(e.localizedMessage ?: "Could not open Android package installer.")
            false
        }
    }

    fun resetState() {
        _state.value = AppUpdateState.Idle
    }

    private fun fetchSha256Asset(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Kinsfolk-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty().trim()
                Regex("\\b([A-Fa-f0-9]{64})\\b").find(raw)?.groupValues?.get(1)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRelease(json: JSONObject): ReleaseInfo? {
        val tag = json.optString("tag_name").trim()
        if (tag.isEmpty()) return null
        val versionName = tag.removePrefix("v").removePrefix("V").trim()
        val assets = json.optJSONArray("assets") ?: return null

        var bestApk: JSONObject? = null
        var shaAssetUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val dlUrl = asset.optString("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("https://")) {
                if (name.contains("universal", ignoreCase = true) || bestApk == null) {
                    bestApk = asset
                }
            } else if (name.endsWith(".sha256", ignoreCase = true) && dlUrl.startsWith("https://")) {
                shaAssetUrl = dlUrl
            }
        }

        val apk = bestApk ?: return null
        val rawDigest = apk.optString("digest").takeIf { it.startsWith("sha256:", ignoreCase = true) }
        val expectedSha = rawDigest?.substringAfter(':')?.takeIf { it.length == 64 }

        return ReleaseInfo(
            tagName = tag,
            versionName = versionName,
            title = json.optString("name").ifBlank { tag },
            body = json.optString("body").ifBlank { "Bug fixes and improvements." },
            publishedAt = json.optString("published_at").take(10),
            apkName = apk.optString("name").ifBlank { "kinsfolk-universal.apk" },
            apkDownloadUrl = apk.optString("browser_download_url"),
            apkSizeBytes = apk.optLong("size", 0L),
            expectedSha256 = expectedSha,
            sha256AssetUrl = shaAssetUrl,
            htmlUrl = json.optString("html_url"),
        )
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "kinsfolk-update.apk" }

    companion object {
        fun compareVersions(remote: String, local: String): Int {
            val rParts = remote.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val lParts = local.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, lParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val l = lParts.getOrElse(i) { 0 }
                if (r != l) return r.compareTo(l)
            }
            return 0
        }
    }
}
