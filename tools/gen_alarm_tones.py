#!/usr/bin/env python3
"""Generates Kairos's bundled alarm tones (FEAT-ALARM-CUSTOMISATION §3; R28).

Every sample is synthesised here from sine partials and envelopes: no third-party audio
is used, so the tones are original works of this project (Law 11; STD-SKINS rule 1 by
analogy). Re-running the script reproduces the committed files byte for byte.

Output: 16-bit mono WAV at 22.05 kHz in android/feature/trip/platform/src/main/res/raw/.
Each file is one loop; the alarm player loops it until dismissed (DOM-TRIP Invariant 8),
so every file starts and ends in silence to loop without a click.

    python3 tools/gen_alarm_tones.py
"""

import math
import os
import struct
import wave

RATE = 22050
OUT = os.path.join(os.path.dirname(__file__), "..", "android", "feature", "trip", "platform", "src", "main", "res", "raw")


def silence(seconds):
    return [0.0] * int(seconds * RATE)


def note(freq, seconds, partials=((1.0, 1.0), (2.0, 0.3), (3.0, 0.15)), attack=0.006, decay=6.0, glide_to=None):
    """A note made of (ratio, gain) partials with a short attack and exponential decay."""
    n = int(seconds * RATE)
    out = []
    phase = [0.0] * len(partials)
    release = int(0.012 * RATE)
    for i in range(n):
        t = i / RATE
        f = freq if glide_to is None else freq + (glide_to - freq) * (i / n)
        env = min(1.0, t / attack) * math.exp(-decay * t)
        if i > n - release:
            env *= (n - i) / release
        s = 0.0
        for k, (ratio, gain) in enumerate(partials):
            phase[k] += 2 * math.pi * f * ratio / RATE
            s += gain * math.sin(phase[k])
        out.append(env * s)
    return out


def normalise(samples, peak=0.89):
    top = max(abs(s) for s in samples) or 1.0
    return [s * peak / top for s in samples]


def write(name, samples):
    path = os.path.join(OUT, name + ".wav")
    data = b"".join(struct.pack("<h", int(round(max(-1.0, min(1.0, s)) * 32767))) for s in normalise(samples))
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data)
    print(f"{path}: {len(samples) / RATE:.2f} s")


def kairos_rise():
    """The fallback tone: a clear rising four-note arpeggio (A major), played twice."""
    run = []
    for f in (880.0, 1108.73, 1318.51, 1760.0):
        run += note(f, 0.11, decay=4.0) + silence(0.03)
    return silence(0.01) + run + silence(0.22) + run + silence(0.36)


def beacon():
    """Two alternating tones in short bursts, like a marine beacon."""
    body = []
    for _ in range(3):
        body += note(987.77, 0.16, decay=2.0) + silence(0.04)
        body += note(1318.51, 0.16, decay=2.0) + silence(0.04)
    return silence(0.01) + body + silence(0.45)


def chime():
    """Bell-like strikes rising through a G major arpeggio, with inharmonic partials."""
    bell = ((1.0, 1.0), (2.76, 0.35), (5.4, 0.12))
    body = []
    for f in (783.99, 987.77, 1174.66, 1567.98):
        body += note(f, 0.26, partials=bell, attack=0.003, decay=7.0)
    return silence(0.01) + body + silence(0.5)


def location_lost():
    """Fixed, not selectable (R3): a falling two-note warble, unlike the rising arrival tones."""
    body = []
    for _ in range(3):
        body += note(1174.66, 0.18, decay=1.5, glide_to=1046.5) + silence(0.03)
        body += note(880.0, 0.22, decay=1.5, glide_to=783.99) + silence(0.12)
    return silence(0.01) + body + silence(0.3)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    write("tone_kairos", kairos_rise())
    write("tone_beacon", beacon())
    write("tone_chime", chime())
    write("tone_lost", location_lost())
