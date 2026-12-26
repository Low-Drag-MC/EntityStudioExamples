"""The claw machine as it stands: its body, and what is behind the glass and does not move. The numbers are those of sim.Machine."""
import math

from joinery import G, TAU, ball, block, cut, disc, hoop, lathe, pierced, rod, sheet, split, turned_square
from kit import dye, rings, tube

HALF, OUT, FLOOR, TOP = 0.86, 0.95, 1.1, 3.15
CHUTE_X, CHUTE_Z, WALL, CHUTE_WALL = -0.30, 0.30, 0.02, 0.34

dye('enamel', (0.054, 0.560, 0.450), vein=(0.040, 0.47, 0.375), edge=(0.30, 0.82, 0.70), dirt=(0.012, 0.13, 0.11), rough=0.24, wear=0.35, bump=0.015, scale=0.5)
dye('cream', (0.900, 0.790, 0.590), vein=(0.84, 0.70, 0.49), edge=(1.0, 0.95, 0.82), dirt=(0.34, 0.24, 0.13), rough=0.30, wear=0.35, bump=0.015, scale=0.5)
dye('coral', (0.860, 0.100, 0.055), vein=(0.74, 0.075, 0.042), edge=(1.0, 0.36, 0.25), dirt=(0.22, 0.016, 0.010), rough=0.24, wear=0.35, bump=0.015, scale=0.5)
dye('chrome', (0.780, 0.790, 0.810), vein=(0.72, 0.73, 0.75), edge=(0.95, 0.96, 0.98), dirt=(0.30, 0.29, 0.28), rough=0.10, metal=1.0, wear=0.2, bump=0.01)
dye('steel', (0.460, 0.470, 0.500), vein=(0.40, 0.41, 0.44), edge=(0.72, 0.73, 0.76), dirt=(0.12, 0.11, 0.11), rough=0.36, metal=1.0, bump=0.05)
dye('kick', (0.030, 0.028, 0.040), edge=(0.14, 0.13, 0.17), rough=0.6, bump=0.1)
dye('rubber', (0.022, 0.021, 0.026), edge=(0.09, 0.09, 0.10), rough=0.8, bump=0.1)
dye('chute', (0.020, 0.130, 0.140), vein=(0.016, 0.10, 0.11), edge=(0.06, 0.30, 0.30), dirt=(0.005, 0.03, 0.035), rough=0.5, bump=0.04)
# both are lit from behind
dye('front', (0.5, 0.5, 0.5), kind='paper', sheet='front', rough=0.22, bump=0.0, glow=0.26)
dye('side', (0.5, 0.5, 0.5), kind='paper', sheet='side', rough=0.22, bump=0.0, glow=0.16)
dye('levers', (0.5, 0.5, 0.5), kind='paper', sheet='levers', rough=0.25, bump=0.0)
dye('panel', (0.012, 0.012, 0.018), edge=(0.05, 0.05, 0.07), rough=0.3, bump=0.0)
dye('coinred', (1.0, 0.115, 0.050), kind='glow', glow=0.9, rough=0.3)
dye('tubes', (1.0, 0.930, 0.800), kind='glow', glow=1.0, rough=0.4, clear=True)
dye('strip', (1.0, 0.560, 0.780), kind='glow', glow=0.8, rough=0.4, clear=True)
dye('night', (0.5, 0.5, 0.5), kind='paper', sheet='night', rough=0.75, bump=0.0)
dye('bed', (0.5, 0.5, 0.5), kind='paper', sheet='bed', rough=0.95, bump=0.5, scale=1.0, fuzz=0.4)
dye('lid', (0.800, 0.780, 0.740), rough=0.5, bump=0.02)

FLAP = (-0.82, 0.42, -0.34, 0.82)


def body(p):
    """The box the glass stands on, open where the chute goes down and comes out."""
    shaft = block((-HALF, 0.36, CHUTE_Z), (CHUTE_X, 1.4, HALF))
    mouth = block((FLAP[0], FLAP[1], 0.80), (FLAP[2], FLAP[3], 1.2))
    whole = turned_square([(-0.05, 0.10), (-0.05, 0.15), (0, 0.17), (0, 1.04), (-0.02, 1.092)], OUT, 0.10)
    split(p, cut(whole, shaft, mouth), {'_whole': 'enamel', 'chute': 'chute'}, smooth=40)
    p.add(turned_square([(-0.09, 0.06), (-0.09, 0.12)], OUT, 0.08), 'kick', 'root')
    for low, k in ((0.155, 0.7), (1.062, 1.0)):
        p.add(turned_square([(-0.01, low - 0.030 * k), (0.012 * k, low - 0.026 * k), (0.026 * k, low - 0.012 * k), (0.030 * k, low), (0.026 * k, low + 0.012 * k), (0.012 * k, low + 0.026 * k), (-0.01, low + 0.030 * k)],
                            OUT, 0.10, n=8, caps=False), 'chrome', 'root', smooth=60)
    # the panels, a hair before the enamel
    x, z, y0, y1 = OUT - 0.055, OUT + 0.003, 0.215, 1.005
    u = lambda v: (v + x) / (2 * x)
    v = lambda w: (w - y0) / (y1 - y0)
    p.add(pierced(((-x, y0, z), (x, y0, z), (x, y1, z), (-x, y1, z)), (u(FLAP[0]), v(FLAP[1]), u(FLAP[2]), v(FLAP[3]))), 'front', 'root', open_=True)
    for s in (-1, 1):
        p.add(sheet(((s * z, y0, s * x), (s * z, y0, -s * x), (s * z, y1, -s * x), (s * z, y1, s * x)), ((0, 0), (1, 0), (1, 1), (0, 1)) if s < 0 else ((1, 0), (0, 0), (0, 1), (1, 1))), 'side', 'root', open_=True)
    # a frame of chrome round the flap
    x0, low, x1, high = FLAP
    for a, b in (((x0 - 0.03, low - 0.03, 0.94), (x1 + 0.03, low, 0.985)), ((x0 - 0.03, high, 0.94), (x1 + 0.03, high + 0.03, 0.985)), ((x0 - 0.03, low, 0.94), (x0, high, 0.985)), ((x1, low, 0.94), (x1 + 0.03, high, 0.985))):
        p.add(block(a, b), 'chrome', 'root', bevel=0.008, segments=2)
    for i in range(4):
        p.add(lathe(((x0 - 0.015, x1 + 0.015)[i % 2], (low - 0.015, high + 0.015)[i // 2], 0.985), (0, 0, 1), [(0.009, 0), (0.007, 0.004), (0.001, 0.005)], 8), 'steel', 'root')
    # a door behind which the coins are, on its right side, with a lock
    p.add(turned_box((OUT + 0.004, 0.36, -0.30), (0.010, 0.20, 0.15)), 'chrome', 'root', bevel=0.004)
    p.add(disc((OUT + 0.012, 0.36, -0.22), (1, 0, 0), 0.018, 0.008, 12), 'steel', 'root')
    # feet
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.add(lathe((sx * 0.80, 0.06, sz * 0.80), (0, 1, 0), [(0.05, 0), (0.05, 0.02), (0.02, 0.03), (0.02, 0.06)], 12), 'steel', 'root')


def turned_box(at, half):
    return block([a - h for a, h in zip(at, half)], [a + h for a, h in zip(at, half)])


def desk(p):
    """What the hands lie on. Its foot tells where the coins go in."""
    # seen from the side: from the machine out and down to the belt
    line = [(0.93, 1.024), (1.225, 1.024), (1.262, 1.010), (1.276, 0.975), (1.268, 0.940), (1.230, 0.900), (0.93, 0.860)]
    p.add(rings([[G(x, y, z) for z, y in line] for x in (-0.46, 0.46)]), 'cream', 'root', bevel=0.012, segments=2, smooth=50)
    p.add(sheet(((-0.43, 1.0265, 1.235), (0.43, 1.0265, 1.235), (0.43, 1.0265, 0.965), (-0.43, 1.0265, 0.965))), 'levers', 'root', open_=True)
    # an edge of chrome about the front
    p.add(tube([G(x, y, z) for x, y, z in ((-0.468, 0.965, 0.95), (-0.468, 0.965, 1.24), (-0.455, 0.965, 1.272), (-0.42, 0.965, 1.284), (0.42, 0.965, 1.284), (0.455, 0.965, 1.272), (0.468, 0.965, 1.24), (0.468, 0.965, 0.95))],
               0.013, 10), 'chrome', 'root', smooth=60)
    for x in (-0.15, 0.2):
        p.add(hoop((x, 1.027, 1.12), (0, 1, 0), 0.064 if x > 0 else 0.052, 0.010, 28), 'chrome', 'root', smooth=60)
        p.add(disc((x, 1.026, 1.12), (0, 1, 0), 0.055, 0.004, 24), 'rubber', 'root')
    # where coins go in, alight, and where they come back
    x0, x1, y0, y1 = -0.285, -0.085, 0.50, 0.835
    p.add(block((x0, y0, 0.94), (x1, y1, 0.990)), 'steel', 'root', bevel=0.010, segments=2)
    x = (x0 + x1) / 2
    p.add(block((x - 0.055, 0.675, 0.985), (x + 0.055, 0.800, 1.010)), 'coinred', 'root', bevel=0.012, segments=2)
    p.add(block((x - 0.007, 0.692, 1.006), (x + 0.007, 0.783, 1.014)), 'panel', 'root')
    p.add(block((x - 0.055, 0.535, 0.985), (x + 0.055, 0.625, 0.996)), 'panel', 'root')
    p.add(block((x - 0.055, 0.530, 0.990), (x + 0.055, 0.542, 1.020)), 'chrome', 'root', bevel=0.003)


def head(p):
    """What is above the glass: a box that hides the rails, with a dark panel for the words."""
    p.add(turned_square([(-0.05, 3.362), (-0.05, 3.115), (0.05, 3.130), (0.075, 3.150), (0.080, 3.175), (0.080, 3.545), (0.075, 3.570), (0.050, 3.590), (-0.05, 3.600)], OUT, 0.13, n=8), 'coral', 'root', smooth=50)
    for y in (3.196, 3.524):
        p.add(turned_square([(0.070, y - 0.016), (0.088, y - 0.011), (0.092, y), (0.088, y + 0.011), (0.070, y + 0.016)], OUT, 0.13, n=8, caps=False), 'chrome', 'root', smooth=60)
    p.add(block((-0.885, 3.232, 1.02), (0.885, 3.488, 1.036)), 'panel', 'root', bevel=0.004)
    for a, b in (((-0.90, 3.222, 1.02), (0.90, 3.236, 1.046)), ((-0.90, 3.484, 1.02), (0.90, 3.498, 1.046)), ((-0.90, 3.222, 1.02), (-0.884, 3.498, 1.046)), ((0.884, 3.222, 1.02), (0.90, 3.498, 1.046))):
        p.add(block(a, b), 'chrome', 'root', bevel=0.004)
    for s in (-1, 1):
        p.add(sheet(((s * 1.0315, 3.225, s * 0.86), (s * 1.0315, 3.225, -s * 0.86), (s * 1.0315, 3.495, -s * 0.86), (s * 1.0315, 3.495, s * 0.86)), ((0.02, 0.36), (0.98, 0.36), (0.98, 0.66), (0.02, 0.66))), 'side', 'root', open_=True)


def cage(p):
    """Posts, rails, lamps, and what is behind and under the toys."""
    for sx in (-1, 1):
        for sz in (-1, 1):
            p.add(turned_square([(0, 1.085), (0, 3.14)], (0.038, 0.038), 0.018, (sx * 0.912, sz * 0.912), 4), 'chrome', 'root', smooth=50)
            # a strip of light along the inner corner, out of the player's eyes
            x, z = sx * 0.868, sz * 0.868
            p.add(rod((x, 1.12, z), (x, 3.11, z), 0.007, 6), 'strip', 'root')
            p.add(rod((x + sx * 0.008, 1.12, z + sz * 0.008), (x + sx * 0.008, 3.11, z + sz * 0.008), 0.012, 6), 'steel', 'root')
    for sx in (-1, 1):
        p.add(rod((sx * 0.825, 3.165, -0.86), (sx * 0.825, 3.165, 0.86), 0.014, 10), 'chrome', 'root')
        for z in (-0.80, 0.0, 0.80):
            p.add(block((sx * 0.810, 3.150, z - 0.02), (sx * 0.95, 3.180, z + 0.02)), 'steel', 'root', bevel=0.004)
    # the lid and its two tubes
    p.add(sheet(((-0.90, 3.358, -0.90), (0.90, 3.358, -0.90), (0.90, 3.358, 0.90), (-0.90, 3.358, 0.90))), 'lid', 'root', open_=True)
    for a, b in (((1, 1), (1, -1)), ((1, -1), (-1, -1)), ((-1, -1), (-1, 1)), ((-1, 1), (1, 1))):
        k = 0.897
        p.add(sheet(((a[0] * k, 3.12, a[1] * k), (b[0] * k, 3.12, b[1] * k), (b[0] * k, 3.36, b[1] * k), (a[0] * k, 3.36, a[1] * k))), 'lid', 'root', open_=True)
    for z in (-0.60, 0.60):
        p.add(rod((-0.72, 3.31, z), (0.72, 3.31, z), 0.022, 12), 'tubes', 'root', smooth=60)
        for s in (-1, 1):
            p.add(rod((s * 0.72, 3.31, z), (s * 0.78, 3.31, z), 0.028, 12), 'steel', 'root', bevel=0.004)
        p.add(block((-0.80, 3.335, z - 0.045), (0.80, 3.365, z + 0.045)), 'steel', 'root', bevel=0.006)
    # behind
    p.add(sheet(((-HALF, FLOOR, -HALF - 0.002), (HALF, FLOOR, -HALF - 0.002), (HALF, 3.12, -HALF - 0.002), (-HALF, 3.12, -HALF - 0.002))), 'night', 'root', open_=True)
    p.add(block((-0.90, 1.08, -0.945), (0.90, 3.13, -0.868)), 'enamel', 'root', bevel=0.004)
    # under them, open where the chute is
    x = HALF + 0.03
    u = lambda v: (v + x) / (2 * x)
    corners = ((-x, FLOOR, x), (x, FLOOR, x), (x, FLOOR, -x), (-x, FLOOR, -x))
    p.add(pierced(corners, (0.0, 0.0, u(CHUTE_X), u(-CHUTE_Z))), 'bed', 'root', open_=True)
    # the edges of the chute's clear walls
    for a, b in (((CHUTE_X + WALL / 2, FLOOR + CHUTE_WALL, HALF), (CHUTE_X + WALL / 2, FLOOR + CHUTE_WALL, CHUTE_Z - WALL / 2)), ((CHUTE_X + WALL / 2, FLOOR + CHUTE_WALL, CHUTE_Z - WALL / 2), (-HALF, FLOOR + CHUTE_WALL, CHUTE_Z - WALL / 2)),
                 ((CHUTE_X + WALL / 2, FLOOR, CHUTE_Z - WALL / 2), (CHUTE_X + WALL / 2, FLOOR + CHUTE_WALL, CHUTE_Z - WALL / 2))):
        p.add(rod(a, b, 0.0125, 10), 'chrome', 'root', smooth=60)
    for a, b in (((CHUTE_X, FLOOR - 0.012, CHUTE_Z - 0.02), (CHUTE_X + 0.02, FLOOR + 0.012, HALF)), ((-HALF, FLOOR - 0.012, CHUTE_Z - 0.02), (CHUTE_X + 0.02, FLOOR + 0.012, CHUTE_Z))):
        p.add(block(a, b), 'steel', 'root')


def cabinet(p):
    body(p)
    desk(p)
    head(p)


def bulbs():
    """Where the small lamps of its brow are, and which of the two rows each is in."""
    out = []
    n = 17
    for row, y in enumerate((3.196, 3.524)):
        for i in range(n):
            out.append(((-0.92 + 1.84 * i / (n - 1), y, 1.040), (0, 0, 1), row, i / 2))
        for s in (-1, 1):
            for i in range(n - 1):
                out.append(((s * 1.040, y, 0.92 - 1.84 * i / (n - 1)), (s, 0, 0), row, (n + i if s > 0 else -1 - i) / 2))
    return out
