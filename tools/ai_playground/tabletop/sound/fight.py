"""Blows, shots and falls. These are heard hundreds of times in a battle: short, dull at the top, and every variant made of other
recordings. All mono; each function gets the number of the variant.
"""
import numpy as np

import sound as s
import things as h
from sound import SR, count, eq
from things import block, cut, mixed, puff, tin
from voices import syllable

# single clinks of a knife on a plate, played at half their speed; and a beer can and a coffee can, struck
CLINKS = (406427, 406430, 406433, 406436, 406444)
CORK = (0.686, 3.470, 8.881, 2.096)


def _rng(name, k):
    return np.random.default_rng([ord(c) for c in name] + [k])


def can(k, seconds=0.15, speed=1.0, dies=0.12):
    """Hollow tin, from recordings of cans."""
    number, at, own = ((126481, 0.022, 1.0), (348608, 0.001, 1.55), (348609, 0.004, 1.6))[k % 3]
    return cut(number, at, seconds, own * speed, ('high', 260), ('low', 4200, 0.6), dies=dies)


def hit_toy(k):
    """Steel on a hollow tin figure: more clink than ring, and no edge to it."""
    rng = _rng('hit_toy', k)
    clink = cut(CLINKS[k], (0.038, 0.054, 0.055, 0.033, 0.03)[k], 0.13, (0.42, 0.36, 0.44, 0.40, 0.38)[k], ('high', 500), ('low', 3600, 0.6), ('low', 5600), dies=0.13)
    return mixed(0.15, (can(k, 0.15, (1.75, 1.5, 1.9, 1.6, 2.05)[k], 0.13), 0, 0), (clink, 0, -3), (tin(0.12, (1040, 1210, 930, 1130, 1320)[k], rng, 0.6), 0, -8))


# a hand patted: number, where
PATS = ((349895, 0.0305), (349896, 0.036), (349894, 0.0365), (349896, 0.036), (349895, 0.0305))


def pat(k, seconds=0.12, speed=1.0, hz=1500):
    """A soft blow on fur."""
    number, at = PATS[k % 5]
    soft = cut(number, at, seconds, speed, ('high', 90), ('low', hz, 0.6), ('low', 1.8 * hz))
    return mixed(seconds, (soft, 0, 0), (cut(137081, 0.011, min(seconds, 0.12), 0.95 * speed, ('low', 480)), 0, -5))


def hit_mouse(k):
    """A pat on fur; three of the five make the mouse say eek, very small."""
    rng = _rng('hit_mouse', k)
    layers = [(pat(k, 0.15, (0.85, 0.78, 0.72, 0.95, 1.0)[k], (1300, 1500, 1400, 1700, 1250)[k]), 0, 0)]
    if k in (0, 2, 4):
        a, b = {0: (1500, 1700), 2: (1650, 1430), 4: (1380, 1610)}[k]
        eek = syllable(('rat', 'throat2', 'rat2')[k // 2], 0.075, ((0, a), (0.5, b), (1, b * 0.93)), ((0, 2400), (1, 2900)), 0.2, 0.006, 0.5, 0.1, rng, 5, scoop=3, drop=3)
        layers.append((eek, 0.040, -11))
    # less of what only a large loudspeaker plays, more of the middle
    return eq(mixed(0.19, *layers), ('high', 150), ('peak', 750, 0.7, 5))


def hit_building(k):
    """A knock on a wooden block (1, 3) or on a cardboard box (2, 4)."""
    if k in (0, 2):
        a, b = {0: (4, 7), 2: (8, 3)}[k]
        return mixed(0.2, (block(a, 0.19, (0.80, 0, 0.74)[k], ('low', 3600)), 0, 0), (block(b, 0.16, 0.66, ('low', 1800)), 0.0, -5), (h.cut(104000, 0.125 + 0.174 * (k // 2), 0.16, 0.9, ('low', 1500)), 0, -5))
    at = (0, 0.620, 0, 1.112)[k]
    box = cut(412191, at, 0.16, (0, 1.0, 0, 1.12)[k], ('high', 70), ('low', 2400), dies=0.22)
    return eq(mixed(0.2, (box, 0, 0), (cut(215473, (0, 3.418, 0, 0.063)[k], 0.18, (0, 1.0, 0, 1.3)[k], ('low', 1400), dies=0.2), 0, -5), (block(k + 4, 0.09, 0.8, ('low', 2600)), 0, -6)), ('high', 140), ('peak', 620, 0.7, 6))


def musket(k):
    """A cork gun: the cork leaves with a pop, a puff of air after it."""
    rng = _rng('musket', k)
    speed = (2.75, 3.15, 2.5, 2.95)[k]
    pop = cut(434143, CORK[k], 0.16, speed, ('high', 180), ('peak', 650, 0.8, 5), dies=0.13)
    snap = cut(406277, 0.002, 0.05, (1.3, 1.15, 1.45, 1.25)[k], ('high', 400), ('low', 4200), dies=0.05)
    air = puff(0.22, (1900, 1700, 2100, 1800)[k], (560, 620, 520, 480)[k], rng, 0.8, 0.003, (0.18, 0.16, 0.2, 0.17)[k])
    return mixed(0.25, (pop, 0, 0), (snap, 0, -4), (eq(air, ('low', 3800)), 0.002, -8),
                 (h.body(0.12, 205 * speed, ((1, 0, 0.08), (1.7, -6, 0.05)), 0.0006), 0, -5))


def sling(k):
    """Round once with a tiny whirl, and let go at 0.09 s."""
    rng = _rng('sling', k)
    n = count(0.11)
    t = np.arange(n) / SR
    turn = np.interp(t, (0, 0.11), (0, 1))
    whirl = s.sweep(rng.normal(size=n), s.line(n, (0, 620), (0.09, 1500 + 150 * k), (0.11, 1100), bent=True), 2.2)
    whirl = s.level(whirl * (0.35 + 0.65 * np.sin(np.pi * (2.0 + 0.3 * k) * turn ** 1.3) ** 2) * s.ease(t / 0.006))
    go = cut(173054, 0.176, 0.13, (2.1, 2.4, 1.9)[k], ('high', 250), ('low', 3600), dies=0.12)
    flick = puff(0.12, 2400 + 200 * k, 900, rng, 1.3, 0.002, 0.10)
    return mixed(0.25, (whirl, 0, -7), (go, 0.088, 0), (flick, 0.088, -8), (cut(349896, 0.036, 0.05, 1.7, ('low', 2600)), 0.088, -6))


def tower(k):
    """A rubber band on a tower lets a pebble go: twang, and its frame of wood knocks."""
    rng = _rng('tower', k)
    band = cut((173047, 173054, 173048)[k], (0.219, 0.176, 0.118)[k], 0.24, (1.15, 1.0, 1.35)[k], ('high', 150), ('peak', 900, 0.8, 4), ('low', 3400), dies=0.26)
    ruler = cut(82801, 0.920, 0.2, (1.9, 1.6, 2.2)[k], ('high', 160), ('low', 2600), dies=0.2)
    return mixed(0.25, (band, 0, 0), (ruler, 0, -4), (block(k + 1, 0.08, 0.95, ('low', 2600)), 0, -6), (puff(0.10, 1900, 800, rng, 1.2, 0.002, 0.09), 0.004, -14))


def cannon(k):
    """A toy cannon: the same cork, a much larger one, out of a tin barrel, and the spring behind it rings on."""
    rng = _rng('cannon', k)
    speed = (1.15, 1.02, 1.28)[k]
    pop = cut(434143, CORK[k], 0.40, speed, ('high', 55), dies=0.42)
    thump = cut(137085, 0.065, 0.13, 0.62 * speed, ('low', 700))
    barrel = can(k + 1, 0.3, 0.80 * speed, 0.30)
    coil = h.spring(0.46, (690, 610, 760)[k], rng, 0.045, (19, 16, 22)[k], 0.5)
    air = eq(puff(0.35, 1500, 300, rng, 0.7, 0.003, 0.30), ('low', 2600))
    x = mixed(0.55, (pop, 0, 0), (thump, 0, -3), (barrel, 0, -1), (eq(coil, ('low', 3200)), 0.012, -10), (air, 0.002, -9), (block(k, 0.05, 1.0, ('low', 3500)), 0, -5))
    return eq(x, ('high', 70), ('peak', 520, 0.7, 3))


# small things that click: buttons, building bricks, pills in a box
BITS = ((398502, 0.066), (398502, 1.051), (398502, 2.026), (398502, 3.093), (398507, 0.120), (398509, 0.157), (181610, 0.124), (181610, 1.264), (434333, 1.208), (398515, 0.176))


def bit(k, seconds=0.08, speed=1.0, hz=4200):
    number, at = BITS[k % len(BITS)]
    return cut(number, at, seconds, speed, ('high', 300), ('low', hz, 0.6))


def skitter(seconds, first, many, rng, thin=1.5, low=0.8, high=1.5):
    """Bits that fly apart: many at first, few and quiet at the end."""
    out = np.zeros(count(seconds))
    for j in range(many):
        u = ((j + rng.uniform(0.1, 0.9)) / many) ** thin
        t = first + (seconds - first - 0.07) * u
        s.lay(out, bit(int(rng.integers(100)), 0.07, rng.uniform(low, high)), count(t), rng.uniform(0.35, 1.0) * (1 - 0.8 * u))
    return out


def burst(k):
    """The ball lands: a thud, and what lay there skitters over the boards."""
    rng = _rng('burst', k)
    thud = cut(137084, (0.295, 0.557, 0.024)[k], 0.14, (0.62, 0.70, 0.55)[k], ('low', 900))
    floor = cut(104002, (0.287, 0.750, 0.517)[k], 0.22, (0.82, 0.9, 0.75)[k], ('low', 2200))
    x = mixed(0.55, (thud, 0, 0), (floor, 0, -1), (block(k + 5, 0.10, 0.7, ('low', 2500)), 0, -6), (skitter(0.55, 0.045, (11, 9, 13)[k], rng), 0, -7),
              (eq(puff(0.25, 900, 250, rng, 0.7, 0.002, 0.2), ('low', 1500)), 0, -9))
    return eq(x, ('high', 75), ('peak', 520, 0.7, 4))


def fall_toy(k):
    """A tin figure goes over: the clank, then it rocks from side to side, faster and faster and softer, until it lies still."""
    rng = _rng('fall_toy', k)
    hz = (860, 990, 790, 920)[k]
    layers = [(can(k, 0.2, (1.35, 1.2, 1.5, 1.3)[k], 0.2), 0, 0), (tin(0.2, hz, rng, 1.0), 0, -3), (cut(184742, 0.015, 0.09, (0.62, 0.55, 0.7, 0.58)[k], ('low', 3600)), 0, -4),
              (block(k + 2, 0.09, 0.8, ('low', 1700)), 0, -5)]
    t, gap, gain = 0.0, (0.150, 0.135, 0.165, 0.142)[k], -5.0
    side = 0
    while True:
        t += gap
        if t > 0.54:
            break
        side = 1 - side
        size = min(0.12, 0.62 - t)
        layers.append((tin(size, hz * (1.34 if side else 1.19) * rng.uniform(0.99, 1.01), rng, 0.55), t, gain - 2))
        layers.append((block(k + side + 4, min(size, 0.07), 1.25 if side else 1.1, ('low', 2300)), t, gain - 5))
        gap *= (0.77, 0.80, 0.74, 0.78)[k]
        gain -= 2.4
    return eq(mixed(0.62, *layers), ('low', 5200, 0.6))


def fall_mouse(k):
    """A last small eep that sinks, and a soft flop."""
    rng = _rng('fall_mouse', k)
    a, b, c = ((1480, 1620, 1050), (1350, 1500, 1120), (1600, 1520, 990), (1420, 1690, 1180))[k]
    long = (0.17, 0.15, 0.19, 0.16)[k]
    eep = syllable(('throat', 'rat', 'throat3', 'throat2')[k], long, ((0, a), (0.3, b), (1, c)), ((0, 2700), (1, 1900)), 0.2, 0.008, 0.55, 0.1, rng, 6, 0.0 if k % 2 else 0.35, 19, 3, 2)
    at = long + (0.03, 0.05, 0.02, 0.04)[k]
    flop = mixed(0.17, (pat(k, 0.14, (0.62, 0.7, 0.58, 0.66)[k], 1100), 0, 0), (cut(389170, 0.136, 0.17, (1.2, 1.4, 1.1, 1.3)[k], ('low', 1300)), 0, -5), (pat(k + 1, 0.08, 0.9, 800), 0.055, -10))
    return mixed(0.41, (eep, 0, -4), (flop, at, 0))
