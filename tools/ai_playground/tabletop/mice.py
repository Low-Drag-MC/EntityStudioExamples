"""What the mice have in common: fur, ears, a snout, hands, feet and a tail. Built a man's height, like the toys."""
import math
import random

from mathutils import Vector

from body import Human
from kit import (ball, between, chain, dye, flesh, lathe, lerp, loft, near, paint, petal, place, put, rings, shell, spread, toward, tube)

dye('fur', (0.300, 0.230, 0.180), rough=0.92, kind='skin', bump=0.55, scale=2.2, spots=11.0, spotted=0.0)
dye('bare', (0.760, 0.330, 0.290), vein=(0.60, 0.22, 0.20), edge=(0.92, 0.55, 0.50), dirt=(0.26, 0.08, 0.07), rough=0.50, bump=0.12)
dye('nose', (0.640, 0.170, 0.170), edge=(0.95, 0.60, 0.58), rough=0.25, bump=0.0)
dye('bead', (0.008, 0.006, 0.008), edge=(0.08, 0.07, 0.08), rough=0.06, bump=0.0)
dye('tooth', (0.880, 0.800, 0.580), rough=0.3)
dye('match', (0.700, 0.480, 0.260), vein=(0.52, 0.32, 0.14), edge=(0.86, 0.68, 0.44), rough=0.6, kind='wood', bump=0.1, scale=1.4)
dye('sulphur', (0.560, 0.030, 0.022), vein=(0.40, 0.016, 0.014), edge=(0.80, 0.24, 0.18), rough=0.85, bump=0.5, scale=3.0)
dye('steel', (0.640, 0.680, 0.730), vein=(0.52, 0.56, 0.61), edge=(0.92, 0.95, 1.0), dirt=(0.16, 0.17, 0.20), rough=0.24, metal=0.85, bump=0.03)
dye('gold', (0.930, 0.600, 0.150), vein=(0.72, 0.42, 0.08), edge=(1.0, 0.87, 0.50), dirt=(0.25, 0.13, 0.03), rough=0.26, metal=0.85, bump=0.03)
dye('thread', (0.720, 0.620, 0.440), vein=(0.46, 0.38, 0.24), edge=(0.90, 0.84, 0.68), rough=0.9, kind='cloth', scale=1.6, bump=0.2)
dye('leather', (0.200, 0.085, 0.034), vein=(0.12, 0.045, 0.016), edge=(0.46, 0.26, 0.13), dirt=(0.05, 0.02, 0.008), rough=0.6, bump=0.2)

BROWN, GREY, DARK, PALE = (0.330, 0.190, 0.110), (0.265, 0.245, 0.240), (0.090, 0.080, 0.086), (0.640, 0.540, 0.430)
TRUNK_FORMS = [((0, 0.020, 0.560), (0.235, 0.225, 0.230)), ((0, 0.0, 0.860), (0.180, 0.170, 0.210)), ((0, -0.010, 1.040), (0.120, 0.120, 0.120))]


def mouse(extra=(), ears=True, tails=3, kind=Human, **over):
    tail = [('tail1', (0, 0.200, 0.440), (0, 0.440, 0.300), 'hips'), ('tail2', (0, 0.440, 0.300), (0, 0.720, 0.200), 'tail1'), ('tail3', (0, 0.720, 0.200), (0, 1.020, 0.190), 'tail2')][:tails]
    ear = [('ear' + side, (s * 0.120, 0.050, 1.400), (s * 0.240, 0.080, 1.620), 'head') for side, s in (('.L', 1), ('.R', -1))] if ears else []
    m = dict(hip=0.480, hip_x=0.130, knee=0.300, ankle=0.080, waist=0.600, chest=0.760, neck=1.050, head=1.120, top=1.450, shoulder_x=0.225, shoulder=0.960, elbow=0.760, wrist=0.570, fist=0.062, clav=0.08)
    m.update(over)
    body = kind(extra=tuple(tail + ear) + tuple(extra), **m)
    body.height = 1.66
    return body


SPINE = chain(('chest', 'waist', 'hips'), (0.860, 0.700, 0.560))


def fur(back, belly=PALE):
    def of(p, n):
        front = between(-0.15, -0.75, n.y) * between(0.24, 0.10, abs(p.x))
        under = between(0.1, -0.6, n.z)
        return lerp(lerp(back, tuple(0.62 * v for v in back), between(0.3, 0.9, n.z) * 0.5), belly, max(front * 0.85, under * 0.9))
    return of


def trunk(parts, coat, belly=PALE, wide=1.0):
    forms = [put(ball(rx * wide, ry * wide, rz, 20, 14), c) for c, (rx, ry, rz) in TRUNK_FORMS]
    skin, _ = flesh(forms, 0.030, 5, 900)
    parts.add(paint(skin, fur(coat, belly)), 'fur', SPINE, smooth=180)


def head(parts, coat, belly=PALE, ears=1.0, whiskers=True, stiff=False):
    """stiff: the ears go with the head, having no bones of their own."""
    forms = [put(ball(0.190, 0.200, 0.178, 20, 14), (0, 0.000, 1.265)), put(ball(0.140, 0.150, 0.125, 18, 12), (0, -0.130, 1.215)), put(ball(0.082, 0.120, 0.072, 16, 10), (0, -0.265, 1.190))]
    for s in (1, -1):
        forms.append(put(ball(0.090, 0.080, 0.080, 14, 10), (s * 0.085, -0.125, 1.185)))
    skin, _ = flesh(forms, 0.022, 5, 1100)

    def colour(p, n):
        under = max(between(0.0, -0.55, n.z), between(1.200, 1.150, p.z) * between(0.05, -0.1, p.y))
        return lerp(lerp(coat, tuple(0.62 * v for v in coat), between(0.3, 0.9, n.z) * 0.5), belly, under)
    parts.add(paint(skin, colour), 'fur', 'head', smooth=180)
    parts.add(put(ball(0.036, 0.030, 0.030, 12, 8), (0, -0.392, 1.205)), 'nose', 'head', smooth=80)
    for s in (1, -1):
        parts.add(put(ball(0.040, 0.030, 0.046, 14, 10), (s * 0.112, -0.196, 1.300), (0, 0, s * 38)), 'bead', 'head', smooth=80)
        if whiskers:
            for i, up in enumerate((-0.05, 0.0, 0.05)):
                a = Vector((s * 0.062, -0.305, 1.180 + 0.3 * up))
                parts.add(tube([a, a + Vector((s * 0.110, 0.010, 0.010 + up)), a + Vector((s * 0.200, 0.050, up * 1.4 - 0.01))], [0.009, 0.008, 0.003], 4), 'tooth', 'head', smooth=80)
    parts.add(put(loft([(0, 0, 0, 0.020, 0.008), (0, 0, 0.034, 0.018, 0.010)], 8, 4), (0, -0.345, 1.118)), 'tooth', 'head', smooth=40)
    # ---- ears: cups with a bare inner side
    r = 0.160 * ears
    for s in (1, -1):
        bone = 'head' if stiff else 'ear.L' if s > 0 else 'ear.R'
        root, out = Vector((s * 0.128, 0.040, 1.395)), Vector((s * 0.62, 0.10, 1.0)).normalized()
        face = Vector((s * 0.34, -1.0, 0.10)).normalized()
        face = (face - out * face.dot(out)).normalized()
        side = out.cross(face)
        n = 15

        def cup(q, a, off=0.0):
            u, v = q * math.cos(a), q * math.sin(a)
            return root + out * (r * (0.88 + v)) + side * (u * r * 0.94) + face * (-(0.32 * (1 - q * q)) * r + off + 0.06 * r * v)
        rim = [2 * math.pi * i / n for i in range(n)]
        loops = [[cup(q, a, -0.013) for a in rim] for q in (0.02, 0.55, 0.92)] + [[cup(1.0, a, 0.0) for a in rim]] + [[cup(0.95, a, 0.010) for a in rim], [cup(0.86, a, 0.004) for a in rim]]
        parts.add(paint(rings(loops, caps=True), lambda p, nn: coat), 'fur', bone, smooth=80)
        parts.add(rings([[cup(q, a, 0.004) for a in rim] for q in (0.02, 0.5, 0.88)]), 'bare', bone, smooth=80, open_=True)


def tail(parts, stiff=False):
    path = [(0, 0.180, 0.450), (0, 0.300, 0.370), (0, 0.440, 0.300), (0, 0.580, 0.240), (0, 0.720, 0.200), (0, 0.870, 0.185), (0, 1.020, 0.190), (0, 1.150, 0.215)]
    of = near({'tail1': (path[0], path[2], 0.03), 'tail2': (path[2], path[4], 0.02), 'tail3': (path[4], path[7], 0.01)}, 0.05) if not stiff else 'tail1'
    parts.add(tube(path, [0.044, 0.038, 0.033, 0.029, 0.025, 0.021, 0.016, 0.006], 8), 'bare', of, smooth=80)


def leg(parts, body, cloth=None, coat=GREY, thick=1.0, low=0.17):
    m = body.m
    x, knee, hip = m['hip_x'], m['knee'], m['hip']
    bones = chain(('thigh.L', 'shin.L'), (knee + 0.04, knee - 0.04))
    k = thick
    rows = [(x, 0, 0.070, 0.036, 0.042), (x, 0, knee - 0.06, 0.052 * k, 0.060 * k), (x, 0, knee + 0.04, 0.078 * k, 0.090 * k), (x, 0.01, hip - 0.02, 0.105 * k, 0.125 * k), (x * 0.8, 0.02, hip + 0.10, 0.090 * k, 0.110 * k)]
    parts.add(paint(loft(rows, 12), lambda p, n: coat), 'fur', bones, mirror=True, smooth=80)
    if cloth:
        rows = [(x, 0, low, 0.076 * k, 0.082 * k), (x, 0, low + 0.02, 0.082 * k, 0.090 * k), (x, 0, knee + 0.04, 0.094 * k, 0.106 * k), (x, 0.01, hip - 0.02, 0.120 * k, 0.140 * k), (x * 0.8, 0.02, hip + 0.10, 0.110 * k, 0.130 * k)]
        parts.add(loft(rows, 14), cloth, bones, mirror=True, smooth=60)
    foot = [(x, 0.055, 0.036), (x, -0.010, 0.044), (x, -0.100, 0.034), (x, -0.165, 0.026)]
    parts.add(tube(foot, [0.030, 0.044, 0.044, 0.030], 10, flat=0.70), 'bare', 'foot.L', mirror=True, smooth=80)
    for d in (-0.030, 0.0, 0.030):
        parts.add(tube([(x + d * 0.8, -0.140, 0.026), (x + d * 1.5, -0.205, 0.020)], [0.018, 0.010], 7), 'bare', 'foot.L', mirror=True, smooth=80)


def arm(parts, body, cloth=None, coat=GREY, thick=1.0, low=0.05, stuff='bare'):
    m = body.m
    x, top, elbow, wrist, fist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist'], m['fist']
    k = thick
    bones = chain(('uarm.L', 'farm.L'), (elbow + 0.04, elbow - 0.04))
    rows = [(x, 0, wrist, 0.036 * k, 0.038 * k), (x, 0, elbow, 0.050 * k, 0.054 * k), (x - 0.010, 0, top - 0.02, 0.066 * k, 0.074 * k), (x - 0.05, 0, top + 0.040, 0.046 * k, 0.060 * k)]
    parts.add(paint(loft(rows, 10), lambda p, n: coat), 'fur', bones, mirror=True, smooth=80)
    if cloth:
        z = wrist + low
        rows = [(x, 0, z, 0.052 * k, 0.056 * k), (x, 0, z + 0.016, 0.060 * k, 0.064 * k), (x, 0, elbow, 0.064 * k, 0.070 * k), (x - 0.010, 0, top - 0.02, 0.078 * k, 0.088 * k), (x - 0.05, 0, top + 0.055, 0.056 * k, 0.074 * k)]
        parts.add(loft(rows, 12), cloth, bones, mirror=True, smooth=60)
    grip = wrist - fist
    parts.add(loft([(x, 0, grip - 0.046, 0.026, 0.036), (x, 0, grip - 0.020, 0.042, 0.048), (x, 0, grip + 0.022, 0.042, 0.048), (x, 0, wrist + 0.012, 0.030, 0.034)], 10, 2.4), stuff, 'hand.L', mirror=True, smooth=80)
    parts.add(tube([(x - 0.030, -0.022, grip + 0.028), (x - 0.050, -0.040, grip), (x - 0.034, -0.052, grip - 0.022)], [0.016, 0.017, 0.012], 7), stuff, 'hand.L', mirror=True, smooth=80)


def round_it(a, z, wide=1.0, grow=0.0):
    """A place on the trunk: a in degrees, 0 the front, 90 its left."""
    best = 0.0
    r = math.radians(a)
    out = Vector((0, 0, z))
    for (cx, cy, cz), (rx, ry, rz) in TRUNK_FORMS:
        k = 1 - ((z - cz) / (rz * 1.06)) ** 2
        if k <= 0:
            continue
        k = math.sqrt(k)
        far = 1 / math.sqrt((math.sin(r) / (rx * wide * k)) ** 2 + (math.cos(r) / (ry * wide * k)) ** 2)
        if far > best:
            best = far
            out = Vector(((far + grow) * math.sin(r), cy - (far + grow) * math.cos(r), z))
    return out


def smock(parts, stuff, high=1.060, low=0.440, wide=1.0, gap=0.0, thick=0.014, grow=0.016, flare=0.06, trim=None, folds=8):
    """A sleeveless coat; gap is the angle it stands open before."""
    def cloth(u, v, off=0.0):
        a = gap + (360 - 2 * gap) * u
        z = low + (high - low) * v
        hem = between(0.45, 0.0, v)
        p = round_it(a, max(z, 0.52), wide, grow + off)
        o = Vector((math.sin(math.radians(a)), -math.cos(math.radians(a)), 0))
        return Vector((p.x, p.y, z)) + o * (flare * hem * (1 + 0.28 * math.sin(math.radians(a) * folds)))
    us = spread(0, 1, 33)
    parts.add(shell(cloth, us, spread(0, 1, 11), thick), stuff, SPINE, smooth=60)
    if trim:
        parts.add(tube([cloth(u, 0.0) for u in us], 0.013, 6), trim, SPINE, smooth=80)
        if gap:
            for u in (0.0, 1.0):
                parts.add(tube([cloth(u, v) for v in spread(0, 1, 12)], 0.012, 6), trim, SPINE, smooth=80)
    return cloth


def girdle(parts, z, stuff, wide=1.0, grow=0.034, r=0.018, bone=SPINE):
    parts.add(tube([round_it(a, z, wide, grow) for a in spread(0, 360, 31)], r, 7), stuff, bone, smooth=80)
