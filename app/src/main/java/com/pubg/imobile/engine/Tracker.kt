package com.pubg.imobile.engine

import com.pubg.imobile.model.DetClass
import com.pubg.imobile.model.Detection
import com.pubg.imobile.model.Track
import kotlin.math.hypot

/**
 * Multi-object tracker. IoU plus centre distance assignment, temporal consistency,
 * and one self-identification seed from the lower-centre prior.
 */
class Tracker {

    private val tracks = ArrayList<Track>()
    private var nextId = 1
    private var selfId: Int? = null
    private var selfMissedFrames = 0

    fun selfTrackId(): Int? = selfId

    fun reset() {
        tracks.clear()
        selfId = null
        selfMissedFrames = 0
        nextId = 1
    }

    fun update(detections: List<Detection>, frameWidth: Float, frameHeight: Float): List<Track> {
        val diagonal = hypot(frameWidth, frameHeight).coerceAtLeast(1f)
        val maxCentreDistance = diagonal * 0.16f
        val usedDetections = BooleanArray(detections.size)
        val next = ArrayList<Track>(detections.size)

        for (track in tracks) {
            var bestIndex = -1
            var bestScore = 0f
            for (index in detections.indices) {
                if (usedDetections[index]) continue
                val det = detections[index]
                if (det.cls != track.det.cls) continue
                val overlap = iou(track.det, det)
                val distance = hypot(det.cx - track.det.cx, det.cy - track.det.cy)
                if (overlap < 0.15f && distance > maxCentreDistance) continue
                val score = overlap * 2f + (1f - (distance / maxCentreDistance).coerceIn(0f, 1f))
                if (score > bestScore) {
                    bestScore = score
                    bestIndex = index
                }
            }
            if (bestIndex >= 0) {
                usedDetections[bestIndex] = true
                val det = detections[bestIndex]
                next.add(track.copy(det = det, ageFrames = track.ageFrames + 1))
            }
        }

        for (index in detections.indices) {
            if (usedDetections[index]) continue
            val det = detections[index]
            next.add(Track(id = nextId++, det = det, isSelf = false, ageFrames = 1))
        }

        tracks.clear()
        tracks.addAll(next)

        resolveSelf(frameWidth, frameHeight)
        return tracks.sortedByDescending { it.det.confidence }
    }

    private fun resolveSelf(frameWidth: Float, frameHeight: Float) {
        val currentSelf = tracks.firstOrNull { it.id == selfId }
        if (currentSelf != null) {
            selfMissedFrames = 0
            if (!currentSelf.isSelf) {
                val index = tracks.indexOf(currentSelf)
                tracks[index] = currentSelf.copy(isSelf = true)
            }
            return
        }
        if (selfId != null) {
            selfMissedFrames++
            if (selfMissedFrames < 45) return
            selfId = null
        }
        val priorX = frameWidth * 0.5f
        val priorY = frameHeight * 0.78f
        val candidate = tracks
            .filter { it.det.cls == DetClass.PLAYER || it.det.cls == DetClass.BOT }
            .minByOrNull { hypot(it.det.cx - priorX, it.det.cy - priorY) }
            ?: return
        val distance = hypot(candidate.det.cx - priorX, candidate.det.cy - priorY)
        if (distance > frameHeight * 0.34f) return
        selfId = candidate.id
        val index = tracks.indexOf(candidate)
        tracks[index] = candidate.copy(isSelf = true)
    }

    private fun iou(a: Detection, b: Detection): Float {
        val ix = maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left))
        val iy = maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
        val intersection = ix * iy
        val union = a.area + b.area - intersection
        return if (union <= 0f) 0f else intersection / union
    }
}
