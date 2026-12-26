"""The boat, the pier and the hut: oars, planks, wet fish, brass and paper."""
import numpy as np

import sound as s
from sound import SR, TAU, count, db, ease, eq, fall
from things import air, bell, body, bottle, bubbles, cut, drop, grain, knock, mixed, pearls, shaped, spaced

OARS = ((316580, 0.055, 1.00), (316593, 0.070, 0.95), (316582, 0.170, 1.04), (316589, 0.120, 0.96), (316596, 0.060, 0.92))
LOCKS = ((264154, 0.055, 0.60), (264156, 0.100, 0.66), (264163, 0.070, 0.74), (264156, 0.260, 0.58), (264154, 0.120, 0.68))


def stroke(v):
    """Both oars: they knock in their locks, the locks creak, the blades take the water and let it go."""
    rng = np.random.default_rng(300 + v)
    number, at, speed = LOCKS[v]
    seat = mixed(0.10, (cut(103998, (0.10, 0.45, 0.80, 1.15, 1.47)[v], 0.09, 0.62, ('low', 1500), dies=0.10), 0, 0), (cut(103998, (0.80, 1.15, 0.10, 0.45, 0.80)[v], 0.07, 0.70, ('low', 1500), dies=0.08), 0.021 + 0.004 * v, -5))
    creak = cut(number, at, 0.30, speed, ('high', 260), ('peak', 700, 0.8, 4), ('low', 2600), ('low', 4000), seek=0, attack=0.05, tail=0.5)
    number, at, speed = OARS[v]
    water = cut(number, at, 0.66, speed, ('high', 170), ('low', 5200, 0.6), seek=0, attack=0.03, tail=0.5)
    drips = bubbles(0.30, rng, 6, 700, 1900, ((0, 0.4), (0.4, 1), (1, 0.3)))
    water = bottle(spaced(mixed(0.75, (water, 0.055, 0), (drips, 0.42, -15)), 1.0), -14)
    return mixed(1.0, (seat, 0, -7), (creak, 0.015, -10.5), (water, 0, 0))


def bump(v):
    """The boat knocks against rock or pier. The game plays it a fifth lower and up to a third as loud."""
    rng = np.random.default_rng(310 + v)
    hull = cut(336487, 0.030, 0.42, (1.30, 1.42, 1.22)[v], ('high', 45), ('low', 1400), dies=0.55)
    hit = cut(*((103998, 0.45), (349268, 0.30), (103998, 1.15))[v], 0.16, (0.58, 0.72, 0.50)[v], ('low', 2600), dies=0.18)
    ribs = knock(0.18, (212, 236, 196)[v], rng, 0.15)
    rub = cut(400653, 0.36, 0.14, 0.8, ('high', 300), ('low', 3500), dies=0.14)
    slap = cut(406664, 0.655, 0.30, 0.8, ('high', 150), ('low', 3000), dies=0.35)
    return bottle(spaced(mixed(0.45, (hull, 0, 0), (hit, 0, -2), (ribs, 0, -2), (rub, 0.02, -13), (slap, 0.06, -12)), 0.85), -14)


def splash(v):
    """A large splash beside the boat."""
    rng = np.random.default_rng(320 + v)
    number, at, speed, low = ((9508, 0.180, 1.0, -9), (212143, 0.004, 1.05, -9), (195877, 12.135, 0.95, -9), (391969, 2.205, 0.72, -2))[v]
    water = cut(number, at, 0.95, speed, ('high', 60), ('peak', 300, 0.7, -2), ('highshelf', 6000, 0.7, -3), dies=1.4, tail=0.5, seek=0.02)
    deep = cut(361030, 0.004, 0.40, 0.75, ('low', 700), dies=0.5)
    rain = bubbles(0.8, rng, 26, 500, 2600, ((0, 0), (0.4, 1), (1, 0.3)))
    return bottle(spaced(mixed(1.0, (water, 0, 0), (deep, 0.004, low), (rain, 0.25, -17)), 1.45), -12)


def leaps(v):
    """A fish jumps: the water tears, and what hangs on it drips."""
    rng = np.random.default_rng(330 + v)
    number, at = ((406665, 0.562), (406668, 0.640), (406667, 0.242))[v]
    tear = cut(number, at, 0.42, (1.0, 1.08, 1.15)[v], ('high', 200), ('highshelf', 4000, 0.7, -3), dies=0.6, still=True, seek=0.02)
    up = air(0.26, ((0, 600), (1, 2600)), rng, 1.0, ((0, 0.2), (0.2, 1), (1, 0)))
    drips = bubbles(0.42, rng, 9, 900, 3200, ((0, 0.2), (0.35, 1), (1, 0.5)))
    return bottle(spaced(mixed(0.6, (tear, 0, 0), (up, 0, -9), (drop(0.1, 520, 0.08, 0.14), 0, -8), (drips, 0.10, -14)), 0.95), -12)


def falls(v):
    """And falls back in: a slap, a hole in the water that closes, drops."""
    rng = np.random.default_rng(340 + v)
    at, speed = ((3.480, 0.86), (5.690, 0.80), (4.655, 0.92))[v]
    slap = cut(361030, 0.004, 0.24, (1.15, 1.05, 1.25)[v], ('high', 80), ('low', 5000), dies=0.28)
    water = cut(391969, at, 0.55, speed, ('high', 200), ('highshelf', 4500, 0.7, -7), dies=0.9, seek=0.02)
    hole = drop(0.22, (210, 185, 235)[v], 0.20, 0.06)
    after = bubbles(0.45, rng, 12, 350, 1500, ((0, 1), (1, 0.2)))
    return bottle(spaced(mixed(0.65, (slap, 0, 0), (water, 0, -3), (hole, 0.055, -6), (after, 0.12, -13)), 1.05), -12)


SLAPS = ((166963, 0.020, 1.0), (166971, 0.040, 1.12), (166972, 0.022, 0.94), (166975, 0.045, 1.06), (326954, 0.842, 0.90), (166985, 0.030, 1.0))


def flops(v):
    """A wet fish flops on planks."""
    rng = np.random.default_rng(350 + v)
    number, at, speed = SLAPS[v]
    skin = cut(number, at, 0.17, speed, ('high', 180), ('low', 6000), dies=0.22, still=number != 326954, seek=0.02)
    plank = cut(369638, (0.42, 0.72, 1.40, 0.42, 1.40, 0.72)[v], 0.16, 1.25 + 0.06 * (v % 3), ('high', 70), ('low', 1200), dies=0.17, seek=0.03)
    knocks = knock(0.10, (290, 330, 260, 310, 275, 345)[v], rng, 0.07)
    return mixed(0.26, (skin, 0, 0), (plank, 0, -3), (knocks, 0, -11))


def wade(v):
    """A step on wet planks."""
    rng = np.random.default_rng(360 + v)
    plank = cut(275252, (0.795, 1.350, 2.090, 2.715)[v], 0.24, (1.30, 1.22, 1.38, 1.26)[v], ('high', 70), ('low', 1600), dies=0.30, still=True, seek=0.02)
    sole = cut(249911, (1.408, 3.170, 3.925, 5.265)[v], 0.09, 1.0, ('high', 300), ('low', 6500), dies=0.12, still=True, seek=0.02)
    lift = cut(249911, 4.690, 0.07, 1.1 + 0.05 * v, ('high', 400), ('low', 4000), dies=0.10, still=True, seek=0)
    return bottle(spaced(mixed(0.26, (plank, 0, 0), (sole, 0, -5), (lift, 0.12, -14)), 0.45), -17)


def inks(v):
    """The squid squirts: a wet squeeze, a jet, and the drops of it."""
    rng = np.random.default_rng(370 + v)
    squeeze = cut(148972, 0.190, 0.20, (0.85, 1.0)[v], ('high', 150), ('low', 4500), dies=0.28, still=True, seek=0.03)
    jet = air(0.46, ((0, 700), (0.15, 2300 - 300 * v), (0.6, 1500), (1, 600)), rng, 0.9, ((0, 0), (0.10, 1), (0.55, 0.7), (1, 0)))
    n = len(jet)
    jet = jet * (0.75 + 0.25 * np.interp(np.arange(n), np.arange(0, n + 700, 700), rng.uniform(-1, 1, n // 700 + 2)))
    splat = cut(402402, 0.050, 0.34, (0.9, 0.8)[v], ('high', 200), ('low', 5000), dies=0.5, still=True, seek=0.02)
    wet = bubbles(0.45, rng, 16, 300, 1300, ((0, 0.6), (0.5, 1), (1, 0.2)))
    return bottle(spaced(mixed(0.62, (squeeze, 0, 0), (jet, 0.02, -4), (splat, 0.20, -4), (wet, 0.10, -9)), 0.95), -13)


# ---- the hut

# a dish of brass, as (times its note, dB, seconds)
DISH = ((1, 0, 0.42), (1.012, -4, 0.38), (2.31, -5, 0.30), (2.36, -9, 0.28), (3.87, -9, 0.20), (5.61, -13, 0.14), (7.4, -17, 0.10))


def weighed(v):
    """A fish on the scales: it flops into the dish, the needle swings and comes to rest, pearls roll on brass."""
    rng = np.random.default_rng(380 + v)
    fish = cut(*((166963, 0.020), (166971, 0.040))[v], 0.16, 0.95, ('high', 150), ('low', 4500), dies=0.20, still=True, seek=0.02)
    hz = (587.33, 659.26)[v]
    dish = body(0.55, hz, DISH, 0.0004, rng.uniform(0, 1, len(DISH)))
    n = count(0.72)
    t = np.arange(n) / SR
    # the spring: its note goes up and down with the needle, less and less
    swing = np.cos(TAU * 6.2 * t) * np.exp(-t * 4.2)
    note = 196 * 2 ** ((2.6 * swing) / 12)
    spring = np.sin(TAU * np.cumsum(note) / SR) + 0.4 * np.sin(TAU * np.cumsum(note * 2.76) / SR) + 0.16 * np.sin(TAU * np.cumsum(note * 5.4) / SR)
    spring = s.level(eq(spring, ('high', 180)) * np.exp(-t * 4.5) * (0.6 + 0.4 * np.abs(swing)) * ease(t / 0.008) * ease((n - np.arange(n)) / SR / 0.15))
    # each time it turns back it ticks
    ticks = np.zeros(n)
    for k in range(8):
        s.lay(ticks, knock(0.03, 1900 + 60 * k, rng, 0.02), count((k + 0.5) / 12.4), 0.86 ** k)
    rolls = pearls(0.72, rng, 13, lambda u: 0.62 * u ** 0.72, 3300, 0.045)
    # what rolls makes the dish sing
    singing = s.convolve(np.pad(rolls, (0, count(0.2))), body(0.3, hz * 2.31, ((1, 0, 0.22), (1.67, -4, 0.16), (2.43, -8, 0.10)), 0.0005))
    return s.fade(mixed(1.25, (fish, 0, 0), (dish, 0, -8), (spring, 0.03, -11), (ticks, 0.03, -14), (rolls, 0.46, -10), (s.level(singing), 0.46, -14)), 0, 0.15)


def bought(v):
    """Pearls pushed over the counter, and the brass bell on it."""
    rng = np.random.default_rng(390 + v)
    many = (9, 11)[v]
    # they roll in a heap and rattle on the wood
    rolls = pearls(0.42, rng, many * 3, lambda u: 0.36 * u, 2000, 0.020, 0.35)
    wood = np.zeros(count(0.44))
    for k in range(many):
        s.lay(wood, knock(0.05, rng.uniform(700, 1150), rng, 0.025), count(0.36 * (k + rng.uniform(0, 0.8)) / many), rng.uniform(0.3, 1))
    slide = air(0.40, ((0, 900), (1, 1500)), rng, 0.8, ((0, 0), (0.2, 1), (0.8, 0.8), (1, 0)))
    # the bell of a counter, brought to E and to D
    ring = cut(221515, 0.270, 0.62, float(s.midi_hz((100, 98)[v])) / HOTEL, ('high', 500), ('low', 4000, 0.6), ('low', 5000), dies=1.1, tail=0.4, seek=0.02)
    return mixed(0.98, (eq(rolls, ('low', 6500)), 0, -4), (s.level(wood), 0, -4), (slide, 0, -15), (ring, 0.36, -3), (knock(0.05, 520, rng, 0.04), 0.36, -12))


# the strongest tone of recording 221515, measured
HOTEL = 3620.9


def page(v):
    """A page of the album is turned: heavy old paper."""
    at, speed = ((5.215, 1.0), (7.150, 1.06), (3.460, 1.10))[v]
    x = cut(112579, at, 0.36, speed, ('high', 260), ('highshelf', 4500, 0.7, -4), ('low', 9000), seek=0, attack=0.006, tail=0.45)
    # its crackles are rounded: it is heard often
    x = s.press(s.level(x), -22, 3.5, 0.0008, 0.05)
    rng = np.random.default_rng(400 + v)
    sweep = air(0.30, ((0, 900), (0.5, 2600), (1, 1300)), rng, 0.8, ((0, 0), (0.45, 1), (1, 0)))
    return mixed(0.37, (s.level(x), 0, 0), (sweep, 0.02, -13))


def clicks(v):
    """A small wooden button."""
    rng = np.random.default_rng(410 + v)
    wood = cut(399012, (0.3262, 1.0298)[v], 0.055, (1.15, 1.25)[v], ('high', 300), ('low', 2600, 0.6), ('low', 5000), dies=0.06, seek=0)
    return eq(mixed(0.062, (knock(0.055, (760, 860)[v], rng, 0.034), 0, 0), (wood, 0, -4)), ('high', 160))
