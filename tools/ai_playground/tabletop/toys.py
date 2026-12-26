"""What the tin people have in common: painted tin and wood, limbs, coats, belts, straps. Built a man's height and more, and
made small when they are written (units.py)."""
import math

from mathutils import Matrix, Vector

from body import Human
from kit import (ball, between, box, chain, dye, lathe, loft, paint, place, put, rings, shell, slab, spread, toward, tube)

TIN = (0.50, 0.52, 0.55)

dye('red', (0.560, 0.026, 0.020), vein=(0.430, 0.016, 0.014), edge=(0.80, 0.30, 0.22), dirt=(0.120, 0.006, 0.006), rough=0.30, wear=0.5, bump=0.03)
dye('blue', (0.020, 0.075, 0.300), vein=(0.012, 0.050, 0.220), edge=(0.20, 0.32, 0.62), dirt=(0.006, 0.014, 0.060), rough=0.30, wear=0.5, bump=0.03)
dye('navy', (0.012, 0.022, 0.075), vein=(0.008, 0.014, 0.050), edge=(0.11, 0.15, 0.30), dirt=(0.004, 0.006, 0.020), rough=0.32, wear=0.5, bump=0.03)
dye('white', (0.780, 0.750, 0.660), vein=(0.68, 0.64, 0.54), edge=(0.93, 0.91, 0.84), dirt=(0.30, 0.26, 0.19), rough=0.34, wear=0.5, bump=0.03)
dye('black', (0.016, 0.015, 0.018), vein=(0.010, 0.010, 0.012), edge=(0.11, 0.11, 0.13), dirt=(0.005, 0.005, 0.006), rough=0.22, wear=0.6, bump=0.02)
dye('gold', (0.930, 0.600, 0.150), vein=(0.72, 0.42, 0.08), edge=(1.0, 0.87, 0.50), dirt=(0.25, 0.13, 0.03), rough=0.26, metal=0.85, bump=0.03)
dye('steel', (0.640, 0.680, 0.730), vein=(0.52, 0.56, 0.61), edge=(0.92, 0.95, 1.0), dirt=(0.16, 0.17, 0.20), rough=0.24, metal=0.85, bump=0.03)
dye('face', (0.850, 0.520, 0.340), rough=0.32, kind='skin', bump=0.01)
dye('eye', (0.012, 0.010, 0.012), edge=(0.06, 0.06, 0.08), rough=0.10, bump=0.0)
dye('hair', (0.075, 0.032, 0.014), edge=(0.22, 0.11, 0.05), rough=0.45, bump=0.1)
dye('bearskin', (0.026, 0.023, 0.028), vein=(0.011, 0.010, 0.013), edge=(0.10, 0.09, 0.11), rough=0.75, bump=0.9, scale=3.0)
dye('stock', (0.300, 0.110, 0.036), vein=(0.17, 0.054, 0.015), edge=(0.58, 0.32, 0.14), dirt=(0.07, 0.02, 0.006), rough=0.38, kind='wood', bump=0.08)
dye('cork', (0.520, 0.290, 0.130), vein=(0.36, 0.17, 0.065), edge=(0.72, 0.48, 0.26), rough=0.9, bump=0.4, scale=3.0)

SKIN, BLUSH = (0.850, 0.520, 0.340), (0.820, 0.180, 0.130)


class Trunk:
    """A body by its rings: (z, half its width, half its depth, how far forward), and places on it by angle and height."""

    def __init__(self, *rows):
        self.rows = rows

    def ring(self, z):
        rows = self.rows
        z = min(max(z, rows[0][0]), rows[-1][0])
        for a, b in zip(rows, rows[1:]):
            if z <= b[0]:
                t = (z - a[0]) / (b[0] - a[0])
                t = t * t * (3 - 2 * t)
                return [p + (q - p) * t for p, q in zip(a[1:], b[1:])]
        return list(rows[-1][1:])

    def at(self, a, z, grow=0.0):
        """a in degrees: 0 is the front, 90 its left."""
        rx, ry, y = self.ring(z)
        r = math.radians(a)
        return Vector(((rx + grow) * math.sin(r), y - (ry + grow) * math.cos(r), z))

    def out(self, a, z):
        rx, ry, _ = self.ring(z)
        r = math.radians(a)
        return Vector((math.sin(r) / rx, -math.cos(r) / ry, 0)).normalized()

    def mesh(self, low, high, n=20, steps=9, grow=0.0):
        return loft([(0, self.ring(z)[2], z, self.ring(z)[0] + grow, self.ring(z)[1] + grow) for z in spread(low, high, steps)], n)


def strap(points, outs, wide, thick):
    """A flat band along a path that lies on something: outs say which way is off it."""
    points, loops = [Vector(p) for p in points], []
    for i, (p, o) in enumerate(zip(points, outs)):
        ahead = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        o = Vector(o)
        o = (o - ahead * o.dot(ahead)).normalized()
        side = ahead.cross(o) * wide / 2
        loops.append([p - side, p + side, p + side + o * thick, p - side + o * thick])
    return rings(loops)


def belt(parts, trunk, path, wide, thick, material, bone, grow=0.004, steps=9, smooth=60):
    """path: (angle, height) pairs on a trunk; between them it runs straight."""
    points, outs = [], []
    for (a0, z0), (a1, z1) in zip(path, path[1:]):
        for t in spread(0, 1, steps)[:-1] + ([1.0] if (a1, z1) == path[-1] else []):
            a, z = a0 + (a1 - a0) * t, z0 + (z1 - z0) * t
            points.append(trunk.at(a, z, grow))
            outs.append(trunk.out(a, z))
    parts.add(strap(points, outs, wide, thick), material, bone, smooth=smooth)


def knob(parts, at, out, r, material, bone, n=10):
    """A button."""
    at = Vector(at)
    parts.add(lathe([(r, -r * 0.3), (r, r * 0.25), (r * 0.6, r * 0.6), (0.0005, r * 0.7)], n), material, bone, at=toward(at, at + Vector(out)), smooth=60)


def hoop(parts, trunk, z, wide, thick, material, bone, n=24, grow=0.004):
    parts.add(loft([(0, trunk.ring(h)[2], h, trunk.ring(h)[0] + grow + g, trunk.ring(h)[1] + grow + g) for h, g in
                    ((z - wide / 2, 0), (z - wide / 2 + thick * 0.4, thick), (z + wide / 2 - thick * 0.4, thick), (z + wide / 2, 0))], n), material, bone, smooth=50)


def leg(parts, body, boots, cloth, high, stripe=None, thick=1.0, n=14):
    """A boot up to `high` and a trouser leg over it, on both sides."""
    m = body.m
    x, knee, hip = m['hip_x'], m['knee'], m['hip']
    bones = chain(('thigh.L', 'shin.L'), (knee + 0.04, knee - 0.04))
    k = thick
    parts.add(loft([(x, 0, high - 0.02, 0.066 * k, 0.070 * k), (x, 0, knee, 0.074 * k, 0.078 * k), (x, 0, hip - 0.10, 0.092 * k, 0.098 * k), (x * 0.9, 0, hip + 0.05, 0.090 * k, 0.105 * k)], n), cloth, bones, mirror=True, smooth=70)
    parts.add(loft([(x, 0.004, 0.062, 0.062 * k, 0.074 * k), (x, 0, 0.14, 0.060 * k, 0.066 * k), (x, 0, high - 0.05, 0.079 * k, 0.083 * k), (x, 0, high, 0.085 * k, 0.089 * k), (x, 0, high + 0.004, 0.068 * k, 0.070 * k)], n), boots, 'shin.L',
              mirror=True, smooth=60)
    foot = [(x, 0.075, 0.040), (x, 0.02, 0.058), (x, -0.075, 0.052), (x, -0.165, 0.040), (x, -0.200, 0.036)]
    parts.add(tube(foot, [0.040 * k, 0.066 * k, 0.068 * k, 0.054 * k, 0.022 * k], 12, flat=0.78), boots, 'foot.L', mirror=True, smooth=80)
    parts.add(put(slab([(-0.045 * k, 0), (0.045 * k, 0), (0.045 * k, 0.020), (-0.045 * k, 0.020)], 0.075), (x, 0.055, 0)), boots, 'foot.L', mirror=True, bevel=0.004)
    if stripe:
        parts.add(strap([(x + 0.074 * k, 0, high + 0.01), (x + 0.078 * k, 0, knee), (x + 0.095 * k, 0, hip - 0.05)], [(1, 0, 0)] * 3, 0.030, 0.008), stripe, bones, mirror=True, smooth=60)


def arm(parts, body, cloth, cuff, glove, thick=1.0, n=12, cuffed=0.10):
    m = body.m
    x, top, elbow, wrist, fist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist'], m['fist']
    k = thick
    bones = chain(('uarm.L', 'farm.L'), (elbow + 0.04, elbow - 0.04))
    parts.add(loft([(x, 0, wrist - 0.005, 0.050 * k, 0.054 * k), (x, 0, elbow, 0.058 * k, 0.064 * k), (x, 0, (elbow + top) / 2, 0.066 * k, 0.072 * k), (x - 0.008, 0, top - 0.01, 0.076 * k, 0.080 * k),
                    (x - 0.03, 0, top + 0.055 * k, 0.050 * k, 0.060 * k)], n), cloth, bones, mirror=True, smooth=70)
    parts.add(loft([(x, 0, wrist - 0.012, 0.056 * k, 0.060 * k), (x, 0, wrist + cuffed - 0.02, 0.071 * k, 0.076 * k), (x, 0, wrist + cuffed, 0.071 * k, 0.076 * k), (x, 0, wrist + cuffed + 0.004, 0.054 * k, 0.058 * k)], n), cuff, 'farm.L', mirror=True, smooth=50)
    hand(parts, body, glove, k)


def hand(parts, body, stuff, k=1.0):
    """A mitten closed round what it may hold: its grip runs forward."""
    m = body.m
    x, grip = m['shoulder_x'], m['wrist'] - m['fist']
    parts.add(loft([(x, 0, grip - 0.058 * k, 0.034 * k, 0.044 * k), (x, 0, grip - 0.030 * k, 0.054 * k, 0.060 * k), (x, 0, grip + 0.022 * k, 0.056 * k, 0.061 * k), (x, 0, m['wrist'] + 0.012, 0.042 * k, 0.046 * k)], 12, 2.6), stuff, 'hand.L',
              mirror=True, smooth=80)
    parts.add(tube([(x - 0.040 * k, -0.030 * k, grip + 0.035 * k), (x - 0.062 * k, -0.050 * k, grip), (x - 0.040 * k, -0.062 * k, grip - 0.028 * k)], [0.020 * k, 0.022 * k, 0.017 * k], 8), stuff, 'hand.L', mirror=True, smooth=80)


def head(parts, z, r, blush=True, material='face', n=22):
    """A round painted head about z, its face to -y."""
    def colour(p, nrm):
        red = 0.0
        for s in (1, -1):
            d = (Vector((p.x, 0, p.z)) - Vector((s * r * 0.58, 0, z - r * 0.22))).length
            red = max(red, between(r * 0.38, r * 0.12, d) * between(0.0, -0.3 * r, p.y))
        return tuple(a + (b - a) * 0.75 * red for a, b in zip(SKIN, BLUSH))
    parts.add(paint(put(ball(r * 0.98, r * 0.95, r, n, 14), (0, 0, z)), colour if blush else lambda p, nrm: SKIN), material, 'head', smooth=180)


def features(parts, z, r, moustache='hair', eyes=0.36, brow=True):
    face = lambda x, h, off=0.0: Vector((x, -math.sqrt(max(0.0, 1 - (x / (r * 0.98)) ** 2 - (h / r) ** 2)) * r * 0.95 - off, z + h))
    for s in (1, -1):
        p = face(s * r * eyes, r * 0.10, -0.004)
        parts.add(ball(r * 0.115, r * 0.06, r * 0.165, 12, 8), 'eye', 'head', at=place(p, (0, 0, s * 22)), smooth=80)
        if brow:
            a, b = face(s * r * 0.20, r * 0.40, 0.002), face(s * r * 0.56, r * 0.36, 0.0)
            parts.add(tube([a, (a + b) / 2 + Vector((0, -0.006, 0.014)), b], [0.010, 0.014, 0.008], 6), moustache or 'hair', 'head', smooth=80)
        if moustache:
            pts = [face(s * r * 0.04, -r * 0.24, 0.006), face(s * r * 0.24, -r * 0.27, 0.014), face(s * r * 0.44, -r * 0.20, 0.010), face(s * r * 0.54, -r * 0.08, 0.004)]
            parts.add(tube(pts, [0.020, 0.026, 0.016, 0.005], 7), moustache, 'head', smooth=80)
    p = face(0, -r * 0.06, 0.0)
    parts.add(paint(ball(r * 0.13, r * 0.16, r * 0.13, 10, 8), lambda q, nrm: (0.80, 0.36, 0.24)), 'face', 'head', at=place(p), smooth=180)


def tails(parts, trunk, material, lining, waist, low, bone='hips', gap=34, flare=0.075):
    """The two skirts of a coat, open before."""
    def cloth(a, v):
        z = waist + (low - waist) * v
        p, o = trunk.at(a, max(z, trunk.rows[0][0]), 0.010), trunk.out(a, max(z, trunk.rows[0][0]))
        return Vector((p.x, p.y, z)) + o * (flare * v ** 1.3 + 0.012 * v * math.sin(math.radians(a) * 7))
    for a0, a1 in ((gap, 176), (184, 360 - gap)):
        parts.add(shell(lambda u, v: cloth(a0 + (a1 - a0) * u, v * (1 - 0.30 * between(0.35, 0.0, u if a0 < 90 else 1 - u))), spread(0, 1, 13), spread(0, 1, 6), 0.014), material, bone, smooth=60)
        parts.add(shell(lambda u, v: cloth(a0 + (a1 - a0) * u, (0.93 + 0.09 * v) * (1 - 0.30 * between(0.35, 0.0, u if a0 < 90 else 1 - u))) + Vector((0, 0, -0.001)), spread(0, 1, 13), (0, 1), 0.020), lining, bone, smooth=60)


def epaulette(parts, body, material='gold', k=1.0, fringe=True):
    m = body.m
    x, z = m['shoulder_x'] - 0.005, m['shoulder'] + 0.052 * k
    parts.add(put(lathe([(0.085 * k, 0), (0.090 * k, 0.014), (0.070 * k, 0.030), (0.0005, 0.040)], 16), (x, 0, z)), material, 'clav.L', mirror=True, smooth=60)
    if fringe:
        for i in range(11):
            a = math.radians(-100 + 200 * i / 10)
            p = Vector((x + 0.080 * k * math.cos(a), 0.080 * k * math.sin(a), z + 0.006))
            parts.add(tube([p, p + Vector((0.016 * math.cos(a), 0.016 * math.sin(a), -0.030)), p + Vector((0.014 * math.cos(a), 0.014 * math.sin(a), -0.070 * k))], [0.012, 0.014, 0.010], 5), material, 'clav.L', mirror=True, smooth=80)


def tin_man(**more):
    m = dict(hip=0.70, hip_x=0.112, knee=0.39, ankle=0.09, waist=0.80, chest=0.96, neck=1.20, head=1.25, top=1.70, shoulder_x=0.275, shoulder=1.12, elbow=0.90, wrist=0.69, fist=0.070, clav=0.10)
    m.update(more)
    return Human(**m)
