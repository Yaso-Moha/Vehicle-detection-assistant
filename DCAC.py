import cv2
import pandas as pd
import numpy as np
from ultralytics import YOLO
from tracker import *
import time


def build(update_frame_callback=None, stop_flag=None):  # Added stop_flag for external control
    # Load YOLO model with the largest variant for maximum accuracy
    model = YOLO('yolov8n.pt')  # Using yolov8x.pt for better accuracy
    model.conf = 0.4  # Confidence threshold for accuracy
    model.iou = 0.5   # NMS threshold for reducing overlapping boxes

    # Load class names
    with open("coco.txt", "r") as f:
        class_list = f.read().splitlines()

    # --- Choose Input Source ---
    # Uncomment one of the following lines to select the input source:
    # Use a video file
    # cap = cv2.VideoCapture(r'C:\Users\Flyin\OneDrive\Desktop\vid2.mp4')

    # Use webcam (default webcam is 0; change to 1, 2, etc., for other cameras)
    cap = cv2.VideoCapture(0)  # Uncomment this line to use the webcam

    # Check if the video source is available
    if not cap.isOpened():
        print("Error: Could not open video source.")
        exit()

    # Optional: Set webcam resolution (if using webcam)
    # cap.set(cv2.CAP_PROP_FRAME_WIDTH, 640)
    # cap.set(cv2.CAP_PROP_FRAME_HEIGHT, 480)

    tracker = Tracker()
    frame_width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))

    # Define constants and variables
    left_boundary = frame_width // 3
    right_boundary = 2 * (frame_width // 3)
    buffer_size = 50  # Small buffer to improve side detection accuracy

    # Initialize variables for speed calculation
    prev_positions = {}  # Store the previous positions of detected vehicles
    prev_time = time.time()  # Initial time for speed calculation

    # Frame skipping setup (to make the process faster)
    frame_skip = 1  # Process every 1st frame; adjust for smoothness/performance tradeoff
    frame_count = 0

    # Variables for road line drawing
    previous_vehicle_center_x = None
    line_length = 100  # Define how far in front of the vehicle you want to draw the line (in pixels)
    road_line_position = None  # Variable to store the line's current position
    line_color = (255, 0, 0)  # Default to blue (moving)
    line_drawn = False  # Flag to ensure only one line is drawn per frame

    while True:
        # Check if the stop signal is set
        if stop_flag and stop_flag.is_set():
            print("Stop signal received. Exiting detection loop.")
            break

        ret, frame = cap.read()
        if not ret:
            print("End of video stream or failed to capture frame.")
            break

        frame_count += 1
        if frame_count % frame_skip != 0:
            continue  # Skip frames to improve performance

        # Resize the frame (optional, can be reduced for better performance)
        frame = cv2.resize(frame, (640, 360))

        # Model inference and vehicle detection
        results = model.predict(frame)
        a = results[0].boxes.data
        px = pd.DataFrame(a).astype("float")
        detections = []
        vehicle_count = 0  # Resets for each frame

        # Current time
        current_time = time.time()

        for index, row in px.iterrows():
            x1, y1, x2, y2 = int(row[0]), int(row[1]), int(row[2]), int(row[3])
            d = int(row[5])
            confidence = row[4]
            if confidence > model.conf:
                c = class_list[d]
                if 'car' in c or 'truck' in c or 'motorcycle' in c or 'bus' in c:
                    detections.append([x1, y1, x2, y2])

        # Update tracker
        bbox_id = tracker.update(detections)
        moving_vehicle = None  # Variable to track the moving vehicle

        for bbox in bbox_id:
            x3, y3, x4, y4, id = bbox
            vehicle_center_x = (x3 + x4) // 2
            vehicle_center_y = (y3 + y4) // 2
            vehicle_count += 1  # Count each detected vehicle in the current frame

            # Update previous position for the vehicle
            prev_positions[id] = (vehicle_center_x, current_time)

            # Determine position based on vehicle's center X-coordinate
            if vehicle_center_x < (left_boundary - buffer_size):
                position = "Left"
            elif vehicle_center_x > (right_boundary + buffer_size):
                position = "Right"
            else:
                position = "Center"

            # Determine distance and set color based on bounding box height
            box_height = y4 - y3
            if box_height > 150:
                color = (0, 0, 255)  # Red for close range
            elif box_height > 100:
                color = (0, 255, 255)  # Yellow for medium range
            else:
                color = (0, 255, 0)  # Green for far range

            # Draw bounding box with color-coded distance and position label on the frame
            cv2.rectangle(frame, (x3, y3), (x4, y4), color, 2)
            cv2.putText(frame, f"ID {id}: {position}", (x3, y3 - 10), cv2.FONT_HERSHEY_COMPLEX, 0.6, (255, 255, 255), 1)

            # Track the vehicle that is moving
            if previous_vehicle_center_x is not None:
                if abs(vehicle_center_x - previous_vehicle_center_x) > 5:  # Significant movement detected
                    moving_vehicle = bbox  # This vehicle is moving
                    line_color = (255, 0, 0)  # Blue for moving
                else:
                    line_color = (0, 0, 255)  # Red for stopped
            previous_vehicle_center_x = vehicle_center_x  # Update previous vehicle position

        # Draw the road line only for the moving or stopped vehicle
        if moving_vehicle is not None:
            x3, y3, x4, y4, id = moving_vehicle
            vehicle_center_x = (x3 + x4) // 2
            vehicle_center_y = (y3 + y4) // 2  # Center of the vehicle (y-coordinate)

            # Calculate the line's start and end positions (horizontal, centered on the vehicle)
            line_start_x = vehicle_center_x - line_length // 2
            line_end_x = vehicle_center_x + line_length // 2

            # Draw the horizontal line for the vehicle
            cv2.line(frame, (line_start_x, vehicle_center_y), (line_end_x, vehicle_center_y), line_color, 2)

        # Display current frame's vehicle count in the top-left corner
        cv2.putText(frame, f"Detected Vehicles: {vehicle_count}", (50, 50), cv2.FONT_HERSHEY_COMPLEX, 1, (0, 0, 0), 2)
        
        # If a callback is provided, send the current frame to it
        if update_frame_callback:
            update_frame_callback(frame)
        else:
            print("Frame callback not provided; skipping frame update.")

        # Removed cv2.imshow calls
        # Update the time for the next frame
        prev_time = current_time

        # Press 'Esc' to exit the loop
        if cv2.waitKey(1) & 0xFF == 27:
            break

    cap.release()
    cv2.destroyAllWindows()

#build()