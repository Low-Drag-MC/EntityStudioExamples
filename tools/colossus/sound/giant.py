"""The giant: its feet, fists and stones, its voice and its breath. All in one channel, since the game sets them in the world.

Each sound begins at its blow, or at the first thing that is heard; which moment of which clip that is stands in Looks.java.
"""
import numpy as np
from scipy.ndimage import median_filter

import earth as e
import sound as s
from earth import after, bank, blow, clip, cluster, falling, grind, piece, rubble, thick, valley
from sound import SR, TAU, count, eq, lay, line

RUBS = 'vsco/Percussion/bassdrum_rub'


def thumps(n, rng, at=0.0, size=1.0, hard=0.5):
    """The recorded body of a great impact: somebody thrown to the ground, a door of a cellar, a fist on a wall, all slowed."""
    out = np.zeros(n)
    body = piece(389665, 0.475, 1.2, 0.62 / size ** 0.3 * rng.uniform(0.93, 1.07), ('high', 28), ends=(0.002, 0.2))
    hollow = piece(336487, 0.0, 0.9, 0.80 / size ** 0.3 * rng.uniform(0.93, 1.07), ('high', 28), ends=(0.001, 0.3))
    wall = piece((369075, 369095, 369079)[rng.integers(3)], 0.0, 1.6, 0.66 / size ** 0.3, ('high', 30), ends=(0.001, 0.4))
    for x, gain in ((body, 0.8), (hollow, 0.7), (wall, 0.35 + 0.6 * hard)):
        lay(out, x[s.onset(x, 0.1):], count(at), gain)
    return out


# ---- walking and falling

def step(k):
    """A foot of many stones comes down on turf: the heel, the rest of the foot, and what trickles off it."""
    n, rng = count((1.9, 2.05, 1.8, 2.15)[k]), np.random.default_rng(100 + k)
    out = 0.95 * blow(n, 0, (52, 47, 56, 49)[k], 0.42, rng, 0.8) + 0.9 * thumps(n, rng, 0, 1.0, 0.3)
    second = (0.12, 0.095, 0.14, 0.11)[k]
    out += 0.5 * blow(n, second, (66, 61, 70, 58)[k], 0.24, rng, 0.4) + 0.4 * thumps(n, rng, second, 0.7, 0.1)
    rows = cluster(rng, 0.0, 6, 'clod', 0.55, 0.05, 0.7, 2600) + cluster(rng, second, 5, 'clod', 0.6, 0.05, 0.5, 2600)
    rows += cluster(rng, 0.004, 4, 'stone', 0.5, 0.03, 0.5, 3000) + cluster(rng, second, 3, 'stone', 0.55, 0.03, 0.4, 3000)
    out = after(thick(out + falling(n, rows, rng), 1.5), (0, 0), (0.16, 0), (0.5, -9), (1.1, -24), (2.2, -40))
    grass = piece(362249, (2.05, 3.0, 3.8, 5.1)[k], (2.7, 3.6, 4.4, 5.8)[k], 0.7, ('high', 500), ('low', 6000), clean=1.6)
    lay(out, grass, count(0.01), 0.10)
    rows = rubble(rng, 0.20, 1.3, 11, ('pebble', 'pebble', 'stone', 'clod'), (0.45, 1.0), 0.20, 1.5, (1800, 6500))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.13), 0.0003, 0.5), -16.0, top=-2.5, shave=4)


def stomp(k):
    """The same with all its weight. The turf tears, and a wave of soil runs outwards for as long as the ring in the game."""
    n, rng = count(3.0), np.random.default_rng(120 + k)
    out = 1.15 * blow(n, 0, (43, 46)[k], 0.75, rng, 1.0, 0.35) + 1.2 * thumps(n, rng, 0, 1.4, 0.9)
    lay(out, piece(147584, 0.0, 3.0, (1.05, 1.18)[k], ('high', 26), ends=(0.004, 0.8)), 0, 0.5)
    lay(out, piece((132929, 186951)[k], 0.0, 1.3, (0.9, 1.0)[k], ('high', 60), ends=(0.0005, 0.6)), 0, 0.6)
    rows = cluster(rng, 0.0, 10, 'stone', 0.48, 0.03, 0.9, 4600) + cluster(rng, 0.0, 9, 'clod', 0.5, 0.05, 0.7, 3000)
    rows += cluster(rng, 0.03, 4, 'snap', 0.5, 0.05, 0.6, 5000)
    out = after(thick(out + falling(n, rows, rng), 1.9, -20, 3.5, 0.14), (0, 0), (0.07, 0), (0.25, -4), (0.6, -10), (1.3, -20), (3, -42))
    # soil that runs away: less and less, further and further
    rows = [(0.10 + 1.15 * u, ('clod', 'clod', 'pebble')[rng.integers(3)], rng.uniform(0.5, 1.0),
             0.30 * (1 - 0.8 * u) * rng.uniform(0.25, 1), 4200 * (1 - 0.65 * u)) for u in rng.uniform(size=60)]
    rows += rubble(rng, 0.5, 2.0, 18, ('pebble', 'clod', 'stone'), (0.42, 1.0), 0.20, 1.3, (1500, 6000))
    slide = piece('nri-AvalancheDENA', 3.0, 5.6, 0.95, ('high', 90), ('low', 3000))
    out += falling(n, rows, rng)
    lay(out, slide * line(len(slide), (0, 0), (0.12, 1), (0.8, 0.45), (1.9, 0)), count(0.05), 0.20)
    return s.master(s.fade(valley(out, 0.20, 12, 2.1), 0.0003, 0.8), -12.0, top=-1.6, shave=4)


def knee(k):
    """A knee comes down: as heavy, but on more earth than stone."""
    n, rng = count(2.0), np.random.default_rng(140 + k)
    out = 1.1 * blow(n, 0, (48, 44)[k], 0.6, rng, 0.8, 0.35) + 1.1 * thumps(n, rng, 0, 1.3, 0.2)
    lay(out, piece(147584, 0.0, 2.2, (1.2, 1.1)[k], ('high', 26), ends=(0.006, 0.8)), 0, 0.4)
    rows = cluster(rng, 0.0, 12, 'clod', 0.48, 0.06, 0.8, 1800) + cluster(rng, 0.02, 5, 'stone', 0.42, 0.05, 0.5, 1800)
    out = after(thick(eq(out + falling(n, rows, rng), ('highshelf', 1800, 0.7, -3)), 1.6), (0, 0), (0.2, -1), (0.6, -9), (1.2, -22),
                (2, -40))
    rows = rubble(rng, 0.2, 1.4, 14, ('clod', 'clod', 'pebble', 'stone'), (0.42, 0.85), 0.20, 1.5, (900, 3800))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.16), 0.0003, 0.6), -13.0, top=-2.2, shave=4)


# ---- effort

# wood under load, slowed until it is as thick as a trunk: (recording, from, to, speed)
CREAKS = ((159645, 0.60, 1.75, 0.60), (273466, 1.25, 2.35, 0.62), (159645, 4.05, 5.10, 0.50), (107121, 1.40, 2.15, 0.55),
          (273466, 2.95, 4.05, 0.60), (107121, 2.35, 3.20, 0.60), (159645, 5.45, 6.05, 0.46), (379288, 3.05, 4.40, 0.60))


def creak(k, *steps):
    """One creak of a root. It starts, slows down as it takes the weight and ends faster: even ticking would be a machine."""
    name, a, b, speed = CREAKS[k % len(CREAKS)]
    x = clip(name)
    x = e.quiet(x, 1.2)[count(a):count(b)]
    n = int(len(x) / speed)
    u = np.arange(n) / n
    rng = np.random.default_rng(700 + k)
    bent = speed * (1.15 - 0.55 * np.sin(np.pi * u ** 0.8) ** 2 + 0.22 * e.wobble(n, 5, rng))
    x = s.respeed(x, np.maximum(0.2, bent), n) * np.clip(0.6 + 0.8 * e.wobble(n, 13, rng), 0.08, 1.4)
    return s.level(s.fade(eq(x, ('high', 70), ('low', 2200), ('low', 3000), *steps), 0.03, 0.12))


def earth_groans(n, rng, k=0, speed=0.55):
    """A low rub, as of something enormous that shifts under the ground: a finger drawn over the skin of a great drum."""
    x = piece(f'{RUBS}{1 + k % 4}_v1.wav', 0.2, 2.6, speed * rng.uniform(0.95, 1.05), ('high', 30), ('low', 600), ends=(0.15, 0.5))
    return s.fade(lay(np.zeros(n), x, 0), 0, 0.4)


def heave(k):
    """It strains to lift a limb: stones grind on each other, roots creak, something gives."""
    n, rng = count(1.4), np.random.default_rng(160 + k)
    effort = line(n, (0, 0.0), (0.12, 0.45), ((0.62, 0.50, 0.75)[k], 1.0), (1.05, 0.55), (1.4, 0.0))
    out = 0.85 * grind(n, effort, rng, (0.52, 0.46, 0.58)[k], ((5, 12), (4, 10), (6, 15))[k])
    lay(out, creak((0, 1, 2)[k]), count((0.10, 0.02, 0.16)[k]), 0.55)
    lay(out, creak((3, 6, 5)[k]), count((0.55, 0.45, 0.50)[k]), 0.35)
    out += 0.55 * earth_groans(n, rng, k) * effort
    rows = [(t, 'snap', rng.uniform(0.45, 0.65), rng.uniform(0.3, 0.6), 3600) for t in rng.uniform(0.25, 0.95, 3)]
    rows += rubble(rng, 0.35, 0.85, 9, ('pebble', 'stone'), (0.5, 1.0), 0.30, 1.0, (1800, 6000))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.12), 0.03, 0.3), -17.5, top=-3.0, shave=4)


def slam(k):
    """Its fist buries itself in the ground: the crack, the blow, and then what was thrown up comes down again."""
    n, rng = count(3.2), np.random.default_rng(180 + k)
    out = 1.2 * blow(n, 0, (46, 50)[k], 0.6, rng, 1.2, 0.35) + 1.1 * thumps(n, rng, 0, 1.3, 1.0)
    # the ground splits
    lay(out, piece(321143, 0.02, 1.0, (0.55, 0.62)[k], ('high', 70), ends=(0.0005, 0.6)), 0, 0.85)
    lay(out, piece((186951, 132929)[k], 0.0, 1.2, (0.95, 0.85)[k], ('high', 50), ends=(0.0005, 0.6)), 0, 0.6)
    rows = cluster(rng, 0.0, 6, 'snap', 0.5, 0.03, 0.9, 5200) + cluster(rng, 0.0, 9, 'stone', 0.45, 0.03, 0.8, 4200)
    rows += cluster(rng, 0.02, 9, 'clod', 0.5, 0.05, 0.8, 2600)
    out = after(thick(out + falling(n, rows, rng), 2.0, -20, 3.5, 0.13), (0, 0), (0.12, 0), (0.40, -8), (0.9, -19), (2, -40))
    # clods and stones in the air for a second, then a rain of them
    rows = []
    for t in 0.45 + 1.5 * rng.beta(1.6, 2.6, 46):
        kind = ('clod', 'clod', 'clod', 'stone', 'pebble')[rng.integers(5)]
        big = rng.uniform()
        rows.append((t, kind, 0.9 - 0.42 * big, 0.34 * (0.2 + 0.8 * big) * (1 - 0.35 * (t - 0.45)), 1500 + 3500 * (1 - big)))
    rows += rubble(rng, 1.0, 1.7, 12, ('pebble', 'clod'), (0.5, 1.0), 0.16, 1.2, (1500, 6000))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.20, 12, 2.1), 0.0003, 0.8), -11.8, top=-1.8, shave=4)


def wet(name, a, b, speed, *steps):
    return piece(name, a, b, speed, *steps, clean=1.0, ends=(0.02, 0.05))


def pull_free():
    """The fist torn out: wet earth sucks at it, roots snap, clods rain."""
    n, rng = count(1.8), np.random.default_rng(200)
    pull = line(n, (0, 0.05), (0.18, 0.5), (0.42, 1.0), (0.50, 0.25), (0.9, 0.0), (1.8, 0))
    mud = wet(30934, 3.84, 4.26, 0.42, ('high', 60), ('low', 2600))
    suck = np.zeros(n)
    lay(suck, mud, 0, 1.0)
    lay(suck, wet(48248, 2.45, 3.3, 0.55, ('high', 60), ('low', 2200)), 0, 0.6)
    # the hole opens: what is hollow in it rises as the fist comes up
    hollow = s.sweep(suck, line(n, (0, 130), (0.40, 420), (0.52, 700), bent=True), 3.2)
    out = (0.8 * s.level(suck) + 0.9 * s.level(hollow)) * pull ** 0.8
    out += 0.55 * grind(n, np.minimum(1, pull * 1.2), rng, 0.5)
    lay(out, s.fade(creak(1)[:count(0.47)], 0, 0.06), 0, 0.4)
    free = 0.43
    pop = piece('yell-YELLBlackSandPool20150323T11ms01', 14.35, 15.3, 1.25, ('high', 35), ends=(0.002, 0.3))
    lay(out, pop, count(free), 0.8)
    out += 0.6 * blow(n, free, 64, 0.28, rng, -0.35)
    rows = [(t, 'snap', rng.uniform(0.5, 0.75), rng.uniform(0.5, 1.0), 5200) for t in (0.13, 0.24, 0.31, 0.385, 0.43, 0.455)]
    for t in free + 0.12 + 1.0 * rng.beta(1.3, 2.4, 40):
        big = rng.uniform()
        rows.append((t, ('clod', 'clod', 'pebble', 'stone')[rng.integers(4)], 0.95 - 0.4 * big, 0.5 * (0.2 + 0.8 * big) *
                     (1.25 - 0.6 * t), 1500 + 3500 * (1 - big)))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.14), 0.01, 0.4), -15.0, top=-2.5, shave=3)


def rush(n, points, rng, body=0.45, begin=0.0):
    """Air that something large pushes out of its way. `points` are (second, force from 0 to 1)."""
    force = line(n, *points)
    noise = s.ring_noise(n, {20: -6, 60: 0, 200: -3, 800: -12, 3000: -24, 12000: -40}, rng)
    low = s.sweep(noise, 60 + 330 * force ** 1.5, 0.9) + 0.35 * s.sweep(noise, 240 + 900 * force ** 2, 1.1)
    # a real blade and a real branch through the air, so slow that they are a tree
    blade = piece(380488, 2.38, 2.95, 0.40, ('high', 35), ('low', 3000), ends=(0.05, 0.2))
    branch = piece(351416, 5.6, 7.0, 1.25, ('high', 60), ('low', 3500), ends=(0.1, 0.2))
    peak = np.argmax(force)
    out = 0.7 * s.level(low * force ** 1.4)
    for x, gain in ((blade, 0.6), (branch, body)):
        lay(out, x, peak - np.argmax(s.follow(x, 0.02, 0.05)), gain)
    return out * (0.15 + 0.85 * force ** 0.5)


def sweep(k):
    """An arm as thick as a house goes past: it passes a third of a second after the sound begins."""
    n, rng = count(1.4), np.random.default_rng(220 + k)
    out = rush(n, ((0, 0.05), (0.18, 0.45), ((0.38, 0.42)[k], 1.0), (0.62, 0.55), (0.95, 0.18), (1.4, 0)), rng)
    out += 0.28 * grind(n, line(n, (0, 0.2), (0.4, 0.9), (0.9, 0.1), (1.4, 0)), rng, 0.55)
    # stones in its joints rattle as it swings, and the paper on the rope flaps after it
    rows = [(t, 'pebble', rng.uniform(0.55, 0.95), 0.30 * rng.uniform(0.3, 1), rng.uniform(2000, 5500))
            for t in np.clip(rng.normal(0.42, 0.17, 26), 0.03, 1.2)]
    out += falling(n, rows, rng)
    paper = piece((330964, 330966)[k], (0.45, 0.28)[k], 1.4, 0.85, ('high', 250), ('low', 6500))
    lay(out, paper, count(0.36), 0.14)
    return s.master(s.fade(valley(out, 0.12), 0.02, 0.35), -15.5, top=-2.5, shave=4)


def swat():
    """An open palm of stone claps on its own stone arm."""
    n, rng = count(1.4), np.random.default_rng(240)
    out = 0.7 * blow(n, 0, 74, 0.22, rng, 0.8) + 0.7 * thumps(n, rng, 0, 0.8, 1.0)
    lay(out, piece(369117, 0.0, 0.8, 0.62, ('high', 60), ends=(0.0003, 0.3)), 0, 0.8)
    lay(out, piece(321143, 0.0, 0.7, 0.80, ('high', 120), ends=(0.0003, 0.4)), 0, 0.9)
    lay(out, piece(269251, 0.02, 0.6, 0.55, ('high', 150), clean=1.0, ends=(0.0005, 0.3)), 0, 0.6)
    rows = cluster(rng, 0.0, 9, 'stone', 0.62, 0.012, 1.0, 9000)
    out = after(thick(out + falling(n, rows, rng), 1.9, -18, 3.5, 0.08), (0, 0), (0.06, 0), (0.25, -10), (0.7, -26), (1.4, -45))
    # dust and grit off the arm
    dust = s.sweep(rng.normal(size=n), line(n, (0, 4200), (1.4, 1500), bent=True), 0.8)
    out += 0.05 * s.level(dust) * line(n, (0, 0), (0.05, 1), (0.4, 0.45), (1.2, 0))
    out += falling(n, rubble(rng, 0.08, 1.0, 22, ('pebble',), (0.6, 1.15), 0.24, 1.6, (2500, 9000)), rng)
    return s.master(s.fade(valley(out, 0.20), 0.0003, 0.4), -13.5, top=-1.8, shave=4)


# ---- the boulder

def rock_pick():
    """A boulder broken out of the ground."""
    n, rng = count(1.2), np.random.default_rng(260)
    pull = line(n, (0, 0.5), (0.2, 1.0), (0.40, 0.9), (0.55, 0.2), (1.2, 0))
    out = 0.9 * grind(n, pull, rng, 0.62, (8, 18), 5000)
    lay(out, wet(30934, 2.02, 2.4, 0.45, ('high', 60), ('low', 2600)), 0, 0.5)
    lay(out, creak(3), 0, 0.3)
    out += 0.6 * blow(n, 0.0, 78, 0.18, rng, 0.5) + 0.8 * blow(n, 0.40, 60, 0.25, rng, -0.2)
    rows = cluster(rng, 0.0, 4, 'stone', 0.6, 0.02, 0.8, 5000) + cluster(rng, 0.38, 6, 'clod', 0.55, 0.05, 0.9, 2600)
    rows += [(t, 'snap', 0.6, 0.6, 5000) for t in (0.17, 0.33, 0.39)]
    rows += rubble(rng, 0.42, 0.6, 16, ('clod', 'pebble'), (0.5, 0.95), 0.42, 1.4, (1600, 5500))
    out += falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.12), 0.002, 0.35), -16.5, top=-3.0, shave=4)


def rock_throw(k):
    """The arm comes over, the boulder leaves it and turns in the air."""
    n, rng = count(1.2), np.random.default_rng(280 + k)
    out = rush(n, ((0, 0.35), ((0.13, 0.16)[k], 1.0), (0.34, 0.6), (0.8, 0.22), (1.2, 0)), rng, 0.6)
    turn = 0.62 + 0.38 * np.sin(TAU * np.cumsum(line(n, (0, 5.5), (1.2, 4.2))) / SR + (0, 1.7)[k])
    drone = s.sweep(rng.normal(size=n), line(n, (0, 300), (0.2, 260), (1.2, 120), bent=True), 2.6)
    out += 0.32 * s.level(drone) * turn * line(n, (0, 0), (0.18, 1), (0.6, 0.55), (1.15, 0))
    rows = cluster(rng, 0.02, 5, 'stone', 0.6, 0.05, 0.40, 4200) + cluster(rng, 0.05, 6, 'clod', 0.6, 0.08, 0.35, 2600)
    rows += rubble(rng, 0.2, 0.8, 8, ('pebble', 'clod'), (0.6, 1.0), 0.22, 1.2, (2000, 6000))
    out += 0.30 * grind(n, line(n, (0, 1), (0.25, 0.4), (0.4, 0), (1.2, 0)), rng, 0.55) + falling(n, rows, rng)
    return s.master(s.fade(valley(out, 0.12), 0.012, 0.35), -17.0, top=-3.0, shave=4)


def rock_land(k):
    """The boulder bursts on the ground."""
    n, rng = count(2.4), np.random.default_rng(300 + k)
    out = 1.0 * blow(n, 0, (62, 55, 68)[k], 0.4, rng, 0.9) + 0.9 * thumps(n, rng, 0, 1.0, 1.0)
    burst = ((321143, 0.0, 1.0, 0.66), (422633, 0.268, 1.0, 0.42), (321143, 0.03, 1.1, 0.78))[k]
    lay(out, piece(*burst, ('high', 90), ('low', 7000), ends=(0.0004, 0.5)), 0, 0.95)
    lay(out, piece(132929, 0.0, 0.8, (1.0, 0.8, 0.9)[k], ('high', 70), ends=(0.0004, 0.5)), 0, 0.5)
    rows = cluster(rng, 0.0, 14, 'stone', 0.55, 0.025, 1.0, 7000) + cluster(rng, 0.0, 5, 'snap', 0.55, 0.02, 0.7, 6000)
    rows += cluster(rng, 0.01, 6, 'clod', 0.55, 0.05, 0.6, 2600)
    out = after(thick(out + falling(n, rows, rng), 1.9, -19, 3.5, 0.1), (0, 0), (0.09, 0), (0.35, -9), (0.8, -21), (1.8, -42))
    # the pieces: some fly, some roll
    rows = []
    for t in 0.18 + 1.1 * rng.beta(1.2, 2.6, 26):
        big = rng.uniform()
        rows += rubble(rng, t, 0.02, 1, ('stone', 'stone', 'pebble'), (1.0 - 0.5 * big, 1.05 - 0.5 * big), 0.50 * (0.3 + 0.7 * big) *
                       (1.1 - 0.5 * t), 1.0, (2200, 7500))
    rows += rubble(rng, 0.3, 1.8, 18, ('pebble', 'clod'), (0.55, 1.1), 0.2, 1.4, (2000, 7000))
    out += falling(n, rows, rng)
    dust = s.sweep(rng.normal(size=n), line(n, (0, 2600), (2.4, 900), bent=True), 0.7)
    out += 0.035 * s.level(dust) * line(n, (0, 0), (0.08, 1), (0.8, 0.4), (2.2, 0))
    return s.master(s.fade(valley(out, 0.20), 0.0003, 0.7), -13.0, top=-1.8, shave=4)


def shake(k):
    """It shakes itself, slowly, from side to side: stones roll in it, leaves and paper fly. The clip swings from 0.25 s to 2.15 s
    after the sound begins, 1.7 times a second."""
    n, rng = count(2.4), np.random.default_rng(320 + k)
    t = np.arange(n) / SR
    swing = np.abs(np.sin(np.pi * 1.7 * 1.0 * (t - 0.25))) ** 0.8 * line(n, (0, 0.0), (0.12, 0.1), (0.4, 0.8), (1.0, 1), (1.7, 0.85),
                                                                       (2.15, 0.25), (2.4, 0))
    out = 0.75 * grind(n, 0.15 * line(n, (0, 0), (0.2, 1), (2.1, 1), (2.4, 0)) + 0.85 * swing, rng, (0.58, 0.52)[k], (7, 15))
    roll = s.longer(piece('nri-RockslideYOSE', 0.2 + 3 * k, 4.5 + 3 * k, 0.8, ('high', 60), ('low', 2500)), n)
    out += 0.65 * roll * swing
    out += 0.45 * s.level(s.sweep(rng.normal(size=n), 90 + 260 * swing, 1.0)) * swing
    rows = []
    for at in rng.uniform(0.15, 2.1, 90):
        rows.append((at, ('pebble', 'pebble', 'stone', 'clod')[rng.integers(4)], rng.uniform(0.5, 1.0),
                     0.42 * swing[count(at)] * rng.uniform(0.25, 1), rng.uniform(1800, 6000)))
    rows += rubble(rng, 1.9, 0.45, 8, ('pebble', 'clod'), (0.6, 1.0), 0.18, 1.0, (2000, 6000))
    out += falling(n, rows, rng)
    leaves = s.longer(piece(411070, 0.2 + 2.2 * k, 3.4 + 2.2 * k, 0.8, ('high', 700), ('low', 8000), clean=1.0), n)
    out += 0.16 * leaves * swing ** 0.7
    paper = s.longer(piece(382654, 14.2, 16.8, 0.85, ('high', 200), ('low', 6500), clean=1.2), n)
    out += 0.24 * np.roll(paper, k * 20000) * (0.2 + 0.8 * np.roll(swing, count(0.08))) * line(n, (0, 0), (0.3, 1), (2.1, 1), (2.4, 0))
    return s.master(s.fade(valley(out, 0.12), 0.03, 0.3), -15.5, top=-2.5, shave=4)


# ---- voice: no animal is heard as itself. Each is slowed to a third or a half, and all follow one curve of pitch and one of force.

def voice(n, name, a, b, speed, points, *steps, clean=1.0, fill=False):
    """An animal, stretched so that it fills the sound. `points` bend its speed: (share of the sound, factor)."""
    x = clip(name)
    x = (e.quiet(x, clean) if clean else x)[count(a):count(b)]
    curve = speed * np.interp(np.arange(n) / n, [p[0] for p in points], [p[1] for p in points])
    run = np.cumsum(curve)
    m = int(np.searchsorted(run, len(x) - 2))
    y = s.respeed(x, curve[:m], m)
    if steps:
        y = eq(y, *steps)
    y = s.level(s.fade(y, 0.04, min(0.5, 0.3 * m / SR)))
    return lay(np.zeros(n), y, 0) if fill else y


def throat(x, force, open_hz=(260, 520), wide=2.2):
    """The mouth opens with the force: two broad resonances of a cavern move up and down with it."""
    a = s.sweep(x, open_hz[0] * (1 + 0.7 * force), wide)
    b = s.sweep(x, open_hz[1] * (1 + 1.1 * force), wide)
    return s.level(0.55 * s.level(x) + 0.6 * s.level(a) + 0.45 * s.level(b))


def melody(x, low, high):
    """The pitch of an animal's call at every hundredth of a second, unsure moments filled from their neighbours."""
    at, notes, unsure = s.pitch(eq(x, ('low', 4.0 * high), ('high', low)), low, high)
    hz = s.midi_hz(notes)
    good = unsure < 0.35
    middle = np.median(hz[good])
    # a jump of an octave is a mistake of the measuring, unless the call itself goes that far
    good &= np.abs(np.log2(hz / middle)) < (0.4 if high < 3 * low else 0.9)
    hz = np.interp(at, at[good], hz[good])
    return at, median_filter(hz, 9, mode='nearest')


def sung(n, name, a, b, low, high, curve, part=1.0, begin=0.0, clean=1.0, steps=(), hold=1.0):
    """An animal's call made to follow `curve` (Hz at every sample) times `part`, whatever melody it had of its own. With `hold`
    below 1 some of its own melody stays."""
    x = clip(name)
    x = (e.quiet(x, clean) if clean else x)[count(a):count(b)]
    at, hz = melody(x, low, high)
    middle = np.median(hz)
    hz = middle * (hz / middle) ** hold
    ratios, place, first = [], 0.0, count(begin)
    for i in range(first, n, 128):
        r = curve[i] * part / np.interp(place / SR, at, hz)
        ratios.append(r)
        place += 128 * r
        if place > len(x) - 400:
            break
    m = min(n - first, 128 * len(ratios))
    ratio = np.interp(np.arange(m), 128 * np.arange(len(ratios)), ratios)
    y = s.respeed(x, ratio, m)
    y = s.level(s.fade(eq(y, *steps) if steps else y, 0.06, min(0.6, 0.35 * m / SR)))
    return lay(np.zeros(n), y, first)


GRIZZLY, BISON, CAVE = 'yell-YELLgrizzlyC20160626SM303143', 'yell-YELLMM8K2005918Bison', 'yell-DragonsMouth'
# calls with a clear pitch: (recording, from, to, its pitch lies between)
MOO, MOAN, LOW_MOAN = (233130, 0.80, 2.42, 85, 330), (233146, 0.46, 1.68, 50, 110), (233141, 0.41, 0.98, 60, 110)
GROWL, GROWL2, GATOR = (GRIZZLY, 26.2, 32.0, 75, 170), (GRIZZLY, 10.0, 13.6, 75, 170), ('nri-AlligatorEVER1', 9.0, 10.5, 38, 80)
HOWL, HOWL2, HOWL3 = (275293, 1.0, 7.0, 50, 100), (275296, 1.4, 8.0, 50, 100), (275295, 1.4, 7.6, 50, 100)
BUGLE, HORN = ('yell-ElkBugle1', 3.55, 5.35, 800, 1200), (420716, 0.5, 4.8, 100, 180)


def roar(k):
    """The wind in a cave, a whale and a great horn: it rises with all its breath, holds, and sinks as if it was sorry. Every beast
    in it sings the same line, or its octaves, so that together they are one throat."""
    n, rng = count(3.5), np.random.default_rng(340 + k)
    curve = line(n, *(((0, 52), (0.30, 66), (0.75, 77), (1.35, 75), (2.0, 66), (2.8, 53), (3.5, 45)),
                      ((0, 66), (0.35, 62), (0.95, 84), (1.45, 90), (2.1, 76), (2.9, 60), (3.5, 51)))[k], bent=True)
    curve = curve * 2 ** ((0.25 * e.wobble(n, 5, rng) + 0.12 * e.wobble(n, 15, rng)) / 12)
    force = line(n, *(((0, 0.0), (0.05, 0.40), (0.30, 0.85), (0.8, 1.0), (1.5, 0.85), (2.2, 0.5), (3.0, 0.16), (3.5, 0)),
                      ((0, 0.0), (0.05, 0.50), (0.35, 0.60), (0.85, 0.95), (1.45, 1.0), (2.2, 0.55), (3.0, 0.16), (3.5, 0)))[k])
    moo = sung(n, *MOO, curve, 1.0, clean=0.6)
    moan = sung(n, *MOAN, curve, 0.5, clean=0.6)
    out = 1.0 * moo + 0.55 * moan + (0.75, 0.65)[k] * sung(n, *(GROWL, GROWL)[k], curve)
    out += 0.45 * sung(n, *(HOWL, HOWL2)[k], curve, 0.5) + 0.25 * sung(n, *GATOR, curve, 0.5)
    # its song: an elk, a third of its speed, and far behind it the horn of a ship. When the force is gone the song is still there
    song = 0.40 * sung(n, *BUGLE, curve, 4, 0.05, steps=(('low', 2500),)) + 0.45 * sung(n, *HORN, curve, 2, steps=(('low', 1800),))
    song = s.level(song + 0.45 * sung(n, *HORN, curve, 1, steps=(('low', 1800),)) + 0.7 * moo)
    sorry = line(n, (0, 0), (0.12, 0.35), (0.8, 0.75), (1.6, 1.0), (2.4, 0.75), (3.0, 0.32), (3.5, 0))
    out = s.level(out + 0.35 * song)
    # its grain: a bison, and the breath of a cave
    beast = ((BISON, 22.9, 25.2), (BISON, 25.8, 28.2))[k]
    cave = s.longer(piece(CAVE, 3.0 + 6 * k, 8.0 + 6 * k, 0.8, ('high', 60), ('low', 5000)), n)
    grain = 0.14 * voice(n, *beast, 0.62, ((0, 0.9), (0.3, 1.1), (1, 0.7)), fill=True) * force + 0.07 * cave
    sound = throat(out + grain, force)
    # more force, more overtones: the voice is pressed until it breaks
    pressed = np.tanh(sound * (0.7 + 2.4 * force) / 0.30) * 0.30
    rasp = voice(n, *beast, 0.95, ((0, 0.9), (0.4, 1.05), (1, 0.7)), ('high', 600), fill=True)
    rasp += voice(n, GRIZZLY, (41.5, 28.0)[k], (47.0, 32.6)[k], 0.85, ((0, 0.9), (0.3, 1.1), (1, 0.75)), ('high', 700), fill=True)
    # hoarse in the beat of the voice itself, as a throat is: the noise comes through when the folds are open
    beat = 0.5 + 0.5 * np.sin(TAU * np.cumsum(curve) / SR)
    rasp = s.level(eq(np.tanh(1.6 * s.level(rasp) / 0.35), ('low', 5200))) * (0.25 + 0.75 * beat ** 2)
    sound = (0.40 * sound + 0.85 * pressed + 0.20 * force ** 2 * rasp) * force ** 1.3 + 0.50 * song * sorry
    # stones in its throat
    rows = [(t, 'pebble', rng.uniform(0.45, 0.8), 0.10 * rng.uniform(0.3, 1), rng.uniform(1500, 4000)) for t in rng.uniform(0.2, 2.6, 26)]
    sound = s.level(sound) + falling(n, rows, rng)
    sound = eq(sound, ('highshelf', 900, 0.6, 5), ('low', 9000))
    return s.master(s.fade(valley(sound, 0.28, 14, 2.6), 0.01, 0.6), -13.0, top=-1.8, shave=5)


def groan(k):
    """It is tired and it hurts."""
    n, rng = count(1.8), np.random.default_rng(360 + k)
    curve = line(n, *(((0, 62), (0.35, 70), (0.8, 62), (1.8, 45)), ((0, 72), (0.3, 66), (0.9, 56), (1.8, 48)),
                      ((0, 54), (0.45, 60), (0.75, 65), (1.8, 48)))[k], bent=True)
    curve = curve * 2 ** ((0.3 * e.wobble(n, 6, rng) + 0.15 * e.wobble(n, 17, rng)) / 12)
    force = line(n, *(((0, 0), (0.12, 0.6), (0.45, 1), (0.9, 0.6), (1.5, 0.14), (1.8, 0)), ((0, 0), (0.08, 0.8), (0.3, 1), (0.9, 0.55), (1.5, 0.13), (1.8, 0)),
                      ((0, 0), (0.25, 0.5), (0.65, 1), (1.05, 0.55), (1.5, 0.14), (1.8, 0)))[k])
    lead, second, third = ((MOAN, 1.0, 0.0), (MOO, 1.0, 0.0), (HOWL3, 1.0, 0.0))[k], (GROWL2, GROWL, MOO)[k], (HOWL, HOWL2, MOAN)[k]
    out = 1.0 * sung(n, *lead[0], curve, lead[1], clean=0.6) + 0.5 * sung(n, *second, curve, 1.0) + 0.55 * sung(n, *third, curve, 0.5, clean=0.6)
    out += 0.30 * sung(n, *HORN, curve, 1, steps=(('low', 900),))
    grain = 0.16 * voice(n, *((BISON, 5.9, 7.4), (BISON, 23.0, 24.4), (BISON, 26.0, 27.4))[k], 0.55, ((0, 1), (0.3, 1.05), (1, 0.7)), fill=True)
    cave = s.longer(piece(CAVE, 15.0 + 4 * k, 18.0 + 4 * k, 0.8, ('high', 60), ('low', 4000)), n)
    sound = throat(s.level(out) + grain + 0.10 * cave, force, (210, 430))
    sound = s.level((0.6 * sound + 0.6 * np.tanh(sound * (0.5 + force) / 0.35) * 0.35) * force ** 1.2)
    sound += 0.08 * grind(n, force * 0.5, rng, 0.45)
    # the air that is left over
    sound += 0.10 * exhale(n, 0.75, 1.0, rng, 0.8, k)
    return s.master(s.fade(valley(eq(sound, ('highshelf', 900, 0.6, 3), ('low', 7000)), 0.18, 14, 2.0), 0.02, 0.4), -16.5, top=-3.0)


# ---- waking and lying down

def exhale(n, at, seconds, rng, deep=1.0, k=0, force=None):
    """Air out of a chest as large as a barn: people and a cow, slowed to a third, and wind through a cave."""
    m = count(seconds)
    out = np.zeros(m)
    for name, a, b, gain in ((399641, 1.12, 2.15, 0.8), (398944, 0.28, 1.45, 0.9), (233137, 0.5, 2.6, 0.5)):
        x = e.quiet(clip(name), 1.2)[count(a):count(b)]
        x = s.respeed(x, len(x) / m * rng.uniform(0.97, 1.03), m)
        out += gain * s.level(s.fade(x, 0.05, 0.25 * seconds))
    out = s.level(eq(out, ('low', 1500 * deep), ('high', 45)))
    cave = s.longer(piece(CAVE, 22.0 + 5 * k, 22.0 + 5 * k + min(6, seconds), 0.75, ('high', 40), ('low', 900)), m)
    u = np.arange(m) / m
    push = s.ease(u / 0.12) * (1 - s.ease((u - 0.18) / 0.82)) ** 1.1 if force is None else force
    x = (out + 0.45 * cave) * push
    # the chest it comes out of
    x = s.level(x) + 0.5 * s.level(s.sweep(x, 150 - 60 * u, 2.0)) + 0.35 * s.level(s.sweep(x, 420 - 170 * u, 2.4))
    return lay(np.zeros(n), s.level(s.fade(x, 0.02, 0.05)), count(at))


def inhale(n, at, seconds, rng, k=0):
    m = count(seconds)
    out = np.zeros(m)
    # a sigh backwards is a breath in, once it is soft enough; the real gasp whistles, so there is little of it
    for name, a, b, speed, gain in ((398944, 0.28, 1.40, 0.55, -0.9), (399641, 1.15, 2.05, 0.50, -0.7), (394732, 0.35, 1.9, 0.42, 0.22)):
        x = e.quiet(clip(name), 1.4)[count(a):count(b)]
        x = x[::-1] if gain < 0 else x
        need = int(m * speed) + 40
        first = rng.integers(0, max(1, len(x) - need))
        out += abs(gain) * s.level(s.fade(s.respeed(s.longer(x[first:], need), speed, m), 0.15, 0.1))
    u = np.arange(m) / m
    out = eq(out, ('low', 1300), ('high', 60)) * np.sin(np.pi * u ** 1.35) ** 1.3
    x = s.level(out) + 0.5 * s.level(s.sweep(out, 170 + 130 * u, 2.2))
    return lay(np.zeros(n), s.level(s.fade(x, 0.03, 0.08)), count(at))


def wake():
    """The hill gets up. In the clip its hands push after 0.8 s, a knee is under it at 3.1 s, and it stands at 5.1 s; it roars from
    3.5 s on, so that from there only stones and earth are left here."""
    n, rng = count(6.0), np.random.default_rng(400)
    out = np.zeros(n)
    # far down something moves
    quake = s.longer(piece(431390, 0, None, 0.8, ('high', 25), ('low', 160)), n)
    out += 0.55 * quake * line(n, (0, 0.0), (0.5, 0.6), (1.0, 1.0), (3.2, 0.75), (4.2, 0.4), (6, 0))
    effort = line(n, (0, 0.0), (0.4, 0.25), (0.95, 0.9), (1.5, 0.6), (2.2, 0.35), (2.9, 0.8), (3.2, 0.95), (3.8, 0.45), (4.9, 0.55),
                  (5.4, 0.1), (6, 0))
    out += 0.65 * grind(n, effort, rng, 0.45, (3, 10), 3200)
    for at, k, gain in ((0.3, 0, 0.4), (0.9, 1, 0.5), (2.35, 2, 0.35), (2.9, 4, 0.45), (4.0, 6, 0.3)):
        lay(out, creak(k), count(at), gain)
    for k, at in enumerate((0.1, 1.5, 2.9, 4.2)):
        out += 0.22 * lay(np.zeros(n), earth_groans(count(1.8), rng, k), count(at))
    # hands into the ground, roots tear
    out += 0.7 * after(blow(n, 0.80, 52, 0.4, rng, 0.4) + 0.7 * thumps(n, rng, 0.80, 1.1, 0.2), (0, 0), (0.8, 0), (1.3, -8), (2.2, -40))
    rows = cluster(rng, 0.80, 8, 'clod', 0.5, 0.06, 0.6, 2400)
    rows += [(t, 'snap', rng.uniform(0.42, 0.7), rng.uniform(0.35, 0.8), rng.uniform(2800, 5200))
             for t in (0.62, 0.86, 0.93, 1.08, 1.32, 1.41, 1.9, 2.75, 3.02, 3.12)]
    # stones that lay there for ages slide off its back
    slide = piece('nri-RockslideYOSE', 1.0, 6.0, 0.85, ('high', 80), ('low', 3800))
    lay(out, slide * line(len(slide), (0, 0), (0.6, 0.6), (1.4, 1.0), (2.8, 0.7), (4.2, 0.3), (5.6, 0)), count(0.55), 0.34)
    for at, many, gain in ((0.9, 26, 0.40), (1.7, 22, 0.32), (3.1, 30, 0.42), (4.6, 16, 0.28)):
        rows += rubble(rng, at, 1.3, many, ('stone', 'pebble', 'clod', 'pebble'), (0.42, 1.0), gain, 1.6, (1600, 6500))
    # the knee, and then the feet
    out += 0.95 * after(blow(n, 3.10, 48, 0.55, rng, 0.8) + 0.8 * thumps(n, rng, 3.10, 1.2, 0.3), (0, 0), (3.12, 0), (3.6, -8), (4.6, -40))
    rows += cluster(rng, 3.10, 7, 'clod', 0.5, 0.05, 0.7, 2600) + cluster(rng, 3.10, 5, 'stone', 0.48, 0.03, 0.5, 3000)
    out += 0.55 * after(blow(n, 5.05, 52, 0.4, rng, 0.6) + 0.6 * thumps(n, rng, 5.05, 1.0, 0.3), (0, 0), (5.1, 0), (5.7, -14), (6, -30))
    rows = [r for r in rows if r[0] < 5.6]
    out += falling(n, rows, rng)
    # its first breath
    out += 0.42 * inhale(n, 1.95, 1.45, rng)
    return s.master(s.fade(valley(out, 0.16, 13, 2.2), 0.05, 0.6), -14.0, top=-2.0, shave=4)


def fall():
    """All of it at once, one storey after the other."""
    n, rng = count(2.0), np.random.default_rng(420)
    out = 1.2 * blow(n, 0, 44, 0.8, rng, 0.9, 0.35) + 1.2 * thumps(n, rng, 0, 1.5, 0.6)
    out += 0.8 * blow(n, 0.21, 50, 0.5, rng, 0.5) + 0.7 * thumps(n, rng, 0.21, 1.2, 0.4) + 0.5 * blow(n, 0.46, 57, 0.4, rng, 0.4)
    rows = []
    for at, gain in ((0, 1.0), (0.21, 0.7), (0.46, 0.5)):
        rows += cluster(rng, at, 9, 'stone', 0.45, 0.04, 0.8 * gain, 4200) + cluster(rng, at, 8, 'clod', 0.5, 0.05, 0.7 * gain, 2600)
    out = after(thick(out + falling(n, rows, rng), 1.8, -20, 3.5, 0.14), (0, 0), (0.5, -2), (1.0, -10), (2, -30))
    slide = piece('nri-RockslideYOSE', 2.0, 5.0, 0.85, ('high', 70), ('low', 3500))
    lay(out, slide * line(len(slide), (0, 0), (0.3, 1), (1.6, 0.3), (3, 0)), count(0.05), 0.4)
    out += falling(n, rubble(rng, 0.2, 1.5, 26, ('stone', 'pebble', 'clod'), (0.42, 1.0), 0.35, 1.5, (1600, 6000)), rng)
    return s.master(s.fade(valley(out, 0.20, 12, 2.1), 0.0003, 0.5), -12.0, top=-1.6, shave=4)


def lies_down():
    """It lies down for good. Its chest meets the ground first; then the stones find their places, it breathes out once, for
    long, and one last pebble rolls down."""
    n, rng = count(6.0), np.random.default_rng(440)
    out = 1.1 * blow(n, 0, 42, 0.95, rng, 0.8, 0.35) + 1.1 * thumps(n, rng, 0, 1.5, 0.2)
    lay(out, piece(147584, 0.0, 3.0, 1.0, ('high', 24), ends=(0.006, 0.8)), 0, 0.5)
    out += 0.6 * blow(n, 0.38, 50, 0.5, rng, 0.4) + 0.5 * thumps(n, rng, 0.38, 1.1, 0.1) + 0.35 * blow(n, 0.95, 55, 0.45, rng, 0.3)
    rows = cluster(rng, 0.0, 12, 'clod', 0.46, 0.07, 0.8, 2000) + cluster(rng, 0.02, 7, 'stone', 0.42, 0.06, 0.6, 2200)
    rows += cluster(rng, 0.38, 8, 'clod', 0.5, 0.06, 0.5, 2000) + cluster(rng, 0.95, 5, 'stone', 0.45, 0.05, 0.3, 2000)
    out = after(thick(out + falling(n, rows, rng), 1.6, -20, 3, 0.16), (0, 0), (0.45, -2), (1.0, -9), (2.2, -24), (4, -50))
    slide = piece('nri-RockslideYOSE', 1.5, 6.0, 0.80, ('high', 70), ('low', 2800))
    lay(out, slide * line(len(slide), (0, 0), (0.5, 1), (1.6, 0.5), (3.4, 0.12), (4.5, 0)), count(0.1), 0.34)
    settle = line(n, (0, 0.4), (0.7, 0.7), (1.6, 0.4), (2.6, 0.15), (3.2, 0), (6, 0))
    out += 0.45 * grind(n, settle, rng, 0.42, (2, 7), 2200)
    lay(out, creak(1), count(0.7), 0.25)
    lay(out, creak(6), count(2.0), 0.16)
    rows = rubble(rng, 0.3, 2.3, 34, ('stone', 'pebble', 'clod', 'clod'), (0.42, 0.95), 0.34, 1.5, (1300, 5200))
    out += falling(n, rows, rng)
    # the breath
    out += 0.62 * exhale(n, 1.55, 3.3, rng, 0.9)
    # the last pebble: it hops down over other stones and lies still
    at, gap, loud = 4.72, 0.17, 0.20
    last = []
    for j in range(7):
        last.append((at, 'pebble', (0.78, 0.84, 0.75, 0.88, 0.8, 0.9, 0.86)[j], loud, 5200))
        at += gap
        gap *= 0.80
        loud *= 0.74
    out += falling(n, last, rng)
    return s.master(s.fade(valley(out, 0.18, 13, 2.4), 0.0003, 0.35), -12.5, top=-1.6, shave=4)


# ---- at rest

def breath(k):
    """It lives: a slow breath in and out, heard from its back."""
    n, rng = count(3.0), np.random.default_rng(460 + k)
    into, turn = (1.05, 1.15, 0.95)[k], (1.15, 1.22, 1.05)[k]
    out = 0.55 * inhale(n, 0.05, into, rng, k)
    out += 0.95 * exhale(n, turn, 2.95 - turn, rng, (0.8, 0.72, 0.88)[k], k)
    # ribs of stone move with it
    out += 0.10 * grind(n, line(n, (0, 0), (0.5, 0.5), (1.0, 0.1), (1.6, 0.5), (2.6, 0.1), (3, 0)), rng, 0.42, (2, 5), 1500)
    return s.master(s.fade(valley(out, 0.10), 0.05, 0.4), -23.0, top=-7.0)


def creak_loop():
    """Stones and roots that work while somebody hangs on them. A ring: nothing in it knows where the file begins."""
    n, rng = count(8.0), np.random.default_rng(480)
    out = np.zeros(n)
    for j, (at, gain) in enumerate(((0.35, 0.50), (1.75, 0.32), (2.9, 0.45), (4.25, 0.28), (5.0, 0.42), (6.6, 0.36), (7.55, 0.25))):
        x = eq(creak((1, 5, 0, 4, 2, 6, 3)[j]), ('low', 2200))
        s.ring_lay(out, s.fade(x, 0.12, 0.25), count(at), gain)
    long = count(10.0)
    swell = np.clip(0.42 + 0.5 * e.wobble(long, 0.8, rng), 0, 1)
    out += 0.42 * s.looped(grind(long, swell, rng, 0.42, (2, 7), 1800), n, count(1.5))
    rows = [(t, ('pebble', 'clod', 'pebble')[rng.integers(3)], rng.uniform(0.5, 0.9), rng.uniform(0.05, 0.18), rng.uniform(1500, 4500))
            for t in rng.uniform(0.3, 9.0, 30)]
    out += s.looped(falling(long, rows, rng), n, count(1.5))
    bed = s.ring_noise(n, {20: -10, 60: 0, 140: -4, 400: -18, 1500: -36, 8000: -60}, rng)
    out = s.level(out) + 0.22 * s.level(bed)
    return s.level(out) * s.db(-27.0 - s.loudness(np.tile(s.level(out), 2)))
