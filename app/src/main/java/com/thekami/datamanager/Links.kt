package com.thekami.datamanager

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Leave a value empty and it will not be shown in the app. */
object Links {
    const val DISCORD = "https://www.thekami.tech/discord"
    const val INSTAGRAM = ""
    const val FACEBOOK = ""
    const val DONATE = ""
    const val GITHUB = "https://github.com/asikrshoudo/datamng"
}

fun Context.openLink(url: String) {
    try {
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: ActivityNotFoundException) {
        // No app can open this link; nothing to do.
    }
}
