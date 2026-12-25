package com.thekami.datamanager.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import androidx.annotation.RequiresApi
import java.io.File
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal data class VolumeSpace(val name: String?, val total: Long, val available: Long, val id: String = "internal") {
    val used: Long get() = total - available
}

internal data class SharedMedia(val images: Long, val videos: Long, val audio: Long)

internal data class AppSpace(
    val key: String, val apps: List<InstalledApp>, val code: Long?, val data: Long?, val cache: Long?
) {
    val total: Long? get() = if (code != null && data != null) code + data else null
    val label: String get() = apps.joinToString(" / ") { it.label }
}

internal class StorageRepository(private val context: Context) {
    fun internalSpace(): VolumeSpace? = measure(context.filesDir, null)

    fun removableSpace(): List<VolumeSpace> {
        val manager = context.getSystemService(StorageManager::class.java) ?: return emptyList()
        return context.getExternalFilesDirs(null).filterNotNull().mapNotNull { directory ->
            val volume = manager.getStorageVolume(directory) ?: return@mapNotNull null
            if (!volume.isRemovable) return@mapNotNull null
            val state = Environment.getExternalStorageState(directory)
            if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) return@mapNotNull null
            val id = "sd:${volume.uuid ?: directory.path}"
            measure(directory, volume.getDescription(context))?.let { id to it.copy(id = id) }
        }.distinctBy { it.first }.map { it.second }
    }

    private fun measure(directory: File, label: String?): VolumeSpace? = runCatching {
        val fs = StatFs(directory.path)
        val total = fs.totalBytes
        val available = fs.availableBytes
        if (total > 0L && available in 0..total) VolumeSpace(label, total, available) else null
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.O)
    fun sharedMedia(): SharedMedia? = runCatching {
        val manager = context.getSystemService(StorageManager::class.java) ?: return null
        val stats = context.getSystemService(StorageStatsManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        val path = Environment.getExternalStorageDirectory()
        val result = stats.queryExternalStatsForUser(manager.getUuidForPath(path), Process.myUserHandle())
        SharedMedia(result.imageBytes, result.videoBytes, result.audioBytes).takeIf {
            it.images >= 0 && it.videos >= 0 && it.audio >= 0
        }
    }.getOrNull()

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun appSpace(): List<AppSpace> {
        val stats = context.getSystemService(StorageStatsManager::class.java)
        return installedLauncherApps(context).groupBy { it.info.storageUuid to it.info.uid }
            .map { (identity, apps) ->
                coroutineContext.ensureActive()
                val (volume, uid) = identity
                val info = runCatching { stats?.queryStatsForUid(volume, uid) }.getOrNull()
                AppSpace("$volume:$uid", apps, info?.appBytes?.takeIf { it >= 0 },
                    info?.dataBytes?.takeIf { it >= 0 }, info?.cacheBytes?.takeIf { it >= 0 })
            }.sortedByDescending { it.total ?: -1L }
    }
}
