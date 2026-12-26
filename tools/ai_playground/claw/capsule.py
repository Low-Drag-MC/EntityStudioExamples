"""The golden capsule: what is in it nobody knows."""
import math

from mathutils import Matrix, Vector

from kit import ball, curved, dye, lathe, ring_of, rings, tube
from sewing import facing

dye('cap_gold', (0.960, 0.520, 0.080), rough=0.12, metal=0.95, bump=0.0, wear=0.1)
dye('cap_pale', (1.000, 0.740, 0.260), rough=0.09, metal=0.85, bump=0.0, wear=0.0)
dye('cap_dark', (0.420, 0.170, 0.020), rough=0.25, metal=0.8, bump=0.0)
dye('cap_shine', (1.000, 0.780, 0.260), rough=0.1, kind='glow', glow=0.6, bump=0.0)

R = 0.515


def model(parts):
    middle = Matrix.Translation((0, 0, 0.52))
    half = curved([(0.0005, R), (R * 0.42, R * 0.907), (R * 0.78, R * 0.626), (R * 0.965, R * 0.262), (R, 0.022), (R, 0.022), (R * 0.985, 0.006)], 4)
    parts.add(lathe(list(reversed(half)), 40), 'cap_pale', 'ball', at=middle, smooth=60)
    parts.add(lathe(list(reversed(half)), 40), 'cap_gold', 'ball', at=middle @ Matrix.Rotation(math.pi, 4, 'X'), smooth=60)
    parts.add(ring_of([(math.cos(t) * R * 0.990, math.sin(t) * R * 0.990, 0) for t in [2 * math.pi * i / 48 for i in range(48)]], 0.020, 8), 'cap_dark', 'ball', at=middle, smooth=180)

    def on(angle, high, lift=0.0):
        a, h = math.radians(angle), math.radians(high)
        n = Vector((math.sin(a) * math.cos(h), -math.cos(a) * math.cos(h), math.sin(h)))
        return Vector((0, 0, 0.52)) + n * (R + lift), n
    # a question on two sides, stars all over
    for turn in (0, 180):
        p, n = on(turn, 38)
        f = facing(p, n)
        curve = [(-0.085, 0.060), (-0.062, 0.120), (0.0, 0.142), (0.065, 0.118), (0.078, 0.052), (0.040, 0.000), (0.004, -0.045), (0.000, -0.085)]
        line = [(x - 10, z) for x, z in curved([(x + 10, z) for x, z in curve], 3)]
        parts.add(tube([f @ Vector((x, (x * x + z * z) * 0.95, z)) for x, z in line], 0.027, 8), 'cap_shine', 'ball', smooth=180)
        parts.add(ball(0.032, 0.026, 0.032, 12, 8), 'cap_shine', 'ball', at=f @ Matrix.Translation((0, 0.022, -0.152)), smooth=180)
    for angle, high, k in ((62, 24, 1.0), (118, 50, 0.7), (242, 26, 0.9), (296, 52, 0.75), (36, -34, 1.0), (108, -22, 0.8), (164, -46, 1.0), (222, -20, 0.75), (285, -38, 1.0), (340, -16, 0.7)):
        p, n = on(angle, high, 0.002)
        star = [(math.sin(math.pi * i / 5) * k * (0.075 if i % 2 == 0 else 0.033), math.cos(math.pi * i / 5) * k * (0.075 if i % 2 == 0 else 0.033)) for i in range(10)]
        parts.add(rings([[(x, 0.022, z) for x, z in star], [(x, -0.008, z) for x, z in star]]), 'cap_dark' if high > 0 else 'cap_pale', 'ball', at=facing(p, n, angle * 1.7), smooth=30)
