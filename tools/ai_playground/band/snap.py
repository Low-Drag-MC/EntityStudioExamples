"""The bassist: Old Snap, a broad old crocodile in a bowler hat and round dark glasses. His upright bass was a rowing boat once, its
neck is the oar.
"""
import math
import random

from mathutils import Matrix, Vector

from body import Human
from kit import (ball, between, box, chain, dye, flesh, hollow, hull, lathe, lerp, loft, moved, near, oval, paint, petal, place, put, rings, shell, slab, spread, toward, tube)

SHOULDER, ELBOW, WRIST = 1.470, 1.060, 0.660
ARM_X = 0.405
JAW = Vector((0, 0.02, 1.800))

# the bass: its peg's foot, which way its neck runs, and out of its face
AT, NECK, FACE = Vector((0.080, -0.670, 0.0)), Vector((0.255, 0.165, 1.0)).normalized(), Vector((-0.10, -1, 0.10))
FACE = (FACE - NECK * FACE.dot(NECK)).normalized()
SIDE = NECK.cross(FACE)
BASS = Matrix.Translation(AT) @ Matrix((SIDE, -FACE, NECK)).transposed().to_4x4()


def _bones():
    extra = [
        ('jaw', JAW, (0, -0.60, 1.74), 'head'),
        ('hat', (0, 0.045, 2.045), (0, 0.045, 2.25), 'head'),
        ('bass', AT, AT + NECK * 0.5, 'root'),
        ('tail1', (0, 0.30, 0.74), (0, 0.66, 0.44), 'hips'),
        ('tail2', (0, 0.66, 0.44), (0.10, 1.05, 0.20), 'tail1'),
        ('tail3', (0.10, 1.05, 0.20), (0.42, 1.52, 0.10), 'tail2'),
    ]
    for side, s in (('.L', 1), ('.R', -1)):
        a = s * ARM_X
        extra += [
            ('fing' + side, (a, -0.005, WRIST - 0.090), (a, -0.005, WRIST - 0.165), 'hand' + side),
            ('tips' + side, (a, -0.005, WRIST - 0.165), (a, -0.005, WRIST - 0.250), 'fing' + side),
            ('thumb' + side, (a, -0.055, WRIST - 0.045), (a, -0.115, WRIST - 0.120), 'hand' + side),
        ]
    return extra


BODY = Human(hip=0.660, hip_x=0.215, knee=0.380, ankle=0.100, waist=0.840, chest=1.100, neck=1.560, head=1.680, top=2.100,
             shoulder_x=ARM_X, shoulder=SHOULDER, elbow=ELBOW, wrist=WRIST, fist=0.105, clav=0.15, extra=_bones())

OLIVE, MOSS, CREAM, DEEP = (0.110, 0.175, 0.040), (0.200, 0.270, 0.070), (0.700, 0.610, 0.290), (0.035, 0.066, 0.018)
dye('skin', (1, 1, 1), vein=(0.45, 0.52, 0.42), dirt=(0.22, 0.26, 0.20), rough=0.48, kind='skin', spots=5.0, spotted=0.5, scales=24.0, bump=0.55, scale=2.0, wear=0.35, round=0.004)
dye('scute', (0.060, 0.092, 0.024), vein=(0.030, 0.048, 0.012), edge=(0.300, 0.340, 0.130), rough=0.55, bump=0.3, scale=3.0)
dye('mouth', (0.50, 0.110, 0.110), vein=(0.30, 0.04, 0.05), rough=0.4, bump=0.1, clear=True)
dye('tongue', (0.80, 0.27, 0.27), vein=(0.62, 0.16, 0.16), rough=0.4, bump=0.2, clear=True)
dye('tooth', (0.90, 0.84, 0.66), edge=(1.0, 0.97, 0.88), dirt=(0.45, 0.34, 0.16), rough=0.28, bump=0.05)
dye('gold', (0.92, 0.60, 0.16), vein=(0.70, 0.40, 0.08), edge=(1.0, 0.86, 0.50), dirt=(0.25, 0.13, 0.03), rough=0.22, metal=1.0, bump=0.04)
dye('lens', (0.010, 0.012, 0.022), edge=(0.03, 0.04, 0.07), rough=0.05, bump=0.0)
dye('bowler', (0.028, 0.024, 0.026), vein=(0.014, 0.012, 0.014), edge=(0.12, 0.105, 0.105), rough=0.75, kind='cloth', scale=2.0, bump=0.1)
dye('band', (0.40, 0.030, 0.045), vein=(0.24, 0.012, 0.022), edge=(0.66, 0.15, 0.15), rough=0.45, kind='cloth', scale=2.4)
dye('waistcoat', (0.330, 0.022, 0.050), vein=(0.200, 0.010, 0.026), edge=(0.780, 0.420, 0.150), dirt=(0.080, 0.004, 0.010), rough=0.55, kind='spots', period=17.0, bump=0.15)
dye('piping', (0.780, 0.500, 0.160), rough=0.5)
dye('shirt', (0.800, 0.760, 0.660), vein=(0.200, 0.290, 0.420), edge=(0.95, 0.93, 0.88), dirt=(0.32, 0.29, 0.24), rough=0.85, kind='stripes', period=0.042, axis='X')
dye('claw', (0.055, 0.045, 0.036), edge=(0.30, 0.26, 0.20), rough=0.3)
dye('paint', (0.560, 0.036, 0.026), vein=(0.420, 0.020, 0.016), edge=(0.46, 0.27, 0.12), dirt=(0.12, 0.008, 0.006), rough=0.38, kind='wood', bump=0.20, scale=0.8)
dye('white', (0.820, 0.780, 0.670), vein=(0.62, 0.56, 0.44), edge=(0.46, 0.29, 0.14), dirt=(0.26, 0.21, 0.14), rough=0.42, kind='wood', bump=0.2)
dye('deck', (0.620, 0.330, 0.115), vein=(0.36, 0.155, 0.045), edge=(0.84, 0.58, 0.30), rough=0.30, kind='wood', bump=0.08, scale=0.8)
dye('oar', (0.460, 0.240, 0.090), vein=(0.25, 0.11, 0.035), edge=(0.72, 0.48, 0.25), rough=0.40, kind='wood', bump=0.12)
dye('ebony', (0.030, 0.020, 0.018), edge=(0.12, 0.09, 0.08), rough=0.35)
dye('string', (0.75, 0.90, 1.0), rough=0.3, kind='glow', glow=0.8, clear=True)

BELLY = [((0, -0.02, 1.00), (0.440, 0.400, 0.470)), ((0, 0.0, 1.36), (0.400, 0.315, 0.350))]
TORSO = hull(BELLY)


def grin(x, y):
    """How high the line of his mouth is: it waves along the snout and turns up at its corner."""
    return 1.795 + 0.017 * math.sin((y + 0.10) * 13.0) * between(-0.10, -0.25, y) + 0.050 * between(-0.22, 0.02, y)


def coloured(p, n):
    under = between(0.20, -0.60, n.z)
    front = between(-0.05, -0.30, p.y) * between(1.60, 1.45, p.z) * between(0.42, 0.24, abs(p.x))
    snout = 0.75 * between(1.86, 1.78, p.z) * between(1.62, 1.70, p.z)
    pale = max(under * (0.75 if p.z > 1.6 else 0.9), front, snout)
    over = lerp(MOSS, OLIVE, between(0.25, 0.75, n.z) if p.z > 1.62 else between(-0.10, 0.15, p.y))
    return lerp(lerp(over, DEEP, 0.55 * between(0.15, 0.40, p.y)), CREAM, pale)


def model(parts):
    rng = random.Random(5)
    _head(parts, rng)
    _trunk(parts, rng)
    _clothes(parts, rng)
    for side, s in (('.L', 1), ('.R', -1)):
        _arm(parts, side, s)
        _leg(parts, side, s)
    _bass(parts)


def _head(parts, rng):
    def snout(z, r0, r1, flat, y1=-0.80):
        path = [Vector((0, y, z + dz)) for y, dz in ((0.06, 0), (-0.12, 0), (-0.30, -0.012), (-0.50, -0.018), (-0.68, -0.010), (y1, 0.0))]
        return tube(path, [r0, r0, lerp((r0,), (r1,), 0.45)[0], lerp((r0,), (r1,), 0.80)[0], r1 * 1.02, r1 * 0.92], 24, flat=flat)
    forms = [put(ball(0.232, 0.250, 0.175, 24, 14), (0, 0.0, 1.895)), snout(1.845, 0.200, 0.128, 0.62), put(ball(0.128, 0.105, 0.080, 20, 12), (0, -0.775, 1.845))]
    for s in (1, -1):
        forms += [put(ball(0.046, 0.055, 0.040, 14, 10), (s * 0.052, -0.800, 1.905)), put(ball(0.088, 0.095, 0.080, 16, 10), (s * 0.118, -0.085, 2.020)),
                  put(ball(0.095, 0.150, 0.085, 16, 10), (s * 0.150, -0.02, 1.840))]
    top, edge = flesh(forms, 0.017, 6, 2600, lambda x, y: grin(x, y) + 0.003, over=True)
    parts.add(paint(top, coloured), 'skin', 'head', smooth=180)
    middle = Vector((0, -0.34, 1.80))
    parts.add(hollow(edge, 0.055, steps=(1.0, 0.95, 0.85, 0.6, 0.3, 0.0), middle=middle), 'mouth', 'head', smooth=80, open_=True)
    low = [snout(1.752, 0.185, 0.108, 0.52, -0.76), put(ball(0.200, 0.230, 0.135, 20, 12), (0, 0.02, 1.750))]
    jaw, rim = flesh(low, 0.017, 6, 1500, lambda x, y: grin(x, y) - 0.004 + 0.05 * between(0.05, 0.16, y))
    parts.add(paint(jaw, coloured), 'skin', 'jaw', smooth=180)
    parts.add(hollow(rim, -0.040, steps=(1.0, 0.95, 0.85, 0.6, 0.3, 0.0), middle=middle), 'mouth', 'jaw', smooth=80, open_=True)
    parts.add(loft([(0, 0, 0.0, 0.080, 0.014), (0, 0, 0.12, 0.078, 0.022), (0, 0, 0.36, 0.062, 0.020), (0, 0, 0.47, 0.030, 0.010)], 12), 'tongue', 'jaw', at=place((0, -0.10, 1.768), (90, 0, 0)),
              smooth=80)
    # ---- teeth along both edges, the lower between the upper; one is gold
    for points, up, bone, count, first in ((edge, -1, 'head', 15, 0.0), (rim, 1, 'jaw', 13, 0.5)):
        front = sorted((p for p in points if p.y < -0.16), key=lambda p: math.atan2(p.x, -(p.y + 0.45)))
        length = [0.0]
        for a, b in zip(front, front[1:]):
            length.append(length[-1] + (b - a).length)
        for i in range(count):
            want = length[-1] * (i + 0.5 + first * 0) / count
            k = max(j for j in range(len(length)) if length[j] <= want)
            p = front[k]
            inward = (middle - p)
            inward.z = 0
            root = p + inward.normalized() * 0.018 + Vector((0, 0, -up * 0.012))
            long = (0.062 if i % 3 else 0.082) * (1.0 if up < 0 else 0.85)
            tip = root + Vector((0, 0, up * long)) - inward.normalized() * 0.008
            parts.add(lathe([(0.0145, 0), (0.0135, long * 0.35), (0.008, long * 0.75), (0.0008, long)], 7), 'gold' if (up < 0 and i == 4) else 'tooth', bone, at=toward(root, tip), smooth=60)
    for s in (1, -1):
        parts.add(ball(0.016, 0.010, 0.010, 8, 6), 'lens', 'head', at=place((s * 0.050, -0.846, 1.922), (-35, 0, s * 25)))
        # ---- round dark glasses before the eyes
        at = place((s * 0.112, -0.182, 2.010), (80, 0, s * 9))
        parts.add(lathe([(0.0005, 0.018), (0.040, 0.014), (0.071, 0.004), (0.072, -0.002), (0.0005, -0.002)], 24), 'lens', 'head', at=at, smooth=60)
        ring = [Vector((0.074 * math.cos(a), 0.074 * math.sin(a), 0.002)) for a in spread(0, 2 * math.pi, 27)]
        parts.add(tube(ring, 0.0075, 6), 'gold', 'head', at=at, smooth=80)
        parts.add(tube([Vector((s * 0.185, -0.172, 2.015)), Vector((s * 0.222, -0.08, 2.020)), Vector((s * 0.215, 0.08, 2.005))], 0.0065, 6), 'gold', 'head', smooth=80)
        # brow ridges over them
        parts.add(tube([(s * 0.035, -0.150, 2.090), (s * 0.110, -0.176, 2.106), (s * 0.190, -0.125, 2.085)], [0.012, 0.022, 0.010], 8), 'scute', 'head', smooth=70)
    parts.add(tube([(-0.044, -0.190, 2.022), (0, -0.205, 2.034), (0.044, -0.190, 2.022)], 0.0075, 6), 'gold', 'head', smooth=80)
    # ---- the bowler, a little to one side
    at = place((0.012, 0.050, 2.055), (-7, 6, 0))
    brim = [(0.150, 0.0), (0.205, -0.002), (0.238, 0.010), (0.246, 0.026), (0.236, 0.026), (0.205, 0.012), (0.160, 0.014)]
    loops = [[Vector((r * math.cos(a), r * 1.10 * math.sin(a), z + 0.022 * math.cos(a) ** 2 * (r / 0.24) ** 2)) for a in [2 * math.pi * i / 36 for i in range(36)]] for r, z in brim]
    parts.add(rings(loops, close=True), 'bowler', 'hat', at=at, smooth=70)
    parts.add(loft([(0, 0, 0.004, 0.162, 0.178), (0, 0, 0.06, 0.164, 0.180), (0, 0, 0.115, 0.152, 0.167), (0, 0, 0.158, 0.118, 0.130), (0, 0, 0.180, 0.065, 0.072), (0, 0, 0.186, 0.004, 0.004)], 32), 'bowler', 'hat',
              at=at, smooth=80)
    parts.add(loft([(0, 0, 0.012, 0.166, 0.182), (0, 0, 0.014, 0.170, 0.186), (0, 0, 0.052, 0.170, 0.186), (0, 0, 0.054, 0.165, 0.181)], 32), 'band', 'hat', at=at, smooth=60)
    for i, (dx, long) in enumerate(((0.0, 0.17), (0.012, 0.13))):
        petal(parts, at @ Vector((-0.166 - dx * 0.4, 0.02 + dx, 0.03)), at.to_3x3() @ Vector((-0.25, 0.35, 1)), at.to_3x3() @ Vector((-1, 0, 0)), long, 0.040, 'band' if i else 'piping', 'hat', rng.random(),
              lift=0.1, curl=0.3, cup=0.3, rows=5)


def _curve(points, t):
    """A smooth curve through points, by their numbers."""
    points = [Vector(p) if len(p) > 1 else Vector((p[0], 0, 0)) for p in points]
    k = min(int(t), len(points) - 2)
    a, b = points[k], points[k + 1]
    before, after = points[max(k - 1, 0)], points[min(k + 2, len(points) - 1)]
    m0, m1, f = (b - before) / 2, (after - a) / 2, t - k
    return a * (2 * f ** 3 - 3 * f ** 2 + 1) + m0 * (f ** 3 - 2 * f ** 2 + f) + b * (-2 * f ** 3 + 3 * f ** 2) + m1 * (f ** 3 - f ** 2)


def _trunk(parts, rng):
    tail = [(0, 0.20, 0.80), (0, 0.48, 0.58), (0.0, 0.72, 0.40), (0.05, 0.94, 0.25), (0.15, 1.15, 0.155), (0.30, 1.36, 0.110), (0.44, 1.54, 0.085)]
    forms = [put(ball(*r, 28, 18), c) for c, r in BELLY]
    radii = [0.270, 0.210, 0.165, 0.125, 0.092, 0.058, 0.022]
    fine = [k * 0.25 for k in range(4 * (len(tail) - 1) + 1)]
    curve = lambda values, t: _curve(values, t)
    whole = tube([curve(tail, t) for t in fine], [curve([(r,) for r in radii], t)[0] for t in fine], 22)
    forms += [put(ball(0.205, 0.215, 0.250, 20, 12), (0, 0.015, 1.640)), put(ball(0.36, 0.33, 0.24, 20, 12), (0, 0.02, 0.76))]
    skin, _ = flesh(forms, 0.030, 6, 2400)
    of = near({'neck': ((0, 0.01, 1.62), (0, 0.01, 1.74), 0.20), 'chest': ((0, 0, 1.26), (0, 0, 1.46), 0.33), 'waist': ((0, 0, 0.98), (0, 0, 1.06), 0.40), 'hips': ((0, 0, 0.70), (0, 0.05, 0.82), 0.36),
               'tail1': ((0, 0.42, 0.62), (0, 0.66, 0.44), 0.18), 'tail2': ((0, 0.78, 0.36), (0.10, 1.05, 0.20), 0.12), 'tail3': ((0.18, 1.18, 0.15), (0.46, 1.56, 0.09), 0.05)}, 0.05)
    parts.add(paint(skin, coloured), 'skin', of, smooth=180)
    parts.add(paint(whole, coloured), 'skin', of, smooth=180)
    # scutes: two rows down his neck and tail
    for i in range(15):
        t = i / 14 * (len(tail) - 1.2)
        k = int(t)
        p = _curve(tail, t)
        ahead = (Vector(tail[k + 1]) - Vector(tail[k])).normalized()
        r = _curve([(v,) for v in radii], t)[0]
        side = ahead.cross(Vector((0, 0, 1))).normalized()
        up = side.cross(ahead).normalized()
        for s in ((1, -1) if t < 3.4 else (0,)):
            root = p + (up * math.cos(0.42 * s) + side * math.sin(0.42 * s)) * r * 0.97
            size = 0.055 * (0.45 + 0.55 * min(1, r / 0.18))
            parts.add(lathe([(size * 0.75, 0.0), (size * 0.42, size * 0.55), (0.002, size * 1.25)], 5, squash=0.45), 'scute', of, at=toward(root, root + up + side * 0.35 * s + ahead * 0.5), smooth=20)


def _clothes(parts, rng):
    spine = chain(('chest', 'waist', 'hips'), (1.20, 0.98, 0.78))

    def cloth(u, v, off=0.0):
        """u from one front edge round the back to the other; the opening is a V over a buttoned belly."""
        gap = 0.10 + 0.62 * between(1.24, 1.60, v) + 0.30 * between(0.86, 0.70, v)
        a = -math.pi / 2 + gap + u * (2 * math.pi - 2 * gap)
        p = TORSO(a, min(v, 1.52))
        c = Vector((0, 0, v))
        d = (Vector((p.x, p.y, v)) - c)
        k = 1 - 0.55 * between(1.52, 1.66, v)
        return c + d * k + d.normalized() * (0.036 + off)
    # the shirt under it shows in the V and at the arms
    parts.add(shell(lambda u, v: Vector((TORSO(u, min(v, 1.52)).x * (1 - 0.52 * between(1.50, 1.66, v)), TORSO(u, min(v, 1.52)).y * (1 - 0.40 * between(1.50, 1.66, v)), v))
                    + Vector((math.cos(u), math.sin(u), 0)) * 0.018, spread(-math.pi, math.pi, 41), spread(1.02, 1.655, 11), 0.010), 'shirt', spine, smooth=80)
    parts.add(shell(cloth, spread(0, 1, 45), spread(0.700, 1.640, 15), 0.018), 'waistcoat', spine, smooth=70)
    for u in (0.0, 1.0):
        parts.add(tube([cloth(u, v, 0.002) for v in spread(0.700, 1.640, 16)], 0.0105, 6), 'piping', spine, smooth=80)
    parts.add(tube([cloth(u, 0.700, 0.0) for u in spread(0, 1, 40)], 0.0105, 6), 'piping', spine, smooth=80)
    for z in (0.86, 0.96, 1.06, 1.16):
        p = cloth(0.998, z, 0.012)
        parts.add(lathe([(0.020, 0), (0.021, 0.006), (0.014, 0.012), (0.0005, 0.011)], 14), 'gold', spine, at=toward(p, p + Vector((0.15, -1, 0.0))))
    # a watch chain across his belly, from a button to the pocket
    a, b = cloth(0.985, 1.06, 0.022), cloth(0.860, 1.00, 0.022)
    drape = [a.lerp(b, t) + Vector((0, -0.028 * math.sin(math.pi * t), -0.070 * math.sin(math.pi * t))) for t in spread(0, 1, 12)]
    for i, (p, q) in enumerate(zip(drape, drape[1:])):
        parts.add(ball(0.0095, 0.0095, 0.0150, 8, 5), 'gold', 'waist', at=toward((p + q) / 2, q), smooth=60)
    parts.add(shell(lambda u, v: cloth(0.80 + 0.12 * u, v, 0.006), spread(0, 1, 5), (1.000, 1.022), 0.008), 'piping', 'waist')
    # ---- a bow tie
    for s in (1, -1):
        loops = [[Vector((s * w, -0.246 - 0.020 * math.sin(math.pi * w / 0.150) + d, 1.600 + h * k)) for k, d in ((-1, 0), (0, -0.022), (1, 0), (1, 0.016), (0, 0.026), (-1, 0.016))]
                 for w, h in ((0.014, 0.020), (0.060, 0.050), (0.125, 0.068), (0.150, 0.055))]
        parts.add(rings(loops), 'band', 'neck', smooth=50)
    parts.add(ball(0.029, 0.027, 0.029, 10, 7), 'band', 'neck', at=place((0, -0.262, 1.600)))


def _arm(parts, side, s):
    x = s * ARM_X
    bones = chain(('uarm' + side, 'farm' + side, 'hand' + side), (ELBOW + 0.05, ELBOW - 0.05, WRIST - 0.02))
    skin = [(x, -0.004, WRIST - 0.075, 0.040, 0.072), (x, 0, WRIST, 0.046, 0.058), (x, 0, WRIST + 0.12, 0.064, 0.072), (x, 0, ELBOW - 0.04, 0.074, 0.080), (x, 0, ELBOW + 0.12, 0.080, 0.086)]
    parts.add(paint(loft(skin, 16), coloured_arm(x, s)), 'skin', bones, smooth=80)
    sleeve = [(x, 0, ELBOW + 0.030, 0.098, 0.104), (x, 0, ELBOW + 0.040, 0.112, 0.118), (x, 0, ELBOW + 0.11, 0.124, 0.132), (x, 0, ELBOW + 0.22, 0.118, 0.134), (x - s * 0.02, 0, SHOULDER - 0.06, 0.122, 0.146),
              (x - s * 0.07, 0, SHOULDER + 0.045, 0.100, 0.130), (x - s * 0.15, 0, SHOULDER + 0.085, 0.060, 0.090)]
    parts.add(loft(sleeve, 24, wave=lambda a: 1 + 0.022 * math.sin(7 * a)), 'shirt', 'uarm' + side, smooth=70)
    hoop = [Vector((x + 0.104 * math.cos(a), 0.110 * math.sin(a), ELBOW + 0.050)) for a in spread(0, 2 * math.pi, 21)]
    parts.add(tube(hoop, 0.016, 7), 'band', 'uarm' + side, smooth=80)
    hand = 'hand' + side
    for i, y in enumerate((-0.058, -0.010, 0.038)):
        fan = (i - 1) * 0.018
        path = [(x, y * 0.8, WRIST - 0.070), (x + s * 0.004, y + fan * 0.4, WRIST - 0.125), (x, y + fan, WRIST - 0.180), (x - s * 0.004, y + fan * 1.6, WRIST - 0.225)]
        parts.add(paint(tube(path, [0.026, 0.025, 0.022, 0.018], 8), coloured_arm(x, s)), 'skin', chain((hand, 'fing' + side, 'tips' + side), (WRIST - 0.080, WRIST - 0.110, WRIST - 0.180)), smooth=80)
        tip = Vector(path[-1])
        parts.add(lathe([(0.0165, -0.012), (0.0125, 0.012), (0.001, 0.048)], 7), 'claw', 'tips' + side, at=toward(tip, tip + Vector((-s * 0.25, fan * 2, -1))), smooth=60)
    path = [(x, -0.030, WRIST - 0.035), (x - s * 0.006, -0.085, WRIST - 0.080), (x - s * 0.012, -0.118, WRIST - 0.130)]
    parts.add(paint(tube(path, [0.027, 0.024, 0.018], 8), coloured_arm(x, s)), 'skin', 'thumb' + side, smooth=80)
    tip = Vector(path[-1])
    parts.add(lathe([(0.0165, -0.012), (0.0125, 0.012), (0.001, 0.044)], 7), 'claw', 'thumb' + side, at=toward(tip, tip + Vector((-s * 0.2, -0.4, -1))), smooth=60)


def coloured_arm(x, s):
    """Pale on the inner side."""
    return lambda p, n: lerp(lerp(OLIVE, MOSS, 0.4), CREAM, 0.8 * between(0.1, 0.9, -s * n.x))


def _leg(parts, side, s):
    x = s * BODY.m['hip_x']
    knee = BODY.m['knee']
    bones = chain(('thigh' + side, 'shin' + side), (knee + 0.05, knee - 0.05))
    legs = [(x, 0.01, 0.060, 0.100, 0.110), (x, 0.01, 0.14, 0.092, 0.100), (x, 0, knee - 0.05, 0.108, 0.120), (x, -0.01, knee + 0.05, 0.128, 0.142), (x, 0, 0.60, 0.160, 0.180), (x * 0.92, 0, 0.74, 0.150, 0.180)]
    colour = lambda p, n: lerp(lerp(OLIVE, MOSS, 0.4), CREAM, 0.6 * between(0.0, 0.9, -s * n.x))
    parts.add(paint(loft(legs, 18), colour), 'skin', bones, smooth=80)
    foot = 'foot' + side
    parts.add(paint(tube([(x, 0.115, 0.050), (x, 0.03, 0.070), (x, -0.08, 0.066), (x, -0.16, 0.048)], [0.050, 0.092, 0.100, 0.085], 14, flat=0.62), colour), 'skin', foot, smooth=80)
    for a in (-24, 0, 24):
        d = Vector((math.sin(math.radians(a)), -math.cos(math.radians(a)), 0))
        root, tip = Vector((x, -0.10, 0.045)) + d * 0.05, Vector((x, -0.10, 0.034)) + d * 0.165
        parts.add(paint(tube([root, (root + tip) / 2 + Vector((0, 0, 0.012)), tip], [0.044, 0.041, 0.030], 9, flat=0.8), colour), 'skin', foot, smooth=80)
        parts.add(lathe([(0.024, -0.016), (0.019, 0.014), (0.001, 0.070)], 7), 'claw', foot, at=toward(tip, tip + d + Vector((0, 0, -0.22))), smooth=60)


def _bass(parts):
    """In its own space: the peg's foot at 0, its neck along z, its face along -y."""
    bone, at = 'bass', BASS
    low = 0.17
    widths = [(0.0, 0.215), (0.06, 0.255), (0.18, 0.292), (0.32, 0.305), (0.46, 0.292), (0.60, 0.262), (0.74, 0.215), (0.86, 0.150), (0.95, 0.080), (1.00, 0.030)]

    def wide(z):
        for k, ((z0, _), (z1, _)) in enumerate(zip(widths, widths[1:])):
            if z <= z1:
                return _curve([(w,) for _, w in widths], k + (z - z0) / (z1 - z0))[0]
        return widths[-1][1]
    # the hull, clinker built: each plank stands a little over the next
    loops = []
    for z in spread(0.0, 1.0, 22):
        w, deep = wide(z), 0.235 * (0.55 + 0.45 * math.sin(math.pi * min(1, z * 0.9 + 0.1)))
        loop = []
        for i in range(29):
            a = math.pi * i / 28
            step = 1 + 0.030 * ((i / 28 * 7) % 1.0)
            loop.append(Vector((w * math.cos(a) * step, deep * math.sin(a) ** 0.8 * step, low + z)))
        loops.append(loop + [Vector((-w * 0.98, -0.02, low + z)), Vector((w * 0.98, -0.02, low + z))])
    parts.add(rings(loops), 'paint', bone, at=at, smooth=28)
    outline = [(wide(z) * 0.985, low + z) for z in spread(0.0, 1.0, 22)]
    outline += [(-x, z) for x, z in reversed(outline)]
    parts.add(put(slab(outline, 0.022), (0, -0.030, 0)), 'deck', bone, at=at, bevel=0.003)
    rim = [Vector((x * 1.01, -0.028, z)) for x, z in outline]
    parts.add(tube(rim + [rim[0]], 0.019, 7), 'white', bone, at=at, smooth=70)
    # two f-holes, the thwart as a bridge, a rowlock as the tailpiece
    for s in (1, -1):
        hole = [(s * (0.105 + 0.020 * math.sin(t * 5.2)), -0.043, low + 0.30 + 0.30 * t) for t in spread(0, 1, 12)]
        parts.add(tube(hole, [0.007 + 0.006 * math.sin(math.pi * t) for t in spread(0, 1, 12)], 6, flat=0.5), 'ebony', bone, at=at, smooth=80)
        for q in (hole[0], hole[-1]):
            parts.add(ball(0.0155, 0.004, 0.0155, 10, 5), 'ebony', bone, at=at @ place((q[0] - s * 0.010, q[1], q[2])))
        parts.add(put(box(0.020, 0.018, 0.085, 0.7), (s * 0.052, -0.050, low + 0.385)), 'white', bone, at=at, bevel=0.003)
    parts.add(put(box(0.150, 0.020, 0.020, 0.92), (0, -0.056, low + 0.460)), 'white', bone, at=at, bevel=0.004)
    parts.add(put(slab([(-0.040, 0.06), (0.040, 0.06), (0.052, 0.27), (0.034, 0.30), (-0.034, 0.30), (-0.052, 0.27)], 0.018), (0, -0.055, low)), 'ebony', bone, at=at, bevel=0.004)
    # the peg
    parts.add(tube([(0, 0.06, 0.0), (0, 0.06, low + 0.02)], [0.010, 0.016], 8), 'gold', bone, at=at)
    # ---- the oar: a shaft, its blade up
    parts.add(tube([(0, -0.030, low + 0.72), (0, -0.030, 1.35), (0, -0.030, 1.86)], [0.038, 0.033, 0.030], 12), 'oar', bone, at=at, smooth=80)
    parts.add(put(box(0.072, 0.022, 1.020, 0.74, 1.0), (0, -0.070, low + 0.640)), 'ebony', bone, at=at, bevel=0.005)
    blade = [(0.028, 1.84), (0.060, 1.92), (0.086, 2.02), (0.090, 2.20), (0.080, 2.30), (0.0, 2.33)]
    blade = [(x, z) for x, z in blade] + [(-x, z) for x, z in reversed(blade[:-1])]
    parts.add(put(slab(blade, 0.026), (0, -0.030, 0)), 'oar', bone, at=at, bevel=0.006)
    stripe = [(0.0895, 2.16), (0.0855, 2.245)]
    parts.add(put(slab([(x, z) for x, z in stripe] + [(-x, z) for x, z in reversed(stripe)], 0.030), (0, -0.030, 0)), 'paint', bone, at=at)
    for i in range(4):
        s, z = (1 if i % 2 else -1), 1.945 + 0.060 * i
        parts.add(tube([(s * 0.03, -0.030, z), (s * 0.120, -0.030, z)], 0.0075, 6), 'gold', bone, at=at)
        parts.add(ball(0.022, 0.009, 0.017, 10, 6), 'white', bone, at=at @ place((s * 0.128, -0.030, z)))
        x = (i - 1.5) * 0.0145
        parts.add(tube([(x * 1.2, -0.068, low + 0.28), (x * 1.9, -0.076, low + 0.478), (x, -0.090, 1.805), (s * 0.02, -0.050, z)], 0.0031, 5), 'string', bone, at=at)


SHAPES = {}
