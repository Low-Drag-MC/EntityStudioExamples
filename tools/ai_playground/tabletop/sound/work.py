"""Gathering, building and what becomes of buildings. All mono; each function gets the number of the variant."""
import numpy as np

import sound as s
import things as h
from sound import SR, count, eq
from things import block, comb_tone, cut, mixed, pawl, puff, tin
from fight import bit


def _rng(name, k):
    return np.random.default_rng([ord(c) for c in name] + [k])


def gather(k):
    """1 to 3: a button is picked from a heap, the others click as it goes. 4 and 5: a match is drawn out of its box."""
    rng = _rng('gather', k)
    if k < 3:
        a = bit((4, 9, 7)[k], 0.11, (0.95, 1.1, 1.0)[k], 3800)
        b = bit((1, 2, 5)[k], 0.09, (1.35, 1.5, 1.2)[k], 3800)
        return mixed(0.2, (a, 0, 0), (bit((8, 6, 3)[k], 0.06, 1.2, 3400), 0.030, -7), (b, (0.066, 0.055, 0.074)[k], -3), (cut(137081, 0.258, 0.06, 1.3, ('low', 900)), 0, -9))
    n = count(0.12)
    t = np.arange(n) / SR
    # the stick rubs on card: a run of tiny grains, rising
    rub = s.sweep(rng.normal(size=n), s.line(n, (0, 1300), (0.12, 2700), bent=True), 1.4)
    grains = np.zeros(n)
    at = 0.0
    while at < 0.115:
        s.lay(grains, s.fall(np.arange(180) / SR, 0.004), count(at), rng.uniform(0.4, 1.0))
        at += rng.uniform(0.0025, 0.0065)
    rub = s.level(rub * (0.25 + grains) * s.ease(t / 0.002) * (0.45 + 0.55 * t / 0.12))
    out = cut(423811, 0.033, 0.07, (1.0, 1.25)[k - 3], ('high', 300), ('low', 3800))
    return mixed(0.2, (cut(423809, 0.121, 0.06, (0.9, 1.1)[k - 3], ('high', 250), ('low', 3600)), 0, -4), (rub, 0.004, -5), (out, (0.112, 0.100)[k - 3], 0),
                 (block(k, 0.05, 1.5, ('low', 3000)), (0.112, 0.100)[k - 3], -7))


def bring(k):
    """Goods fall into a wooden box: a hollow tock, a click, and a small bright tick that says 'counted'."""
    box = h.body(0.14, (322, 300, 346)[k], ((1, 0, 0.10), (1.9, -5, 0.07), (2.9, -10, 0.05)), 0.0007)
    tick = h.small_bell(0.19, (2093.0, 2349.3, 1975.5)[k], 0.17)
    return mixed(0.25, (block((4, 8, 5)[k], 0.14, (0.85, 0.95, 0.8)[k], ('low', 3000)), 0, -1), (box, 0, -4), (bit((1, 5, 3)[k], 0.10, 1.1, 4000), 0.012, -6), (bit((6, 2, 9)[k], 0.07, 1.4, 3800), 0.068, -11),
                 (tick, 0.040, -8))


def hammer(k):
    """A tiny hammer on a wooden peg."""
    speed = (1.55, 1.75, 1.42, 1.64)[k]
    return mixed(0.12, (block((4, 7, 8, 3)[k], 0.11, speed, ('low', 4600), dies=0.11), 0, 0), (cut(14060, 0.006, 0.05, 0.42 * speed / 1.55, ('low', 4200), dies=0.04), 0, -10),
                 (h.body(0.09, 705 * speed / 1.55, ((1, 0, 0.06), (2.4, -6, 0.03)), 0.0005), 0, -9))


def laid(k):
    """A toy brick is set down, and rocks once on its edge."""
    a, b = ((6, 4), (0, 8))[k]
    gap = (0.052, 0.061)[k]
    return mixed(0.2, (block(b, 0.16, (0.72, 0.78)[k], ('low', 2800)), 0, 0), (cut(103999, (0.259, 0.473)[k], 0.15, 0.85, ('low', 1700)), 0, -4), (block(a, 0.08, 1.0, ('low', 3000)), gap, -9))


def built(k):
    """A last knock, and three notes of a music box over it: G B D, or D B G an octave up."""
    knock = mixed(0.2, (block(4 + 4 * k, 0.16, 0.8, ('low', 3000)), 0, 0), (cut(103999, 0.703, 0.18, 0.8, ('low', 1800)), 0, -3))
    notes = ((79, 83, 86), (86, 83, 91))[k]
    layers = [(knock, 0, -4)]
    for j, midi in enumerate(notes):
        layers.append((comb_tone(midi, 0.72 + 0.08 * (j == 2), 0.80 - (0.03 + 0.105 * j), 3), 0.03 + 0.105 * j, -3 + (j == 2)))
    return s.fade(mixed(0.9, *layers), 0, 0.30)


def crumble(k):
    """A tower of wooden blocks comes down: one slips, all of it goes, and the last ones roll over."""
    rng = _rng('crumble', k)
    out = np.zeros(count(1.6))
    begins = [0.0, 0.10, 0.17] + list(0.20 + 1.05 * np.sort(rng.beta(1.3, 2.3, (28, 25, 31)[k]))) + [(1.30, 1.24, 1.34)[k]]
    for j, first in enumerate(begins):
        # every block falls once and bounces a few times, lower each time
        size = rng.uniform(0.55, 1.05)
        kind, gain = int(rng.integers(9)), rng.uniform(0.45, 1.0) * (0.75 if j < 3 else 1.0)
        t, gap = first, rng.uniform(0.09, 0.19)
        for bounce in range(4):
            if t > 1.47:
                break
            s.lay(out, block(kind + bounce, 0.13, size * (1 + 0.08 * bounce), ('low', 3300)), count(t), gain)
            if bounce == 0:
                s.lay(out, cut(*h.KNOCKS[int(rng.integers(8))], 0.15, 0.7 * size, ('low', 1500)), count(t), 0.5 * gain)
            t += gap
            gap *= rng.uniform(0.55, 0.75)
            gain *= rng.uniform(0.35, 0.55)
    real = cut((349266, 427393, 349272)[k], (0.383, 0.10, 0.30)[k], 0.5, 0.85, ('low', 2600))
    heap = cut(215472, 2.438, 0.35, 0.8, ('low', 600))
    s.lay(out, real, count(0.30), 0.9)
    s.lay(out, heap, count(0.34), 0.7)
    return s.level(s.press(s.level(s.fade(out, 0.0003, 0.12)), -14, 2.5, 0.002, 0.08))


# where small twigs crackle: number, from
CRACKLES = ((422742, 1.55), (378639, 2.13), (378633, 0.85), (418274, 10.85))


def burns(k):
    """A little fire: some crackles over a breath of flame."""
    rng = _rng('burns', k)
    number, at = CRACKLES[k]
    x = eq(s.read(f'fsd/{number}.wav', 1), ('high', 280))[count(at):][:count(0.8)]
    # no crackle may stick out, or it is a shot
    x = s.level(s.press(s.level(x), -16, 3, 0.0003, 0.02))
    flame = s.sweep(rng.normal(size=count(0.8)), 330 + 0 * x, 0.6)
    flame = s.level(flame * (0.6 + 0.4 * np.interp(np.arange(len(x)), np.linspace(0, len(x), 7), rng.uniform(0, 1, 7))))
    return s.fade(mixed(0.8, (eq(x, ('low', 4200, 0.6)), 0, 0), (eq(flame, ('low', 900)), 0, -25)), 0.004, 0.18)


def _turn(clicks, seconds, k, speed):
    """A key turned once: the clicks of its pawl, coming quicker towards the end of the turn."""
    layers = []
    for j in range(clicks):
        u = j / clicks
        layers.append((pawl(j + k, 0.05, speed * (1 + 0.10 * u)), seconds * u ** 0.85, -4 + 4 * u))
    return mixed(seconds + 0.05, *layers)


def trained(k):
    """A wind-up key turns twice (0 and 0.15 s), lets go at 0.31 s, and a small bell says that someone new is there."""
    rng = _rng('trained', k)
    whirr = np.zeros(count(0.22))
    t = 0.0
    while t < 0.19:
        s.lay(whirr, pawl(int(rng.integers(10)), 0.02, 0.9), count(t), 1 - t / 0.23)
        t += 0.009 + 0.05 * t
    bell = h.small_bell(0.30, (1174.7, 1318.5, 1568.0)[k], 0.42)
    return s.fade(mixed(0.62, (_turn(5, 0.12, k, 0.62), 0, -3), (_turn(5, 0.12, k + 5, 0.72), 0.15, -2), (tin(0.10, 1100 + 90 * k, rng, 0.7), 0.31, -7), (whirr, 0.312, -10), (bell, 0.32, -4),
                        (comb_tone((86, 88, 91)[k], 0.7, 0.29, 4), 0.32, -7)), 0, 0.14)


def camp():
    """A flag runs up its pole: the ratchet, three notes that rise with it at 0.08, 0.36 and 0.64 s, and the cloth snaps out."""
    rng = _rng('camp', 0)
    layers = []
    for j in range(13):
        layers.append((pawl(j, 0.05, 0.60 + 0.022 * j), 0.052 * j, -9 + 0.25 * j))
    layers.append((cut(386173, 0.152, 0.5, 0.75, ('high', 300), ('low', 3000)), 0, -13))
    for j, midi in enumerate((74, 79, 83)):
        at = 0.08 + 0.28 * j
        layers.append((comb_tone(midi, 0.8, 1.0 - at, 3), at, -4 + j))
        layers.append((comb_tone(midi + 12, 0.6, 1.0 - at, 6), at, -13 + j))
    cloth = mixed(0.16, (cut(389170, 0.136, 0.16, 1.15, ('low', 2400)), 0, 0), (puff(0.12, 1500, 700, rng, 0.8, 0.004, 0.10), 0.0, -8))
    layers += [(cloth, 0.665, -5), (cloth, 0.79, -11)]
    return s.fade(mixed(1.0, *layers), 0, 0.22)
