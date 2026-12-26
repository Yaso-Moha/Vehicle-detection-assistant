package com.yaseen.vehicledetector.ui

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.yaseen.vehicledetector.model.ProximityLevel
import com.yaseen.vehicledetector.model.TrackedVehicle
import com.yaseen.vehicledetector.ui.theme.CockpitColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun DetectionOverlayCanvas(
    vehicles: List<TrackedVehicle>,
    frameAspectRatio: Float,
    showLaneGuides: Boolean,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.White.toArgb()
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val badgeBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }
    val textBounds = remember { Rect() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val canvasW = size.width
        val canvasH = size.height
        val canvasAspect = canvasW / canvasH.coerceAtLeast(1f)

        // Compute ContentScale.Crop (FILL_CENTER) transform from normalized image coords -> canvas
        val scaleX: Float
        val scaleY: Float
        val offsetX: Float
        val offsetY: Float
        if (frameAspectRatio > canvasAspect) {
            scaleY = canvasH
            scaleX = canvasH * frameAspectRatio
            offsetX = (canvasW - scaleX) / 2f
            offsetY = 0f
        } else {
            scaleX = canvasW
            scaleY = canvasW / frameAspectRatio.coerceAtLeast(0.1f)
            offsetX = 0f
            offsetY = (canvasH - scaleY) / 2f
        }

        // Subtle perspective ADAS lane guide lines
        if (showLaneGuides) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
            val laneColor = CockpitColors.CyanTelemetry.copy(alpha = 0.24f)
            val horizonY = canvasH * 0.44f
            val bottomY = canvasH * 0.84f

            drawLine(
                color = laneColor,
                start = Offset(canvasW * 0.38f, horizonY),
                end = Offset(canvasW * 0.12f, bottomY),
                strokeWidth = 2.5f,
                pathEffect = dashEffect
            )
            drawLine(
                color = laneColor,
                start = Offset(canvasW * 0.62f, horizonY),
                end = Offset(canvasW * 0.88f, bottomY),
                strokeWidth = 2.5f,
                pathEffect = dashEffect
            )
        }

        for (v in vehicles) {
            val left = (offsetX + v.box.left * scaleX).coerceIn(8f, canvasW - 8f)
            val top = (offsetY + v.box.top * scaleY).coerceIn(8f, canvasH - 8f)
            val right = (offsetX + v.box.right * scaleX).coerceIn(8f, canvasW - 8f)
            val bottom = (offsetY + v.box.bottom * scaleY).coerceIn(8f, canvasH - 8f)
            val boxW = (right - left).coerceAtLeast(20f)
            val boxH = (bottom - top).coerceAtLeast(20f)

            val accent = when (v.proximity) {
                ProximityLevel.CLOSE -> CockpitColors.DangerRed
                ProximityLevel.CAUTION -> CockpitColors.CautionAmber
                ProximityLevel.SAFE -> CockpitColors.SafeGreen
            }

            // Soft tinted interior fill
            drawRoundRect(
                color = accent.copy(alpha = 0.11f),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(14f, 14f)
            )

            // Thin subtle full outline
            drawRoundRect(
                color = accent.copy(alpha = 0.42f),
                topLeft = Offset(left, top),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 2f)
            )

            // Crisp corner targeting brackets
            val cornerLen = min(32f, min(boxW, boxH) * 0.28f)
            val strokeW = 6f
            // Top-left
            drawLine(accent, Offset(left, top + cornerLen), Offset(left, top), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
            // Top-right
            drawLine(accent, Offset(right - cornerLen, top), Offset(right, top), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
            // Bottom-left
            drawLine(accent, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
            // Bottom-right
            drawLine(accent, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeW, StrokeCap.Round)

            // Floating HUD badge above bounding box
            val confPct = (v.confidence * 100).roundToInt()
            val badgeText = "#${v.id} ${v.label} · ~${v.estimatedMeters}m · ${v.lane.shortLabel} · $confPct%"
            labelPaint.getTextBounds(badgeText, 0, badgeText.length, textBounds)
            val padH = 16f
            val padV = 10f
            val badgeW = textBounds.width() + padH * 2
            val badgeH = textBounds.height() + padV * 2
            val badgeLeft = left.coerceIn(12f, max(12f, canvasW - badgeW - 12f))
            val badgeTop = if (top - badgeH - 10f > 120f) top - badgeH - 10f else top + 10f

            drawContext.canvas.nativeCanvas.apply {
                badgeBgPaint.color = Color(0xE00A1120).toArgb()
                drawRoundRect(
                    badgeLeft,
                    badgeTop,
                    badgeLeft + badgeW,
                    badgeTop + badgeH,
                    14f,
                    14f,
                    badgeBgPaint
                )
                // Left colored status strip inside badge
                badgeBgPaint.color = accent.toArgb()
                drawRoundRect(
                    badgeLeft,
                    badgeTop,
                    badgeLeft + 8f,
                    badgeTop + badgeH,
                    14f,
                    14f,
                    badgeBgPaint
                )
                drawText(
                    badgeText,
                    badgeLeft + padH + 4f,
                    badgeTop + badgeH - padV - 2f,
                    labelPaint
                )
            }
        }
    }
}
