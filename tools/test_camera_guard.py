import threading
import unittest

from camera_guard import Guard, LEVEL, movement, read_events

TARGET = dict(position=[-8.215, .51, -11.54], rotation=[.833886, -.551937, 0, 0])
ORIGINAL = [-7.61477, 2.36074, 0]


def sample(position, recording=False):
    return dict(pose=dict(position=position, rotation=LEVEL),
                originalPose=dict(position=ORIGINAL), recording=recording)


class CameraTest(unittest.TestCase):
    def setUp(self):
        self.guard = Guard(TARGET)

    def test_silent_resets_rearm_only_after_return(self):
        for start, pos in [(0, [-7.62406, 2.33148, 0]), (10, [-.00222, -.00126, 0])]:
            self.assertIsNone(self.guard.observe(sample(pos), start))
            self.assertEqual("pose jump", self.guard.observe(sample(pos), start + 1))
            self.assertIsNone(self.guard.observe(sample(pos), start + 2))
            self.guard.observe(dict(pose=TARGET, recording=False), start + 3)

    def test_explicit_reset_waits_for_stable_position(self):
        self.guard.observe(dict(pose=TARGET, recording=False), 0, recenter=True)
        for t in range(1, 5):
            self.assertIsNone(self.guard.observe(sample([t, 0, 0]), t))
        self.assertEqual("RECENTER_CAMERA", self.guard.observe(sample([4, 0, 0]), 5))

    def test_ignore_unrelated_motion_and_recording(self):
        for t, pos in enumerate(([3, 5, 0], ORIGINAL, ORIGINAL)):
            self.assertIsNone(self.guard.observe(sample(pos), t))
        self.assertIsNone(self.guard.observe(sample(ORIGINAL, True), 4, recenter=True))
        self.assertIsNone(self.guard.observe(sample(ORIGINAL), 5))

    def test_timeout_and_rotation(self):
        self.guard.observe(sample(ORIGINAL), 0)
        self.assertIsNone(self.guard.observe(sample(ORIGINAL), 10))
        rotated = sample(ORIGINAL)
        rotated["pose"]["rotation"] = [.8, 0, .6, 0]
        self.assertIsNone(self.guard.observe(rotated, 11, recenter=True))
        self.assertIsNone(self.guard.observe(rotated, 12))

    def test_move_from_origin(self):
        self.assertEqual(
            "move left 821.5 centimeters then move up 51.0 centimeters then "
            "move forward 1154.0 centimeters then look down 67.000 degrees",
            movement(sample([0, 0, 0])["pose"], TARGET))

    def test_game_end(self):
        reset, end = threading.Event(), threading.Event()
        lines = iter(["EmuPipeService-Command: process_hostcommand: RECENTER_CAMERA: 1",
                      "12-17 17:26:17.935  5583  5583 I FortematePlay: 7|0|556|moves|fen|0\n",
                      "extra"])
        read_events(lines, "5583", reset, end)
        self.assertTrue(reset.is_set() and end.is_set())
        self.assertEqual("extra", next(lines))
