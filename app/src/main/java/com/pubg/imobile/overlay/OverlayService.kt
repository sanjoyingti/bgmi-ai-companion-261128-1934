package com.pubg.imobile.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.pubg.imobile.CompanionApp
import com.pubg.imobile.MainActivity
import com.pubg.imobile.engine.EngineState
import com.pubg.imobile.engine.SceneAnalyzer
import com.pubg.imobile.input.CompanionAccessibilityService
import com.pubg.imobile.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Draws the ESP sheet and the movable companion panel. The panel auto-collapses to a small dot
 * when another app (the game) owns the screen, logs OVERLAY_OBSCURED once, and the service stays
 * alive so the ESP keeps drawing.
 */
class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as CompanionApp).container
    private lateinit var windowManager: WindowManager

    private var espView: EspOverlayView? = null
    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private var currentSettings: AppSettings = AppSettings()
    private var currentState: EngineState = EngineState()

    private var tvStatus: TextView? = null
    private var tvFps: TextView? = null
    private var tvPlayers: TextView? = null
    private var tvConfidence: TextView? = null
    private var tvLatency: TextView? = null
    private var tvCapture: TextView? = null
    private var tvBattery: TextView? = null
    private var tvThermal: TextView? = null
    private var tvProfile: TextView? = null
    private var tvHealth: TextView? = null
    private var tvScene: TextView? = null
    private var statsBlock: LinearLayout? = null
    private var controlsBlock: LinearLayout? = null

    private var rowStatus: View? = null
    private var rowFps: View? = null
    private var rowPlayers: View? = null
    private var rowConfidence: View? = null
    private var rowLatency: View? = null
    private var rowCapture: View? = null
    private var rowBattery: View? = null
    private var rowThermal: View? = null
    private var rowProfile: View? = null
    private var rowHealth: View? = null
    private var rowScene: View? = null

    private var titleView: TextView? = null
    private var expandAppButton: TextView? = null
    private var collapseButton: TextView? = null
    private var closeButton: TextView? = null
    private var dotButton: TextView? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastUserExpand = 0L
    private var obscuredLogged = false
    private var stateJob: Job? = null
    private var settingsJob: Job? = null

    private val foregroundCheck = object : Runnable {
        override fun run() {
            checkForeground()
            handler.postDelayed(this, 2500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WindowManager::class.java)
        settingsJob = scope.launch {
            container.settings.settings.collect { value ->
                currentSettings = value
                applyAppearance()
                renderReadoutVisibility()
            }
        }
        stateJob = scope.launch {
            container.engine.state.collect { value ->
                currentState = value
                espView?.submit(value, currentSettings)
                renderPanel()
            }
        }
        addEspSheet()
        addPanel()
        handler.postDelayed(foregroundCheck, 2500)
    }

    // ------------------------------------------------------------------ windows

    private fun addEspSheet() {
        val view = EspOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        runCatching { windowManager.addView(view, params) }
        espView = view
    }

    private fun addPanel() {
        val view = buildPanel()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentSettings.panelX
            y = currentSettings.panelY
        }
        runCatching { windowManager.addView(view, params) }
        panelView = view
        panelParams = params
        attachGestures(view, params)
        applyAppearance()
        renderReadoutVisibility()
        renderPanel()
    }

    private fun attachGestures(view: View, params: WindowManager.LayoutParams) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false

        val scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val next = (currentSettings.overlayScale * detector.scaleFactor).coerceIn(0.6f, 1.8f)
                scope.launch { container.settings.update { it.copy(overlayScale = next) } }
                return true
            }
        })

        view.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (scaleDetector.isInProgress) return@setOnTouchListener true
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) dragging = true
                    if (dragging) {
                        params.x = (startX + dx).coerceAtLeast(0)
                        params.y = (startY + dy).coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    dragging
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        snapToEdge(params, view)
                        persistPosition(params)
                    }
                    dragging
                }
                else -> false
            }
        }
    }

    private fun snapToEdge(params: WindowManager.LayoutParams, view: View) {
        if (!currentSettings.edgeSnap) return
        val metrics = resources.displayMetrics
        val panelWidth = if (view.width > 0) view.width else metrics.widthPixels / 2
        val centre = params.x + panelWidth / 2
        params.x = if (centre < metrics.widthPixels / 2) {
            dp(12)
        } else {
            (metrics.widthPixels - panelWidth - dp(12)).coerceAtLeast(0)
        }
        params.y = params.y.coerceIn(dp(24), (metrics.heightPixels - dp(220)).coerceAtLeast(dp(24)))
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun persistPosition(params: WindowManager.LayoutParams) {
        scope.launch { container.settings.update { it.copy(panelX = params.x, panelY = params.y) } }
    }

    // ------------------------------------------------------------------ panel UI

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun label(text: String): TextView = TextView(this).apply {
        setTextColor(Color.parseColor("#98A5B3"))
        textSize = 10.5f
        setPadding(0, dp(2), dp(6), dp(2))
        this.text = text
    }

    private fun valueText(): TextView = TextView(this).apply {
        setTextColor(Color.parseColor("#E8EDF2"))
        textSize = 11.5f
        typeface = android.graphics.Typeface.MONOSPACE
        setPadding(0, dp(2), 0, dp(2))
        text = "—"
    }

    private fun buildPanel(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F00A1014"))
                setStroke(dp(1), Color.parseColor("#552BE38A"))
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        dotButton = TextView(this).apply {
            text = "◉"
            setTextColor(Color.parseColor("#2BE38A"))
            textSize = 17f
            setPadding(dp(4), 0, dp(8), 0)
            setOnClickListener { expandPanel() }
        }
        titleView = TextView(this).apply {
            text = "BGMI COMPANION"
            setTextColor(Color.parseColor("#2BE38A"))
            textSize = 10f
            typeface = android.graphics.Typeface.MONOSPACE
        }
        header.addView(dotButton)
        header.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        expandAppButton = TextView(this).apply {
            text = "⤢"
            setTextColor(Color.parseColor("#3DC8FF"))
            textSize = 14f
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { openApp() }
        }
        collapseButton = TextView(this).apply {
            text = "–"
            setTextColor(Color.parseColor("#E8EDF2"))
            textSize = 15f
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { collapsePanel() }
        }
        closeButton = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FF5B5B"))
            textSize = 13f
            setPadding(dp(8), 0, 0, 0)
            setOnClickListener { close() }
        }
        header.addView(expandAppButton)
        header.addView(collapseButton)
        header.addView(closeButton)
        root.addView(header)

        val stats = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        statsBlock = stats
        tvStatus = valueText()
        tvFps = valueText()
        tvPlayers = valueText()
        tvConfidence = valueText()
        tvLatency = valueText()
        tvCapture = valueText()
        tvHealth = valueText()
        tvBattery = valueText()
        tvThermal = valueText()
        tvProfile = valueText()
        tvScene = valueText()

        rowStatus = pair("AI", tvStatus!!).also { stats.addView(it) }
        rowFps = pair("Processed FPS", tvFps!!).also { stats.addView(it) }
        rowPlayers = pair("Visible players", tvPlayers!!).also { stats.addView(it) }
        rowConfidence = pair("Confidence", tvConfidence!!).also { stats.addView(it) }
        rowLatency = pair("Latency", tvLatency!!).also { stats.addView(it) }
        rowCapture = pair("Capture", tvCapture!!).also { stats.addView(it) }
        rowHealth = pair("Enemy HP", tvHealth!!).also { stats.addView(it) }
        rowBattery = pair("Battery", tvBattery!!).also { stats.addView(it) }
        rowThermal = pair("Thermal", tvThermal!!).also { stats.addView(it) }
        rowProfile = pair("Vision profile", tvProfile!!).also { stats.addView(it) }
        rowScene = pair("Scene", tvScene!!).also { stats.addView(it) }
        root.addView(stats)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        controlsBlock = controls
        controls.addView(
            sliderRow("Opacity", currentSettings.overlayAlpha, isSize = false) { progress ->
                val alpha = (progress / 100f).coerceIn(0.15f, 1f)
                scope.launch { container.settings.update { it.copy(overlayAlpha = alpha) } }
            }
        )
        controls.addView(
            sliderRow("Size", currentSettings.overlayScale, isSize = true) { progress ->
                val scale = (0.6f + progress / 100f * 1.2f).coerceIn(0.6f, 1.8f)
                scope.launch { container.settings.update { it.copy(overlayScale = scale) } }
            }
        )
        root.addView(controls)

        return root
    }

    private fun pair(caption: String, value: TextView): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(label(caption), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(value)
        return row
    }

    private fun sliderRow(caption: String, value: Float, isSize: Boolean, onChange: (Int) -> Unit): View {
        val wrapper = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wrapper.addView(label(caption))
        val bar = SeekBar(this).apply {
            max = 100
            progress = if (isSize) (((value - 0.6f) / 1.2f) * 100).toInt().coerceIn(0, 100)
            else (value * 100).toInt().coerceIn(0, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) onChange(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        wrapper.addView(bar)
        return wrapper
    }

    private fun renderReadoutVisibility() {
        val cfg = currentSettings
        rowFps?.visibility = if (cfg.showFps) View.VISIBLE else View.GONE
        rowPlayers?.visibility = if (cfg.showPlayers) View.VISIBLE else View.GONE
        rowConfidence?.visibility = if (cfg.showConfidence) View.VISIBLE else View.GONE
        rowLatency?.visibility = if (cfg.showLatency) View.VISIBLE else View.GONE
        rowCapture?.visibility = if (cfg.showCapture) View.VISIBLE else View.GONE
        rowBattery?.visibility = if (cfg.showBattery) View.VISIBLE else View.GONE
        rowThermal?.visibility = if (cfg.showThermal) View.VISIBLE else View.GONE
        rowProfile?.visibility = if (cfg.showProfile) View.VISIBLE else View.GONE
        rowHealth?.visibility = if (cfg.showHealth) View.VISIBLE else View.GONE
        val collapsed = cfg.panelCollapsed
        dotButton?.visibility = if (collapsed) View.VISIBLE else View.GONE
        titleView?.visibility = if (collapsed) View.GONE else View.VISIBLE
        expandAppButton?.visibility = if (collapsed) View.GONE else View.VISIBLE
        collapseButton?.visibility = if (collapsed) View.GONE else View.VISIBLE
        closeButton?.visibility = if (collapsed) View.GONE else View.VISIBLE
        statsBlock?.visibility = if (collapsed) View.GONE else View.VISIBLE
        controlsBlock?.visibility = if (collapsed) View.GONE else View.VISIBLE
        rowScene?.visibility = if (collapsed) View.GONE else View.VISIBLE
    }

    private fun renderPanel() {
        val state = currentState
        tvStatus?.text = if (state.running) "Running" else state.status
        tvStatus?.setTextColor(if (state.running) Color.parseColor("#2BE38A") else Color.parseColor("#FFC53D"))
        tvFps?.text = "%.1f".format(state.fps)
        tvPlayers?.text = state.playerCount.toString()
        tvConfidence?.text = "${(state.avgConfidence * 100).toInt()}%"
        tvLatency?.text = "%.1f ms".format(state.latencyMs)
        tvCapture?.text = if (state.captureActive) "Active" else "Off"
        tvHealth?.text = state.health?.takeIf { it.hasValue }?.let { "${it.summary()} (${it.label})" } ?: "—"
        tvBattery?.text = "${state.battery}%"
        tvThermal?.text = state.thermal
        tvThermal?.setTextColor(
            if (state.thermalSeverity >= 3) Color.parseColor("#FF5B5B") else Color.parseColor("#E8EDF2")
        )
        tvProfile?.text = SceneAnalyzer.label(state.profile)
        tvScene?.text = SceneAnalyzer.sceneLabel(state.scene)
        espView?.submit(state, currentSettings)
    }

    private fun applyAppearance() {
        panelView?.alpha = currentSettings.overlayAlpha.coerceIn(0.2f, 1f)
        panelView?.scaleX = currentSettings.overlayScale.coerceIn(0.6f, 1.8f)
        panelView?.scaleY = currentSettings.overlayScale.coerceIn(0.6f, 1.8f)
        espView?.submit(currentState, currentSettings)
    }

    private fun collapsePanel() {
        lastUserExpand = SystemClock.elapsedRealtime()
        scope.launch { container.settings.update { it.copy(panelCollapsed = true) } }
    }

    private fun expandPanel() {
        lastUserExpand = SystemClock.elapsedRealtime()
        obscuredLogged = false
        scope.launch { container.settings.update { it.copy(panelCollapsed = false) } }
    }

    private fun openApp() {
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    private fun close() {
        scope.launch { container.settings.update { it.copy(panelCollapsed = false) } }
        stopSelf()
    }

    // ------------------------------------------------------------------ obscuring

    private fun checkForeground() {
        val service = CompanionAccessibilityService.instance ?: return
        val foreground = runCatching { service.rootInActiveWindow?.packageName?.toString() }.getOrNull() ?: return
        if (foreground == packageName) {
            obscuredLogged = false
            return
        }
        val recentlyExpanded = SystemClock.elapsedRealtime() - lastUserExpand < 6000
        if (!currentSettings.panelCollapsed && !recentlyExpanded) {
            scope.launch { container.settings.update { it.copy(panelCollapsed = true) } }
            if (!obscuredLogged) {
                obscuredLogged = true
                container.engine.notifyOverlayObscured("foreground=$foreground")
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(foregroundCheck)
        stateJob?.cancel()
        settingsJob?.cancel()
        panelView?.let { runCatching { windowManager.removeView(it) } }
        espView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        espView = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            runCatching { context.startService(Intent(context, OverlayService::class.java)) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, OverlayService::class.java)) }
        }
    }
}
