package com.pubg.imobile.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.pubg.imobile.model.Detection
import com.pubg.imobile.model.HealthReading

/**
 * Reads the enemy health bar. Shield and health are sampled as different colours and reported
 * as separate fractions. Ambiguous reads return an ambiguous reading rather than a guess, and
 * nothing is ever marked calibrated unless a calibration produced it.
 */
object HealthReader {

    fun read(bitmap: Bitmap, det: Detection): HealthReading {
        val barHeight = (det.height * 0.055f).coerceIn(3f, 16f)
        val top = (det.top - barHeight - 2f).toInt()
        val bottom = (det.top - 1f).toInt()
        if (bottom <= top) return empty()
        val centre = det.cx
        val half = (det.width * 0.55f).coerceAtLeast(6f)
        val left = (centre - half).toInt().coerceAtLeast(0)
        val right = (centre + half).toInt().coerceAtMost(bitmap.width - 1)
        if (right <= left) return empty()

        var firstFilled = -1
        var lastFilled = -1
        var shieldCount = 0
        var healthCount = 0
        val columns = right - left

        for (x in left..right) {
            var shield = false
            var health = false
            var y = top.coerceAtLeast(0)
            val yEnd = bottom.coerceAtMost(bitmap.height - 1)
            while (y <= yEnd) {
                val c = bitmap.getPixel(x, y)
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val luma = (r + g + b) / 3
                if (b > 120 && b - r > 35 && g > 80) shield = true
                if (r > 130 && r - g > 45 && r - b > 45) health = true
                if (luma > 220 && r - b < 40) health = true
                y++
            }
            if (shield || health) {
                if (firstFilled < 0) firstFilled = x
                lastFilled = x
                if (shield) shieldCount++
                if (health) healthCount++
            }
        }

        if (firstFilled < 0) return empty()
        val filledWidth = (lastFilled - firstFilled + 1).coerceAtLeast(1)
        val totalFilled = shieldCount + healthCount
        val ambiguous = columns < 10 || totalFilled < 3 || filledWidth < 5
        if (ambiguous) {
            return HealthReading(
                shieldFraction = null,
                healthFraction = null,
                confidence = 0f,
                calibrated = false,
                ambiguous = true
            )
        }
        val shieldFraction = if (shieldCount == 0) 0f else (shieldCount.toFloat() / filledWidth).coerceIn(0f, 1f)
        val healthFraction = (healthCount.toFloat() / filledWidth).coerceIn(0f, 1f)
        val confidence = (totalFilled.toFloat() / (filledWidth * 2f)).coerceIn(0f, 1f)
        if (shieldFraction <= 0.01f && healthFraction <= 0.01f) return empty()
        return HealthReading(
            shieldFraction = shieldFraction,
            healthFraction = healthFraction,
            confidence = confidence,
            calibrated = false,
            ambiguous = false
        )
    }

    fun empty(): HealthReading = HealthReading(
        shieldFraction = null,
        healthFraction = null,
        confidence = 0f,
        calibrated = false,
        ambiguous = true
    )
}
