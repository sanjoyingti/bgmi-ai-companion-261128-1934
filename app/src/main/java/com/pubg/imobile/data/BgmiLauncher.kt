package com.pubg.imobile.data

import android.content.Context
import android.content.Intent

/**
 * The only place that touches the game. Every call resolves through AppPackages, never through
 * our own package name.
 */
object BgmiLauncher {

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(AppPackages.BGMI_PACKAGE, 0)
    }.isSuccess

    fun open(context: Context): Result<Unit> = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(AppPackages.BGMI_PACKAGE)
            ?: error("BGMI not found on this phone")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
