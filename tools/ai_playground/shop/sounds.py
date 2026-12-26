"""python tools/ai_playground/shop/sounds.py <assets folder> [name...]: makes the owl shop's sounds and its music, all of them or the
named ones, and the sounds.json that lists them.

Nothing here is recorded. The owl is one throat for everything it says: a round tone that is never quite steady, the air
that goes past it, a mouth that shapes both and a chest that answers. Wood, brass and strings are sums of modes, all that
flutters or splashes is noise whose spectrum changes as it goes, and the music is played by the same few instruments. Each
file has its own seed, so a sound comes out the same every time and doesn't change when another one is worked on.

Needs numpy, scipy and an ffmpeg with libvorbis.
"""
import json
import os
import subprocess
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
TAU = 2 * np.pi
SPACE = 'es_examples_shop'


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


def path(t, *points):
    """A smooth line through (time, value) points, level before the first and after the last."""
    at, value = zip(*points)
    return PchipInterpolator(at, value)(np.clip(t, at[0], at[-1]))


def level(x):
    return x / (np.max(np.abs(x)) + 1e-12)


def even(x):
    """At a loudness of 1 on average, for what has no peaks to go by."""
    return x / (np.sqrt(np.mean(x ** 2)) + 1e-12)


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


def thump(high, low, t60, drop=0.03, attack=0.002):
    """Weight landing: a low tone whose pitch drops."""
    t = clock(t60 * 1.1)
    f = low + (high - low) * np.exp(-t / drop)
    return np.sin(TAU * np.cumsum(f) / SR) * fall(t, t60) * ease(t / attack) * ease((t[-1] - t) / (0.2 * t[-1]))


WOOD = np.array([1, 1.56, 2.31, 2.84, 3.72, 4.65, 5.9, 7.4, 9.3])


def wood(rng, f0, t60=0.08, hard=0.5):
    """A knock on a board whose lowest mode is `f0`. Wood swallows its highs at once, which is what tells it from stone."""
    ratio = WOOD * rng.uniform(0.95, 1.05, len(WOOD))
    gains = rng.uniform(0.4, 1, len(WOOD)) * rng.choice([-1, 1], len(WOOD)) * ratio ** (1.3 * hard - 1.75)
    out = ring(f0 * ratio, gains, t60 * ratio ** -0.95, t60 * 1.1)
    lay(out, burst(rng, 0.003 + 0.006 * (1 - hard), 250 + 900 * hard, 2500 + 6500 * hard), 0, 0.15 + 0.7 * hard ** 2)
    return level(out)


COIN = np.array([1, 1.73, 2.28, 3.02, 3.85])


def metal(rng, f0, t60, ratios=COIN, tilt=0.6, beat=0.003, seconds=None):
    """A struck piece of metal. Every mode is two close ones, which is what makes metal shimmer."""
    ratio = ratios * rng.uniform(0.98, 1.02, len(ratios))
    gains = rng.uniform(0.5, 1, len(ratios)) * rng.choice([-1, 1], len(ratios)) * ratio ** -tilt
    split = 1 + beat * rng.uniform(0.3, 1, len(ratios))
    t60s = t60 * ratio ** -0.6
    return level(ring(np.concatenate([f0 * ratio, f0 * ratio * split]), np.concatenate([gains, 0.6 * gains]),
                      np.concatenate([t60s, 0.85 * t60s]), seconds or t60 * 0.9))


def bubble(f0, t60, rise=0.6):
    """A bubble let go under water: it sings higher as it nears the top."""
    t = clock(t60 * 1.1)
    turn = TAU * np.cumsum(f0 * (1 + rise * (t / t60) ** 1.5)) / SR
    return np.sin(turn) * fall(t, t60) * ease(t / 0.0015) * ease((t[-1] - t) / (0.2 * t[-1]))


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


def slow(rng, n, rate):
    """A wandering line around 0, changing about `rate` times a second."""
    x = lowpass(rng.normal(size=n + SR // 2), rate, 2)[SR // 2:]
    return x / (np.sqrt(TAU * rate / SR / 2.8) + 1e-12)


def rough(rng, n, rate, depth):
    """An uneven level around 1, changing about `rate` times a second."""
    x = np.exp(depth * np.clip(slow(rng, n, rate), -2.5, 2.5))
    return x / np.mean(x)


def logspan(rng, low, high, n=None):
    return np.exp(rng.uniform(np.log(low), np.log(high), n))


def creak(rng, seconds, rate, f0, uneven=0.18):
    """Wood under load: it sticks and slips `rate(t)` times a second, and every slip knocks on the board."""
    t = clock(seconds)
    slips = np.zeros(len(t))
    at = 0.0
    while at < seconds - 0.02:
        slips[count(at)] += rng.uniform(0.6, 1)
        at += rng.uniform(1 - uneven, 1 + uneven) / float(rate(at))
    board = ring(f0 * np.array([1, 1.83, 2.9, 4.4, 6.7]), [0.8, 1, 0.7, 0.4, 0.2], [0.035, 0.03, 0.02, 0.012, 0.008], 0.04)
    return level(lowpass(fftconvolve(slips, board)[:len(t)], 4500))


# ---- the room

def _hollow(seed, spread):
    """What the inside of the stump gives back: close round walls of soft wood, and a tail too short to be called an echo."""
    rng = np.random.default_rng(seed)
    n = count(0.5)
    tail = air(rng, n, lambda t, f: 10 ** (-3 * np.maximum(t, 0) / (0.42 / (1 + (f / 2300) ** 1.2))) * band(f, 480, 1.9), 512)
    tail *= ease(clock(0.5) / 0.02)
    walls = np.zeros(n)
    for at, g in ((0.0053, 0.5), (0.0091, -0.4), (0.0142, 0.36), (0.0197, 0.28), (0.0261, -0.24), (0.0334, 0.18)):
        walls[count(at * (1 + spread))] += g
    out = lowpass(walls, 3400, 1) + 0.06 * tail
    return out / np.sqrt(np.sum(out ** 2))


HOLLOW = _hollow(17, 0)


def room(x, wet, dry=1.0):
    return dry * x + wet * fftconvolve(x, HOLLOW)[:len(x)]


# ---- the owl's throat

# where the mouth's two hills stand, and how open it is
VOWELS = {'oo': (330, 720, 0.75), 'oh': (450, 860, 0.95), 'uh': (590, 1130, 1.0), 'ah': (720, 1230, 1.1),
          'eh': (540, 1690, 1.0), 'mm': (290, 610, 0.8)}


def mouth(t, *says):
    """(time, vowel) points as three lines."""
    return [path(t, *((at, VOWELS[v][k]) for at, v in says)) if len(says) > 1 else np.full(len(t), float(VOWELS[says[0][1]][k]))
            for k in range(3)]


def harmonics(turn, gain, last):
    """The overtones of a tone at the phase `turn`; `gain(h, at)` is how loud the h-th is at the samples `at`, which it
    is asked for only now and then as it changes slowly."""
    now = np.arange(len(turn))
    at = np.append(now[::64], now[-1])
    step = np.exp(1j * turn)
    wave = np.ones(len(turn), complex)
    out = np.zeros(len(turn))
    for h in range(1, last + 1):
        wave *= step
        out += (wave * np.exp(1.7j * h * h)).imag * np.interp(now, at, gain(h, at))
    return out


def throat(f, first, second, open_):
    return (0.028 + band(f, first, 0.45) + 0.55 * open_ * band(f, second, 0.24) + 0.085 * open_ * band(f, 2550, 0.2)
            + 0.04 * open_ * band(f, 3700, 0.2) + 0.3 * band(f, 215, 0.5))


CHEST = ring([138, 196, 262, 338, 440], [0.8, 0.9, 1, 0.8, 0.5], [0.06, 0.05, 0.045, 0.04, 0.035], 0.08)
CHEST = CHEST / np.sqrt(np.sum(CHEST ** 2))


def owl(rng, pitch, loud, shape, breath=0.95, rasp=0.0, steep=1.2, chest=0.2, steady=1.0):
    """The owl's voice at the `pitch` in Hz and as `loud` as told (0 to 1), both a line over time. `shape` comes from
    mouth(). A hoot blown softly is nearly a single tone; pushed, it gets its overtones."""
    n = len(pitch)
    wander = (0.16 * slow(rng, n, 7) + 0.09 * (1 + 4 * rasp) * slow(rng, n, 55)) / steady
    f = pitch * 2 ** (wander / 12)
    turn = TAU * np.cumsum(f) / SR + rng.uniform(0, TAU)
    # a mouth opens at least as far as the note asks for, or the note would not come out
    first, second, open_ = np.maximum(shape[0], 0.97 * f), np.maximum(shape[1], 1.6 * f), shape[2]
    slope = steep + 1.1 * (1 - np.clip(loud, 0, 1))
    # whatever the mouth says, the blown-up throat hums the note itself: that is what makes it an owl and not a man
    hum = lambda h: 0.3 if h == 1 else 0
    tone = harmonics(turn, lambda h, at: (hum(h) + throat(h * f[at], first[at], second[at], open_[at])) * h ** -slope[at],
                     int(min(7000 / np.min(f), 26)))
    if rasp:
        # at times every other swing falls short, and all of it is uneven
        tone *= 1 - rasp * ease(0.25 + 0.8 * slow(rng, n, 6)) * (0.5 + 0.5 * np.sin(turn / 2))
        tone *= np.clip(1 + 0.8 * rasp * slow(rng, n, 60), 0.2, 1.8)
    tone *= np.clip(1 + 0.07 * slow(rng, n, 18), 0.6, 1.4)
    when = np.arange(n) / SR
    now = lambda line, t: np.interp(t, when, line)
    wind = air(rng, n, lambda t, g: (0.6 * band(g, now(f, t), 0.13) + 0.4 * throat(g, now(first, t), now(second, t), now(open_, t))
                                     + 0.12 * band(g, 2700, 0.9)) * np.minimum(1, (g / 140) ** 2), 512)
    # it comes with every swing of the voice, a little before the voice does, and stays a little longer
    wind *= 1 + 0.4 * np.sin(turn)
    blown = np.maximum(loud, 0) ** 0.62
    out = np.maximum(loud, 0) * tone + breath * blown * (0.7 + rasp) * wind
    return out + chest * fftconvolve(out, CHEST)[:n]


def puffs(t, *said):
    """How loud a voice is that says things one after another: (start, attack, end, release, level)."""
    out = np.zeros(len(t))
    for start, attack, end, release, loud in said:
        out = np.maximum(out, loud * ease((t - start) / attack) * ease((end - t) / release))
    return out


def sway(t, start, depth, rate=5.2, phase=0.0):
    """Vibrato in semitones that comes in some time after `start`."""
    return depth * ease((t - start) / 0.25) * np.sin(TAU * rate * (t - start) + phase)


def semis(x):
    return 2 ** (x / 12)


def clack(rng, size=1.0):
    """The two halves of the beak shut, with the hollow of the mouth behind them."""
    out = silence(0.075)
    ratio = np.array([1, 1.72, 2.66, 3.9, 5.7]) * rng.uniform(0.97, 1.03, 5)
    lay(out, ring(1320 / size * ratio, [0.9, 1, 0.75, 0.4, 0.2], [0.04, 0.03, 0.018, 0.011, 0.007], 0.045))
    lay(out, burst(rng, 0.0035, 1300, 9500), 0, 0.7)
    lay(out, thump(760 / size, 560 / size, 0.04, 0.008, 0.001), 0, 0.75)
    lay(out, burst(rng, 0.003, 2500, 9000), 0.0045 * size, 0.3)
    return level(out)


# ---- the owl speaks

TALK = (('oo', 'oo', 287, -1.0, 0.098), ('oo', 'oh', 304, 1.4, 0.102), ('mm', 'uh', 271, -1.3, 0.09), ('oh', 'ah', 322, -1.8, 0.106),
        ('uh', 'eh', 338, 0.9, 0.086), ('uh', 'oo', 316, 1.7, 0.092), ('ah', 'oh', 264, -0.9, 0.112), ('mm', 'uh', 297, 0.6, 0.08),
        ('oo', 'ah', 279, -1.1, 0.108), ('eh', 'uh', 311, -1.9, 0.088), ('oo', 'oo', 347, -2.3, 0.084), ('mm', 'oh', 329, 1.3, 0.096))


def talk(rng, v):
    before, after, pitch, glide, seconds = TALK[v]
    t = clock(seconds)
    whole = t / seconds
    f = pitch * semis(glide * (whole - 0.4) - 1.6 * np.exp(-t / 0.012))
    # most of it is over by half its length: the next letter comes before this one has gone
    loud = ease(t / 0.013) * path(whole, (0, 1), (0.42, 0.95), (0.72, 0.4), (1, 0))
    shape = mouth(t, (0.004, before), (0.045, after))
    return owl(rng, f, loud, shape, breath=0.8, steep=0.95, chest=0.14, steady=1.4)


def hoot_greet(rng, v):
    seconds = (1.08, 1.02)[v]
    t = clock(seconds)
    if v == 0:
        f = path(t, (0, 276), (0.07, 316), (0.17, 318), (0.24, 292), (0.29, 322), (0.37, 386), (0.52, 396), (0.74, 374), (0.98, 306))
        loud = puffs(t, (0, 0.06, 0.25, 0.11, 0.72), (0.275, 0.07, 1.0, 0.42, 1.0))
        shape = mouth(t, (0, 'oo'), (0.28, 'oo'), (0.45, 'oh'), (0.9, 'oo'))
    else:
        f = path(t, (0, 338), (0.06, 372), (0.15, 376), (0.22, 340), (0.27, 292), (0.36, 316), (0.55, 312), (0.72, 330), (0.94, 366))
        loud = puffs(t, (0, 0.05, 0.22, 0.1, 0.8), (0.255, 0.075, 0.95, 0.34, 1.0))
        shape = mouth(t, (0, 'oh'), (0.27, 'oo'), (0.5, 'oh'), (0.9, 'oo'))
    return room(owl(rng, f * semis(sway(t, 0.45, 0.28)), loud, shape), 0.16)


def hoot_think(rng, v):
    seconds = (1.35, 1.55)[v]
    t = clock(seconds)
    if v == 0:
        f = path(t, (0, 256), (0.12, 270), (0.5, 268), (0.85, 300), (1.2, 372), (1.33, 380))
        loud = path(t, (0, 0), (0.1, 0.55), (0.5, 0.65), (1.0, 1.0), (1.18, 0.9), (1.35, 0))
    else:
        f = path(t, (0, 300), (0.2, 302), (0.55, 266), (0.8, 272), (1.15, 330), (1.42, 398), (1.55, 392))
        loud = path(t, (0, 0), (0.09, 0.75), (0.5, 0.5), (0.7, 0.62), (1.25, 1.0), (1.4, 0.8), (1.55, 0))
    # hummed with the beak shut, which opens a little as the thought gets somewhere
    shape = mouth(t, (0, 'mm'), (0.72 * seconds, 'mm'), (0.95 * seconds, 'oo'))
    return room(owl(rng, f * semis(sway(t, 0.2, 0.2, 4.6)), loud, shape, breath=0.75, rasp=0.12, steep=0.7, chest=0.3), 0.12)


def hoot_laugh(rng, v):
    gaps = ((0.125, 0.128, 0.138, 0.152, 0.176, 0.212), (0.116, 0.118, 0.124, 0.134, 0.15, 0.174, 0.21))[v]
    tops = ((352, 408, 400, 384, 362, 334, 300), (330, 372, 420, 412, 392, 366, 336, 304))[v]
    louds = ((0.7, 1, 0.97, 0.9, 0.78, 0.62, 0.46), (0.6, 0.8, 1, 0.98, 0.9, 0.76, 0.6, 0.45))[v]
    starts = np.concatenate([[0], np.cumsum(gaps)])
    seconds = starts[-1] + 0.34
    t = clock(seconds)
    pitch, says, said = [], [], []
    for k, (at, top, loud) in enumerate(zip(starts, tops, louds)):
        long = 0.3 if k == len(starts) - 1 else 0.68 * gaps[k]
        pitch += [(at + 0.004, 0.9 * top), (at + 0.026, top), (at + 0.8 * long, 0.8 * top)]
        says += [(at + 0.002, 'uh'), (at + 0.03, 'ah' if k in (1, 2) else 'uh'), (at + 0.8 * long, 'oo')]
        said.append((at, 0.02, at + long + 0.02, 0.6 * long, loud))
    voice = owl(rng, path(t, *pitch), puffs(t, *said), mouth(t, *says), breath=0.75, steep=1.0, steady=1.2)
    # the belly shakes with it
    for at, loud in zip(starts, louds):
        lay(voice, thump(150, 92, 0.09, 0.02, 0.008), at, 0.16 * loud)
    return room(voice, 0.15)


def hoot_pleased(rng, v):
    seconds = (0.62, 0.7)[v]
    t = clock(seconds)
    if v == 0:
        f = path(t, (0, 284), (0.12, 318), (0.27, 356), (0.42, 344), (0.6, 318))
        loud = path(t, (0, 0), (0.09, 0.7), (0.27, 1), (0.42, 0.7), (0.62, 0))
    else:
        f = path(t, (0, 312), (0.08, 340), (0.2, 330), (0.29, 300), (0.4, 330), (0.52, 352), (0.68, 340))
        loud = path(t, (0, 0), (0.07, 0.85), (0.2, 0.72), (0.28, 0.42), (0.42, 1), (0.52, 0.7), (0.7, 0))
    purr = 1 - (0.42 * ease((0.34 - t) / 0.2)) * (0.5 + 0.5 * np.sin(TAU * 27 * t))
    return room(owl(rng, f, loud * purr, mouth(t, (0, 'oo'), (0.3, 'oh'), (0.6, 'oo')), breath=1.05, chest=0.25), 0.15)


def hoot_offended(rng, v):
    seconds = (0.92, 1.05)[v]
    t = clock(seconds)
    if v == 0:
        f = path(t, (0, 330), (0.05, 436), (0.16, 428), (0.36, 346), (0.62, 250))
        loud = puffs(t, (0, 0.022, 0.66, 0.34, 1))
        shape = mouth(t, (0, 'eh'), (0.12, 'ah'), (0.34, 'oh'), (0.55, 'oo'))
        shut = (0.74,)
    else:
        f = path(t, (0, 350), (0.03, 392), (0.12, 356), (0.17, 360), (0.22, 446), (0.32, 438), (0.52, 340), (0.74, 246))
        loud = puffs(t, (0, 0.018, 0.13, 0.06, 0.75), (0.165, 0.022, 0.77, 0.36, 1))
        shape = mouth(t, (0, 'uh'), (0.12, 'uh'), (0.2, 'eh'), (0.3, 'ah'), (0.5, 'oh'), (0.7, 'oo'))
        shut = (0.82, 0.905)
    voice = level(owl(rng, f, loud, shape, breath=0.7, rasp=0.3, steep=0.75))
    for at in shut:
        lay(voice, clack(rng, 1.05), at, 0.62)
    return room(voice, 0.15)


def hoot_shock(rng, v):
    seconds = (0.62, 0.66)[v]
    t = clock(seconds)
    if v == 0:
        # it jumps up, and breaks on the way down
        f = path(t, (0, 520), (0.035, 900), (0.085, 1090), (0.15, 1040), (0.168, 540), (0.24, 500), (0.55, 372))
        loud = puffs(t, (0, 0.009, 0.175, 0.03, 1), (0.16, 0.02, 0.58, 0.34, 0.62))
    else:
        f = path(t, (0, 400), (0.06, 430), (0.085, 800), (0.14, 1180), (0.22, 1240), (0.3, 1010), (0.322, 470), (0.6, 360))
        loud = puffs(t, (0, 0.012, 0.1, 0.03, 0.6), (0.075, 0.02, 0.33, 0.04, 1), (0.31, 0.02, 0.62, 0.26, 0.45))
    voice = owl(rng, f, loud, mouth(t, (0, 'oo'), (0.08, 'ah'), (0.2, 'oh'), (0.5, 'oo')), breath=0.7, rasp=0.08, steep=1.3)
    lay(voice, burst(rng, 0.05, 700, 5000), 0, 0.1)
    return room(voice, 0.2)


def screech(rng, v):
    seconds = 1.2
    t = clock(seconds)
    n = len(t)
    if v == 0:
        f = path(t, (0, 560), (0.06, 960), (0.2, 1190), (0.5, 1090), (0.62, 1130), (0.88, 900), (1.2, 520))
        loud = path(t, (0, 0), (0.02, 0.75), (0.2, 1), (0.5, 0.7), (0.62, 0.9), (0.88, 0.42), (1.2, 0))
    else:
        f = path(t, (0, 640), (0.05, 880), (0.24, 940), (0.36, 1210), (0.7, 1120), (0.95, 840), (1.2, 520))
        loud = path(t, (0, 0), (0.02, 0.8), (0.2, 0.5), (0.36, 1), (0.7, 0.8), (0.95, 0.38), (1.2, 0))
    # a voice pushed until it no longer holds: the pitch shakes, halves, and tears
    torn = f * semis(0.65 * np.clip(slow(rng, n, 75), -2, 2) + 0.4 * np.sin(TAU * 31 * t))
    turn = TAU * np.cumsum(torn) / SR
    throat_ = lambda g: 0.05 + band(g, 1150, 0.42) + 0.62 * band(g, 2150, 0.24) + 0.2 * band(g, 3300, 0.2)
    voice = harmonics(turn, lambda h, at: throat_(h * torn[at]) / h ** 0.35, 7)
    halved = harmonics(turn / 2, lambda h, at: (h % 2) * throat_(h * torn[at] / 2) / h ** 0.3, 13)
    split = ease(0.5 + 0.8 * slow(rng, n, 6))
    voice = voice + 0.75 * split * halved
    voice *= 1 - 0.55 * (0.5 + 0.5 * np.sin(TAU * np.cumsum(82 + 14 * slow(rng, n, 9)) / SR))
    wind = air(rng, n, lambda s, g: band(g, 1.05 * np.interp(s, t, f), 0.35) + 0.65 * band(g, 2.1 * np.interp(s, t, f), 0.3)
               + 0.12 * band(g, 4200, 0.4), 256)
    wind *= rough(rng, n, 90, 0.4)
    # under it the big bird's own chest
    growl = owl(rng, 0.27 * f + 20, 0.8 * loud ** 0.5 + 0.2, mouth(t, (0, 'uh'), (0.3, 'ah'), (1, 'oh')), breath=0.4, rasp=0.8, steep=0.5)
    out = loud * (level(voice) + 0.42 * level(wind) + 0.3 * level(growl))
    return room(lowpass(drive(out, 1.7), 5200, 2), 0.24)


def hoot_sleep(rng, v):
    seconds = 2.6
    t = clock(seconds)
    n = len(t)
    inhale = np.maximum(path(t, (0.06, 0), (0.35, 0.5), (0.8, 1), (1.02, 0.7), (1.14, 0)), 0)
    draught = air(rng, n, lambda s, g: band(g, 620 + 420 * np.clip(s, 0, 1.1), 0.55) + 0.25 * band(g, 2300, 0.5), 1024)
    draught *= rough(rng, n, 17, 0.22)
    whistle = (path(t, (0.1, 960), (0.6, 1090), (1.0, 1215)), path(t, (0.1, 1010), (0.5, 980), (0.85, 1120), (1.05, 1420)),
               path(t, (0.1, 905), (0.45, 1130), (0.7, 1060), (1.05, 1150)))[v]
    turn = TAU * np.cumsum(whistle * semis(0.22 * slow(rng, n, 14))) / SR
    thin = np.sin(turn) * np.clip(0.75 + 0.35 * slow(rng, n, 11), 0, 1.6)
    out = 0.16 * inhale ** 1.4 * draught + (0.075, 0.09, 0.075)[v] * inhale ** 2 * thin
    # out again through a slack throat, which flaps
    start = (1.27, 1.31, 1.24)[v]
    exhale = path(t - start, (0, 0), (0.12, 0.85), (0.35, 1), (0.8, 0.6), (1.15, 0))
    f = path(t - start, (0, 196), (0.15, 212), (0.6, 192), (1.15, 164)) * (1, 0.95, 1.05)[v]
    flaps = np.cumsum((23, 21, 25)[v] * semis(1.2 * slow(rng, n, 5)) * path(t - start, (0, 1.1), (1.1, 0.8))) / SR
    flap = 1 - 0.78 * (0.5 + 0.5 * np.sin(TAU * flaps)) ** 0.7
    purr = owl(rng, f, exhale * flap, mouth(t, (start, 'uh'), (start + 0.6, 'oh'), (start + 1.1, 'oo')), breath=0.3, rasp=0.25, steep=0.8,
               chest=0.45)
    return room(out + 0.6 * level(purr), 0.12) * ease(t / 0.05) * ease((seconds - t) / 0.08)


def beak_clack(rng, v):
    out = silence((0.13, 0.21, 0.27)[v])
    for at, g, size in (((0, 1, 1.0),), ((0, 0.8, 0.94), (0.086, 1, 1.03)), ((0, 0.75, 1.0), (0.066, 0.85, 0.95), (0.142, 1, 1.05)))[v]:
        lay(out, clack(rng, size), at, g)
    return room(out, 0.2)


def hoot_sad(rng, v):
    seconds = 1.95
    t = clock(seconds)
    f = path(t, (0, 316), (0.12, 346), (0.4, 342), (0.8, 292), (1.12, 252), (1.35, 258), (1.45, 270), (1.6, 262), (1.9, 232))
    loud = puffs(t, (0, 0.14, 1.18, 0.6, 1), (1.33, 0.09, 1.92, 0.42, 0.5))
    shape = mouth(t, (0, 'oo'), (0.35, 'oh'), (1.1, 'oo'))
    return room(owl(rng, f * semis(sway(t, 0.25, 0.42, 5.6)), loud, shape, breath=1.1, chest=0.26), 0.2)


# ---- the owl's body

def cloth(rng, seconds, low, high, rate, depth, window=256):
    """Feathers or cloth brushing past each other: noise that never keeps still."""
    n = count(seconds)
    middle, wide = np.sqrt(low * high), np.log2(high / low) / 2
    return even(air(rng, n, lambda t, f: band(f, middle, wide), window) * rough(rng, n, rate, depth))


def talon_step(rng, v):
    out = silence(0.24)
    board = (205, 178, 232, 192, 218)[v]
    # three claws, one after another, then the foot that belongs to them
    claws = np.cumsum([0, *rng.uniform(0.005, 0.013, 3)])
    for k, at in enumerate(claws):
        f0 = logspan(rng, 1500, 2500)
        lay(out, ring(f0 * np.array([1, 1.9, 3.1]), [1, 0.6, 0.3], [0.022, 0.014, 0.008], 0.028), at, (0.55, 0.42, 0.5, 0.35)[k])
        lay(out, burst(rng, 0.0025, 1800, 9000), at, 0.32 * rng.uniform(0.6, 1))
    lay(out, wood(rng, board, 0.12, 0.28), claws[1], 0.95)
    lay(out, wood(rng, 2.3 * board, 0.06, 0.45), claws[2], 0.4)
    lay(out, thump(135, 78, 0.13, 0.018, 0.003), claws[1], 0.75)
    if v in (1, 4):
        lay(out, creak(rng, 0.09, lambda at: 65 + 250 * at, 520), 0.075, 0.09)
    return room(drive(out, 1.5), 0.2)


def flap(rng, seconds, peak, size=1.0):
    """One stroke of a big soft wing: the air it pushes, and the feathers that keep it quiet."""
    t = clock(seconds)
    n = len(t)
    stroke = path(t, (0, 0), (0.45 * peak, 0.25), (peak, 1), (peak + 0.35 * (seconds - peak), 0.38), (seconds, 0))
    push = air(rng, n, lambda s, f: band(f, (105 + 190 * np.exp(-((s - peak) / 0.07) ** 2)) / size, 0.75), 1024)
    middle = air(rng, n, lambda s, f: band(f, (430 + 520 * np.exp(-((s - peak) / 0.06) ** 2)) / size, 0.6), 512)
    feathers = cloth(rng, seconds, 1500, 5000, 42, 0.5)
    out = stroke * even(push) + 0.55 * stroke ** 1.3 * even(middle) + 0.12 * stroke ** 1.6 * feathers
    pressure = np.sin(TAU * np.cumsum(path(t, (0, 95), (peak, 78), (seconds, 48))) / SR) * stroke ** 1.5
    return out + 0.9 * pressure


def wing_flap(rng, v):
    seconds, peak, size = ((0.42, 0.13, 1.0), (0.39, 0.115, 0.92), (0.45, 0.145, 1.1), (0.41, 0.125, 0.97), (0.43, 0.14, 1.05))[v]
    return room(drive(flap(rng, seconds, peak, size), 1.2), 0.1)


def take_off(rng, v):
    seconds = 1.25
    out = silence(seconds)
    # claws kick off the board, then strokes that get quicker while they get away
    for at in (0, 0.018, 0.041):
        lay(out, burst(rng, 0.006, 1200, 8000), at, 0.7)
    lay(out, wood(rng, (190, 215)[v], 0.13, 0.3), 0.01, 2.2)
    lay(out, thump(150, 70, 0.16), 0.01, 1.8)
    lay(out, creak(rng, 0.1, lambda at: 90, 480), 0.03, 0.3)
    for at, long, g, size in (((0.05, 0.44, 1.0, 1.1), (0.37, 0.4, 0.95, 1.0), (0.65, 0.36, 0.7, 0.95), (0.9, 0.33, 0.42, 0.9)),
                              ((0.03, 0.42, 1.0, 1.05), (0.33, 0.38, 1.0, 1.0), (0.59, 0.35, 0.75, 0.92), (0.82, 0.34, 0.5, 0.9)))[v]:
        lay(out, flap(rng, long, 0.3 * long, size), at, g)
    return room(drive(out, 1.7), 0.14)


def land(rng, v):
    seconds = 0.95
    out = silence(seconds)
    down = (0.46, 0.42)[v]
    lay(out, flap(rng, 0.36, 0.11, 0.95), 0, 0.5)
    lay(out, flap(rng, 0.36, 0.12, 1.05), (0.22, 0.19)[v], 0.68)
    for at in down + np.array([0, 0.011, 0.024, (0.085, 0.07)[v], (0.1, 0.083)[v]]):
        lay(out, burst(rng, 0.004, 1500, 8500), at, rng.uniform(0.5, 0.9))
    lay(out, wood(rng, (168, 186)[v], 0.17, 0.32), down + 0.008, 2.6)
    lay(out, thump(140, 62, 0.22, 0.025), down + 0.008, 2.4)
    lay(out, wood(rng, (240, 262)[v], 0.1, 0.35), down + (0.088, 0.073)[v], 1.2)
    # the wings are folded away
    t = clock(0.34)
    lay(out, cloth(rng, 0.34, 900, 4200, 26, 0.6) * path(t, (0, 0), (0.06, 1), (0.16, 0.45), (0.21, 0.7), (0.34, 0)), down + 0.1, 0.17)
    return room(drive(out, 1.7), 0.18)


def ruffle(rng, v):
    seconds, rate = ((0.68, 15), (0.58, 17.5), (0.8, 13.5))[v]
    t = clock(seconds)
    whole = path(t, (0, 0), (0.07, 0.8), (0.4 * seconds, 1), (0.75 * seconds, 0.6), (seconds, 0))
    # shaken from side to side, slower towards the end
    side = np.cumsum(rate * path(t, (0, 0.9), (0.3 * seconds, 1.05), (seconds, 0.72))) / SR
    beat = 0.22 + 0.78 * (0.5 + 0.5 * np.cos(TAU * side)) ** 1.6
    quills = cloth(rng, seconds, 1700, 5600, 70, 0.5)
    down = cloth(rng, seconds, 300, 1300, 30, 0.35, 512)
    return room(whole * beat * (quills + 0.9 * down) + 0.1 * whole * np.sin(TAU * 74 * t) * beat, 0.1)


def puff(rng, v):
    seconds = (0.6, 0.55)[v]
    t = clock(seconds)
    n = len(t)
    open_ = path(t, (0, 0), (0.035, 1), (0.1, 0.55), (0.3, 0.16), (seconds, 0))
    bloom = air(rng, n, lambda s, f: band(f, 260 + 1500 * np.clip(s / 0.09, 0, 1) * np.exp(-np.maximum(s - 0.09, 0) / 0.2), 1.0), 512)
    out = 1.0 * open_ * even(bloom) + 0.16 * path(t, (0, 0), (0.06, 1), (0.2, 0.5), (seconds, 0)) * cloth(rng, seconds, 1800, 6000, 60, 0.5)
    lay(out, thump((165, 185)[v], (66, 73)[v], 0.3, 0.035, 0.012), 0, 2.4)
    lay(out, thump(300, 130, 0.12, 0.03, 0.01), 0.004, 0.8)
    return room(drive(out, 1.6), 0.14)


def whoosh_dive(rng, v):
    seconds, peak = ((0.95, 0.42), (0.85, 0.36))[v]
    t = clock(seconds)
    n = len(t)
    near = lambda s: np.exp(-np.abs((s - peak) / np.where(s < peak, 0.2, 0.17)) ** 1.6)
    # rushing up it sounds higher than going away
    passing = lambda s: 1.22 - 0.44 * ease((s - peak + 0.12) / 0.24)
    low = air(rng, n, lambda s, f: band(f, 150 * passing(s) * 2 ** near(s), 0.55), 1024)
    high = air(rng, n, lambda s, f: band(f, 520 * passing(s) * 2 ** (1.1 * near(s)), 0.5), 512)
    soft = cloth(rng, seconds, 1700, 4200, 28, 0.35)
    out = near(t) * even(low) + 0.8 * near(t) ** 1.5 * even(high) + 0.09 * near(t) ** 2 * soft
    return room(out * ease(t / 0.04) * ease((seconds - t) / 0.12), 0.08)


def grab(rng, v):
    seconds = 0.3
    out = silence(seconds)
    t = clock(seconds)
    snatch = cloth(rng, seconds, 700, 3800, 120, 0.7) * path(t, (0, 0), (0.012, 1), (0.05, 0.5), (0.085, 0.75), (0.13, 0.15), (seconds, 0))
    lay(out, snatch, 0, 0.42)
    for at in (0.004, 0.011, (0.024, 0.03)[v], (0.052, 0.046)[v]):
        lay(out, ring([logspan(rng, 1700, 2900)], [1], [0.012], 0.016), at, 0.35)
        lay(out, burst(rng, 0.004, 900, 6500), at, 0.5)
    lay(out, thump(210, 96, 0.12, 0.02, 0.003), 0.006, 1.3)
    lay(out, thump(330, 180, 0.06, 0.015, 0.002), (0.05, 0.044)[v], 0.6)
    return room(drive(out, 1.8), 0.12)


# ---- the shop

JINGLE = np.array([1, 2.42, 4.15, 6.1])


def door_chime(rng, v):
    seconds = 2.3
    t = clock(seconds)
    out = silence(seconds)
    bells = notes('C6 F6 A6 C7')
    # the spring throws the bells about, each at its own pace, and lets them come to rest
    for k, f0 in enumerate(bells):
        swing = (0.118, 0.103, 0.131, 0.094)[k] * (1, 1.06)[v]
        at = ((0.0, 0.021, 0.052, 0.012), (0.03, 0.0, 0.017, 0.058))[v][k]
        g = 1.0
        while at < 1.35 and g > 0.04:
            one = metal(rng, f0, (1.35, 1.2, 1.0, 0.85)[k], JINGLE, 1.35, 0.004, 1.2)
            lay(out, one, at, (0.75, 1, 0.8, 0.5)[k] * g * rng.uniform(0.75, 1.1))
            lay(out, burst(rng, 0.002, 3500, 11000), at, 0.07 * g)
            at += swing * rng.uniform(0.82, 1.2) * (1 + 0.4 * at)
            g *= rng.uniform(0.66, 0.82)
    spring = ring([412, 655, 1040, 1490], [1, 0.8, 0.5, 0.3], [0.8, 0.6, 0.5, 0.3], 0.9) * (0.6 + 0.4 * np.sin(TAU * 8.2 * clock(0.9)))
    lay(out, spring, 0, 0.09)
    return room(out, 0.3) * ease((seconds - t) / 0.8)


def counter_bell(rng, v):
    seconds = 2.8
    t = clock(seconds)
    out = silence(seconds)
    f0 = notes('C7')[0]
    # the same bell twice, its button pressed a little otherwise
    ratio = np.array([1, 1.0022, 2.36, 2.366, 4.02, 5.86])
    gains = np.array([1, 0.62, 0.46, 0.34, 0.24, 0.1]) * ((1, 1, 1, 1, 1, 1), (1, 0.8, 0.7, 0.8, 0.6, 0.4))[v]
    lay(out, ring(f0 * ratio, gains, [3.6, 3.2, 1.5, 1.35, 0.5, 0.2], 2.75), 0.024)
    lay(out, ring([f0 / 2.02], [1], [0.9], 0.8), 0.024, 0.1)
    lay(out, wood(rng, 640, 0.03, 0.5), 0, 0.12)
    lay(out, burst(rng, 0.0025, 2500, 9000), 0.024, 0.16)
    lay(out, wood(rng, 480, 0.04, 0.3), (0.15, 0.12)[v], 0.05)
    return room(out, 0.22) * ease((seconds - t) / 1.1)


def scrape(rng, seconds, f0, rate, wet=0.35):
    """Something pushed over a board."""
    n = count(seconds)
    rub = even(air(rng, n, lambda t, f: band(f, 2.2 * f0, 0.75) + 0.3 * band(f, 6 * f0, 0.6), 512) * rough(rng, n, rate, 0.7))
    return rub + wet * 3 * creak(rng, seconds, lambda at: rate * (1.1 - 0.4 * at / seconds), f0, 0.4)[:n]


def goods_take(rng, v):
    seconds = (0.36, 0.33, 0.4, 0.35)[v]
    t = clock(seconds)
    out = silence(seconds)
    f0 = (330, 420, 270, 370)[v]
    gone = (0.12, 0.1, 0.15, 0.11)[v]
    lay(out, scrape(rng, seconds, f0, 70) * ease(t / 0.02) * ease((gone - t) / 0.05), 0, 0.2)
    lay(out, wood(rng, 1.4 * f0, 0.07, 0.4), 0, 0.5)
    # its edge leaves the shelf last
    lay(out, wood(rng, 1.9 * f0, 0.09, 0.5), gone, 0.9)
    lay(out, wood(rng, 0.8 * f0, 0.12, 0.2), gone + 0.004, 0.55)
    lay(out, cloth(rng, 0.2, 700, 3200, 35, 0.4) * np.hanning(count(0.2)), gone - 0.02, 0.07)
    return room(out, 0.22)


def goods_put(rng, v):
    out = silence(0.36)
    f0 = (232, 286, 204, 258)[v]
    edge = (0.034, 0.026, 0.045, 0.03)[v]
    lay(out, wood(rng, 2.1 * f0, 0.07, 0.5), 0, 0.55)
    lay(out, wood(rng, f0, 0.16, 0.42), edge, 1.0)
    lay(out, wood(rng, 2.7 * f0, 0.05, 0.6), edge + 0.002, 0.35)
    lay(out, thump(170, 88, 0.13, 0.02), edge, 0.7)
    lay(out, wood(rng, 1.6 * f0, 0.06, 0.35), edge + (0.05, 0.043, 0.062, 0.048)[v], 0.2)
    return room(drive(out, 1.4), 0.24)


def goods_turn(rng, v):
    seconds, f0, rate = ((0.4, 300, 48), (0.34, 380, 60), (0.46, 255, 40))[v]
    t = clock(seconds)
    push = path(t, (0, 0), (0.05, 0.9), (0.45 * seconds, 0.6), (0.7 * seconds, 1), (seconds, 0))
    out = scrape(rng, seconds, f0, rate, 0.55) * push * 0.25
    lay(out, wood(rng, 1.8 * f0, 0.05, 0.35), 0.8 * seconds, 0.22)
    return room(out, 0.18)


def coin(rng, out, at, size, gain, wooden=1.0):
    """A coin put down: its edge, then its face in a quick rattle that ends flat."""
    f0 = 4300 / size
    gap = rng.uniform(0.028, 0.045)
    for k in range(4):
        lay(out, metal(rng, f0 * rng.uniform(0.99, 1.01), 0.19 if k == 0 else 0.09, COIN, 0.9, 0.006), at, gain * (0.55 if k else 0.8))
        lay(out, wood(rng, rng.uniform(720, 980), 0.045, 0.5), at, 0.75 * wooden * gain)
        at += gap
        gap *= rng.uniform(0.55, 0.68)
        gain *= rng.uniform(0.42, 0.6)
    return out


def coins(rng, v):
    times = ((0, 0.155, 0.32), (0, 0.13, 0.285, 0.41), (0, 0.19, 0.33), (0, 0.12, 0.23, 0.36, 0.47))[v]
    out = silence(times[-1] + 0.34)
    for k, at in enumerate(times):
        # the later ones land on those before them
        coin(rng, out, at + rng.uniform(-0.01, 0.01) * (k > 0), rng.uniform(0.85, 1.25), rng.uniform(0.75, 1), 1 - 0.45 * (k > 1))
        if k:
            lay(out, metal(rng, rng.uniform(4600, 6400), 0.16, COIN, 0.8, 0.008), at + 0.003, 0.3)
    return room(lowpass(out, 11000, 1), 0.2)


def coins_big(rng, v):
    seconds = 2.1
    t = clock(seconds)
    out = silence(seconds)
    # the purse is turned over: a rush, stragglers, and one that runs in circles before it lies down
    for at in np.sort(np.concatenate([0.03 + rng.gamma(2.3, 0.13, 62), rng.uniform(0.5, 1.15, 9)])):
        g = rng.lognormal(-0.75, 0.45)
        lay(out, metal(rng, logspan(rng, 3300, 6300), rng.uniform(0.1, 0.24), COIN, 0.9, 0.008), at, g)
        lay(out, wood(rng, rng.uniform(560, 1000), 0.05, 0.45), at, 0.8 * g * fall(at, 2.4))
    lay(out, cloth(rng, 0.5, 600, 2800, 40, 0.5) * np.hanning(count(0.5)), 0, 0.12)
    lay(out, thump(150, 85, 0.16), 0.12, 0.8)
    at, gap = 0.95, 0.082
    while gap > 0.012 and at < 1.75:
        g = 0.42 * ease((1.95 - at) / 0.9) + 0.08
        lay(out, metal(rng, 3900, 0.11, COIN, 0.9, 0.006), at, g)
        lay(out, wood(rng, 820, 0.03, 0.45), at, 0.5 * g)
        at += gap
        gap *= 0.925
    return room(lowpass(drive(out, 1.5), 10500, 1), 0.2) * ease((seconds - t) / 0.3)


def paper(rng, v):
    seconds = (0.72, 0.6, 0.5)[v]
    t = clock(seconds)
    out = silence(seconds)
    # the folds give one after another; between them the sheet only hisses
    folds = ((0.03, 0.24, 0.43), (0.02, 0.27), (0.12,))[v]
    for at in folds:
        for late in rng.exponential(0.035, 26):
            f = logspan(rng, 1300, 6500)
            lay(out, burst(rng, rng.uniform(0.003, 0.011), 0.6 * f, 2.2 * f), at + late, 0.55 * rng.lognormal(-0.7, 0.7) * fall(late, 0.35))
        lay(out, ring([310, 520, 870], [1, 0.8, 0.5], [0.03, 0.025, 0.02], 0.035), at, 0.1)
    hiss = cloth(rng, seconds, 1500, 6000, 55, 0.55)
    body = cloth(rng, seconds, 350, 1100, 25, 0.5, 512)
    shape = sum(np.exp(-((t - at - 0.06) / (0.07, 0.08, 0.14)[v]) ** 2) for at in folds)
    out += shape * (0.13 * hiss + 0.06 * body)
    return room(out * ease((seconds - t) / 0.15), 0.1)


def stamp(rng, v):
    out = silence(0.42)
    # rubber on paper on a thick board, and the handle that rattles in its socket
    lay(out, thump(185, 82, 0.17, 0.022, 0.003), 0, 1.3)
    lay(out, wood(rng, 212, 0.15, 0.22), 0, 1.0)
    lay(out, burst(rng, 0.035, 180, 1900), 0, 0.5)
    lay(out, wood(rng, 730, 0.05, 0.5), 0.006, 0.32)
    t = clock(0.09)
    lay(out, cloth(rng, 0.09, 900, 3400, 60, 0.4) * np.hanning(len(t)), 0.15, 0.09)
    lay(out, wood(rng, 610, 0.04, 0.35), 0.225, 0.12)
    return room(drive(out, 1.7), 0.22)


def sign_flip(rng, v):
    seconds = 1.05
    t = clock(seconds)
    out = silence(seconds)
    for at in np.sort(np.concatenate([rng.uniform(0, 0.3, 13), rng.uniform(0.34, 0.75, 9)])):
        lay(out, metal(rng, logspan(rng, 2300, 4300), 0.07, COIN, 0.7, 0.01), at, 0.17 * rng.uniform(0.3, 1) * fall(at, 2))
    turn = cloth(rng, 0.3, 260, 900, 14, 0.2, 1024) * np.hanning(count(0.3)) ** 1.5
    lay(out, turn, 0.02, 0.13)
    for at, g, f0 in ((0.29, 1, 262), (0.478, 0.6, 284)):
        lay(out, wood(rng, f0, 0.17, 0.5), at, g)
        lay(out, wood(rng, 2.6 * f0, 0.07, 0.6), at + 0.002, 0.45 * g)
        lay(out, thump(190, 120, 0.09), at, 0.45 * g)
    lay(out, creak(rng, 0.16, lambda at: 46 + 90 * at, 640), 0.62, 0.07)
    return room(drive(out, 1.4), 0.2) * ease((seconds - t) / 0.2)


def candle_out(rng, v):
    seconds = 1.0
    t = clock(seconds)
    n = len(t)
    blow = air(rng, n, lambda s, f: band(f, 520 + 900 * np.exp(-((s - 0.07) / 0.05) ** 2), 0.75) + 0.2 * band(f, 2700, 0.6), 512)
    out = even(blow) * path(t, (0, 0), (0.05, 0.9), (0.1, 1), (0.17, 0.12), (0.24, 0))
    out += 0.5 * thump_at(t, 0.1, 120, 70, 0.1)
    # the wick dies in its own wax
    hiss = air(rng, n, lambda s, f: band(f, 5200 - 1700 * np.clip(s, 0, 1), 0.5), 256)
    out += 0.3 * even(hiss) * rough(rng, n, 60, 0.35) * path(t, (0.1, 0), (0.17, 1), (0.3, 0.55), (0.6, 0.2), (0.97, 0))
    for at in 0.16 + rng.exponential(0.16, 14):
        lay(out, burst(rng, 0.004, 1800, 8000), at, 0.7 * rng.uniform(0.2, 0.8) * fall(at - 0.16, 1.2))
    return room(out, 0.12)


def thump_at(t, at, high, low, t60):
    out = np.zeros(len(t))
    return lay(out, thump(high, low, t60, 0.03, 0.01), at)


def one_drip(rng, out, at, gain, f0):
    """A drop meets the water: a tick, then the bubble it pulled under."""
    lay(out, burst(rng, 0.0025, 1800, 8000), at, 0.22 * gain)
    lay(out, bubble(f0, 0.075, 0.55), at + 0.012, gain)
    lay(out, bubble(f0 * 1.63, 0.03, 0.4), at + 0.02, 0.35 * gain)
    return out


def trough_splash(rng, v):
    seconds = 2.9
    t = clock(seconds)
    n = len(t)
    out = silence(seconds)
    # the slap, the hole in the water closing with a gulp, the sheet of water thrown up
    lay(out, burst(rng, 0.1, 180, 7000), 0, 1.3)
    lay(out, thump(170, (58, 64)[v], 0.3, 0.03), 0, 1.6)
    lay(out, wood(rng, (128, 142)[v], 0.22, 0.25), 0.006, 0.8)
    lay(out, bubble((92, 104)[v], 0.42, 1.1), 0.085, 1.5)
    lay(out, bubble((168, 150)[v], 0.24, 0.9), 0.13, 0.8)
    sheet = air(rng, n, lambda s, f: band(f, 900 + 2600 * np.exp(-np.maximum(s - 0.03, 0) / 0.3), 0.95), 512)
    lay(out, even(sheet) * rough(rng, n, 38, 0.35) * path(t, (0, 0), (0.035, 1), (0.16, 0.8), (0.4, 0.34), (0.9, 0.09), (1.7, 0)), 0, 0.42)
    for at in 0.03 + rng.gamma(1.7, 0.11, 150):
        lay(out, bubble(logspan(rng, 320, 2100), rng.uniform(0.02, 0.08), rng.uniform(0.2, 0.9)), at, 0.5 * rng.lognormal(-0.8, 0.5) * fall(at, 1.8))
    # it comes down again, in the trough and beside it
    back = (0.5, 0.56)[v]
    lay(out, burst(rng, 0.12, 250, 5000), back, 0.32)
    for at in back - 0.1 + rng.gamma(2.6, 0.075, 170):
        f = logspan(rng, 900, 5200)
        lay(out, burst(rng, rng.uniform(0.004, 0.014), 0.6 * f, 1.9 * f), at, 0.42 * rng.lognormal(-0.9, 0.6) * fall(at - back, 1.5))
        if rng.uniform() < 0.5:
            lay(out, bubble(logspan(rng, 500, 2400), rng.uniform(0.02, 0.05)), at + 0.01, 0.3 * rng.lognormal(-0.8, 0.5))
    # the rest rocks from end to end
    slosh = air(rng, n, lambda s, f: band(f, 330, 0.7) + 0.35 * band(f, 1100, 0.6), 1024)
    lay(out, even(slosh) * (0.5 + 0.5 * np.cos(TAU * 1.9 * (t - back))) ** 1.5 * path(t, (0.3, 0), (0.6, 1), (1.6, 0.3), (2.6, 0)), 0, 0.16)
    out = drive(out, 2.0)
    at = (1.18, 1.1)[v]
    for k in range(8):
        one_drip(rng, out, at, (0.24, 0.2, 0.26, 0.17, 0.2, 0.13, 0.15, 0.1)[k], logspan(rng, 650, 1500))
        at += rng.uniform(0.1, 0.2) * (1 + 0.16 * k)
    return room(out, 0.08) * ease((seconds - t) / 0.3)


def drip(rng, v):
    out = silence(0.3)
    one_drip(rng, out, 0, 1, (820, 1060)[v])
    if v:
        lay(out, bubble(1530, 0.05, 0.4), 0.092, 0.22)
    return room(out, 0.35)


def heart_beat(rng, v):
    out = silence(0.52)
    lay(out, thump(98, 52, 0.2, 0.03, 0.014), 0, 1)
    lay(out, thump(122, 64, 0.16, 0.025, 0.012), 0.185, 0.72)
    # the chest around it
    lay(out, thump(205, 128, 0.12, 0.03, 0.01), 0.004, 0.34)
    lay(out, thump(240, 150, 0.1, 0.03, 0.01), 0.188, 0.28)
    # pressed a little, so that small speakers have something to give back of it
    out = drive(out + 0.12, 2.6)
    return lowpass(out - out[-1], 420)


# ---- instruments

def notes(names):
    """'D3 A3' as frequencies."""
    keys = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}
    return [440 * 2 ** ((keys[n[0]] + n.count('#') - n.count('b') + 12 * int(n[-1]) - 57) / 12) for n in names.split()]


def pluck(rng, f0, loud=0.8, t60=None, soft=0.0):
    """A string plucked with the finger over a wooden box. A harder pluck is a brighter one."""
    t60 = t60 or 1.05 * (220 / f0) ** 0.45
    h = np.arange(1, int(min(8500 / f0, 42)) + 1)
    f = f0 * h * np.sqrt(1 + 0.00018 * h * h)
    where = rng.uniform(0.17, 0.24)
    gains = np.sin(np.pi * h * where) / h * np.exp(-f / (900 + 2600 * loud * (1 - soft)))
    gains *= 0.5 + band(f, 190, 0.5) + 0.8 * band(f, 430, 0.5) + 0.35 * band(f, 1150, 0.5)
    t60s = t60 / (1 + (f / 1500) ** 1.1)
    seconds = min(1.05 * t60, 2.6)
    out = ring(f, gains, t60s, seconds, 1 + 0.004 * loud * np.exp(-clock(seconds) / 0.03))
    out *= ease(clock(seconds) / (0.0015 + 0.005 * soft))
    out = level(out)
    lay(out, burst(rng, 0.022, 140, 1500), 0, 0.16 * (1 - 0.6 * soft))
    lay(out, thump(210, 160, 0.05, 0.01), 0, 0.12)
    return loud * out


def celesta(rng, f0, loud=0.8, t60=None):
    """Little steel bars over wooden boxes, struck with felt."""
    t60 = t60 or 1.9 * (880 / f0) ** 0.5
    out = ring(f0 * np.array([1, 1.0011, 2.0, 4.08, 9.3]), [1, 0.5, 0.07, 0.2 * loud, 0.04 * loud], t60 * np.array([1, 0.9, 0.6, 0.28, 0.08]),
               min(t60, 2.4))
    out *= ease(clock(len(out) / SR) / 0.0018)
    lay(out, burst(rng, 0.012, 500, 3500), 0, 0.05)
    return loud * level(out)


def reed(rng, f, blown, kind='clarinet'):
    """A small wind instrument following the pitch `f`, blown as hard as told."""
    n = len(f)
    turn = TAU * np.cumsum(f * semis(0.05 * slow(rng, n, 6))) / SR
    if kind == 'clarinet':
        # a pipe shut at one end: the even overtones are missing, the more so the lower they are
        edge = 750 + 1500 * blown
        gain = lambda h, at: ((1 if h % 2 else 0.05 + 0.035 * h) * (0.75 + 0.5 * band(h * f[at], 1500, 0.5))
                              / h ** 0.55 / (1 + (h * f[at] / edge[at]) ** 2.3))
        tone = harmonics(turn, gain, int(min(8000 / np.min(f), 24)))
        hiss, g = (lambda t, k: band(k, 1700, 0.7) + 0.4 * band(k, 4200, 0.5)), 0.02
    else:
        edge = 420 + 1000 * blown
        gain = lambda h, at: ((0.32 + 1.3 * band(h * f[at], 470, 0.4) + 0.5 * band(h * f[at], 1180, 0.28)) / (1 + (h * f[at] / (1.6 * edge[at])) ** 2.2))
        tone = harmonics(turn, gain, int(min(6000 / np.min(f), 46)))
        tone *= 1 + 0.06 * slow(rng, n, 40)
        hiss, g = (lambda t, k: band(k, 900, 0.8)), 0.03
    return blown * (tone / (1.6 if kind == 'clarinet' else 2.6) + g * air(rng, n, hiss, 512))


def phrase(rng, line, beat, kind='clarinet', tail=0.12, short=0.0, bend=0.0):
    """A line of (beat, beats, Hz, loudness, tied) played in one breath: pitch and wind run through all of it, so that one
    note leads into the next. `short` is how much of each note is left silent, `bend` how far a note is scooped into, in
    semitones."""
    end = max(at + long for at, long, *_ in line) * beat + tail
    t = clock(end)
    f = np.full(len(t), line[0][2])
    blown, lean = np.zeros(len(t)), 1.0
    for k, (at, long, pitch, loud, tied) in enumerate(line):
        first, last = at * beat, (at + long * (1 - short)) * beat
        next_tied = k + 1 < len(line) and line[k + 1][4]
        late = rng.uniform(-0.006, 0.008) if k else 0.0
        way = ease((t - first - late) / (0.03 if tied else 0.004))
        if tied:
            lean = lean * (1 - 0.16 * np.exp(-((t - first - 0.012) / 0.022) ** 2))
        f = f * (pitch / f) ** way
        if bend:
            f = f * semis(-bend * np.exp(-np.maximum(t - first, 0) / 0.035) * (t >= first - 0.004))
        attack = 0.03 if not tied else 0.02
        wind = loud * ease((t - first + 0.012 * (k > 0)) / attack) * ease((last + (0.05 if next_tied else tail * 0.8) - t) / (0.05 if next_tied else tail))
        # a long note swells and leans back
        inside = np.clip((t - first) / max(last - first, 0.05), 0, 1)
        blown = np.maximum(blown, wind * (0.78 + 0.22 * np.sin(np.pi * inside ** 0.7)))
        if long * beat > 0.4:
            f = f * semis((t >= first) * (t < last + tail) * 0.13 * ease((t - first - 0.18) / 0.3) * np.sin(TAU * 5.1 * (t - first)))
    return reed(rng, f, blown * lean, kind)


def swish(rng, seconds, loud=1.0, bright=1.0):
    """A wire brush drawn over a drum skin."""
    n = count(seconds)
    t = clock(seconds)
    out = air(rng, n, lambda s, f: band(f, 4300 * bright, 0.65) + 0.25 * band(f, 1500, 0.6), 256) * rough(rng, n, 80, 0.25)
    return loud * 0.3 * even(out) * ease(t / (0.12 * seconds)) * ease((seconds - t) / (0.75 * seconds)) ** 1.3


def tap(rng, loud=1.0):
    """The same brush let fall on it."""
    out = silence(0.12)
    lay(out, burst(rng, 0.055, 900, 9000), 0, 0.7)
    lay(out, thump(230, 178, 0.08, 0.012), 0, 0.5)
    return loud * level(out)


def block(rng, f0, loud=1.0):
    """A temple block: the hollow 'tock' of comic music."""
    return loud * level(ring(f0 * np.array([1, 2.7, 4.9]), [1, 0.25, 0.1], [0.11, 0.05, 0.025], 0.12) + lay(silence(0.12), burst(rng, 0.004, 500, 5000), 0, 0.2))


def tune(text, start=0.0):
    """'A4:2 r:1 C5:1~' as (beat, beats, Hz, tied to the one before); bars may be parted by |."""
    out = []
    at = start
    for word in text.replace('|', ' ').split():
        name, _, long = word.partition(':')
        tied = long.endswith('~')
        long = float(long.rstrip('~') or 1)
        if name != 'r':
            out.append((at, long, notes(name)[0], tied))
        at += long
    return out, at


# ---- what comes of it, said with instruments

def errand_begin(rng, v):
    seconds = 2.5
    t = clock(seconds)
    out = silence(seconds)
    beat = 0.17
    for k, (name, g) in enumerate((('F3', 0.8), ('A3', 0.6), ('C4', 0.65), ('F4', 0.8))):
        lay(out, pluck(rng, notes(name)[0], g), k * beat, 0.7)
    line = [(4, 1.5, 'C5', 0.8, False), (5.5, 0.75, 'B4', 0.7, True), (6.25, 2.9, 'C5', 0.9, True)]
    lay(out, phrase(rng, [(at - 4, long, notes(name)[0], loud, tied) for at, long, name, loud, tied in line], beat, bend=0.25), 4 * beat, 0.62)
    for at, chord, g in ((4, 'F2', 0.8), (6.25, 'C3 G3 Bb3 E4', 0.55)):
        for k, f0 in enumerate(notes(chord)):
            lay(out, pluck(rng, f0, g), at * beat + 0.012 * k, 0.6)
    for k, name in enumerate(('E5', 'G5', 'Bb5', 'C6')):
        lay(out, celesta(rng, notes(name)[0], 0.75), (7.2 + 0.5 * k) * beat, 0.34)
    return room(out, 0.3) * ease((seconds - t) / 0.7)


def got_one(rng, v):
    seconds = 1.25
    t = clock(seconds)
    out = silence(seconds)
    for at, name, g in ((0, 'C4', 0.7), (0.1, 'F4', 0.8), (0.1, 'A3', 0.5), (0.2, 'A4', 0.85)):
        lay(out, pluck(rng, notes(name)[0], g), at, 0.75)
    for at, name, g in ((0.2, 'A5', 0.6), (0.3, 'C6', 0.8), (0.31, 'F6', 0.4)):
        lay(out, celesta(rng, notes(name)[0], g), at, 0.6)
    return room(out, 0.3) * ease((seconds - t) / 0.5)


def errand_won(rng, v):
    seconds = 4.6
    t = clock(seconds)
    out = silence(seconds)
    beat = 0.235
    # the shop's own waltz, in a good mood
    lead, _ = tune('C5:0.5 C5:0.5 | F5:1.5 E5:0.5~ F5:1~ | A5:1.5 F5:0.5~ C5:1~ | D5:1 F5:1~ Bb5:1~ | A5:1 G5:0.5 A5:0.5 G5:1 | F5:3.4')
    lay(out, phrase(rng, [(at, long, f0, 0.75 + 0.2 * (long > 1), tied) for at, long, f0, tied in lead], beat, tail=0.22, bend=0.12), 0, 0.6)
    bars = (('F2', 'A3 C4 F4'), ('A2', 'A3 C4 F4'), ('Bb2', 'Bb3 D4 F4'), ('C3', 'Bb3 C4 E4'))
    for k, (low, chord) in enumerate(bars):
        at = (1 + 3 * k) * beat
        lay(out, pluck(rng, notes(low)[0], 0.9), at, 0.62)
        for b in (1, 2):
            for f0 in notes(chord):
                lay(out, pluck(rng, f0, 0.6), at + b * beat + rng.uniform(0, 0.012), 0.27)
    last = 13 * beat
    for k, f0 in enumerate(notes('F2 C3 A3 C4 F4')):
        lay(out, pluck(rng, f0, 0.95), last + 0.018 * k, 0.5)
    for k, name in enumerate(('F5', 'A5', 'C6', 'F6', 'A6', 'C7')):
        lay(out, celesta(rng, notes(name)[0], 0.8 - 0.06 * k), last + 0.075 * k, 0.32)
    for k, name in enumerate(('F5', 'A5', 'Bb5', 'A5')):
        lay(out, celesta(rng, 2 * notes(name)[0], 0.5), (1 + 3 * k) * beat, 0.24)
    lay(out, pluck(rng, notes('F3')[0], 0.9), last + 2.6 * beat, 0.4)
    lay(out, pluck(rng, notes('F2')[0], 1.0), last + 2.6 * beat, 0.6)
    return room(out, 0.32) * ease((seconds - t) / 0.9)


def errand_lost(rng, v):
    seconds = 3.3
    t = clock(seconds)
    out = silence(seconds)
    beat = 0.36
    # four steps down, each let go with a droop, the last one all the way to the floor
    for k, (low, high, long) in enumerate((('F3', 'A4', 0.86), ('E3', 'Ab4', 0.86), ('Eb3', 'G4', 0.86), ('D3', 'F#4', 3.1))):
        for name, kind, g in ((low, 'bassoon', 0.75), (high, 'clarinet', 0.72)):
            f0 = notes(name)[0]
            span = clock(long * beat + 0.1)
            whole = span / span[-1]
            wobble = 0.55 * ease((whole - 0.1) / 0.25) * np.sin(TAU * 5.6 * span) * (long > 2)
            f = f0 * semis(-0.5 * np.exp(-span / 0.03) - (0.7 * whole ** 3 if long < 2 else 5.5 * ease((whole - 0.45) / 0.55) ** 1.3) + wobble)
            blown = 0.9 * ease(span / 0.035) * ease((span[-1] - span) / (0.1 if long < 2 else 0.5))
            blown *= 1 if long < 2 else 1 - 0.25 * whole
            lay(out, reed(rng, f, blown, kind), k * beat, g)
        lay(out, pluck(rng, notes(low)[0] / 2, 0.75), k * beat, 0.5)
    for at, name, g in ((6.35, 'C3', 0.7), (6.95, 'F2', 1.0)):
        lay(out, pluck(rng, notes(name)[0], g, 0.7), at * beat, 0.8)
    lay(out, block(rng, 520), 6.95 * beat, 0.16)
    return room(out, 0.28) * ease((seconds - t) / 0.4)


def star(rng, v):
    seconds = 1.3
    t = clock(seconds)
    out = silence(seconds)
    top = ('F5 F6', 'A5 A6', 'C6 F6 C7')[v]
    for k, f0 in enumerate(notes(top)):
        lay(out, celesta(rng, f0, (0.95, 0.5, 0.45)[k]), 0.016 * k, 0.7)
    lay(out, pluck(rng, notes(('F4', 'A4', 'C5')[v])[0], 0.9), 0, 0.6)
    lay(out, pluck(rng, notes(('F3', 'F3', 'F3')[v])[0], 0.6), 0, 0.3)
    # the glitter after it, and more of it for the third
    for at in 0.06 + rng.exponential(0.12, (5, 7, 12)[v]):
        name = rng.choice(['F6', 'A6', 'C7', 'F7'])
        lay(out, celesta(rng, notes(name)[0], 0.5, 0.5), at, 0.13 * fall(at, 1.6))
    return room(out, 0.3) * ease((seconds - t) / 0.5)


def noticed(rng, v):
    seconds = 1.05
    out = silence(seconds)
    for at, chord, g in ((0, 'D3 Ab3 D4', 0.85), (0.11, 'D3 Ab3 D4 Ab4 D5', 1.0)):
        for k, f0 in enumerate(notes(chord)):
            lay(out, pluck(rng, f0, g, 0.55), at + 0.003 * k, 0.5)
    lay(out, tap(rng), 0.11, 0.2)
    t = clock(0.72)
    f = path(t, (0, 236), (0.08, 262), (0.3, 268), (0.5, 296), (0.7, 306))
    lay(out, level(owl(rng, f, puffs(t, (0, 0.05, 0.7, 0.42, 1)), mouth(t, (0, 'oo'), (0.3, 'oh'), (0.6, 'oo')))), 0.2, 0.62)
    return room(out, 0.26) * ease((seconds - clock(seconds)) / 0.2)


def safe(rng, v):
    seconds = 1.45
    t = clock(seconds)
    out = silence(seconds)
    for at, names, g in ((0, 'Bb4 G3', 0.6), (0.27, 'A4 F3', 0.72)):
        for k, f0 in enumerate(notes(names)):
            lay(out, pluck(rng, f0, g, 1.3, 0.75), at, (1, 0.6)[k])
    lay(out, celesta(rng, notes('A5')[0], 0.35), 0.29, 0.22)
    return room(out, 0.32) * ease((seconds - t) / 0.6)


# ---- the counter's own small sounds

def ui_hover(rng, v):
    return lay(silence(0.06), ring([1180, 2650], [1, 0.25], [0.035, 0.018], 0.05) * ease(clock(0.05) / 0.0015))


def ui_click(rng, v):
    out = silence(0.13)
    lay(out, wood(rng, 640, 0.08, 0.35), 0, 0.9)
    lay(out, wood(rng, 1310, 0.05, 0.4), 0.011, 0.45)
    lay(out, thump(260, 190, 0.05, 0.01), 0, 0.3)
    return room(out, 0.12)


def ui_offer(rng, v):
    out = silence(0.055)
    lay(out, ring([1560, 3180, 4700], [1, 0.35, 0.12], [0.026, 0.015, 0.009], 0.04))
    lay(out, burst(rng, 0.0022, 1500, 7000), 0, 0.25)
    return lowpass(out, 5500)


# ---- what goes on all the time, in stereo

def round_lay(out, sound, at, gain=1.0, side=0.0):
    """Adds a sound to a loop, over whose end it runs on into the start. `side` is -1 at the left and 1 at the right."""
    where = (count(at) + np.arange(len(sound))) % len(out)
    angle = (side + 1) * np.pi / 4
    # what is at one side reaches the other ear a little later
    late = count(0.0004 * abs(side))
    for ear, g in ((0, np.cos(angle)), (1, np.sin(angle))):
        away = late if (ear == 0) == (side > 0) else 0
        np.add.at(out[:, ear], (where + away) % len(out), gain * 1.414 * g * sound)
    return out


def hall(t60, high, seeds=(31, 32), early=0.012):
    """The tail of a room for each ear."""
    out = []
    for seed in seeds:
        rng = np.random.default_rng(seed)
        n = count(t60 * 1.1)
        tail = air(rng, n, lambda t, f: 10 ** (-3 * np.maximum(t, 0) / (t60 / (1 + (f / high) ** 1.2))) * band(f, 600, 1.9), 512)
        tail *= ease((clock(t60 * 1.1) - early * 0.4) / early)
        out.append(tail / np.sqrt(np.sum(tail ** 2)))
    return np.stack(out, 1)


def round_room(x, wet, tail):
    """The hall around a loop, whose end echoes into its start."""
    n = len(x)
    back = np.fft.irfft(np.fft.rfft(x, axis=0) * np.fft.rfft(np.pad(tail, ((0, n - len(tail)), (0, 0))), axis=0), n, axis=0)
    return x + wet * back


def ambience(rng, v):
    n = 4136 * 256
    length = n / SR
    p = rng.uniform(size=16)
    turn = lambda t, k, q: np.sin(TAU * (k * t / length + q))
    gust = lambda t: np.exp(0.42 * turn(t, 2, p[0]) + 0.3 * turn(t, 3, p[1]) + 0.24 * turn(t, 5, p[2]))
    # wind around the stump, heard through its wall, and the leaves over it, which come through the door
    wind = lambda t, f: gust(t) * (band(f, 210 * gust(t) ** 0.5, 0.8) + 0.12 * band(f, 540 * 2 ** (0.35 * turn(t, 3, p[3])), 0.1))
    leaves = lambda t, f: gust(t - 0.6) ** 1.5 * (band(f, 2300 * gust(t) ** 0.35, 0.75) + 0.3 * band(f, 4800, 0.4))
    middle, sides = (even(air(rng, n, wind, 1024, True)) for _ in range(2))
    rustle = [even(air(rng, n, leaves, 512, True) * np.exp(0.35 * np.clip(_round_slow(rng, n, 11), -2, 2))) for _ in range(2)]
    out = np.stack([0.014 * (middle + 0.5 * sides) + 0.0034 * rustle[0] + 0.0022 * rustle[1],
                    0.014 * (middle - 0.5 * sides) + 0.0034 * rustle[1] + 0.0022 * rustle[0]], 1)
    near = np.zeros((n, 2))
    # the clock on the back wall: 24 beats fit the loop
    for k in range(24):
        one = silence(0.12)
        f0 = (1480, 1180)[k % 2]
        lay(one, wood(rng, f0, 0.035, 0.45), 0, 0.8)
        lay(one, ring([2.9 * f0, 4.3 * f0], [1, 0.4], [0.03, 0.015], 0.035), 0.001, 0.22)
        lay(one, wood(rng, 430, 0.05, 0.2), 0.002, 0.5)
        lay(one, burst(rng, 0.002, 2000, 7000), 0.031, 0.12)
        round_lay(near, lowpass(one, 5000, 1), (k + 0.45) * length / 24, 0.1 * rng.uniform(0.85, 1.1), 0.25)
    for at, seconds, rate, f0, g, side in ((5.4, 0.55, 26, 430, 0.034, -0.6), (12.7, 0.8, 19, 350, 0.03, 0.55), (13.75, 0.3, 34, 390, 0.018, 0.55),
                                           (20.3, 0.45, 30, 520, 0.026, -0.2)):
        t = clock(seconds)
        one = creak(rng, seconds, lambda s, r=rate, l=seconds: r * (0.75 + 0.9 * np.sin(np.pi * min(s / l, 1))), f0, 0.22)
        round_lay(near, one * np.sin(np.pi * t / seconds) ** 0.7, at, g, side)
    # one cricket, far off, that stops to listen
    for first, chirps in ((1.6, 7), (9.2, 9), (17.4, 6)):
        for c in range(chirps):
            for k in range(4):
                t = clock(0.021)
                chirp = np.sin(TAU * (4150 + 90 * np.sin(np.pi * t / 0.021)) * t) * np.hanning(len(t))
                round_lay(near, chirp, first + 0.47 * c + 0.034 * k + rng.uniform(0, 0.004), 0.009 * (0.6, 0.9, 1, 0.85)[k] * np.sin(np.pi * (c + 0.7) / (chirps + 0.4)), -0.75)
    return out + round_room(near, 0.5, hall(0.5, 2200))


def _round_slow(rng, n, rate):
    """slow() for a loop."""
    x = np.fft.rfft(rng.normal(size=n))
    x *= np.exp(-(np.fft.rfftfreq(n, 1 / SR) / rate) ** 2)
    x = np.fft.irfft(x, n)
    return x / np.std(x)


# bass note and what the strings pluck over it, a bar each
WALTZ = '''F2 A3 C4 F4 | F#2 A3 C4 Eb4 | G2 Bb3 D4 F4 | C3 Bb3 C4 E4 | A2 A3 C4 F4 | D3 A3 C4 F#4 | G2 Bb3 D4 E4 | F2 A3 C4 F4 |
F2 A3 C4 F4 | F#2 A3 C4 Eb4 | G2 Bb3 D4 F4 | Bb2 Bb3 Db4 G4 | C3 A3 C4 F4 | D3 A3 C4 F#4 | C3 Bb3 D4 E4 | F2 A3 C4 E4 |
D3 A3 D4 F4 | C#3 A3 E4 G4 | C3 A3 D4 F4 | B2 G3 D4 F4 | Bb2 F3 Bb3 D4 | A2 A3 C4 F4 | G2 Bb3 D4 F4 | C3 Bb3 E4 G4 |
F2 A3 C4 F4 | F#2 A3 C4 Eb4 | G2 Bb3 D4 F4 | C3 Bb3 C4 E4 | A2 A3 C4 F4 | D3 A3 C4 F#4 | G2 Bb3 D4 E4 | F2 A3 C4 F4 |
Bb2 F3 Bb3 D4 | Bb2 F3 Bb3 Db4 | A2 A3 C4 F4 | Ab2 F3 B3 D4 | G2 F3 Bb3 D4 | C3 E3 Bb3 C4 | F2 A3 C4 F4 | C3 E3 Bb3 C4'''


def bars(text):
    return [notes(bar) for bar in text.split('|')]


def music_shop(rng, v):
    beat = 60 / 106
    length = 120 * beat
    out = np.zeros((count(length), 2))
    late = lambda: rng.uniform(-0.007, 0.011)
    for k, (low, *chord) in enumerate(bars(WALTZ)):
        at = 3 * k * beat
        thin = 32 <= k < 38
        round_lay(out, pluck(rng, low, rng.uniform(0.62, 0.74), soft=0.35), at + late(), 0.38, 0.12)
        for b in (1, 2):
            if thin and b == 2:
                continue
            strum = late()
            for j, f0 in enumerate(chord):
                round_lay(out, pluck(rng, f0, rng.uniform(0.4, 0.52) - 0.05 * (b == 2), soft=0.55), at + b * beat + strum + 0.009 * j, 0.165, -0.4)
    # the clarinet has the tune; it leans on the notes just beside the right ones
    clarinet = (
        (0, 'C5:2 B4:1~ | C5:1~ Eb5:1~ C5:1~ | D5:2 Bb4:1~ | G4:2 E4:1~'),
        (12, 'F4:1 A4:1~ C5:1~ | Eb5:1~ D5:1~ C5:1~ | Bb4:1 G4:1~ E4:1~ | F4:2'),
        (24, 'C5:2 B4:1~ | C5:1~ Eb5:1~ C5:1~ | D5:2 F5:1~ | Db5:2~ Bb4:1~'),
        (36, 'C5:1 A4:1~ F4:1~ | F#4:1 A4:1~ C5:1~ | Bb4:1 D5:1~ G4:1~ | A4:2.6'),
        (62, 'r:0 A4:0.5 Bb4:0.5~ | r:3'),
        (68, 'D4:0.5 F4:0.5~ Bb4:1~'),
        (84, 'F4:1 A4:1~ C5:1~ | Eb5:1~ D5:1~ C5:1~ | Bb4:1 G4:1~ E4:1~ | F4:2.4'),
        (96, 'D5:2.7 | Db5:2.7 | C5:2 A4:1~ | B4:2 D5:1~'),
        (108, 'Bb4:2 D5:1~ | C5:1 Bb4:1~ G4:1~ | A4:1 C5:1~ F5:1~ | E5:1.5 r:0.5 G4:0.5 B4:0.5~'),
    )
    for start, text in clarinet:
        line, _ = tune(text)
        # every four bars are one breath: it grows into their middle and goes out of them softly
        played = [(at, long, f0, 0.44 + 0.2 * np.sin(np.pi * ((at % 12) + 1.5) / 14) + 0.05 * (at % 3 == 0), tied) for at, long, f0, tied in line]
        round_lay(out, phrase(rng, played, beat, tail=0.17, short=0.05, bend=0.12), start * beat, 0.145, -0.12)
    # the celesta answers, and has the middle to itself
    celeste = (
        (9, 'r:1 E6:0.5 G6:0.5 Bb6:1'), (21, 'r:1 F5:0.5 A5:0.5 C6:1'), (33, 'r:1 G5:0.5 Bb5:0.5 Db6:1'), (45, 'r:1 C6:0.5 E6:0.5 F6:1'),
        (48, 'A5:2 F5:1 | G5:2 E5:1 | F5:1 E5:1 D5:1 | D5:2 F5:1 | D5:1 F5:1 Bb5:1 | A5:2 C5:1 | Bb5:1 A5:1 G5:1 | G5:1 E5:0.5 C5:0.5 r:1'),
        (72, 'C6:2 B5:1 | C6:1 Eb6:1 C6:1 | D6:2 Bb5:1 | G5:2 E5:1'), (93, 'r:1 F5:0.5 A5:0.5 C6:1'),
        (96, 'r:1 F6:1 D6:1 | r:1 F6:1 Db6:1 | r:1 F6:1 C6:1 | r:1 F6:1 B5:1'), (114, 'r:1 A5:0.5 C6:0.5 F6:1'),
    )
    for start, text in celeste:
        line, _ = tune(text, start)
        for at, long, f0, _ in line:
            round_lay(out, celesta(rng, f0, rng.uniform(0.5, 0.64)), at * beat + late(), 0.13, 0.45)
    # on tiptoe back to the beginning
    for k, f0 in enumerate(notes('C3 D3 Eb3 E3')):
        round_lay(out, pluck(rng, f0, 0.5, 0.5, 0.4), (118 + 0.5 * k) * beat, 0.24, 0.12)
    return round_room(out, 0.34, hall(1.15, 2600))


CHASE = '''D3 A2 D4 F4 A4 | D3 A2 D4 F4 A4 | G2 D3 D4 G4 Bb4 | A2 E3 C#4 G4 A4 | D3 A2 D4 F4 A4 | F#2 D3 C4 F#4 A4 | G2 A2 D4 G4 Bb4 | D3 D2 D4 F4 A4 |
Bb2 F2 D4 F4 Bb4 | G2 D3 D4 G4 Bb4 | C3 G2 E4 G4 Bb4 | F2 C3 C4 F4 A4 | Bb2 F2 D4 F4 Bb4 | E3 E2 C#4 G4 Bb4 | A2 A2 C#4 E4 G4 | A2 A2 C#4 E4 G4 |
D3 A2 D4 F4 A4 | Eb3 Bb2 Eb4 G4 Bb4 | E3 A2 C#4 E4 G4 | D3 A2 D4 F4 A4 | G2 D3 D4 G4 Bb4 | F2 A2 D4 F4 A4 | E2 B2 D4 E4 G#4 | A2 A2 C#4 E4 G4'''


def music_chase(rng, v):
    beat = 60 / 174
    length = 96 * beat
    half = beat / 2
    out = np.zeros((count(length), 2))
    late = lambda: rng.uniform(-0.004, 0.006)
    for k, (low, other, *chord) in enumerate(bars(CHASE)):
        at = 4 * k * beat
        stop = k == 15
        for b in range(4):
            if stop and b > 1:
                break
            # the bassoon trots along unless it has the tune itself
            if k // 8 != 1:
                f0 = other if b % 2 else low
                round_lay(out, phrase(rng, [(0, 0.5, f0, 0.8 if b == 0 else 0.66, False)], beat, 'bassoon', 0.05), at + b * beat + late(), 0.13, 0.15)
            round_lay(out, pluck(rng, other if b % 2 else low, 0.8, 0.45), at + b * beat + late(), 0.3, 0.15)
            for f0 in chord:
                round_lay(out, pluck(rng, f0, rng.uniform(0.55, 0.68), 0.32), at + (b + 0.5) * beat + rng.uniform(0, 0.008), 0.14, -0.45)
        for e in range(8):
            if stop and e > 2:
                break
            strong = e % 4 == 2
            round_lay(out, swish(rng, 0.15 if strong else 0.07, 1 if strong else 0.42, 1 if strong else 1.25), at + e * half + late(), 0.27, 0.35)
            if strong:
                round_lay(out, tap(rng), at + e * half, 0.14, 0.4)
    # in eighths; the first notes are the shop's tune gone sour
    strings = (
        (0, 'A4 G#4 A4 D5 r A4 F4 D4 | A4 G#4 A4 F5 r E5 D5 A4 | Bb4 A4 Bb4 G5 r D5 Bb4 G4 | A4 G#4 A4 C#5 E5 r G4 r'),
        (32, 'A4 G#4 A4 D5 r A4 F4 D4 | C5 B4 C5 Eb5 r C5 A4 F#4 | Bb4 D5 G5 Bb5 A5 G5 E5 C#5 | D5 r A4 r D4 r r r'),
        (112, 'A3 A#3 B3 C4 C#4 D4 D#4 E4'),
        (176, 'G#4 B4 D5 F5 r E5 D5 B4 | A4 Bb4 B4 C5 C#5 D5 D#5 E5'),
    )
    for start, text in strings:
        line, _ = tune(text, start)
        for at, long, f0, _ in line:
            loud = 0.88 if at % 4 == 0 else 0.72
            round_lay(out, pluck(rng, f0, loud, 0.5), at * half + late(), 0.33, -0.2)
            round_lay(out, pluck(rng, 2 * f0, 0.55 * loud, 0.3), at * half + late(), 0.12, -0.3)
    low = (
        (64, 'D3 C#3 D3 F3 Bb3 r F3 D3 | G2 A2 Bb2 D3 G3 r D3 Bb2 | E3 D#3 E3 G3 C4 r Bb3 G3 | F3 E3 F3 A3 C4 r A3 F3'),
        (96, 'D3 C#3 D3 F3 Bb3 r A3 F3 | G3 F3 E3 D3 C#3 r r r | A2 Bb2 B2 C3 C#3 D3 D#3 E3 | A3 r A2 r r r r r'),
    )
    for start, text in low:
        line, _ = tune(text)
        played = [(at, long, f0, 0.95 if at % 4 == 0 else 0.8, False) for at, long, f0, _ in line]
        round_lay(out, phrase(rng, played, half, 'bassoon', 0.05, 0.32), start * half, 0.2, 0.12)
    wind = (
        (28, 'r r r A5:0.5 G#5:0.5~', 0.2), (61, 'r D6 r', 0.22),
        (68, 'r F5 r r', 0.2), (76, 'r G5 r r', 0.2), (84, 'r Bb5 r r', 0.2), (92, 'r A5:0.5 G5:0.5~ F5 r', 0.2),
        # it peers round the corner while everybody stands still
        (124, 'E5:0.5 F5:0.5~ E5:1.4~', 0.34),
        (128, 'D5:3 C#5:1~ D5:2~ F5:2~ | Eb5:3 D5:1~ Eb5:2~ G5:2~ | E5:3 D#5:1~ E5:2~ G5:2~ | F5:2 E5:1~ D5:1~ A4:3.4~', 0.31),
        (160, 'Bb4:3 A4:1~ Bb4:2~ D5:2~ | A4:3 G#4:1~ A4:2~ D5:1.4~', 0.31),
        (188, 'r:1 E6:0.5 r:0.5 E6:0.5', 0.16),
    )
    for start, text, gain in wind:
        line, _ = tune(text)
        played = [(at, long, f0, 0.78, tied) for at, long, f0, tied in line]
        round_lay(out, phrase(rng, played, half, tail=0.07, bend=0.3), start * half, gain, -0.05)
    for at, f0 in ((60, 640), (61, 640), (62, 480), (122.5, 700), (125.5, 560), (126.5, 560), (190, 700), (191, 560)):
        round_lay(out, block(rng, f0), at * half, 0.24, 0.6)
    return round_room(out, 0.2, hall(0.7, 3000))


# ---- the list: how many of each, how loud, how many blocks it carries

FAR, NEAR = 48, 16
LOOPS = {'ambience', 'music_shop', 'music_chase'}
# the loudness is that of the loudest 50 ms as an ear weighs it, in dB; a loop's is that of all of it
SOUNDS = (
    (talk, 12, -21, 24),
    (hoot_greet, 2, -17, 32),
    (hoot_think, 2, -21, 24),
    (hoot_laugh, 2, -17, 32),
    (hoot_pleased, 2, -19, 24),
    (hoot_offended, 2, -16, 32),
    (hoot_shock, 2, -14, 32),
    (screech, 2, -10.5, FAR),
    (hoot_sleep, 3, -27, NEAR),
    (beak_clack, 3, -21.5, 24),
    (hoot_sad, 1, -20, 24),
    (talon_step, 5, -23, NEAR),
    (wing_flap, 5, -21, 32),
    (take_off, 2, -17, 32),
    (land, 2, -17, 32),
    (ruffle, 3, -23, NEAR),
    (puff, 2, -17, 24),
    (whoosh_dive, 2, -18, 32),
    (grab, 2, -16, 24),
    (door_chime, 2, -21, 24),
    (counter_bell, 2, -17, 32),
    (goods_take, 4, -23, NEAR),
    (goods_put, 4, -20, NEAR),
    (goods_turn, 3, -27, NEAR),
    (coins, 4, -21, NEAR),
    (coins_big, 1, -17, 24),
    (paper, 3, -24, NEAR),
    (stamp, 1, -20.5, NEAR),
    (sign_flip, 1, -20, 24),
    (candle_out, 1, -25, NEAR),
    (trough_splash, 2, -12.5, FAR),
    (drip, 2, -26, NEAR),
    (heart_beat, 1, -28, NEAR),
    (noticed, 1, -16, 32),
    (safe, 1, -22, NEAR),
    (errand_begin, 1, -17, 24),
    (got_one, 1, -18, 24),
    (errand_won, 1, -14.5, 32),
    (errand_lost, 1, -16, 32),
    (star, 3, -18, 24),
    (ui_hover, 1, -37, NEAR),
    (ui_click, 1, -25, NEAR),
    (ui_offer, 1, -33, NEAR),
    (ambience, 1, -39, NEAR),
    (music_shop, 1, -29, NEAR),
    (music_chase, 1, -23, NEAR),
)


def heard(x):
    """What is left of a sound for an ear, which hardly hears the lows (A-weighting)."""
    n = len(x) + SR // 4
    f2 = np.fft.rfftfreq(n, 1 / SR) ** 2
    weight = 1.259 * 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2))
    return np.fft.irfft(np.fft.rfft(x, n, axis=0) * (weight if x.ndim == 1 else weight[:, None]), n, axis=0)


def loudness(x, loop):
    power = heard(x) ** 2
    power = power if x.ndim == 1 else power.mean(1)
    if not loop:
        window = count(0.05)
        power = np.convolve(np.append(power, np.zeros(window)), np.ones(window) / window)
    return 10 * np.log10((np.mean(power) if loop else np.max(power)) + 1e-12)


def finish(x, wanted, loop):
    """Takes out what can't be heard and would only push the speaker, ends in silence unless it loops, and sets how loud."""
    if loop:
        spectrum = np.fft.rfft(x, axis=0)
        spectrum[np.fft.rfftfreq(len(x), 1 / SR) < 28] = 0
        x = np.fft.irfft(spectrum, len(x), axis=0)
    else:
        # the encoder smears a little of an attack to before it, which needs somewhere to go
        x = np.concatenate([np.zeros(64), highpass(x, 28)])
        n = len(x)
        still = ease((n - 1 - np.arange(n)) / min(0.12 * n, 0.12 * SR))
        x = x * still
        x -= still * np.sum(x) / np.sum(still)
    x = x * 10 ** ((wanted - loudness(x, loop)) / 20)
    return x * min(1, 10 ** (-1.2 / 20) / np.max(np.abs(x)))


def encode(x, path, quality):
    # at least three pages: with a single one a decoder can't tell which end the padding was at
    page = str(int(min(1e6, len(x) / SR / 3 * 1e6)))
    subprocess.run(['ffmpeg', '-y', '-hide_banner', '-loglevel', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', str(x[0].size),
                    '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', quality, '-page_duration', page, path], input=x.astype('<f4').tobytes(), check=True)


def decode(path, channels):
    raw = subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-i', path, '-f', 'f32le', '-ac', str(channels), '-'],
                         capture_output=True, check=True).stdout
    x = np.frombuffer(raw, '<f4').astype(float)
    return x if channels == 1 else x.reshape(-1, channels)


def write(x, path):
    """Vorbis doesn't keep peaks where they were: what comes out too loud is written again, that much quieter."""
    quality = '5' if x.ndim == 1 else '3'
    for _ in range(3):
        encode(x, path, quality)
        out = decode(path, x[0].size)
        over = np.max(np.abs(out)) / 10 ** (-1 / 20)
        if over <= 1:
            break
        x = x / (over * 1.01)
    return out


def told(name, x, length, loop, wanted):
    """The numbers of a file as it is decoded again."""
    db = lambda a: 20 * np.log10(a + 1e-9)
    mono = x if x.ndim == 1 else x.mean(1)
    power = np.abs(np.fft.rfft(mono)) ** 2
    f = np.fft.rfftfreq(len(mono), 1 / SR)
    loud = loudness(x, loop)
    seam = np.max(np.abs(x[0] - x[-1])) / (np.max(np.abs(np.diff(x, axis=0))) + 1e-12)
    return (f'{name:15s} {len(x) / SR:6.3f} s  peak {db(np.max(np.abs(x))):6.1f}  loud {loud:6.1f}  centroid {np.sum(f * power) / np.sum(power):6.0f} Hz'
            f'  dc {np.mean(x):+.5f}  ends {np.max(np.abs(x[0])):.4f} {np.max(np.abs(x[-1])):.4f}' + (f'  seam {seam:.2f}' if loop else '')
            + ('' if abs(loud - wanted) < 0.7 else f'  {loud - wanted:+.1f} dB OFF') + ('' if len(x) == length else f'  LENGTH {len(x)} NOT {length}'))


def files(make, variants):
    return [make.__name__] if variants == 1 else [f'{make.__name__}{k + 1}' for k in range(variants)]


def make_one(event, v, folder):
    make, variants, wanted, _ = next(row for row in SOUNDS if row[0].__name__ == event)
    name = files(make, variants)[v]
    loop = event in LOOPS
    x = finish(make(np.random.default_rng(zlib.crc32(name.encode())), v), wanted, loop)
    return told(name, write(x, os.path.join(folder, name + '.ogg')), len(x), loop, wanted)


def listing():
    out = {}
    for make, variants, _, far in SOUNDS:
        event = make.__name__
        entries = [{'name': f'{SPACE}:{file}', 'attenuation_distance': far} for file in files(make, variants)]
        if event in LOOPS:
            # in stereo, so it has no place in the world: it is to be played without one
            entries = [{'name': f'{SPACE}:{event}', 'stream': True}]
        out[event] = {'subtitle': f'{SPACE}.subtitle.{event}', 'sounds': entries}
        if event == 'star':
            # an event picks among its files at random, but stars are counted
            for k, entry in enumerate(entries):
                out[f'star{k + 1}'] = {'subtitle': f'{SPACE}.subtitle.star', 'sounds': [entry]}
    return out


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    assets, names = sys.argv[1], sys.argv[2:]
    unknown = set(names) - {row[0].__name__ for row in SOUNDS}
    if unknown:
        sys.exit(f'no such sound: {", ".join(sorted(unknown))}')
    folder = os.path.join(assets, 'sounds')
    os.makedirs(folder, exist_ok=True)
    jobs = [(make.__name__, v, folder) for make, variants, _, _ in SOUNDS for v in range(variants) if not names or make.__name__ in names]
    with ProcessPoolExecutor(min(len(jobs), 14, os.cpu_count() or 1)) as pool:
        for line in pool.map(make_one, *zip(*jobs)):
            print(line)
    with open(os.path.join(assets, 'sounds.json'), 'w', encoding='utf-8', newline='\n') as file:
        json.dump(listing(), file, indent=2)
        file.write('\n')


if __name__ == '__main__':
    main()
