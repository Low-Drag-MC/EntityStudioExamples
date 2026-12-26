"""The knight of a set of chess: a horse to the shoulders, on a base that is heavy, in blue cloth with a fringe of gold."""
import math

from mathutils import Matrix, Vector

from kit import ball, between, curved, dye, lathe, paint, place, put, ring_of, rings, shell, spread, swept, tube
from sewing import Skin, facing, glass_eye, patch, ribbon

WHITE, NOSE = (0.760, 0.720, 0.650), (0.560, 0.420, 0.390)
dye('horse_plush', WHITE, rough=0.85, kind='plush', bump=0.5, painted=True, vein=(0.75, 0.72, 0.70), dirt=(0.42, 0.36, 0.32), wear=0.0)
dye('horse_pink', (0.780, 0.480, 0.440), rough=0.8, kind='felt', bump=0.25)
dye('horse_mane', (0.045, 0.110, 0.400), vein=(0.02, 0.05, 0.22), rough=0.85, kind='cloth', bump=0.5, scale=1.2)
dye('horse_cloth', (0.030, 0.090, 0.380), rough=0.55, kind='cloth', bump=0.2, scale=2.0)
dye('horse_red', (0.600, 0.025, 0.035), rough=0.42, kind='cloth', bump=0.15, scale=2.0)
dye('horse_gold', (0.900, 0.610, 0.200), rough=0.26, metal=0.88, bump=0.02)
dye('horse_silver', (0.700, 0.730, 0.780), rough=0.30, metal=0.8, bump=0.04)
dye('horse_wood', (0.700, 0.600, 0.440), rough=0.16, bump=0.02, wear=0.3)

# the neck and the head by their middle line: place, half breadth, half depth
NECK = [((0, 0.000, 0.42), 0.300, 0.300), ((0, 0.000, 0.56), 0.290, 0.290), ((0, 0.010, 0.76), 0.235, 0.260), ((0, 0.035, 0.98), 0.205, 0.245), ((0, 0.060, 1.18), 0.190, 0.230), ((0, 0.065, 1.36), 0.185, 0.215), ((0, 0.075, 1.50), 0.165, 0.180), ((0, 0.080, 1.58), 0.08, 0.09)]
HEAD = [((0, 0.200, 1.50), 0.060, 0.080), ((0, 0.170, 1.525), 0.150, 0.170), ((0, 0.080, 1.555), 0.205, 0.225), ((0, -0.040, 1.535), 0.205, 0.220), ((0, -0.160, 1.490), 0.170, 0.180), ((0, -0.270, 1.440), 0.142, 0.148), ((0, -0.370, 1.395), 0.148, 0.140),
        ((0, -0.440, 1.365), 0.128, 0.115), ((0, -0.475, 1.350), 0.060, 0.055)]


def white(p, n):
    k = between(-0.30, -0.44, p.y) * between(1.30, 1.40, p.z)
    return tuple(a + (b - a) * k for a, b in zip(WHITE, NOSE))


def standing(p):
    """The neck grows out of its base and into its head."""
    low = between(0.62, 0.46, p.z)
    high = between(1.20, 1.42, p.z)
    return {'base': low, 'neck': (1 - low) * (1 - high), 'head': high}


def model(parts):
    parts.add(lathe(curved([(0.0005, 0.0), (0.440, 0.0), (0.440, 0.0), (0.480, 0.040), (0.485, 0.110), (0.455, 0.165), (0.400, 0.185), (0.400, 0.185), (0.390, 0.215), (0.410, 0.250), (0.385, 0.290), (0.340, 0.305), (0.340, 0.305), (0.310, 0.345), (0.300, 0.400), (0.320, 0.430), (0.0005, 0.450)], 3), 40),
              'horse_wood', 'base', smooth=50)
    for r, z, thick in ((0.402, 0.190, 0.018), (0.345, 0.302, 0.014)):
        parts.add(ring_of([(math.cos(t) * r, math.sin(t) * r, z) for t in [2 * math.pi * i / 36 for i in range(36)]], thick, 6), 'horse_gold', 'base', smooth=180)

    neck, head = swept(NECK, 28), swept(HEAD, 26)
    chest, face = Skin(neck), Skin(head)
    parts.add(paint(neck, white), 'horse_plush', standing, smooth=180)
    parts.add(paint(head, white), 'horse_plush', 'head', smooth=180)

    # the blue cloth, its hem in points
    def cloth(u, v):
        a = 360 * u
        point = 0.5 - 0.5 * math.cos(math.radians(a) * 9)
        z = 0.90 + 0.10 * math.cos(math.radians(a)) * -1 - v * (0.43 + 0.075 * (point - 0.5) - 0.10 * math.cos(math.radians(a)))
        p, n = chest.round(a, max(z, 0.44), 0, 0.02)
        return p + n * (0.022 + 0.045 * v * v + 0.010 * v * math.sin(math.radians(a) * 9)) + Vector((0, 0, min(0.0, z - 0.44)))
    parts.add(shell(cloth, spread(1, 0, 55), spread(0, 1, 9), 0.018), 'horse_cloth', standing, smooth=70)
    hem = [cloth(u, 1.0) for u in spread(0, 1, 73)[:-1]]
    parts.add(ring_of(hem, 0.017, 6), 'horse_gold', 'base', smooth=180)
    for i in range(0, 72, 4):
        p = hem[i]
        parts.add(put(ball(0.018, 0.018, 0.030, 8, 6), p + Vector((0, 0, -0.034))), 'horse_gold', 'base', smooth=180)
    parts.add(ring_of([cloth(u, 0.0) + Vector((0, 0, 0.004)) for u in spread(0, 1, 37)[:-1]], 0.020, 6), 'horse_gold', 'neck', smooth=180)
    p, n = cloth(0.0, 0.52), Vector((0, -1, 0.15))
    star = [(math.sin(math.pi * i / 5) * (0.105 if i % 2 == 0 else 0.046), math.cos(math.pi * i / 5) * (0.105 if i % 2 == 0 else 0.046)) for i in range(10)]
    parts.add(rings([[(x, 0.012, z) for x, z in star], [(x, -0.012, z) for x, z in star]]), 'horse_gold', {'base': 0.5, 'neck': 0.5}, at=facing(p + Vector((0, -0.020, 0)), n), smooth=30)

    # its face
    glass_eye(parts, face, (0.200, -0.075, 1.575), 0.058, 'head', deep=0.62, normal=(0.86, -0.48, 0.18))
    for s in (1, -1):
        p, n = face.near((s * 0.200, -0.075, 1.575))
        f = facing(p, (0.86 * s, -0.48, 0.18))
        parts.add(tube([f @ Vector((-0.070, -0.016, 0.030)), f @ Vector((0, -0.046, 0.066)), f @ Vector((0.070, -0.016, 0.022))], [0.008, 0.017, 0.008], 6), 'horse_plush_lid', 'head', smooth=80)
        p, n = face.near((s * 0.085, -0.460, 1.400))
        parts.add(ball(0.026, 0.012, 0.034, 10, 7), 'horse_pink', 'head', at=facing(p, n, s * 24), smooth=180)
        parts.add(ball(0.013, 0.010, 0.020, 8, 6), 'dark_thread', 'head', at=facing(p + n * 0.006, n, s * 24), smooth=180)
    smile = [face.near((x, -0.455 + 1.9 * x * x, 1.310 + 0.8 * abs(x) ** 1.4)) for x in spread(-0.14, 0.14, 13)]
    parts.add(tube([p + n * 0.002 for p, n in smile], 0.0085, 5), 'dark_thread', 'head', smooth=80)

    # ears
    leaf = [(-0.050, 0.0), (0.050, 0.0), (0.062, 0.09), (0.036, 0.19), (0.0, 0.245), (-0.036, 0.19), (-0.062, 0.09)]
    for stuff, k, off, thick in (('horse_mane_white', 1.0, 0.0, 0.020), ('horse_pink', 0.66, -0.016, 0.012)):
        flat = rings([[(x * k, off + thick - 3.2 * x * x * k, 0.02 + z * (k if k < 1 else 1)) for x, z in leaf], [(x * k, off - thick - 3.2 * x * x * k, 0.02 + z * (k if k < 1 else 1)) for x, z in leaf]])
        parts.add(flat, stuff, 'head', at=place((0.115, 0.095, 1.690), (-6, 14, 12)), smooth=60, mirror=True)

    # a plate of silver on its brow, and a bridle
    plate = patch(face, [(0.0, 0.10), (0.075, 0.075), (0.080, -0.02), (0.048, -0.15), (0.0, -0.21), (-0.048, -0.15), (-0.080, -0.02), (-0.075, 0.075)], 0.020, Matrix.Translation((0, -0.16, 1.70)) @ Matrix.Rotation(math.radians(-68), 4, 'X'), steps=(0.0, 0.6, 0.9, 1.0))
    parts.add(plate, 'horse_silver', 'head', smooth=50)
    p, n = face.ray((0, -0.14, 3), (0, 0, -1))
    parts.add(put(ball(0.030, 0.030, 0.020, 12, 8), p + n * 0.022), 'horse_gold', 'head', smooth=180)
    for y, z, tilt in ((-0.300, 1.430, 24), (0.050, 1.560, 14)):
        hoop = []
        for t in [2 * math.pi * i / 28 for i in range(28)]:
            f = Matrix.Translation((0, y, z)) @ Matrix.Rotation(math.radians(-tilt), 4, 'X')
            way = f.to_3x3() @ Vector((math.cos(t), 0, math.sin(t)))
            hit, n = face.ray(Vector((0, y, z)) + way * 2, -way)
            hoop.append(hit + n * 0.010)
        parts.add(ring_of(hoop, 0.021, 6, 0.6), 'horse_red', 'head', smooth=80)
    for s in (1, -1):
        a, m0 = face.near((s * 0.16, -0.290, 1.425))
        b, m1 = face.near((s * 0.21, 0.010, 1.470))
        mid, m2 = face.near((a + b) / 2)
        parts.add(tube([a + m0 * 0.010, mid + m2 * 0.010, b + m1 * 0.010], 0.019, 6), 'horse_red', 'head', smooth=80)
        parts.add(ball(0.034, 0.018, 0.034, 12, 8), 'horse_gold', 'head', at=facing(a + m0 * 0.018, m0), smooth=180)

    # the mane is wool, in locks; behind it swings
    rng = parts.rng
    for i in range(13):
        t = i / 12
        z = 1.72 - 0.78 * t
        root, n = (face if z > 1.50 else chest).ray((0, 3, z), (0, -1, 0))
        root = root or face.near((0, 0.3, z))[0]
        for side in (-1, 1):
            out = Vector((side * 0.55, 1.0, 0.25)).normalized()
            long = 0.19 + 0.05 * math.sin(math.pi * t)
            a = root + Vector((side * 0.022, -0.035, 0))
            lock = [a, a + out * long * 0.42 + Vector((0, 0, 0.012)), a + out * long * 0.62 + Vector((side * 0.02, 0.01, -long * 0.42)), a + out * long * 0.50 + Vector((side * rng.uniform(0, 0.03), 0.01, -long * 0.95))]
            parts.add(tube(lock, [0.034, 0.050, 0.046, 0.016], 8), 'horse_mane', hangs, smooth=180)
    p, n = face.ray((0, 0.05, 3), (0, 0, -1))
    for side, lean in ((-1, 0.10), (0, 0.0), (1, 0.09)):
        a = p + Vector((side * 0.035, 0.04, -0.02))
        parts.add(tube([a, a + Vector((side * 0.035, -0.07, 0.065)), a + Vector((side * 0.055, -0.155, 0.030)), a + Vector((side * 0.045 + 0.01, -0.215, -0.030 - lean * 0.2))], [0.036, 0.046, 0.040, 0.012], 8), 'horse_mane', 'head', smooth=180)
    p, n = cloth(0.36, 0.55), Vector((math.sin(math.radians(130)), -math.cos(math.radians(130)), 0))
    ribbon(parts, p + n * 0.01, n, 'base')


dye('horse_plush_lid', (0.660, 0.610, 0.540), rough=0.8, kind='felt', bump=0.2)
dye('horse_mane_white', WHITE, rough=0.85, kind='plush', bump=0.4, wear=0.0)


def hangs(p):
    free = between(0.215, 0.300, p.y)
    top = between(1.36, 1.50, p.z)
    return {'neck': (1 - free) * (1 - top), 'head': (1 - free) * top + free * between(1.42, 1.56, p.z), 'mane': free * (1 - between(1.42, 1.56, p.z))}
