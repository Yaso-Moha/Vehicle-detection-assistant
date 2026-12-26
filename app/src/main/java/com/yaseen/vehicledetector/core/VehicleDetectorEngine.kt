package com.yaseen.vehicledetector.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.yaseen.vehicledetector.model.RawDetection
import kotlin.system.measureTimeMillis

class VehicleDetectorEngine(context: Context) {

    private val vehicleLabels = setOf("car", "truck", "bus", "motorcycle")
    private val extendedLabels = setOf("car", "truck", "bus", "motorcycle", "bicycle", "person")

    private var detector: ObjectDetector? = null

    init {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("efficientdet_lite0.tflite")
            .build()

        val options = ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setScoreThreshold(0.22f)
            .setMaxResults(12)
            .build()

        detector = ObjectDetector.createFromOptions(context, options)
    }

    fun detectBitmap(
        bitmap: Bitmap,
        confidenceThreshold: Float,
        includePedestrians: Boolean
    ): Pair<List<RawDetection>, Long> {
        val activeDetector = detector ?: return emptyList<RawDetection>() to 0L
        val allowed = if (includePedestrians) extendedLabels else vehicleLabels
        val detections = mutableListOf<RawDetection>()

        val elapsedMs = measureTimeMillis {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val result = activeDetector.detect(mpImage)
            val w = bitmap.width.toFloat().coerceAtLeast(1f)
            val h = bitmap.height.toFloat().coerceAtLeast(1f)

            for (det in result.detections()) {
                val top = det.categories().firstOrNull() ?: continue
                val name = top.categoryName().lowercase()
                val score = top.score()
                if (name in allowed && score >= confidenceThreshold) {
                    val b = det.boundingBox()
                    val norm = RectF(
                        (b.left / w).coerceIn(0f, 1f),
                        (b.top / h).coerceIn(0f, 1f),
                        (b.right / w).coerceIn(0f, 1f),
                        (b.bottom / h).coerceIn(0f, 1f)
                    )
                    if (norm.width() > 0.02f && norm.height() > 0.02f) {
                        val displayName = when (name) {
                            "motorcycle" -> "Moto"
                            else -> name.replaceFirstChar { it.uppercase() }
                        }
                        detections.add(RawDetection(norm, displayName, score))
                    }
                }
            }
        }
        return detections to elapsedMs
    }

    fun detectImageProxy(
        imageProxy: ImageProxy,
        confidenceThreshold: Float,
        includePedestrians: Boolean
    ): Triple<List<RawDetection>, Long, Float> {
        val rawBitmap = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightBitmap = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { if (it !== rawBitmap) rawBitmap.recycle() }
        } else {
            rawBitmap
        }
        val aspect = uprightBitmap.width.toFloat() / uprightBitmap.height.toFloat().coerceAtLeast(1f)
        val (dets, ms) = detectBitmap(uprightBitmap, confidenceThreshold, includePedestrians)
        uprightBitmap.recycle()
        return Triple(dets, ms, aspect)
    }

    fun close() {
        detector?.close()
        detector = null
    }
}
