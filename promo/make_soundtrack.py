#!/usr/bin/env python3
"""Genera una banda sonora estéreo original de 26 s para el video promo de Sheepsleep.

Combina acordes cálidos estilo Rhodes/celesta, campanitas sutiles en cada cambio de
escena y un lecho ambiental ultra suave extraído de los propios sonidos sintetizados
de la app (`rain.ogg` y `waves.ogg`), 100 % libres de derechos.
"""

import math
import os
import subprocess
import wave
import struct
import random

SR = 44100
DURATION = 26.0
N = int(SR * DURATION)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "promo", "out")
os.makedirs(OUT_DIR, exist_ok=True)
OUT_WAV = os.path.join(OUT_DIR, "soundtrack.wav")


def decode_ogg(path: str, seconds: float) -> list[float]:
    if not os.path.exists(path):
        return [0.0] * int(SR * seconds)
    cmd = [
        "ffmpeg", "-y", "-stream_loop", "-1", "-i", path,
        "-t", str(seconds), "-ac", "1", "-ar", str(SR),
        "-f", "f32le", "pipe:1",
    ]
    res = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, check=True)
    count = len(res.stdout) // 4
    vals = struct.unpack(f"<{count}f", res.stdout)
    out = list(vals[: int(SR * seconds)])
    if len(out) < int(SR * seconds):
        out.extend([0.0] * (int(SR * seconds) - len(out)))
    return out


def env_pad(t_rel: float, dur: float, attack: float = 0.8, release: float = 1.6) -> float:
    if t_rel < 0 or t_rel > dur:
        return 0.0
    if t_rel < attack:
        return 0.5 * (1.0 - math.cos(math.pi * t_rel / attack))
    if t_rel > dur - release:
        return 0.5 * (1.0 + math.cos(math.pi * (t_rel - (dur - release)) / release))
    return 1.0


def main() -> None:
    rain = decode_ogg(os.path.join(ROOT, "app", "src", "main", "res", "raw", "rain.ogg"), DURATION)
    waves = decode_ogg(os.path.join(ROOT, "app", "src", "main", "res", "raw", "waves.ogg"), DURATION)

    left = [0.0] * N
    right = [0.0] * N

    # Progresión soñadora: Fmaj7 -> Em7 -> Dm9 -> Cmaj9 -> Fmaj7 -> Cmaj9 (resolución)
    chords = [
        (0.0, 4.6, [174.61, 220.00, 261.63, 329.63]),   # Fmaj7
        (4.2, 4.8, [164.81, 196.00, 246.94, 293.66]),   # Em7
        (8.6, 5.2, [146.83, 220.00, 261.63, 329.63]),   # Dm9 (no 3rd crisp)
        (13.4, 5.0, [130.81, 196.00, 246.94, 293.66]),  # Cmaj9
        (18.0, 4.6, [174.61, 220.00, 261.63, 329.63]),  # Fmaj7
        (22.2, 3.8, [130.81, 196.00, 261.63, 329.63]),  # Cmaj7
    ]

    for start, dur, freqs in chords:
        i0 = max(0, int(start * SR))
        i1 = min(N, int((start + dur) * SR))
        for i in range(i0, i1):
            tr = (i - i0) / SR
            e = env_pad(tr, dur, attack=0.75, release=1.45)
            lfo = 0.85 + 0.15 * math.sin(2.0 * math.pi * 0.25 * (i / SR))
            s_l = 0.0
            s_r = 0.0
            for idx, f in enumerate(freqs):
                t = i / SR
                pan = 0.3 + 0.4 * (idx / max(1, len(freqs) - 1))
                tone = (
                    0.75 * math.sin(2.0 * math.pi * f * t)
                    + 0.20 * math.sin(2.0 * math.pi * f * 2.0 * t + 0.3) * math.exp(-tr * 0.55)
                    + 0.05 * math.sin(2.0 * math.pi * f * 0.5 * t)
                )
                s_l += tone * (1.0 - pan)
                s_r += tone * pan
            amp = 0.115 * e * lfo
            left[i] += s_l * amp
            right[i] += s_r * amp

    # Campanitas tipo celesta en cada transición de escena + arpegio final.
    chimes = [
        (0.25, 523.25, 0.09),
        (0.55, 659.25, 0.07),
        (4.20, 587.33, 0.09),
        (4.42, 783.99, 0.07),
        (8.60, 659.25, 0.09),
        (8.85, 880.00, 0.07),
        (13.40, 783.99, 0.09),
        (13.62, 987.77, 0.07),
        (18.00, 659.25, 0.08),
        (18.22, 1046.50, 0.06),
        (22.20, 523.25, 0.09),
        (22.42, 659.25, 0.085),
        (22.64, 783.99, 0.08),
        (22.86, 1046.50, 0.075),
    ]
    for start, freq, amp in chimes:
        dur = 2.4
        i0 = int(start * SR)
        i1 = min(N, int((start + dur) * SR))
        pan = 0.35 + (hash(int(freq)) % 30) / 100.0
        for i in range(i0, i1):
            tr = (i - i0) / SR
            env = math.exp(-tr * 2.1) * min(1.0, tr / 0.012)
            v = (
                math.sin(2.0 * math.pi * freq * tr)
                + 0.30 * math.sin(2.0 * math.pi * freq * 2.0 * tr) * math.exp(-tr * 4.0)
            ) * env * amp
            left[i] += v * (1.0 - pan * 0.45)
            right[i] += v * (0.55 + pan * 0.45)

    # Mezcla del lecho natural de lluvia + olas + fade-in / fade-out maestro.
    for i in range(N):
        t = i / SR
        master = 1.0
        if t < 0.7:
            master = t / 0.7
        elif t > DURATION - 1.8:
            master = max(0.0, (DURATION - t) / 1.8)

        r_val = rain[i] * 0.14
        w_val = waves[i] * 0.10
        # Leve apertura estéreo entre lluvia y olas.
        l = (left[i] + r_val * 0.85 + w_val * 1.0) * master
        r = (right[i] + r_val * 1.0 + w_val * 0.85) * master

        # Soft limiter.
        left[i] = max(-0.95, min(0.95, math.tanh(l * 1.15)))
        right[i] = max(-0.95, min(0.95, math.tanh(r * 1.15)))

    with wave.open(OUT_WAV, "wb") as wf:
        wf.setnchannels(2)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        frames = bytearray()
        for l, r in zip(left, right):
            frames.extend(struct.pack("<hh", int(l * 32767), int(r * 32767)))
        wf.writeframes(frames)

    print(f"Generated soundtrack: {OUT_WAV} ({DURATION}s stereo {SR}Hz)")


if __name__ == "__main__":
    main()
