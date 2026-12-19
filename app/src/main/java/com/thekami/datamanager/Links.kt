package com.thekami.datamanager

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Leave a value empty and it will not be shown in the app. */
object Links {
    const val WEBSITE = "https://thekami.tech/"
    const val PRIVACY_POLICY = "https://blog.thekami.tech/posts/data-manager-privacy-policy/"
    const val TERMS_OF_SERVICE = "https://blog.thekami.tech/posts/data-manager-terms/"
    const val DISCORD = "https://www.thekami.tech/discord"
    const val INSTAGRAM = ""
    const val FACEBOOK = ""
    const val DONATE = ""
    const val GITHUB = "https://github.com/asikrshoudo/datamng"
    const val GITHUB_LATEST_RELEASE = "$GITHUB/releases/latest"
}

fun Context.openLink(url: String) {
    try {
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_link_handler, Toast.LENGTH_SHORT).show()
    }
}

fun Context.openPlayListing() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        openLink("https://play.google.com/store/apps/details?id=$packageName")
    }
}
