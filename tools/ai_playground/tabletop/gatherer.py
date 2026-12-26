"""The mouse who carries: a patched waistcoat, a straw basket, half a hazelnut for a hat and a match for a hammer."""
import math

from mathutils import Vector

import mice
from kit import ball, box, dye, lathe, place, put, slab, spread, tube
from mice import BROWN, arm, girdle, head, leg, round_it, smock, tail, trunk

BODY = mice.mouse(extra=(('load', (0, 0.255, 0.960), (0, 0.255, 1.060), 'chest'),))
GRIP = Vector((-BODY.m['shoulder_x'], 0, BODY.m['wrist'] - BODY.m['fist']))

dye('ochre', (0.500, 0.240, 0.050), vein=(0.36, 0.16, 0.03), edge=(0.72, 0.46, 0.18), dirt=(0.12, 0.05, 0.01), rough=0.9, kind='cloth', scale=1.3, bump=0.2)
dye('patch', (0.080, 0.180, 0.260), vein=(0.05, 0.12, 0.18), edge=(0.25, 0.38, 0.48), rough=0.9, kind='cloth', scale=1.6, bump=0.2)
dye('straw', (0.600, 0.400, 0.150), vein=(0.36, 0.22, 0.07), edge=(0.82, 0.64, 0.34), dirt=(0.14, 0.08, 0.02), rough=0.85, kind='stripes', period=0.050, bump=0.5)
dye('nut', (0.340, 0.130, 0.036), vein=(0.22, 0.075, 0.018), edge=(0.58, 0.32, 0.13), dirt=(0.09, 0.03, 0.008), rough=0.45, bump=0.12, scale=2.0)
dye('breeches', (0.120, 0.100, 0.085), vein=(0.08, 0.065, 0.055), edge=(0.30, 0.26, 0.22), rough=0.9, kind='cloth', scale=1.4, bump=0.2)


def matchstick(parts, grip, bone='item.R', long=0.50):
    """A match with a knot of thread and a bead of lead on it: a hammer."""
    x, _, z = grip
    parts.add(put(box(0.044, 0.044, long + 0.16), (x, 0.16, z), (90, 0, 0)), 'match', bone, bevel=0.004)
    parts.add(put(ball(0.040, 0.075, 0.040, 12, 8), (x, 0.200, z)), 'sulphur', bone, smooth=80)
    parts.add(put(lathe([(0.052, -0.085), (0.060, -0.075), (0.060, 0.075), (0.052, 0.085)], 12), (x, -long + 0.03, z)), 'steel', bone, smooth=50)
    for d in (-0.018, 0.0, 0.018):
        ring = [Vector((x + 0.040 * math.cos(a), -long + 0.085 + d, z + 0.040 * math.sin(a))) for a in spread(0, 2 * math.pi, 11)]
        parts.add(tube(ring, 0.011, 5), 'thread', bone, smooth=80)


def model(parts):
    trunk(parts, BROWN)
    head(parts, BROWN, ears=1.12)
    tail(parts)
    leg(parts, BODY, 'breeches', BROWN)
    arm(parts, BODY, None, BROWN)
    cloth = smock(parts, 'ochre', gap=16, trim='leather', low=0.470)
    for u, v, turn in ((0.26, 0.55, 8), (0.60, 0.30, -14)):
        p = cloth(u, v, 0.006)
        a = 16 + 328 * u
        parts.add(put(slab([(-0.055, -0.05), (0.050, -0.055), (0.055, 0.050), (-0.050, 0.055)], 0.014), p, (0, turn, a)), 'patch', mice.SPINE, bevel=0.003)
    girdle(parts, 0.655, 'thread')
    # ---- the basket on his back
    at = Vector((0, 0.245, 0.700))
    parts.add(put(lathe([(0.0005, 0.0), (0.120, 0.0), (0.150, 0.030), (0.172, 0.200), (0.182, 0.330), (0.168, 0.330), (0.155, 0.200), (0.0005, 0.190)], 18, squash=0.80), at, (-8, 0, 0)), 'straw', 'chest', smooth=50)
    rim = [at + Vector((0.176 * math.cos(a), 0.046 + 0.140 * math.sin(a), 0.330 - 0.020 * math.sin(a))) for a in spread(0, 2 * math.pi, 25)]
    parts.add(tube(rim, 0.018, 6), 'straw', 'chest', smooth=80)
    for s in (1, -1):
        parts.add(tube([(s * 0.120, 0.170, 1.010), (s * 0.150, 0.020, 1.070), (s * 0.165, -0.130, 0.950), (s * 0.185, -0.090, 0.790), (s * 0.165, 0.130, 0.740)], [0.016] * 5, 6), 'leather', 'chest', smooth=80)
    # ---- the hat
    shell_ = [(0.175, -0.010), (0.186, 0.0), (0.180, 0.050), (0.140, 0.110), (0.070, 0.145), (0.020, 0.165), (0.0005, 0.175)]
    parts.add(put(lathe(shell_, 18, wave=lambda a: 1 + 0.012 * math.sin(11 * a)), (0, -0.030, 1.405), (6, 0, 0)), 'nut', 'head', smooth=80)
    matchstick(parts, GRIP)


SHAPES = {}
