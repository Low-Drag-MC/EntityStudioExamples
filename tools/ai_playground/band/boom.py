"""The drummer: Boom, a shaggy yeti with four arms, horns and a jaw like a drawer. He sits on a stump among toadstools whose caps are his
drums.
"""
import math
import random

from mathutils import Matrix, Vector

from body import Human
from kit import (ball, between, box, chain, dye, flesh, hollow, hull, lathe, lerp, loft, moved, near, oval, paint, petal, place, put, rings, shell, slab, spread, toward, tube)

EYE, EYE_R = Vector((0.140, -0.440, 2.055)), 0.088
JAW = Vector((0, -0.05, 1.880))
SHOULDER, ELBOW, WRIST = 1.640, 1.220, 0.830
ARM_X, LOW_X, LOW = 0.600, 0.565, -0.330

# the drums: the middle of each skin, which way it looks, its radius
DRUMS = {
    'snare': (Vector((0.300, -0.800, 0.930)), Vector((-0.10, 0.26, 1)), 0.215),
    'tom1': (Vector((-0.250, -1.000, 1.170)), Vector((0.10, 0.42, 1)), 0.190),
    'tom2': (Vector((0.200, -1.060, 1.170)), Vector((-0.06, 0.42, 1)), 0.170),
    'floor': (Vector((-0.660, -0.660, 0.830)), Vector((0.24, 0.18, 1)), 0.260),
    'kick': (Vector((0, -1.330, 0.500)), Vector((0, -1, 0.06)), 0.430),
}
BRASS = {
    'hat': (Vector((0.780, -0.640, 1.120)), Vector((-0.12, 0.10, 1)), 0.225),
    'crash': (Vector((-0.760, -0.960, 1.560)), Vector((0.34, 0.34, 1)), 0.290),
    'ride': (Vector((0.760, -1.020, 1.600)), Vector((-0.34, 0.34, 1)), 0.270),
}


def _bones():
    extra = [
        ('jaw', JAW, (0, -0.56, 1.80), 'head'),
        ('fringe', (0, -0.30, 2.27), (0, -0.55, 2.13), 'head'),
        ('beard', (0, -0.50, 1.72), (0, -0.56, 1.50), 'jaw'),
    ]
    for name, (at, up, _) in {**DRUMS, **BRASS}.items():
        extra.append((name, at, at + up.normalized() * 0.15, 'root'))
    for side, s in (('.L', 1), ('.R', -1)):
        x, a, b = s * EYE.x, s * ARM_X, s * LOW_X
        extra += [
            ('lidU' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.1), 'head'),
            ('pupil' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.05), 'head'),
            ('clav2' + side, (s * 0.20, 0.0, SHOULDER + LOW), (b, 0.0, SHOULDER + LOW), 'waist'),
            ('uarm2' + side, (b, 0, SHOULDER + LOW), (b, 0, ELBOW + LOW), 'clav2' + side),
            ('farm2' + side, (b, 0, ELBOW + LOW), (b, 0, WRIST + LOW), 'uarm2' + side),
            ('hand2' + side, (b, 0, WRIST + LOW), (b, 0, WRIST + LOW - 0.18), 'farm2' + side),
        ]
    return extra


BODY = Human(hip=0.780, hip_x=0.270, knee=0.420, ankle=0.115, waist=0.960, chest=1.260, neck=1.720, head=1.780, top=2.400,
             shoulder_x=ARM_X, shoulder=SHOULDER, elbow=ELBOW, wrist=WRIST, fist=0.115, clav=0.22, extra=_bones())

SKY, INK, ICE, LILAC = (0.120, 0.235, 0.480), (0.022, 0.040, 0.120), (0.560, 0.740, 0.900), (0.440, 0.240, 0.470)
dye('fur', SKY, vein=(0.055, 0.110, 0.290), edge=ICE, dirt=INK, rough=0.88, kind='fur')
dye('pale', (0.520, 0.660, 0.800), vein=(0.290, 0.420, 0.620), edge=(0.92, 0.96, 1.0), dirt=(0.120, 0.180, 0.340), rough=0.88, kind='fur')
dye('hide', (0.030, 0.055, 0.150), rough=0.95)
dye('skin', (1, 1, 1), vein=(0.66, 0.60, 0.72), dirt=(0.36, 0.26, 0.42), rough=0.46, kind='skin', spots=8.0, spotted=0.35, warts=20.0, bump=0.10, scale=2.0, wear=0.25)
dye('mouth', (0.260, 0.020, 0.060), vein=(0.14, 0.006, 0.03), rough=0.4, bump=0.1, clear=True)
dye('tongue', (0.780, 0.180, 0.260), vein=(0.60, 0.10, 0.16), rough=0.4, bump=0.2, clear=True)
dye('tusk', (0.880, 0.800, 0.600), vein=(0.62, 0.48, 0.27), edge=(1.0, 0.96, 0.84), dirt=(0.36, 0.24, 0.10), rough=0.35, bump=0.12)
dye('horn', (0.420, 0.300, 0.190), vein=(0.22, 0.135, 0.075), edge=(0.80, 0.66, 0.46), dirt=(0.10, 0.055, 0.028), rough=0.5, kind='wood', bump=0.4)
dye('eye', (0.92, 0.90, 0.84), rough=0.10, bump=0.0, clear=True)
dye('iris', (0.95, 0.62, 0.05), vein=(0.70, 0.26, 0.02), edge=(1.0, 0.88, 0.30), dirt=(0.92, 0.90, 0.84), rough=0.08, kind='eye', glow=0.05, clear=True)
dye('black', (0.004, 0.004, 0.005), rough=0.06, bump=0.0, clear=True)
dye('spark', (1.0, 1.0, 1.0), rough=0.2, kind='glow', glow=0.8, clear=True)
dye('nose', (0.045, 0.024, 0.055), edge=(0.16, 0.10, 0.18), rough=0.22, bump=0.1)
dye('towel', (0.780, 0.075, 0.045), vein=(0.86, 0.80, 0.70), edge=(0.95, 0.30, 0.20), rough=0.95, kind='stripes', period=0.052, axis='Z', bump=0.3)
dye('bone', (0.860, 0.790, 0.620), vein=(0.66, 0.54, 0.36), edge=(1.0, 0.96, 0.86), rough=0.45, bump=0.1)
dye('stump', (0.170, 0.092, 0.046), vein=(0.080, 0.038, 0.018), edge=(0.40, 0.26, 0.15), rough=0.9, kind='wood', bump=0.6)
dye('rings', (0.560, 0.340, 0.150), vein=(0.34, 0.180, 0.070), rough=0.7, kind='wood')
dye('cap', (0.720, 0.030, 0.022), vein=(0.520, 0.014, 0.014), edge=(0.95, 0.22, 0.12), dirt=(0.22, 0.006, 0.006), rough=0.24, bump=0.08, scale=2.0)
dye('spot', (0.920, 0.860, 0.720), edge=(1.0, 0.97, 0.90), rough=0.7, bump=0.25)
dye('gills', (0.860, 0.720, 0.520), vein=(0.52, 0.36, 0.20), dirt=(0.30, 0.17, 0.08), rough=0.8, bump=0.3)
dye('stalk', (0.860, 0.780, 0.620), vein=(0.60, 0.48, 0.30), dirt=(0.30, 0.21, 0.11), rough=0.75, kind='wood', bump=0.25)
dye('moss', (0.095, 0.180, 0.035), vein=(0.050, 0.100, 0.018), edge=(0.26, 0.40, 0.10), rough=0.95, kind='fur')
dye('brass', (0.92, 0.62, 0.20), vein=(0.72, 0.42, 0.10), edge=(1.0, 0.86, 0.50), dirt=(0.30, 0.16, 0.04), rough=0.20, metal=1.0, bump=0.10)
dye('iron', (0.055, 0.055, 0.065), edge=(0.26, 0.26, 0.30), rough=0.45, metal=0.8)

TRUNK = [((0, 0.02, 1.100), (0.620, 0.520, 0.560)), ((0, 0.03, 1.520), (0.600, 0.460, 0.420))]
SKULL = [((0, -0.150, 2.040), (0.400, 0.365, 0.330)), ((0, -0.160, 1.900), (0.430, 0.370, 0.260))]
body, skull = hull(TRUNK), hull(SKULL)


def line(x, y):
    """How high the line of his mouth is: turned down at the corners, but he means well."""
    return 1.862 + 0.030 * math.cos(min(math.pi, abs(x) / 0.34 * math.pi)) - 0.018


def face(p, n):
    base = lerp(LILAC, (0.62, 0.40, 0.60), between(2.02, 1.86, p.z))
    return lerp(base, (0.80, 0.22, 0.34), 0.45 * math.exp(-((abs(p.x) - 0.25) ** 2 + (p.z - 1.955) ** 2) / 0.005))


def shag(parts, rng, skin, z0, z1, rows, across, long, wide, bone_of, material, keep=None, droop=1.0):
    """Rows of locks over a body, from below upwards so that the upper lie on the lower."""
    for r in range(rows):
        z = z0 + (z1 - z0) * r / max(1, rows - 1)
        around = max(6, int(across * math.hypot(*(skin(0.0, z).xy)) / 0.6))
        for i in range(around):
            a = 2 * math.pi * (i + 0.5 * (r % 2)) / around + rng.uniform(-0.08, 0.08)
            h = z + rng.uniform(-0.02, 0.02)
            p = skin(a, h)
            if keep and not keep(p):
                continue
            up = skin(a, h + 0.03) - skin(a, h - 0.03)
            out = Vector((math.cos(a), math.sin(a), 0))
            normal = (out * up.z - Vector((0, 0, 1)) * (up.x * math.cos(a) + up.y * math.sin(a))).normalized()
            down = Vector((rng.uniform(-0.18, 0.18), rng.uniform(-0.10, 0.10), -1)) * droop + out * 0.05
            petal(parts, p - normal * 0.015, down, normal, long * rng.uniform(0.75, 1.25), wide * rng.uniform(0.8, 1.2), material(p) if callable(material) else material,
                  bone_of(p) if callable(bone_of) else bone_of, rng.random(), lift=0.24, curl=0.16, cup=0.45, rows=3, point=0.38)


def strongest(of):
    def pick(p):
        return max(of(p).items(), key=lambda b: b[1])[0]
    return pick


def model(parts):
    rng = random.Random(12)
    _head(parts, rng)
    _trunk(parts, rng)
    for side, s in (('.L', 1), ('.R', -1)):
        _arm(parts, rng, side, s, '', ARM_X, 0.0, 1.0)
        _arm(parts, rng, side, s, '2', LOW_X, LOW, 0.92)
        _leg(parts, rng, side, s)
    _kit(parts, rng)


def _head(parts, rng):
    forms = [put(ball(0.345, 0.310, 0.290, 26, 16), (0, -0.165, 2.030)), put(ball(0.230, 0.110, 0.095, 20, 12), (0, -0.420, 1.945)), put(ball(0.330, 0.300, 0.180, 24, 14), (0, -0.165, 1.900))]
    forms += [put(ball(0.100, 0.080, 0.095, 16, 10), (s * 0.140, -0.405, 2.055)) for s in (1, -1)]
    top, edge = flesh(forms, 0.018, 6, 2000, lambda x, y: line(x, y) + 0.003, over=True)
    parts.add(paint(top, face), 'skin', 'head', smooth=180)
    middle = Vector((0, -0.22, 1.865))
    parts.add(hollow(edge, 0.080, middle=middle), 'mouth', 'head', smooth=80, open_=True)
    low = [put(ball(0.390, 0.335, 0.160, 26, 14), (0, -0.195, 1.830)), put(ball(0.300, 0.130, 0.095, 20, 12), (0, -0.445, 1.800))]
    jaw, rim = flesh(low, 0.018, 6, 1500, lambda x, y: line(x, y) - 0.004 + 0.05 * between(-0.02, 0.12, y))
    parts.add(paint(jaw, face), 'skin', 'jaw', smooth=180)
    parts.add(hollow(rim, -0.075, middle=middle), 'mouth', 'jaw', smooth=80, open_=True)
    parts.add(loft([(0, 0, 0.0, 0.120, 0.020), (0, 0, 0.14, 0.140, 0.034), (0, 0, 0.27, 0.110, 0.028), (0, 0, 0.32, 0.05, 0.012)], 14), 'tongue', 'jaw', at=place((0, -0.12, 1.815), (90, 0, 0)), smooth=80)
    # tusks and small teeth in the lower jaw
    for s in (1, -1):
        root = Vector((s * 0.205, -0.440, 1.835))
        parts.add(tube([root, root + Vector((s * 0.028, -0.030, 0.075)), root + Vector((s * 0.022, -0.030, 0.165))], [0.038, 0.030, 0.003], 10), 'tusk', 'jaw', smooth=80)
        for i in range(2):
            p = Vector((s * (0.040 + 0.075 * i), -0.515 + 0.012 * i, 1.840))
            parts.add(lathe([(0.026, 0), (0.024, 0.030), (0.012, 0.052), (0.001, 0.056)], 8, squash=0.6), 'tusk', 'jaw', at=place(p, (0, s * 4, 0)), smooth=60)
    parts.add(put(ball(0.075, 0.050, 0.050, 16, 10), (0, -0.530, 1.990)), 'nose', 'head', smooth=80)
    # ---- eyes: they look in two directions if nobody minds them
    for side, s in (('.L', 1), ('.R', -1)):
        at = place((s * EYE.x, EYE.y, EYE.z), (2, 0, s * 8))
        eye = ball(EYE_R, n=20, m=14)
        own = eye.verts.layers.float_vector.new('Own')
        for v in eye.verts:
            v[own] = Vector((v.co.x / 0.050, v.co.y / EYE_R + 0.70, v.co.z / 0.050))
        parts.add(eye, 'iris', 'pupil' + side, at=at, smooth=180)

        def pupil(u, v):
            a, b = 0.30 * u, 0.30 * v * math.sqrt(max(0.0, 1 - u * u * 0.96))
            r = EYE_R * 1.016
            return Vector((r * math.sin(a) * math.cos(b), -r * math.cos(a) * math.cos(b), r * math.sin(b)))
        parts.add(shell(pupil, spread(-1, 1, 11), spread(-1, 1, 7), 0.004), 'black', 'pupil' + side, at=at, smooth=180)
        q = Vector((math.sin(-0.24) * math.cos(0.30), -math.cos(-0.24) * math.cos(0.30), math.sin(0.30))) * EYE_R * 1.03
        parts.add(ball(0.013, 0.004, 0.013, 10, 6), 'spark', 'pupil' + side, at=at @ place(q, (-17, 0, -14)))

        def shut(u, v):
            a, b = math.radians(u), math.radians(v)
            r = EYE_R * 1.085
            return Vector((r * math.sin(a), -r * math.cos(a) * math.cos(b), r * math.cos(a) * math.sin(b)))
        parts.add(paint(shell(shut, spread(-88, 88, 15), spread(48, 150, 8), 0.010), lambda p, n: (0.30, 0.150, 0.340)), 'skin', 'lidU' + side, at=at, smooth=80)
    # ---- horns, ringed
    for s in (1, -1):
        path = [Vector((s * 0.250, -0.110, 2.235)), Vector((s * 0.390, -0.120, 2.300)), Vector((s * 0.510, -0.150, 2.395)), Vector((s * 0.560, -0.200, 2.520)), Vector((s * 0.520, -0.260, 2.640))]
        fine = []
        for i in range(17):
            t = i / 16 * (len(path) - 1)
            k = min(int(t), len(path) - 2)
            a, b = path[k], path[k + 1]
            m0 = (path[min(k + 1, len(path) - 1)] - path[max(k - 1, 0)]) / 2
            m1 = (path[min(k + 2, len(path) - 1)] - path[k]) / 2
            f = t - k
            fine.append(a * (2 * f ** 3 - 3 * f ** 2 + 1) + m0 * (f ** 3 - 2 * f ** 2 + f) + b * (-2 * f ** 3 + 3 * f ** 2) + m1 * (f ** 3 - f ** 2))
        radii = [(0.082 * (1 - i / 16) ** 0.75 + 0.002) * (1.09 if i % 2 else 0.95) for i in range(17)]
        parts.add(tube(fine, radii, 12), 'horn', 'head', smooth=50)
    # ---- the sweatband, and hair: over it, before the eyes, and whiskers
    band = lambda u, v: skull(u, v) + Vector((math.cos(u), math.sin(u), 0)) * 0.042
    parts.add(shell(band, spread(-math.pi, math.pi, 45), spread(2.165, 2.235, 4), 0.022), 'towel', 'head', smooth=60)
    open_face = lambda p: not (p.y < -0.30 and abs(p.x) < 0.30 + 0.05 * between(2.0, 1.8, p.z) and p.z < 2.16)
    pick = lambda p: 'head' if p.z > 1.885 or p.y > -0.12 else 'jaw'
    shag(parts, rng, skull, 1.745, 2.150, 7, 30, 0.215, 0.105, pick, 'fur', open_face)
    shag(parts, rng, skull, 2.235, 2.362, 6, 40, 0.200, 0.110, lambda p: 'head', 'fur', lambda p: True, droop=0.35)
    # a mop of hair on top, which has never seen a comb
    for i in range(34):
        a, ring = 2.399 * i, math.sqrt(i / 34)
        steep = 1.5 - 1.25 * ring
        petal(parts, (0.17 * ring * math.cos(a), -0.150 + 0.16 * ring * math.sin(a), 2.352 - 0.05 * ring * ring), (math.cos(a) + rng.uniform(-0.25, 0.25), math.sin(a) + rng.uniform(-0.25, 0.25) - 0.2, steep),
              (math.cos(a) * 0.3, math.sin(a) * 0.3, 1), rng.uniform(0.19, 0.30), 0.085, 'pale' if i % 7 == 3 else 'fur', 'head', rng.random(), lift=0.15, curl=0.55, cup=0.4)
    for i in range(9):
        x = -0.24 + 0.06 * i
        petal(parts, (x, -0.455 - 0.05 * math.cos(x * 5), 2.225), (x * 0.5 + rng.uniform(-0.1, 0.1), -0.42, -0.80), (0, -1, 0.2), rng.uniform(0.13, 0.20), 0.070, 'pale' if i % 3 == 0 else 'fur', 'fringe',
              rng.random(), lift=0.15, curl=0.35, cup=0.4)
    for i in range(13):
        x = -0.24 + 0.04 * i
        petal(parts, (x, -0.500 + 0.9 * x * x, 1.745), (x * 0.5, -0.10, -1), (0, -1, 0), rng.uniform(0.20, 0.30) * (1.25 - 2.2 * abs(x)), 0.080, 'pale', 'beard', rng.random(), lift=0.10, curl=0.10, cup=0.4)


def _trunk(parts, rng):
    of = chain(('chest', 'waist', 'hips'), (1.40, 1.08, 0.82))
    under = [put(ball(rx * 0.95, ry * 0.95, rz * 0.97, 26, 16), c) for c, (rx, ry, rz) in TRUNK]
    skin, _ = flesh(under, 0.040, 4, 700)
    parts.add(skin, 'hide', of, smooth=180)
    pale = lambda p: 'pale' if p.y < -0.25 and abs(p.x) < 0.30 - 0.10 * between(1.1, 1.6, p.z) else 'fur'
    shag(parts, rng, body, 0.640, 1.900, 14, 30, 0.250, 0.125, strongest(of), pale)
    # ---- the stump he sits on
    wave = lambda a: 1 + 0.05 * math.sin(5 * a) + 0.03 * math.sin(9 * a + 1)
    parts.add(loft([(0, 0.06, 0.0, 0.460, 0.430), (0, 0.06, 0.10, 0.385, 0.360), (0, 0.06, 0.40, 0.355, 0.335), (0, 0.06, 0.560, 0.370, 0.345)], 30, wave=wave), 'stump', 'root', smooth=60)
    parts.add(loft([(0, 0.06, 0.555, 0.345, 0.322), (0, 0.06, 0.580, 0.340, 0.318)], 30, wave=wave), 'rings', 'root', smooth=40)


def _arm(parts, rng, side, s, which, x0, drop, k):
    x = s * x0
    sh, el, wr = SHOULDER + drop, ELBOW + drop, WRIST + drop
    up, low, hand = 'uarm' + which + side, 'farm' + which + side, 'hand' + which + side
    bones = chain((up, low), (el + 0.05, el - 0.05))
    sleeve = [((x, 0, wr - 0.01), (0.070 * k, 0.074 * k)), ((x, 0, wr + 0.13), (0.094 * k, 0.098 * k)), ((x, 0, el), (0.100 * k, 0.108 * k)), ((x, 0, el + 0.18), (0.110 * k, 0.122 * k)), ((x - s * 0.02, 0, sh - 0.02), (0.130 * k, 0.150 * k)),
              ((x - s * 0.11, 0, sh + 0.07), (0.090 * k, 0.12 * k))]
    parts.add(loft([(*c, *r) for c, r in sleeve], 14), 'hide', bones, smooth=80)

    def skin(a, z):
        for (c0, r0), (c1, r1) in zip(sleeve, sleeve[1:]):
            if z <= c1[2]:
                t = max(0.0, (z - c0[2]) / (c1[2] - c0[2]))
                return Vector((c0[0] + (c1[0] - c0[0]) * t + (r0[0] + (r1[0] - r0[0]) * t) * math.cos(a), (r0[1] + (r1[1] - r0[1]) * t) * math.sin(a), z))
        return Vector((x - s * 0.1, 0, z))
    about = lambda a, z: skin(a, z)
    count = 0
    for r, z in enumerate(spread(wr + 0.05, sh + 0.03, 9)):
        for i in range(9 if r < 7 else 8):
            a = 2 * math.pi * (i + 0.5 * (r % 2)) / 9 + rng.uniform(-0.12, 0.12)
            p = about(a, z)
            out = Vector((math.cos(a), math.sin(a), 0.1))
            petal(parts, p - out * 0.012, Vector((rng.uniform(-0.12, 0.12), rng.uniform(-0.12, 0.12), -1)) + out * 0.05, out, 0.185 * rng.uniform(0.8, 1.2) * k, 0.095 * k, 'pale' if (r == 0 and i % 2) else 'fur',
                  strongest(bones)(p), rng.random(), lift=0.26, curl=0.20, cup=0.45, rows=3, point=0.38)
    # the shoulder, from the neck out: the locks lie down over the arm
    for r, t in enumerate(spread(1.0, 0.0, 5) if not which else ()):
        for i in range(8):
            a = math.pi * (i + 0.5 * (r % 2)) / 7.5 - 0.06
            out = Vector((0, -math.cos(a), max(0.12, math.sin(a)))).normalized()
            at = Vector((x - s * (0.27 - 0.27 * t), 0.01, sh + 0.02 + 0.075 * (1 - t))) + Vector((0, out.y * (0.175 - 0.03 * t), out.z * 0.085))
            petal(parts, at - out * 0.01, Vector((s, out.y * 0.5 + rng.uniform(-0.12, 0.12), -0.42 - 0.6 * t)), out, 0.215 * rng.uniform(0.85, 1.15), 0.115, 'fur', 'clav' + side if t < 0.6 else up, rng.random(),
                  lift=0.24, curl=0.22, cup=0.45, rows=3, point=0.38)
    # ---- a fist closed round a bone
    tint = lambda p, n: lerp(LILAC, (0.66, 0.42, 0.62), between(-0.2, 0.8, -s * n.x))
    grip = Vector((x, -0.010, wr - 0.115 * k))
    parts.add(paint(put(ball(0.058 * k, 0.080 * k, 0.082 * k, 14, 10), (x, 0, wr - 0.070 * k)), tint), 'skin', hand, smooth=80)
    for i in range(3):
        y = (-0.050 + 0.050 * i) * k
        # the fingers go round the stick, which runs forward
        path = [Vector((x + s * 0.050 * k, y, wr - 0.075 * k)), Vector((x + s * 0.056 * k, y, wr - 0.130 * k)), Vector((x + s * 0.010 * k, y, wr - 0.168 * k)), Vector((x - s * 0.040 * k, y, wr - 0.140 * k)),
                Vector((x - s * 0.040 * k, y, wr - 0.105 * k))]
        parts.add(paint(tube(path, [0.027 * k, 0.029 * k, 0.029 * k, 0.027 * k, 0.020 * k], 8), tint), 'skin', hand, smooth=80)
    parts.add(paint(tube([(x - s * 0.040 * k, -0.045 * k, wr - 0.050 * k), (x - s * 0.052 * k, -0.092 * k, wr - 0.090 * k), (x - s * 0.030 * k, -0.110 * k, wr - 0.120 * k)], [0.029 * k, 0.027 * k, 0.020 * k], 8), tint),
              'skin', hand, smooth=80)
    stick = [grip + Vector((0, 0.115, 0)), grip + Vector((0, 0.03, 0)), grip + Vector((0, -0.18, 0)), grip + Vector((0, -0.400, 0))]
    parts.add(tube(stick, [0.0165, 0.0150, 0.0135, 0.0165], 9), 'bone', hand, smooth=80)
    for y in (0.125, -0.412):
        for d in (1, -1):
            parts.add(ball(0.0215, 0.022, 0.0205, 9, 7), 'bone', hand, at=place(grip + Vector((d * 0.0145, y, 0))), smooth=80)


def _leg(parts, rng, side, s):
    x = s * BODY.m['hip_x']
    knee = BODY.m['knee']
    bones = chain(('thigh' + side, 'shin' + side), (knee + 0.05, knee - 0.05))
    legs = [(x, 0, 0.09, 0.090, 0.096), (x, 0, 0.22, 0.110, 0.118), (x, -0.01, knee, 0.140, 0.150), (x, 0, 0.66, 0.175, 0.190), (x * 0.9, 0, 0.82, 0.160, 0.180)]
    parts.add(loft(legs, 14), 'hide', bones, smooth=80)
    for r, z in enumerate(spread(0.150, 0.800, 8)):
        t = min(1.0, max(0.0, (z - 0.09) / 0.57))
        radius = 0.092 + 0.085 * t
        for i in range(11):
            a = 2 * math.pi * (i + 0.5 * (r % 2)) / 11 + rng.uniform(-0.1, 0.1)
            out = Vector((math.cos(a), math.sin(a), 0.1))
            p = Vector((x, 0, z)) + Vector((math.cos(a), math.sin(a), 0)) * radius
            petal(parts, p - out * 0.012, Vector((rng.uniform(-0.12, 0.12), rng.uniform(-0.12, 0.12), -1)) + out * 0.05, out, 0.195 * rng.uniform(0.8, 1.2), 0.110, 'fur', strongest(bones)(p), rng.random(), lift=0.26,
                  curl=0.20, cup=0.45, rows=3, point=0.38)
    foot = 'foot' + side
    tint = lambda p, n: lerp(LILAC, (0.62, 0.38, 0.58), between(0.0, 0.8, n.z))
    parts.add(paint(tube([(x, 0.120, 0.055), (x, 0.03, 0.085), (x, -0.10, 0.080), (x, -0.200, 0.060)], [0.060, 0.105, 0.120, 0.108], 16, flat=0.62), tint), 'skin', foot, smooth=80)
    for i in range(3):
        a = (i - 1) * 0.42
        p = Vector((x + 0.075 * (i - 1), -0.260 + 0.018 * abs(i - 1), 0.052))
        parts.add(paint(put(ball(0.048, 0.060, 0.044, 12, 9), p), tint), 'skin', foot, smooth=80)
        parts.add(ball(0.030, 0.020, 0.012, 9, 6), 'tusk', foot, at=place(p + Vector((0, -0.048, 0.018)), (-35, 0, 0)), smooth=80)
    for i in range(9):
        a = math.pi * (i / 8) + math.pi
        petal(parts, (x + 0.095 * math.cos(a), 0.0 + 0.10 * math.sin(a), 0.165), (math.cos(a) * 0.8, math.sin(a) * 0.9, -0.55), (math.cos(a) * 0.4, math.sin(a) * 0.4, 1), 0.150, 0.095, 'fur', foot, rng.random(), lift=0.1,
              curl=0.25, cup=0.4)


def _kit(parts, rng):
    # ---- toadstools: the cap is the skin, and sits on a bone of its own
    for name, (at, up, r) in DRUMS.items():
        turn = toward(at, at + up)
        high = r * (0.30 if name != 'kick' else 0.34)
        cap = [(r * 0.30, -r * 0.42), (r * 0.80, -r * 0.40), (r * 0.985, -r * 0.30), (r, -r * 0.20), (r * 0.95, -r * 0.08), (r * 0.80, high * 0.06 - 0.0), (r * 0.60, high * 0.34 - r * 0.02), (r * 0.36, high * 0.52 - r * 0.02),
               (r * 0.16, high * 0.60 - r * 0.02), (0.0008, high * 0.62 - r * 0.02)]
        # its top is flat enough to be struck
        parts.add(lathe(cap, 36), 'cap', name, at=turn, smooth=60)
        parts.add(lathe([(r * 0.24, -r * 0.45), (r * 0.94, -r * 0.35), (r * 0.94, -r * 0.33), (r * 0.24, -r * 0.40)], 36, wave=lambda a: 1 + 0.015 * math.sin(36 * a)), 'gills', name, at=turn, smooth=30)

        def top(d):
            for (r1, z1), (r0, z0) in zip(reversed(cap[3:]), list(reversed(cap[3:]))[1:]):
                if d <= r0:
                    return z1 + (z0 - z1) * (d - r1) / max(1e-6, r0 - r1)
            return cap[3][1]
        spots = [(0.0, 0.0, 0.17)] if name == 'kick' else []
        for ring, count, size in ((0.44, 5, 0.105), (0.74, 8, 0.080), (0.96, 11, 0.055)):
            for i in range(count):
                spots.append((ring * r, 2 * math.pi * (i + rng.uniform(-0.18, 0.18)) / count + ring * 5, size * rng.uniform(0.75, 1.25)))
        for d, a, size in spots:
            z = top(d)
            slope = math.atan2(top(max(0, d - 0.01)) - top(d + 0.01), 0.02)
            where = Vector((d * math.cos(a), d * math.sin(a), z))
            lean = Vector((math.sin(slope) * math.cos(a), math.sin(slope) * math.sin(a), math.cos(slope)))
            parts.add(lathe([(size * r, -0.006), (size * r * 0.92, 0.005), (size * r * 0.5, 0.010), (0.0005, 0.011)], 11, wave=lambda t, q=a: 1 + 0.10 * math.sin(3 * t + q * 7)), 'spot', name,
                      at=turn @ toward(where, where + lean), smooth=50)
        # ---- the stalk down to the boards
        foot = {'snare': (0.33, -0.86), 'tom1': (-0.19, -1.16), 'tom2': (0.17, -1.20), 'floor': (-0.70, -0.72), 'kick': (0, -0.62)}[name]
        start = at - up.normalized() * r * 0.36
        if name == 'kick':
            path = [Vector((0, -0.62, 0.36)), Vector((0, -0.85, 0.40)), Vector((0, -1.05, 0.47)), start]
            parts.add(tube(path, [0.150, 0.185, 0.190, 0.165], 18), 'stalk', 'root', smooth=80)
            for s in (1, -1):
                parts.add(tube([(s * 0.10, -1.12, 0.36), (s * 0.24, -1.16, 0.15), (s * 0.34, -1.18, 0.0)], [0.050, 0.044, 0.056], 9), 'stump', 'root', smooth=70)
            parts.add(tube([(0, -0.74, 0.30), (0, -0.72, 0.0)], [0.070, 0.095], 10), 'stump', 'root', smooth=70)
        elif name in ('tom1', 'tom2'):
            path = [Vector((foot[0] * 0.75, -1.07, 0.58)), Vector((foot[0] * 1.05, -1.10, 0.80)), start]
            parts.add(tube(path, [0.075, 0.055, 0.062], 12), 'stalk', 'root', smooth=80)
        else:
            ground = Vector((*foot, 0.0))
            path = [ground, ground.lerp(start, 0.15) + Vector((0, 0, 0.01)), ground.lerp(start, 0.6), start]
            parts.add(tube(path, [r * 0.62, r * 0.42, r * 0.34, r * 0.40], 16), 'stalk', 'root', smooth=80)
            skirt = ground.lerp(start, 0.72)
            parts.add(lathe([(r * 0.36, 0.03), (r * 0.44, 0.0), (r * 0.60, -0.045), (r * 0.57, -0.045), (r * 0.40, -0.004), (r * 0.34, 0.02)], 22, wave=lambda a: 1 + 0.05 * math.sin(7 * a)), 'gills', 'root',
                      at=toward(skirt, start), smooth=60)
        # moss round the foot
        for i in range(16 if name not in ('tom1', 'tom2') else 0):
            a = 2 * math.pi * i / 16
            q = Vector((foot[0] + r * 0.6 * math.cos(a), foot[1] + r * 0.6 * math.sin(a), 0.0)) if name != 'kick' else Vector((0.36 * math.cos(a), -1.16 + 0.10 * math.sin(a), 0.0))
            petal(parts, q, (math.cos(a) * 0.5, math.sin(a) * 0.5, 1), (math.cos(a), math.sin(a), 0.2), rng.uniform(0.06, 0.11), 0.035, 'moss', 'root', rng.random(), lift=0.2, curl=0.2, rows=2)
    # ---- brass water lily leaves on reeds
    for name, (at, up, r) in BRASS.items():
        turn = toward(at, at + up, 40 if name == 'crash' else 200)
        for flip in ((1, -1) if name == 'hat' else (1,)):
            leaf = []
            for d, z in ((0.10, 0.030), (0.16, 0.026), (0.40, 0.012), (0.75, 0.004), (0.95, 0.004), (1.0, 0.012), (1.0, 0.006), (0.95, -0.002), (0.75, -0.004), (0.40, 0.004), (0.16, 0.016), (0.10, 0.020)):
                loop = []
                for i in range(40):
                    a = 2 * math.pi * i / 40
                    notch = 1 - 0.72 * math.exp(-((a - math.pi) / 0.13) ** 2) * d
                    wave = 0.010 * math.sin(6 * a) * d * d
                    loop.append(Vector((d * r * notch * math.cos(a), d * r * notch * math.sin(a), (z + wave) * flip - (0.030 if flip < 0 else 0))))
                leaf.append(loop)
            parts.add(rings(leaf, close=True), 'brass', name if flip > 0 else 'root', at=turn, smooth=50)
            if flip > 0:
                for i in range(9):
                    a = math.pi + 2 * math.pi * (i + 0.5) / 9
                    parts.add(tube([(0.10 * r * math.cos(a), 0.10 * r * math.sin(a), 0.030), (0.5 * r * math.cos(a), 0.5 * r * math.sin(a), 0.013), (0.92 * r * math.cos(a), 0.92 * r * math.sin(a), 0.006)], [0.0055, 0.0045, 0.002], 5),
                              'brass', name, at=turn, smooth=70)
                parts.add(lathe([(0.030, 0.022), (0.034, 0.034), (0.020, 0.052), (0.001, 0.058)], 12), 'brass', name, at=turn, smooth=70)
        foot = {'hat': (0.84, -0.62), 'crash': (-0.94, -1.06), 'ride': (0.98, -1.10)}[name]
        ground = Vector((*foot, 0.0))
        end = at - up.normalized() * 0.035
        path = [ground, ground.lerp(end, 0.35) + Vector((0.02, 0, 0)), Vector((foot[0], foot[1], 0)).lerp(end, 0.75) + Vector((0, 0, 0.02)), end]
        parts.add(tube(path, [0.026, 0.018, 0.016, 0.012], 9), 'stalk', 'root', smooth=80)
        for i in range(3):
            a = 2 * math.pi * i / 3 + 0.5
            parts.add(tube([ground + Vector((0, 0, 0.16)), ground + Vector((0.10 * math.cos(a), 0.10 * math.sin(a), 0.06)), ground + Vector((0.17 * math.cos(a), 0.17 * math.sin(a), 0.0))], [0.012, 0.014, 0.010], 7), 'stump', 'root',
                      smooth=80)


SHAPES = {}
