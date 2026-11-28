package com.pubg.imobile.capture

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.MainActivity
import com.pubg.imobile.R
import com.pubg.imobile.engine.StartOutcome
import com.pubg.imobile.overlay.OverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service that owns the media projection and keeps the engine alive
 * while the app is backgrounded. Typed as mediaProjection; stops itself if the
 * permission is revoked.
 */
class CaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var projection: MediaProjection? = null
    private val container get() = (application as CompanionApp).container

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForegroundSafely(buildNotification(getString(R.string.notif_text)))
                begin(intent)
            }
            ACTION_STOP -> {
                shutdown("notification stop")
                return START_NOT_STICKY
            }
            else -> {
                container.engine.noteStatus("Capture lost — tap Start AI to re-arm")
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    private fun begin(intent: Intent) {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode == -1 || data == null) {
            container.engine.noteStatus("Capture consent missing")
            stopSelf()
            return
        }
        val manager = getSystemService(MediaProjectionManager::class.java)
        val mediaProjection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
        if (mediaProjection == null) {
            container.engine.noteStatus("Android refused the screen capture")
            stopSelf()
            return
        }
        projection = mediaProjection
        mediaProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                container.engine.onProjectionRevoked()
                OverlayService.stop(this@CaptureService)
                container.markEngineRunning(false)
                stopSelf()
            }
        }, Handler(Looper.getMainLooper()))

        container.markEngineRunning(true)
        scope.launch(Dispatchers.IO) {
            val outcome = container.engine.start()
            withContext(Dispatchers.Main.immediate) {
                when (outcome) {
                    is StartOutcome.Started -> {
                        container.engine.attachCapture(mediaProjection)
                        if (Settings.canDrawOverlays(this@CaptureService)) {
                            OverlayService.start(this@CaptureService)
                        }
                        startForegroundSafely(buildNotification(getString(R.string.notif_text)))
                    }
                    is StartOutcome.Blocked -> {
                        container.engine.noteStatus(outcome.reasons.firstOrNull() ?: "Blocked")
                        shutdown("blocked")
                    }
                    is StartOutcome.Failed -> {
                        container.engine.noteStatus(outcome.message)
                        shutdown("failed")
                    }
                }
            }
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    CompanionApp.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(CompanionApp.NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CompanionApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun shutdown(reason: String) {
        scope.launch(Dispatchers.IO) {
            container.engine.stop()
            withContext(Dispatchers.Main.immediate) {
                container.markEngineRunning(false)
                OverlayService.stop(this@CaptureService)
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        runCatching { projection?.unregisterCallback(object : MediaProjection.Callback() {}) }
        projection = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.pubg.imobile.capture.START"
        const val ACTION_STOP = "com.pubg.imobile.capture.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"

        fun startIntent(context: Context, resultCode: Int, data: Intent): Intent =
            Intent(context, CaptureService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_DATA, data)

        fun startContext(context: Context, resultCode: Int, data: Intent) {
            ContextCompat.startForegroundService(context, startIntent(context, resultCode, data))
        }

        fun stopContext(context: Context) {
            runCatching { context.startService(Intent(context, CaptureService::class.java).setAction(ACTION_STOP)) }
        }
    }
}
