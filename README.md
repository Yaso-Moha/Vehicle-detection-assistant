# DriveSense AI — Vehicle Detection Assistant (Android v2.0)

Real-time, offline **on-device vehicle detection, lane awareness, and proximity alert** app for Android, built with **Kotlin, Jetpack Compose, CameraX, and MediaPipe Tasks Vision (EfficientDet-Lite0 TFLite)**.

> **v2.0 Rewrite:** Completely rebuilt from the original Python/Kivy prototype into a native Android ADAS application with a Material 3 Dark Cockpit HUD, fixed 1-to-1 centroid tracking, normalized lane zones, and real-time on-device inference with no server required.

## Key Features
- **On-Device AI Detection:** Runs Google MediaPipe `ObjectDetector` (`efficientdet_lite0.tflite`) locally on Android to detect cars, trucks, buses, and motorcycles (with an optional toggle for pedestrians and bicycles).
- **1-to-1 Multi-Vehicle Tracker (`VehicleTracker.kt`):** Resolution-independent normalized coordinates (`0..1`), greedy 1-to-1 centroid matching, grace frames to prevent flickering IDs, and per-vehicle motion classification (`Approaching`, `Moving`, `Steady`).
- **Lane & Proximity HUD (`OverlayCanvas.kt`):** Perspective road lane guides (`Left`, `Center`, `Right`), corner-bracket targeting reticles color-coded by distance (`SAFE`, `CAUTION`, `CLOSE`), relative distance estimates, and a dynamic top proximity alert banner.
- **Automotive Dark Cockpit UI (`CameraScreen.kt`):** Live `FPS` and inference latency (`ms`) telemetry, vehicle count & priority lane cards, hardware flashlight/torch toggle, confidence threshold slider, and a **Built-in Road Demo Mode** that runs the real TFLite model on a bundled daytime highway scene for indoor testing.

## Tech Stack
- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Camera Pipeline:** AndroidX CameraX (`Preview`, `ImageAnalysis`, RGBA_8888 backpressure strategy)
- **On-Device ML:** MediaPipe Tasks Vision (`0.10.14`) + `efficientdet_lite0.tflite` (float16)
- **Min / Target SDK:** Android 8.0 (API 26) – Android 14 (API 34)

## Project Structure
```text
app/src/main/
├── assets/
│   ├── efficientdet_lite0.tflite   # On-device COCO object detection model
│   └── road_demo.jpg               # Daytime highway frame for Road Demo Mode
├── java/com/yaseen/vehicledetector/
│   ├── MainActivity.kt             # Edge-to-edge host + runtime CAMERA permission
│   ├── model/DetectedVehicle.kt    # TrackedVehicle, LaneZone, ProximityLevel, UI state
│   ├── core/
│   │   ├── VehicleDetectorEngine.kt # MediaPipe TFLite wrapper & rotation handling
│   │   └── VehicleTracker.kt        # 1-to-1 centroid tracker with grace frames
│   └── ui/
│       ├── CameraScreen.kt         # CameraX preview, HUD, control dock & settings sheet
│       ├── OverlayCanvas.kt        # Corner-bracket bounding boxes & lane guide canvas
│       └── theme/Theme.kt          # Dark Cockpit color palette
└── res/                            # Adaptive vector launcher icon & resources
```

## Build & Install
1. Open the project in **Android Studio** (or build via Gradle CLI with JDK 17 + Android SDK 34):
   ```bash
   gradle assembleDebug
   ```
2. Install the generated APK (`app/build/outputs/apk/debug/app-debug.apk`) on an Android device:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. Grant **Camera** permission on first launch (or tap **Road Demo** in the bottom dock to test on the bundled highway scene).

## Author
**Yaseen Sharif** — AI & Software Engineer  
- GitHub: [github.com/Yaso-Moha](https://github.com/Yaso-Moha)
- LinkedIn: [linkedin.com/in/yaseen-sharif-aba6b339b](https://www.linkedin.com/in/yaseen-sharif-aba6b339b)
