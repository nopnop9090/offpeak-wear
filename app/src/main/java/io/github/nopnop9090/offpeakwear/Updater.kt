package io.github.nopnop9090.offpeakwear

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Latest GitHub release as advertised by the Releases API. */
data class ReleaseInfo(
    val tag: String,
    val version: String,
    val name: String,
    val apkName: String,
    val apkUrl: String,
    val size: Long,
    val htmlUrl: String
)

/** State of the manual update check / download / install flow. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val current: String, val latest: String) : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float?) : UpdateState
    data class Ready(val release: ReleaseInfo, val file: File) : UpdateState
    data class NeedsPermission(val release: ReleaseInfo, val file: File) : UpdateState
    data class Error(val kind: UpdateErrorKind, val arg: String? = null) : UpdateState
}

/** Language-independent error code; the UI renders localized text via [Strings.errorText]. */
enum class UpdateErrorKind {
    NO_RELEASE,
    RATE_LIMIT,
    HTTP_ERROR,
    UNEXPECTED_RESPONSE,
    NO_APK,
    NET_DNS,
    NET_TIMEOUT,
    NET_CONNECT,
    NET_OTHER,
    DOWNLOAD_HTTP,
    DOWNLOAD_ABORTED,
    INVALID_APK,
    FILE_MISSING,
    SETTINGS_MISSING,
    SETTINGS_FORBIDDEN,
    URI_FAILED,
    NO_INSTALLER,
    INSTALL_FORBIDDEN,
    CHECK_FAILED,
    DOWNLOAD_FAILED
}

/** "v1.2.3" -> "1.2.3" */
fun normalizeVersion(tag: String): String =
    tag.trim().removePrefix("v").removePrefix("V").ifBlank { "0.0.0" }

/**
 * Numeric components of the dotted version core; pre-release/build suffixes are ignored
 * ("v1.2.3-rc1" -> [1, 2, 3], "0.9.0-test" -> [0, 9, 0]).
 */
fun versionParts(version: String): List<Int> {
    val trimmed = version.trim().removePrefix("v").removePrefix("V")
    val firstDigit = trimmed.indexOfFirst { it.isDigit() }
    if (firstDigit < 0) return emptyList()
    val core = trimmed.substring(firstDigit)
        .substringBefore('-')
        .substringBefore('+')
        .substringBefore(' ')
    return core.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

/** True when [remote] is a strictly newer dotted version than [current]. */
fun isNewerVersion(remote: String, current: String): Boolean {
    val a = versionParts(remote)
    val b = versionParts(current)
    if (a.isEmpty()) return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

object Updater {
    class UpdateException(val kind: UpdateErrorKind, val arg: String? = null) : Exception(kind.name)

    sealed interface InstallResult {
        data object Launched : InstallResult
        data object NeedsPermission : InstallResult
        data class Failed(val kind: UpdateErrorKind, val arg: String? = null) : InstallResult
    }

    private const val USER_AGENT = "OffPeakWear-Updater"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val APK_ASSET_NAME = "offpeak-wear.apk"

    private fun openConnection(url: String, accept: String?): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", USER_AGENT)
        if (accept != null) conn.setRequestProperty("Accept", accept)
        return conn
    }

    /** Queries the latest release of [BuildConfig.UPDATE_REPO] at [BuildConfig.UPDATE_API_BASE]. */
    suspend fun fetchLatestRelease(): ReleaseInfo = withContext(Dispatchers.IO) {
        val base = BuildConfig.UPDATE_API_BASE.trimEnd('/')
        val url = "$base/repos/${BuildConfig.UPDATE_REPO}/releases/latest"
        val conn = try {
            openConnection(url, "application/vnd.github+json")
        } catch (e: IOException) {
            throw networkException(e)
        }
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        try {
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                throw networkException(e)
            }
            if (code == 404) throw UpdateException(UpdateErrorKind.NO_RELEASE)
            if (code == 403 || code == 429) throw UpdateException(UpdateErrorKind.RATE_LIMIT)
            if (code !in 200..299) throw UpdateException(UpdateErrorKind.HTTP_ERROR, code.toString())
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseRelease(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseRelease(body: String): ReleaseInfo {
        val json = try {
            JSONObject(body)
        } catch (e: Exception) {
            throw UpdateException(UpdateErrorKind.UNEXPECTED_RESPONSE)
        }
        val tag = json.optString("tag_name", "").ifBlank { json.optString("name", "") }
        val assets = json.optJSONArray("assets")
        var chosen: JSONObject? = null
        if (assets != null) {
            val list = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            chosen = list.firstOrNull { it.optString("name").equals(APK_ASSET_NAME, ignoreCase = true) }
                ?: list.firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
        }
        if (chosen == null) throw UpdateException(UpdateErrorKind.NO_APK)
        val apkUrl = chosen.optString("browser_download_url", "")
        if (apkUrl.isBlank()) throw UpdateException(UpdateErrorKind.NO_APK)
        return ReleaseInfo(
            tag = tag.ifBlank { "v?" },
            version = normalizeVersion(tag),
            name = json.optString("name", tag),
            apkName = chosen.optString("name", APK_ASSET_NAME),
            apkUrl = apkUrl,
            size = chosen.optLong("size", 0L),
            htmlUrl = json.optString("html_url", "")
        )
    }

    /** Downloads the APK of [release] into apps files dir ("update/offpeak-wear.apk"). */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "update").apply { mkdirs() }
        val dest = File(dir, "offpeak-wear.apk")
        if (dest.exists()) dest.delete()
        val conn = try {
            openConnection(release.apkUrl, "application/octet-stream")
        } catch (e: IOException) {
            throw networkException(e)
        }
        try {
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                throw networkException(e)
            }
            if (code !in 200..299) throw UpdateException(UpdateErrorKind.DOWNLOAD_HTTP, code.toString())
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.size.takeIf { it > 0 }
            var lastPercent = -101
            try {
                conn.inputStream.use { input ->
                    dest.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            val pct = if (total != null && total > 0) {
                                ((read * 100) / total).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            if (pct != lastPercent) {
                                lastPercent = pct
                                val frac = if (pct >= 0) pct / 100f else null
                                withContext(Dispatchers.Main.immediate) { onProgress(frac) }
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                dest.delete()
                throw networkException(e, UpdateErrorKind.DOWNLOAD_ABORTED)
            }
        } finally {
            conn.disconnect()
        }
        // Sanity check: a valid APK starts with the ZIP magic "PK".
        val looksLikeApk = try {
            dest.inputStream().use { val a = it.read(); val b = it.read(); a == 'P'.code && b == 'K'.code }
        } catch (e: Exception) {
            false
        }
        if (!looksLikeApk) {
            dest.delete()
            throw UpdateException(UpdateErrorKind.INVALID_APK)
        }
        withContext(Dispatchers.Main.immediate) { onProgress(1f) }
        dest
    }

    /**
     * Triggers the system package installer for the downloaded APK. If the app is not yet allowed to
     * install unknown apps, the matching settings screen is opened and NeedsPermission is returned.
     */
    fun installApk(context: Context, file: File): InstallResult {
        if (!file.exists()) return InstallResult.Failed(UpdateErrorKind.FILE_MISSING)
        if (!context.packageManager.canRequestPackageInstalls()) {
            return try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                InstallResult.NeedsPermission
            } catch (e: ActivityNotFoundException) {
                InstallResult.Failed(UpdateErrorKind.SETTINGS_MISSING)
            } catch (e: SecurityException) {
                InstallResult.Failed(UpdateErrorKind.SETTINGS_FORBIDDEN)
            }
        }
        return launchInstaller(context, file)
    }

    /** Fires ACTION_VIEW with the APK content URI, so the system installer takes over. */
    fun launchInstaller(context: Context, file: File): InstallResult {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.Launched
        } catch (e: IllegalArgumentException) {
            InstallResult.Failed(UpdateErrorKind.URI_FAILED)
        } catch (e: ActivityNotFoundException) {
            InstallResult.Failed(UpdateErrorKind.NO_INSTALLER)
        } catch (e: SecurityException) {
            InstallResult.Failed(UpdateErrorKind.INSTALL_FORBIDDEN)
        }
    }

    /**
     * Maps a network exception to a localized-on-display error. [fallback] is used for I/O failures
     * where a plain "aborted" code says more than the exception class.
     */
    private fun networkException(e: Exception, fallback: UpdateErrorKind? = null): UpdateException = when (e) {
        is UnknownHostException -> UpdateException(UpdateErrorKind.NET_DNS)
        is SocketTimeoutException -> UpdateException(UpdateErrorKind.NET_TIMEOUT)
        is ConnectException -> UpdateException(UpdateErrorKind.NET_CONNECT)
        else -> if (fallback != null) UpdateException(fallback, e.javaClass.simpleName)
        else UpdateException(UpdateErrorKind.NET_OTHER, e.javaClass.simpleName)
    }
}
