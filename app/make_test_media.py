# -*- coding: utf-8 -*-
"""Generate small test WAV files + one .lrc for emulator verification."""
import math
import struct
import wave
from pathlib import Path

OUT = Path(__file__).parent / "test-media"
OUT.mkdir(exist_ok=True)

def make_wav(name: str, freq: float, seconds: int = 22, rate: int = 22050):
    path = OUT / name
    frames = int(seconds * rate)
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        buf = bytearray()
        for i in range(frames):
            # gentle two-tone chord with fade in/out
            t = i / rate
            env = min(1.0, t * 2, (seconds - t) * 2)
            v = 0.35 * env * (math.sin(2 * math.pi * freq * t) +
                              0.5 * math.sin(2 * math.pi * freq * 1.5 * t))
            buf += struct.pack("<h", int(v * 32767))
        w.writeframes(bytes(buf))
    print(path.name, path.stat().st_size // 1024, "KB")

make_wav("Golden Hour.wav", 261.6)
make_wav("Midnight Drive.wav", 329.6)
make_wav("Pine & Smoke.wav", 196.0)

lrc = """[00:00.00]The city lights are fading slow
[00:03.00]Streetlights paint the road in gold
[00:06.00]We don't need a place to go
[00:09.00]Just the radio, turned up low
[00:12.00]Golden hour, hold it tight
[00:15.00]Everything feels right tonight
[00:18.00]Stay with me, take it slow
"""
(OUT / "Golden Hour.lrc").write_text(lrc, encoding="utf-8")
print("Golden Hour.lrc written")
