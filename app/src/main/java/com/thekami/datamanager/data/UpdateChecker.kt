package com.thekami.datamanager.data

import android.content.Context
import android.content.pm.PackageInfo
import android.os.Build
import com.thekami.datamanager.Links
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionName: String, val url: String, val versionCode: Long)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data object UpToDate : UpdateResult
    enum class Failed : UpdateResult { CONNECTION, RATE_LIMITED, UNAVAILABLE }
}

object UpdateChecker {
    private val releaseTag = Regex("v[0-9]+\\.[0-9]+\\.[0-9]+")

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""

    private fun currentVersionCode(context: Context): Long =
        versionCode(context.packageManager.getPackageInfo(context.packageName, 0))

    internal fun versionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    /** Blocking network call. Run it off the main thread. */
    fun checkGitHub(context: Context): UpdateResult {
        var conn: HttpURLConnection? = null
        return try {
            val latest = URL(Links.GITHUB_LATEST_RELEASE)
            conn = latest.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            // The public latest-release link redirects directly to the versioned release page.
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "TheKami-DataManager")
            when (conn.responseCode) {
                301, 302, 303, 307, 308 -> Unit
                429 -> return UpdateResult.Failed.RATE_LIMITED
                403 -> return if (conn.getHeaderField("Retry-After") != null) {
                    UpdateResult.Failed.RATE_LIMITED
                } else UpdateResult.Failed.UNAVAILABLE
                else -> return UpdateResult.Failed.UNAVAILABLE
            }

            val location = conn.getHeaderField("Location") ?: return UpdateResult.Failed.UNAVAILABLE
            val prefix = "${Links.GITHUB}/releases/tag/"
            val url = runCatching { URL(latest, location).toExternalForm() }.getOrNull()
                ?: return UpdateResult.Failed.UNAVAILABLE
            val tag = url.removePrefix(prefix)
            if (!releaseTag.matches(tag)) return UpdateResult.Failed.UNAVAILABLE
            // Tags look like v0.1.7 and the last number is the versionCode.
            val remoteCode = tag.substringAfterLast('.').toLongOrNull()
                ?: return UpdateResult.Failed.UNAVAILABLE

            if (remoteCode > currentVersionCode(context)) {
                UpdateResult.Available(UpdateInfo(tag.removePrefix("v"), url, remoteCode))
            } else {
                UpdateResult.UpToDate
            }
        } catch (_: IOException) {
            UpdateResult.Failed.CONNECTION
        } catch (_: SecurityException) {
            UpdateResult.Failed.CONNECTION
        } finally {
            conn?.disconnect()
        }
    }
}
