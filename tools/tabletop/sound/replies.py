"""What each figure says when it is chosen (`reply_`) and when it is sent off (`go_`): the same voice, livelier, going up.

Every function gets the number of the variant and whether it is the livelier one, and gives back a mono sound that begins at once.
"""
import numpy as np

import sound as s
import things as h
from sound import SR, TAU, count, ease, eq
from things import block, cut, mixed, pawl, tin, toy_snare
from voices import beep, lip, say, syllable


def _rng(name, k, go):
    return np.random.default_rng([ord(c) for c in name] + [k, int(go)])


# ---- the toys

def robot(k, go):
    """A click or two of its ratchet, then beeps from behind a tin grille."""
    g, a, b, d, e = 392.0, 440.0, 493.9, 587.3, 659.3
    if go:
        words = (((0.07, g), (0.07, b), (0.13, d)), ((0.06, b), (0.06, b), (0.15, e)), ((0.09, a), (0.17, d)))[k]
    else:
        words = (((0.10, d), (0.15, b)), ((0.17, b),), ((0.08, b), (0.08, d), (0.13, a)))[k]
    at = 0.075 if go else 0.10
    parts = [(0.0, -8, pawl(k, 0.06, 0.62)), (0.045 if go else 0.055, -9, pawl(k + 3, 0.06, 0.70))]
    for j, (long, hz) in enumerate(words):
        last = j == len(words) - 1
        rise = hz * (1.06 if go and last else 1.0)
        parts.append((at, -1 if last else -2.5, beep(long, hz, rise if rise != hz else None, (820, 1700) if go else (1350, 850))))
        at += long + 0.022
    parts.append((at - 0.005, -13, pawl(k + 5, 0.05, 0.8)))
    return say(at + 0.05, *parts)


def soldier(k, go):
    """A tap on a toy snare, then two tin heels together."""
    rng = _rng('soldier', k, go)
    taps = {(0, 0): (0,), (1, 0): (0, 0.075), (2, 0): (0, 0.045), (0, 1): (0, 0.07, 0.14), (1, 1): (0, 0.095, 0.143, 0.19), (2, 1): (0, 0.05, 0.10, 0.20)}[k, int(go)]
    parts = [(t, -3 + 2.5 * (j == len(taps) - 1) - 2 * go * (len(taps) - 1 - j) * 0.5, toy_snare(0.45 + 0.4 * (j == len(taps) - 1), 0.13, 1.35, j + k)) for j, t in enumerate(taps)]
    at = taps[-1] + (0.115 if go else 0.13)
    hz = (980, 1060, 920)[k] * (1.16 if go else 1.0)
    for j in range(2):
        parts.append((at + 0.022 * j, -3 - 2 * j, tin(0.13, hz * (1 + 0.09 * j), rng, 0.8)))
        parts.append((at + 0.022 * j, -9, block(k + j, 0.07, 1.5, ('low', 3000))))
    if go:
        at += 0.12
        parts += [(at, -2, tin(0.13, hz * 1.22, rng, 0.8)), (at, -8, block(k + 4, 0.07, 1.6, ('low', 3000)))]
    return say(at + 0.15, *parts)


def musketeer(k, go):
    """The musket goes to the shoulder: a hand on wood, a rattle of tin, the butt set down."""
    rng = _rng('musketeer', k, go)
    pace = 0.80 if go else 1.0
    up = 1.14 if go else 1.0
    first, second, third = [(0.0, 0.15, 0.27), (0.0, 0.12, 0.29), (0.0, 0.17, 0.26)][k]
    parts = [(first, -5, h.cut(*h.KNOCKS[k], 0.12, 1.20 * up, ('low', 3800))),
             (second * pace, -4, h.cut(*h.KNOCKS[k + 4], 0.12, 1.45 * up, ('low', 4200))),
             (second * pace + 0.018, -9, tin(0.10, 1500 * up, rng, 0.7)), (second * pace + 0.045, -13, tin(0.08, 1720 * up, rng, 0.6)),
             (third * pace, -1, h.cut(*h.KNOCKS[k + 1], 0.16, (1.75 if go else 0.92), ('low', 3600))),
             (third * pace, -7, tin(0.13, (1290 if go else 880), rng, 0.9))]
    if go:
        parts.append((third * pace + 0.10, -3, tin(0.13, 1540, rng, 0.9)))
        parts.append((third * pace + 0.10, -5, h.cut(*h.KNOCKS[k + 2], 0.085, 2.0, ('low', 4200))))
    return say(third * pace + (0.26 if go else 0.17), *parts)


def cannon(k, go):
    """Its spring is drawn (a creak that climbs), its tin lid claps."""
    rng = _rng('cannon', k, go)
    long = (0.24, 0.20, 0.28)[k] * (0.85 if go else 1)
    creak = _creak(long, 250 * (1.2 if go else 1), (430 if not go else 760) * (1, 1.12, 0.92)[k], rng)
    lid = mixed(0.24, (h.cut(157150, 0.004, 0.24, 1.18 * (1.12 if go else 1), ('high', 350), ('low', 3400), dies=0.24), 0, -5),
                (tin(0.2, 640 * (1.2 if go else 1), rng, 1.2), 0, -2), (block(k, 0.09, 0.9, ('low', 2000)), 0, -6))
    parts = [(0, -5, creak), (long + 0.01, 0, lid)]
    if go:
        parts.append((long + 0.11, -2, tin(0.16, 990, rng, 1.0)))
    return say(long + 0.27, *parts)


def _creak(seconds, low, high, rng):
    """Metal that is wound tight: a row of tiny slips that come faster and faster, each ringing a little higher."""
    out = np.zeros(count(seconds + 0.03))
    t = 0.0
    while t < seconds:
        u = t / seconds
        hz = low * (high / low) ** u
        size = 0.028
        tick = h.body(size, hz * 3.1 * rng.uniform(0.97, 1.03), ((1, 0, 0.02), (1.62, -4, 0.016), (2.7, -10, 0.01)), 0.0006)
        s.lay(out, tick, count(t), (0.45 + 0.55 * u) * rng.uniform(0.7, 1.0))
        t += rng.uniform(0.85, 1.15) / (45 + 60 * u)
    return s.level(s.fade(out, 0.004, 0.02))


def nutcracker(k, go):
    """A great wooden jaw that claps: clack, clack, from a deep hollow chest."""
    beats = (((0, 1.0), (0.17, 0.86)), ((0, 0.9), (0.12, 0.9), (0.27, 0.78)), ((0, 0.82), (0.21, 1.0)))[k]
    if go:
        beats = (((0, 0.9), (0.12, 1.02), (0.24, 1.22)), ((0, 1.0), (0.10, 1.0), (0.20, 1.25)), ((0, 0.95), (0.16, 1.24)))[k]
    parts = []
    for j, (t, pitch) in enumerate(beats):
        gain = -2.5 + 2.5 * (j == len(beats) - 1)
        chest = h.body(0.16, 232 * pitch, ((1, 0, 0.12), (1.83, -4, 0.09), (2.71, -8, 0.07), (4.1, -13, 0.05)), 0.0008)
        parts += [(t, gain - 3, h.cut(*h.KNOCKS[(j + k) % 8], 0.15, 0.62 * pitch, ('low', 3200))), (t, gain - 4, chest),
                  # teeth meet: two edges, not quite together
                  (t + 0.006, gain - 9, block(j + 2 * k, 0.05, 1.25 * pitch, ('high', 600), ('low', 4800)))]
    if k == 2 and not go:
        parts.append((beats[-1][0] + 0.012, -12, cut(379010, 0.225, 0.05, 0.6, ('low', 4500))))
    return say(beats[-1][0] + 0.19, *parts)


# ---- the mice

def gatherer(k, go):
    """Curious: small squeaks that ask."""
    rng = _rng('gatherer', k, go)
    if go:
        words = (((0.0, 0.08, 1080, 1200), (0.095, 0.08, 1190, 1330), (0.19, 0.17, 1330, 1690)), ((0.0, 0.11, 1100, 1280), (0.13, 0.20, 1240, 1720)),
                 ((0.0, 0.065, 1230, 1250), (0.08, 0.065, 1230, 1260), (0.16, 0.065, 1260, 1310), (0.24, 0.17, 1360, 1700)))[k]
    else:
        words = (((0.0, 0.10, 1080, 1110), (0.125, 0.19, 1060, 1480)), ((0.0, 0.23, 1000, 1430),), ((0.0, 0.08, 1180, 1160), (0.10, 0.09, 1040, 1080), (0.215, 0.17, 1060, 1450)))[k]
    parts = [(0, -15, lip(1300, rng))]
    for j, (at, long, low, high) in enumerate(words):
        last = j == len(words) - 1
        # a question goes down a little before it goes up
        tune = ((0, low), (0.35, low * 0.97 if last and not go else (low + high) / 2), (0.9, high), (1, high * 1.02))
        parts.append((at, 0 if last else -4, syllable(('throat2', 'throat', 'throat3')[(j + k) % 3], long, tune, ((0, 2100), (0.4, 2400), (1, 3500)), 0.15 * j + 0.25 * k, rng=rng,
                                                      grain=0.12, drop=0 if last else 1.5)))
    return say(words[-1][0] + words[-1][1] + 0.02, *parts)


def needle(seconds, hz, rng):
    """A sewing needle that is drawn: a thin bright line of steel, kept soft."""
    x = h.body(seconds, hz * rng.uniform(0.98, 1.02), ((1, 0, 0.30), (2.71, -8, 0.16), (1.006, -6, 0.26)), 0.003)
    return s.level(s.fade(eq(x, ('low', 6500, 0.7)), 0, 0.4 * seconds))


def swordmouse(k, go):
    """Bold: a full, short squeak with a push behind it, and the needle."""
    rng = _rng('swordmouse', k, go)
    if go:
        words = (((0.0, 0.09, 960, 1050, 1040), (0.105, 0.20, 1080, 1440, 1400)), ((0.0, 0.07, 980, 1040, 1030), (0.085, 0.07, 1070, 1130, 1120), (0.17, 0.18, 1180, 1480, 1440)),
                 ((0.0, 0.25, 930, 1290, 1500),))[k]
    else:
        words = (((0.0, 0.21, 980, 1190, 930),), ((0.0, 0.09, 940, 1000, 960), (0.11, 0.17, 1090, 1220, 940)), ((0.0, 0.14, 1070, 1140, 900), (0.16, 0.13, 900, 950, 850)))[k]
    parts = [(0, -11, lip(900, rng, 0.025)), (0, -15, needle(0.22, 2650 * (1.16 if go else 1), rng))]
    for j, (at, long, a, b, c) in enumerate(words):
        last = j == len(words) - 1
        voice = ('kit2', 'kit1', 'kit3')[(j + k) % 3]
        parts.append((at, 0 if last else -2, syllable(voice, long, ((0, a), (0.35, b), (1, c)), ((0, 1800), (0.4, 2700), (1, 3000 if go else 1900)), 0.12, 0.005, 0.32, 0.35, rng, 6,
                                                      scoop=4, drop=0 if go and last else 3)))
    end = words[-1][0] + words[-1][1]
    if go:
        parts.append((end - 0.06, -16, needle(0.18, 3200, rng)))
    return say(max(0.25, end + 0.03 + 0.05 * go), *parts)


def slinger(k, go):
    """Cheeky: a giggle, a bleat, a loop in the voice."""
    rng = _rng('slinger', k, go)
    up = 1.12 if go else 1.0
    if k == 0:
        steps = (1390, 1290, 1200, 1100) if not go else (1150, 1260, 1390, 1580)
        parts = [(0.078 * j, -3 + (j == 3) * 3 - j % 2, syllable('throat2', 0.066, ((0, f * 0.95), (0.4, f * 1.04), (1, f * 0.90)), ((0, 2300), (1, 3000)), 0.1 + 0.2 * j, 0.004, 0.4, 0.15,
                                                                 rng, scoop=4, drop=2)) for j, f in enumerate(steps)]
        return say(0.32, (0, -13, lip(1500, rng)), *parts)
    if k == 1:
        a = syllable('rat', 0.085, ((0, 1350 * up), (0.4, 1600 * up), (1, 1330 * up)), ((0, 2600), (1, 2200)), 0.0, 0.005, 0.4, rng=rng, grain=0.2, drop=3)
        b = syllable('throat', 0.22, ((0, 1120 * up), (0.25, 1040 * up), (1, 1330 if not go else 1680)), ((0, 2100), (1, 3400)), 0.3, wobble=0.9, rate=23, rng=rng, grain=0.12)
        return say(0.34, (0, -2, a), (0.10, 0, b), (0, -14, lip(1500, rng)))
    tune = ((0, 1100 * up), (0.22, 1500 * up), (0.5, 1120 * up), (1, 1260 if not go else 1720))
    a = syllable('throat', 0.28, tune, ((0, 2100), (0.25, 3300), (0.5, 2200), (1, 3400)), 0.7, wobble=0.4, rate=27, rng=rng, grain=0.12)
    return say(0.30, (0, 0, a), (0, -14, lip(1500, rng)))


# where the wheels of a toy squeak in the recording
WHEELS = (2.356, 4.004, 6.699)


def ram(k, go):
    """Two mice at a wheel of cheese: it creaks, one heaves low, the other high."""
    rng = _rng('ram', k, go)
    up = 1.10 if go else 1.0
    at = (0.15, 0.12, 0.17)[k] * (0.8 if go else 1)
    creak = cut(190632, WHEELS[k], 0.30, 0.30 * up, ('high', 220), ('low', 3000), tail=0.4, attack=0.002)
    low = syllable('kit3', 0.18, ((0, 680 * up), (0.4, 790 * up), (1, 650 if not go else 860)), ((0, 1500), (1, 2100)), 0.1, grain=0.3, rng=rng, colour=6, scoop=4, drop=0 if go else 3)
    high = syllable('throat', 0.17, ((0, 1080 * up), (0.4, 1240 * up), (1, 1040 if not go else 1450)), ((0, 2100), (1, 3000)), 0.5, rng=rng, grain=0.12, scoop=4, drop=0 if go else 3)
    both = {0: ((at, -2, low), (at + 0.12, -1, high)), 1: ((at, -1, low), (at + 0.015, -4, high)), 2: ((at, -2, high), (at + 0.13, -1, low))}[k]
    parts = [(0, -3, creak), *both]
    if go:
        parts.append((at + 0.24, 0, syllable('throat', 0.14, ((0, 1330), (1, 1630)), ((0, 2400), (1, 3400)), 0.2, rng=rng, grain=0.12, scoop=4)))
        parts.append((at + 0.24, -2, syllable('kit3', 0.14, ((0, 800), (1, 980)), ((0, 1600), (1, 2300)), 0.4, grain=0.3, rng=rng, colour=6, scoop=4)))
        return say(at + 0.40, *parts)
    return say(at + 0.33, *parts)


def mouse_king(k, go):
    """Deep for a mouse, slow, sure of itself, with a tremble of majesty: squeaks at half and a quarter of their speed, driven until they
    are rich."""
    rng = _rng('king', k, go)
    if go:
        words = (((0.0, 0.14, 520, 560, 550), (0.165, 0.34, 610, 800, 780)), ((0.0, 0.11, 540, 560, 560), (0.13, 0.11, 600, 630, 630), (0.26, 0.30, 680, 830, 790)), ((0.0, 0.42, 490, 680, 830),))[k]
    else:
        words = (((0.0, 0.16, 520, 560, 540), (0.19, 0.36, 640, 670, 490)), ((0.0, 0.46, 500, 650, 480),), ((0.0, 0.12, 580, 590, 570), (0.145, 0.12, 540, 550, 530), (0.29, 0.30, 630, 640, 460)))[k]
    parts = [(0, -12, lip(650, rng, 0.03))]
    for j, (at, long, a, b, c) in enumerate(words):
        last = j == len(words) - 1
        curve = ((0, a), (0.35, b), (1, c))
        x = syllable(('sigh', 'rat', 'throat3')[(j + k) % 3], long, curve, ((0, 1150), (0.35, 1900), (1, 1300 if not go else 2300)), 0.05, 0.010, 0.30, 1.6, rng, 9, 0.28 if long > 0.2 else 0, 7.0,
                     3, 0 if go and last else 2)
        # a chest under it: the octave below, softly
        n = len(x)
        t = np.arange(n) / SR
        deep = np.sin(TAU * np.cumsum(s.line(n, *((u * long, f / 2) for u, f in curve), bent=True)) / SR) * ease(t / 0.02) * ease((long - t) / (0.4 * long))
        parts += [(at, 0 if last else -2, eq(x, ('lowshelf', 750, 0.7, -5), ('low', 4800, 0.7))), (at, -16, deep)]
    return say(words[-1][0] + words[-1][1] + 0.03, *parts)
