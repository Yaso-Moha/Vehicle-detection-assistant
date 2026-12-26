package com.yaseen.vehicledetector.model

import android.graphics.RectF

enum class LaneZone(val label: String, val shortLabel: String) {
    LEFT("Left Lane", "L"),
    CENTER("Center Lane", "C"),
    RIGHT("Right Lane", "R")
}

enum class ProximityLevel(val label: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    CLOSE("CLOSE")
}

enum class MotionState(val label: String) {
    APPROACHING("Approaching"),
    MOVING("Moving"),
    STOPPED("Steady")
}

data class RawDetection(
    val box: RectF, // Normalized 0f..1f
    val label: String,
    val confidence: Float
)

data class TrackedVehicle(
    val id: Int,
    val box: RectF, // Normalized 0f..1f
    val label: String,
    val confidence: Float,
    val lane: LaneZone,
    val proximity: ProximityLevel,
    val motion: MotionState,
    val estimatedMeters: Int
)

data class DetectionUiState(
    val vehicles: List<TrackedVehicle> = emptyList(),
    val fps: Int = 0,
    val inferenceMs: Long = 0L,
    val isPaused: Boolean = false,
    val isDemoMode: Boolean = false,
    val isTorchOn: Boolean = false,
    val showLaneGuides: Boolean = true,
    val includePedestrians: Boolean = false,
    val confidenceThreshold: Float = 0.38f,
    val frameAspectRatio: Float = 9f / 16f
) {
    val highestAlert: ProximityLevel
        get() = when {
            vehicles.any { it.proximity == ProximityLevel.CLOSE } -> ProximityLevel.CLOSE
            vehicles.any { it.proximity == ProximityLevel.CAUTION } -> ProximityLevel.CAUTION
            else -> ProximityLevel.SAFE
        }

    val closestVehicle: TrackedVehicle?
        get() = vehicles.minByOrNull { it.estimatedMeters }
}
