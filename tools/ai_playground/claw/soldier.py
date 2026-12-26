"""A soldier of tin, all bearskin: thin, stiff, and slippery as paint."""
import math

from mathutils import Matrix, Vector

from kit import ball, between, box, curved, dye, lathe, loft, paint, place, put, ring_of, rings, shell, soft, spread, toward, tube
from sewing import Skin, facing, ribbon

dye('tin_red', (0.560, 0.022, 0.018), vein=(0.44, 0.014, 0.012), edge=(0.85, 0.34, 0.25), dirt=(0.14, 0.006, 0.006), rough=0.20, wear=0.35, bump=0.02)
dye('tin_navy', (0.014, 0.026, 0.095), edge=(0.12, 0.17, 0.34), dirt=(0.004, 0.006, 0.02), rough=0.22, wear=0.35, bump=0.02)
dye('tin_white', (0.800, 0.770, 0.690), edge=(0.95, 0.93, 0.87), dirt=(0.36, 0.31, 0.24), rough=0.24, wear=0.3, bump=0.02)
dye('tin_black', (0.014, 0.013, 0.016), edge=(0.10, 0.10, 0.12), rough=0.14, wear=0.4, bump=0.01)
dye('tin_gold', (0.920, 0.600, 0.160), rough=0.22, metal=0.9, bump=0.02)
dye('tin_face', (0.850, 0.520, 0.340), rough=0.22, kind='skin', bump=0.0)
dye('bearskin', (0.014, 0.012, 0.016), edge=(0.05, 0.05, 0.06), rough=0.95, fuzz=0.35, bump=1.0, kind='plush', scale=0.7, wear=0.0)
dye('tin_plume', (0.700, 0.030, 0.030), edge=(0.85, 0.12, 0.10), rough=0.85, kind='felt', bump=0.5)

SKIN, BLUSH = (0.850, 0.520, 0.340), (0.800, 0.150, 0.110)


def model(parts):
    # legs, two in one stance, and a seam of gold
    leg = lathe(curved([(0.105, 0.130), (0.100, 0.200), (0.098, 0.360), (0.122, 0.520), (0.136, 0.640), (0.10, 0.70)], 3), 18)
    trousers = Skin(leg)
    parts.add(put(leg, (0.138, 0, 0)), 'tin_navy', 'leg_l', smooth=180, mirror=True)
    seam = [trousers.round(90, z) for z in spread(0.17, 0.62, 7)]
    parts.add(tube([p + Vector((0.138, 0, 0)) + n * 0.002 for p, n in seam], 0.0125, 6), 'tin_red', 'leg_l', smooth=180, mirror=True)
    boot = put(soft([(0, -0.045, 0.0, 0.112, 0.175), (0, -0.045, 0.020, 0.116, 0.180), (0, -0.040, 0.075, 0.108, 0.160), (0, -0.008, 0.130, 0.100, 0.112), (0, 0, 0.200, 0.108, 0.110), (0, 0, 0.225, 0.110, 0.112)], 20, 2, 2.2), (0.140, 0, 0))
    parts.add(boot, 'tin_black', 'leg_l', smooth=60, mirror=True)

    # the coat: a barrel, tight at the waist
    coat = soft([(0, 0, 0.560, 0.262, 0.225), (0, 0, 0.620, 0.265, 0.226), (0, 0, 0.740, 0.232, 0.196), (0, 0, 0.800, 0.228, 0.192), (0, -0.008, 0.950, 0.262, 0.222), (0, -0.012, 1.080, 0.285, 0.232), (0, 0, 1.190, 0.262, 0.200), (0, 0, 1.270, 0.170, 0.150), (0, 0, 1.315, 0.100, 0.100)], 28, 3)
    skin = Skin(coat)
    parts.add(coat, 'tin_red', 'torso', smooth=180)
    parts.add(ring_of([skin.round(a, 0.575)[0] for a in range(0, 360, 12)], 0.020, 6), 'tin_white', 'torso', smooth=180)

    def band(path, wide, thick, stuff):
        """Laid flat on the coat, through places told by angle and height."""
        loops = []
        points = []
        for (a0, z0), (a1, z1) in zip(path, path[1:]):
            points += [(a0 + (a1 - a0) * t, z0 + (z1 - z0) * t) for t in spread(0, 1, 8)[:-1]]
        points.append(path[-1])
        spots = [skin.round(a, z) for a, z in points]
        for i, (p, n) in enumerate(spots):
            ahead = (spots[min(i + 1, len(spots) - 1)][0] - spots[max(i - 1, 0)][0]).normalized()
            side = ahead.cross(n).normalized() * wide / 2
            loops.append([p - side - n * 0.004, p + side - n * 0.004, p + side * 0.9 + n * thick, p - side * 0.9 + n * thick])
        parts.add(rings(loops), stuff, 'torso', smooth=50)
    for s in (1, -1):
        band([(-62 * s, 1.205), (-28 * s, 1.06), (24 * s, 0.86), (52 * s, 0.77)], 0.070, 0.013 if s > 0 else 0.020, 'tin_white')
        band([(-118 * s, 1.205), (-150 * s, 1.06), (-203 * s, 0.88), (-234 * s, 0.77)], 0.070, 0.013 if s > 0 else 0.020, 'tin_white')
    band([(a, 0.765) for a in range(0, 361, 45)], 0.085, 0.024, 'tin_white')
    for z, w, stuff in ((0.965, 0.085, 'tin_gold'), (0.765, 0.105, 'tin_gold')):
        p, n = skin.front(0, z)
        parts.add(put(box(w, 0.030, w * 0.85), (0, 0, -w * 0.42)), stuff, 'torso', at=facing(p + n * 0.026, n), bevel=0.008, smooth=40)
    for s in (1, -1):
        for z in (1.13, 1.03, 0.90):
            p, n = skin.front(s * 0.155, z)
            parts.add(lathe([(0.026, -0.006), (0.026, 0.008), (0.014, 0.020), (0.0005, 0.022)], 10), 'tin_gold', 'torso', at=toward(p, p + n), smooth=60)
    parts.add(lathe(curved([(0.150, 1.235), (0.172, 1.250), (0.158, 1.310), (0.136, 1.340)], 2), 24), 'tin_navy', 'torso', smooth=80)
    parts.add(ring_of([(math.cos(t) * 0.163, math.sin(t) * 0.158, 1.300) for t in [2 * math.pi * i / 24 for i in range(24)]], 0.012, 6), 'tin_gold', 'torso', smooth=180)

    # arms at the seams, fringed shoulders
    arm = [(0.330, 0, 1.170), (0.352, 0, 1.050), (0.374, 0, 0.900), (0.392, 0, 0.775)]
    parts.add(tube(arm, [0.092, 0.088, 0.078, 0.074], 16), 'tin_red', 'arm_l', smooth=180, mirror=True)
    parts.add(put(ball(0.094, 0.094, 0.075, 16, 10), arm[0]), 'tin_red', 'arm_l', smooth=180, mirror=True)
    parts.add(tube([(0.380, 0, 0.850), (0.394, 0, 0.765)], [0.089, 0.092], 16), 'tin_navy', 'arm_l', smooth=60, mirror=True)
    parts.add(ring_of([Vector((0.381, 0, 0.848)) + Vector((math.cos(t) * 0.089, math.sin(t) * 0.090, -math.cos(t) * 0.014)) for t in [2 * math.pi * i / 18 for i in range(18)]], 0.012, 6), 'tin_gold', 'arm_l', smooth=180, mirror=True)
    parts.add(put(soft([(0, 0, -0.095, 0.030, 0.040), (0, -0.005, -0.070, 0.056, 0.064), (0, 0, -0.010, 0.064, 0.070), (0, 0, 0.030, 0.056, 0.060)], 14, 2), (0.402, 0, 0.715)), 'tin_white', 'arm_l', smooth=180, mirror=True)
    parts.add(put(lathe(curved([(0.128, 0.0), (0.132, 0.018), (0.100, 0.044), (0.0005, 0.058)], 2), 20), (0.318, 0, 1.225), (0, 13, 0)), 'tin_gold', 'arm_l', smooth=80, mirror=True)
    for i in range(15):
        a = math.radians(-120 + 240 * i / 14)
        p = Vector((0.318 + 0.122 * math.cos(a), 0.122 * math.sin(a), 1.232 - 0.030 * math.cos(a)))
        parts.add(tube([p, p + Vector((0.020 * math.cos(a), 0.020 * math.sin(a), -0.040)), p + Vector((0.018 * math.cos(a), 0.018 * math.sin(a), -0.092))], [0.014, 0.017, 0.012], 5), 'tin_gold', 'arm_l', smooth=180, mirror=True)

    # a round face under a great deal of fur
    z, r = 1.475, 0.190

    def blush(p, n):
        red = max(between(0.085, 0.030, (Vector((p.x, 0, p.z)) - Vector((s * 0.115, 0, z - 0.040))).length) for s in (1, -1)) * between(0.0, -0.08, p.y)
        return tuple(a + (b - a) * 0.8 * red for a, b in zip(SKIN, BLUSH))
    head = put(ball(r * 1.02, r * 0.98, r, 28, 18), (0, 0, z))
    face = Skin(head)
    parts.add(paint(head, blush), 'tin_face', 'head', smooth=180)
    for s in (1, -1):
        p, n = face.front(s * 0.068, z + 0.030)
        parts.add(ball(0.021, 0.010, 0.032, 12, 8), 'pupil', 'head', at=facing(p, n), smooth=180)
        parts.add(ball(0.007, 0.004, 0.008, 6, 5), 'glint', 'head', at=facing(p + n * 0.010 + Vector((-0.006, 0, 0.012)), n), smooth=180)
        line = [face.front(s * x, z + dz)[0] + Vector((0, -o, 0)) for x, dz, o in ((0.004, -0.050, 0.006), (0.050, -0.062, 0.014), (0.095, -0.046, 0.010), (0.120, -0.014, 0.004))]
        parts.add(tube(line, [0.021, 0.027, 0.017, 0.004], 8), 'tin_black', 'head', smooth=180)
    p, n = face.front(0, z - 0.012)
    parts.add(paint(ball(0.027, 0.032, 0.025, 12, 8), lambda q, m: (0.80, 0.32, 0.22)), 'tin_face', 'head', at=facing(p, n), smooth=180)
    hat = soft([(0, -0.004, 1.520, 0.180, 0.182), (0, -0.006, 1.545, 0.235, 0.236), (0, 0, 1.620, 0.285, 0.280), (0, 0.006, 1.780, 0.318, 0.308), (0, 0.012, 1.960, 0.312, 0.304), (0, 0.016, 2.110, 0.262, 0.256), (0, 0.018, 2.200, 0.165, 0.160), (0, 0.018, 2.232, 0.04, 0.04)], 30, 3)
    fur = Skin(hat)
    parts.add(hat, 'bearskin', 'head', smooth=180)
    chin = [fur.front(s * x, zz)[0] if zz > 1.55 else face.round(s * a, zz)[0] + face.round(s * a, zz)[1] * 0.008 for s, x, zz, a in ((1, 0.19, 1.57, 0), (1, 0, 1.50, 74), (1, 0, 1.42, 62), (1, 0, 1.345, 40), (1, 0, 1.318, 8), (-1, 0, 1.318, 8), (-1, 0, 1.345, 40), (-1, 0, 1.42, 62), (-1, 0, 1.50, 74), (-1, 0.19, 1.57, 0))]
    parts.add(tube(chin, 0.0125, 6), 'tin_gold', 'head', smooth=180)
    p, n = fur.round(82, 1.80)
    f = facing(p, n)
    for i, (dx, lean) in enumerate(((-0.030, 8), (0.030, -8), (0.0, 0))):
        leaf = [(0, -0.10), (0.036, -0.03), (0.046, 0.10), (0.026, 0.24), (0, 0.30), (-0.026, 0.24), (-0.046, 0.10), (-0.036, -0.03)]
        parts.add(rings([[(x + dx, 0.010 - 0.014 * i, h) for x, h in leaf], [(x + dx, -0.012 - 0.014 * i, h) for x, h in leaf]]), 'tin_plume', 'head', at=f @ place((0, -0.010, 0), (-8, lean, 0)), smooth=60)
    p, n = fur.front(0, 1.86)
    parts.add(lathe(curved([(0.066, -0.012), (0.070, 0.012), (0.040, 0.030), (0.0005, 0.034)], 2), 14), 'tin_gold', 'head', at=toward(p, p + n), smooth=60)
    p, n = skin.round(148, 0.68)
    ribbon(parts, p + n * 0.012, n, 'torso', 0.10, 0.12)
