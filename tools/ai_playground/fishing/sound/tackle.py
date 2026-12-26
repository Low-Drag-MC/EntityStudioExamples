"""Rod, reel, line and lure: what is in one's hands, dry and near, and what the water at the other end says to it."""
import numpy as np

import players as p
import sound as s
from sound import SR, TAU, count, db, ease, eq, fall
from things import air, bell, body, bottle, bubbles, cut, drop, grain, knock, mixed, shaped, spaced

# one tooth of a wooden ratchet, and one of a watch that is wound up
TEETH = (0.0172, 0.1676, 0.3262, 0.4861, 0.6390, 0.8268, 1.0298)
TICKS = (0.2805, 0.3150, 0.3491, 0.3982, 0.4441, 0.4841, 0.5200, 0.5494, 0.5895)


def tooth(k, dull=6500):
    """One click of the reel: wood with a little brass on it."""
    wood = cut(399012, TEETH[k % 7], 0.055, 1.12, ('high', 260), ('low', dull), dies=0.09, seek=0)
    brass = cut(353108, TICKS[k % 9], 0.030, 0.62, ('high', 1300), ('low', dull), ('low', 1.3 * dull), dies=0.05, seek=0)
    return mixed(0.055, (wood, 0, 0), (brass, 0, -13))


def sung_line(seconds, points, rng, shape, rough=0.35):
    """Line that runs over the spool: teeth so quick that they are a note, and the hiss of the line itself. `points` are (share, teeth a second)."""
    n = count(seconds)
    rate = np.exp(shaped(n, [(u, np.log(hz)) for u, hz in points])) * (1 + 0.03 * np.interp(np.arange(n), np.arange(0, n + 800, 800), rng.normal(size=n // 800 + 2)))
    turn = np.cumsum(rate) / SR
    x = np.zeros(n)
    grains = [grain(0.010, hz, rng, 2.2) for hz in (2300, 2900, 3500, 2600, 3100)]
    for k, at in enumerate(np.searchsorted(turn, np.arange(1, int(turn[-1])))):
        s.lay(x, grains[k % 5], at, rng.uniform(1 - rough, 1))
    hiss = s.sweep(rng.normal(size=n), 28 * rate + 900, 1.3)
    x = s.level(x) + 0.30 * s.level(hiss) + 0.10 * np.sin(TAU * 8 * turn)
    return s.level(x * shaped(n, shape))


# ---- casting

WHIPS = ((59992, 0.095, 1.05), (60002, 0.085, 1.12), (59995, 0.050, 0.98))


def cast(v):
    """The rod whips and the line sings off the reel."""
    rng = np.random.default_rng(100 + v)
    number, at, speed = WHIPS[v]
    whip = cut(number, at, 0.40, speed, ('high', 170), ('peak', 900, 0.8, 2), ('highshelf', 4000, 0.7, 5), seek=0, attack=0.002, dies=0.55)
    wood = cut(103998, (0.10, 0.45, 0.80)[v], 0.12, 1.5, ('high', 200), ('low', 3000), dies=0.12)
    line = sung_line(0.52, ((0, 190), (0.25, 165), (1, 62 + 5 * v)), rng, ((0, 0), (0.10, 1), (0.45, 0.55), (1, 0)))
    return mixed(0.62, (wood, 0, -14), (whip, 0, 0), (line, 0.085, -8.5))


STONES = ((50623, 4.292, 0.92), (50623, 5.462, 0.88), (50623, 7.276, 0.95), (50623, 8.752, 0.90))


def plop(v):
    """A small thing falls into calm water."""
    rng = np.random.default_rng(110 + v)
    number, at, speed = STONES[v]
    stone = cut(number, at, 0.34, speed, ('high', 180), ('low', 7000), dies=0.42, still=True, seek=0.02)
    low = drop(0.12, (300, 340, 280, 320)[v], 0.10, 0.05)
    drips = bubbles(0.22, rng, 3, 900, 2200, ((0, 0.3), (1, 1)))
    return bottle(spaced(mixed(0.36, (stone, 0, 0), (low, 0.002, -12), (drips, 0.13, -20)), 0.62), -13)


# ---- a fish

def nibble(v):
    """Something plucks at the line: a tick in the rod, and a drop."""
    rng = np.random.default_rng(120 + v)
    tick = cut(399012, TEETH[(1, 3, 4, 6)[v]], 0.030, (1.9, 2.1, 1.75, 2.0)[v], ('high', 700), ('low', 7500), dies=0.035, seek=0)
    wood = knock(0.05, (820, 910, 760, 870)[v], rng, 0.030)
    at, speed = ((3.240, 1.20), (5.572, 1.05), (3.240, 1.05), (5.572, 1.22))[v]
    wet = mixed(0.13, (cut(386440, at, 0.12, speed, ('high', 300), still=True, dies=0.13, seek=0.02), 0, 0), (drop(0.10, (1250, 1480, 1130, 1360)[v], 0.05, 0.085), 0.001, -9))
    return mixed(0.21, (tick, 0, -3), (wood, 0, -7), (wet, (0.062, 0.050, 0.070, 0.056)[v], -4)) if v % 2 == 0 else \
        mixed(0.21, (tick, 0, -3), (wood, 0, -7), (tick, 0.045, -9), (wet, (0, 0.082, 0, 0.090)[v], -5))


def bite(v):
    """The rod dips: a thump in its wood, the line zips off, and the bell on its tip."""
    rng = np.random.default_rng(130 + v)
    thump = mixed(0.22, (cut(103998, (0.10, 1.15, 1.47)[v], 0.20, 0.72, ('low', 2200), dies=0.20), 0, 0),
                  (body(0.20, (118, 124, 112)[v], ((1, 0, 0.17), (1.9, -7, 0.10))), 0, -3))
    zip_ = sung_line((0.24, 0.30, 0.20)[v], ((0, 90), (0.5, (210, 180, 240)[v]), (1, (260, 150, 300)[v])), rng, ((0, 0.2), ((0.35, 0.2, 0.5)[v], 1), (0.8, 0.8), (1, 0)))
    wet = cut(50623, (5.462, 8.752, 4.292)[v], 0.22, (1.05, 0.95, 1.12)[v], ('high', 250), still=True, dies=0.25, seek=0.02)
    # the bell is shaken: always the same bell, but not always the same way
    again, more, gain = ((0.085, 0.175, -5), (0.120, 0.215, -3), (0.065, 0.150, -7))[v]
    ring = mixed(0.52, (bell(0.50, 93, 0.75, 2), 0, 0), (bell(0.40, 93, 0.55, 0), again, gain), (bell(0.30, 93, 0.45, -2), more, gain - 5))
    return s.fade(mixed(0.54, (thump, 0, 0), (zip_, 0.018, -9), (ring, 0.022, -9), (wet, 0.03, -11)), 0, 0.12)


def scared(v):
    """It darts off: one beat of a tail, and it is gone."""
    rng = np.random.default_rng(140 + v)
    swish = cut(*((316571, 0.285) if v == 0 else (316572, 0.185)), 0.36, 1.25, ('high', 220), dies=0.45)
    rush = air(0.34, ((0, 500), (0.25, 1500), (1, 420)), rng, 1.1, ((0, 0), (0.16, 1), (1, 0)))
    tail = bubbles(0.30, rng, 9, 500, 1900, ((0, 1), (1, 0.1)))
    flick = drop(0.09, 420, 0.07, 0.10)
    return bottle(spaced(mixed(0.42, (swish, 0, 0), (rush, 0, -5), (flick, 0, -7), (tail, 0.07, -13)), 0.66), -13)


def spat(v):
    """It spits the lure out, and doesn't hide what it thinks of it."""
    rng = np.random.default_rng(150 + v)
    n = count(0.21)
    t = np.arange(n) / SR
    # lips under water: pulses that slow down, through a small mouth that opens and shuts
    rate = shaped(n, ((0, 74 + 8 * v), (0.4, 92 + 8 * v), (1, 48)))
    turn = np.cumsum(rate) / SR
    pulse = np.maximum(0, np.sin(TAU * turn)) ** 5 * (1 + 0.25 * np.sin(TAU * turn / 2))
    x = pulse * (0.6 + 0.4 * rng.normal(size=n)) + 0.5 * np.gradient(pulse) * 40
    mouth = s.sweep(x, shaped(n, ((0, 380), (0.3, 780 + 60 * v), (1, 300))), 2.2) + 0.5 * s.sweep(x, shaped(n, ((0, 1100), (0.3, 1700), (1, 900))), 3)
    lips = s.level(eq(mouth, ('low', 2600), ('high', 90))) * shaped(n, ((0, 0), (0.08, 1), (0.7, 0.8), (1, 0)))
    pop = drop(0.10, (430, 380)[v], 0.09, 0.13)
    gulp = drop(0.13, (260, 230)[v], 0.12, 0.10)
    after = bubbles(0.16, rng, 5, 420, 1300)
    return bottle(spaced(mixed(0.40, (pop, 0, -2), (lips, 0.022, 0), (gulp, 0.235, -5), (after, 0.25, -11)), 0.62), -13)


def hooked(v):
    """The hook sits: the line twangs, the water breaks."""
    rng = np.random.default_rng(160 + v)
    # an elastic band and a plucked string, brought to D and A
    band = cut(173048, 0.115, 0.42, 2 ** ((62 - 57.0) / 12) * (1, 1.03, 0.97)[v], ('high', 140), ('low', 4200), dies=0.45)
    string = p.shot(0.5, p.play, _band().guitar, [(0, 'D3', 0.35, 0.95), (0.004, 'A3', 0.30, 0.6)], 5 + v, dies=0.55, bright=5, attack=0.0003).mean(1)
    string = string[s.onset(string, 0.05):]
    whip = cut(394878, 0.115, 0.10, 1.2, ('high', 500), seek=0)
    water = cut(*((391969, 2.200), (391969, 3.480), (391969, 4.655))[v], 0.55, 0.92, ('high', 160), ('low', 5500, 0.6), dies=0.65)
    wood = cut(103998, 0.80, 0.10, 0.9, ('low', 2500), dies=0.10)
    wet = bottle(spaced(mixed(0.6, (water, 0, 0)), 0.85), -13)
    return mixed(0.85, (wood, 0, -5), (band, 0, -8), (s.level(string), 0, -4), (whip, 0.004, -10), (wet, 0.055, -3), (bell(0.3, 93, 0.35), 0.01, -21))


_BAND = []


def _band():
    if not _BAND:
        _BAND.append(p.Band())
    return _BAND[0]


# ---- loops of the reel

def reel_loop():
    """The crank goes round once in 1.25 s and lifts fifteen teeth; the hand is stronger on one side of the turn than on the other."""
    n = count(1.25)
    rng = np.random.default_rng(170)
    x = np.zeros(n)
    for k in range(15):
        at = k * n / 15 + rng.normal(0, 0.0016) * SR
        s.ring_lay(x, tooth(k, 4600), at, 0.82 + 0.16 * np.sin(TAU * k / 15) + rng.uniform(-0.05, 0.05))
    # oil, brass and wound-up line between the teeth
    round_ = np.arange(n) / n
    whirr = s.ring_eq(s.ring_noise(n, {60: -30, 300: -8, 900: 0, 2500: -4, 6000: -16, 15000: -40}, rng), ('high', 300)) * (0.75 + 0.25 * np.sin(TAU * round_)) * (0.8 + 0.2 * np.sin(TAU * 30 * round_))
    return s.ring_eq(s.level(x) + 0.020 * whirr, ('low', 4400, 0.6), ('low', 8000))


def run_loop():
    """The fish takes line against the brake: 64 teeth a second, felt more than counted, and the brake's soft scream above them."""
    seconds, rate = 1.5, 64
    n = count(seconds)
    rng = np.random.default_rng(180)
    teeth = int(seconds * rate)
    x = np.zeros(n)
    for k in range(teeth):
        s.ring_lay(x, tooth(k, 4200)[:count(0.022)] * np.linspace(1, 0, count(0.022)), k * n / teeth + rng.normal(0, 0.0007) * SR, 0.8 + 0.2 * np.sin(TAU * 6 * k / teeth) + rng.uniform(-0.12, 0.12))
    x = s.level(s.ring_eq(x, ('high', 220), ('low', 4500)))
    u = np.arange(n) / n
    # the brake: cork on brass, a rough note that never stands still but comes round with the loop
    wander = 0.018 * np.sin(TAU * 3 * u) + 0.012 * np.sin(TAU * 7 * u + 1) + 0.006 * np.sin(TAU * 19 * u + 2)
    phase = TAU * (round(880 * seconds) * u + np.cumsum(wander - wander.mean()) * 880 / SR)
    rough = 0.75 + 0.25 * np.sin(TAU * teeth * u) + 0.12 * s.ring_eq(s.ring_noise(n, {5: -20, 30: 0, 90: -6, 200: -40}, rng), ('low', 200))
    scream = (np.sin(phase) + 0.45 * np.sin(2 * phase + 0.5) + 0.30 * np.sin(3 * phase + 1.1) + 0.12 * np.sin(4 * phase)) * rough * (0.8 + 0.2 * np.sin(TAU * 6 * u + 0.8))
    hiss = s.ring_eq(s.ring_noise(n, {100: -40, 800: -12, 2200: 0, 5000: -6, 12000: -26}, rng), ('peak', 1760, 5, 8)) * rough
    return x + 0.14 * scream + 0.040 * hiss


def strain_loop():
    """The line near its end. Fibres slip one by one, two strings of it hum almost the same note, and something in it shivers."""
    seconds = 2.8
    n = count(seconds)
    rng = np.random.default_rng(190)
    t = np.arange(n) / SR
    whole = lambda hz: round(hz * seconds) / seconds
    hum = np.zeros(n)
    for hz, gain in ((329.63, 0), (349.0, -4), (659.0, -9), (698.5, -13), (988.9, -13), (1320, -17), (1760, -22), (164.8, -10)):
        hum += db(gain) * np.sin(TAU * whole(hz) * t + 0.35 * np.sin(TAU * whole(5.4) * t + hz) + rng.uniform(0, 6))
    hum *= 0.62 + 0.24 * np.sin(TAU * whole(7.2) * t) + 0.14 * np.sin(TAU * whole(0.72) * t + 2)
    x = 0.16 * s.level(hum)
    # creaks: the slips of a rope come quicker and quicker, then it holds again
    slips = [grain(0.016, hz, rng, 4) for hz in (900, 1250, 1600, 1050, 2100)]
    for start, long, first, last, loud in ((0.05, 0.62, 26, 74, 0.9), (0.86, 0.34, 60, 34, 0.55), (1.32, 0.80, 22, 92, 1.0), (2.30, 0.40, 70, 38, 0.6)):
        at = start
        while at < start + long:
            u = (at - start) / long
            s.ring_lay(x, slips[int(rng.integers(5))], count(at), loud * 0.8 * np.sin(np.pi * (0.12 + 0.8 * u)) * rng.uniform(0.5, 1))
            at += 1 / (first * (last / first) ** u) * rng.uniform(0.85, 1.15)
    # and the wood of the rod under it
    for at, number, begin, speed, gain in ((0.10, 264156, 0.10, 0.62, -9), (1.40, 264154, 0.06, 0.55, -7), (2.02, 264163, 0.10, 0.80, -13)):
        s.ring_lay(x, cut(number, begin, 0.62, speed, ('high', 160), ('low', 5200), seek=0, attack=0.03, tail=0.4), count(at), db(gain))
    return s.ring_eq(x, ('high', 110), ('peak', 1500, 0.8, 2.5), ('low', 7500))


def snaps(v):
    """It breaks: a crack, and the loose end whirls away while the spool runs out."""
    rng = np.random.default_rng(200 + v)
    crack = mixed(0.14, (cut(*((394178, 0.145) if v == 0 else (394185, 0.245)), 0.13, 1.35, ('high', 200), dies=0.13), 0, 0), (cut(82801, 0.905, 0.09, 1.5, ('high', 300), dies=0.09), 0, -4), (grain(0.012, 3400, rng), 0, -5))
    crack = eq(crack, ('highshelf', 5000, 0.7, -5))
    twang = cut(173052, 0.195, 0.42, 1.65 + 0.1 * v, ('high', 250), ('low', 6000), dies=0.40)
    n = count(0.62)
    u = np.linspace(0, 1, n)
    # the end of the line goes round and round, slower and slower
    turns = np.cumsum(np.exp(shaped(n, ((0, np.log(30 - 2 * v)), (1, np.log(9)))))) / SR
    whirl = s.sweep(rng.normal(size=n), 1500 + 900 * np.sin(TAU * turns) + 700 * (1 - u), 1.6) * (0.35 + 0.65 * np.maximum(0, np.sin(TAU * turns)) ** 1.5) * shaped(n, ((0, 0), (0.08, 1), (1, 0)))
    spool = sung_line(0.60, ((0, 150), (1, 24)), rng, ((0, 0), (0.05, 1), (0.6, 0.45), (1, 0)))
    wet = bubbles(0.2, rng, 4, 600, 1600)
    return s.fade(mixed(0.74, (crack, 0, 0), (twang, 0.004, -9), (s.level(whirl), 0.03, -7), (spool, 0.03, -12), (wet, 0.30, -22)), 0, 0.10)


def lure(v):
    """Another lure on the hook: the box, the little ring, a tug at the line."""
    rng = np.random.default_rng(210 + v)
    box = knock(0.07, (640, 560)[v], rng, 0.05)
    ring = bell(0.16, (95, 98)[v], 0.16, 3)
    snap = mixed(0.05, (grain(0.008, 3400, rng), 0, 0), (cut(353108, TICKS[3 + v], 0.03, 0.9, ('high', 1500), dies=0.04, seek=0), 0, -2))
    tug = sung_line(0.07, ((0, 160), (1, 110)), rng, ((0, 0), (0.3, 1), (1, 0)))
    return s.fade(mixed(0.31, (box, 0, -4), (ring, 0.055, -13), (tug, 0.095, -10), (ring, 0.150, -10), (snap, 0.165 + 0.012 * v, 0)), 0, 0.04)
