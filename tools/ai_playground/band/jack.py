"""The guitarist: Jack Twang, a lanky scarecrow whose head is a carved pumpkin with a flame in it. A crow lives on his hat. He
plays a gourd on a broomstick.
"""
import math
import random

from mathutils import Matrix, Vector

from body import Human
from kit import (apart, ball, between, box, chain, dye, hull, lathe, lathed, lerp, loft, moved, oval, petal, place, put, rings, shell, slab, slice_, spread, toward, tube)

HEAD = Vector((0, -0.03, 2.100))
WIDE, HIGH, RIBS = 0.360, 0.292, 10
SHOULDER, ELBOW, WRIST = 1.660, 1.250, 0.850
ARM_X = 0.250

# the guitar: where the middle of its body is, along its neck, out of its face
AT, NECK, FACE = Vector((-0.150, -0.330, 1.230)), Vector((0.80, 0.04, 0.42)).normalized(), Vector((0.02, -1, 0.10))
FACE = (FACE - NECK * FACE.dot(NECK)).normalized()
SIDE = NECK.cross(FACE)
GUITAR = Matrix.Translation(AT) @ Matrix((SIDE, -FACE, NECK)).transposed().to_4x4()


def _bones():
    out = AT + NECK * 0.4
    extra = [
        ('guitar', AT, out, 'chest'),
        ('hat', (0, -0.02, 2.345), (0, -0.02, 2.60), 'head'),
        ('crow', (0.235, -0.09, 2.395), (0.235, -0.09, 2.50), 'hat'),
        ('crowhead', (0.225, -0.135, 2.520), (0.225, -0.21, 2.55), 'crow'),
        ('flame', HEAD, HEAD + Vector((0, 0, 0.15)), 'head'),
        ('tail1', (0, 0.12, 1.15), (0, 0.18, 0.90), 'hips'),
        ('tail2', (0, 0.18, 0.90), (0, 0.22, 0.62), 'tail1'),
    ]
    for side, s in (('.L', 1), ('.R', -1)):
        a = s * ARM_X
        extra += [
            ('fing' + side, (a, -0.004, WRIST - 0.075), (a, -0.004, WRIST - 0.155), 'hand' + side),
            ('tips' + side, (a, -0.004, WRIST - 0.155), (a, -0.004, WRIST - 0.245), 'fing' + side),
            ('thumb' + side, (a, -0.040, WRIST - 0.035), (a, -0.100, WRIST - 0.110), 'hand' + side),
        ]
    return extra


BODY = Human(hip=1.050, hip_x=0.105, knee=0.580, ankle=0.110, waist=1.170, chest=1.400, neck=1.730, head=1.800, top=2.400,
             shoulder_x=ARM_X, shoulder=SHOULDER, elbow=ELBOW, wrist=WRIST, fist=0.100, clav=0.08, extra=_bones())

dye('rind', (0.90, 0.215, 0.012), vein=(0.62, 0.085, 0.004), edge=(1.0, 0.46, 0.07), dirt=(0.24, 0.028, 0.002), rough=0.34, bump=0.14, scale=2.0, wear=0.3)
dye('pulp', (1.0, 0.40, 0.045), rough=0.6, kind='glow', glow=0.75, clear=True)
dye('flame', (1.0, 0.74, 0.26), rough=0.5, kind='glow', glow=1.0, clear=True)
dye('stem', (0.115, 0.150, 0.035), vein=(0.05, 0.07, 0.012), edge=(0.34, 0.38, 0.14), rough=0.8, kind='wood', bump=0.4)
dye('felt', (0.075, 0.040, 0.024), vein=(0.040, 0.020, 0.012), edge=(0.24, 0.145, 0.085), rough=0.92, kind='cloth', scale=1.4, bump=0.25)
dye('ribbon', (0.42, 0.030, 0.035), vein=(0.26, 0.014, 0.018), edge=(0.70, 0.16, 0.13), rough=0.5, kind='cloth', scale=2.0)
dye('coat', (0.040, 0.092, 0.110), vein=(0.018, 0.050, 0.064), edge=(0.160, 0.250, 0.270), dirt=(0.010, 0.024, 0.030), rough=0.88, kind='cloth', scale=1.1, bump=0.3)
dye('lining', (0.30, 0.135, 0.032), vein=(0.18, 0.070, 0.016), rough=0.8, kind='cloth', scale=1.4)
dye('shirt', (0.50, 0.060, 0.040), vein=(0.055, 0.020, 0.022), edge=(0.88, 0.66, 0.36), dirt=(0.12, 0.012, 0.010), rough=0.85, kind='tartan', period=0.105)
dye('denim', (0.085, 0.066, 0.040), vein=(0.050, 0.038, 0.022), edge=(0.26, 0.21, 0.135), rough=0.92, kind='cloth', scale=1.3, bump=0.3)
dye('patch', (0.62, 0.330, 0.060), vein=(0.40, 0.160, 0.020), edge=(0.84, 0.60, 0.24), rough=0.9, kind='tartan', period=0.060)
dye('patch2', (0.170, 0.260, 0.110), vein=(0.080, 0.140, 0.055), edge=(0.40, 0.52, 0.28), rough=0.9, kind='cloth', scale=1.8)
dye('thread', (0.80, 0.66, 0.42), rough=0.8, bump=0.0)
dye('straw', (0.78, 0.53, 0.155), vein=(0.52, 0.29, 0.060), edge=(0.96, 0.80, 0.42), dirt=(0.26, 0.14, 0.03), rough=0.75, kind='fur')
dye('rope', (0.50, 0.360, 0.180), vein=(0.30, 0.190, 0.080), rough=0.9, bump=0.4, scale=4.0)
dye('twig', (0.180, 0.098, 0.045), vein=(0.080, 0.038, 0.016), edge=(0.42, 0.28, 0.16), rough=0.8, kind='wood', bump=0.4)
dye('boot', (0.105, 0.052, 0.026), vein=(0.055, 0.025, 0.012), edge=(0.34, 0.20, 0.11), rough=0.55, bump=0.25, scale=3.0)
dye('sole', (0.035, 0.022, 0.016), rough=0.8)
dye('gourd', (0.72, 0.360, 0.070), vein=(0.46, 0.170, 0.022), edge=(0.95, 0.66, 0.25), dirt=(0.18, 0.060, 0.008), rough=0.24, bump=0.05, scale=2.0)
dye('top', (0.82, 0.560, 0.250), vein=(0.55, 0.300, 0.095), edge=(0.96, 0.78, 0.48), rough=0.30, kind='wood', bump=0.08)
dye('stick', (0.40, 0.200, 0.075), vein=(0.21, 0.090, 0.030), edge=(0.68, 0.45, 0.23), rough=0.42, kind='wood', bump=0.12)
dye('ebony', (0.030, 0.020, 0.018), edge=(0.12, 0.09, 0.08), rough=0.4)
dye('brass', (0.88, 0.58, 0.20), vein=(0.62, 0.36, 0.10), edge=(1.0, 0.84, 0.50), dirt=(0.22, 0.12, 0.04), rough=0.28, metal=1.0, bump=0.06)
dye('string', (1.0, 0.82, 0.42), rough=0.3, kind='glow', glow=0.9, clear=True)
dye('raven', (0.022, 0.026, 0.040), vein=(0.012, 0.014, 0.022), edge=(0.085, 0.105, 0.165), dirt=(0.006, 0.006, 0.010), rough=0.42, kind='fur')
dye('bill', (0.80, 0.46, 0.05), rough=0.4)
dye('white', (0.92, 0.90, 0.84), rough=0.2, bump=0.0)
dye('black', (0.004, 0.004, 0.005), rough=0.1, bump=0.0)


def rind(a, b, k=1.0):
    """The pumpkin's outside by angle and latitude: ribs that meet in a dimple above and below."""
    pinch = 1 - 0.105 * (1 - abs(math.sin(RIBS * a / 2))) ** 1.8 * math.cos(b) ** 0.5
    r = WIDE * max(math.cos(b), 0.0) ** 0.72 * pinch
    z = HIGH * math.sin(b)
    z -= math.copysign(0.070 * math.exp(-(r / 0.105) ** 2), b)
    return HEAD + Vector((r * math.cos(a), r * math.sin(a), z)) * k


EYE = [(0.052, 0.040), (0.062, 0.105), (0.120, 0.152), (0.195, 0.158), (0.226, 0.095), (0.210, 0.030), (0.130, 0.008)]
GRIN = [(-0.262, -0.022), (-0.195, -0.078), (-0.135, -0.100), (-0.130, -0.148), (-0.064, -0.160), (-0.060, -0.114), (0.055, -0.114), (0.105, -0.106), (0.112, -0.154),
        (0.172, -0.134), (0.176, -0.088), (0.262, -0.022), (0.226, -0.128), (0.150, -0.196), (0.045, -0.228), (0.040, -0.182), (-0.032, -0.184), (-0.038, -0.230), (-0.150, -0.200),
        (-0.226, -0.130)]


def straws(parts, rng, at, way, count, long, wild, bone, ring=0.03, wide=0.013):
    way = Vector(way).normalized()
    turn = toward((0, 0, 0), way).to_3x3()
    for i in range(count):
        a = 2 * math.pi * (i + rng.random()) / count
        r = turn @ Vector((math.cos(a), math.sin(a), 0))
        petal(parts, Vector(at) + r * ring * rng.uniform(0.5, 1.0), way + r * rng.uniform(0.1, wild), r, long * rng.uniform(0.65, 1.15), wide, 'straw', bone, rng.random(), lift=0.05,
              curl=-0.12, cup=0.6, rows=2)


def patch(parts, surface, u0, u1, v0, v1, bone, material='patch', grow=0.010):
    """A square of cloth sewn on a curved one: surface(u, v, off)."""
    parts.add(shell(lambda u, v: surface(u, v, grow), spread(u0, u1, 6), spread(v0, v1, 5), 0.007), material, bone, smooth=60)
    for i in range(5):
        for u, v, du, dv in ((u0, v0 + (v1 - v0) * (i + 0.5) / 5, (u1 - u0) * 0.10, 0), (u1, v0 + (v1 - v0) * (i + 0.5) / 5, (u1 - u0) * 0.10, 0),
                             (u0 + (u1 - u0) * (i + 0.5) / 5, v0, 0, (v1 - v0) * 0.10), (u0 + (u1 - u0) * (i + 0.5) / 5, v1, 0, (v1 - v0) * 0.10)):
            parts.add(tube([surface(u - du, v - dv, grow + 0.003), surface(u, v, grow + 0.007), surface(u + du, v + dv, grow + 0.003)], 0.0026, 4), 'thread', bone)


def model(parts):
    rng = random.Random(9)
    _head(parts, rng)
    _body(parts, rng)
    for side, s in (('.L', 1), ('.R', -1)):
        _arm(parts, rng, side, s)
        _leg(parts, rng, side, s)
    _guitar(parts, rng)


def _head(parts, rng):
    n, m = 100, 26
    outer = [[rind(2 * math.pi * i / n, b) for i in range(n)] for b in spread(-math.pi / 2 + 0.03, math.pi / 2 - 0.03, m)]
    inner = [[rind(2 * math.pi * i / n, b, 0.84) for i in range(n)] for b in spread(math.pi / 2 - 0.03, -math.pi / 2 + 0.03, m)]
    whole = rings(outer + inner, close=True)
    here = lambda outline, s=1: [(HEAD.x + s * x, HEAD.z + z) for x, z in outline]
    holes = [here(EYE), here(EYE, -1), here([(-0.034, -0.040), (0.034, -0.040), (0.0, 0.026)]), here(GRIN)]
    whole = slice_(whole, holes)

    def inside(p):
        d = p - HEAD
        b = math.asin(max(-1, min(1, d.z / HIGH)))
        r = math.hypot(d.x, d.y)
        a = math.atan2(d.y, d.x)
        full = rind(a, b) - HEAD
        return r < math.hypot(full.x, full.y) - 0.010 and abs(d.z) < HIGH * 0.93 or r < math.hypot(full.x, full.y) * 0.90
    skin, flesh_ = apart(whole, inside)
    parts.add(skin, 'rind', 'head', smooth=50, open_=True)
    parts.add(flesh_, 'pulp', 'head', smooth=40, open_=True)
    parts.add(lathe([(0.02, -0.10), (0.085, -0.075), (0.105, -0.02), (0.075, 0.05), (0.035, 0.12), (0.004, 0.18)], 12), 'flame', 'flame', at=place(HEAD - Vector((0, 0, 0.05))), smooth=80)
    # neck: a stake, straw and a kerchief
    parts.add(lathe([(0.050, 1.66), (0.045, 1.86)], 8), 'twig', 'neck')
    straws(parts, rng, (0, 0, 1.735), (0, 0, 1), 30, 0.17, 1.6, 'neck', ring=0.075)
    knot = [Vector((0.118 * math.cos(a), 0.100 * math.sin(a) - 0.004, 1.735 + 0.018 * math.sin(a))) for a in spread(0, 2 * math.pi, 21)]
    parts.add(tube(knot, 0.030, 8), 'ribbon', 'neck', smooth=80)
    for s in (1, -1):
        parts.add(loft([(0, 0, 0, 0.012, 0.008), (s * 0.010, 0, 0.05, 0.030, 0.010), (s * 0.016, 0, 0.13, 0.044, 0.008), (s * 0.018, 0, 0.14, 0.040, 0.004)], 10), 'ribbon', 'neck',
                  at=place((s * 0.012, -0.118, 1.712), (168, s * 16, 0)), smooth=60)
    # ---- the hat: a wide wavy brim, a dented crown leaning to one side
    top = Vector((0, -0.02, 2.345))
    brim = lambda a: 1 + 0.055 * math.sin(3 * a + 0.6) + 0.03 * math.sin(5 * a)
    lift = lambda a, r: 0.055 * (r / 0.42) ** 2 * math.sin(2 * a + 0.5) - 0.030 * (r / 0.42) ** 2
    loops = []
    for r, z in ((0.225, 0.0), (0.30, 0.004), (0.37, 0.0), (0.425, -0.006), (0.430, 0.004), (0.37, 0.016), (0.30, 0.020), (0.215, 0.022)):
        loops.append([top + Vector((r * brim(a) * math.cos(a), r * brim(a) * math.sin(a), z + lift(a, r))) for a in [2 * math.pi * i / 40 for i in range(40)]])
    parts.add(rings(loops, close=True), 'felt', 'hat', smooth=70)
    crown = [(0, 0, 0.0, 0.228, 0.218), (0, 0, 0.05, 0.220, 0.212), (0.008, 0, 0.13, 0.198, 0.190), (0.022, 0.004, 0.22, 0.176, 0.165), (0.045, 0.01, 0.275, 0.140, 0.125), (0.055, 0.012, 0.262, 0.085, 0.060),
             (0.055, 0.012, 0.246, 0.03, 0.02)]
    parts.add(loft(crown, 26), 'felt', 'hat', at=place(top), smooth=60)
    parts.add(loft([(0, 0, 0.016, 0.232, 0.222), (0, 0, 0.020, 0.236, 0.226), (0.003, 0, 0.066, 0.229, 0.220), (0.004, 0, 0.070, 0.222, 0.214)], 30), 'ribbon', 'hat', at=place(top), smooth=60)
    parts.add(put(box(0.050, 0.012, 0.056), (0.045, -0.224, 0.014)), 'brass', 'hat', at=place(top), bevel=0.004)
    straws(parts, rng, top + Vector((-0.16, 0.02, 0.05)), (-0.55, 0.1, 0.9), 7, 0.24, 0.5, 'hat', ring=0.02)
    # a patch on the crown
    side = lambda u, v, off: top + Vector(((0.212 + off - 0.15 * (v - 0.1)) * math.cos(math.radians(u)), (0.204 + off - 0.15 * (v - 0.1)) * math.sin(math.radians(u)), v))
    patch(parts, side, -148, -122, 0.085, 0.165, 'hat', 'patch2', 0.012)
    _crow(parts, rng)


def _crow(parts, rng):
    at = place((0.235, -0.09, 2.395), (0, 0, 24), 1.0)
    body = [(0, 0.075, 0.035, 0.010, 0.012), (0, 0.030, 0.052, 0.042, 0.036), (0, 0, 0.075, 0.052, 0.048), (0, -0.018, 0.108, 0.044, 0.042), (0, -0.030, 0.135, 0.030, 0.030)]
    parts.add(loft(body, 12), 'raven', 'crow', at=at, smooth=80)
    parts.add(put(ball(0.036, 0.040, 0.035, 12, 8), (0, -0.045, 0.150)), 'raven', 'crowhead', at=at, smooth=80)
    parts.add(put(lathe([(0.013, 0), (0.010, 0.022), (0.0008, 0.056)], 8), (0, -0.076, 0.150), (97, 0, 0)), 'bill', 'crowhead', at=at, smooth=60)
    for s in (1, -1):
        parts.add(put(ball(0.0105, n=8, m=6), (s * 0.024, -0.066, 0.160)), 'white', 'crowhead', at=at)
        parts.add(put(ball(0.0062, n=8, m=6), (s * 0.028, -0.0735, 0.161)), 'black', 'crowhead', at=at)
        for i in range(4):
            petal(parts, at @ Vector((s * 0.046, 0.0 + 0.012 * i, 0.108 - 0.010 * i)), at.to_3x3() @ Vector((s * 0.06, 0.9, -0.45)), at.to_3x3() @ Vector((s, 0, 0.2)), 0.110, 0.036, 'raven', 'crow',
                  rng.random(), lift=0.0, cup=0.3, rows=3)
        for i in range(3):
            parts.add(tube([at @ Vector((s * 0.018, 0.0, 0.030)), at @ Vector((s * 0.020, -0.004, 0.004)), at @ Vector((s * 0.020 + 0.012 * (i - 1), -0.030, 0.002))], 0.0032, 5), 'bill', 'crow')
    for i in range(4):
        petal(parts, at @ Vector((0.010 * (i - 1.5), 0.055, 0.052)), at.to_3x3() @ Vector((0.12 * (i - 1.5), 1, -0.25)), at.to_3x3() @ Vector((0, 0.2, 1)), 0.105, 0.032, 'raven', 'crow', rng.random(),
              lift=0.0, cup=0.2, rows=3)
    for i in range(5):
        petal(parts, at @ Vector((0.006 * (i - 2), -0.040, 0.180)), at.to_3x3() @ Vector((0.25 * (i - 2), 0.7, 0.8)), at.to_3x3() @ Vector((0, 0.3, 1)), 0.045, 0.014, 'raven', 'crowhead',
              rng.random(), lift=0.1, cup=0.3, rows=2)


TORSO = hull([((0, 0, 1.42), (0.205, 0.128, 0.42)), ((0, 0, 1.20), (0.155, 0.112, 0.30)), ((0, 0, 1.60), (0.205, 0.115, 0.16))])


def _body(parts, rng):
    spine = chain(('chest', 'waist', 'hips'), (1.45, 1.24, 1.08))
    parts.add(rings([[TORSO(2 * math.pi * i / 24, z) for i in range(24)] for z in spread(1.02, 1.74, 12)]), 'shirt', spine, smooth=80)
    for i, z in enumerate((1.30, 1.40, 1.50, 1.60)):
        p = TORSO(-math.pi / 2, z)
        parts.add(lathe([(0.012, 0), (0.012, 0.005), (0.007, 0.008), (0.0005, 0.007)], 10), 'brass', spine, at=toward(p, p + Vector((0, -1, 0))))

    # ---- the coat, open in front, frayed below
    def coat(u, v, off=0.0):
        """u from one edge of the opening round the back to the other, 0 to 1; v is the height."""
        gap = 0.62 + 0.10 * between(1.25, 1.70, v) + 0.25 * between(1.15, 0.80, v)
        a = -math.pi / 2 + gap + u * (2 * math.pi - 2 * gap)
        p = TORSO(a, max(v, 1.12))
        out = Vector((math.cos(a), math.sin(a), 0))
        flare = 0.36 * max(0.0, 1.12 - v)
        fold = 0.016 * math.sin(a * 11) * between(1.15, 0.70, v)
        return Vector((p.x, p.y, v)) + out * (0.026 + off + flare + fold)

    def hung(p):
        if p.z > 1.10:
            return spine(p)
        back = between(-0.02, 0.10, p.y)
        low = between(0.98, 0.80, p.z)
        return {'hips': 1 - back * between(1.10, 1.00, p.z), 'tail1': back * between(1.10, 1.00, p.z) * (1 - low), 'tail2': back * between(1.10, 1.00, p.z) * low}
    frayed = lambda u, v: coat(u, v if v > 0.70 else v + 0.035 * math.sin(u * 61) + 0.02 * math.sin(u * 37 + 1))
    parts.add(shell(frayed, spread(0, 1, 45), spread(0.66, 1.70, 18), 0.016), 'coat', hung, smooth=70)
    # lapels, turned back
    for s in (0, 1):
        def lapel(u, v, s=s):
            t = (v - 1.22) / 0.46
            wide = 0.085 * math.sin(math.pi * min(1, t * 1.02)) ** 0.7 * (0.65 + 0.5 * t)
            return coat(abs(s - u * wide), v, 0.014 + 0.012 * math.sin(math.pi * u))
        parts.add(shell(lapel, spread(1 - s, s, 5), spread(1.24, 1.67, 10), 0.012), 'lining', spine, smooth=70)
    collar = lambda u, v: coat(u, 1.69, 0.004 + 0.045 * v) + Vector((0, 0, 0.075 * v - 0.07 * v * v))
    parts.add(shell(collar, spread(0.0, 1, 25), spread(0, 1, 4), 0.012), 'lining', 'chest', smooth=70)
    patch(parts, coat, 0.10, 0.19, 0.86, 0.99, 'hips', 'patch')
    patch(parts, coat, 0.60, 0.70, 1.33, 1.45, spine, 'patch2')
    # a pocket with straw in it, a rope for a belt
    straws(parts, rng, coat(0.90, 1.075, 0.02), (0.0, -0.2, 1), 7, 0.10, 0.6, 'hips', ring=0.02)
    patch(parts, coat, 0.85, 0.95, 0.95, 1.07, 'hips', 'coat', 0.016)
    belt = [Vector((0.160 * math.cos(a), 0.118 * math.sin(a), 1.13 + 0.012 * math.sin(a * 2))) for a in spread(0, 2 * math.pi, 25)]
    parts.add(tube(belt, 0.018, 7), 'rope', 'waist', smooth=80)
    for s, long in ((1, 0.20), (-1, 0.14)):
        end = Vector((s * 0.035, -0.150, 1.12 - long))
        parts.add(tube([(s * 0.008, -0.125, 1.13), (s * 0.02, -0.146, 1.06), end], 0.013, 6), 'rope', 'hips', smooth=80)
        straws(parts, rng, end, (0, 0, -1), 6, 0.055, 0.6, 'hips', ring=0.006, wide=0.008)
    # trousers' seat
    parts.add(loft([(0, 0, 0.94, 0.10, 0.09), (0, 0, 1.00, 0.165, 0.118), (0, 0, 1.12, 0.162, 0.116), (0, 0, 1.16, 0.15, 0.11)], 20), 'denim', 'hips', smooth=80)


def _arm(parts, rng, side, s):
    x = s * ARM_X
    bones = chain(('uarm' + side, 'farm' + side), (ELBOW + 0.05, ELBOW - 0.05))
    sleeve = [(x, 0, WRIST + 0.05, 0.078, 0.082), (x, 0, WRIST + 0.10, 0.066, 0.070), (x, 0, ELBOW - 0.10, 0.056, 0.062), (x, 0.008, ELBOW, 0.062, 0.068), (x, 0, ELBOW + 0.14, 0.060, 0.066), (x - s * 0.005, 0, SHOULDER - 0.08, 0.072, 0.084),
              (x - s * 0.03, 0, SHOULDER + 0.015, 0.076, 0.090), (x - s * 0.085, 0, SHOULDER + 0.055, 0.050, 0.070)]
    parts.add(loft(sleeve, 18, wave=lambda a: 1 + 0.02 * math.sin(5 * a)), 'coat', bones, smooth=80)
    cuff = [(x, 0, WRIST + 0.030, 0.076, 0.080), (x, 0, WRIST + 0.034, 0.086, 0.090), (x, 0, WRIST + 0.115, 0.078, 0.082), (x, 0, WRIST + 0.118, 0.066, 0.070)]
    parts.add(loft(cuff, 18), 'lining', 'farm' + side, smooth=60)

    def arm(u, v, off):
        a = math.radians(u)
        return Vector((x + (0.060 + off) * math.cos(a), 0.008 + (0.066 + off) * math.sin(a), v))
    patch(parts, arm, 50, 130, ELBOW - 0.055, ELBOW + 0.060, bones, 'patch' if s > 0 else 'patch2')
    straws(parts, rng, (x, 0, WRIST + 0.055), (0, 0, -1), 22, 0.135, 0.75, 'farm' + side, ring=0.055)
    # a hand of twigs
    hand = 'hand' + side
    parts.add(tube([(x, 0, WRIST + 0.05), (x, 0, WRIST - 0.02), (x, -0.004, WRIST - 0.075)], [0.026, 0.030, 0.034], 8, flat=1.15), 'twig', hand, smooth=60)
    for i, y in enumerate((-0.052, -0.018, 0.016, 0.048)):
        fan = (i - 1.5) * 0.013
        path = [(x, y * 0.55, WRIST - 0.050), (x + s * 0.004, y + fan * 0.3, WRIST - 0.110), (x - s * 0.003, y + fan, WRIST - 0.165), (x + s * 0.002, y + fan * 1.5, WRIST - 0.235)]
        bones_ = chain((hand, 'fing' + side, 'tips' + side), (WRIST - 0.070, WRIST - 0.100, WRIST - 0.165))
        parts.add(tube(path, [0.0150, 0.0130, 0.0120, 0.0045], 6), 'twig', bones_, smooth=50)
        parts.add(ball(0.0155, n=7, m=5), 'twig', 'fing' + side, at=place(path[1]))
        parts.add(ball(0.0145, n=7, m=5), 'twig', 'tips' + side, at=place(path[2]))
    parts.add(tube([(x, -0.026, WRIST - 0.025), (x - s * 0.006, -0.075, WRIST - 0.070), (x - s * 0.010, -0.105, WRIST - 0.130)], [0.0150, 0.0125, 0.0045], 6), 'twig', 'thumb' + side, smooth=50)


def _leg(parts, rng, side, s):
    x = s * BODY.m['hip_x']
    knee = BODY.m['knee']
    bones = chain(('thigh' + side, 'shin' + side), (knee + 0.05, knee - 0.05))
    legs = [(x, 0, 0.235, 0.078, 0.082), (x, 0, 0.30, 0.066, 0.070), (x, 0, knee - 0.08, 0.062, 0.068), (x, -0.006, knee, 0.070, 0.076), (x, 0, knee + 0.18, 0.074, 0.084), (x, 0, 0.96, 0.090, 0.104),
            (x * 0.9, 0, 1.08, 0.080, 0.100)]
    parts.add(loft(legs, 18, wave=lambda a: 1 + 0.03 * math.sin(4 * a + s)), 'denim', bones, smooth=80)

    def leg(u, v, off):
        a = math.radians(u)
        return Vector((x + (0.069 + off) * math.cos(a), -0.006 + (0.075 + off) * math.sin(a), v))
    if s > 0:
        patch(parts, leg, -135, -45, knee - 0.06, knee + 0.075, bones, 'patch')
    straws(parts, rng, (x, 0, 0.26), (0, 0, -1), 20, 0.12, 0.7, 'shin' + side, ring=0.055)
    # a big boot, laced, its toe turned up
    foot = 'foot' + side
    parts.add(loft([(x, 0.012, 0.055, 0.066, 0.086), (x, 0.010, 0.12, 0.062, 0.076), (x, 0.004, 0.20, 0.066, 0.076), (x, 0.0, 0.250, 0.074, 0.084), (x, 0.0, 0.256, 0.064, 0.074)], 16), 'boot',
              chain(('shin' + side, foot), (0.17, 0.08)), smooth=70)
    toe = [Vector((x, 0.090, 0.070)), Vector((x, 0.02, 0.080)), Vector((x, -0.08, 0.078)), Vector((x, -0.170, 0.074)), Vector((x, -0.235, 0.082)), Vector((x, -0.268, 0.096))]
    parts.add(tube(toe, [0.050, 0.076, 0.078, 0.084, 0.070, 0.020], 14, flat=0.86), 'boot', foot, smooth=80)
    sole = [Vector((x + 0.082 * wide, y, z)) for wide, y, z in ((0.0, 0.0, 0.0),)]
    outline = [(0.0, 0.105), (0.052, 0.090), (0.066, 0.03), (0.062, -0.05), (0.082, -0.150), (0.066, -0.225), (0.0, -0.262), (-0.066, -0.225), (-0.082, -0.150), (-0.062, -0.05), (-0.066, 0.03), (-0.052, 0.090)]
    parts.add(rings([[Vector((x + px, py, z)) for px, py in outline] for z in (0.0, 0.026)]), 'sole', foot, bevel=0.005)
    parts.add(put(box(0.120, 0.075, 0.030), (x, 0.060, 0.0)), 'sole', foot, bevel=0.004)
    for i in range(4):
        y, z = -0.062 - 0.026 * i, 0.158 - 0.012 * i
        parts.add(tube([(x - 0.034, y, z - 0.012), (x, y - 0.006, z), (x + 0.034, y, z - 0.012)], 0.0055, 5), 'thread', foot)


def _guitar(parts, rng):
    """Upright in its own space: its neck runs along z, its face looks along -y."""
    bone, at = 'guitar', GUITAR
    profile = [(0.004, -0.300), (0.070, -0.290), (0.135, -0.250), (0.172, -0.180), (0.178, -0.120), (0.158, -0.045), (0.122, 0.020), (0.110, 0.065), (0.122, 0.110), (0.126, 0.150), (0.105, 0.195), (0.062, 0.230),
               (0.030, 0.250)]
    gourd = rings([[Vector((r * math.cos(a), max(-0.055, r * 0.62 * math.sin(a)), z)) for a in [2 * math.pi * i / 30 for i in range(30)]] for r, z in profile])
    parts.add(gourd, 'gourd', bone, at=at, smooth=60)
    face = [(r * 0.93, z) for r, z in profile[1:-1]]
    outline = [(r, z) for r, z in face] + [(-r, z) for r, z in reversed(face)]
    parts.add(put(slab(outline, 0.014), (0, -0.060, 0)), 'top', bone, at=at, bevel=0.004)
    hole = [Vector((0.046 * math.cos(a), -0.068, 0.046 * math.sin(a) + 0.045)) for a in spread(0, 2 * math.pi, 25)]
    parts.add(tube(hole, 0.0055, 6), 'brass', bone, at=at, smooth=80)
    parts.add(put(lathe([(0.044, 0), (0.044, 0.003)], 24), (0, -0.0665, 0.045), (90, 0, 0)), 'ebony', bone, at=at)
    parts.add(put(box(0.130, 0.026, 0.020, 0.8), (0, -0.078, -0.150)), 'ebony', bone, at=at, bevel=0.004)
    parts.add(put(box(0.092, 0.010, 0.010), (0, -0.090, -0.136)), 'brass', bone, at=at, bevel=0.002)
    # the broomstick, with a fingerboard on it
    parts.add(tube([(0, -0.030, 0.18), (0, -0.036, 0.60), (0.004, -0.036, 1.02)], [0.028, 0.0255, 0.0250], 10), 'stick', bone, at=at, smooth=80)
    parts.add(put(box(0.052, 0.018, 0.800, 0.9, 1.0), (0, -0.064, 0.120)), 'ebony', bone, at=at, bevel=0.003)
    z, length = 0.915, 1.05
    for i in range(1, 14):
        fret = z - length * (1 - 2 ** (-i / 12))
        parts.add(put(box(0.050, 0.006, 0.005), (0, -0.0745, fret)), 'brass', bone, at=at)
        if i in (3, 5, 7, 9, 12):
            parts.add(put(ball(0.0065, 0.003, 0.0065, 8, 5), (0, -0.0735, fret + 0.022)), 'white', bone, at=at)
    # the broom at its end: the pegs stick in its binding
    parts.add(put(lathe([(0.030, 0.0), (0.044, 0.02), (0.050, 0.06), (0.060, 0.12), (0.066, 0.135)], 14, squash=0.7), (0, -0.036, 0.930)), 'straw', bone, at=at, smooth=60)
    for h in (0.955, 0.985, 1.015):
        k = 0.041 + (h - 0.955) * 0.30
        ring = [Vector((k * 1.02 * math.cos(a), k * 0.74 * math.sin(a) - 0.036, h)) for a in spread(0, 2 * math.pi, 17)]
        parts.add(tube(ring, 0.0055, 5), 'ribbon', bone, at=at)
    for i in range(70):
        a = 2 * math.pi * rng.random()
        r = math.sqrt(rng.random())
        root = Vector((0.050 * r * math.cos(a), 0.034 * r * math.sin(a) - 0.036, 1.03))
        way = Vector((math.cos(a) * r * 0.42, math.sin(a) * r * 0.25, 1))
        petal(parts, at @ root, at.to_3x3() @ way, at.to_3x3() @ Vector((math.cos(a), math.sin(a), 0)), rng.uniform(0.20, 0.27), 0.016, 'straw', bone, rng.random(), lift=0.02, cup=0.6, rows=2)
    for i in range(3):
        for s in (1, -1):
            h = 0.950 + 0.032 * i
            parts.add(tube([(s * 0.030, -0.036, h), (s * 0.075, -0.036, h)], 0.0045, 5), 'brass', bone, at=at)
            parts.add(put(ball(0.0135, 0.008, 0.011, 8, 6), (s * 0.082, -0.036, h)), 'white', bone, at=at)
    for i in range(5):
        x = (i - 2) * 0.0088
        parts.add(tube([(x * 1.5, -0.094, -0.136), (x, -0.079, 0.915), (x * 1.6, -0.062, 0.965)], 0.0021, 4), 'string', bone, at=at)
    # the strap, over his left shoulder and round his back
    end, neck_ = at @ Vector((0, 0.0, -0.285)), at @ Vector((0, 0.02, 0.21))
    path = [neck_, Vector((0.120, -0.185, 1.50)), Vector((0.155, -0.150, 1.655)), Vector((0.135, -0.02, 1.735)), Vector((0.08, 0.125, 1.66)), Vector((-0.05, 0.175, 1.48)), Vector((-0.17, 0.150, 1.32)),
            Vector((-0.255, 0.02, 1.20)), Vector((-0.330, -0.18, 1.12)), end]
    fine = []
    for a, b in zip(path, path[1:]):
        fine += [a.lerp(b, k / 3) for k in range(3)]
    fine.append(path[-1])
    loops = []
    for i, q in enumerate(fine):
        ahead = (fine[min(i + 1, len(fine) - 1)] - fine[max(i - 1, 0)]).normalized()
        out = Vector((q.x * 0.6, q.y, max(0.0, q.z - 1.6) * 3)).normalized()
        across = ahead.cross(out).normalized()
        out = across.cross(ahead).normalized()
        loops.append([q + across * 0.024 + out * 0.004, q + across * 0.024 - out * 0.004, q - across * 0.024 - out * 0.004, q - across * 0.024 + out * 0.004])
    parts.add(rings(loops), 'boot', 'chest', smooth=60)


SHAPES = {}
