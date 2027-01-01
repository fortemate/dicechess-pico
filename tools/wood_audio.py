"""Prepare the six private Fortemate tabletop effects for a local debug build."""

import argparse
import array
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import wave

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/.gradle/woodAudio"
RATE = 48000
# Trim quiet padding and match the auditioned mix relative to GameCue's gains.
# Each value is (source, start sample, end sample, linear gain adjustment).
CLIPS = {
    "roll": ("dice_roll", 0, 38856, .90),
    "land": ("dice_land", 2103, 23040, 1.27),
    "select": ("piece_select", 0, 16521, .82),
    "move": ("piece_move", 68, 22907, .65),
    "capture": ("piece_capture", 0, 12340, 1.03),
    "castle": ("castle", 5084, 36754, .70),
}


def decode(ffmpeg, mp3, name, start, end, gain):
    # Feed the exact bytes that passed the manifest check, never a CLI-supplied path.
    pcm = subprocess.check_output(
        [
            ffmpeg, "-v", "error", "-f", "mp3", "-i", "pipe:0",
            "-ac", "1", "-ar", str(RATE), "-f", "s16le", "pipe:1",
        ],
        input=mp3,
    )
    samples = array.array("h", pcm)
    if sys.byteorder == "big":
        samples.byteswap()
    clip = array.array("h", (round(x * gain) for x in samples[start:end]))
    if len(clip) != end - start or not 0 < max(map(abs, clip)) < 32767:
        raise ValueError(f"Check duration and peak of {name}")
    return clip


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("assets", type=Path, help="Local dicechess-assets checkout")
    args = parser.parse_args()
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        parser.error("FFmpeg is required on PATH")
    pack = args.assets / "sounds/elevenlabs-dicechess-sfx"
    exports = json.loads((pack / "manifest.json").read_text())["derivedExports"]
    clips = {}
    for cue, (name, start, end, gain) in CLIPS.items():
        relative = f"exports/mp3/{name}.mp3"
        source = pack / relative
        mp3 = source.read_bytes()
        if hashlib.sha256(mp3).hexdigest() != exports[relative]["sha256"]:
            raise ValueError(f"Unexpected audio file: {source}")
        clips[cue] = decode(ffmpeg, mp3, name, start, end, gain)

    (OUT / "audio").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(pack / "LICENSE.txt", OUT / "WOOD-NOTICE.txt")
    for cue, clip in clips.items():
        with wave.open(str(OUT / "audio" / f"{cue}.wav"), "wb") as wav:
            wav.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
            wav.writeframes(clip.tobytes())
    print(f"Prepared {len(clips)} private effects in {OUT}")


if __name__ == "__main__":
    main()
