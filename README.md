# Vehicle Detection Assistant

This project is a simple driver-assistance tool that detects vehicles, estimates distance, and identifies lane position using Python and computer vision. It was originally developed for Android using Buildozer and tested through Android Studio.

## Features

- Detects vehicles in front or behind the user
- Shows distance estimation with color-coded alerts
- Lane position detection (left / middle / right)
- Tracks vehicle movement to predict direction
- Works on Android using Buildozer
- Lightweight prototype (not fully optimized or highly accurate)

## How the System Works

The system uses a sequence of computer-vision steps:

1. **Object Detection**  
   YOLO-based detection is used to identify cars in the camera frame.

2. **Distance Estimation**  
   Bounding box size and relative position are used to estimate distance.  
   Color indicators:
   - Green → safe  
   - Yellow → caution  
   - Red → close

3. **Lane Detection**  
   Simple line detection + camera perspective are used to determine whether the user’s vehicle is left, right, or centered.

4. **Movement Tracking**  
   A lightweight tracker predicts whether vehicles are moving left or right based on frame-to-frame changes.

This is a prototype and not meant for real driving accuracy.

## Files Included

These are the main files used in the project:

- **main.py** — Main application script  
- **Detect_car_and_count.py** — Vehicle detection and counting logic  
- **tracker.py** — Tracking and lane movement logic  
- **DCAC.py** — Supporting detection functions  
- **car_overlay.png** — UI overlay graphic  
- **coco.txt** — Label names for detection  
- **buildozer.spec** — Configuration file for building the Android app

## How to Run on PC

1. Install dependencies:
   ```bash
   pip install -r requirements.txt

## Building for Android

This project was designed to run on Android using **Buildozer**.

### 1. Install Buildozer
```bash
pip install buildozer
sudo apt install buildozer

#Initialize build settings :

buildozer init
# A file named buildozer.spec will be created if it doesn't exist.

#Build the APK:

buildozer -v android debug
#This will generate an APK inside the bin/ folder.

#You can install it on your phone using:
adb install bin/*.apk

# Note: Building for Android takes time and requires several dependencies.


## Notes

This project is a prototype developed for learning and experimentation.  
It is not intended for real-world driving accuracy or safety use.

---

## License

This project is for educational purposes.
