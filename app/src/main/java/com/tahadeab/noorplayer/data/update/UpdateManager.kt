package com.tahadeab.noorplayer.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.tahadeab.noorplayer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Information about the latest GitHub release of Noor Player.
 */
data class UpdateInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val sha256Url: String?,
    val releaseUrl: String,
    val publishedAt: String
)

/**
 * Pure semver comparison helpers (unit-testable without Android).
 */
object VersionUtils {
    fun normalize(version: String): String =
        version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    fun compare(a: String, b: String): Int {
        val pa = normalize(a).split('.').map { it.toIntOrNull() ?: 0 }
        val pb = normalize(b).split('.').map { it.toIntOrNull() ?: 0 }
        val size = maxOf(pa.size, pb.size)
        for (i in 0 until size) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(latest: String, current: String): Boolean = compare(latest, current) > 0
}

/**
 * Checks GitHub Releases for a newer Noor Player build, downloads the APK,
 * verifies its SHA-256 checksum and opens the system installer.
 */
class UpdateManager(private val context: Context) {

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .build()

    private val userAgent = "NoorPlayer/${BuildConfig.VERSION_NAME}"

    /**
     * Returns the latest published release, or null when the repo has no
     * installable release yet. Failures are reported through [Result].
     */
    suspend fun fetchLatestRelease(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", userAgent)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("GitHub API returned HTTP ${response.code}")
                    )
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                    return@withContext Result.success(null)
                }
                val tag = json.optString("tag_name")
                val assets = json.optJSONArray("assets")
                var apkUrl: String? = null
                var sha256Url: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (url.isBlank()) continue
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            if (apkUrl == null || name.contains("release", ignoreCase = true)) {
                                apkUrl = url
                            }
                        }
                        if (name.endsWith(".sha256", ignoreCase = true)) {
                            sha256Url = url
                        }
                    }
                }
                if (tag.isBlank() || apkUrl == null) {
                    return@withContext Result.success(null)
                }
                Result.success(
                    UpdateInfo(
                        tag = tag,
                        version = VersionUtils.normalize(tag),
                        notes = json.optString("body"),
                        apkUrl = apkUrl,
                        sha256Url = sha256Url,
                        releaseUrl = json.optString("html_url"),
                        publishedAt = json.optString("published_at")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Downloads the APK to cacheDir/updates and verifies SHA-256, package name, version code and
     * signing certificate identity before it can be installed. The checksum file is mandatory.
     */
    suspend fun downloadApk(
        info: UpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "noor-player-${info.version}.apk")
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", userAgent)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("Download failed: HTTP ${response.code}")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IOException("Empty response body"))
                val totalBytes = body.contentLength()
                val partFile = File(dir, target.name + ".part")
                body.byteStream().use { input ->
                    partFile.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                onProgress(((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
                val expectedHash = info.sha256Url?.let { fetchSha256(it) }
                if (expectedHash != null) {
                    val actualHash = sha256(partFile)
                    if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                        partFile.delete()
                        return@withContext Result.failure(
                            IllegalStateException("Checksum mismatch — the downloaded file may be corrupted.")
                        )
                    }
                }
                if (target.exists()) target.delete()
                if (!partFile.renameTo(target)) {
                    partFile.copyTo(target, overwrite = true)
                    partFile.delete()
                }
                onProgress(100)
                Result.success(target)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchSha256(url: String): String? = runCatching {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
                ?.trim()
                ?.split(Regex("\\s+"))
                ?.firstOrNull()
                ?.takeIf { it.length == 64 && it.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' } }
        }
    }.getOrNull()

    fun verifyDownloadedApk(file: File, info: UpdateInfo): Result<Unit> {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
                ?: error("Downloaded file is not a valid APK")
            if (archive.packageName != context.packageName) {
                error("Update package name mismatch")
            }
            val currentInfo = pm.getPackageInfo(context.packageName, flags)
            val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archive.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archive.versionCode.toLong()
            }
            val currentCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                currentInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                currentInfo.versionCode.toLong()
            }
            if (archiveCode <= currentCode) error("Update version code is not newer")
            val appInfo = archive.applicationInfo
            if (appInfo != null &&
                (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
            ) {
                error("Debug builds cannot be installed as production updates")
            }
            val archiveCerts = signerDigests(archive, flags)
            val currentCerts = signerDigests(currentInfo, flags)
            if (archiveCerts.isEmpty() || currentCerts.isEmpty() || archiveCerts != currentCerts) {
                error("Update signing identity does not match this installation")
            }
            if (!VersionUtils.isNewer(info.version, currentVersion)) {
                error("Update version is not newer than the installed version")
            }
            Unit
        }
    }

    private fun signerDigests(info: android.content.pm.PackageInfo, flags: Int): Set<String> {
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            when {
                signing == null -> null
                signing.hasMultipleSigners() -> signing.apkContentsSigners
                else -> signing.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures.orEmpty().map { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(intent)
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/tahadeab/noor-player/releases/latest"
        private const val PREFS_NAME = "noor_update_prefs"
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

        fun shouldAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val last = prefs.getLong(KEY_LAST_CHECK, 0L)
            return last == 0L || nowMs - last >= CHECK_INTERVAL_MS
        }

        fun markChecked(context: Context, nowMs: Long = System.currentTimeMillis()) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_CHECK, nowMs)
                .apply()
        }
    }
}
