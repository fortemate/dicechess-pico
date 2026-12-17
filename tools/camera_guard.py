"""Restore a PICO emulator tabletop view after explicit and silent resets."""
import argparse
import json
import math
import re
import subprocess
import threading
import time

LEVEL = [1, 0, 0, 0]


def log(*args):
    print(time.strftime("%H:%M:%S"), *args, flush=True)


def run(*args):
    return subprocess.check_output(args, text=True, timeout=15).strip()


def camera(*args):
    return json.loads(run("pico-cli", "capture", "camera", *args, "--format", "json"))["data"]


def matches(pose, target):
    return (math.dist(pose["position"], target["position"]) < .005
            and math.dist(pose["rotation"], target["rotation"]) < .003)


def movement(pose, target):
    # A reset leaves the camera level, so camera and world axes coincide.
    steps = []
    for current, goal, positive, negative in zip(
        pose["position"], target["position"], ("right", "up", "backward"),
        ("left", "down", "forward")
    ):
        cm = round((goal - current) * 100, 2)
        if abs(cm) > .01:
            steps.append(f"move {positive if cm > 0 else negative} {abs(cm)} centimeters")
    w, x, _, _ = target["rotation"]
    steps.append(f"look down {math.degrees(-2 * math.atan2(x, w)):.3f} degrees")
    return " then ".join(steps)


class Guard:
    def __init__(self, target):
        w, x, y, z = target["rotation"]
        if w <= 0 or x >= -.003 or math.hypot(y, z) > .001:
            raise ValueError("Start with a downward pitch and no yaw or roll.")
        self.target = target
        self.armed = True
        self.clear()

    def clear(self):
        self.reason = None
        self.last = None
        self.deadline = 0

    def observe(self, state, now, recenter=False):
        pose = state["pose"]
        at_target = matches(pose, self.target)
        if recenter and not state["recording"]:
            self.reason, self.deadline = "RECENTER_CAMERA", now + 25
            self.last = None
        if at_target and self.reason == "RECENTER_CAMERA" and not state["recording"] and now < self.deadline:
            # logcat can arrive one poll before the emulator actually resets.
            self.last = None
            self.armed = True
            return None
        if state["recording"] or at_target:
            self.clear()
            self.armed = at_target and not state["recording"]
            return None

        level = math.dist(pose["rotation"], LEVEL) < .003
        near_reset = any(math.dist(pose["position"], origin) < .16
                         for origin in (state["originalPose"]["position"], [0, 0, 0]))
        if self.reason is None and self.armed and level and near_reset:
            self.reason, self.deadline = "pose jump", now + 9
        self.armed = False
        if (now >= self.deadline or not level
                or (self.reason == "pose jump" and not near_reset)):
            self.clear()
        elif pose == self.last:
            reason = self.reason
            self.clear()
            return reason
        else:
            self.last = pose
        return None


def read_events(stream, pid, reset, end):
    finished = re.compile(
        rf"\s{pid}\s+\d+\s+\w\s+(?:FortematePlay: (?:\d+\|.*\|[012]$|FAILED|EXIT\|confirmed)"
        r"|FortemateGame: DONE)"
    )
    for line in stream:
        if "RECENTER_CAMERA: 1" in line:
            log("RECENTER_CAMERA")
            reset.set()
        if finished.search(line):
            log("Game ended")
            break
    end.set()


def monitor(package, pid, stream):
    reset, end = threading.Event(), threading.Event()
    threading.Thread(target=read_events, args=(stream, pid, reset, end), daemon=True).start()
    guard = Guard(camera("get")["pose"])
    log("Watching", package, pid, guard.target)
    while not end.wait(1):
        if run("adb", "shell", "pidof", package) != pid:
            break
        state = camera("get")
        recentered = reset.is_set()
        if recentered:
            reset.clear()
        reason = guard.observe(state, time.monotonic(), recentered)
        if not reason:
            continue
        activities = run("adb", "shell", "dumpsys", "activity", "activities")
        if not re.search(r"topResumedActivity=.*\s" + re.escape(package) + "/", activities):
            log("Skipped background app")
            continue
        current = camera("get")
        if current["recording"] or current["pose"] != state["pose"] or end.is_set():
            continue
        log("Restoring", reason, current["pose"])
        camera("move", "--text", movement(current["pose"], guard.target), "--ttl", "3600")
        time.sleep(.65)
        guard.armed = matches(camera("get")["pose"], guard.target)
        log("VERIFIED" if guard.armed else "FAILED")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--package", default="com.fortemate.dicechess.pico")
    package = parser.parse_args().package
    if not re.fullmatch(r"[a-zA-Z0-9_.]+", package):
        parser.error("Invalid Android package")
    pid = run("adb", "shell", "pidof", package)
    if not pid.isdigit():
        parser.error("Expected one running game process")
    since = run("adb", "shell", "date '+%m-%d %H:%M:%S.%3N'")
    cmd = ["adb", "logcat", "-v", "threadtime", "-T", since, "-s",
           "EmuPipeService-Command", "FortematePlay", "FortemateGame"]
    with subprocess.Popen(cmd, stdout=subprocess.PIPE, text=True) as process:
        try:
            monitor(package, pid, process.stdout)
        except KeyboardInterrupt:
            pass
        finally:
            process.terminate()


if __name__ == "__main__":
    main()
