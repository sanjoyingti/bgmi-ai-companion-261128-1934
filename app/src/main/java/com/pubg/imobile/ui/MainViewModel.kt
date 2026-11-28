package com.pubg.imobile.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.capture.CaptureService
import com.pubg.imobile.data.BgmiLauncher
import com.pubg.imobile.data.DownloadState
import com.pubg.imobile.data.SprayProfileRepository
import com.pubg.imobile.input.CompanionAccessibilityService
import com.pubg.imobile.model.AppSettings
import com.pubg.imobile.model.SecurityEvent
import com.pubg.imobile.model.SecurityEventType
import com.pubg.imobile.model.SpraySample
import com.pubg.imobile.overlay.OverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PerfSample(
    val at: Long,
    val fps: Float,
    val latency: Float,
    val dropped: Int,
    val battery: Int,
    val thermal: Int
)

data class RecorderState(
    val weapon: String = "M416",
    val takes: Int = 0,
    val recording: Boolean = false,
    val pending: List<SpraySample> = emptyList(),
    val message: String? = null
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context: Application = app
    private val container = (app as CompanionApp).container
    private val powerManager = app.getSystemService(PowerManager::class.java)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val settings: StateFlow<AppSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val engine = container.engine.state
    val events: StateFlow<List<SecurityEvent>> = container.securityLog.events
    val sprays = container.sprays.profiles
    val downloads: StateFlow<Map<String, DownloadState>> = container.models.states

    private val _accessibility = MutableStateFlow(false)
    val accessibility: StateFlow<Boolean> = _accessibility.asStateFlow()

    private val _overlay = MutableStateFlow(false)
    val overlay: StateFlow<Boolean> = _overlay.asStateFlow()

    private val _batteryExempt = MutableStateFlow(false)
    val batteryExempt: StateFlow<Boolean> = _batteryExempt.asStateFlow()

    private val _notifications = MutableStateFlow(false)
    val notifications: StateFlow<Boolean> = _notifications.asStateFlow()

    private val _gameInstalled = MutableStateFlow(false)
    val gameInstalled: StateFlow<Boolean> = _gameInstalled.asStateFlow()

    private val _perf = MutableStateFlow<List<PerfSample>>(emptyList())
    val perf: StateFlow<List<PerfSample>> = _perf.asStateFlow()

    private val _recorder = MutableStateFlow(RecorderState())
    val recorder: StateFlow<RecorderState> = _recorder.asStateFlow()

    private var recordJob: Job? = null
    private var recordStart = 0L
    private var recordAccum = 0f
    private var lastPerfAt = 0L

    init {
        viewModelScope.launch {
            container.settings.settings.first()
            _ready.value = true
        }
        viewModelScope.launch {
            while (isActive) {
                refreshLiveStatus()
                delay(1500)
            }
        }
        viewModelScope.launch {
            container.engine.state.collect { state ->
                val now = SystemClock.elapsedRealtime()
                if (state.running && state.captureActive && now - lastPerfAt > 900) {
                    lastPerfAt = now
                    val sample = PerfSample(
                        at = System.currentTimeMillis(),
                        fps = state.fps,
                        latency = state.latencyMs,
                        dropped = state.dropsPerSecond,
                        battery = state.battery,
                        thermal = state.thermalSeverity
                    )
                    _perf.value = (listOf(sample) + _perf.value).take(60)
                }
            }
        }
    }

    private fun refreshLiveStatus() {
        _accessibility.value = CompanionAccessibilityService.isEnabled(context)
        _overlay.value = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        _batteryExempt.value = runCatching {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
        _notifications.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        _gameInstalled.value = BgmiLauncher.isInstalled(context)
    }

    fun dismissNotice() {
        _notice.value = null
    }

    fun markOnboardingDone() {
        viewModelScope.launch { container.settings.update { it.copy(onboardingDone = true) } }
    }

    fun updateSettings(block: (AppSettings) -> AppSettings) {
        viewModelScope.launch { container.settings.update(block) }
    }

    fun noteCaptureDeclined() {
        _notice.value = "Screen capture declined — the AI cannot see the game."
        container.engine.noteStatus("Capture consent declined")
    }

    fun noteCaptureUnavailable() {
        _notice.value = "This phone did not offer a screen-capture prompt."
    }

    /** Safety gate: compatibility is checked before anything is started. */
    fun requestStart(onNeedCapture: () -> Unit) {
        val issues = container.engine.compatibilityIssues()
        if (issues.isNotEmpty()) {
            _notice.value = issues.first()
            return
        }
        if (!_accessibility.value) {
            _notice.value = "Aim assist needs the accessibility service — enable it in Permissions."
        }
        onNeedCapture()
    }

    fun stop() {
        CaptureService.stopContext(context)
        OverlayService.stop(context)
        container.engine.stop()
        viewModelScope.launch { container.settings.update { it.copy(showHudOverlay = false) } }
    }

    fun openGame() {
        if (!BgmiLauncher.isInstalled(context)) {
            _notice.value = GAME_NOT_FOUND
            return
        }
        val opened = BgmiLauncher.open(context)
        if (opened.isFailure) {
            _notice.value = GAME_NOT_FOUND
        }
    }

    fun toggleOverlay(onNeedPermission: () -> Unit) {
        if (!Settings.canDrawOverlays(context)) {
            onNeedPermission()
            return
        }
        val next = !settings.value.showHudOverlay
        viewModelScope.launch { container.settings.update { it.copy(showHudOverlay = next) } }
        if (next) OverlayService.start(context) else OverlayService.stop(context)
    }

    fun resetPanelPosition() {
        viewModelScope.launch { container.settings.update { it.copy(panelX = 28, panelY = 240, panelCollapsed = false) } }
    }

    // ------------------------------------------------------------- models

    fun downloadModel(id: String) = container.models.download(id)

    fun deleteModel(id: String) {
        container.models.delete(id)
        if (settings.value.activeModelId == id) {
            _notice.value = "Deleted the active model — pick another one."
        }
    }

    fun selectModel(id: String) {
        viewModelScope.launch { container.settings.update { it.copy(activeModelId = id) } }
    }

    fun verifyModel(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = container.models.loadVerified(id)
            val message = if (result.isSuccess) {
                "Checksum verified for $id."
            } else {
                "Checksum check failed: ${result.exceptionOrNull()?.message}"
            }
            withContext(Dispatchers.Main) { _notice.value = message }
        }
    }

    fun checksumOf(id: String): String? = container.models.recordedChecksum(id)

    fun isModelInstalled(id: String): Boolean = container.models.isInstalled(id)

    fun modelSize(id: String): Long = container.models.sizeOnDisk(id)

    // ------------------------------------------------------------- recorder

    fun setWeapon(weapon: String) {
        _recorder.value = _recorder.value.copy(weapon = weapon, takes = 0, pending = emptyList(), message = null)
        viewModelScope.launch { container.settings.update { it.copy(activeWeapon = weapon) } }
    }

    fun startRecording() {
        val current = _recorder.value
        if (current.recording) return
        if (current.takes >= 3) {
            _recorder.value = current.copy(message = "Three takes already stored — clear the weapon to redo it.")
            return
        }
        _recorder.value = current.copy(
            recording = true,
            pending = emptyList(),
            message = "Hold fire without touching the screen."
        )
        recordStart = SystemClock.elapsedRealtime()
        recordAccum = 0f
        recordJob = viewModelScope.launch {
            while (isActive) {
                recordAccum += container.engine.lastAimDragY
                val t = (SystemClock.elapsedRealtime() - recordStart) / 2000f
                _recorder.value = _recorder.value.copy(
                    pending = _recorder.value.pending + SpraySample(t = t, dy = recordAccum)
                )
                delay(40)
            }
        }
    }

    fun stopRecording() {
        recordJob?.cancel()
        recordJob = null
        val current = _recorder.value
        if (!current.recording) return
        if (current.pending.size < 3) {
            _recorder.value = current.copy(recording = false, pending = emptyList(), message = "Too short — hold a full spray.")
            return
        }
        val maxT = current.pending.maxOf { it.t }.coerceAtLeast(0.001f)
        val normalised = current.pending.map { SpraySample(t = (it.t / maxT).coerceIn(0f, 1f), dy = it.dy) }
        container.sprays.record(current.weapon, normalised)
        _recorder.value = current.copy(
            recording = false,
            pending = emptyList(),
            takes = current.takes + 1,
            message = "Take ${current.takes + 1} of 3 stored."
        )
    }

    fun clearWeapon(weapon: String) {
        container.sprays.clearWeapon(weapon)
        if (_recorder.value.weapon == weapon) {
            _recorder.value = _recorder.value.copy(takes = 0, pending = emptyList(), message = "Cleared $weapon.")
        }
    }

    fun clearLog() = container.securityLog.clear()

    fun logCompatibilityBlocked(reason: String) {
        container.securityLog.log(SecurityEventType.COMPAT_BLOCKED, "WARN", "reason" to reason)
    }

    fun weapons(): List<String> {
        val extra = _recorder.value.weapon
        return (SprayProfileRepository.COMMON_WEAPONS + extra).distinct()
    }

    companion object {
        /** Shown verbatim when the game cannot be resolved on this phone. */
        const val GAME_NOT_FOUND = "BGMI not found on this phone"
    }
}
