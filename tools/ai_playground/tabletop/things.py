"""What lies on the nursery floor and stands round it, but is nobody's house. A front is to -y, the foot on z = 0."""
import math
import random

from mathutils import Vector

import mice
from kit import ball, between, box, chain, curved, dye, flesh, lathe, lerp, loft, near, paint, petal, place, put, rings, shell, slab, spread, toward, tube
from pieces import block, cup, disc, flag, letters, match, rod, turned
from toy_houses import lettered, star

dye('horn', (0.240, 0.440, 0.500), vein=(0.15, 0.31, 0.37), edge=(0.55, 0.74, 0.78), dirt=(0.05, 0.10, 0.12), rough=0.22, bump=0.03)
dye('mother', (0.780, 0.740, 0.700), vein=(0.62, 0.66, 0.70), edge=(0.95, 0.93, 0.92), dirt=(0.30, 0.26, 0.24), rough=0.14, bump=0.03)
dye('leatherRed', (0.330, 0.030, 0.026), vein=(0.23, 0.018, 0.016), edge=(0.62, 0.26, 0.17), dirt=(0.07, 0.007, 0.006), rough=0.55, wear=0.9, bump=0.25, scale=3.0)
dye('pages', (0.760, 0.670, 0.480), vein=(0.52, 0.43, 0.27), edge=(0.88, 0.82, 0.68), rough=0.9, kind='stripes', period=0.016, bump=0.3)
dye('crayon', (0.040, 0.150, 0.560), vein=(0.03, 0.11, 0.46), edge=(0.22, 0.34, 0.72), rough=0.45, bump=0.12, scale=3.0)
dye('goldThread', (0.780, 0.500, 0.110), vein=(0.40, 0.23, 0.04), edge=(0.95, 0.76, 0.38), dirt=(0.18, 0.09, 0.015), rough=0.55, kind='stripes', period=0.020, bump=0.5)
dye('cloth', (0.900, 0.880, 0.840), vein=(0.74, 0.71, 0.66), edge=(1.0, 0.98, 0.95), rough=0.85, kind='cloth', scale=3.0, bump=0.2)
dye('marble', (0.045, 0.047, 0.055), vein=(0.03, 0.03, 0.036), edge=(0.30, 0.31, 0.34), rough=0.16, metal=0.5, bump=0.02)
dye('stone', (0.360, 0.340, 0.310), vein=(0.26, 0.24, 0.22), edge=(0.56, 0.54, 0.50), rough=0.85, bump=0.4, scale=4.0)
dye('plush', (0.420, 0.230, 0.095), rough=0.95, kind='skin', bump=1.0, scale=3.2, spotted=0.0)
dye('catFur', (0.560, 0.270, 0.080), rough=0.92, kind='skin', bump=0.8, scale=3.0, spotted=0.0)
dye('velvet', (0.030, 0.140, 0.100), vein=(0.020, 0.095, 0.068), edge=(0.13, 0.30, 0.23), dirt=(0.006, 0.03, 0.02), rough=0.85, bump=0.15, scale=2.0)
dye('shade', (0.980, 0.720, 0.400), kind='glow', glow=0.85, rough=0.8, clear=True)
dye('china', (0.150, 0.290, 0.360), vein=(0.10, 0.22, 0.29), edge=(0.46, 0.60, 0.66), dirt=(0.03, 0.06, 0.08), rough=0.14, bump=0.02)
dye('rail', (0.420, 0.430, 0.450), vein=(0.32, 0.33, 0.35), edge=(0.78, 0.79, 0.82), dirt=(0.10, 0.10, 0.11), rough=0.30, metal=0.9, bump=0.05)


def button(p, at, turn, r, stuff, thick=None, holes=4):
    """A coat button lying on its back."""
    t = thick or r * 0.30
    with p.one(), p.at(at, turn):
        p.add(lathe([(r * 0.90, 0), (r, t * 0.25), (r, t * 0.75), (r * 0.93, t), (r * 0.82, t * 0.92), (r * 0.74, t * 0.60), (0.0005, t * 0.60)], 18), stuff, smooth=45)
        for i in range(holes):
            a = math.pi / 4 + 2 * math.pi * i / holes
            p.add(put(lathe([(r * 0.115, 0), (r * 0.115, 0.002), (0.0005, 0.002)], 8), (r * 0.30 * math.cos(a), r * 0.30 * math.sin(a), t * 0.60)), 'dark', smooth=40)


BUTTONS = ('red', 'horn', 'mother', 'yellow', 'brass', 'green', 'oak', 'sky')


def buttons(p):
    """A heap of buttons: the last ones to go are those at the bottom."""
    rng = random.Random(11)
    for ring, count, z, lean in ((0.160, 7, 0.0, 6), (0.105, 5, 0.030, 16), (0.055, 3, 0.070, 22), (0.0, 1, 0.115, 12)):
        for i in range(count):
            a = 2 * math.pi * (i + 0.35 * rng.random()) / count + ring * 9
            r = 0.048 + 0.022 * rng.random()
            x, y = ring * math.cos(a), ring * math.sin(a)
            button(p, (x, y, z), (lean * math.sin(a) + 8 * (rng.random() - 0.5), -lean * math.cos(a) * -1, 40 * rng.random()), r, BUTTONS[(i * 3 + int(z * 100)) % 8], holes=4 if rng.random() < 0.7 else 2)
    button(p, (0.150, -0.120, 0.050), (58, 0, 30), 0.062, 'mother')
    button(p, (-0.120, -0.150, 0.045), (62, 0, -24), 0.058, 'red')


def matches(p):
    rng = random.Random(5)
    for layer in range(4):
        for i in range(5 - layer % 2):
            off = (i - 2 + 0.5 * (layer % 2)) * 0.078 + 0.010 * (rng.random() - 0.5)
            z, half, k = 0.020 + 0.036 * layer, 0.260 - 0.012 * layer, 1 if rng.random() < 0.6 else -1
            skew = 0.030 * (rng.random() - 0.5)
            a, b = ((-half * k, off, z), (half * k, off + skew, z)) if layer % 2 else ((off, -half * k, z), (off + skew, half * k, z))
            match(p, a, b, 0.036)
    match(p, (-0.330, -0.120, 0.020), (-0.100, -0.300, 0.020), 0.036)
    match(p, (0.250, 0.150, 0.016), (0.300, -0.180, 0.150), 0.036)


def load_buttons(p):
    for i, (stuff, r) in enumerate((('red', 0.044), ('mother', 0.040), ('yellow', 0.036))):
        button(p, (0.003 * (i - 1), 0.002 * i, 0.013 * i), (0, 3 * (i - 1), 30 * i), r, stuff, 0.013)


def load_matches(p):
    for i, (y, z) in enumerate(((-0.014, 0.012), (0.012, 0.012), (-0.001, 0.032))):
        match(p, (-0.085, y, z), (0.095 - 0.008 * i, y + 0.002, z), 0.020)
    with p.one():
        for x in (-0.030, 0.030):
            p.add(tube([(x, 0.030 * math.cos(a), 0.021 + 0.026 * math.sin(a)) for a in spread(0, 2 * math.pi, 11)], 0.0045, 5), 'thread', smooth=80)


def book(p):
    """A story book: this one's."""
    wide, deep, high = 1.700, 1.190, 0.235
    with p.one():
        t = 0.030
        p.add(put(box(wide, deep, t), (0, 0, 0)), 'leatherRed', bevel=0.008, smooth=30)
        p.add(put(box(wide, deep, t), (0, 0, high - t)), 'leatherRed', bevel=0.008, smooth=30)
        back = [(-wide / 2 + 0.010, 0.0)] + [(-wide / 2 + 0.010 - 0.055 * math.sin(math.pi * u), high * u) for u in spread(0.06, 0.94, 9)] + [(-wide / 2 + 0.010, high)]
        inner = [(x + 0.030, min(max(z, 0.028), high - 0.028)) for x, z in back]
        p.add(put(slab(back + list(reversed(inner)), deep), (0, 0, 0)), 'leatherRed', smooth=60)
        for y in (-0.44, -0.22, 0.0, 0.22, 0.44):
            p.add(tube([(-wide / 2 + 0.006 - 0.058 * math.sin(math.pi * u), y, high * u) for u in spread(0.05, 0.95, 9)], 0.014, 6), 'leatherRed', smooth=80)
        p.add(put(box(wide - 0.090, deep - 0.080, high - 0.056), (0.015, 0, 0.028)), 'pages', smooth=30)
    with p.one():
        z = high + 0.001
        for k, w in ((0.0, 0.010), (0.045, 0.006)):
            x, y = wide / 2 - 0.080 - k, deep / 2 - 0.080 - k
            p.add(tube([(-x + 0.05, -y, z), (x, -y, z), (x, y, z), (-x + 0.05, y, z), (-x + 0.05, -y, z)], w, 4, flat=0.5), 'gold', smooth=30)
        p.add(put(letters('The Nutcracker', 0.205, 0.004), (0.030, 0.270, z), (-90, 0, 0)), 'gold', smooth=30)
        p.add(put(letters('and the Mouse King', 0.110, 0.004), (0.030, 0.130, z), (-90, 0, 0)), 'gold', smooth=30)
        # a crown, and two swords under it
        crown = [(-0.150, 0), (0.150, 0), (0.185, 0.150), (0.090, 0.070), (0.0, 0.175), (-0.090, 0.070), (-0.185, 0.150)]
        p.add(put(slab(crown, 0.004), (0.030, -0.110, z), (-90, 0, 0)), 'gold', smooth=30)
        for s in (1, -1):
            p.add(put(slab([(-0.016, -0.240), (0.016, -0.240), (0.012, 0.220), (0.0, 0.260), (-0.012, 0.220)], 0.004), (0.030, -0.230, z), (-90, 0, s * 62)), 'gold', smooth=30)
    with p.one():
        p.add(tube([(0.500, -deep / 2 + 0.060, 0.130), (0.500, -deep / 2 - 0.040, 0.110), (0.520, -deep / 2 - 0.120, 0.020), (0.560, -deep / 2 - 0.230, 0.006)], [0.030, 0.030, 0.030, 0.032], 4, flat=0.15), 'satin', smooth=60)


def cube(p):
    """An alphabet block larger than those they build with."""
    lettered(p, (0, 0, 0), 0.690, (0, 0, 0), 'blue', 'MKNZ')
    with p.one():
        star(p, (0, 0, 0.692), 0.250, 'red', (-90, 0, 0), 0.016)


def rubber_ball(p):
    r = 0.480
    dyes = ('red', 'white', 'blue', 'white', 'yellow', 'white')
    n = 6
    with p.one(), p.at((0, 0, r), (24, 0, 10)):
        for i, stuff in enumerate(dyes):
            a0, a1 = 2 * math.pi * i / n, 2 * math.pi * (i + 1) / n

            def gore(u, v, a0=a0, a1=a1):
                a, b = a0 + (a1 - a0) * u, -math.pi / 2 + 0.16 + (math.pi - 0.32) * v
                seam = 1 - 0.006 * (abs(2 * u - 1) ** 12)
                return Vector((r * seam * math.cos(b) * math.cos(a), r * seam * math.cos(b) * math.sin(a), r * seam * math.sin(b)))
            us, vs = spread(0, 1, 9), spread(0, 1, 17)
            p.add(sheet_of(gore, us, vs), stuff, smooth=80, open_=True)
        for s in (1, -1):
            p.add(put(lathe([(r * 0.185, 0.0), (r * 0.10, r * 0.012), (0.0005, r * 0.016)], 20), (0, 0, s * r * 0.984), (0 if s > 0 else 180, 0, 0)), 'red', smooth=80)


def sheet_of(surface, us, vs):
    """A surface as a sheet, seen from the side u x v points to."""
    import bmesh
    bm = bmesh.new()
    grid = [[bm.verts.new(surface(u, v)) for u in us] for v in vs]
    for low, high in zip(grid, grid[1:]):
        for i in range(len(us) - 1):
            bm.faces.new((low[i], low[i + 1], high[i + 1], high[i]))
    return bm


def crayon(p):
    with p.one(), p.at((-0.930, 0, 0.098), (0, 90, 0)):
        p.add(lathe([(0.088, 0), (0.092, 0.010), (0.092, 1.640), (0.070, 1.652), (0.040, 1.800), (0.032, 1.830), (0.0005, 1.840)], 20), 'crayon', smooth=40)
        p.add(cup([(0.092, 0.190), (0.098, 0.192), (0.098, 1.480), (0.092, 1.482)], 20), 'labelBlue', smooth=40)
        for z in (0.230, 1.380):
            p.add(cup([(0.0985, z), (0.0992, z + 0.002), (0.0992, z + 0.040), (0.0985, z + 0.042)], 20), 'ink', smooth=40)
    with p.one():
        p.add(flat_round(letters('MIDNIGHT  BLUE', 0.105, 0.003), 0.1012), 'ink', smooth=30)


dye('labelBlue', (0.180, 0.330, 0.700), vein=(0.14, 0.26, 0.60), edge=(0.62, 0.70, 0.82), dirt=(0.03, 0.06, 0.14), rough=0.75, wear=0.9, bump=0.06)


def flat_round(bm, r):
    """Letters that stand on -y, wound over a stick that lies along x, on its upper front."""
    import bmesh
    bmesh.ops.triangulate(bm, faces=bm.faces)
    for v in bm.verts:
        a, q = v.co.z / r + 0.75, r - v.co.y
        v.co = Vector((v.co.x - 0.10, -q * math.cos(a), 0.098 + q * math.sin(a)))
    return bm


def camp(p):
    """A cotton reel, that stands where one gets something out of holding it."""
    with p.one():
        turned(p, (0, 0, 0), [(0.330, 0), (0.340, 0.012), (0.330, 0.046), (0.230, 0.066), (0.215, 0.080), (0.215, 0.250), (0.230, 0.264), (0.330, 0.284), (0.340, 0.318), (0.330, 0.330), (0.060, 0.330), (0.050, 0.310), (0.0005, 0.308)], 'beech', n=36, smooth=36)
        turned(p, (0, 0, 0), [(0.210, 0.074), (0.296, 0.086), (0.306, 0.165), (0.296, 0.244), (0.210, 0.256)], 'goldThread', n=36, smooth=70)
    with p.one():
        p.add(tube([(0.300, -0.060, 0.120), (0.345, -0.120, 0.030), (0.420, -0.130, 0.008), (0.470, -0.050, 0.008), (0.440, 0.060, 0.008), (0.520, 0.130, 0.008)], 0.008, 5), 'goldThread', smooth=80)
        p.add(tube([(0.340, 0.030, 0.334), (0.120, -0.180, 0.340), (-0.170, -0.300, 0.336)], [0.003, 0.009, 0.001], 6), 'tin', smooth=80)


def standard(p):
    """The flag on a reel: white, for the game dyes it."""
    with p.one():
        rod(p, (0, 0, -0.040), (0, 0, 0.690), 0.010, 'tin', 7)
        p.add(put(ball(0.030, n=12, m=8), (0, 0, 0.700)), 'cloth', smooth=80)
        us, vs = spread(0, 1, 11), spread(0, 1, 5)
        rows = [[Vector((0.012 + 0.300 * u, 0.026 * math.sin(6.2 * u) * u ** 0.5, 0.660 - 0.190 * v + 0.030 * u * (0.5 - v) - (0.045 * between(0.25, 0.0, abs(v - 0.5)) * between(0.8, 1.0, u) * -1))) for u in us] for v in vs]
        loops = [[r[i] for r in rows] + [r[i] + Vector((0, 0.005, 0)) for r in reversed(rows)] for i in range(len(us))]
        p.add(rings(loops), 'cloth', smooth=60)


def bullet(p):
    with p.one():
        p.add(put(lathe([(0.014, -0.022), (0.018, -0.016), (0.021, 0.018), (0.018, 0.022), (0.0005, 0.022)], 12), (0, 0, 0), (90, 0, 0)), 'cork', smooth=50)


def pebble(p):
    p.add(ball(0.030, 0.026, 0.024, 10, 7), 'stone', smooth=80)


def cannonball(p):
    p.add(ball(0.055, n=18, m=12), 'marble', smooth=80)


# ---- the toy train

def engine(p):
    """Runs to -y, its wheels on z = 0.045: on the rails."""
    with p.at((0, 0, 0.045)):
        with p.one():
            p.add(put(box(0.250, 0.720, 0.040), (0, 0.020, 0.090)), 'red', bevel=0.006, smooth=30)
            p.add(put(lathe([(0.0005, -0.360), (0.098, -0.350), (0.112, -0.335), (0.112, 0.110), (0.100, 0.120)], 22), (0, 0, 0.235), (-90, 0, 0)), 'green', smooth=45)
            for y in (-0.300, -0.140, 0.020):
                p.add(put(cup([(0.112, 0.0), (0.117, 0.004), (0.117, 0.022), (0.112, 0.026)], 22), (0, y, 0.235), (-90, 0, 0)), 'brass', smooth=45)
            turned(p, (0, -0.250, 0.330), [(0.040, 0), (0.034, 0.020), (0.030, 0.100), (0.056, 0.150), (0.060, 0.165), (0.040, 0.165), (0.0005, 0.120)], 'iron', n=16)
            turned(p, (0, -0.070, 0.338), [(0.046, 0), (0.046, 0.020), (0.036, 0.050), (0.0005, 0.062)], 'brass', n=16)
            turned(p, (0, -0.355, 0.235), [(0.044, 0), (0.048, 0.010), (0.038, 0.018), (0.0005, 0.018)], 'glowing', (90, 0, 0), n=16)
        with p.one():
            for s in (1, -1):
                p.add(put(box(0.016, 0.230, 0.130), (s * 0.117, 0.235, 0.130)), 'green', bevel=0.003, smooth=30)
                for y in (0.130, 0.342):
                    p.add(put(box(0.016, 0.018, 0.150), (s * 0.117, y, 0.255)), 'green', smooth=30)
            p.add(put(box(0.250, 0.016, 0.275), (0, 0.128, 0.130)), 'green', bevel=0.003, smooth=30)
            for s in (1, -1):
                p.add(put(lathe([(0.032, 0), (0.0005, 0.002)], 12), (s * 0.060, 0.119, 0.345), (90, 0, 0)), 'glowing', smooth=40)

            def top(u, v):
                x = (u - 0.5) * 0.300
                return Vector((x, 0.100 + 0.270 * v, 0.425 - 1.4 * x * x))
            p.add(shell(top, spread(0, 1, 9), (0, 1), 0.016), 'red', smooth=50)
            for s in (1, -1):
                p.add(put(lathe([(0.030, 0), (0.030, 0.050), (0.0005, 0.052)], 12), (s * 0.075, -0.342, 0.110), (90, 0, 0)), 'iron', smooth=50)
        with p.one():
            for y, r in ((-0.230, 0.068), (-0.060, 0.068), (0.200, 0.092)):
                for s in (1, -1):
                    with p.at((s * 0.128, y, r), (0, 90 * s, 0)):
                        p.add(lathe([(r * 0.80, -0.012), (r, -0.012), (r, 0.012), (r * 0.80, 0.014), (r * 0.76, 0.004), (r * 0.30, 0.004), (r * 0.26, 0.020), (0.0005, 0.022)], 18), 'red' if r > 0.07 else 'iron', smooth=40)
                        for k in range(6):
                            a = math.pi / 3 * k
                            p.add(tube([(r * 0.2 * math.cos(a), r * 0.2 * math.sin(a), 0.006), (r * 0.8 * math.cos(a), r * 0.8 * math.sin(a), 0.006)], 0.007, 5), 'yellow', smooth=60)
            for s in (1, -1):
                rod(p, (s * 0.156, -0.230, 0.068), (s * 0.156, 0.200, 0.068), 0.010, 'tin', 6)
        with p.one():
            # the key that winds it, in its side
            with p.at((0.112, 0.0, 0.260), (0, 90, 0)):
                turned(p, (0, 0, 0), [(0.016, 0), (0.014, 0.060)], 'gold', n=10)
                for s in (1, -1):
                    p.add(tube([(0.034 * math.sin(a), s * (0.040 + 0.034 * math.cos(a)), 0.066) for a in spread(0, 2 * math.pi, 15)], 0.010, 6), 'gold', smooth=80)


def wagon(p):
    """An open one, with what a child has put in it."""
    with p.at((0, 0, 0.045)):
        with p.one():
            p.add(put(box(0.240, 0.460, 0.034), (0, 0, 0.090)), 'yellow', bevel=0.005, smooth=30)
            for s in (1, -1):
                p.add(put(box(0.016, 0.426, 0.120), (s * 0.112, 0, 0.124)), 'blue', bevel=0.003, smooth=30)
                p.add(put(box(0.208, 0.016, 0.120), (0, s * 0.222, 0.124)), 'blue', bevel=0.003, smooth=30)
                p.add(put(box(0.262, 0.018, 0.016), (0, s * 0.222, 0.240)), 'yellow', bevel=0.003, smooth=30)
                p.add(put(box(0.018, 0.424, 0.016), (s * 0.122, 0, 0.240)), 'yellow', bevel=0.003, smooth=30)
            rod(p, (0, 0.230, 0.100), (0, 0.320, 0.100), 0.010, 'iron', 6)
            for y in (-0.140, 0.140):
                for s in (1, -1):
                    with p.at((s * 0.112, y, 0.060), (0, 90 * s, 0)):
                        p.add(lathe([(0.060, -0.012), (0.060, 0.010), (0.046, 0.012), (0.042, 0.004), (0.016, 0.004), (0.014, 0.016), (0.0005, 0.017)], 16), 'red', smooth=40)
        rng = random.Random(2)
        for i in range(9):
            button(p, (0.150 * (rng.random() - 0.5), 0.34 * (rng.random() - 0.5), 0.160 + 0.020 * (i % 4)), (30 * (rng.random() - 0.5), 30 * (rng.random() - 0.5), 90 * rng.random()), 0.045 + 0.016 * rng.random(), BUTTONS[i % 8])
        block(p, (0.020, -0.100, 0.180), (0.120, 0.120, 0.120), 'beech', (8, 12, 28), bevel=0.008)


def rails(p):
    """A block of straight track along y."""
    for i in range(4):
        p.add(put(box(0.420, 0.085, 0.022), (0, -0.375 + 0.25 * i, 0)), 'oak', bevel=0.004, smooth=30)
    for s in (1, -1):
        p.add(put(slab([(-0.022, 0.020), (0.022, 0.020), (0.022, 0.026), (0.007, 0.030), (0.010, 0.046), (-0.010, 0.046), (-0.007, 0.030), (-0.022, 0.026)], 1.0), (s * 0.128, 0, 0)), 'rail', smooth=30)


def bend(p):
    """A quarter of a round of track, one block about the origin: from +x, where it runs along y, to +y."""
    r = 1.0
    for i in range(6):
        a = math.pi / 2 * (i + 0.5) / 6
        p.add(put(box(0.420, 0.085, 0.022), (r * math.cos(a), r * math.sin(a), 0), (0, 0, math.degrees(a))), 'oak', bevel=0.004, smooth=30)
    profile = [(-0.022, 0.020), (0.022, 0.020), (0.022, 0.026), (0.007, 0.030), (0.010, 0.046), (-0.010, 0.046), (-0.007, 0.030), (-0.022, 0.026)]
    for s in (1, -1):
        q = r + s * 0.128
        p.add(rings([[Vector(((q + x) * math.cos(a), (q + x) * math.sin(a), z)) for x, z in profile] for a in spread(0, math.pi / 2, 17)]), 'rail', smooth=30)


ALL = {'buttons': buttons, 'matches': matches, 'load_buttons': load_buttons, 'load_matches': load_matches, 'book': book, 'block': cube, 'ball': rubber_ball,
       'crayon': crayon, 'camp': camp, 'flag': standard, 'bullet': bullet, 'pebble': pebble, 'cannonball': cannonball,
       'engine': engine, 'wagon': wagon, 'rails': rails, 'bend': bend}
RES = {'load_buttons': 128, 'load_matches': 128, 'bullet': 64, 'pebble': 64, 'cannonball': 64, 'flag': 256, 'book': 1024}
