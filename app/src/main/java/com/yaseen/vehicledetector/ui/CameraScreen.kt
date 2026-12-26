package com.yaseen.vehicledetector.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.yaseen.vehicledetector.core.VehicleDetectorEngine
import com.yaseen.vehicledetector.core.VehicleTracker
import com.yaseen.vehicledetector.model.DetectionUiState
import com.yaseen.vehicledetector.model.ProximityLevel
import com.yaseen.vehicledetector.ui.theme.CockpitColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraHudScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val detector = remember { VehicleDetectorEngine(context) }
    val tracker = remember { VehicleTracker() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    var uiState by remember { mutableStateOf(DetectionUiState()) }
    var showSettings by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val demoBitmap: Bitmap? = remember {
        runCatching {
            context.assets.open("road_demo.jpg").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    // Keep latest mutable settings readable from analyzer thread
    val stateRef = remember { mutableStateOf(uiState) }
    LaunchedEffect(uiState) { stateRef.value = uiState }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
            detector.close()
        }
    }

    // Toggle hardware torch when in live mode
    LaunchedEffect(uiState.isTorchOn, uiState.isDemoMode, boundCamera) {
        val cam = boundCamera
        if (cam != null && cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(uiState.isTorchOn && !uiState.isDemoMode)
        }
    }

    // Run REAL on-device TFLite inference on the Riyadh highway demo image when Demo Mode is active
    LaunchedEffect(uiState.isDemoMode, uiState.confidenceThreshold, uiState.includePedestrians, uiState.isPaused) {
        if (!uiState.isDemoMode || demoBitmap == null) return@LaunchedEffect
        tracker.reset()
        val aspect = demoBitmap.width.toFloat() / demoBitmap.height.toFloat().coerceAtLeast(1f)
        while (isActive) {
            if (!stateRef.value.isPaused) {
                val (raw, ms) = withContext(Dispatchers.Default) {
                    detector.detectBitmap(
                        demoBitmap,
                        stateRef.value.confidenceThreshold,
                        stateRef.value.includePedestrians
                    )
                }
                val tracked = tracker.update(raw)
                val estFps = if (ms > 0) (1000L / ms.coerceAtLeast(33L)).toInt().coerceIn(1, 30) else 30
                uiState = uiState.copy(
                    vehicles = tracked,
                    inferenceMs = ms,
                    fps = estFps,
                    frameAspectRatio = aspect
                )
            }
            delay(500L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CockpitColors.Obsidian)
    ) {
        if (uiState.isDemoMode && demoBitmap != null) {
            Image(
                bitmap = demoBitmap.asImageBitmap(),
                contentDescription = "Road Demo View",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LiveCameraPreview(
                lifecycleOwner = lifecycleOwner,
                executor = analysisExecutor,
                onCameraReady = { boundCamera = it },
                onAnalyzeFrame = { imageProxy ->
                    try {
                        val cur = stateRef.value
                        if (!cur.isPaused && !cur.isDemoMode) {
                            val (raw, ms, aspect) = detector.detectImageProxy(
                                imageProxy,
                                cur.confidenceThreshold,
                                cur.includePedestrians
                            )
                            val tracked = tracker.update(raw)
                            val fpsVal = if (ms > 0) (1000L / ms.coerceAtLeast(33L)).toInt().coerceIn(1, 30) else 30
                            uiState = uiState.copy(
                                vehicles = tracked,
                                inferenceMs = ms,
                                fps = fpsVal,
                                frameAspectRatio = aspect
                            )
                        }
                    } finally {
                        imageProxy.close()
                    }
                }
            )
        }

        // Real-time bounding boxes & lane HUD canvas
        DetectionOverlayCanvas(
            vehicles = uiState.vehicles,
            frameAspectRatio = uiState.frameAspectRatio,
            showLaneGuides = uiState.showLaneGuides,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle top & bottom gradient scrims for crisp readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD9050912), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xE6050912))
                    )
                )
        )

        // TOP HUD: Brand + Telemetry + Proximity Alert Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brand Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CockpitColors.GlassSurface)
                        .border(1.dp, CockpitColors.GlassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dotColor = when {
                        uiState.isPaused -> CockpitColors.CautionAmber
                        uiState.isDemoMode -> CockpitColors.CyanTelemetry
                        else -> CockpitColors.SafeGreen
                    }
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "DriveSense AI",
                        color = CockpitColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            uiState.isPaused -> "PAUSED"
                            uiState.isDemoMode -> "DEMO"
                            else -> "LIVE"
                        },
                        color = dotColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Telemetry Pill (FPS & Latency)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CockpitColors.GlassSurface)
                        .border(1.dp, CockpitColors.GlassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${uiState.fps} FPS",
                        color = CockpitColors.CyanTelemetry,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "·",
                        color = CockpitColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${uiState.inferenceMs} ms",
                        color = CockpitColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Dynamic Proximity Alert Banner
            ProximityBanner(uiState = uiState)
        }

        // BOTTOM HUD: 3 Live Metric Cards + Glass Control Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricGlassCard(
                    title = "VEHICLES",
                    value = uiState.vehicles.size.toString(),
                    accent = CockpitColors.CyanTelemetry,
                    modifier = Modifier.weight(1f)
                )
                val closest = uiState.closestVehicle
                MetricGlassCard(
                    title = "CLOSEST",
                    value = closest?.let { "~${it.estimatedMeters}m" } ?: "CLEAR",
                    accent = when (uiState.highestAlert) {
                        ProximityLevel.CLOSE -> CockpitColors.DangerRed
                        ProximityLevel.CAUTION -> CockpitColors.CautionAmber
                        ProximityLevel.SAFE -> CockpitColors.SafeGreen
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricGlassCard(
                    title = "PRIORITY LANE",
                    value = closest?.lane?.shortLabel?.let {
                        when (it) {
                            "L" -> "LEFT"
                            "R" -> "RIGHT"
                            else -> "CENTER"
                        }
                    } ?: "CLEAR",
                    accent = CockpitColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Bottom Control Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CockpitColors.GlassCard)
                    .border(1.dp, CockpitColors.GlassBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockAction(
                    icon = if (uiState.isDemoMode) Icons.Rounded.Videocam else Icons.Rounded.DirectionsCar,
                    label = if (uiState.isDemoMode) "Live Cam" else "Road Demo",
                    active = uiState.isDemoMode,
                    onClick = {
                        tracker.reset()
                        uiState = uiState.copy(
                            isDemoMode = !uiState.isDemoMode,
                            vehicles = emptyList()
                        )
                    }
                )
                DockAction(
                    icon = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    label = if (uiState.isPaused) "Resume" else "Pause",
                    active = !uiState.isPaused,
                    primary = true,
                    onClick = { uiState = uiState.copy(isPaused = !uiState.isPaused) }
                )
                DockAction(
                    icon = if (uiState.isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    label = "Torch",
                    active = uiState.isTorchOn,
                    onClick = { uiState = uiState.copy(isTorchOn = !uiState.isTorchOn) }
                )
                DockAction(
                    icon = Icons.Rounded.Tune,
                    label = "Settings",
                    active = showSettings,
                    onClick = { showSettings = true }
                )
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF0E1628),
            contentColor = CockpitColors.TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Detection Controls",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CockpitColors.TextPrimary
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Confidence Threshold", color = CockpitColors.TextSecondary, fontSize = 14.sp)
                        Text(
                            "${(uiState.confidenceThreshold * 100).roundToInt()}%",
                            color = CockpitColors.CyanTelemetry,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Slider(
                        value = uiState.confidenceThreshold,
                        onValueChange = { uiState = uiState.copy(confidenceThreshold = it) },
                        valueRange = 0.25f..0.75f,
                        colors = SliderDefaults.colors(
                            thumbColor = CockpitColors.CyanTelemetry,
                            activeTrackColor = CockpitColors.CyanTelemetry
                        )
                    )
                }

                SettingSwitchRow(
                    title = "Show Lane Guides",
                    subtitle = "Display perspective Left / Center / Right road zones",
                    checked = uiState.showLaneGuides,
                    onCheckedChange = { uiState = uiState.copy(showLaneGuides = it) }
                )

                SettingSwitchRow(
                    title = "Detect Pedestrians & Bikes",
                    subtitle = "Expand beyond cars, trucks, buses, and motorcycles",
                    checked = uiState.includePedestrians,
                    onCheckedChange = { uiState = uiState.copy(includePedestrians = it) }
                )

                Button(
                    onClick = {
                        tracker.reset()
                        showSettings = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CockpitColors.NavyAccent)
                ) {
                    Text("Reset Track IDs", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ProximityBanner(uiState: DetectionUiState) {
    val alert = uiState.highestAlert
    val targetColor = when (alert) {
        ProximityLevel.CLOSE -> CockpitColors.DangerRed
        ProximityLevel.CAUTION -> CockpitColors.CautionAmber
        ProximityLevel.SAFE -> CockpitColors.SafeGreen
    }
    val animColor by animateColorAsState(targetValue = targetColor, label = "alertColor")

    val headline = when (alert) {
        ProximityLevel.CLOSE -> "CLOSE VEHICLE AHEAD"
        ProximityLevel.CAUTION -> "VEHICLE IN CAUTION ZONE"
        ProximityLevel.SAFE -> if (uiState.vehicles.isEmpty()) "ROAD SCANNING · PATH CLEAR" else "SAFE FOLLOWING DISTANCE"
    }
    val detail = uiState.closestVehicle?.let {
        "${it.label} #${it.id} · ${it.lane.label} · ~${it.estimatedMeters}m · ${it.motion.label}"
    } ?: "On-device TFLite · EfficientDet-Lite0 active"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CockpitColors.GlassCard)
            .border(1.dp, animColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(animColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (alert) {
                    ProximityLevel.CLOSE -> Icons.Rounded.Warning
                    ProximityLevel.CAUTION -> Icons.Rounded.Visibility
                    ProximityLevel.SAFE -> Icons.Rounded.VerifiedUser
                },
                contentDescription = null,
                tint = animColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = headline,
                color = animColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = detail,
                color = CockpitColors.TextPrimary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun MetricGlassCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CockpitColors.GlassCard)
            .border(1.dp, CockpitColors.GlassBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = CockpitColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = accent,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DockAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(if (primary) 50.dp else 42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        primary -> CockpitColors.CyanTelemetry
                        active -> CockpitColors.NavyAccent
                        else -> Color(0xFF1A253D)
                    }
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (primary) Color(0xFF04101B) else Color.White,
                modifier = Modifier.size(if (primary) 26.dp else 21.dp)
            )
        }
        Text(
            text = label,
            color = if (active || primary) CockpitColors.TextPrimary else CockpitColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = CockpitColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = CockpitColors.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = CockpitColors.CyanTelemetry)
        )
    }
}

@Composable
private fun LiveCameraPreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    executor: java.util.concurrent.ExecutorService,
    onCameraReady: (Camera) -> Unit,
    onAnalyzeFrame: (androidx.camera.core.ImageProxy) -> Unit
) {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(executor, onAnalyzeFrame)
                    }

                runCatching {
                    cameraProvider.unbindAll()
                    val cam = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                    onCameraReady(cam)
                }
            }, ContextCompat.getMainExecutor(context))
            previewView
        }
    )
}
