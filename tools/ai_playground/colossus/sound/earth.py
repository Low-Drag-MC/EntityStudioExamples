"""Stone, earth, roots and the valley around them: what the giant is made of, for the ear.

Nearly everything is recorded: stones dropped, crushed and rolled, a boot on bare soil, trees that split, doors and planks dragged
over a floor. Played at half speed a stone of a fist becomes a boulder; that, and how many of them are laid together, makes the
size. Computed are only the lowest blow under an impact and the answer of the valley.
"""
import numpy as np
from scipy.signal import istft, stft

import sound as s
from sound import SR, TAU, count, eq, lay, line

# ---- recordings and pieces of them


def clip(name):
    """A recording: a number is a clip of Freesound, a name one of the parks."""
    return s.read(f'fsd/{name}.wav' if isinstance(name, int) else name if '/' in name else f'nps/{name}.mp3', 1)


def piece(name, begin=0.0, end=None, ratio=1.0, *steps, clean=0.0, ends=(0.003, 0.05)):
    """Part of a recording, at another speed (below 1 is slower, lower, larger), through filters, at full level."""
    x = clip(name)
    if clean:
        x = quiet(x, clean)
    x = x[count(begin):count(end) if end else None]
    if ratio != 1:
        x = s.respeed(x, ratio, int(len(x) / ratio))
    if steps:
        x = eq(x, *steps)
    return s.level(s.fade(x, *ends))


def quiet(x, much=1.6, floor=0.06, size=1024):
    """Takes the steady noise of a recording away: what is there in its softest moments."""
    pad = np.concatenate([np.zeros(size), x, np.zeros(size)])
    _, _, z = stft(pad, SR, nperseg=size, noverlap=size * 3 // 4)
    m = np.abs(z)
    hum = np.percentile(m[:, 4:-4], 12, axis=1, keepdims=True)
    gain = np.clip(1 - much * hum / (m + 1e-12), floor, 1)
    gain = (gain + np.roll(gain, 1, 0) + np.roll(gain, -1, 0)) / 3
    _, y = istft(z * gain, SR, nperseg=size, noverlap=size * 3 // 4)
    return y[size:size + len(x)]


def knocks(x, least=0.03, most=0.45, share=0.03, apart=0.03, low=300):
    """Cuts a recording into its single knocks, each from its first moment until it is gone or the next one comes."""
    y = eq(x, ('high', low))
    fast = s.follow(y, 0.0006, 0.006)
    slow = s.follow(y, 0.015, 0.04)
    jump = fast / (slow + 1e-3 * fast.max())
    hot = np.nonzero((jump > 1.8) & (fast > share * fast.max()))[0]
    starts, k = [], 0
    while k < len(hot):
        starts.append(hot[k])
        k = np.searchsorted(hot, hot[k] + count(apart))
    out = []
    for a, b in zip(starts, [*starts[1:], len(x)]):
        first = max(0, a - count(0.002))
        z = x[first:min(b - count(0.002), a + count(most))]
        if len(z) < count(least):
            continue
        e = s.follow(z, 0.001, 0.02)
        z = z[:max(count(least), np.nonzero(e > 0.006 * e.max())[0][-1])]
        out.append(s.level(s.fade(z, 0.0008, min(0.03, 0.4 * len(z) / SR))))
    return out


# single knocks by what they are: (recording, from, to, how much noise to take away, from which Hz up, share of the loudest)
BANKS = {
    'pebble': [(132929, 2.2, 6.9, 1.0, 180, 0.08), (164747, 13.6, 27.0, 1.8, 500, 0.12)],
    'stone': [(369981, 0.0, 27.0, 1.2, 60, 0.02), (368258, 1.2, 3.4, 1.5, 120, 0.06)],
    'clod': [(278931, 1.0, 26.0, 1.4, 60, 0.15), (278930, 0.5, 24.0, 1.4, 60, 0.15)],
    'snap': [(354104, 0.0, 5.4, 1.4, 150, 0.05), (354098, 2.0, 9.3, 1.4, 200, 0.05), (109359, 0.0, 2.4, 1.0, 100, 0.03),
             (351422, 0.0, 2.2, 0.0, 100, 0.10), (164472, 0.0, 0.6, 1.0, 150, 0.10), (354103, 0.5, 2.6, 1.2, 200, 0.06)],
}
_KEPT = {}


def bank(kind):
    if kind not in _KEPT:
        out = []
        for name, a, b, clean, low, share in BANKS[kind]:
            x = clip(name)
            x = quiet(x, clean) if clean else x
            x = eq(x[count(a):count(b)], ('high', low), ('high', low))
            out += knocks(x, share=share, low=max(300, low))
        _KEPT[kind] = out
    return _KEPT[kind]


# ---- many of them

def falling(n, rows, rng):
    """Lays single knocks: rows of (second, kind, speed, gain, dark), dark being the Hz above which it is dull."""
    out = np.zeros(n)
    for at, kind, ratio, gain, dark in rows:
        some = bank(kind)
        x = some[rng.integers(len(some))]
        x = s.respeed(x, ratio, int(len(x) / ratio))
        if kind == 'clod':
            # a clod falls apart where it lands: nothing of it rings on
            x = x * s.fall(np.arange(len(x)) / SR, 0.20 / ratio)
        lay(out, eq(x, ('low', dark, 0.6)), count(at), gain)
    return out


def rubble(rng, begin, seconds, many, kinds=('pebble', 'stone'), speed=(0.45, 1.0), gain=1.0, late=2.2, dark=(1500, 7000)):
    """Stones that come down one after the other, most of them early, each bouncing a time or two: rows for `falling`.
    Large ones are slow, dull and first; small ones tick on at the end."""
    rows = []
    for _ in range(many):
        u = rng.uniform() ** late
        size = np.clip(1 - u + rng.normal(0, 0.25), 0, 1)
        ratio = speed[0] * (speed[1] / speed[0]) ** (1 - size)
        at = begin + seconds * u
        loud = gain * (0.25 + 0.75 * size) * rng.uniform(0.35, 1) * (1 - 0.6 * u)
        gap = rng.uniform(0.05, 0.13) * (0.6 + size)
        kind = kinds[rng.integers(len(kinds))]
        tone = dark[0] * (dark[1] / dark[0]) ** rng.uniform()
        for _ in range(rng.integers(1, 4)):
            rows.append((at, kind, ratio * rng.uniform(0.94, 1.06), loud, tone))
            at += gap
            gap *= rng.uniform(0.5, 0.75)
            loud *= rng.uniform(0.35, 0.6)
    return rows


def cluster(rng, at, many, kind, speed, spread=0.05, gain=1.0, dark=5000):
    """Stones that hit as good as together: a foot or a fist is laid of many."""
    return [(at + abs(rng.normal(0, spread)) * (k > 0), kind, speed * rng.uniform(0.8, 1.25), gain * rng.uniform(0.5, 1) *
             (1.0 if k == 0 else 0.7), dark * rng.uniform(0.6, 1.4)) for k in range(many)]


def blow(n, at, hz, seconds, rng, drop=0.7, rough=0.25):
    """The lowest part of an impact: the ground gives way and swings back. A tone that sinks at once, made uneven by noise."""
    m = count(min(seconds * 1.3, n / SR - at))
    t = np.arange(m) / SR
    f = hz * (1 + drop * np.exp(-t / 0.028)) * (1 + 0.05 * wobble(m, 9, rng))
    tone = np.sin(TAU * np.cumsum(f) / SR) + 0.35 * np.sin(TAU * np.cumsum(f) * 1.53 / SR + 1) * s.fall(t, seconds * 0.5)
    mud = s.sweep(rng.normal(size=m), hz * 1.6, 1.3)
    x = (tone + rough * 3 * mud / (np.abs(mud).max() + 1e-9)) * s.fall(t, seconds) * s.ease(t / 0.004)
    return lay(np.zeros(n), s.level(s.fade(x, 0, 0.03)), count(at))


def wobble(n, hz, rng):
    """A slow random curve around 0, rarely beyond 1, that turns about `hz` times a second."""
    knots = rng.normal(0, 0.5, int(n / SR * hz) + 4)
    at = np.arange(n) / SR * hz + rng.uniform(0, 1)
    k = at.astype(int)
    u = s.ease(at - k)
    return knots[k] * (1 - u) + knots[k + 1] * u


def grains(source, n, rng, size=0.16, hop=0.05):
    """An endless piece of a recording that is too short: grains of it from anywhere, overlapping, none of them twice the same."""
    out = np.zeros(n + count(size))
    m = count(size)
    window = np.hanning(m)
    for at in np.arange(-size, n / SR, hop):
        a = rng.integers(0, max(1, len(source) - m))
        s.lay(out, source[a:a + m] * window[:len(source[a:a + m])], count(at + rng.normal(0, hop * 0.3)), rng.uniform(0.7, 1.1))
    return s.level(out[:n])


def grind(n, effort, rng, speed=0.5, rate=(5, 13), dark=4200):
    """Stone moves on stone under a load. `effort` from 0 to 1 is how hard it is pushed: it sticks, gives way with a jerk, sticks
    again. The drag itself is recorded: bricks, a heavy chair, a barn door."""
    chair = piece(188204, 1.0 + 6 * rng.uniform(), 13.4, speed * rng.uniform(0.92, 1.08), ('high', 45))
    a = rng.integers(0, max(1, len(chair) - n))
    drag = s.level(s.longer(chair[a:], n))
    brick = piece('vsco/Miscellania Raw/Misc 1/brick_scrape2.wav', 0.12, 1.05, speed * 0.85, ('high', 90), clean=1.0)
    door = piece(213392, 0.18, 1.08, speed * 1.2, ('high', 40))
    drag = 0.75 * drag + 0.9 * grains(brick, n, rng, 0.22, 0.07) + 0.45 * grains(door, n, rng, 0.26, 0.09)
    # stick and slip
    pull = np.zeros(n)
    t = 0.0
    while t < n / SR:
        here = effort[min(n - 1, count(t))]
        gap = 1 / (rate[0] + (rate[1] - rate[0]) * here) * rng.uniform(0.45, 1.7)
        m = min(n - count(t), count(gap * 1.6))
        c = np.arange(m) / SR
        jerk = s.ease(c / 0.006) * s.fall(c, gap * rng.uniform(0.9, 1.8))
        lay(pull, jerk, count(t), rng.uniform(0.35, 1.0))
        t += gap
    pull = 0.30 + 0.70 * np.minimum(1, pull)
    x = s.sweep(drag, 900 + (dark - 900) * effort * pull, 0.75, 'low')
    return s.level(x * pull * effort ** 1.3)


def valley(x, amount=0.22, seed=11, t60=1.7, far=((0.31, 0.5), (0.47, 0.35), (0.74, 0.25))):
    """Out of doors: the slope near by answers at once, the hills across later and duller, the rest is lost in the sky."""
    key = seed, t60, far
    if key not in _VALLEYS:
        rng = np.random.default_rng(seed)
        h = s.room(seed, t60, 3.0, 2600, 0.5, 0.018)[:, 0]
        n = count(max(at for at, _ in far) + t60 * 1.2)
        out = lay(np.zeros(n), h, 0, 0.8)
        for at, gain in far:
            m = count(0.22)
            hill = eq(rng.normal(size=m), ('low', 1500), ('high', 120)) * np.sin(np.pi * np.linspace(0, 1, m) ** 0.6) ** 2
            lay(out, hill / np.sqrt(np.sum(hill ** 2)), count(at), gain)
        _VALLEYS[key] = out
    wet = s.convolve(x, _VALLEYS[key])
    return x + amount * eq(wet, ('high', 110))


_VALLEYS = {}


def thick(x, drive=1.5, threshold=-18, ratio=3.0, back=0.12):
    """Pressed and rounded, which is heard as weight."""
    y = s.press(s.level(x), threshold, ratio, 0.004, back, makeup=3)
    return s.level(s.bend(y, drive, 0.05, 2))


def after(x, *points):
    """An impact that is over soon: (second, dB) points of how far it has sunk."""
    return x * s.db(line(len(x), *points))
