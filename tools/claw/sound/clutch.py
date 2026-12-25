"""The voice of Clutch, one for all it ever says.

It has no words. It is worked out like a voice, not cut from one: a throat that gives a tone with all its overtones, a mouth whose
resonances move from vowel to vowel, breath, and round it the little loudspeaker of a machine with its flutter. What makes it Clutch is
the same in every call and stands here at the top: the size of its head (MOUTHS), how soft its throat is (TILT), the flutter of its motor
(FLUTTER) and its loudspeaker (`coat`). A call only chooses a melody, vowels, how loud and how breathy.
"""
import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq

# the resonances of a very small head, in Hz; m is a closed mouth, which hums through the nose
MOUTHS = {'a': (980, 1580, 3250, 4600), 'uh': (790, 1420, 3150, 4500), 'o': (610, 1020, 3000, 4300), 'u': (440, 930, 2850, 4200),
          'e': (640, 2250, 3400, 4600), 'i': (400, 2750, 3600, 4700), 'm': (330, 1150, 2650, 3900)}
WIDE = (190, 190, 260, 340)
# how much the throat's overtones fall, in dB an octave: soft, for it is shy
TILT = -3.8
# its motor makes the voice tremble so many times a second, by so much
FLUTTER = 31.0, 0.13
STEP = 64


def _path(points, n):
    """(share of the length, value) points as a smooth curve of n values."""
    at, value = np.array(points, float).T
    u = np.linspace(0, 1, n)
    # half a cosine from point to point, so that nothing has corners
    k = np.clip(np.searchsorted(at, u, 'right') - 1, 0, max(0, len(at) - 2))
    if len(at) == 1:
        return np.full(n, value[0])
    x = ease((u - at[k]) / np.maximum(at[k + 1] - at[k], 1e-6))
    return value[k] * (1 - x) + value[k + 1] * x


def _mouth(vowels, frames):
    """The resonances over time, and how closed the mouth is, from (share, vowel) points."""
    tones = np.stack([_path([(u, np.log(MOUTHS[v][k])) for u, v in vowels], frames) for k in range(4)], 1)
    return np.exp(tones), _path([(u, 1.0 if v == 'm' else 0.0) for u, v in vowels], frames)


def _answer(f, tones, shut):
    """What the mouth makes of frequencies f, (frames, ...) complex."""
    out = np.ones(np.broadcast_shapes(f.shape, (len(tones), 1)), complex)
    for k in range(4):
        top = tones[:, k:k + 1]
        wide = WIDE[k] * (1 + 1.2 * shut[:, None])
        out = out * top ** 2 / (top ** 2 - f ** 2 + 1j * f * wide)
    # a closed mouth lets little out above its hum
    return out / (1 + shut[:, None] * (f / 900) ** 2)


def speak(seconds, melody, vowels, loud=((0, 1), (1, 1)), breath=0.05, rng=None, vibrato=0.0, rate=6.2, rough=0.0, attack=0.012, tail=0.05,
          scoop=0.0):
    """One call. `melody` has (share, midi) points, `vowels` (share, vowel), `loud` (share, 0 to 1), `breath` a number or points.
    `vibrato` is in semitones and comes late, `rough` lets every other wave be smaller, as a grumble has it; it slides into its first note
    from `scoop` semitones below."""
    rng = rng or np.random.default_rng(1)
    n = count(seconds)
    t = np.arange(n) / SR
    frames = n // STEP + 2
    note = _path(melody, n) - scoop * np.exp(-t / 0.018)
    # never quite steady
    drift = np.interp(np.arange(n), np.linspace(0, n, max(4, int(seconds * 22))), rng.normal(size=max(4, int(seconds * 22))) * 0.10)
    note = note + drift + vibrato * ease(t / seconds / 0.45) * np.sin(TAU * rate * t)
    hz = s.midi_hz(note)
    turn = np.cumsum(hz) / SR
    tones, shut = _mouth(vowels, frames)
    at = np.minimum(np.arange(frames) * STEP, n - 1)
    grid = np.arange(n) / STEP
    low = grid.astype(int)
    part = grid - low
    out = np.zeros(n)
    top = int(7200 / hz.min())
    for k in range(1, top + 1):
        f = k * hz[at][:, None]
        a = _answer(f, tones, shut)[:, 0] * k ** (TILT / 6.02) * np.clip((7600 - f[:, 0]) / 900, 0, 1)
        a = a[low] * (1 - part) + a[np.minimum(low + 1, frames - 1)] * part
        out += (a * np.exp(1j * TAU * k * turn)).real
    if rough:
        # every other wave is smaller, and the waves come a little uneven
        out = out * (1 - rough * (0.5 + 0.5 * np.cos(TAU * turn / 2 + 0.8 * np.interp(t, np.linspace(0, seconds, 12), rng.normal(size=12)))))
    level = np.sqrt(np.mean(out ** 2)) + 1e-9
    out /= level
    # breath, heard through the same mouth and let go with every wave
    air = rng.normal(size=n)
    whole = np.interp(np.arange(n), at, tones[:, 0]), np.interp(np.arange(n), at, tones[:, 1]), np.interp(np.arange(n), at, tones[:, 2])
    air = s.sweep(air, whole[0], 2.5) + 0.9 * s.sweep(air, whole[1], 3.0) + 0.7 * s.sweep(air, whole[2], 3.5)
    air = air / np.sqrt(np.mean(air ** 2)) * (0.65 + 0.35 * np.cos(TAU * turn))
    much = _path(breath, n) if np.ndim(breath) else np.full(n, float(breath))
    # a pure tone in its middle, as of a small whistle: that it is a machine
    pure = np.cos(TAU * turn) + 0.35 * np.cos(TAU * 2 * turn)
    out = (0.92 * out + 0.20 * pure) * (1 - 0.6 * much) + 1.1 * much * air
    out *= 1 - FLUTTER[1] * (0.5 - 0.5 * np.cos(TAU * FLUTTER[0] * t + 1.0))
    return out * _path(loud, n) * ease(t / attack) * ease((seconds - t) / tail)


def puff(seconds, vowel='uh', rng=None, attack=0.004, dies=0.05):
    """An h, or the air that goes with a p."""
    rng = rng or np.random.default_rng(2)
    n = count(seconds)
    t = np.arange(n) / SR
    x = rng.normal(size=n)
    tones = MOUTHS[vowel]
    x = sum(g * s.sweep(x, tones[k] * 1.05, q) for k, (g, q) in enumerate(((0.8, 1.6), (1.0, 2.0), (0.6, 2.5))))
    return x / np.sqrt(np.mean(x ** 2)) * ease(t / attack) * s.fall(t, dies) * ease((seconds - t) / (0.3 * seconds))


def coat(x):
    """The loudspeaker in its round head: no lows, few highs, two tones of tin, and the walls of the head close by."""
    y = np.concatenate([x, np.zeros(count(0.02))])
    for late, gain in ((0.0017, 0.26), (0.0029, -0.17), (0.0047, 0.11)):
        k = count(late)
        y[k:] += gain * np.concatenate([x, np.zeros(count(0.02))])[:-k]
    y = eq(y, ('high', 260), ('high', 180), ('peak', 1500, 0.8, 4.0), ('peak', 2700, 1.1, 7.0), ('low', 5600, 0.7))
    y = y / (np.abs(y).max() + 1e-9)
    y = eq(s.bend(1.1 * y, 0.9, 0.06), ('high', 170))
    return y / np.abs(y).max()


def said(seconds, *parts):
    """Calls laid one after another, (begins at, dB, sound), and all through its loudspeaker."""
    out = np.zeros(count(seconds))
    for at, gain, x in parts:
        s.lay(out, x, count(at), db(gain))
    return s.fade(coat(out)[:count(seconds)], 0.0003, 0.012)


def _rng(name, k):
    return np.random.default_rng([ord(c) for c in name] + [k])


# ---- what it says. 63 is E flat over middle C: the music is in E flat

def hup(k):
    """Brave: up it goes, and its lips shut."""
    rng = _rng('hup', k)
    a, b = ((62, 70), (60, 67))[k]
    n = 0.155 + 0.02 * k
    return said(0.26, (0, -13, puff(0.05, 'uh', rng)), (0.022, 0, speak(n, ((0, a), (0.45, b - 1), (1, b)), ((0, 'uh'), (0.6, 'uh'), (1, 'u')), ((0, 0.55), (0.4, 1), (1, 0.9)), 0.08, rng,
                                                                          attack=0.010, tail=0.014)),
                (0.022 + n + 0.006, -16, puff(0.022, 'u', rng, 0.001, 0.012)))


def chirp(k):
    """It has something: two notes up, the second one held a moment and glad."""
    rng = _rng('chirp', k)
    a, b, vowels = ((70, 75, ('u', 'a')), (67, 74, ('o', 'e')), (72, 77, ('u', 'e')))[k]
    first, gap, last = ((0.105, 0.028, 0.235), (0.095, 0.032, 0.245), (0.115, 0.022, 0.225))[k]
    return said(0.40, (0, 2.5, speak(first, ((0, a - 0.5), (0.4, a), (1, a + 0.3)), ((0, vowels[0]), (1, vowels[0])), ((0, 0.8), (0.4, 1), (1, 0.8)), 0.04, rng, scoop=2.0, attack=0.007, tail=0.022)),
                (first + gap, 0, speak(last, ((0, b - 0.3), (0.35, b + 0.35), (1, b - 0.4)), ((0, vowels[0]), (0.25, vowels[1]), (1, vowels[1])), ((0, 0.85), (0.3, 1), (1, 0.45)), 0.05, rng, vibrato=0.35,
                                       rate=7.5, scoop=2.5, attack=0.007, tail=0.09)))


def oh(k):
    """It has lost it: a small oh, that sinks."""
    rng = _rng('oh', k)
    a, b = ((71, 62), (69, 61), (72, 64))[k]
    n = (0.27, 0.29, 0.25)[k]
    return said(n + 0.03, (0, 0, speak(n, ((0, a - 1.5), (0.18, a), (1, b)), ((0, 'uh'), (0.25, 'o'), (1, 'u')), ((0, 0.7), (0.2, 1), (1, 0.3)), ((0, 0.05), (1, 0.22)), rng, attack=0.014, tail=0.08)))


def sigh(k):
    """Nothing: it breathes out, and its voice goes down with its shoulders."""
    rng = _rng('sigh', k)
    a, b, c = ((69, 65, 56), (67, 64, 55), (70, 63, 57))[k]
    n = (0.62, 0.66, 0.60)[k]
    return said(0.70, (0, -15, puff(0.09, 'a', rng, 0.02, 0.10)),
                (0.03, 0, speak(n, ((0, a - 2), (0.12, a), (0.45, b), (1, c)), ((0, 'uh'), (0.2, 'a' if k != 1 else 'uh'), (0.6, 'o'), (1, 'u')), ((0, 0.5), (0.15, 1), (0.6, 0.62), (1, 0.12)),
                                ((0, 0.12), (0.5, 0.25), (1, 0.75)), rng, vibrato=0.30, rate=5.2, attack=0.03, tail=0.16)))


def mm(k):
    """A question with its mouth shut."""
    rng = _rng('mm', k)
    a, b, n = ((62, 69, 0.19), (64, 70, 0.17), (60, 68, 0.20), (65, 64, 0.18))[k]
    way = ((0, a), (0.35, a - 0.7), (1, b)) if k < 3 else ((0, a), (0.3, a + 4), (0.6, a - 1), (1, a + 5))
    return said(n + 0.02, (0, 0, speak(n, way, ((0, 'm'), (0.7, 'm'), (1, 'u')), ((0, 0.6), (0.5, 0.9), (0.85, 1), (1, 0.6)), 0.05, rng, attack=0.018, tail=0.045)))


def trill(k):
    """Praised: a little run, a purr of two notes, and up."""
    rng = _rng('trill', k)
    low, high, end = ((70, 74, 79), (67, 72, 75))[k]
    n = (0.33, 0.36)[k]
    t = np.arange(count(n)) / SR
    beats = 7 if k == 0 else 6
    roll = [(j / (2 * beats), (low if j % 2 == 0 else high) + 1.6 * j / (2 * beats)) for j in range(2 * beats + 1)]
    dips = [(j / (2 * beats), 0.55 + 0.45 * (j % 2) if j else 0.4) for j in range(2 * beats + 1)]
    x = speak(n, roll, ((0, 'u'), (0.5, 'o'), (1, 'a')), dips, 0.05, rng, attack=0.012, tail=0.03)
    x *= 0.65 + 0.35 * t / n
    return said(0.60, (0, 0, x), (n + 0.012, 0, speak(0.225, ((0, end - 2), (0.3, end), (0.6, end + 0.4), (1, end - 1)), ((0, 'a'), (0.5, 'e'), (1, 'e')), ((0, 0.9), (0.3, 1), (1, 0.35)), 0.05, rng,
                                                       vibrato=0.4, rate=8, attack=0.010, tail=0.10)))


def grumble(k):
    """It sulks: grumbles through its shut mouth, three or four times, and huffs."""
    rng = _rng('grumble', k)
    rows = (((0.0, 0.15, 55, 57), (0.185, 0.12, 54, 53), (0.335, 0.20, 56, 50)), ((0.0, 0.11, 53, 55), (0.14, 0.11, 55, 54), (0.28, 0.10, 53, 52), (0.405, 0.17, 54, 49)))[k]
    parts = [(at, -1.5 * j, speak(n, ((0, a), (0.3, a + 1), (1, b)), ((0, 'm'), (0.45, 'uh' if j % 2 == 0 else 'o'), (1, 'm')), ((0, 0.6), (0.4, 1), (1, 0.4)), 0.10, rng, rough=0.55, attack=0.016,
                                  tail=0.04)) for j, (at, n, a, b) in enumerate(rows)]
    return said(0.80, *parts, (0.60, -8, puff(0.17, 'uh', rng, 0.012, 0.15)))


def eh(k):
    """Offended: eh, and eh-eh, from high to low."""
    rng = _rng('eh', k)
    out = []
    for at, n, a, b, gain in ((0.0, 0.13, 72, 74, 0), (0.20, 0.10, 71, 69, -2), (0.33, 0.24, 72, 60, -1)):
        out.append((at, gain, speak(n, ((0, a - 1), (0.3, a + 0.5), (1, b)), ((0, 'e'), (0.6, 'e'), (1, 'uh')), ((0, 0.8), (0.3, 1), (1, 0.4)), 0.06, rng, rough=0.28, attack=0.007, tail=0.04)))
    return said(0.60, *out)
