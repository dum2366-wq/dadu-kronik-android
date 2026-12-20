#!/usr/bin/env python3
"""Generate lightweight royalty-free mono 16-bit 22050Hz WAV SFX for Dadu Kronik."""
import math
import os
import random
import struct
import wave

SAMPLE_RATE = 22050
OUT_DIR = os.path.join(os.path.dirname(os.path.dirname(__file__)), "app", "src", "main", "res", "raw")


def write_wav(filename: str, samples: list[float]) -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    path = os.path.join(OUT_DIR, filename)
    with wave.open(path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for s in samples:
            clamped = max(-1.0, min(1.0, s))
            frames.extend(struct.pack("<h", int(clamped * 32767)))
        wf.writeframes(bytes(frames))
    print(f"Generated {filename} ({len(samples)} samples, {os.path.getsize(path)} bytes)")


def gen_tap() -> list[float]:
    dur = 0.06
    n = int(SAMPLE_RATE * dur)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.exp(-t * 65)
        sig = 0.45 * math.sin(2 * math.pi * (520 - 240 * t / dur) * t)
        out.append(sig * env)
    return out


def gen_dice_roll() -> list[float]:
    random.seed(42)
    dur = 0.48
    n = int(SAMPLE_RATE * dur)
    out = [0.0] * n
    # Series of wooden/bone clacks accelerating then slowing
    clacks = [0.02, 0.07, 0.11, 0.16, 0.22, 0.29, 0.37, 0.43]
    for idx, ct in enumerate(clacks):
        start = int(ct * SAMPLE_RATE)
        length = int(0.045 * SAMPLE_RATE)
        base_freq = 480 + (idx % 3) * 140
        amp = 0.52 * (1.0 - idx * 0.06)
        for j in range(length):
            pos = start + j
            if pos >= n:
                break
            t = j / SAMPLE_RATE
            env = math.exp(-t * 95)
            noise = (random.random() * 2 - 1) * 0.4
            tone = math.sin(2 * math.pi * base_freq * t) * 0.6
            out[pos] += (noise + tone) * env * amp
    return out


def gen_dice_hit() -> list[float]:
    random.seed(9)
    dur = 0.14
    n = int(SAMPLE_RATE * dur)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.exp(-t * 32)
        thud = math.sin(2 * math.pi * (150 - 70 * t / dur) * t) * 0.75
        click = (random.random() * 2 - 1) * math.exp(-t * 140) * 0.45
        out.append((thud + click) * env * 0.85)
    return out


def gen_crit_success() -> list[float]:
    dur = 0.72
    n = int(SAMPLE_RATE * dur)
    notes = [523.25, 659.25, 783.99, 1046.50]  # C5 E5 G5 C6
    out = [0.0] * n
    for idx, freq in enumerate(notes):
        start = int(idx * 0.075 * SAMPLE_RATE)
        for j in range(n - start):
            t = j / SAMPLE_RATE
            env = math.exp(-t * 4.2) * (1.0 - math.exp(-t * 120))
            sig = (math.sin(2 * math.pi * freq * t) * 0.65 +
                   math.sin(2 * math.pi * freq * 2 * t) * 0.18)
            out[start + j] += sig * env * 0.34
    return out


def gen_crit_fail() -> list[float]:
    random.seed(13)
    dur = 0.56
    n = int(SAMPLE_RATE * dur)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.exp(-t * 4.8)
        f1 = 155 - 55 * (t / dur)
        f2 = 112 - 35 * (t / dur)
        saw = math.sin(2 * math.pi * f1 * t) * 0.45 + math.sin(2 * math.pi * f2 * t) * 0.4
        rumble = (random.random() * 2 - 1) * 0.12 * math.exp(-t * 8)
        out.append((saw + rumble) * env * 0.75)
    return out


def gen_attack() -> list[float]:
    random.seed(7)
    dur = 0.24
    n = int(SAMPLE_RATE * dur)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        slash_env = math.exp(-t * 22)
        whoosh = (random.random() * 2 - 1) * math.exp(-t * 26) * 0.5
        impact = math.sin(2 * math.pi * (210 - 135 * t / dur) * t) * 0.65
        out.append((whoosh + impact) * slash_env * 0.8)
    return out


def gen_heal() -> list[float]:
    dur = 0.55
    n = int(SAMPLE_RATE * dur)
    notes = [392.0, 493.88, 587.33]  # G4 B4 D5
    out = [0.0] * n
    for idx, freq in enumerate(notes):
        start = int(idx * 0.08 * SAMPLE_RATE)
        for j in range(n - start):
            t = j / SAMPLE_RATE
            env = math.exp(-t * 5.0) * (1.0 - math.exp(-t * 80))
            shimmer = 1.0 + 0.015 * math.sin(2 * math.pi * 6 * t)
            out[start + j] += math.sin(2 * math.pi * freq * shimmer * t) * env * 0.35
    return out


def main() -> None:
    write_wav("sfx_tap.wav", gen_tap())
    write_wav("sfx_dice_roll.wav", gen_dice_roll())
    write_wav("sfx_dice_hit.wav", gen_dice_hit())
    write_wav("sfx_crit_success.wav", gen_crit_success())
    write_wav("sfx_crit_fail.wav", gen_crit_fail())
    write_wav("sfx_attack.wav", gen_attack())
    write_wav("sfx_heal.wav", gen_heal())


if __name__ == "__main__":
    main()
