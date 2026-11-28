package com.pubg.imobile.input

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Synthetic touch layer. Nothing inside BGMI — every drag is an Android gesture dispatched
 * through the accessibility framework.
 */
class CompanionAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var busy = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    fun release() {
        busy = false
    }

    /**
     * One short drag. Overlapping gestures are skipped rather than queued, so a slow frame
     * never builds a backlog of stale corrections.
     */
    fun dragBy(dx: Float, dy: Float, durationMs: Long) {
        if (busy) return
        if (dx == 0f && dy == 0f) return
        val metrics = resources.displayMetrics
        val startX = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.62f
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(startX + dx, startY + dy)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(12L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        busy = true
        val dispatched = runCatching {
            dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    busy = false
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    busy = false
                }
            }, handler)
        }.getOrDefault(false)
        if (!dispatched) {
            busy = false
        }
    }

    companion object {
        @Volatile
        var instance: CompanionAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${CompanionAccessibilityService::class.java.name}"
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
