package com.thekami.datamanager.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal enum class Distribution {
    PLAY, GITHUB, UNKNOWN;

    companion object {
        @Suppress("DEPRECATION")
        fun detect(context: Context): Distribution {
            val pm = context.packageManager
            val pkg = context.packageName
            val installer = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(pkg).installingPackageName
                } else pm.getInstallerPackageName(pkg)
            }.getOrNull()
            val marker = runCatching {
                pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA).metaData
                    ?.getString("com.thekami.datamanager.DISTRIBUTION_CHANNEL")
            }.getOrNull()
            // The APK's build channel is more reliable than the installer attribution
            // for a sideloaded GitHub release.
            return when {
                marker == "github" -> GITHUB
                installer == "com.android.vending" -> PLAY
                else -> UNKNOWN
            }
        }
    }
}
