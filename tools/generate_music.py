#!/usr/bin/env python3
"""Synthesises the instrumental library bundled with CutEdit.

Every track in app/src/main/assets/music is generated from scratch by this
script, so the app ships no third-party recordings and needs no music licence.
The generator writes the audio, the Kotlin catalogue and a JSON manifest.

    python3 tools/generate_music.py app/src/main/assets/music

Requirements: numpy and an ffmpeg binary (imageio-ffmpeg works). The generated
files are AAC in MP4 at 64 kbps mono, loudness-normalised to about -16 LUFS.
"""

from __future__ import annotations

import argparse
import json
import math
import os
import re
import shutil
import subprocess
import sys

import numpy as np

SR = 44100
ARTIST = "CutEdit Studio"
TARGET_SECONDS = 28.0
PEAK = 0.89


# --------------------------------------------------------------------------------------
# Track definitions
# --------------------------------------------------------------------------------------

CHORD_SHAPES = {
    "maj": [0, 4, 7],
    "min": [0, 3, 7],
    "maj7": [0, 4, 7, 11],
    "min7": [0, 3, 7, 10],
    "dom7": [0, 4, 7, 10],
    "add9": [0, 4, 7, 14],
    "min9": [0, 3, 7, 10, 14],
    "sus2": [0, 2, 7],
}

# Semitone offsets from the track key, cycled one bar at a time.
PROGRESSIONS = {
    "lofi": [
        [(0, "maj7"), (-1, "min7"), (-3, "min7"), (-5, "maj7")],
        [(0, "min7"), (5, "min7"), (-2, "maj7"), (3, "maj7")],
        [(0, "maj7"), (5, "maj7"), (-2, "min7"), (-4, "min7")],
    ],
    "cinematic": [
        [(0, "min"), (5, "min"), (3, "maj"), (10, "maj")],
        [(0, "min"), (-4, "maj"), (3, "maj"), (-2, "maj")],
        [(0, "min"), (8, "maj"), (3, "maj"), (5, "min")],
    ],
    "upbeat": [
        [(0, "maj"), (7, "maj"), (9, "min"), (5, "maj")],
        [(0, "maj"), (5, "maj"), (9, "min"), (7, "maj")],
        [(0, "maj"), (-3, "min"), (-5, "maj"), (-7, "maj")],
    ],
    "hiphop": [
        [(0, "min7"), (-4, "maj7"), (-2, "maj"), (3, "min7")],
        [(0, "min7"), (5, "min7"), (-4, "maj7"), (-2, "maj")],
        [(0, "min7"), (3, "maj7"), (-4, "maj7"), (5, "min7")],
    ],
    "electronic": [
        [(0, "min"), (5, "maj"), (3, "maj"), (-2, "maj")],
        [(0, "min"), (-4, "maj"), (3, "maj"), (5, "min")],
        [(0, "min"), (7, "maj"), (5, "maj"), (3, "maj")],
    ],
    "acoustic": [
        [(0, "maj"), (7, "maj"), (9, "min"), (5, "maj")],
        [(0, "maj"), (5, "maj"), (7, "maj"), (0, "maj")],
        [(0, "maj"), (-3, "min"), (-5, "maj"), (-7, "maj")],
    ],
    "ambient": [
        [(0, "maj7"), (-3, "min7"), (-5, "maj7"), (-7, "sus2")],
        [(0, "maj7"), (5, "maj7"), (-3, "min7"), (-5, "maj7")],
        [(0, "min7"), (-4, "maj7"), (-2, "maj7"), (3, "min7")],
    ],
}

SPECS = [
    # title, genre, bpm, key (MIDI root for chord voicings), progression index, seed
    ("Golden Hour", "lofi", 78, 53, 0, 11),
    ("Rain on Glass", "lofi", 72, 50, 1, 23),
    ("Midnight Study", "lofi", 82, 57, 2, 37),
    ("Sunday Window", "lofi", 76, 48, 0, 41),
    ("Wide Horizon", "cinematic", 74, 57, 0, 51),
    ("Last Light", "cinematic", 68, 50, 1, 67),
    ("Atlas", "cinematic", 80, 48, 2, 71),
    ("After the Storm", "cinematic", 72, 55, 0, 83),
    ("Fresh Start", "upbeat", 122, 60, 0, 97),
    ("Neon Morning", "upbeat", 118, 55, 1, 103),
    ("Day Trip", "upbeat", 126, 50, 2, 113),
    ("Hands Up", "upbeat", 124, 57, 0, 127),
    ("Concrete", "hiphop", 88, 48, 0, 131),
    ("Late Train", "hiphop", 84, 52, 1, 149),
    ("Bounce", "hiphop", 92, 55, 2, 157),
    ("Sidewalk", "hiphop", 86, 50, 0, 163),
    ("Pulse", "electronic", 124, 57, 0, 173),
    ("Afterglow", "electronic", 120, 53, 1, 181),
    ("Circuit", "electronic", 126, 48, 2, 191),
    ("Skyline", "electronic", 122, 55, 0, 197),
    ("Campfire", "acoustic", 96, 55, 0, 211),
    ("First Light", "acoustic", 90, 48, 1, 223),
    ("Wooden Heart", "acoustic", 100, 50, 2, 227),
    ("Open Road", "acoustic", 104, 57, 0, 233),
    ("Weightless", "ambient", 62, 50, 0, 241),
    ("Drift", "ambient", 58, 57, 1, 251),
    ("Snowfall", "ambient", 66, 48, 2, 257),
    ("Quiet Orbit", "ambient", 60, 55, 0, 263),
]


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")


# --------------------------------------------------------------------------------------
# Signal helpers
# --------------------------------------------------------------------------------------


def midi_freq(note: float) -> float:
    return 440.0 * (2.0 ** ((note - 69.0) / 12.0))


def add(buf: np.ndarray, start: float, signal: np.ndarray, gain: float = 1.0) -> None:
    if gain == 0.0 or signal.size == 0:
        return
    begin = int(round(start * SR))
    if begin >= buf.size:
        return
    if begin < 0:
        signal = signal[-begin:]
        begin = 0
    end = min(buf.size, begin + signal.size)
    if end <= begin:
        return
    buf[begin:end] += signal[: end - begin] * gain


def _attack(signal: np.ndarray, seconds: float) -> np.ndarray:
    n = signal.size
    a = min(n, max(1, int(seconds * SR)))
    if a > 1:
        signal[:a] *= np.linspace(0.0, 1.0, a) ** 0.65
    return signal


def _release(signal: np.ndarray, seconds: float) -> np.ndarray:
    n = signal.size
    r = min(n, max(1, int(seconds * SR)))
    if r > 1:
        signal[-r:] *= np.linspace(1.0, 0.0, r) ** 1.15
    return signal


def fft_lowpass(signal: np.ndarray, cutoff: float, order: float = 2.0) -> np.ndarray:
    n = signal.size
    if n < 8:
        return signal
    spectrum = np.fft.rfft(signal)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    response = 1.0 / np.sqrt(1.0 + (freqs / max(20.0, cutoff)) ** (2.0 * order))
    return np.fft.irfft(spectrum * response, n)


def fir_lowpass(signal: np.ndarray, cutoff: float, taps: int = 127) -> np.ndarray:
    if signal.size == 0:
        return signal
    m = taps
    k = np.arange(m) - (m - 1) / 2.0
    kernel = 2.0 * cutoff / SR * np.sinc(2.0 * cutoff / SR * k) * np.hamming(m)
    kernel /= np.sum(kernel)
    return np.convolve(signal, kernel, mode="same")


def fir_highpass(signal: np.ndarray, cutoff: float, taps: int = 127) -> np.ndarray:
    return signal - fir_lowpass(signal, cutoff, taps)


def normalize_note(signal: np.ndarray, peak: float) -> np.ndarray:
    top = float(np.max(np.abs(signal)))
    if top < 1e-9:
        return signal
    return signal * (peak / top)


# --------------------------------------------------------------------------------------
# Instruments
# --------------------------------------------------------------------------------------


def pluck(freq: float, duration: float, amp: float, rng, bright: float = 0.55,
          decay: float = 3.6, strings: int = 7) -> np.ndarray:
    n = max(1, int(duration * SR))
    t = np.arange(n) / SR
    signal = np.zeros(n)
    for h in range(1, strings + 1):
        if freq * h > 12000.0:
            break
        partial = (bright ** (h - 1)) / h
        wobble = 1.0 + 0.0004 * h * h
        signal += partial * np.sin(2.0 * np.pi * freq * h * wobble * t + rng.random() * 6.28)
        signal += partial * 0.35 * np.sin(2.0 * np.pi * freq * h * (2.0 - wobble) * t)
    signal *= np.exp(-t * decay * (0.7 + 0.16 * np.arange(1, strings + 1).mean()))
    signal *= np.exp(-t * decay * 0.55)
    _attack(signal, 0.004)
    _release(signal, min(0.08, duration * 0.4))
    return normalize_note(signal, amp)


def rhodes(freq: float, duration: float, amp: float, rng) -> np.ndarray:
    n = max(1, int(duration * SR))
    t = np.arange(n) / SR
    index = 1.9 * np.exp(-t * 5.5) * np.sin(2.0 * np.pi * freq * 2.0 * t)
    signal = np.sin(2.0 * np.pi * freq * t + index)
    signal += 0.28 * np.sin(2.0 * np.pi * freq * 3.0 * t) * np.exp(-t * 6.0)
    signal += 0.12 * np.sin(2.0 * np.pi * freq * 4.0 * t) * np.exp(-t * 8.0)
    signal *= np.exp(-t * 1.9)
    _attack(signal, 0.008)
    _release(signal, min(0.12, duration * 0.4))
    return normalize_note(signal, amp)


def pad(freq: float, duration: float, amp: float, rng, attack: float = 0.55,
        release: float = 0.9, cutoff: float = 2600.0, detune: float = 0.004) -> np.ndarray:
    n = max(1, int(duration * SR))
    t = np.arange(n) / SR
    signal = np.zeros(n)
    for offset in (-detune, 0.0, detune):
        f = freq * (1.0 + offset)
        for h in range(1, 11):
            if f * h > 9000.0:
                break
            signal += (1.0 / h) * np.sin(2.0 * np.pi * f * h * t + rng.random() * 6.28)
    signal *= 1.0 + 0.05 * np.sin(2.0 * np.pi * 0.18 * t)
    env = np.ones(n)
    a = min(n, max(1, int(attack * SR)))
    env[:a] *= np.linspace(0.0, 1.0, a) ** 0.8
    r = min(n, max(1, int(release * SR)))
    env[-r:] *= np.linspace(1.0, 0.0, r) ** 1.3
    signal *= env
    signal = fft_lowpass(signal, cutoff, 2.0)
    return normalize_note(signal, amp)


def bass(freq: float, duration: float, amp: float, kind: str = "round") -> np.ndarray:
    n = max(1, int(duration * SR))
    t = np.arange(n) / SR
    if kind == "saw":
        signal = np.zeros(n)
        for h in range(1, 9):
            signal += (1.0 / h) * np.sin(2.0 * np.pi * freq * h * t)
        signal = fft_lowpass(signal, 900.0, 2.0)
        signal *= np.exp(-t * 1.6)
    elif kind == "808":
        signal = np.sin(2.0 * np.pi * freq * t) + 0.18 * np.sin(2.0 * np.pi * freq * 2.0 * t)
        signal *= np.exp(-t * 0.9)
    else:
        signal = np.sin(2.0 * np.pi * freq * t)
        signal += 0.24 * np.sin(2.0 * np.pi * freq * 2.0 * t) * np.exp(-t * 3.2)
        signal += 0.08 * np.sin(2.0 * np.pi * freq * 3.0 * t) * np.exp(-t * 5.0)
        signal *= np.exp(-t * 1.2)
    _attack(signal, 0.008)
    _release(signal, min(0.1, duration * 0.4))
    return normalize_note(signal, amp)


def bell(freq: float, duration: float, amp: float) -> np.ndarray:
    n = max(1, int(duration * SR))
    t = np.arange(n) / SR
    index = 2.6 * np.exp(-t * 2.2)
    signal = np.sin(2.0 * np.pi * freq * t + index * np.sin(2.0 * np.pi * freq * 2.76 * t))
    signal *= np.exp(-t * 1.7)
    _attack(signal, 0.003)
    _release(signal, min(0.25, duration * 0.4))
    return normalize_note(signal, amp)


def kick(amp: float = 0.55, tone: float = 48.0) -> np.ndarray:
    n = int(0.4 * SR)
    t = np.arange(n) / SR
    sweep = tone + 78.0 * np.exp(-t * 26.0)
    phase = 2.0 * np.pi * np.cumsum(sweep) / SR
    body = np.sin(phase) * np.exp(-t * 8.5)
    click = np.zeros(n)
    click[: int(0.006 * SR)] = np.random.default_rng(7).standard_normal(int(0.006 * SR))
    click *= np.exp(-np.arange(n) / SR * 120.0)
    signal = np.tanh((body + 0.18 * click) * 1.4)
    _release(signal, 0.05)
    return normalize_note(signal, amp)


def snare(amp: float = 0.3) -> np.ndarray:
    rng = np.random.default_rng(13)
    n = int(0.24 * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n) * np.exp(-t * 22.0)
    noise = fir_highpass(noise, 1400.0)
    tone = np.sin(2.0 * np.pi * 186.0 * t) * np.exp(-t * 28.0) * 0.5
    signal = noise * 0.9 + tone
    _attack(signal, 0.002)
    return normalize_note(signal, amp)


def clap(amp: float = 0.28) -> np.ndarray:
    rng = np.random.default_rng(29)
    n = int(0.3 * SR)
    t = np.arange(n) / SR
    signal = np.zeros(n)
    for offset in (0.0, 0.009, 0.019, 0.03):
        start = int(offset * SR)
        burst_len = n - start
        burst = rng.standard_normal(burst_len) * np.exp(-np.arange(burst_len) / SR * 26.0)
        signal[start:] += burst * (1.0 - offset * 8.0)
    signal = fir_highpass(signal, 900.0)
    _attack(signal, 0.002)
    return normalize_note(signal, amp)


def hat(amp: float = 0.12, open_hat: bool = False) -> np.ndarray:
    rng = np.random.default_rng(31 if open_hat else 37)
    n = int((0.32 if open_hat else 0.09) * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n) * np.exp(-t * (11.0 if open_hat else 55.0))
    noise = fir_highpass(noise, 7200.0)
    _attack(noise, 0.001)
    return normalize_note(noise, amp)


def shaker(amp: float = 0.08) -> np.ndarray:
    rng = np.random.default_rng(43)
    n = int(0.1 * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n) * np.exp(-t * 38.0)
    noise = fir_highpass(noise, 4800.0)
    return normalize_note(noise, amp)


def riser(duration: float, amp: float = 0.12) -> np.ndarray:
    rng = np.random.default_rng(47)
    n = int(duration * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    sweep = fft_lowpass(noise, 300.0, 1.0) * (1.0 - t / duration) + fir_highpass(noise, 2500.0) * (t / duration)
    sweep *= (t / duration) ** 1.5
    _release(sweep, 0.05)
    return normalize_note(sweep, amp)


def vinyl_noise(duration: float, amp: float = 0.012) -> np.ndarray:
    rng = np.random.default_rng(53)
    n = int(duration * SR)
    bed = fir_highpass(rng.standard_normal(n), 900.0) * 0.3
    crackle = np.zeros(n)
    count = max(1, int(duration * 24))
    positions = rng.integers(0, n, count)
    for pos in positions:
        length = min(n - pos, int(0.004 * SR))
        crackle[pos:pos + length] += rng.standard_normal(length) * np.exp(
            -np.arange(length) / SR * 900.0
        )
    bed += crackle * 0.8
    bed = fft_lowpass(bed, 7000.0, 1.0)
    return normalize_note(bed, amp)


# --------------------------------------------------------------------------------------
# Effects
# --------------------------------------------------------------------------------------


def reverb(signal: np.ndarray, mix: float, decay: float, damp: float, rng) -> np.ndarray:
    if mix <= 0.0:
        return signal
    ir_n = int(decay * SR)
    t = np.arange(ir_n) / SR
    impulse = rng.standard_normal(ir_n) * np.exp(-t * 6.9 / decay)
    impulse = fft_lowpass(impulse, damp, 1.0)
    predelay = int(0.018 * SR)
    impulse = np.concatenate([np.zeros(predelay), impulse])
    impulse /= math.sqrt(float(np.sum(impulse ** 2))) + 1e-9
    size = 1
    while size < signal.size + impulse.size - 1:
        size *= 2
    wet = np.fft.irfft(
        np.fft.rfft(signal, size) * np.fft.rfft(impulse, size), size
    )[: signal.size]
    top = float(np.max(np.abs(wet)))
    if top > 1e-9:
        wet *= float(np.max(np.abs(signal))) / top
    return signal * (1.0 - mix * 0.55) + wet * mix



# --------------------------------------------------------------------------------------
# Genre arrangements
# --------------------------------------------------------------------------------------


def chord_voicing(chord_spec, key: int):
    offset, shape = chord_spec
    root = key + offset
    return [root + interval for interval in CHORD_SHAPES[shape]], root


def scale_for(genre: str):
    return {
        "lofi": [0, 3, 5, 7, 10],
        "cinematic": [0, 2, 4, 5, 7, 9, 11],
        "upbeat": [0, 2, 4, 7, 9],
        "hiphop": [0, 3, 5, 7, 10],
        "electronic": [0, 2, 3, 5, 7, 8, 10],
        "acoustic": [0, 2, 4, 5, 7, 9, 11],
        "ambient": [0, 2, 4, 7, 9],
    }[genre]


def bars_for(bpm: int, genre: str) -> int:
    raw = TARGET_SECONDS * bpm / 240.0
    bars = max(8, int(round(raw / 2.0)) * 2)
    if genre == "ambient":
        bars = max(8, bars)
    return bars


def render(spec, rng) -> tuple[np.ndarray, int]:
    title, genre, bpm, key, prog_index, seed = spec
    beat = 60.0 / bpm
    bar_len = 4.0 * beat
    bars = bars_for(bpm, genre)
    duration = bars * bar_len
    total = int(round(duration * SR))
    buf = np.zeros(total + int(0.8 * SR))
    progression = PROGRESSIONS[genre][prog_index % len(PROGRESSIONS[genre])]
    scale = scale_for(genre)

    def bar_chord(bar: int):
        return chord_voicing(progression[bar % len(progression)], key)

    active_from = 1 if genre in ("ambient", "cinematic") else 2
    break_bar = bars // 2

    def drums_on(bar: int) -> bool:
        return active_from <= bar < bars - 1 and bar != break_bar

    def time_at(bar: int, position: float) -> float:
        return bar * bar_len + position * beat

    def melody_note(bar: int, step: int) -> int:
        chord, _ = bar_chord(bar)
        degree = scale[(bar * 3 + step * 2) % len(scale)]
        note = key + 24 + degree
        if step % 4 == 0:
            note = chord[step % len(chord)] + 12
        return note

    if genre == "lofi":
        for bar in range(bars):
            chord, root = bar_chord(bar)
            for position in (0.0, 2.5):
                swing = 0.055 * beat if position % 2 == 0.5 else 0.0
                for note in chord:
                    add(buf, time_at(bar, position) + swing, rhodes(midi_freq(note), beat * 1.5, 0.17, rng))
            add(buf, time_at(bar, 0.0), bass(midi_freq(root - 12), beat * 1.7, 0.24))
            add(buf, time_at(bar, 2.5), bass(midi_freq(root - 12 + 7), beat * 1.2, 0.18))
            if drums_on(bar):
                add(buf, time_at(bar, 0.0), kick(0.5, 46.0))
                add(buf, time_at(bar, 2.75), kick(0.36, 50.0))
                add(buf, time_at(bar, 1.0), snare(0.2))
                add(buf, time_at(bar, 3.0), snare(0.23))
                for step in range(8):
                    swing = 0.05 * beat if step % 2 else 0.0
                    add(buf, time_at(bar, step * 0.5) + swing, hat(0.07 if step % 2 else 0.05))
            if bar >= active_from + 1 and bar != break_bar:
                for step, position in enumerate((0.5, 1.75, 2.5)):
                    if (bar + step) % 3 == 0:
                        note = melody_note(bar, step)
                        add(buf, time_at(bar, position), pluck(midi_freq(note), beat * 1.1, 0.1, rng, 0.42, 4.2))
        add(buf, 0.0, vinyl_noise(duration), 1.0)
        buf = reverb(buf, 0.2, 1.7, 4200.0, rng)

    elif genre == "cinematic":
        for bar in range(bars):
            chord, root = bar_chord(bar)
            intensity = min(1.0, 0.55 + bar / max(1, bars) * 0.6)
            for note in chord:
                add(buf, bar * bar_len, pad(midi_freq(note), bar_len * 1.02, 0.13 * intensity, rng, 0.5, 1.1, 2300.0))
            add(buf, bar * bar_len, pad(midi_freq(root - 12), bar_len, 0.16, rng, 0.4, 0.9, 700.0, 0.002))
            add(buf, time_at(bar, 0.0), kick(0.28 if bar >= 2 else 0.18, 41.0))
            if bar >= 2 and bar % 2 == 1:
                add(buf, time_at(bar, 2.5), kick(0.2, 38.0))
            if bar >= 1 and bar != break_bar:
                pattern = (0.0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5)
                for index, position in enumerate(pattern):
                    note = chord[index % len(chord)] + (12 if index >= 4 else 0)
                    add(buf, time_at(bar, position), pluck(midi_freq(note), beat * 0.9, 0.09, rng, 0.5, 3.0))
            if bar >= bars // 2 and bar != break_bar:
                add(buf, time_at(bar, 2.0), bell(midi_freq(key + 36), beat * 2.0, 0.08))
        buf = reverb(buf, 0.36, 2.6, 3600.0, rng)

    elif genre == "upbeat":
        for bar in range(bars):
            chord, root = bar_chord(bar)
            for note in chord:
                add(buf, bar * bar_len, pad(midi_freq(note), bar_len, 0.055, rng, 0.25, 0.5, 3200.0))
            if drums_on(bar):
                for position in range(4):
                    add(buf, time_at(bar, float(position)), kick(0.42, 52.0))
                add(buf, time_at(bar, 1.0), clap(0.24))
                add(buf, time_at(bar, 3.0), clap(0.24))
                for step in range(8):
                    add(buf, time_at(bar, step * 0.5), hat(0.08, open_hat=(step % 2 == 1)))
            for step in range(8):
                position = step * 0.5
                note = root - 12 + (0 if step % 4 < 2 else 7)
                add(buf, time_at(bar, position), bass(midi_freq(note), beat * 0.44, 0.18, "saw"))
            if bar >= 2 and bar != break_bar:
                for step, position in enumerate((0.0, 0.75, 1.5, 2.25, 3.0, 3.5)):
                    if (bar + step) % 4 == 0 or step in (0, 3, 5):
                        add(buf, time_at(bar, position),
                            pluck(midi_freq(melody_note(bar, step)), beat * 0.7, 0.1, rng, 0.6, 4.6, 5))
                for step in (1, 3):
                    for note in chord:
                        add(buf, time_at(bar, step + 0.5), pluck(midi_freq(note + 12), beat * 0.4, 0.045, rng, 0.7, 6.0, 4))
        buf = reverb(buf, 0.16, 1.4, 5200.0, rng)

    elif genre == "hiphop":
        for bar in range(bars):
            chord, root = bar_chord(bar)
            low = root - 12
            add(buf, time_at(bar, 0.0), bass(midi_freq(low), beat * 2.4, 0.3, "808"))
            add(buf, time_at(bar, 2.5), bass(midi_freq(low + 7), beat * 1.5, 0.24, "808"))
            for position in (0.5, 2.0):
                for note in chord:
                    add(buf, time_at(bar, position), rhodes(midi_freq(note), beat * 1.2, 0.11, rng))
            if drums_on(bar):
                for position in (0.0, 1.75, 2.5):
                    add(buf, time_at(bar, position), kick(0.46, 45.0))
                add(buf, time_at(bar, 1.0), snare(0.26))
                add(buf, time_at(bar, 3.0), snare(0.28))
                for step in range(8):
                    add(buf, time_at(bar, step * 0.5), hat(0.07 if step % 2 else 0.05))
                if bar % 2 == 1:
                    add(buf, time_at(bar, 3.75), hat(0.05))
            if bar >= 2 and bar != break_bar:
                for step, position in enumerate((0.0, 1.5, 2.75)):
                    if (bar + step) % 3 != 0:
                        add(buf, time_at(bar, position),
                            pluck(midi_freq(chord[step % len(chord)] + 12), beat * 1.4, 0.08, rng, 0.4, 3.4))
        add(buf, 0.0, vinyl_noise(duration, 0.008), 1.0)
        buf = reverb(buf, 0.14, 1.3, 4600.0, rng)

    elif genre == "electronic":
        for bar in range(bars):
            chord, root = bar_chord(bar)
            for note in chord:
                add(buf, bar * bar_len, pad(midi_freq(note), bar_len, 0.075, rng, 0.2, 0.4, 3400.0))
            add(buf, bar * bar_len, pad(midi_freq(root - 24), bar_len, 0.12, rng, 0.1, 0.3, 500.0, 0.002))
            if bar == break_bar - 1:
                add(buf, bar * bar_len, riser(bar_len, 0.1))
            if drums_on(bar):
                for position in range(4):
                    add(buf, time_at(bar, float(position)), kick(0.44, 50.0))
                add(buf, time_at(bar, 1.0), clap(0.22))
                add(buf, time_at(bar, 3.0), clap(0.22))
                for step in range(8):
                    add(buf, time_at(bar, step * 0.5), hat(0.07, open_hat=(step % 2 == 1)))
            for step in range(8):
                note = root - 12 + (12 if step % 4 == 3 else 0)
                add(buf, time_at(bar, step * 0.5), bass(midi_freq(note), beat * 0.42, 0.16, "saw"))
            if bar != break_bar:
                arp = (chord[0], chord[1], chord[2], chord[0] + 12, chord[1] + 12, chord[2] + 12)
                for step in range(16):
                    note = arp[step % len(arp)] + 12
                    add(buf, time_at(bar, step * 0.25), pluck(midi_freq(note), beat * 0.22, 0.045, rng, 0.55, 7.0, 4))
        buf = reverb(buf, 0.18, 1.5, 5600.0, rng)

    elif genre == "acoustic":
        finger_pattern = (0.0, 0.5, 1.0, 1.75, 2.5, 3.0, 3.5)
        for bar in range(bars):
            chord, root = bar_chord(bar)
            add(buf, time_at(bar, 0.0), pluck(midi_freq(root - 12), beat * 1.9, 0.24, rng, 0.38, 2.8, 6))
            add(buf, time_at(bar, 2.0), pluck(midi_freq(root - 5), beat * 1.4, 0.14, rng, 0.34, 3.0, 6))
            for index, position in enumerate(finger_pattern[1:], start=1):
                note = chord[index % len(chord)] + (12 if index % 3 == 0 else 0)
                add(buf, time_at(bar, position), pluck(midi_freq(note), beat * 1.5, 0.12, rng, 0.62, 3.1, 7))
            if drums_on(bar):
                add(buf, time_at(bar, 0.0), kick(0.22, 62.0))
                add(buf, time_at(bar, 2.0), kick(0.2, 60.0))
                for position in (1.0, 3.0):
                    add(buf, time_at(bar, position), clap(0.1))
                for step in range(8):
                    if step % 2 == 0:
                        add(buf, time_at(bar, step * 0.5), shaker(0.05))
            if bar >= 3 and bar != break_bar:
                for step, position in enumerate((1.5, 2.75, 3.5)):
                    if (bar + step) % 2 == 0:
                        add(buf, time_at(bar, position),
                            pluck(midi_freq(melody_note(bar, step) + 12), beat * 1.2, 0.09, rng, 0.66, 2.8))
        buf = reverb(buf, 0.22, 1.8, 5000.0, rng)

    else:  # ambient
        for bar in range(bars):
            chord, root = bar_chord(bar)
            for note in chord:
                add(buf, bar * bar_len, pad(midi_freq(note), bar_len * 1.05, 0.12, rng, 0.9, 1.4, 2100.0, 0.006))
            add(buf, bar * bar_len, pad(midi_freq(root - 12), bar_len, 0.14, rng, 0.8, 1.2, 620.0, 0.002))
            if bar >= 1:
                for step in range(3):
                    position = (0.5 + step * 1.25 + (bar % 2) * 0.5) % 3.75
                    note = key + 24 + scale[(bar * 2 + step) % len(scale)] + (12 if step == 1 else 0)
                    add(buf, time_at(bar, position), bell(midi_freq(note), beat * 2.6, 0.07))
            if bar % 4 == 0:
                add(buf, bar * bar_len, bell(midi_freq(key + 36), bar_len * 0.8, 0.05))
        buf = reverb(buf, 0.46, 3.2, 3800.0, rng)

    # A tiny tail of room tone keeps the loop from ending dead.
    buf = buf[:total]
    fade_in = min(int(0.06 * SR), total // 4)
    if fade_in > 1:
        buf[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    fade_out = min(int(1.1 * SR), total // 3)
    if fade_out > 1:
        buf[-fade_out:] *= np.linspace(1.0, 0.0, fade_out) ** 1.2

    peak = float(np.max(np.abs(buf))) if buf.size else 0.0
    if peak > 0.0:
        buf *= PEAK / peak
    # Gentle saturation so phone speakers stay warm instead of harsh.
    buf = np.tanh(buf * 1.05) / math.tanh(1.05)
    buf *= PEAK / max(1e-9, float(np.max(np.abs(buf))))
    return buf.astype(np.float32), int(round(total / SR * 1000))


# --------------------------------------------------------------------------------------
# Encoding and catalogue output
# --------------------------------------------------------------------------------------


def find_ffmpeg(explicit: str | None) -> str:
    if explicit:
        return explicit
    env = os.environ.get("FFMPEG")
    if env:
        return env
    on_path = shutil.which("ffmpeg")
    if on_path:
        return on_path
    try:
        import imageio_ffmpeg  # type: ignore

        return imageio_ffmpeg.get_ffmpeg_exe()
    except Exception:
        sys.exit("ffmpeg was not found. Install it or set FFMPEG=/path/to/ffmpeg.")


def write_wav(path: str, samples: np.ndarray) -> None:
    import wave

    pcm = np.clip(samples, -1.0, 1.0)
    pcm = (pcm * 32767.0).astype("<i2")
    with wave.open(path, "wb") as handle:
        handle.setnchannels(1)
        handle.setsampwidth(2)
        handle.setframerate(SR)
        handle.writeframes(pcm.tobytes())


def encode(ffmpeg: str, wav: str, out: str, gain_db: float = 0.0) -> None:
    command = [
        ffmpeg, "-hide_banner", "-loglevel", "error", "-y",
        "-i", wav,
    ]
    if abs(gain_db) > 0.01:
        command += ["-af", f"volume={gain_db:.2f}dB"]
    command += [
        "-c:a", "aac", "-b:a", "64k", "-ar", str(SR), "-ac", "1",
        "-movflags", "+faststart", "-f", "mp4", out,
    ]
    subprocess.run(command, check=True)


def measure_loudness(ffmpeg: str, path: str) -> float | None:
    command = [ffmpeg, "-hide_banner", "-nostats", "-i", path, "-filter_complex", "ebur128=peak=true", "-f", "null", "-"]
    result = subprocess.run(command, capture_output=True, text=True)
    matches = re.findall(r"I:\s+(-?\d+(?:\.\d+)?)\s+LUFS", result.stderr)
    if not matches:
        return None
    return float(matches[-1])


def kotlin_catalog(entries: list[dict]) -> str:
    genre_names = {
        "lofi": "LOFI",
        "cinematic": "CINEMATIC",
        "upbeat": "UPBEAT",
        "hiphop": "HIPHOP",
        "electronic": "ELECTRONIC",
        "acoustic": "ACOUSTIC",
        "ambient": "AMBIENT",
    }
    lines = [
        "package com.cutedit.app.domain.music",
        "",
        "/** Moods used to filter the built-in sound library. */",
        "enum class MusicGenre(val label: String) {",
        '    LOFI("Chill"),',
        '    UPBEAT("Upbeat"),',
        '    CINEMATIC("Cinematic"),',
        '    HIPHOP("Hip-Hop"),',
        '    ELECTRONIC("Electronic"),',
        '    ACOUSTIC("Acoustic"),',
        '    AMBIENT("Ambient"),',
        "}",
        "",
        "/**",
        " * One instrumental that ships inside the app. [assetPath] is relative to the",
        " * assets folder and every track is an original instrumental synthesised for",
        " * CutEdit, so it can be used in exports without any music licence.",
        " */",
        "data class MusicTrack(",
        "    val id: String,",
        "    val title: String,",
        "    val genre: MusicGenre,",
        "    val bpm: Int,",
        "    val durationMs: Long,",
        "    val assetPath: String,",
        "    val artist: String = MusicCatalog.ARTIST,",
        ")",
        "",
        "object MusicCatalog {",
        '    const val ARTIST = "CutEdit Studio"',
        "",
        "    val tracks: List<MusicTrack> = listOf(",
    ]
    for entry in entries:
        lines += [
            "        MusicTrack(",
            f'            id = "{entry["id"]}",',
            f'            title = "{entry["title"]}",',
            f'            genre = MusicGenre.{genre_names[entry["genre"]]},',
            f'            bpm = {entry["bpm"]},',
            f'            durationMs = {entry["durationMs"]}L,',
            f'            assetPath = "{entry["assetPath"]}",',
            "        ),",
        ]
    lines += [
        "    )",
        "",
        "    val genres: List<MusicGenre> = MusicGenre.entries",
        "",
        "    fun track(id: String): MusicTrack? = tracks.firstOrNull { it.id == id }",
        "}",
        "",
    ]
    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", help="asset folder, e.g. app/src/main/assets/music")
    parser.add_argument("--catalog", help="Kotlin catalogue path")
    parser.add_argument("--ffmpeg", help="ffmpeg binary")
    parser.add_argument("--target-lufs", type=float, default=-16.0)
    args = parser.parse_args()

    ffmpeg = find_ffmpeg(args.ffmpeg)
    out_dir = os.path.abspath(args.output)
    os.makedirs(out_dir, exist_ok=True)
    catalog_path = args.catalog or os.path.abspath(
        os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "java",
                     "com", "cutedit", "app", "domain", "music", "MusicCatalog.kt")
    )
    os.makedirs(os.path.dirname(catalog_path), exist_ok=True)

    entries: list[dict] = []
    temp_dir = os.path.join(out_dir, ".wav")
    os.makedirs(temp_dir, exist_ok=True)
    try:
        for index, spec in enumerate(SPECS, start=1):
            title, genre, bpm, key, prog_index, seed = spec
            identifier = slug(title)
            print(f"[{index:02d}/{len(SPECS)}] {title} ({genre}, {bpm} BPM)")
            rng = np.random.default_rng(seed)
            samples, duration_ms = render(spec, rng)
            wav_path = os.path.join(temp_dir, f"{identifier}.wav")
            write_wav(wav_path, samples)
            out_path = os.path.join(out_dir, f"{identifier}.m4a")
            encode(ffmpeg, wav_path, out_path)
            loudness = measure_loudness(ffmpeg, out_path)
            if loudness is not None and abs(loudness - args.target_lufs) > 0.6:
                encode(ffmpeg, wav_path, out_path, gain_db=args.target_lufs - loudness)
                loudness = measure_loudness(ffmpeg, out_path)
            print(
                f"        {duration_ms / 1000:5.1f}s  "
                f"{(os.path.getsize(out_path) // 1024):4d} KiB  "
                f"{loudness if loudness is None else round(loudness, 1)} LUFS"
            )
            entries.append({
                "id": identifier,
                "title": title,
                "genre": genre,
                "bpm": bpm,
                "durationMs": duration_ms,
                "assetPath": f"music/{identifier}.m4a",
                "lufs": loudness,
            })
    finally:
        shutil.rmtree(temp_dir, ignore_errors=True)

    with open(os.path.join(out_dir, "library.json"), "w", encoding="utf-8") as handle:
        json.dump({"artist": ARTIST, "tracks": entries}, handle, indent=2)
    with open(catalog_path, "w", encoding="utf-8") as handle:
        handle.write(kotlin_catalog(entries))

    total_bytes = sum(os.path.getsize(os.path.join(out_dir, entry["assetPath"].split("/")[-1]))
                      for entry in entries)
    print(f"\n{len(entries)} tracks, {total_bytes / (1024 * 1024):.1f} MiB")
    print(f"Catalogue: {os.path.abspath(catalog_path)}")


if __name__ == "__main__":
    main()
