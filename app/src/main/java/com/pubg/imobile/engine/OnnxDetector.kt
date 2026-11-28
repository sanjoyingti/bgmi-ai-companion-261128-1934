package com.pubg.imobile.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import com.pubg.imobile.model.Backend
import com.pubg.imobile.model.Detection
import com.pubg.imobile.model.DetClass
import com.pubg.imobile.model.NormProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * YOLO-family ONNX detector. Fixed square input, letterboxed with the scale kept so boxes map
 * back to real screen pixels. Runs on a worker thread only.
 */
class OnnxDetector {

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var inputName: String = ""
    private var outputName: String = ""
    private var loadedSize: Int = 640
    private var labelCount: Int = 80

    var backend: Backend = Backend.CPU
        private set

    /** Measured time of the letterbox + tensor fill of the last call, in milliseconds. */
    @Volatile
    var lastPreMs: Float = 0f
        private set

    /** Measured time of the raw session.run of the last call, in milliseconds. */
    @Volatile
    var lastInferMs: Float = 0f
        private set

    val isLoaded: Boolean get() = session != null

    fun load(bytes: ByteArray, inputSize: Int, labels: Int, preferred: Backend): Result<Backend> {
        close()
        loadedSize = inputSize.coerceAtLeast(64)
        labelCount = labels
        val order = if (preferred == Backend.NNAPI) listOf(Backend.NNAPI, Backend.CPU)
        else listOf(Backend.CPU)
        var lastError: Throwable? = null
        for (candidate in order) {
            try {
                val environment = OrtEnvironment.getEnvironment()
                val options = OrtSession.SessionOptions()
                options.setIntraOpNumThreads(2)
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                if (candidate == Backend.NNAPI) {
                    try {
                        options.addNnapi()
                    } catch (t: Throwable) {
                        options.setIntraOpNumThreads(2)
                    }
                }
                val created = environment.createSession(bytes, options)
                env = environment
                session = created
                inputName = created.inputNames.first()
                outputName = created.outputNames.first()
                backend = candidate
                return Result.success(candidate)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Could not load model"))
    }

    /**
     * @param region optional sub-rectangle of [source] to run on (the central upscaled pass).
     * Returns detections already mapped into full [source] pixel coordinates.
     */
    fun detect(
        source: Bitmap,
        region: Rect?,
        profile: NormProfile,
        classThresholds: FloatArray,
        nmsIou: Float,
        maxBoxes: Int = 30
    ): List<Detection> {
        lastPreMs = 0f
        lastInferMs = 0f
        val activeSession = session ?: return emptyList()
        val environment = env ?: return emptyList()

        val preStart = SystemClock.elapsedRealtime()

        val srcRect = region ?: Rect(0, 0, source.width, source.height)
        if (srcRect.width() <= 1 || srcRect.height() <= 1) return emptyList()

        val size = loadedSize
        val scale = minOf(size / srcRect.width().toFloat(), size / srcRect.height().toFloat())
        val drawW = srcRect.width() * scale
        val drawH = srcRect.height() * scale
        val padX = (size - drawW) / 2f
        val padY = (size - drawH) / 2f

        val canvasBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(source, srcRect, RectF(padX, padY, padX + drawW, padY + drawH), paint)

        val pixels = IntArray(size * size)
        canvasBitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        canvasBitmap.recycle()

        val buffer: FloatBuffer = ByteBuffer
            .allocateDirect(3 * size * size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()

        for (channel in 0 until 3) {
            buffer.position(channel * size * size)
            for (index in pixels.indices) {
                val c = pixels[index]
                val raw = when (channel) {
                    0 -> Color.red(c) / 255f
                    1 -> Color.green(c) / 255f
                    else -> Color.blue(c) / 255f
                }
                buffer.put(SceneAnalyzer.apply(raw, profile))
            }
        }
        buffer.rewind()

        lastPreMs = (SystemClock.elapsedRealtime() - preStart).toFloat()

        val inputShape = longArrayOf(1, 3, size.toLong(), size.toLong())
        val raw = ArrayList<Detection>(48)
        val inferStart = SystemClock.elapsedRealtime()

        OnnxTensor.createTensor(environment, buffer, inputShape).use { tensor ->
            activeSession.run(mapOf(inputName to tensor)).use { result ->
                lastInferMs = (SystemClock.elapsedRealtime() - inferStart).toFloat()
                val output = result.get(0) as? OnnxTensor ?: return emptyList()
                val value = output.value
                @Suppress("UNCHECKED_CAST")
                val batch = value as? Array<Array<FloatArray>> ?: return emptyList()
                val channels = batch[0]
                if (channels.size < 5) return emptyList()
                val hasObjectness = channels.size == labelCount + 5
                val classOffset = if (hasObjectness) 5 else 4
                val classCount = minOf(labelCount, channels.size - classOffset)
                val anchors = channels[0].size

                for (i in 0 until anchors) {
                    val objectness = if (hasObjectness) channels[4][i] else 1f
                    if (objectness < 0.05f) continue
                    var bestClass = -1
                    var bestScore = 0f
                    for (c in 0 until classCount) {
                        val score = channels[classOffset + c][i]
                        if (score > bestScore) {
                            bestScore = score
                            bestClass = c
                        }
                    }
                    if (bestClass < 0) continue
                    val finalScore = if (hasObjectness) bestScore * objectness else bestScore
                    val cls = classForIndex(bestClass)
                    val threshold = classThresholds.getOrElse(cls.ordinal) { 0.4f }
                    if (finalScore < threshold) continue

                    val cxModel = channels[0][i]
                    val cyModel = channels[1][i]
                    val wModel = channels[2][i]
                    val hModel = channels[3][i]

                    val left = ((cxModel - wModel / 2f) - padX) / scale + srcRect.left
                    val top = ((cyModel - hModel / 2f) - padY) / scale + srcRect.top
                    val right = ((cxModel + wModel / 2f) - padX) / scale + srcRect.left
                    val bottom = ((cyModel + hModel / 2f) - padY) / scale + srcRect.top

                    if (right - left < 4f || bottom - top < 6f) continue

                    val boxW = right - left
                    val headX = (left + right) / 2f
                    val headY = top + boxW * 0.11f

                    raw.add(
                        Detection(
                            left = left.coerceAtLeast(0f),
                            top = top.coerceAtLeast(0f),
                            right = right.coerceAtMost(source.width.toFloat()),
                            bottom = bottom.coerceAtMost(source.height.toFloat()),
                            confidence = finalScore,
                            cls = cls,
                            headX = headX,
                            headY = headY,
                            headEstimated = true,
                            visibility = ((finalScore - threshold) / 0.4f).coerceIn(0.15f, 1f)
                        )
                    )
                }
            }
        }

        val suppressed = suppress(raw, nmsIou)
        return if (suppressed.size > maxBoxes) suppressed.sortedByDescending { it.confidence }.take(maxBoxes) else suppressed
    }

    private fun classForIndex(index: Int): DetClass = when (index) {
        0 -> DetClass.PLAYER
        1 -> DetClass.BOT
        2 -> DetClass.BEAST
        3 -> DetClass.SNOW_PARTICLE
        else -> DetClass.PLAYER
    }

    private fun suppress(input: List<Detection>, iouThreshold: Float): List<Detection> {
        if (input.isEmpty()) return input
        val sorted = input.sortedByDescending { it.confidence }.toMutableList()
        val kept = ArrayList<Detection>(sorted.size)
        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            kept.add(best)
            val iterator = sorted.iterator()
            while (iterator.hasNext()) {
                val other = iterator.next()
                if (other.cls == best.cls && iou(best, other) > iouThreshold) {
                    iterator.remove()
                } else if (other.cls != best.cls && iou(best, other) > 0.75f) {
                    iterator.remove()
                }
            }
        }
        return kept
    }

    private fun iou(a: Detection, b: Detection): Float {
        val ix = maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left))
        val iy = maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
        val intersection = ix * iy
        val union = a.area + b.area - intersection
        return if (union <= 0f) 0f else intersection / union
    }

    fun close() {
        runCatching { session?.close() }
        session = null
    }
}
