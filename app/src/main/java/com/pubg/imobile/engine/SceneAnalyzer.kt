package com.pubg.imobile.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.pubg.imobile.model.NormProfile
import com.pubg.imobile.model.SceneClass
import kotlin.math.abs
import kotlin.math.pow

data class SceneStats(
    val meanLuma: Float,
    val lumaSpread: Float,
    val blownCoverage: Float,
    val darkCoverage: Float,
    val colourCast: Float
)

/**
 * Arctic-adaptive vision. Measures the frame before inference and picks a normalisation
 * profile. Nothing here touches the game; it only decides how pixels are stretched.
 */
object SceneAnalyzer {

    fun analyze(bitmap: Bitmap): SceneStats {
        val stepX = (bitmap.width / 48).coerceAtLeast(1)
        val stepY = (bitmap.height / 27).coerceAtLeast(1)
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        var blown = 0
        var dark = 0
        var castSum = 0.0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val r = Color.red(c) / 255f
                val g = Color.green(c) / 255f
                val b = Color.blue(c) / 255f
                val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).toDouble()
                sum += luma
                sumSq += luma * luma
                if (luma > 0.80) blown++
                if (luma < 0.13) dark++
                castSum += abs(b - r).toDouble()
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return SceneStats(0.5f, 0.2f, 0f, 0f, 0f)
        val mean = (sum / count).toFloat()
        val variance = (sumSq / count) - (mean * mean).toDouble()
        val spread = kotlin.math.sqrt(variance.coerceAtLeast(0.0)).toFloat()
        return SceneStats(
            meanLuma = mean,
            lumaSpread = spread,
            blownCoverage = blown.toFloat() / count,
            darkCoverage = dark.toFloat() / count,
            colourCast = (castSum / count).toFloat()
        )
    }

    /**
     * Raw decision for a single frame. Hysteresis is applied by the engine with a frame counter.
     */
    fun decide(stats: SceneStats): NormProfile = when {
        stats.blownCoverage > 0.42f -> NormProfile.CONTRAST_STRETCH
        stats.lumaSpread > 0.26f && stats.meanLuma > 0.55f -> NormProfile.EDGE_SILHOUETTE
        stats.meanLuma < 0.20f && stats.darkCoverage > 0.55f -> NormProfile.DARK_ADAPTED
        stats.colourCast < 0.03f && stats.meanLuma > 0.70f -> NormProfile.CONTRAST_STRETCH
        else -> NormProfile.NEUTRAL
    }

    /**
     * Cheap three-way scene guess. Heuristic, never used by aim, only shown so the behaviour
     * is observable in the panel and the dashboard.
     */
    fun classify(stats: SceneStats): SceneClass = when {
        stats.lumaSpread < 0.075f && stats.meanLuma > 0.52f -> SceneClass.LOBBY
        stats.lumaSpread < 0.10f && stats.meanLuma > 0.38f && stats.blownCoverage > 0.30f -> SceneClass.PLANE
        else -> SceneClass.MATCH
    }

    /**
     * Applies the chosen profile to one normalised channel value.
     */
    fun apply(value: Float, profile: NormProfile): Float {
        val out = when (profile) {
            NormProfile.NEUTRAL -> value
            NormProfile.CONTRAST_STRETCH -> ((value - 0.5f) * 1.60f) + 0.52f
            NormProfile.EDGE_SILHOUETTE -> {
                val pushed = ((value - 0.5f) * 2.10f) + 0.45f
                if (pushed < 0.5f) pushed * 0.85f else pushed
            }
            NormProfile.DARK_ADAPTED -> {
                val lifted = value.coerceIn(0f, 1f).pow(0.72f)
                ((lifted - 0.5f) * 1.20f) + 0.50f
            }
        }
        return out.coerceIn(0f, 1f)
    }

    fun label(profile: NormProfile): String = when (profile) {
        NormProfile.NEUTRAL -> "Neutral"
        NormProfile.CONTRAST_STRETCH -> "Blizzard stretch"
        NormProfile.EDGE_SILHOUETTE -> "Ice silhouette"
        NormProfile.DARK_ADAPTED -> "Midnight adapted"
    }

    fun sceneLabel(scene: SceneClass): String = when (scene) {
        SceneClass.LOBBY -> "Lobby"
        SceneClass.PLANE -> "Plane"
        SceneClass.MATCH -> "Match"
    }
}
