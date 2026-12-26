"""python tools/ai_playground/chess/sounds.py <assets folder> [name...]: makes the living chess game's sounds, all of them or the
named ones, and the sounds.json that lists them.

Nothing here is recorded. Stone and metal are sums of modes that ring down at their own pace, everything that moves or
crumbles is noise whose spectrum changes as it goes, and all of it stands in the same small open court. Each file has its
own seed, so a sound comes out the same every time and doesn't change when another one is worked on.

Needs numpy, scipy and an ffmpeg with libvorbis.
"""
import json
import os
import subprocess
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
TAU = 2 * np.pi
SPACE = 'es_examples_chess'


# ---- time and level

def count(seconds):
    return int(round(seconds * SR))


def clock(seconds):
    return np.arange(count(seconds)) / SR


def silence(seconds):
    return np.zeros(count(seconds))


def lay(out, sound, at=0.0, gain=1.0):
    """Adds a sound to another from `at` seconds on; what hangs over the end is dropped."""
    first = count(at)
    n = min(len(sound), len(out) - first)
    if n > 0:
        out[first:first + n] += gain * sound[:n]
    return out


def fall(t, t60):
    """Dying away by 60 dB in `t60` seconds."""
    return np.exp(-6.908 * np.maximum(t, 0) / t60)


def ease(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def level(x):
    return x / (np.max(np.abs(x)) + 1e-12)


def drive(x, amount):
    """Presses the loudest down towards the rest, which makes a sound denser."""
    return np.tanh(amount * level(x)) / np.tanh(amount)


# ---- filters

def lowpass(x, f, order=2):
    return sosfilt(butter(order, f, 'low', fs=SR, output='sos'), x)


def highpass(x, f, order=2):
    return sosfilt(butter(order, f, 'high', fs=SR, output='sos'), x)


def band(f, centre, octaves):
    """A hill in the spectrum, `octaves` from its top to where it is 0.6 as high."""
    return np.exp(-0.5 * (np.log2(np.maximum(f, 1) / centre) / octaves) ** 2)


# ---- what sounds are made of

def ring(freqs, gains, t60s, seconds, bend=None):
    """Modes struck at once; `bend` multiplies their pitches as time goes."""
    t = clock(seconds)
    turn = TAU * (t if bend is None else np.cumsum(bend) / SR)
    out = np.zeros(len(t))
    for f, g, d in zip(freqs, gains, t60s):
        if 20 < f < 17500:
            out += g * np.sin(f * turn) * fall(t, d)
    return out * ease((seconds - t) / (0.15 * seconds))


def burst(rng, t60, low=200, high=16000):
    """The short noise of two hard things touching."""
    t = clock(min(t60 * 1.3, 0.5))
    x = rng.normal(size=len(t)) * fall(t, t60)
    return level(lowpass(highpass(x, low), high))


STONE = np.array([1, 1.47, 1.93, 2.58, 3.11, 3.89, 4.72, 5.66, 6.91, 8.2, 9.7, 11.9])


def stone(rng, f0, t60=0.07, hard=0.6):
    """A knock on a piece of marble whose lowest mode is `f0`; `hard` is how sharp the contact is."""
    ratio = STONE * rng.uniform(0.94, 1.06, len(STONE))
    gains = rng.uniform(0.35, 1, len(STONE)) * rng.choice([-1, 1], len(STONE)) * ratio ** (1.2 * hard - 1.7)
    out = ring(f0 * ratio, gains, t60 * ratio ** -0.75, t60 * 1.1)
    lay(out, burst(rng, 0.004 + 0.004 * (1 - hard), 1200 * hard + 300, 5000 + 11000 * hard), 0, 1.3 * hard)
    return level(out)


PLATE = np.array([1, 1.41, 1.87, 2.31, 2.76, 3.42, 4.1, 5.4, 6.3, 7.52, 8.93, 10.4])
BLADE = np.array([1, 1.94, 2.756, 3.87, 5.404, 6.2, 8.933, 10.1, 13.34, 15.2])


def metal(rng, f0, t60, ratios=PLATE, tilt=0.6, beat=0.003, seconds=None, bend=None):
    """A struck piece of metal. Every mode is two close ones, which is what makes metal shimmer."""
    ratio = ratios * rng.uniform(0.975, 1.025, len(ratios))
    gains = rng.uniform(0.4, 1, len(ratios)) * rng.choice([-1, 1], len(ratios)) * ratio ** -tilt
    split = 1 + beat * rng.uniform(0.3, 1, len(ratios))
    t60s = t60 * ratio ** -0.45
    return level(ring(np.concatenate([f0 * ratio, f0 * ratio * split]), np.concatenate([gains, 0.6 * gains]),
                      np.concatenate([t60s, 0.85 * t60s]), seconds or t60 * 0.9, bend))


def thump(high, low, t60, drop=0.03):
    """Weight landing: a low tone whose pitch drops."""
    t = clock(t60 * 1.1)
    f = low + (high - low) * np.exp(-t / drop)
    return np.sin(TAU * np.cumsum(f) / SR) * fall(t, t60) * ease(t / 0.002) * ease((t[-1] - t) / (0.2 * t[-1]))


def air(rng, n, shape, window=1024, loop=False):
    """`n` samples of noise with the spectrum `shape(t, f)`. With `loop` its end runs on into its start; `n` must then be
    whole steps of a quarter window."""
    hop = window // 4
    frames = n // hop if loop else n // hop + 5
    first = 0 if loop else -window + hop
    f = np.fft.rfftfreq(window, 1 / SR)
    t = (first + np.arange(frames) * hop + window / 2) / SR
    if loop:
        t %= n / SR
    spectra = rng.normal(size=(frames, len(f))) + 1j * rng.normal(size=(frames, len(f)))
    spectra *= shape(t[:, None], f[None, :])
    spectra[:, 0] = 0
    pieces = np.fft.irfft(spectra, window, axis=1) * np.hanning(window + 1)[:-1] * np.sqrt(window / 3)
    if loop:
        out = np.zeros(n)
        at = (np.arange(frames)[:, None] * hop + np.arange(window)) % n
        np.add.at(out, at, pieces)
        return out
    out = np.zeros(frames * hop + window)
    for k in range(frames):
        out[k * hop:k * hop + window] += pieces[k]
    return out[-first:n - first]


def rough(rng, n, rate, depth):
    """An uneven level around 1, changing about `rate` times a second."""
    x = lowpass(rng.normal(size=n + SR // 2), rate, 1)[SR // 2:]
    x = np.exp(depth * x / (np.std(x) + 1e-12))
    return x / np.mean(x)


def logspan(rng, low, high, n=None):
    return np.exp(rng.uniform(np.log(low), np.log(high), n))


def scatter(rng, out, times, low, high, t60=(0.03, 0.07), gain=1.0, hard=0.8, fade=None):
    """Many small knocks. `fade(t)` is how loud one at that time is."""
    for at in times:
        f0 = logspan(rng, low, high)
        loud = gain * rng.lognormal(-0.3, 0.6) * (fade(at) if fade else 1)
        lay(out, stone(rng, f0, rng.uniform(*t60) * (low / f0) ** 0.25, hard), at, loud)
    return out


def landing(rng, out, at, size, gain):
    """A chunk falling on the floor: it bounces, and every bounce shakes smaller bits off it."""
    f0 = 330 / size
    gap = rng.uniform(0.09, 0.15) * size ** 0.3
    for bounce in range(4):
        lay(out, stone(rng, f0 * rng.uniform(0.9, 1.15), 0.1 * size ** 0.4, 0.62), at, gain)
        lay(out, thump(170 / size ** 0.5, 85 / size ** 0.5, 0.09 * size), at, 0.75 * gain * size)
        scatter(rng, out, at + rng.exponential(0.03, 4), 1700, 6000, gain=0.2 * gain)
        at += gap
        gap *= rng.uniform(0.45, 0.6)
        gain *= rng.uniform(0.38, 0.52)
    return out


def _court():
    """What the court gives back: a few walls, then a short tail that loses its highs first."""
    rng = np.random.default_rng(64)
    n = count(1.3)
    tail = air(rng, n, lambda t, f: 10 ** (-3 * np.maximum(t, 0) / (0.95 / (1 + (f / 3500) ** 1.1)))
               * band(f, 900, 2.2), 512)
    tail *= ease(clock(1.3) / 0.03)
    walls = np.zeros(n)
    for at, g in ((0.0071, 0.5), (0.0113, -0.42), (0.0174, 0.36), (0.0236, 0.3), (0.0317, -0.25), (0.0431, 0.2)):
        walls[count(at)] += g
    out = lowpass(walls, 5200, 1) + 0.055 * tail
    return out / np.sqrt(np.sum(out ** 2))


COURT = _court()


def court(x, wet, dry=1.0):
    return dry * x + wet * fftconvolve(x, COURT)[:len(x)]


# ---- steps

def step_light(rng, v):
    f0 = (1050, 1290, 880, 1480, 1170)[v]
    toe = (0.021, 0.013, 0.030, 0.017, 0.025)[v]
    out = silence(0.21)
    lay(out, stone(rng, f0, 0.075, 0.7), 0, 1)
    lay(out, stone(rng, f0 * 1.31, 0.05, 0.85), toe, (0.5, 0.65, 0.4, 0.55, 0.7)[v])
    lay(out, thump(260, 165, 0.07, 0.012), 0, 0.35)
    lay(out, metal(rng, logspan(rng, 4300, 6200), 0.09, PLATE[:5]), toe + 0.014, 0.26)
    scatter(rng, out, toe + rng.uniform(0, 0.05, 7), 3500, 8000, (0.01, 0.02), 0.09)
    return court(drive(out, 2), 0.22)


def step_heavy(rng, v):
    low = (52, 47, 57, 49)[v]
    t = clock(0.52)
    out = silence(0.52)
    lay(out, thump(low * 1.9, low, 0.38, 0.028), 0, 1.25)
    lay(out, stone(rng, (205, 178, 232, 190)[v], 0.18, 0.4), 0, 1.15)
    lay(out, stone(rng, (540, 610, 470, 700)[v], 0.08, 0.65), 0.004, 0.75)
    # the foot takes its load and grinds what lies under it
    grind = air(rng, len(t), lambda t, f: band(f, 520 - 500 * t, 0.9) + 0.35 * band(f, 2600, 0.7), 512)
    grind *= rough(rng, len(t), 55, 0.9) * ease((t - 0.015) / 0.05) * fall(t - 0.06, (0.34, 0.42, 0.3, 0.38)[v])
    lay(out, level(grind), 0, 0.4)
    scatter(rng, out, 0.05 + rng.exponential(0.08, 26), 1800, 6500, (0.015, 0.035), 0.24, 0.8, lambda at: fall(at, 0.6))
    return court(drive(out, 1.7), 0.2)


def hoof(rng, v):
    f0 = (760, 690, 850, 930)[v]
    out = silence(0.19)
    # hollow: two strong modes of the cup and little between them
    cup = ring(f0 * np.array([1, 1.63, 2.71, 4.3, 6.4]), [1, 0.62, 0.3, 0.2, 0.12],
               np.array([0.085, 0.06, 0.035, 0.025, 0.015]), 0.12)
    rim = (0.0045, 0.007, 0.0035, 0.006)[v]
    lay(out, stone(rng, f0 * 2.9, 0.028, 0.95), 0, 0.6)
    lay(out, cup, rim, 1)
    lay(out, burst(rng, 0.006, 900, 9000), rim, 0.45)
    lay(out, thump(310, 205, 0.055, 0.01), rim, 0.5)
    scatter(rng, out, 0.03 + rng.uniform(0, 0.05, 4), 3500, 7000, (0.01, 0.02), 0.08)
    return court(drive(out, 2), 0.24)


def glide(rng, v):
    n = 276 * 256
    length = n / SR
    turn = lambda t, k, p: np.sin(TAU * (k * t / length + p))
    p = rng.uniform(size=8)
    out = air(rng, n, lambda t, f: (1 + 0.3 * turn(t, 1, p[0]) + 0.2 * turn(t, 3, p[1]))
              * band(f, 430 * 2 ** (0.35 * turn(t, 2, p[2])), 0.85) * np.minimum(1, (f / 180) ** 2), 1024, True)
    # threads brushing over the floor: thin, high, and never even
    cloth = air(rng, n, lambda t, f: (0.75 + 0.35 * turn(t, 2, p[3]) + 0.25 * turn(t, 5, p[4]))
                * band(f, 3100 * 2 ** (0.3 * turn(t, 3, p[5])), 0.62), 256, True)
    flutter = np.fft.rfft(rng.normal(size=n))
    f = np.fft.rfftfreq(n, 1 / SR)
    flutter = np.fft.irfft(flutter * (f < 38) * (f > 3), n)
    cloth *= np.exp(0.45 * np.tanh(flutter / np.std(flutter)))
    return out + 0.33 * cloth


def armour(rng, v):
    out = silence(0.36)
    times = ([0, 0.052, 0.094, 0.171], [0, 0.034, 0.118, 0.149, 0.196], [0, 0.071, 0.102, 0.158])[v]
    f0 = (1250, 1560, 1010)[v]
    for k, at in enumerate(times):
        last = k == len(times) - 1
        loud = 1 if last else rng.uniform(0.35, 0.6)
        pitch = f0 * (0.72 if last else rng.uniform(0.95, 1.7))
        lay(out, metal(rng, pitch, 0.2 if last else 0.13, tilt=0.4, beat=0.012), at, 0.6 * loud)
        lay(out, stone(rng, pitch * 0.62, 0.06, 0.6), at, 0.7 * loud)
    t = clock(0.36)
    slide = air(rng, len(t), lambda t, f: band(f, 2100 + 4000 * t, 0.6), 256)
    slide *= rough(rng, len(t), 70, 0.7) * np.interp(t, [0, 0.03, times[-1], times[-1] + 0.03], [0, 1, 0.8, 0])
    lay(out, slide, 0, 0.075)
    lay(out, thump(240, 130, 0.08), times[-1], 0.45)
    return court(drive(out, 2), 0.2)


# ---- weapons

def draw(rng, v):
    seconds = 0.62
    t = clock(seconds)
    leaves = (0.17, 0.23)[v]
    up = (3000, 2300)[v]
    scrape = air(rng, len(t), lambda t, f: band(f, up * 2 ** (1.3 * np.clip(t / leaves, 0, 1.2)), 0.28)
                 + 0.4 * band(f, 2.2 * up * 2 ** (0.8 * np.clip(t / leaves, 0, 1.2)), 0.3), 256)
    scrape *= rough(rng, len(t), 90, 0.45) * ease(t / 0.03) * ease((leaves + 0.03 - t) / 0.05)
    out = 0.13 * scrape
    # the blade already sings while it is pulled, and is let go as it leaves
    f0 = (1420, 1180)[v]
    song = metal(rng, f0, 2.0, BLADE[:7], 0.0, 0.004, seconds, 1 + 0.012 * (1 - np.exp(-t / 0.08)))
    lay(out, song * (0.25 * ease(t / leaves) + 0.75 * ease((t - leaves + 0.012) / 0.02)) * fall(t - leaves, 1.3), 0, 0.95)
    lay(out, stone(rng, 1900, 0.03, 0.9), 0, 0.22)
    lay(out, burst(rng, 0.008, 3000), leaves, 0.18)
    return court(out, 0.25)


def whoosh(rng, seconds, peak, low, high, width, sharp=2.0):
    """Air parted by something passing: pitch and level climb to `peak` and drop behind it."""
    t = clock(seconds)
    near = lambda t: np.exp(-np.abs((t - peak) / np.where(t < peak, peak * 0.55, (seconds - peak) * 0.4)) ** sharp)
    out = air(rng, len(t), lambda t, f: band(f, low * (high / low) ** near(t), width), 512)
    return level(out * near(t) ** 1.5 * ease(t / 0.01) * ease((seconds - t) / 0.05))


def swing(rng, v):
    seconds, peak, low, high, width = ((0.34, 0.14, 420, 1500, 0.5), (0.31, 0.11, 560, 2100, 0.45),
                                       (0.47, 0.21, 150, 620, 0.6))[v]
    out = whoosh(rng, seconds, peak, low, high, width)
    # the note an edge has in the wind
    lay(out, whoosh(rng, seconds, peak, low * 1.7, high * 1.9, 0.09), 0, (0.4, 0.5, 0.25)[v])
    if v == 2:
        lay(out, whoosh(rng, seconds, peak + 0.02, 65, 160, 0.5), 0, 0.8)
        out *= 1 + 0.25 * np.sin(TAU * 23 * clock(seconds))
    return court(out, 0.15)


def slash(rng, v):
    seconds = 0.68
    apart = (0.085, 0.062)[v]
    out = silence(seconds)
    t = clock(seconds)
    for k, at in enumerate((0, apart)):
        high = ((5200, 6600), (6100, 4700))[v][k]
        lay(out, whoosh(rng, 0.2, 0.045, 1500, high, 0.42), at, (0.85, 1)[k])
        lay(out, whoosh(rng, 0.2, 0.05, 500, 1500, 0.5), at, 0.4)
        f0 = ((1740, 2090), (1980, 1610))[v][k]
        bend = 1 + 0.02 * np.exp(-t / 0.05)
        song = metal(rng, f0, 1.7, BLADE[:7], 0.1, 0.005, seconds, bend)
        lay(out, song * ease(t / 0.012), at + 0.035, 0.75)
    return court(out, 0.28)


def bash(rng, v):
    out = silence(0.45)
    f0 = (235, 290)[v]
    lay(out, burst(rng, 0.035, 300, 8000), 0, 1.0)
    lay(out, thump(190, 78, 0.17, 0.018), 0, 1.0)
    lay(out, stone(rng, (410, 480)[v], 0.09, 0.7), 0, 0.8)
    # a shield is a dish held by an arm: it clangs, but not for long
    lay(out, metal(rng, f0, 0.5, np.concatenate([PLATE, PLATE[4:] * 2.3]), 0.1, 0.01, 0.42), 0.001, 1.5)
    lay(out, stone(rng, (1500, 1250)[v], 0.05, 0.9), (0.019, 0.027)[v], 0.4)
    scatter(rng, out, 0.03 + rng.exponential(0.06, 22), 1800, 6500, (0.02, 0.04), 0.13, 0.85, lambda at: fall(at, 0.7))
    return court(drive(out, 2.2), 0.22)


# ---- stone breaking

def shatter(rng, v):
    seconds = 1.85
    t = clock(seconds)
    crack = silence(seconds)
    body = (225, 188, 262, 205)[v]
    # the whole band at once, its highs gone within milliseconds, then the splits running on from it
    lay(crack, burst(rng, 0.014, 1500, 17000), 0, 1.9)
    lay(crack, burst(rng, 0.05, 500, 6000), 0, 1.5)
    lay(crack, burst(rng, 0.15, 120, 1600), 0, 0.8)
    splits = np.cumsum(rng.uniform(0.006, (0.017, 0.012, 0.022, 0.014)[v], 8))
    for k, at in enumerate(splits):
        lay(crack, burst(rng, 0.018, 900, 15000), at, 1.3 * 0.83 ** k)
        lay(crack, stone(rng, logspan(rng, 700, 2600), 0.07, 0.95), at, 1.1 * 0.87 ** k)
    lay(crack, stone(rng, body, 0.32, 0.5), 0, 1.0)
    lay(crack, stone(rng, body * 2.37, 0.18, 0.8), 0.003, 1.1)
    lay(crack, thump(150, (50, 45, 56, 48)[v], 0.36, 0.035), 0, 1.2)
    # the statue coming apart
    scatter(rng, crack, 0.01 + rng.exponential(0.09, 180), 800, 5200, (0.03, 0.08), 0.5, 0.85, lambda at: fall(at, 1.4))
    # its chunks landing, the big ones first, a few of them much harder than the rest
    falling = silence(seconds)
    sizes = np.sort(rng.uniform(0.35, 1.25, (11, 8, 14, 10)[v]))[::-1]
    for k, size in enumerate(sizes):
        at = 0.16 + (0.75, 0.68, 0.82, 0.7)[v] * (k + rng.uniform(-0.35, 0.7)) / len(sizes)
        landing(rng, falling, max(at, 0.13), size, rng.lognormal(-0.1, 0.3) * size ** 0.3 * fall(at, 5))
    # pebbles skipping away
    scatter(rng, falling, 0.2 + rng.gamma(2.4, 0.22, 210), 1900, 7500, (0.03, 0.08), 0.34, 0.85, lambda at: fall(at, 4.2))
    dust = air(rng, len(t), lambda t, f: band(f, 3600 - 900 * t, 1.1) + 0.6 * band(f, 700, 0.8), 512)
    lay(falling, dust * rough(rng, len(t), 40, 0.35) * ease(t / 0.09) * fall(t, 2.2), 0, 0.055)
    rumble = air(rng, len(t), lambda t, f: band(f, 95, 0.6), 2048)
    lay(falling, level(rumble) * rough(rng, len(t), 12, 0.3) * ease(t / 0.05) * fall(t, 1.9), 0, 0.5)
    out = drive(drive(crack, 2.6) + 0.75 * drive(falling, 2.4), 1.3)
    # pressed this hard the first blow is no louder than what follows it, and it has to be
    return court(out * (1 + 0.6 * np.exp(-t / 0.012)), 0.24)


def rubble(rng, v):
    seconds = 2.0
    t = clock(seconds)
    out = silence(seconds)
    for k in range((8, 11)[v]):
        at = 0.02 + 0.8 * (k / 10) ** 1.25 + rng.uniform(0, 0.05)
        landing(rng, out, at, rng.uniform(0.35, (0.95, 0.75)[v]), rng.uniform(0.35, 0.75) * fall(at, 2.6))
    scatter(rng, out, rng.gamma(2.0, 0.2, 170), 1300, 5500, (0.025, 0.06), 0.26, 0.75, lambda at: fall(at, 3.2))
    # what is left runs out as sand: so many grains that they are a hiss, finer as it goes
    grains = air(rng, len(t), lambda t, f: band(f, 3000 + 1700 * t, 0.75), 256)
    grains *= rough(rng, len(t), 130, 0.75) * ease((t - 0.1) / 0.5) * fall(t - 0.65, (2.0, 2.4)[v]) * ease((seconds - t) / 0.7)
    lay(out, grains, 0, 0.08)
    slide = air(rng, len(t), lambda t, f: band(f, 330 + 160 * t, 0.9), 1024)
    lay(out, slide * rough(rng, len(t), 24, 0.6) * ease(t / 0.06) * fall(t, 1.8), 0, 0.17)
    return court(drive(out, 1.8), 0.2)


def quake(rng, v):
    seconds = 1.5
    t = clock(seconds)
    out = silence(seconds)
    apart = (0.058, 0.094)[v]
    for at, loud, low in ((0, 0.85, (41, 37)[v]), (apart, 1, (36, 43)[v])):
        lay(out, thump(low * 3.6, low, 1.0, 0.045), at, 1.3 * loud)
        lay(out, thump(low * 5, low * 2.05, 0.3, 0.03), at, 0.7 * loud)
        lay(out, burst(rng, 0.1, 90, 2400), at, 1.3 * loud)
        lay(out, burst(rng, 0.014, 1000, 12000), at, 0.8 * loud)
        lay(out, stone(rng, low * 4.3, 0.3, 0.45), at, 1.2 * loud)
    scatter(rng, out, apart + 0.02 + rng.gamma(1.8, 0.17, 95), 700, 4800, (0.03, 0.06), 0.3, 0.75, lambda at: fall(at, 2.2))
    rumble = air(rng, len(t), lambda t, f: band(f, 62, 0.55) + 0.5 * band(f, 230, 0.8), 2048)
    lay(out, level(rumble) * rough(rng, len(t), 11, 0.35) * ease(t / 0.08) * fall(t, 2.6), 0, 1.0)
    return court(drive(out, 2.4), 0.2)


def rise(rng, v):
    seconds = 1.35
    settled = (0.98, 1.05, 0.93)[v]
    t = clock(seconds)
    out = silence(seconds)
    climb = lambda t: np.clip(t / settled, 0, 1)
    # stone dragged on stone sticks and slips; the slips come faster as it climbs
    at = 0.0
    while at < settled - 0.03:
        loud = (0.35 + 0.65 * climb(at)) * ease(at / 0.12) * rng.lognormal(-0.1, 0.35)
        pitch = (290, 245, 335)[v] * 2 ** (1.3 * climb(at)) * rng.uniform(0.93, 1.07)
        lay(out, stone(rng, pitch, 0.075, 0.35), at, 0.34 * loud)
        at += rng.uniform(0.6, 1.4) / ((21, 17, 26)[v] * (1 + 1.5 * climb(at)))
    grind = air(rng, len(t), lambda t, f: band(f, 360 * 2 ** (1.5 * climb(t)), 0.5)
                + 0.4 * band(f, 1700 * 2 ** (0.8 * climb(t)), 0.5), 512)
    grind *= rough(rng, len(t), 48, 0.75) * ease(t / 0.15) * ease((settled - t) / 0.05) * (0.55 + 0.45 * climb(t))
    lay(out, grind, 0, 0.34)
    deep = air(rng, len(t), lambda t, f: band(f, 78, 0.5), 2048)
    lay(out, level(deep) * ease(t / 0.2) * ease((settled + 0.05 - t) / 0.15), 0, 0.13)
    scatter(rng, out, rng.uniform(0.1, settled, 45), 2200, 6500, (0.015, 0.035), 0.08)
    lay(out, stone(rng, (430, 380, 500)[v], 0.15, 0.6), settled, 1.0)
    lay(out, stone(rng, (1010, 900, 1190)[v], 0.07, 0.8), settled + 0.013, 0.55)
    lay(out, thump(150, 66, 0.2), settled, 0.95)
    scatter(rng, out, settled + 0.03 + rng.exponential(0.06, 9), 2200, 6000, (0.02, 0.035), 0.11)
    return court(drive(out, 1.6), 0.24)


# ---- magic

GLASS = np.array([1, 2.32, 4.25, 6.63, 9.38])


def glass(rng, f0, t60):
    return level(metal(rng, f0, t60, GLASS, 0.9, 0.002))


def charge(rng, v):
    seconds = 1.06
    t = clock(seconds)
    gone = ease((seconds - t) / 0.07)
    whole = np.clip(t / 0.98, 0, 1)
    out = silence(seconds)
    # rubbed glass, four rims climbing together
    for f0, g, late in ((330, 1, 0), (495, 0.8, 0.05), (742.5, 0.7, 0.12), (990, 0.5, 0.2)):
        for apart in (-1, 0, 1):
            f = f0 * 2 ** (1.25 * whole ** 1.7 + apart * 0.004)
            turn = TAU * np.cumsum(f) / SR + rng.uniform(0, TAU)
            tone = sum(a * np.sin(r * turn) for r, a in ((1, 1), (2.32, 0.3), (4.25, 0.12)))
            lay(out, tone * ease((t - late) / 0.3), 0, 0.12 * g)
    flicker = np.sin(TAU * np.cumsum(6 + 22 * whole ** 1.5) / SR)
    out *= (0.72 + 0.28 * flicker) * (0.2 + 0.8 * whole ** 1.8)
    # sparks, ever more of them
    for at in 0.96 * ((np.arange(52) + rng.uniform(0, 1, 52)) / 52) ** 0.65:
        f0 = 660 * 2 ** (rng.choice([0, 2, 5, 7, 9, 12, 14]) / 12 + 1.25 * (at / 0.98) ** 1.7 + 1)
        lay(out, glass(rng, f0, rng.uniform(0.12, 0.3)), at, 0.16 * (0.3 + at) * rng.uniform(0.4, 1))
    wind = air(rng, len(t), lambda t, f: band(f, 700 * 2 ** (3.2 * np.clip(t, 0, 1)), 0.4), 512)
    lay(out, wind * whole ** 2.2, 0, 0.17)
    return court(out * gone, 0.3) * ease((seconds - t) / 0.04)


def levitate(rng, v):
    seconds = 1.3
    t = clock(seconds)
    out = silence(seconds)
    # a fifth with its neighbours rubbing against it
    for f0, g in ((110, 1), (164.8, 0.75), (174.6, 0.5), (233.1, 0.45), (329.6, 0.3), (349.2, 0.16)):
        for apart in (-0.05, 0.06):
            sway = 0.1 * ease((t - 0.2) / 0.6) * np.sin(TAU * rng.uniform(4.2, 5.6) * t + rng.uniform(0, TAU))
            f = f0 * 2 ** ((apart + 0.9 * (t / seconds) ** 1.4 + sway) / 12)
            turn = TAU * np.cumsum(f) / SR + rng.uniform(0, TAU)
            for h in range(1, 9):
                lay(out, np.sin(h * turn), 0, g / h ** 1.1 * (0.25 + band(f0 * h, 290, 0.7) + 0.35 * band(f0 * h, 900, 0.35)))
    out = level(out) * (0.86 + 0.14 * np.sin(TAU * np.cumsum(7 + 3 * t) / SR))
    breath = air(rng, len(t), lambda t, f: band(f, 620 + 300 * t, 0.5) + 0.3 * band(f, 3500, 0.5), 1024)
    lay(out, breath, 0, 0.045)
    out *= ease(t / 0.17) * ease((seconds - t) / 0.38)
    return court(out, 0.3) * ease((seconds - t) / 0.1)


def light_burst(rng, v):
    seconds = 1.6
    t = clock(seconds)
    out = silence(seconds)
    bloom = air(rng, len(t), lambda t, f: band(f, 1700 + 6200 * np.exp(-np.maximum(t, 0) / 0.22), 0.8), 512)
    lay(out, bloom * ease(t / 0.014) * (0.75 * fall(t, 0.8) + 0.25 * fall(t, 2.2)), 0, 0.62)
    # D major, wide open, every note a glass one and none quite at the same time
    for f0, g in ((293.7, 0.8), (440, 0.7), (587.3, 1), (740, 0.8), (880, 0.8), (1174.7, 0.7), (1480, 0.5), (1760, 0.45),
                  (2349, 0.35), (2960, 0.22)):
        lay(out, metal(rng, f0, rng.uniform(2.0, 2.8), GLASS, 1.0, 0.006, 1.55), rng.uniform(0, 0.03), 0.3 * g)
    for at in rng.exponential(0.28, 34):
        lay(out, glass(rng, 1174.7 * 2 ** (rng.choice([0, 4, 7, 12, 16, 19]) / 12), rng.uniform(0.15, 0.4)),
            0.03 + at, 0.2 * fall(at, 2.6))
    lay(out, thump(170, 43, 0.75, 0.05), 0, 1.0)
    lay(out, thump(260, 88, 0.3, 0.03), 0, 0.4)
    lay(out, burst(rng, 0.05, 120, 1200), 0, 0.3)
    return court(drive(out, 1.5), 0.35)


# ---- voices, bells and brass

def notes(name):
    """'D3 A3' as frequencies."""
    keys = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}
    return [440 * 2 ** ((keys[n[0]] + n.count('#') - n.count('b') + 12 * int(n[-1]) - 57) / 12) for n in name.split()]


def harmonics(turn, gain, last):
    """The overtones of a tone at the phase `turn`; `gain(h, at)` is how loud the h-th is at the samples `at`, which it
    is asked for only now and then as it changes slowly."""
    now = np.arange(len(turn))
    at = np.append(now[::96], now[-1])
    step = np.exp(1j * turn)
    wave = np.ones(len(turn), complex)
    out = np.zeros(len(turn))
    for h in range(1, last + 1):
        wave *= step
        out += (wave * np.exp(1.7j * h * h)).imag * np.interp(now, at, gain(h, at))
    return out


def formants(f, open_):
    """How a throat shapes a voice, from 'oo' at 0 to 'ah' at 1."""
    out = 0.02 + 0.45 * band(f, 300, 0.7)
    for closed, wide, g, w in ((330, 690, 1, 0.33), (740, 1130, 0.7, 0.24), (2450, 2650, 0.22, 0.14),
                               (3300, 3500, 0.16, 0.12)):
        out = out + g * band(f, closed + (wide - closed) * open_, w)
    return out


def singer(rng, f, open_):
    """One voice that follows the pitch `f`."""
    t = np.arange(len(f)) / SR
    drift = np.interp(t, np.linspace(0, t[-1], 12), rng.normal(0, 0.05, 12))
    sway = 0.22 * ease((t - 0.25) / 0.7) * np.sin(TAU * rng.uniform(4.8, 5.8) * t + rng.uniform(0, TAU))
    f = f * 2 ** ((rng.normal(0, 0.06) + drift + sway) / 12)
    turn = TAU * np.cumsum(f) / SR
    return harmonics(turn, lambda h, at: formants(h * f[at], open_[at]) / h ** 0.75, int(5200 / np.min(f)))


BELL = ((0.5, 0.7, 1.0), (1, 0.75, 0.62), (1.19, 0.9, 0.52), (1.5, 0.35, 0.36), (2, 1, 0.42), (2.52, 0.4, 0.26),
        (2.67, 0.4, 0.24), (3.01, 0.45, 0.22), (4.08, 0.4, 0.15), (5.29, 0.3, 0.1), (6.6, 0.2, 0.07), (8.1, 0.12, 0.05))


def bell(rng, f0, t60, tilt=0.0, beat=0.0035):
    """A cast bell: its hum an octave under the note, and the minor third every such bell has."""
    ratio, gains, last = (np.array(k) for k in zip(*BELL))
    gains = gains * ratio ** -tilt
    split = 1 + beat * rng.uniform(0.4, 1, len(ratio))
    out = ring(np.concatenate([f0 * ratio, f0 * ratio * split]), np.concatenate([gains, 0.7 * gains]),
               np.concatenate([t60 * last, 0.9 * t60 * last]), t60)
    return level(out)


def promote(rng, v):
    seconds = 3.3
    t = clock(seconds)
    turns = 1.35
    out = silence(seconds)
    open_ = 0.15 + 0.85 * ease((t - 0.3) / 1.5)
    # G minor over D giving way to D major, its third high up where it is clear
    for before, after, g in zip(notes('D3 D3 Bb3 D4 G4'), notes('D3 A3 A3 D4 F#4'), (0.9, 0.5, 0.6, 0.8, 1.0)):
        for _ in range(4):
            way = ease((t - turns - rng.uniform(-0.05, 0.05)) / 0.16)
            lay(out, singer(rng, before * (after / before) ** way, open_), 0, g)
    a5 = singer(rng, np.full(len(t), notes('A4')[0]), open_) + singer(rng, np.full(len(t), notes('D5')[0]), open_)
    lay(out, a5 * ease((t - turns) / 0.5), 0, 0.55)
    out = 0.8 * level(out)
    breath = air(rng, len(t), lambda t, f: band(f, 1500, 0.8) + 0.5 * band(f, 5000, 0.5), 1024)
    lay(out, breath, 0, 0.02)
    out *= np.interp(t, [0, 0.5, 1.5, 2.1, seconds], [0, 0.5, 1, 0.85, 0]) ** 1.2
    for at, name, g in ((0.0, 'D4', 0.2), (turns + 0.03, 'D4', 0.42), (turns + 0.05, 'A4', 0.2), (turns + 0.33, 'F#5', 0.17),
                        (turns + 0.6, 'A5', 0.15), (turns + 0.86, 'D6', 0.13)):
        # tubular bells: the cast bell's minor third would spoil the major chord
        f0 = notes(name)[0]
        lay(out, metal(rng, f0, 2.4, np.array([1, 2, 2.99, 4.02, 5.43, 6.8]), 0.8, 0.002, 2.4), at, g)
    return court(out, 0.45) * ease((seconds - t) / 0.7)


def bell_check(rng, v):
    seconds = 2.5
    t = clock(seconds)
    out = silence(seconds)
    lay(out, bell(rng, 207.7, 6.5, 0.2, 0.004), 0, 1)
    lay(out, stone(rng, 640, 0.06, 0.5), 0, 0.25)
    lay(out, burst(rng, 0.02, 400, 5000), 0, 0.16)
    return court(out, 0.3) * ease((seconds - t) / 0.9)


def brass(rng, f0, seconds, loud=0.8, attack=0.07, release=0.18, bright=1.0, sway=0.1, players=2):
    """Horns on one note. The louder a horn is blown the brighter it is, so its highs come last and leave first."""
    t = clock(seconds + release)
    out = np.zeros(len(t))
    for _ in range(players):
        late = rng.uniform(0, 0.018)
        blown = ease((t - late) / attack) * ease((seconds + release - t) / release)
        blown *= loud * (1 + 0.16 * np.exp(-((t - late - attack) / 0.05) ** 2) + 0.05 * np.sin(TAU * 0.6 * t))
        bend = -0.5 * np.exp(-np.maximum(t - late, 0) / 0.03) + rng.normal(0, 0.05)
        bend = bend + sway * ease((t - 0.35) / 0.5) * np.sin(TAU * rng.uniform(4.9, 5.6) * t + rng.uniform(0, TAU))
        turn = TAU * np.cumsum(f0 * 2 ** (bend / 12)) / SR
        edge = (260 + 2100 * blown ** 1.6) * bright
        out += blown * harmonics(turn, lambda h, at: (0.55 + band(h * f0, 480, 0.8)) / (1 + (h * f0 / edge[at]) ** 2.6),
                                 int(min(9000 / f0, 40)))
        breath = air(rng, len(t), lambda t, f: band(f, 1400, 0.7), 1024)
        out += 0.05 * breath * blown
    return out / players


def drum(rng, f0, t60):
    """A kettledrum."""
    out = ring(f0 * np.array([1, 1.5, 1.98, 2.44, 2.9]), [1, 0.8, 0.5, 0.35, 0.2],
               t60 * np.array([1, 0.9, 0.6, 0.5, 0.35]), t60, 1 + 0.05 * np.exp(-clock(t60) / 0.04))
    lay(out, burst(rng, 0.03, 80, 1800), 0, 0.5)
    return level(out)


def horn_start(rng, v):
    seconds = 2.8
    t = clock(seconds)
    out = silence(seconds)
    low, high = notes('D3 A3')
    # a short call, then both hold; the second horn answers from further off
    lay(out, brass(rng, low, 0.2, 0.75, 0.05, 0.09), 0, 0.8)
    lay(out, brass(rng, low, 1.45, 0.95, 0.08, 0.35), 0.34, 1)
    lay(out, brass(rng, high, 1.27, 0.9, 0.08, 0.35), 0.52, 0.85)
    far = lowpass(out, 2300, 1)
    return court(drive(far, 1.2), 0.85, 0.8) * ease((seconds - t) / 0.6)


def horn_win(rng, v):
    seconds = 3.8
    t = clock(seconds)
    out = silence(seconds)
    lead = ((0, 0.13, 'A3', 0.75), (0.17, 0.13, 'D4', 0.8), (0.34, 0.13, 'F#4', 0.85), (0.51, 0.42, 'A4', 0.95),
            (1.02, 0.14, 'G4', 0.85), (1.19, 0.14, 'B4', 0.9), (1.38, 1.55, 'D5', 1.0))
    for at, long, name, loud in lead:
        lay(out, brass(rng, notes(name)[0], long, loud, 0.035, 0.6 if long > 1 else 0.07, 1.25, 0.12, 3), at, 0.95)
    under = ((0.51, 0.42, 'D3 A3 F#4', 0.85), (1.02, 0.31, 'G2 D3 B3 D4', 0.85), (1.38, 1.55, 'D2 D3 A3 F#4 A4', 0.95))
    for at, long, chord, loud in under:
        for f0 in notes(chord):
            lay(out, brass(rng, f0, long, loud, 0.045, 0.6 if long > 1 else 0.08, 1.0), at, 0.42)
    out = 0.85 * level(out)
    for at, name, g in ((0.51, 'D2', 0.3), (1.02, 'G2', 0.24), (1.2, 'G2', 0.18), (1.38, 'D2', 0.42)):
        lay(out, drum(rng, notes(name)[0], 0.9), at, g)
    return court(drive(out, 1.5), 0.4) * ease((seconds - t) / 0.7)


def horn_draw(rng, v):
    seconds = 2.9
    t = clock(seconds)
    out = silence(seconds)
    # fourths and fifths only: it leans nowhere
    for k, f0 in enumerate(notes('D3 A3 E4 G4')):
        lay(out, brass(rng, f0, 1.75 - 0.1 * k, 0.55, 0.32, 0.65, 0.8, 0.08), 0.1 * k, (1, 0.85, 0.65, 0.55)[k])
    return court(out, 0.55) * ease((seconds - t) / 0.7)


def king_falls(rng, v):
    seconds = 2.8
    t = clock(seconds)
    out = silence(seconds)
    # the point first, then the length of the blade, chattering until it lies still
    lay(out, stone(rng, 900, 0.06, 0.85), 0, 0.5)
    lay(out, metal(rng, 415, 1.1, BLADE, 0.3, 0.004, 1.0), 0, 0.3)
    at, gap, loud = 0.17, 0.115, 1.0
    for k in range(9):
        lay(out, metal(rng, 246 * (1 if k % 2 else 1.34), (4.8 if k < 2 else 2.0), BLADE, 0.0, 0.004, 2.5), at, 0.85 * loud)
        lay(out, stone(rng, (520, 760)[k % 2] * rng.uniform(0.95, 1.05), 0.07, 0.7), at, 0.75 * loud)
        lay(out, burst(rng, 0.01, 1500), at, 0.4 * loud)
        lay(out, thump(170, 72, 0.16), at, 0.7 * loud ** 1.5)
        at += gap
        gap *= 0.74
        loud *= 0.68
    sigh = air(rng, len(t), lambda t, f: band(f, 1500 * 2 ** (-0.9 * np.clip(t - 0.9, 0, 2)), 0.75)
               + 0.35 * band(f, 5200, 0.6), 1024)
    lay(out, sigh * ease((t - 0.45) / 0.65) * ease((seconds - t) / 1.4), 0, 0.05)
    return court(drive(out, 1.5), 0.32) * ease((seconds - t) / 0.8)


# ---- the board's own small sounds

def pick(rng, v):
    out = silence(0.14)
    lay(out, ring([2637, 6120, 11200], [1, 0.4, 0.14], [0.11, 0.06, 0.03], 0.13))
    lay(out, burst(rng, 0.002, 4000), 0, 0.12)
    return court(out, 0.1)


def place(rng, v):
    out = silence(0.18)
    lay(out, ring([1175, 1890, 3210, 5400], [1, 0.45, 0.25, 0.1], [0.12, 0.08, 0.045, 0.025], 0.15))
    lay(out, thump(420, 330, 0.07, 0.01), 0, 0.55)
    lay(out, burst(rng, 0.003, 1500, 8000), 0, 0.12)
    return court(out, 0.14)


def refuse(rng, v):
    out = silence(0.24)
    for at, f0, g in ((0, 235, 1), (0.092, 205, 0.85)):
        lay(out, ring(f0 * np.array([1, 1.7, 2.6]), [1, 0.5, 0.2], [0.09, 0.055, 0.03], 0.11), at, g)
        lay(out, burst(rng, 0.008, 150, 1000), at, 0.3 * g)
    return court(lowpass(out, 1300), 0.1)


def hover(rng, v):
    out = silence(0.055)
    lay(out, ring([3520, 7300], [1, 0.2], [0.03, 0.015], 0.05))
    return out


def ambience(rng, v):
    n = 4135 * 256
    length = n / SR
    t = np.arange(n) / SR
    p = rng.uniform(size=12)
    turn = lambda t, k, p: np.sin(TAU * (k * t / length + p))
    gust = lambda t: np.exp(0.28 * turn(t, 2, p[0]) + 0.2 * turn(t, 3, p[1]) + 0.17 * turn(t, 7, p[2]))
    wind = air(rng, n, lambda t, f: gust(t) * (band(f, 260 * gust(t) ** 0.55, 0.9) + 0.1 * band(f, 1500 * gust(t) ** 0.7, 0.6)
                                              + 0.22 * band(f, 620 * 2 ** (0.4 * turn(t, 5, p[3])), 0.09)), 1024, True)
    out = 0.3 * wind
    # everything held fits the loop a whole number of times
    fit = lambda f: round(f * length) / length
    for f0, g, k in ((55, 1, 1), (55.25, 0.8, 2), (82.5, 0.6, 3), (110.12, 0.45, 2), (165, 0.18, 4)):
        out += 0.03 * g * np.sin(TAU * (fit(f0) * t + rng.uniform())) * (1 + 0.4 * turn(t, k, rng.uniform()))
    chimes = np.zeros(n)
    for at, name in ((2.9, 'D6'), (3.35, 'A5'), (9.6, 'E6'), (14.2, 'A5'), (14.75, 'D6'), (15.6, 'G6'), (21.3, 'B5')):
        one = metal(rng, notes(name)[0] * rng.uniform(0.997, 1.003), 3.2, np.array([1, 2.756, 5.404]), 1.5, 0.0015)
        one *= ease(np.arange(len(one)) / 200)
        chimes[(count(at) + np.arange(len(one))) % n] += rng.uniform(0.5, 1) * one
    echo = np.fft.irfft(np.fft.rfft(chimes) * np.fft.rfft(COURT, n), n)
    return out + 0.07 * chimes + 0.1 * echo


# ---- the list: how many of each, how loud the loudest sample is, what the players read

FAR = {'shatter', 'horn_start', 'horn_win', 'bell_check', 'quake'}
LOOPS = {'glide', 'ambience'}
SOUNDS = (
    (step_light, 5, -8), (step_heavy, 4, -3), (hoof, 4, -6), (glide, 1, -14), (armour, 3, -8),
    (draw, 2, -7), (swing, 3, -7), (slash, 2, -4), (bash, 2, -2),
    (shatter, 4, -1), (rubble, 2, -4), (quake, 2, -1), (rise, 3, -3),
    (charge, 1, -5), (levitate, 1, -7), (light_burst, 1, -2),
    (promote, 1, -3), (bell_check, 1, -2), (horn_start, 1, -2), (horn_win, 1, -1.5), (horn_draw, 1, -5),
    (king_falls, 1, -2),
    (pick, 1, -12), (place, 1, -11), (refuse, 1, -12), (hover, 1, -22), (ambience, 1, -18),
)


def finish(x, peak, loop):
    """Takes out what can't be heard and would only push the speaker, and ends in silence unless it loops."""
    if loop:
        spectrum = np.fft.rfft(x)
        spectrum[np.fft.rfftfreq(len(x), 1 / SR) < 25] = 0
        x = np.fft.irfft(spectrum, len(x))
    else:
        # the encoder smears a little of an attack to before it, which needs somewhere to go
        x = np.concatenate([np.zeros(64), highpass(x, 24)])
        n = len(x)
        still = ease((n - 1 - np.arange(n)) / min(0.12 * n, 0.12 * SR))
        x = x * still
        x -= still * np.sum(x) / np.sum(still)
    return level(x) * 10 ** (peak / 20)


def encode(x, path):
    # at least three pages: with a single one a decoder can't tell which end the padding was at
    page = str(int(min(1e6, len(x) / SR / 3 * 1e6)))
    subprocess.run(['ffmpeg', '-y', '-hide_banner', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '1',
                    '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '5', '-page_duration', page, path], input=x.astype('<f4').tobytes(), check=True)


def decode(path):
    raw = subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-i', path, '-f', 'f32le', '-ac', '1', '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<f4').astype(float)


def write(x, path, peak):
    """Vorbis doesn't keep peaks where they were: what comes out too loud is written again, that much quieter."""
    encode(x, path)
    heard = decode(path)
    over = np.max(np.abs(heard)) / 10 ** (peak / 20)
    if over > 1.02:
        encode(x / over, path)
        heard = decode(path)
    return heard


def told(name, x, wanted):
    """The numbers of a file as it is decoded again."""
    db = lambda a: 20 * np.log10(a + 1e-9)
    power = np.abs(np.fft.rfft(x)) ** 2
    f = np.fft.rfftfreq(len(x), 1 / SR)
    body = np.sqrt(np.convolve(x ** 2, np.ones(44) / 44, 'same'))
    top = np.max(body)
    attack = (np.argmax(body > 0.9 * top) - np.argmax(body > 0.1 * top)) / SR
    seam = abs(x[0] - x[-1]) / (np.max(np.abs(np.diff(x))) + 1e-12)
    return (f'{name:13s} {len(x) / SR:6.3f} s  peak {db(np.max(np.abs(x))):6.1f}  rms {db(np.sqrt(np.mean(x ** 2))):6.1f}'
            f'  centroid {np.sum(f * power) / np.sum(power):6.0f} Hz  attack {1000 * attack:7.1f} ms'
            f'  dc {np.mean(x):+.5f}  ends {x[0]:+.4f} {x[-1]:+.4f}  seam {seam:.2f}'
            + ('' if len(x) == wanted else f'  LENGTH {len(x)} NOT {wanted}'))


def make_one(event, v, folder):
    make, variants, peak = next(row for row in SOUNDS if row[0].__name__ == event)
    name = event if variants == 1 else f'{event}{v + 1}'
    x = finish(make(np.random.default_rng(zlib.crc32(name.encode())), v), peak, event in LOOPS)
    return told(name, write(x, os.path.join(folder, name + '.ogg'), peak), len(x))


def listing():
    out = {}
    for make, variants, _ in SOUNDS:
        event = make.__name__
        files = [event] if variants == 1 else [f'{event}{k + 1}' for k in range(variants)]
        entries = [{'name': f'{SPACE}:{file}', 'attenuation_distance': 64 if event in FAR else 32} for file in files]
        if event == 'ambience':
            entries[0]['stream'] = True
        out[event] = {'subtitle': f'{SPACE}.subtitle.{event}', 'sounds': entries}
    return out


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    assets, names = sys.argv[1], sys.argv[2:]
    unknown = set(names) - {make.__name__ for make, _, _ in SOUNDS}
    if unknown:
        sys.exit(f'no such sound: {", ".join(sorted(unknown))}')
    folder = os.path.join(assets, 'sounds')
    os.makedirs(folder, exist_ok=True)
    jobs = [(make.__name__, v, folder) for make, variants, _ in SOUNDS for v in range(variants)
            if not names or make.__name__ in names]
    with ProcessPoolExecutor(min(len(jobs), 14, os.cpu_count() or 1)) as pool:
        for line in pool.map(make_one, *zip(*jobs)):
            print(line)
    with open(os.path.join(assets, 'sounds.json'), 'w', encoding='utf-8', newline='\n') as file:
        json.dump(listing(), file, indent=2)
        file.write('\n')


if __name__ == '__main__':
    main()
