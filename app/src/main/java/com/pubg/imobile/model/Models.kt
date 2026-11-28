package com.pubg.imobile.model

import kotlinx.serialization.Serializable

enum class DetClass { PLAYER, BOT, BEAST, SNOW_PARTICLE }

enum class AimMode { OFF, ASSIST, HEADLOCK }

enum class NormProfile { NEUTRAL, CONTRAST_STRETCH, EDGE_SILHOUETTE, DARK_ADAPTED }

enum class SceneClass { LOBBY, PLANE, MATCH }

enum class Backend { XNNPACK, NNAPI, CPU }

/** How the runtime is chosen. AUTO tries the hardware path first and always falls back. */
object Provider {
    const val AUTO = "AUTO"
    const val NNAPI = "NNAPI"
    const val CPU = "CPU"

    val ALL = listOf(AUTO, NNAPI, CPU)

    fun label(value: String): String = when (value) {
        NNAPI -> "NNAPI hardware (GPU/DSP via driver)"
        CPU -> "CPU only (XNNPACK, always available)"
        else -> "Auto — hardware first, CPU fallback"
    }
}

enum class SecurityEventType {
    CAPTURE_STARTED,
    CAPTURE_STOPPED,
    PERMISSION_REVOKED,
    OVERLAY_OBSCURED,
    THERMAL_WARNING,
    MODEL_LOADED,
    MODEL_CHECKSUM_FAILED,
    CRASH_RECOVERED,
    COMPAT_BLOCKED,
    AIM_ENGAGED,
    RECOIL_BURST
}

@Serializable
data class SecurityEvent(
    val type: String,
    val level: String,
    val timestamp: Long,
    val fields: Map<String, String> = emptyMap()
)

/**
 * One detection in screen pixel coordinates. Always produced fresh for a single frame,
 * never carried over, so the head point is re-anchored on every inference.
 */
data class Detection(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float,
    val cls: DetClass,
    val headX: Float,
    val headY: Float,
    val headEstimated: Boolean,
    val visibility: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val area: Float get() = (width * height).coerceAtLeast(0f)
    val cx: Float get() = (left + right) * 0.5f
    val cy: Float get() = (top + bottom) * 0.5f
}

data class Track(
    val id: Int,
    val det: Detection,
    val isSelf: Boolean,
    val ageFrames: Int,
    val health: HealthReading? = null
)

/**
 * Shield and health are kept apart on purpose. Never merged.
 * confidence always lives in its own field and never in the values.
 */
data class HealthReading(
    val shieldFraction: Float?,
    val healthFraction: Float?,
    val confidence: Float,
    val calibrated: Boolean,
    val ambiguous: Boolean
) {
    val hasValue: Boolean get() = shieldFraction != null || healthFraction != null
    val label: String get() = if (calibrated && !ambiguous) "Read" else "Estimated"

    fun summary(): String {
        if (!hasValue) return "—"
        val shield = shieldFraction?.let { "${(it * 100).toInt()}%" } ?: "—"
        val health = healthFraction?.let { "${(it * 100).toInt()}%" } ?: "—"
        return "$shield / $health"
    }
}

@Serializable
data class HudRegion(
    val key: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

@Serializable
data class HudMap(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val regions: List<HudRegion> = emptyList()
) {
    fun containsFraction(fx: Float, fy: Float): Boolean =
        regions.any { fx >= it.left && fx <= it.right && fy >= it.top && fy <= it.bottom }
}

@Serializable
data class SpraySample(val t: Float, val dy: Float)

@Serializable
data class SprayProfile(
    val weapon: String,
    val samples: List<SpraySample>,
    val generic: Boolean = false,
    val recordings: Int = 0
)

@Serializable
data class AppSettings(
    val onboardingDone: Boolean = false,
    val aimMode: AimMode = AimMode.HEADLOCK,
    val masterEnabled: Boolean = true,
    val recoilEnabled: Boolean = true,
    val assistDelayMinMs: Int = 60,
    val assistDelayMaxMs: Int = 110,
    val aimSensitivity: Float = 1.0f,
    val recoilSensitivity: Float = 1.0f,
    val recoilPull: Float = 1.0f,
    val aimRadiusPx: Float = 340f,
    val crosshairX: Float = 0.5f,
    val crosshairY: Float = 0.5f,
    val crosshairSize: Float = 1.0f,
    val crosshairColor: Int = 0xFF2BE38A.toInt(),
    val showBots: Boolean = true,
    val onlyEnemies: Boolean = false,
    val targetFps: Int = 30,
    val confPlayer: Float = 0.35f,
    val confBot: Float = 0.55f,
    val confBeast: Float = 0.45f,
    val confSnow: Float = 0.50f,
    val nmsIou: Float = 0.45f,
    val upscalePass: Boolean = true,
    val occlusionDim: Boolean = true,
    val healthEnabled: Boolean = true,
    val jitterEnabled: Boolean = true,
    val preferNnapi: Boolean = true,
    val provider: String = Provider.AUTO,
    val overlayAlpha: Float = 0.90f,
    val overlayScale: Float = 1.0f,
    val edgeSnap: Boolean = true,
    val panelX: Int = 28,
    val panelY: Int = 240,
    val panelCollapsed: Boolean = false,
    val colorPlayer: Int = 0xFF2BE38A.toInt(),
    val colorBot: Int = 0xFFFFC53D.toInt(),
    val colorBeast: Int = 0xFFB04DFF.toInt(),
    val colorSelf: Int = 0xFF3DC8FF.toInt(),
    val showFps: Boolean = true,
    val showPlayers: Boolean = true,
    val showConfidence: Boolean = true,
    val showLatency: Boolean = true,
    val showCapture: Boolean = true,
    val showBattery: Boolean = true,
    val showThermal: Boolean = true,
    val showProfile: Boolean = true,
    val showHealth: Boolean = true,
    val activeModelId: String = "yolov8n",
    val batteryStopPercent: Int = 15,
    val thermalStepDown: Boolean = true,
    val hudMapsJson: String = "",
    val lastScreenWidth: Int = 0,
    val lastScreenHeight: Int = 0,
    val activeWeapon: String = "generic",
    val showHudOverlay: Boolean = false,
    val compatAccepted: Boolean = false
)
