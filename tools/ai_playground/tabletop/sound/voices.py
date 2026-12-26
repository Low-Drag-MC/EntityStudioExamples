"""The voices of the mice and of the tin robot.

A mouse speaks with recordings of squeaks: their melody is measured, and they are played at just the speed that makes it the melody
wanted, so that the grain of a living voice is kept. Two resonances that move give it something like vowels.
"""
import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq

# where a voice is held long enough: number, from, to (seconds), lowest and highest Hz to look for
SOURCES = {
    'throat': (23499, 2.785, 3.340, 500, 1800),      # somebody squeaking with his throat: pure, a little unsteady
    'throat2': (23499, 0.583, 0.873, 500, 1800),
    'throat3': (23499, 4.125, 4.385, 500, 1800),
    'sigh': (23499, 1.735, 2.030, 400, 1500),
    'kit1': (262312, 0.165, 0.485, 400, 1100),       # a cat's greeting: fuller
    'kit2': (262313, 0.045, 0.415, 400, 1100),
    'kit3': (262314, 0.145, 0.775, 400, 1100),
    'rat': (143125, 8.555, 8.623, 1400, 3200),       # a rat's own squeaks
    'rat2': (143125, 9.450, 9.520, 1400, 3200),
}
_kept = {}


def source(name):
    """A voice laid flat: the sound at an even loudness, its pitch in Hz at each sample, and the same without its small unsteadiness. It
    is made longer by going back from its end to the place near its beginning where the waves fit best, and is faded over there."""
    if name not in _kept:
        number, begin, end, low, high = SOURCES[name]
        whole = eq(s.read(f'fsd/{number}.wav', 1), ('high', 0.55 * low))
        a, b = count(begin), min(count(end), len(whole))
        t, midi, unsure = s.pitch(np.pad(whole[max(0, a - 1024):b + 1024], (0, 2048)), low, high, 0.0025, max(300, int(3 * SR / low)))
        at = t * SR - min(a, 1024)
        x = whole[a:b]
        sure = (unsure < 0.25) & (at >= 0) & (at < len(x))
        note = np.interp(np.arange(len(x)), at[sure], midi[sure])
        # a jump of an octave is a mistake of the measurement
        note = np.where(np.abs(note - np.median(note)) > 7, np.median(note), note)
        # measured from before it begins, or the first moments would be blown up
        loud = even(s.follow(whole, 0.002, 0.03), 0.010)[a:b]
        x = x / (loud + 0.05 * loud.max())
        over = min(count(0.012), len(x) // 5)
        end = x[-over:]
        fits = [np.dot(end, x[j:j + over]) / (np.linalg.norm(x[j:j + over]) + 1e-9) for j in range(len(x) // 3)]
        back = int(np.argmax(fits))
        u = np.linspace(0, 1, over)
        note = even(note, 0.007)
        slow = even(note, 0.08)
        join = lambda y: np.concatenate([y[:-over], *[y[back:back + over] * u + y[-over:] * (1 - u), y[back + over:-over]] * int(np.ceil(1.5 * SR / (len(y) - back)))])
        _kept[name] = join(x), s.midi_hz(join(note)), s.midi_hz(join(slow))
    return _kept[name]


def even(x, seconds):
    """A curve smoothed over some seconds."""
    m = 2 * (min(count(seconds), len(x) - 2) // 2) + 1
    return np.convolve(np.pad(x, m // 2, 'edge'), np.ones(m) / m, 'valid')


def syllable(name, seconds, melody, vowel=((0, 2600), (1, 3400)), at=0.0, attack=0.007, fall_=0.30, grain=0.0, rng=None, colour=10.0, wobble=0.0, rate=26,
             scoop=2.5, drop=0.0, own=0.6):
    """One squeak of `seconds`. `melody` and `vowel` are (share of the length, Hz) points; `at` is where in the source it begins, from 0
    to 1. It slides into its first note from `scoop` semitones below and leaves its last one `drop` semitones downward. Of the source's
    own small unsteadiness of pitch a share of `own` is kept. `grain` roughens it, `wobble` (semitones) makes it bleat `rate` times a
    second."""
    x, hz, plain = source(name)
    n = count(seconds)
    t = np.arange(n) / SR
    want = s.line(n, *((u * seconds, f) for u, f in melody), bent=True)
    bend = -scoop * np.exp(-t / 0.011) - drop * ease((t - 0.80 * seconds) / (0.20 * seconds))
    if wobble:
        bend = bend + wobble * np.sin(TAU * rate * t)
    want = want * 2 ** (bend / 12)
    # goes through the source at the speed that gives the pitch wanted
    where = np.empty(n)
    p = at * (len(x) // 3)
    for i in range(n):
        where[i] = p
        k = min(int(p), len(x) - 1)
        p += want[i] / (hz[k] ** (1 - own) * plain[k] ** own)
    fast = float(np.max(np.diff(where)))
    if fast > 1.05:
        x = eq(x, ('low', 19000 / fast, 0.54), ('low', 19000 / fast, 1.31))
    y = s.warp(x, where)
    if grain:
        y = s.bend(y / (np.abs(y).max() + 1e-9), 1 + 3 * grain, 0.25 * grain)
    mouth = s.line(n, *((u * seconds, f) for u, f in vowel), bent=True)
    y = y + (db(colour) - 1) * 0.5 * s.sweep(y, mouth, 3.0) + (db(colour) - 1) * 0.22 * s.sweep(y, mouth * 1.9, 4.0)
    if rng is not None:
        # a little breath
        y = s.level(y) + 0.04 * s.level(s.sweep(rng.normal(size=n), mouth, 1.2)) * ease(1 - t / (0.6 * seconds))
    shape = ease(t / attack) * (1 - 0.45 * ease((t / seconds - 0.25) / 0.75)) * ease((seconds - t) / (fall_ * seconds))
    return s.level(eq(y, ('high', 0.6 * float(want.min())), ('low', 6500, 0.6)) * shape)


def lip(hz, rng, seconds=0.018):
    """The little pop with which lips or a tongue let a sound go."""
    n = count(seconds)
    t = np.arange(n) / SR
    return s.level(eq(rng.normal(size=n), ('band', hz, 1.5)) * ease(t / 0.001) * s.fall(t, 0.6 * seconds))


def say(length, *parts):
    """Lays syllables one after another: (begins at, dB, sound)."""
    out = np.zeros(count(length))
    for at, gain, x in parts:
        s.lay(out, x, count(at), db(gain))
    return s.level(out)


# ---- the robot

def beep(seconds, hz, to=None, vowel=(900, 1500), width=0.30, attack=0.004, tail=0.02, buzz=0.35):
    """A word of a tin robot: a hummed pulse behind a grille of tin. Its pitch stands still, as a machine's does, or goes `to` another."""
    n = count(seconds)
    t = np.arange(n) / SR
    f = np.full(n, float(hz)) if to is None else s.line(n, (0, hz), (seconds * 0.8, to), (seconds, to), bent=True)
    turn = np.cumsum(f) / SR
    out = np.zeros(n)
    top = f.max()
    for k in range(1, int(5200 / top) + 1):
        out += np.sin(np.pi * k * width) / k * np.cos(TAU * k * turn)
    # it shudders with its clockwork
    out = out * (1 - buzz * (0.5 - 0.5 * np.cos(TAU * 46 * t)))
    mouth = s.line(n, (0, vowel[0]), (seconds, vowel[1]), bent=True)
    out = 0.5 * out + 1.6 * s.sweep(out, mouth, 3.5) + 0.8 * s.sweep(out, 2350 + 0 * t, 6) + 0.35 * s.sweep(out, 1290 + 0 * t, 12)
    out = eq(out, ('high', 330), ('low', 3600, 0.7))
    return s.level(out * ease(t / attack) * ease((seconds - t) / tail))
