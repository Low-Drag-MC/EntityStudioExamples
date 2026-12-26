"""What the sea in the bottle is made of: pieces cut out of recordings, drops and bubbles worked out from their size, moving air, struck wood
and brass, and the bottle around all of it. Everything here is mono and about 1 at its loudest, if nothing else is said.
"""
import functools

import numpy as np
from scipy.signal import istft, stft

import sound as s
from sound import SR, TAU, count, db, ease, eq, fall


def quiet(x, much=1.6, floor=0.08, size=1024, share=12):
    """Takes the steady noise of a recording away: what is there in its softest moments."""
    pad = np.concatenate([np.zeros(size), x, np.zeros(size)])
    _, _, z = stft(pad, SR, nperseg=size, noverlap=size * 3 // 4)
    m = np.abs(z)
    hum = np.percentile(m[:, 4:-4], share, axis=1, keepdims=True)
    gain = np.clip(1 - much * hum / (m + 1e-12), floor, 1)
    gain = (gain + np.roll(gain, 1, 0) + np.roll(gain, -1, 0)) / 3
    _, y = istft(z * gain, SR, nperseg=size, noverlap=size * 3 // 4)
    return y[size:size + len(x)]


@functools.lru_cache(None)
def whole(source, still=False):
    """A recording by its number in FSD50K or by its path."""
    x = s.read(f'fsd/{source}.wav' if isinstance(source, int) else source, 1)
    return quiet(x) if still else x


def cut(source, at, seconds, speed=1.0, *steps, dies=None, tail=0.35, attack=0.0003, still=False, seek=0.03):
    """A piece of a single recording from the blow at `at` (seconds) on, `seconds` long after it was played `speed` times as fast.
    `dies` damps it: the time to -60 dB. `tail` is the share of it that is faded out, `still` takes the room's noise out of it, `seek`
    is how far behind `at` the blow is looked for (0: begins exactly there)."""
    x = whole(source, still)
    x = x[max(0, count(at - 0.004 if seek else at)):]
    if seek:
        x = x[s.onset(x, 0.10, seek):]
    y = s.respeed(x, speed, count(seconds))
    if steps:
        y = eq(y, *steps)
    if dies:
        y = y * fall(np.arange(len(y)) / SR, dies)
    return s.level(s.fade(y, attack, tail * seconds))


def mixed(seconds, *layers):
    """Sounds laid over each other: (sound, begins at, gain in dB)."""
    out = np.zeros(count(seconds))
    for x, at, gain in layers:
        s.lay(out, x, count(at), db(gain))
    return out


def shaped(n, points):
    """A smooth curve through (share, value) points."""
    u = np.linspace(0, 1, n)
    at, value = np.array(points, float).T
    k = np.clip(np.searchsorted(at, u, 'right') - 1, 0, len(at) - 2)
    return value[k] + (value[k + 1] - value[k]) * ease((u - at[k]) / (at[k + 1] - at[k]))


def body(seconds, hz, parts, attack=0.0004, phases=None):
    """A struck body: `parts` are its tones as (times hz, dB, seconds to -60 dB). Those too high to be of use are left out."""
    t = s.clock(seconds)
    out = np.zeros(len(t))
    for k, (ratio, gain, dies) in enumerate(parts):
        if hz * ratio < 15500:
            out += db(gain) * np.sin(TAU * hz * ratio * t + (phases[k] if phases is not None else 0)) * fall(t, dies)
    return out * ease(t / attack)


def air(seconds, points, rng, q=0.9, shape=((0, 0), (0.3, 1), (1, 0))):
    """Moving air or water: noise whose colour goes through (share, Hz) points and whose level through (share, 0 to 1) ones."""
    n = count(seconds)
    u = np.linspace(0, 1, n)
    at, hz = np.array(points, float).T
    x = s.sweep(rng.normal(size=n), np.exp(np.interp(u, at, np.log(hz))), q)
    return s.level(x * shaped(n, shape))


# ---- water

def drop(seconds, hz, dies=0.06, rises=0.10, attack=0.0008):
    """The note of a drop: a bubble that rings as it closes. Its pitch rises by the share `rises` for every 10 ms it is old."""
    t = s.clock(seconds)
    f = hz * (1 + rises * t / 0.010)
    return np.sin(TAU * np.cumsum(np.minimum(f, 9000)) / SR) * fall(t, dies) * ease(t / attack)


def bubbles(seconds, rng, many, low=250, high=1400, shape=((0, 1), (1, 0.2)), first=0.0):
    """Many bubbles, small ones high and short, big ones low and long. `shape` says when more of them come."""
    out = np.zeros(count(seconds))
    at = np.linspace(first, seconds, 400)
    dense = np.cumsum(shaped(400, shape))
    for u in np.sort(rng.uniform(0, 1, many)):
        t = np.interp(u * dense[-1], dense, at)
        hz = low * (high / low) ** (rng.uniform(0, 1) ** 1.3)
        dies = 0.030 + 14 / hz
        s.lay(out, drop(min(0.3, 2.0 * dies), hz, dies, rng.uniform(0.0, 0.14)), count(t), (low / hz) ** 0.45 * rng.uniform(0.3, 1.0))
    return s.level(s.fade(out, 0, min(0.05, 0.2 * seconds)))


def drowned(x, hz=700, q=0.6, second=True):
    """Heard from under water."""
    steps = [('low', hz, q)] + ([('low', hz * 1.6, 0.6)] if second else [])
    return eq(x, *steps)


# ---- the bottle

@functools.lru_cache(None)
def _bottle(side):
    """The answer of a bottle as big as a hall: walls of glass near by, a few dozen weak tones of the glass, the low note of its neck, and a
    short tail."""
    rng = np.random.default_rng(990)
    n = count(0.95)
    t = np.arange(n) / SR
    glass = np.zeros(n)
    for hz in np.exp(rng.uniform(np.log(480), np.log(5600), 46)):
        dies = 0.16 + 0.30 * (700 / hz) ** 0.5 * rng.uniform(0.7, 1.3)
        turn = rng.uniform(0, TAU, 2)[side]
        glass += (700 / hz) ** 0.35 * rng.uniform(0.4, 1.0) * np.sin(TAU * hz * t + turn) * fall(t, dies)
    glass *= ease(t / 0.004)
    glass /= np.sqrt(np.sum(glass ** 2))
    # the air in the neck: D, two octaves and more below the tune
    neck = np.sin(TAU * 73.42 * t) * fall(t, 0.7) * ease(t / 0.02)
    neck /= np.sqrt(np.sum(neck ** 2))
    hall = s.room(991, 0.85, 1.4, 5200, 0.8, 0.009)[:n, side]
    hall = np.pad(hall, (0, n - len(hall)))
    hall /= np.sqrt(np.sum(hall ** 2))
    h = 0.62 * glass + 0.30 * neck + 0.72 * hall
    return s.fade(h, 0, 0.15) / np.sqrt(np.sum(h ** 2))


def bottle(x, much=-14.0):
    """What happens in the bottle, with the bottle around it; `much` is how loud the bottle is against the sound, in dB. The sound has to have
    room for it: what rings on past its end is cut. One recipe for everything that isn't in one's hands."""
    if x.ndim == 1:
        return x + db(much) * s.convolve(x, _bottle(0))
    return x + db(much) * np.stack([s.convolve(x[:, k], _bottle(k)) for k in range(2)], 1)


def ring_bottle(x, much=-14.0):
    """The same for a loop."""
    if x.ndim == 1:
        return x + db(much) * s.ring_convolve(x, _bottle(0))
    return x + db(much) * np.stack([s.ring_convolve(x[:, k], _bottle(k)) for k in range(2)], 1)


def spaced(x, seconds):
    """With silence behind it, for what rings on."""
    n = count(seconds)
    return x[:n] if len(x) >= n else np.concatenate([x, np.zeros((n - len(x), *x.shape[1:]))])


# ---- small hard things

def knock(seconds, hz, rng, dies=0.09, wood=True):
    """A piece of wood struck: a few tones that aren't in tune with each other and are gone at once, with a little noise at the beginning."""
    parts = ((1, 0, dies), (1.58, -5, dies * 0.7), (2.41, -8, dies * 0.55), (3.36, -12, dies * 0.4), (4.9, -16, dies * 0.3)) if wood else \
        ((1, 0, dies), (2.09, -3, dies * 0.9), (3.27, -6, dies * 0.8), (4.51, -8, dies * 0.6), (6.1, -12, dies * 0.5))
    parts = [(r * rng.uniform(0.97, 1.03), g + rng.uniform(-2, 2), d) for r, g, d in parts]
    x = body(seconds, hz, parts, 0.0003, rng.uniform(0, 1.5, len(parts)))
    grain = eq(rng.normal(size=len(x)), ('band', min(9000, hz * 4), 0.6)) * fall(np.arange(len(x)) / SR, 0.012)
    return s.level(s.fade(x + 0.3 * s.level(grain), 0.0003))


def grain(seconds, hz, rng, q=1.5):
    """A tick: a grain of noise of one colour."""
    n = count(seconds)
    x = s.sweep(rng.normal(size=n), hz, q) * fall(np.arange(n) / SR, seconds)
    return s.level(s.fade(x, 0.0003, 0.4 * seconds))


def bell(seconds, midi, dies=1.0, bright=0.0, attack=0.0006):
    """A little brass bell: a hum an octave down, its note, and the partials of brass above it."""
    hz = float(s.midi_hz(midi))
    return s.level(body(seconds, hz, ((0.5, -20, dies), (1, 0, dies), (1.004, -8, dies * 0.9), (2.0, -9 + bright, dies * 0.55), (3.01, -13 + bright, dies * 0.38), (4.17, -17 + bright, dies * 0.26),
                                      (5.43, -22 + bright, dies * 0.18)), attack))


def pearls(seconds, rng, many, times, hz=3600, ring=0.05, spread=0.35):
    """Pearls that hit something hard: `times(u)` says when, for u from 0 to 1. Each is a tick of its own pitch."""
    out = np.zeros(count(seconds))
    for k in range(many):
        t = times((k + rng.uniform(0.1, 0.9)) / many)
        f = hz * np.exp(rng.normal(0, spread))
        x = body(ring * 1.6, f, ((1, 0, ring), (1.71, -5, ring * 0.7), (2.63, -9, ring * 0.5)), 0.0002, rng.uniform(0, 3, 3))
        s.lay(out, x, count(t), rng.uniform(0.25, 1.0) ** 1.5)
    return s.level(out)
