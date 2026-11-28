package com.pubg.imobile.engine

import android.graphics.Bitmap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

data class CapturedFrame(
    val bitmap: Bitmap,
    val timestampMs: Long,
    val screenWidth: Int,
    val screenHeight: Int,
    val captureWidth: Int,
    val captureHeight: Int
)

/**
 * Bounded queue with drop-oldest. One slot is filled by the capture thread,
 * the worker takes from it; obsolete frames are thrown away instead of stacking latency.
 */
class FrameQueue(capacity: Int = 2) {

    private val queue = ArrayBlockingQueue<CapturedFrame>(capacity)

    @Volatile
    var dropped: Int = 0
        private set

    fun offer(frame: CapturedFrame) {
        if (!queue.offer(frame)) {
            queue.poll()
            dropped++
            queue.offer(frame)
        }
    }

    fun take(timeoutMs: Long): CapturedFrame? = queue.poll(timeoutMs, TimeUnit.MILLISECONDS)

    fun clear() {
        queue.clear()
    }
}
