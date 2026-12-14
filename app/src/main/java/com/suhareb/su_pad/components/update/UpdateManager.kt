package com.suhareb.su_pad.components.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.suhareb.su_pad.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Checks GitHub Releases for a newer version of the app, downloads its APK and hands it to the system installer.
 *
 * The repository is [BuildConfig.UPDATE_REPO] ("owner/name") and must be public. The release tag is compared to
 * [BuildConfig.VERSION_NAME] (a leading "v" is ignored) and the release needs an `.apk` asset attached.
 */
class UpdateManager(private val context: Context) {

    data class UpdateInfo(
        val tag: String,
        val versionName: String,
        val notes: String,
        val apkUrl: String?,
        val apkName: String?,
        val apkSize: Long,
        val pageUrl: String,
    )

    sealed interface CheckResult {
        data object UpToDate : CheckResult
        data class Available(val info: UpdateInfo) : CheckResult
        data class Failed(val error: Throwable) : CheckResult
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    suspend fun checkForUpdate(): CheckResult = withContext(Dispatchers.IO) {
        runCatching<CheckResult> {
            val request = Request.Builder()
                .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Su-pad/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@use CheckResult.UpToDate // no published release yet
                if (!response.isSuccessful) throw IOException("GitHub responded with HTTP ${response.code}")

                val json = JSONObject(response.body.string())
                val tag = json.getString("tag_name")
                if (!isNewer(tag, BuildConfig.VERSION_NAME)) return@use CheckResult.UpToDate

                val asset = pickApkAsset(json)
                CheckResult.Available(
                    UpdateInfo(
                        tag = tag,
                        versionName = tag.removePrefix("v").removePrefix("V"),
                        notes = json.optString("body", "").trim(),
                        apkUrl = asset?.optString("browser_download_url"),
                        apkName = asset?.optString("name"),
                        apkSize = asset?.optLong("size", 0L) ?: 0L,
                        pageUrl = json.optString("html_url", "https://github.com/${BuildConfig.UPDATE_REPO}/releases"),
                    )
                )
            }
        }.getOrElse { CheckResult.Failed(it) }
    }

    /** Prefers a signed release APK; unsigned and debug builds are ignored because they cannot be installed. */
    private fun pickApkAsset(release: JSONObject): JSONObject? {
        val assets = release.optJSONArray("assets") ?: return null
        val apks = (0 until assets.length())
            .map { assets.getJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
        return apks.firstOrNull {
            val name = it.optString("name").lowercase()
            !name.contains("unsigned") && !name.contains("debug")
        }
    }

    /**
     * Downloads the APK of [info] into the app's cache. [onProgress] receives (bytesRead, totalBytes);
     * totalBytes is 0 when unknown. Cancelling the calling coroutine aborts the download.
     */
    suspend fun download(info: UpdateInfo, onProgress: (Long, Long) -> Unit): File = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: throw IOException("This release has no installable APK attached")

        val dir = File(context.cacheDir, UPDATES_DIR).also { it.mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "su-pad-${info.versionName}.apk")
        val partial = File(dir, "${target.name}.part")

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Su-pad/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download failed (HTTP ${response.code})")
                val body = response.body
                val total = body.contentLength().takeIf { it > 0 } ?: info.apkSize

                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            read += n
                            onProgress(read, total)
                        }
                    }
                }
            }

            if (!partial.renameTo(target)) throw IOException("Could not save the downloaded update")
            verifyApk(target)
            target
        } catch (t: Throwable) {
            partial.delete()
            target.delete()
            throw t
        }
    }

    /** Makes sure the downloaded file is a readable APK of this very app. */
    @Suppress("DEPRECATION")
    private fun verifyApk(file: File) {
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            ?: throw IOException("The downloaded file is not a valid APK")
        if (archive.packageName != context.packageName) {
            throw IOException("The downloaded APK belongs to a different app (${archive.packageName})")
        }
    }

    /** True when installing needs the user to first allow this app to install packages. */
    fun needsInstallPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // ---- Bookkeeping so the user is not nagged ----

    var lastCheckTime: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    var skippedVersion: String?
        get() = prefs.getString(KEY_SKIPPED, null)
        set(value) = prefs.edit().putString(KEY_SKIPPED, value).apply()

    var lastNotifiedVersion: String?
        get() = prefs.getString(KEY_NOTIFIED, null)
        set(value) = prefs.edit().putString(KEY_NOTIFIED, value).apply()

    companion object {
        private const val PREFS_NAME = "update_state"
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_SKIPPED = "skipped_version"
        private const val KEY_NOTIFIED = "notified_version"
        const val UPDATES_DIR = "updates"

        /** Compares dotted versions numerically: "1.10.0" is newer than "1.9.3"; "v" prefixes are ignored. */
        fun isNewer(remote: String, local: String): Boolean {
            fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-').substringBefore('+')
                .split('.')
                .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

            val r = parts(remote)
            val l = parts(local)
            for (i in 0 until maxOf(r.size, l.size)) {
                val a = r.getOrElse(i) { 0 }
                val b = l.getOrElse(i) { 0 }
                if (a != b) return a > b
            }
            return false
        }
    }
}
