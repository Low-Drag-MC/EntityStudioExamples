"""China: how it rings, how it breaks and how its pieces fall about.

Two sources are laid together. One is real: cups, saucers, teapot lids and vases that people have knocked together or thrown on
the ground, cut into single knocks. The other is computed: the resonances of cups, plates, jars and shards, struck by something
hard. The recordings give the grain, the computed ones the size and the note, so that a vase, a teapot and an urn are kin.
"""
import numpy as np
from numba import njit
from scipy.signal import istft, stft

import sound as s
from sound import SR, TAU, count, eq, lay

# recordings of single knocks, and from which Hz up they are worth keeping
CLINKS = {
    'saucer': (391496, 350), 'lid': (390340, 250), 'small_lid': (390342, 250), 'teacup': (206171, 300), 'plates': (377044, 250),
    'mugs': (35835, 400), 'stack': (322405, 300), 'cup_a': (325252, 300), 'cup_b': (325253, 300), 'cup_c': (325254, 300),
    'cup_d': (325255, 300), 'clank': (214186, 300), 'tick': (60467, 300), 'tick_b': (60473, 300), 'shard': (203379, 500),
    'shard_b': (203380, 500), 'wineglass': (204185, 900), 'rubble': (172000, 500),
}


def clip(number):
    return s.read(f'fsd/{number}.wav', 1)


def quiet(x, much=1.6, floor=0.08, size=1024):
    """Takes the steady noise of a recording away: what is there in its softest moments."""
    pad = np.concatenate([np.zeros(size), x, np.zeros(size)])
    _, _, z = stft(pad, SR, nperseg=size, noverlap=size * 3 // 4)
    m = np.abs(z)
    hum = np.percentile(m[:, 4:-4], 12, axis=1, keepdims=True)
    gain = np.clip(1 - much * hum / (m + 1e-12), floor, 1)
    gain = (gain + np.roll(gain, 1, 0) + np.roll(gain, -1, 0)) / 3
    _, y = istft(z * gain, SR, nperseg=size, noverlap=size * 3 // 4)
    return y[size:size + len(x)]


def knocks(x, least=0.025, most=0.45, share=0.03, apart=0.02):
    """Cuts a recording into its single knocks, each from its first moment until it is gone or the next one comes."""
    fast = s.follow(eq(x, ('high', 900)), 0.0004, 0.004)
    slow = s.follow(eq(x, ('high', 900)), 0.012, 0.03)
    jump = fast / (slow + 1e-3 * fast.max())
    top = fast.max()
    starts, k = [], 0
    hot = np.nonzero((jump > 1.9) & (fast > share * top))[0]
    while k < len(hot):
        starts.append(hot[k])
        k = np.searchsorted(hot, hot[k] + count(apart))
    out = []
    for a, b in zip(starts, [*starts[1:], len(x)]):
        first = max(0, a - count(0.0012))
        y = x[first:min(b - count(0.0015), a + count(most))]
        if len(y) < count(least):
            continue
        e = s.follow(y, 0.001, 0.02)
        gone = np.nonzero(e > 0.004 * e.max())[0][-1]
        y = s.fade(y[:max(count(least), gone)], 0.0004, min(0.02, 0.25 * len(y) / SR))
        out.append(y / (np.abs(y).max() + 1e-9))
    return out


_KEPT = {}


def bank(*names):
    """The single knocks of some of the recordings, all equally high."""
    out = []
    for name in names or CLINKS:
        if name not in _KEPT:
            number, low = CLINKS[name]
            _KEPT[name] = knocks(eq(quiet(clip(number)), ('high', low), ('high', low)))
        out += _KEPT[name]
    return out


# ---- computed china

@njit(cache=True, fastmath=True)
def _ring(hit, hz, gain, t60):
    """Many resonances struck by one signal."""
    out = np.zeros(len(hit))
    for k in range(len(hz)):
        r = np.exp(-6.908 / (t60[k] * 44100))
        w = 2 * np.pi * hz[k] / 44100
        a, b = 2 * r * np.cos(w), -r * r
        g = gain[k] * np.sin(w)
        p = q = 0.0
        for i in range(len(hit)):
            y = g * hit[i] + a * p + b * q
            q = p
            p = y
            out[i] += y
    return out


def ring(hit, hz, gain, t60):
    hz, gain, t60 = (np.ascontiguousarray(np.broadcast_to(v, np.shape(hz)), float) for v in (hz, gain, t60))
    good = (hz > 20) & (hz < 19000)
    return _ring(np.ascontiguousarray(hit, float), hz[good], gain[good], t60[good])


def body(kind, hz, rng, modes=26):
    """The resonances (Hz, level, seconds until gone) of a thing whose lowest one is `hz`.

    cup and jar: a wall that bends in 2, 3, 4... waves around, each pair split by the handle, the painter and the kiln;
    plate: a free disc; shard: a piece of no shape, its resonances evenly strewn as in any plate."""
    if kind in ('cup', 'jar'):
        n = np.arange(2, 9)
        around = n * (n ** 2 - 1) / np.sqrt(n ** 2 + 1) / 2.6833
        high = np.array([1, 2.35, 4.1]) if kind == 'jar' else np.array([1, 2.9])
        f = np.concatenate([around * np.sqrt(1 + (h - 1) ** 2 / around) for h in high])
        g = np.concatenate([0.75 ** np.arange(len(n)) * 0.55 ** k for k in range(len(high))])
        split = 1 + rng.uniform(0.004, 0.022, len(f))
        f, g = np.concatenate([f, f * split]), np.concatenate([g, g * rng.uniform(0.3, 0.9, len(f))])
    elif kind == 'plate':
        f = np.array([1, 1.73, 2.33, 3.91, 4.11, 6.30, 6.71, 7.34, 8.89, 10.35, 11.0, 12.7, 14.2, 15.9])
        g = 0.86 ** np.arange(len(f))
        f, g = np.concatenate([f, f * (1 + rng.uniform(0.003, 0.015, len(f)))]), np.concatenate([g, 0.6 * g])
    else:
        f = 1 + np.cumsum(rng.exponential(0.62, modes))
        f[0] = 1
        g = rng.uniform(0.3, 1, len(f)) * 0.93 ** np.arange(len(f))
    f = f * hz * (1 + rng.normal(0, 0.012, len(f)))
    g = g * rng.uniform(0.45, 1, len(g))
    keep = f < 17500
    f, g = f[keep], g[keep]
    # glazed china loses about the same share with every swing, and a little more the higher it is
    swings = {'cup': 420, 'jar': 170, 'plate': 300, 'shard': 150}[kind]
    t60 = np.minimum(2.2 * swings / f / (1 + (f / 9000) ** 2), 1.6)
    return f, g, t60


def tap(n, hard, rng, rough=0.4):
    """What a knock puts in: a touch that lasts from 0.6 ms (soft) to 0.04 ms (hard), and a little grit."""
    long = max(2.0, SR * 0.0006 * (0.07 ** hard))
    t = np.arange(n)
    push = np.where(t < long, np.abs(np.sin(np.pi * np.minimum(t, long) / long)) ** 1.5, 0) / long ** 0.5
    grit = rng.normal(size=n) * np.exp(-t / (long * 1.5 + 12)) * rough / (long + 8) ** 0.5
    return push + grit


def struck(kind, hz, seconds, hard, rng, damp=1.0, rough=0.4):
    """One computed knock on a thing, its peak at 1. `damp` below 1 is a thing that is held or lies on something."""
    f, g, t60 = body(kind, hz, rng)
    x = ring(tap(count(seconds), hard, rng, rough), f, g, np.maximum(t60 * damp, 0.004))
    return s.fade(s.level(x), 0, min(0.03, seconds / 4))


# ---- pieces that fall about

def piece(size, rng, real, share=0.6):
    """The sound of one piece on tiles, for all its knocks: `size` 1 is as large as a palm, 0.2 a crumb."""
    if rng.uniform() < share:
        x = real[rng.integers(len(real))]
        ratio = np.clip(size ** -0.42 * rng.uniform(0.85, 1.2), 0.45, 2.4)
        x = s.respeed(x, ratio, int(len(x) / ratio))
    else:
        x = struck('shard', 1500 * size ** -0.75 * rng.uniform(0.8, 1.3), 0.03 + 0.12 * size ** 0.5, rng.uniform(0.55, 1), rng,
                   rng.uniform(0.4, 1.1))
    return s.level(x)


def tumbling(size, first, height, rng, keeps=0.42, most=7):
    """When a piece that falls from `height` blocks touches the tiles, and how hard: rows of (seconds, force)."""
    speed = np.sqrt(2 * 9.8 * height)
    t, out = first, []
    top = speed
    for _ in range(most):
        out.append((t, (speed / 5.0) ** 0.95))
        speed *= keeps * rng.uniform(0.65, 1.25)
        flight = 2 * speed / 9.8
        if flight < 0.012 or speed < 0.03 * top:
            break
        # it turns over in the air and comes down on another corner
        t += flight * rng.uniform(0.75, 1.1)
    return out


def scatter(n, pieces, rng, real, share=0.6, slide=0.25):
    """Lets pieces fall: `pieces` are rows of (seconds, size, height, gain)."""
    out = np.zeros(n)
    for first, size, height, gain in pieces:
        x = piece(size, rng, real, share)
        for k, (t, force) in enumerate(tumbling(size, first, height, rng)):
            # each corner has its own sound: nearly the same piece, a little higher or lower, cut shorter when it is touched softly
            ratio = rng.uniform(0.93, 1.08)
            y = s.respeed(x, ratio, int(len(x) / ratio))
            soft = np.clip(force, 0.03, 1)
            if soft < 0.7:
                y = eq(y, ('low', 3500 + 14000 * soft))
            y = y * s.fall(np.arange(len(y)) / SR, 0.03 + 0.25 * size ** 0.5)
            lay(out, y, count(t), gain * force * size ** 0.6)
        if rng.uniform() < slide:
            lay(out, skid(rng.uniform(0.05, 0.16), size, rng), count(t + 0.01), 0.10 * gain * size ** 0.5)
    return out


def skid(seconds, size, rng, rough=900):
    """A shard slides on glazed tiles: a row of tiny catches, slower and slower."""
    n = count(seconds)
    t = np.arange(n) / SR
    speed = np.clip(1 - t / seconds, 0, 1) ** 0.6
    hit = (rng.uniform(size=n) < rough * speed / SR) * rng.uniform(0.2, 1, n) * speed + 0.02 * rng.normal(size=n) * speed
    f, g, _ = body('shard', 2100 * size ** -0.5 * rng.uniform(0.8, 1.2), rng, 16)
    return s.level(ring(hit, f, g, np.full(len(f), 0.004)))


def crack(rng, seconds=0.06, bright=1.0):
    """The very first moment: the wall gives way, a few hard snaps within milliseconds."""
    n = count(seconds)
    out = np.zeros(n)
    for at, gain in [(0.0, 1.0), *[(rng.exponential(0.006), rng.uniform(0.25, 0.8)) for _ in range(5)]]:
        m = count(0.012)
        snap = rng.normal(size=m) * s.fall(np.arange(m) / SR, rng.uniform(0.003, 0.010))
        lay(out, eq(snap, ('high', 700), ('peak', rng.uniform(2200, 6500) * bright, 0.8, 9)), count(at), gain)
    return s.level(out)


def thud(hz, seconds, rng, drop=0.5):
    """What the floor gives back: a low tone that sinks."""
    t = s.clock(seconds)
    f = hz * (1 + drop * np.exp(-t / 0.018))
    return np.sin(TAU * np.cumsum(f) / SR) * s.fall(t, seconds * 0.85) * s.ease(t / 0.0012)


# ---- the tiled room

_ROOM = {}


def tiled(x, amount=0.2, t60=0.55, seed=3, size=1.4, low=450):
    """The room answers: hard walls, bright and short. One channel in, one out."""
    key = seed, t60, size
    if key not in _ROOM:
        _ROOM[key] = s.room(seed, t60, size, 7500, 0.9, 0.006)[:, 0]
    wet = s.convolve(x, _ROOM[key])
    return x + amount * eq(wet, ('high', low), ('high', low))
