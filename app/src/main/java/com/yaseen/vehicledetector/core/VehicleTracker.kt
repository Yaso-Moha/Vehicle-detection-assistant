package com.yaseen.vehicledetector.core

import android.graphics.RectF
import com.yaseen.vehicledetector.model.LaneZone
import com.yaseen.vehicledetector.model.MotionState
import com.yaseen.vehicledetector.model.ProximityLevel
import com.yaseen.vehicledetector.model.RawDetection
import com.yaseen.vehicledetector.model.TrackedVehicle
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Resolution-independent 1-to-1 centroid tracker with grace frames and per-vehicle motion state.
 * Fixes all three bugs from the legacy Python tracker:
 *  1) Normalized coordinates (0..1) so lane zones stay accurate across camera resolutions.
 *  2) Greedy 1-to-1 matching so two vehicles never claim the same ID in a frame.
 *  3) Per-vehicle history + grace frames so IDs don't flicker or cross-compare cars.
 */
class VehicleTracker(
    private val maxNormalizedDistance: Float = 0.22f,
    private val maxMissingFrames: Int = 6
) {
    private data class TrackMemory(
        val id: Int,
        var cx: Float,
        var cy: Float,
        var height: Float,
        var label: String,
        var missingFrames: Int = 0
    )

    private var nextId = 1
    private val activeTracks = mutableMapOf<Int, TrackMemory>()

    fun reset() {
        activeTracks.clear()
        nextId = 1
    }

    fun update(detections: List<RawDetection>): List<TrackedVehicle> {
        val usedTrackIds = mutableSetOf<Int>()
        val results = mutableListOf<TrackedVehicle>()

        // Build all candidate (detectionIdx, trackId, distance) pairs and match greedily 1-to-1
        data class Match(val detIdx: Int, val trackId: Int, val dist: Float)
        val candidates = mutableListOf<Match>()

        detections.forEachIndexed { idx, det ->
            val cx = det.box.centerX()
            val cy = det.box.centerY()
            activeTracks.values.forEach { mem ->
                val dist = hypot((cx - mem.cx).toDouble(), (cy - mem.cy).toDouble()).toFloat()
                if (dist <= maxNormalizedDistance) {
                    candidates.add(Match(idx, mem.id, dist))
                }
            }
        }
        candidates.sortBy { it.dist }

        val assignedDetToTrack = mutableMapOf<Int, Int>()
        for (c in candidates) {
            if (c.detIdx !in assignedDetToTrack && c.trackId !in usedTrackIds) {
                assignedDetToTrack[c.detIdx] = c.trackId
                usedTrackIds.add(c.trackId)
            }
        }

        // Age unmatched tracks and prune expired ones
        val toRemove = mutableListOf<Int>()
        for ((id, mem) in activeTracks) {
            if (id !in usedTrackIds) {
                mem.missingFrames++
                if (mem.missingFrames > maxMissingFrames) {
                    toRemove.add(id)
                }
            }
        }
        toRemove.forEach { activeTracks.remove(it) }

        // Emit tracked vehicles with per-vehicle motion, lane, and proximity
        detections.forEachIndexed { idx, det ->
            val cx = det.box.centerX()
            val cy = det.box.centerY()
            val h = det.box.height().coerceAtLeast(0.02f)

            val trackId = assignedDetToTrack[idx]
            val motion: MotionState
            val finalId: Int

            if (trackId != null) {
                val mem = activeTracks.getValue(trackId)
                val dx = abs(cx - mem.cx)
                val dh = h - mem.height
                motion = when {
                    dh > 0.012f -> MotionState.APPROACHING
                    dx > 0.015f || abs(dh) > 0.008f -> MotionState.MOVING
                    else -> MotionState.STOPPED
                }
                mem.cx = cx
                mem.cy = cy
                mem.height = h
                mem.label = det.label
                mem.missingFrames = 0
                finalId = trackId
            } else {
                finalId = nextId++
                activeTracks[finalId] = TrackMemory(
                    id = finalId,
                    cx = cx,
                    cy = cy,
                    height = h,
                    label = det.label,
                    missingFrames = 0
                )
                motion = MotionState.MOVING
            }

            val lane = when {
                cx < 0.35f -> LaneZone.LEFT
                cx > 0.65f -> LaneZone.RIGHT
                else -> LaneZone.CENTER
            }

            val proximity = when {
                h >= 0.30f -> ProximityLevel.CLOSE
                h >= 0.17f -> ProximityLevel.CAUTION
                else -> ProximityLevel.SAFE
            }

            // Approximate relative distance in meters from vertical box span
            val estMeters = (4.2f / h).roundToInt().coerceIn(3, 85)

            results.add(
                TrackedVehicle(
                    id = finalId,
                    box = RectF(det.box),
                    label = det.label,
                    confidence = det.confidence,
                    lane = lane,
                    proximity = proximity,
                    motion = motion,
                    estimatedMeters = estMeters
                )
            )
        }

        return results.sortedByDescending { it.box.height() }
    }
}
