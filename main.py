from kivy.app import App
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.image import Image
from kivy.clock import Clock
from kivy.graphics.texture import Texture
import cv2
import threading
from Detect_car_and_count import build as DCAC
import sys

class MainApp(App):
    def build(self):
        self.img = Image(size_hint=(1, 0.8))
        self.button = Button(text="Start Detection", size_hint=(1, 0.2))
        self.button.bind(on_press=self.start_detection)

        layout = BoxLayout(orientation='vertical')
        layout.add_widget(self.img)
        layout.add_widget(self.button)

        self.frame = None
        self.detection_active = False
        self.stop_flag = threading.Event()
        self.detection_thread = None

        return layout

    def start_detection(self, instance):
        if not self.detection_active:
            self.detection_active = True
            self.stop_flag.clear()
            self.detection_thread = threading.Thread(target=self.run_detection, daemon=True)
            self.detection_thread.start()
            Clock.schedule_interval(self.update_frame, 1.0 / 30.0)

    def run_detection(self):
        def update_frame_callback(frame):
            self.frame = frame

        try:
            DCAC(update_frame_callback, self.stop_flag)
        except Exception as e:
            print(f"Error in detection: {e}")
        finally:
            print("Detection thread exited.")

    def update_frame(self, dt):
        if self.frame is not None:
            buf = cv2.flip(self.frame, 0).tobytes()
            texture = Texture.create(size=(self.frame.shape[1], self.frame.shape[0]), colorfmt='bgr')
            texture.blit_buffer(buf, colorfmt='bgr', bufferfmt='ubyte')
            self.img.texture = texture

    def on_stop(self):
        print("Stopping the application...")
        if self.detection_active:
            self.stop_flag.set()
            if self.detection_thread and self.detection_thread.is_alive():
                self.detection_thread.join()  # Wait for the thread to finish
        print("Application stopped cleanly.")
        sys.exit(0)

if __name__ == '__main__':
    MainApp().run()
