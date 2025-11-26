import numpy as np

class Tracker:
    def __init__(self, max_distance=200):
        # Initialize ID tracking and parameters
        self.next_id = 0
        self.objects = {}  # Dictionary to store object ID and position
        self.max_distance = max_distance  # Maximum distance to consider the same object

    def update(self, objects_list):
        """
        Updates the tracker with new detected objects, maintaining consistent IDs across frames.
        :param objects_list: List of new detections in the format [[x1, y1, x2, y2], ...]
        :return: List of detections with IDs, [[x1, y1, x2, y2, id], ...]
        """
        updated_objects = []
        new_objects = {}

        for obj in objects_list:
            x1, y1, x2, y2 = obj
            center_x = (x1 + x2) // 2
            center_y = (y1 + y2) // 2
            best_match_id = None
            min_distance = float('inf')

            # Find the closest existing object within max_distance
            for obj_id, (old_center_x, old_center_y) in self.objects.items():
                distance = np.sqrt((center_x - old_center_x) ** 2 + (center_y - old_center_y) ** 2)
                if distance < min_distance and distance < self.max_distance:
                    min_distance = distance
                    best_match_id = obj_id

            # If a match is found, use the same ID
            if best_match_id is not None:
                new_objects[best_match_id] = (center_x, center_y)
                updated_objects.append([x1, y1, x2, y2, best_match_id])
            else:
                # Assign a new ID if no match is found
                new_objects[self.next_id] = (center_x, center_y)
                updated_objects.append([x1, y1, x2, y2, self.next_id])
                self.next_id += 1

        # Update tracked objects
        self.objects = new_objects
        return updated_objects
