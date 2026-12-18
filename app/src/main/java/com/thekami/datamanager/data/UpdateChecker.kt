package com.thekami.datamanager.data

import android.content.Context
import android.os.Build
import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionName: String, val url: String)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data object UpToDate : UpdateResult
    enum class Failed : UpdateResult { CONNECTION, RATE_LIMITED, UNAVAILABLE }
}

object UpdateChecker {
    private const val LATEST_URL =
        "https://api.github.com/repos/asikrshoudo/datamng/releases/latest"

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""

    private fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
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
            conn = URL(LATEST_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "TheKami-DataManager")
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                429 -> return UpdateResult.Failed.RATE_LIMITED
                403 -> return if (conn.getHeaderField("X-RateLimit-Remaining") == "0" ||
                    conn.getHeaderField("Retry-After") != null) UpdateResult.Failed.RATE_LIMITED
                    else UpdateResult.Failed.UNAVAILABLE
                else -> return UpdateResult.Failed.UNAVAILABLE
            }

            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val url = json.getString("html_url")
            // Tags look like v0.1.7 and the last number is the versionCode.
            val remoteCode = tag.substringAfterLast('.').toLongOrNull()
                ?: return UpdateResult.Failed.UNAVAILABLE

            if (remoteCode > currentVersionCode(context)) {
                UpdateResult.Available(UpdateInfo(tag.removePrefix("v"), url))
            } else {
                UpdateResult.UpToDate
            }
        } catch (_: IOException) {
            UpdateResult.Failed.CONNECTION
        } catch (_: SecurityException) {
            UpdateResult.Failed.CONNECTION
        } catch (_: JSONException) {
            UpdateResult.Failed.UNAVAILABLE
        } finally {
            conn?.disconnect()
        }
    }
}
