# 🚗 Vehicle Detection Assistant

<div align="center">

[![Python](https://img.shields.io/badge/Python-3.9+-3776ab?logo=python)](https://www.python.org/)
[![OpenCV](https://img.shields.io/badge/OpenCV-4.x-5c3ee8?logo=opencv)](https://opencv.org/)
[![YOLO](https://img.shields.io/badge/YOLO-Ultralytics-00b894?logo=yolo)](https://docs.ultralytics.com/)
[![Kivy](https://img.shields.io/badge/Kivy-Android-6854e2?logo=kivy)](https://kivy.org/)
[![Platform](https://img.shields.io/badge/Platform-Android-34a853?logo=android)](https://buildozer.readthedocs.io/)

**A computer-vision driver-assistance prototype** — real-time vehicle detection, distance estimation, lane awareness, and movement tracking. Built in Python and deployable as an Android APK via Buildozer.

> ⚠️ **This is a prototype for learning and experimentation. Not intended for real-world driving accuracy or safety-critical use.**

</div>

---

## ✨ Features

| Feature | Description |
|---------|-------------|
| 🚙 **Vehicle Detection** | YOLO-based object detection identifies cars and other vehicles in the camera feed using COCO class labels |
| 📏 **Distance Estimation** | Estimates relative distance based on bounding box size and position — color-coded alerts (🟢 green = safe, 🟡 yellow = caution, 🔴 red = too close) |
| 🛣️ **Lane Position Detection** | Determines whether the user's vehicle is in the left, middle, or right lane based on camera perspective and detected lane lines |
| 📍 **Movement Tracking** | Lightweight centroid-based multi-object tracker predicts vehicle movement direction across frames |
| 📱 **Android Deployment** | Fully configured for Android APK builds using Buildozer and Kivy |
| 🎨 **UI Overlay** | Custom graphical overlay (`car_overlay.png`) provides a driver-assistance HUD experience |

---

## 🏗️ Architecture

```
┌─────────────────────────────────────┐
│          Kivy App (main.py)         │
│     Android camera feed + UI        │
└─────────────────┬───────────────────┘
                  │ Frame
                  ▼
┌─────────────────────────────────────┐
│   Detect_car_and_count.py / DCAC.py │
│                                     │
│  ┌──────────┐  ┌──────────────────┐ │
│  │  YOLO    │  │  Lane Detection  │ │
│  │ (COCO)   │  │  (Hough/Line)    │ │
│  └────┬─────┘  └────────┬─────────┘ │
│       │                 │           │
│  ┌────▼─────────────────▼─────────┐ │
│  │      Overlay & Alert System     │ │
│  │   Distance colors + lane HUD   │ │
│  └────────────────────────────────┘ │
└─────────────────┬───────────────────┘
                  │ Bounding boxes
                  ▼
┌─────────────────────────────────────┐
│          tracker.py                  │
│   Centroid-based multi-object       │
│   tracking + direction prediction   │
└─────────────────────────────────────┘
```

---

## 🚀 Getting Started

### Prerequisites

- **Python 3.9+**
- **Webcam** or **Android device** (for mobile deployment)
- Git

### 1. Clone the repository

```bash
git clone https://github.com/Yaso-Moha/Vehicle-detection-assistant.git
cd Vehicle-detection-assistant
```

### 2. Install dependencies

```bash
pip install -r requirements.txt
```

This installs OpenCV, Ultralytics YOLO, NumPy, Matplotlib, scikit-image, filterpy, Kivy, and related packages.

### 3. Run on PC

```bash
python main.py
```

> Note: YOLO model weights will be automatically downloaded on first run.

---

## 📱 Building for Android

This project uses **Buildozer** to package the Python app as an Android APK.

### 1. Install Buildozer

```bash
pip install buildozer
sudo apt install buildozer  # Linux dependency
```

### 2. Initialize Buildozer (if `buildozer.spec` doesn't exist)

```bash
buildozer init
```

A `buildozer.spec` file is already included in this repo — no need to reinitialize.

### 3. Build the APK

```bash
buildozer -v android debug
```

This generates an APK inside the `bin/` folder.

### 4. Install on your Android device

```bash
adb install bin/*.apk
```

> **Note:** Building for Android requires significant dependencies (Android SDK, NDK, etc.) and may take 15-30 minutes on first build.

---

## 📁 Project Contents

| File | Description |
|------|-------------|
| `main.py` | Kivy-based Android app entry point — manages camera, UI, and detection pipeline |
| `Detect_car_and_count.py` | Core detection logic — YOLO inference, distance estimation, lane detection, and color-coded alerts |
| `DCAC.py` | Mirror/supporting module of `Detect_car_and_count.py` — provides extended detection features |
| `tracker.py` | Lightweight centroid-based multi-object tracker — tracks vehicle movements across frames |
| `coco.txt` | COCO dataset class labels (80 classes) used by YOLO for object identification |
| `car_overlay.png` | Custom UI overlay graphic rendered as a HUD on the camera feed |
| `buildozer.spec` | Buildozer configuration file — defines Android permissions, requirements, and packaging settings |
| `requirements.txt` | Python package dependencies |
| `file.gitignore` | Git ignore rules for build artifacts and virtual environments |

---

## 🛠️ Tech Stack

| Layer | Technology |
|-------|-----------|
| **Object Detection** | YOLO (via Ultralytics), COCO pre-trained weights |
| **Computer Vision** | OpenCV 4.x — image processing, line detection, bounding boxes |
| **Tracking** | Centroid-based tracking with Euclidean distance matching |
| **UI Framework** | Kivy — cross-platform Python GUI (compiled to Android) |
| **Packaging** | Buildozer — Python-to-Android APK builder |
| **Math & Filtering** | NumPy, filterpy (Kalman filtering), scikit-image |

---

## 🔍 How It Works

### 1. Object Detection
YOLO (You Only Look Once) processes each camera frame and identifies vehicles using the COCO dataset class labels (`car`, `truck`, `bus`, `motorcycle`).

### 2. Distance Estimation
The bounding box size and its vertical position in the frame are used to approximate distance:
- Larger boxes + lower position → **close** (🔴 red alert)
- Medium boxes + mid position → **caution** (🟡 yellow alert)
- Smaller boxes + higher position → **safe** (🟢 green)

### 3. Lane Detection
Simple Hough line detection and camera perspective analysis determine whether the ego-vehicle is positioned:
- **Left lane**
- **Middle lane** (centered)
- **Right lane**

### 4. Movement Tracking
`tracker.py` assigns a unique ID to each detected vehicle and tracks its centroid across consecutive frames to predict the direction of movement (left/right/approaching).

---

## ⚠️ Disclaimer

This is a **prototype** developed for educational purposes and experimentation with computer vision. It is **not** intended for real-world driving, safety-critical applications, or production use. Detection accuracy is not guaranteed and depends heavily on lighting conditions, camera quality, and scene complexity.

---

## 📜 License

This project is provided for **educational purposes**.

---

<div align="center">
Made with ❤️ by <a href="https://github.com/Yaso-Moha">Yaso-Moha</a>
</div>