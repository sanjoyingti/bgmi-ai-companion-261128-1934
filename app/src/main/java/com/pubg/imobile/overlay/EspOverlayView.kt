package com.pubg.imobile.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.pubg.imobile.engine.EngineState
import com.pubg.imobile.model.AppSettings
import com.pubg.imobile.model.DetClass
import com.pubg.imobile.model.Track

/**
 * Full-screen, non-touchable canvas. Nothing is stored: every draw uses the newest frame's
 * boxes, so the head marker is re-anchored per frame and airborne targets stay attached.
 */
@SuppressLint("ViewConstructor")
class EspOverlayView(context: Context) : View(context) {

    private var state: EngineState = EngineState()
    private var settings: AppSettings = AppSettings()

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 22f
        typeface = android.graphics.Typeface.MONOSPACE
        style = Paint.Style.FILL
    }
    private val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(90, 90, 200, 255)
    }
    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dash = DashPathEffect(floatArrayOf(10f, 8f), 0f)

    fun submit(newState: EngineState, newSettings: AppSettings) {
        state = newState
        settings = newSettings
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val st = state
        val cfg = settings

        if (cfg.showHudOverlay) {
            hudPaint.strokeWidth = 3f
            for (region in st.hudRegions) {
                val rect = RectF(
                    region.left * width,
                    region.top * height,
                    region.right * width,
                    region.bottom * height
                )
                canvas.drawRect(rect, hudPaint)
            }
        }

        drawCrosshair(canvas, cfg)

        val captureW = st.captureW
        val captureH = st.captureH
        if (captureW <= 0 || captureH <= 0) return
        val sx = width.toFloat() / captureW
        val sy = height.toFloat() / captureH

        for (track in st.tracks) {
            drawTrack(canvas, track, sx, sy, st)
        }
    }

    private fun drawCrosshair(canvas: Canvas, cfg: AppSettings) {
        val x = cfg.crosshairX * width
        val y = cfg.crosshairY * height
        val arm = 10f * cfg.crosshairSize.coerceIn(0.5f, 3f)
        crossPaint.color = cfg.crosshairColor
        crossPaint.strokeWidth = 3f
        canvas.drawCircle(x, y, arm * 1.6f, crossPaint)
        canvas.drawLine(x - arm, y, x + arm, y, crossPaint)
        canvas.drawLine(x, y - arm, x, y + arm, crossPaint)
    }

    private fun drawTrack(canvas: Canvas, track: Track, sx: Float, sy: Float, st: EngineState) {
        val det = track.det
        val colour = when {
            track.isSelf -> settings.colorSelf
            det.cls == DetClass.BOT -> settings.colorBot
            det.cls == DetClass.BEAST -> settings.colorBeast
            else -> settings.colorPlayer
        }
        val faint = settings.occlusionDim && det.visibility < 0.5f && !track.isSelf
        val alpha = if (faint) 110 else 235

        boxPaint.color = colour
        boxPaint.alpha = alpha
        boxPaint.strokeWidth = if (track.isSelf) 4f else 5f
        boxPaint.pathEffect = if (faint || track.isSelf) dash else null

        val rect = RectF(det.left * sx, det.top * sy, det.right * sx, det.bottom * sy)
        canvas.drawRect(rect, boxPaint)

        headPaint.color = colour
        headPaint.alpha = alpha
        headPaint.strokeWidth = 4f
        headPaint.pathEffect = if (det.headEstimated) dash else null
        val hx = det.headX * sx
        val hy = det.headY * sy
        canvas.drawCircle(hx, hy, 8f, headPaint)
        canvas.drawLine(hx - 14f, hy, hx + 14f, hy, headPaint)
        canvas.drawLine(hx, hy - 14f, hx, hy + 14f, headPaint)

        textPaint.color = colour
        textPaint.alpha = alpha
        val tag = buildString {
            append(if (track.isSelf) "SELF " else "")
            append(det.cls.name.lowercase().replace('_', ' '))
            append(' ')
            append((det.confidence * 100).toInt())
            append('%')
            if (det.headEstimated) append(" · head est")
        }
        canvas.drawText(tag, rect.left, (rect.top - 8f).coerceAtLeast(24f), textPaint)

        if (track.id == st.healthTrackId) {
            val reading = st.health
            val value = if (reading == null || !reading.hasValue) "—" else
                "${reading.summary()} (${reading.label})"
            textPaint.color = if (reading != null && reading.hasValue && !reading.ambiguous) colour else Color.LTGRAY
            textPaint.alpha = 220
            canvas.drawText("HP $value", rect.left, (rect.bottom + 26f).coerceAtMost(height - 6f), textPaint)
        }
    }
}
