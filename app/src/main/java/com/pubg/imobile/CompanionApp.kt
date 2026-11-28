package com.pubg.imobile

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.pubg.imobile.data.AppPackages
import com.aibuilt.sanjoyhacksourcefixed.R

class CompanionApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createChannel()
        container.logCrashRecoveryIfNeeded()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.capture_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.capture_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "companion_capture"
        const val NOTIFICATION_ID = 4101

        /** The game's package, re-exported so older call sites keep working. */
        const val BGMI_PACKAGE = AppPackages.BGMI_PACKAGE
    }
}
