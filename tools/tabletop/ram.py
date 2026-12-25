"""The ram: a whole cheese on an axle, and two mice who run it against a wall."""
import math
import random

from mathutils import Vector

import mice
import gatherer  # noqa: F401, for its dyes
import swordmouse  # noqa: F401
from body import Crew, Placed
from kit import ball, box, dye, lathe, petal, place, put, rings, spread, toward, tube
from mice import DARK, GREY, arm, girdle, head, leg, smock, tail, trunk

MOUSE = mice.mouse(ears=False, tails=1)
AT = (Vector((0.400, 1.000, 0)), Vector((-0.400, 1.160, 0)))
R, THICK, AXLE = 0.870, 0.300, Vector((0, -0.620, 0.900))
BODY = Crew({'a_': (MOUSE, AT[0], 'root'), 'b_': (MOUSE, AT[1], 'root')}, (
    ('frame', (0, 1.000, 0.780), (0, 0.700, 0.780), 'root'),
    ('wheel', AXLE, AXLE + Vector((0.2, 0, 0)), 'frame')))
BODY.height = 2.05

dye('cheese', (0.860, 0.520, 0.100), vein=(0.74, 0.38, 0.05), edge=(0.98, 0.78, 0.36), dirt=(0.36, 0.16, 0.02), rough=0.48, bump=0.10, scale=1.2)
dye('hole', (0.460, 0.220, 0.030), edge=(0.80, 0.52, 0.16), dirt=(0.16, 0.06, 0.006), rough=0.6, bump=0.1)
dye('wax', (0.560, 0.040, 0.026), vein=(0.44, 0.024, 0.018), edge=(0.86, 0.34, 0.24), dirt=(0.12, 0.010, 0.008), rough=0.28, bump=0.05)
dye('pencil', (0.840, 0.480, 0.060), vein=(0.72, 0.38, 0.04), edge=(0.98, 0.78, 0.40), dirt=(0.22, 0.10, 0.01), rough=0.35, wear=0.5)
dye('lead', (0.030, 0.030, 0.036), edge=(0.24, 0.24, 0.27), rough=0.35)
dye('bareWood', (0.700, 0.460, 0.240), vein=(0.54, 0.32, 0.14), edge=(0.86, 0.66, 0.42), rough=0.7, kind='wood', bump=0.1, scale=1.4)


def cheese(parts):
    """A wheel in wax with a wedge cut out of it, so that one sees it turn."""
    n = 44
    gap = 5                                             # of the n steps, those the wedge takes
    def ring(a, inner, r):
        c, s = math.cos(a), math.sin(a)
        return [AXLE + Vector((h, q * c, q * s)) for q, h in inner] if r else None
    rind = [(R - 0.055, THICK + 0.012), (R - 0.03, THICK), (R, THICK - 0.08), (R, -THICK + 0.08), (R - 0.03, -THICK), (R - 0.055, -THICK - 0.012), (R - 0.075, -THICK + 0.03), (R - 0.075, THICK - 0.03)]
    parts.add(rings([ring(2 * math.pi * i / n, rind, 1) for i in range(gap, n + 1)]), 'wax', 'wheel', smooth=50)
    core = [(0.06, THICK - 0.010), (R - 0.05, THICK - 0.010), (R - 0.05, -THICK + 0.010), (0.06, -THICK + 0.010)]
    parts.add(rings([ring(2 * math.pi * i / n, core, 1) for i in range(gap, n + 1)]), 'cheese', 'wheel', smooth=30)
    # its holes: on both sides, and in what the cut has laid open
    rng = random.Random(5)

    def hole(p, out, r):
        parts.add(put(lathe([(0.0005, -0.004), (0.70, -0.001), (0.96, 0.006), (1.04, 0.004)], 12), (0, 0, 0), (0, 0, 0), (r, r, 1)), 'hole', 'wheel', at=toward(p, p + out), smooth=40)
    for a, out in ((2 * math.pi * gap / n, -1), (0.0, 1)):
        for q, h in ((0.30, 0.10), (0.46, -0.12), (0.62, 0.13), (0.73, -0.05)):
            hole(ring(a, [(q, h)], 1)[0], Vector((0, -math.sin(a), math.cos(a))) * out, 0.045 + 0.030 * rng.random())
    for s in (1, -1):
        have = []
        for _ in range(400):
            a, q, r = 2 * math.pi * (gap + 1 + (n - gap - 2) * rng.random()) / n, 0.30 + 0.48 * rng.random(), 0.035 + 0.065 * rng.random() ** 2
            if q + r > R - 0.11 or any(math.hypot(q * math.cos(a) - x, q * math.sin(a) - y) < r + o + 0.035 for x, y, o in have):
                continue
            have.append((q * math.cos(a), q * math.sin(a), r))
            hole(AXLE + Vector((s * (THICK - 0.010), q * math.cos(a), q * math.sin(a))), Vector((s, 0, 0)), r)
            if len(have) == 13:
                break
    for s in (1, -1):
        parts.add(put(lathe([(0.200, 0), (0.210, 0.030), (0.120, 0.060), (0.0005, 0.066)], 20), AXLE + Vector((s * (THICK - 0.012), 0, 0)), (0, 90 * s, 0)), 'pencil', 'wheel', smooth=50)
    # drawing pins round its rim
    for i in range(9):
        a = 2 * math.pi * (gap + 3 + i * (n - gap - 6) / 8) / n
        d = Vector((0, math.cos(a), math.sin(a)))
        parts.add(lathe([(0.075, -0.004), (0.080, 0.008), (0.050, 0.024), (0.024, 0.030), (0.018, 0.060), (0.002, 0.090)], 12), 'steel', 'wheel', at=toward(AXLE + d * R, AXLE + d * 2), smooth=50)


def six(p, q, r, stuff, parts, bone):
    """A six-sided stick, like a pencil's."""
    parts.add(tube([p, q], [r, r], 6), stuff, bone, smooth=20)


def model(parts):
    cheese(parts)
    # ---- the frame: two pencils from the axle back to the bar they push
    for s in (1, -1):
        x = s * (THICK + 0.150)
        a, b = Vector((x, -0.700, 0.905)), Vector((x, 0.860, 0.760))
        way = (a - b).normalized()
        six(b, a, 0.046, 'pencil', parts, 'frame')
        parts.add(tube([a, a + way * 0.120], [0.045, 0.016], 6), 'bareWood', 'frame', smooth=20)
        parts.add(tube([a + way * 0.118, a + way * 0.160], [0.016, 0.002], 6), 'lead', 'frame', smooth=20)
        parts.add(tube([b, b - way * 0.055], [0.049, 0.049], 12), 'steel', 'frame', smooth=40)
        parts.add(tube([b - way * 0.055, b - way * 0.130, b - way * 0.150], [0.046, 0.046, 0.030], 12), 'nose', 'frame', smooth=60)
        for y in (-0.62, 0.66):
            p = b + (a - b) * ((0.860 - y) / 1.56)
            for d in (-0.026, 0.0, 0.026):
                q = p + way * d
                parts.add(tube([q + Vector((0.056 * math.cos(t), 0, 0.056 * math.sin(t))) for t in spread(0, 2 * math.pi, 11)], 0.014, 5), 'thread', 'frame', smooth=80)
    parts.add(put(box(0.050, 0.050, 2 * THICK + 0.52), AXLE + Vector((-THICK - 0.26, 0, -0.005)), (0, 90, 0)), 'match', 'frame', bevel=0.005)
    parts.add(put(box(0.058, 0.058, 1.560), (-0.780, 0.690, 0.800), (0, 90, 0)), 'match', 'frame', bevel=0.005)
    parts.add(put(ball(0.052, 0.052, 0.090, 12, 8), (0.780, 0.690, 0.800), (0, 90, 0)), 'sulphur', 'frame', smooth=80)
    # ---- the two who push
    for prefix, at, coat, cloth in (('a_', AT[0], GREY, 'plum'), ('b_', AT[1], DARK, 'plum')):
        crew = Placed(parts, prefix, at)
        trunk(crew, coat)
        head(crew, coat, stiff=True)
        tail(crew, stiff=True)
        leg(crew, MOUSE, None, coat)
        arm(crew, MOUSE, None, coat)
        smock(crew, cloth, low=0.450, trim='leather')
        girdle(crew, 0.645, 'thread')
        band = [Vector((0.196 * math.sin(a), 0.010 - 0.208 * math.cos(a), 1.350 + 0.020 * math.cos(a))) for a in spread(0, 2 * math.pi, 23)]
        crew.add(tube(band, 0.022, 6), 'plum', 'head', smooth=80)
        for d in (-1, 1):
            petal(crew, (0.03 * d, 0.205, 1.335), (0.5 * d, 0.8, -0.35), (0, 0.4, 1), 0.17, 0.055, 'plum', 'head', 0.5, lift=0.04, curl=-0.4, cup=0.2, rows=4)


SHAPES = {}
