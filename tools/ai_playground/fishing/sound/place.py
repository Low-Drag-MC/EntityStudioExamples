"""What is always there: small waves, the same sea in a storm, rain, the wind over the bottle's mouth, the lamp of the hut. All of it lies on
rings, so that no loop has a join.
"""
import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq, fall
from things import cut, drop, knock, ring_bottle, shaped, whole

# lap_loop and waves_loop are of one length and start together
SEA = 32.0


def bed(n, rng, source, first, last, speed=1.0, long=6.0, over=1.6, still=False, steps=()):
    """A steady recording without an end: pieces of it from anywhere, joined over `over` seconds each, round a ring."""
    x = whole(source, still)[count(first):count(last)]
    x = eq(x, *steps) if steps else x
    many = max(2, round(n / SR / (long - over)))
    step = n / many
    size = int(step) + count(over)
    out = np.zeros(n)
    a = np.ones(size)
    k = count(over)
    a[:k] = np.sin(np.linspace(0, np.pi / 2, k))
    a[-k:] = np.cos(np.linspace(0, np.pi / 2, k))
    need = int(size * speed) + 40
    if need > len(x):
        raise ValueError(f'{source} is too short: {len(x) / SR:.1f} s for {need / SR:.1f}')
    for j in range(many):
        at = int(rng.integers(0, len(x) - need + 1))
        s.ring_lay(out, s.respeed(x[at:at + need], speed, size) * a, j * step)
    return out / np.sqrt(np.mean(out ** 2))


def sides(make, *seeds):
    """Both sides, made alike but not the same."""
    return np.stack([make(np.random.default_rng(seed)) for seed in seeds], 1)


def put(out, x, at, gain=1.0, where=0.0):
    s.ring_lay(out, s.pan(x, where) / np.sqrt(2), count(at), gain)


def lap_loop():
    """Small waves against a wooden boat, and now and then against glass."""
    n = count(SEA)
    rng = np.random.default_rng(700)
    # a hand in still water, slowed until it is a sea: near by on both sides, not the same on either
    near = sides(lambda r: bed(n, r, 431627, 0.2, 25.8, 0.74, 9.5, 2.5, True, (('high', 180), ('low', 3800, 0.6))), 701, 702)
    near = s.press(near / np.max(np.abs(near)), -18, 2.0, 0.002, 0.12)
    near = near / np.sqrt(np.mean(near ** 2))
    # its surface further out: hardly more than a breath, in four swells
    t = np.arange(n) / SR
    swell = np.stack([0.6 + 0.4 * np.sin(TAU * 4 * t / SEA + a) for a in (0, 1.1)], 1)
    far = np.stack([s.ring_noise(n, {40: -40, 140: -8, 380: 0, 1100: -10, 3500: -26, 12000: -50}, rng) for _ in range(2)], 1) * swell
    out = near + 0.13 * far
    # the boat: laps with wood behind them
    for at, begin, speed, gain, where in ((1.2, 0.760, 0.80, 0.9, -0.3), (4.9, 3.540, 0.75, 0.7, 0.25), (8.4, 7.900, 0.82, 0.8, -0.15), (11.7, 2.600, 0.78, 0.6, 0.35), (15.2, 4.440, 0.80, 0.8, -0.35),
                                          (18.9, 0.760, 0.70, 0.7, 0.10), (22.3, 8.380, 0.80, 0.7, -0.25), (25.6, 3.540, 0.84, 0.75, 0.30), (29.4, 4.440, 0.72, 0.7, 0.0)):
        put(out, cut(410861, begin, 0.75, speed, ('high', 90), ('low', 2600), still=True, seek=0, attack=0.03, tail=0.6), at, 2.6 * gain, where)
        if rng.uniform() < 0.6:
            put(out, knock(0.25, rng.uniform(150, 205), rng, 0.16), at + rng.uniform(0.05, 0.2), 0.45 * gain, where)
    # the glass: a gulp in a hollow, with the bottle round it, far to one side
    gulps = np.zeros((n, 2))
    for at, begin, gain, where in ((6.3, 0.420, 0.8, 0.8), (13.4, 1.780, 1.0, -0.8), (20.7, 2.880, 0.7, 0.75), (27.5, 4.160, 0.9, -0.7)):
        put(gulps, cut(386427, begin, 0.85, 1.25, ('high', 90), still=True, seek=0, attack=0.02, tail=0.6), at, gain, where)
        put(gulps, drop(0.25, rng.uniform(900, 1250), 0.16, 0.03), at + 0.34, 0.12, where)
    return s.ring_eq(ring_bottle(out, -16) + 1.1 * ring_bottle(gulps, -5), ('high', 60), ('highshelf', 2500, 0.7, -3))


# one swell of a real sea each: (recording, its middle)
SURF = ((372020, 8.2, 0.86), (425072, 6.7, 0.80), (425072, 10.2, 0.90), (372020, 18.2, 0.84), (392647, 15.2, 0.86), (425074, 7.6, 0.86), (372020, 13.6, 0.90), (425073, 15.0, 0.84), (425074, 1.9, 0.80),
        (372020, 3.4, 0.80))


def waves_loop():
    """The same sea in a storm. A great wave about every six seconds, that comes from one side and goes to the other, and slaps the boat."""
    n = count(SEA)
    rng = np.random.default_rng(710)
    out = np.zeros((n, 2))
    base = sides(lambda r: bed(n, r, 425074, 0.2, 19.8, 0.8, 8.0, 3.0, False, (('high', 60), ('low', 4500, 0.6))), 711, 712)
    deep = np.stack([s.ring_noise(n, {20: -30, 45: 0, 110: -3, 260: -14, 900: -40, 9000: -80}, rng) for _ in range(2)], 1)
    t = np.arange(n) / SR
    out += 0.45 * base + 0.42 * deep * (0.7 + 0.3 * np.sin(TAU * 5 * t / SEA))[:, None]
    for k in range(10):
        source, middle, speed = SURF[k]
        size = count(7.2)
        first = max(0, count(middle) - int(0.45 * size * speed))
        x = whole(source)[first:]
        y = s.respeed(x, speed, size)
        y = eq(y, ('high', 45), ('low', 6000, 0.6)) * shaped(size, ((0, 0), (0.42, 1), (1, 0)))
        y /= np.sqrt(np.mean(y[size // 4:3 * size // 4] ** 2)) + 1e-9
        # each side has its own recording of the wave, and hears it a little earlier or later
        side, wave = k % 2, k // 2
        at = 0.6 + 6.4 * wave + (0, 0.7, -0.5, 0.3, -0.2)[wave] + side * (0.5 if wave % 2 else -0.5)
        s.ring_lay(out, s.pan(y, -0.55 if side == 0 else 0.55) / np.sqrt(2), count(at), (1.0, 0.8, 1.15, 0.85, 1.0)[wave])
    # what hits the boat
    for at, source, begin, speed, gain, where in ((3.7, 212143, 0.004, 0.72, 2.6, -0.4), (10.6, 195877, 12.135, 0.75, 2.2, 0.4), (16.1, 9508, 0.180, 0.80, 2.4, -0.2), (22.9, 212143, 0.004, 0.66, 2.2, 0.35),
                                                  (28.7, 195877, 12.135, 0.70, 2.6, -0.1)):
        put(out, cut(source, begin, 1.7, speed, ('high', 60), ('low', 4200, 0.6), dies=2.6, tail=0.6, attack=0.012, seek=0.02), at, 1.6 * gain, where)
        put(out, cut(336487, 0.030, 0.6, 0.95, ('high', 40), ('low', 700), dies=0.6), at + 0.02, 1.4 * gain, where)
    # and strains it
    for at, number, begin, speed, where in ((6.9, 273466, 2.9, 0.55, 0.3), (13.7, 402464, 0.9, 0.70, -0.4), (20.4, 107121, 2.45, 0.55, 0.2), (26.2, 273466, 1.6, 0.50, -0.3)):
        put(out, cut(number, begin, 1.2, speed, ('high', 90), ('low', 2200), seek=0, attack=0.25, tail=0.5), at, 0.8, where)
    out = ring_bottle(out, -15)
    return s.ring_eq(out, ('high', 32), ('highshelf', 3000, 0.7, -2))


def rain_loop():
    """Rain on the water all around, and on the hat right above one's ears."""
    seconds = 24.0
    n = count(seconds)
    rng = np.random.default_rng(720)
    water = sides(lambda r: bed(n, r, 392980, 0.1, 9.6, 1.0, 6.0, 1.8, False, (('high', 260), ('low', 7000, 0.6))) + 0.8 * bed(n, r, 415236, 0.1, 9.9, 0.92, 6.5, 2.0, False, (('high', 200), ('low', 6000, 0.6))), 721, 722)
    out = water
    # drops that ring in the water, near by
    rings = np.zeros((n, 2))
    for at in rng.uniform(0, seconds, 330):
        hz = np.exp(rng.uniform(np.log(900), np.log(3600)))
        put(rings, drop(0.09, hz, 0.02 + 14 / hz, rng.uniform(0, 0.1)), at, rng.uniform(0.1, 1) ** 2, rng.uniform(-0.9, 0.9))
    # the hat: felt or straw, soft pats, no two alike
    hat = np.zeros((n, 2))
    for at in rng.uniform(0, seconds, 300):
        hz = rng.uniform(260, 620)
        m = count(0.05)
        pat = s.sweep(rng.normal(size=m), hz, 1.2) * fall(np.arange(m) / SR, rng.uniform(0.02, 0.05)) + 0.25 * s.sweep(rng.normal(size=m), rng.uniform(1800, 3200), 1.0) * fall(np.arange(m) / SR, 0.010)
        put(hat, s.level(s.fade(pat, 0.0008, 0.015)), at, rng.uniform(0.15, 1) ** 1.6, rng.uniform(-0.6, 0.6))
    out = out + 0.50 * rings + 1.7 * hat
    return s.ring_eq(ring_bottle(out, -16), ('high', 120), ('highshelf', 5000, 0.7, -4))


def wind_loop():
    """Wind over a bottle's mouth: a low D that comes and goes, and once its A."""
    n = count(SEA)
    t = np.arange(n) / SR
    rng = np.random.default_rng(730)
    # how hard it blows: three gusts, periodic
    gust = 0.50 + 0.32 * np.sin(TAU * 2 * t / SEA - 1.2) + 0.18 * np.sin(TAU * 3 * t / SEA + 0.6) + 0.10 * np.sin(TAU * 7 * t / SEA + 2)
    # between them it never dies quite
    gust = 0.15 * np.log1p(np.exp((gust - 0.12) / 0.15)) + 0.12
    gust = gust / gust.max()
    out = np.zeros((n, 2))
    lead = count(3)
    for side in range(2):
        x = s.ring_noise(n, {20: -30, 60: -6, 160: 0, 500: -6, 1500: -18, 5000: -36, 15000: -60}, rng)
        whole_ = np.concatenate([x[-lead:], x])
        g = np.concatenate([gust[-lead:], gust])
        wander = 1 + 0.012 * np.sin(TAU * 5 * np.arange(-lead, n) / n + side) + 0.02 * (g - 0.5)
        # the bottle: its note speaks when the wind is strong enough, softly at first with its fifth
        note = s.sweep(whole_, 73.42 * 2 * wander, 26)[lead:] * np.clip(gust - 0.22, 0, 1) ** 1.3
        low = s.sweep(whole_, 73.42 * wander, 14)[lead:] * np.clip(gust - 0.10, 0, 1)
        fifth = s.sweep(whole_, 220.0 * wander, 30)[lead:] * np.clip(gust - 0.62, 0, 1) ** 1.2
        whistle = s.sweep(whole_, 587.3 * wander, 34)[lead:] * np.clip(gust - 0.45, 0, 1) ** 1.5
        hush = s.sweep(whole_, 330 + 520 * g, 0.9)[lead:] * gust ** 1.3
        real = s.ring_eq(bed(n, np.random.default_rng(735 + side), 162252, 0.1, 16.4, 1.0, 9.0, 3.0), ('high', 140), ('low', 1500)) * gust
        even = lambda y: y / (np.sqrt(np.mean(y ** 2)) + 1e-9)
        out[:, side] = 1.0 * even(note) + 0.6 * even(low) + 0.22 * even(fifth) + 0.10 * even(whistle) + 0.55 * even(hush) + 0.25 * even(real)
    # the note itself is one, wherever one stands
    return s.ring_eq(s.width(out, 0.7), ('high', 45), ('low', 3000))


def lamp_loop():
    """The oil lamp of the hut: a small flame that flutters, a wick that spits; and a board that creaks, twice."""
    seconds = 8.0
    n = count(seconds)
    t = np.arange(n) / SR
    rng = np.random.default_rng(740)
    flutter = s.ring_noise(n, {0.5: -6, 3: 0, 9: -2, 16: -14, 40: -60, 300: -120}, rng)
    flutter = np.clip(0.75 + 0.30 * flutter, 0.15, 1.8)
    flame = s.ring_noise(n, {40: -30, 90: -4, 200: 0, 480: -8, 1400: -22, 5000: -44, 15000: -80}, rng) * flutter
    hiss = s.ring_noise(n, {500: -50, 2400: -6, 4200: 0, 7500: -8, 14000: -30}, rng) * (0.8 + 0.2 * np.sin(TAU * 2 * t / seconds))
    x = flame + 0.055 * hiss
    for at in (0.62, 0.71, 2.35, 3.90, 3.96, 4.02, 5.75, 7.18):
        m = count(0.018)
        s.ring_lay(x, s.fade(s.sweep(rng.normal(size=m), rng.uniform(1500, 3200), 1.5) * fall(np.arange(m) / SR, 0.014), 0.0004, 0.004), count(at), rng.uniform(0.8, 2.0))
    for at, number, begin, long, speed, gain in ((1.35, 264163, 0.08, 1.15, 0.46, 1.5), (5.10, 402464, 0.86, 0.75, 0.62, 1.7), (6.35, 264156, 0.10, 0.90, 0.40, 0.9)):
        s.ring_lay(x, cut(number, begin, long, speed, ('high', 140), ('low', 1400), ('low', 2600), still=True, seek=0, attack=0.12, tail=0.5), count(at), gain)
    return s.ring_eq(ring_bottle(x, -20), ('high', 70))
