"""The Mouse King: fat, dark, robed in purple and ermine, with seven points on his crown and a cake fork for a halberd."""
import math

from mathutils import Vector

import mice
from kit import ball, between, box, chain, dye, lathe, lerp, loft, near, paint, petal, place, put, rings, shell, slab, spread, toward, tube
from mice import DARK, arm, head, leg, round_it, smock, tail, trunk

WIDE = 1.42
BODY = mice.mouse(shoulder_x=0.325, hip_x=0.160, clav=0.12, elbow=0.745, wrist=0.545, fist=0.070, extra=(
    ('cloak1', (0, 0.270, 0.900), (0, 0.330, 0.520), 'chest'), ('cloak2', (0, 0.330, 0.520), (0, 0.440, 0.120), 'cloak1')))
BODY.height = 1.86
GRIP = Vector((-BODY.m['shoulder_x'], 0, BODY.m['wrist'] - BODY.m['fist']))
SMOKE = (0.150, 0.130, 0.140)

dye('purple', (0.150, 0.020, 0.240), vein=(0.090, 0.010, 0.155), edge=(0.38, 0.14, 0.52), dirt=(0.030, 0.004, 0.050), rough=0.75, kind='cloth', scale=1.2, bump=0.16)
dye('ermine', (0.800, 0.770, 0.700), vein=(0.012, 0.010, 0.012), spots=11.0, spotted=1.0, edge=(0.95, 0.93, 0.88), dirt=(0.36, 0.32, 0.26), rough=0.95, kind='skin', bump=0.7, scale=2.6)
dye('brocade', (0.560, 0.330, 0.070), vein=(0.40, 0.20, 0.03), edge=(0.92, 0.70, 0.32), dirt=(0.12, 0.05, 0.01), rough=0.45, metal=0.35, kind='cloth', scale=1.6, bump=0.3)
dye('velvet', (0.420, 0.014, 0.036), vein=(0.30, 0.008, 0.022), edge=(0.72, 0.20, 0.22), rough=0.85, bump=0.1)
dye('ruby', (0.600, 0.006, 0.030), edge=(1.0, 0.40, 0.42), rough=0.05, bump=0.0)
dye('sapphire', (0.020, 0.090, 0.560), edge=(0.40, 0.60, 1.0), rough=0.05, bump=0.0)


def white(p, n):
    return 0.800, 0.770, 0.700


def crown(parts):
    at, tilt = (0.012, 0.006, 1.418), (7, 5, 0)
    parts.add(put(lathe([(0.138, 0.0), (0.150, 0.004), (0.152, 0.016), (0.146, 0.026), (0.146, 0.056), (0.153, 0.062), (0.153, 0.074), (0.140, 0.078), (0.132, 0.072), (0.132, 0.0)], 28), at, tilt), 'gold', 'head', smooth=40)
    n, loops = 56, []
    for i in range(n + 1):
        t = i / n * 7 % 1
        a = 2 * math.pi * i / n
        up = 0.072 + 0.150 * (1 - 2 * min(t, 1 - t)) ** 1.25
        lean = 0.146 + 0.034 * (up - 0.072) / 0.15
        c, s = math.sin(a), -math.cos(a)
        loops.append([Vector((r * c, r * s, z)) for r, z in ((0.146, 0.066), (lean, up), (lean - 0.010, up), (0.134, 0.066))])
    parts.add(put(rings(loops, caps=False), at, tilt), 'gold', 'head', smooth=40)
    for i in range(7):
        a = 2 * math.pi * i / 7
        c, s = math.sin(a), -math.cos(a)
        parts.add(put(put(ball(0.021, n=10, m=8), (0.178 * c, 0.178 * s, 0.232)), at, tilt), 'gold', 'head', smooth=80)
        b = a + math.pi / 7
        parts.add(put(put(ball(0.019, 0.010, 0.019, 10, 6), (0, 0, 0), (0, 0, math.degrees(b))), Vector(at) + Vector((0.148 * math.sin(b), -0.148 * math.cos(b), 0.041)), tilt), 'ruby' if i % 2 else 'sapphire', 'head', smooth=80)
    parts.add(put(lathe([(0.132, 0.030), (0.140, 0.090), (0.115, 0.140), (0.060, 0.165), (0.0005, 0.172)], 20), at, tilt), 'velvet', 'head', smooth=80)


def fork(parts):
    """A cake fork, its tines as a halberd's point, one of them broad as a blade."""
    x, _, z = GRIP
    parts.add(tube([(x, 0.640, z), (x, 0.560, z), (x, 0.300, z), (x, -0.300, z), (x, -0.620, z)], [0.034, 0.040, 0.026, 0.022, 0.030], 10), 'steel', 'item.R', smooth=80)
    parts.add(put(ball(0.046, 0.060, 0.046, 12, 8), (x, 0.670, z)), 'gold', 'item.R', smooth=80)
    for y in (0.16, -0.16, -0.60):
        parts.add(put(lathe([(0.030, -0.018), (0.040, -0.010), (0.040, 0.010), (0.030, 0.018)], 12), (x, y, z), (90, 0, 0)), 'gold', 'item.R', smooth=50)
    # head: seen from the side; z is across the tines
    palm = [(-0.600, -0.030), (-0.680, -0.095), (-0.780, -0.120), (-0.840, -0.120), (-0.840, 0.120), (-0.780, 0.120), (-0.680, 0.095), (-0.600, 0.030)]
    parts.add(rings([[Vector((x + d, y, z + h)) for y, h in palm] for d in (-0.014, 0.014)]), 'steel', 'item.R', bevel=0.006, smooth=40)
    for low, high in ((-0.018, 0.018), (0.076, 0.120)):
        tine = [(-0.830, low), (-1.150, low * 0.9 + 0.1 * high), (-1.230, (low + high) / 2), (-1.150, high * 0.9 + 0.1 * low), (-0.830, high)]
        parts.add(rings([[Vector((x + d, y, z + h)) for y, h in tine] for d in (-0.012, 0.012)]), 'steel', 'item.R', bevel=0.004, smooth=40)
    blade = [(-0.830, -0.076), (-1.120, -0.074), (-1.210, -0.100), (-1.150, -0.190), (-1.000, -0.236), (-0.880, -0.200), (-0.820, -0.120)]
    parts.add(rings([[Vector((x + d * (0.2 if h < -0.15 else 1), y, z + h)) for y, h in blade] for d in (-0.012, 0.012)]), 'steel', 'item.R', bevel=0.003, smooth=40)


def model(parts):
    trunk(parts, SMOKE, wide=WIDE)
    head(parts, SMOKE, ears=0.95)
    tail(parts)
    leg(parts, BODY, 'velvet', SMOKE, thick=1.2, low=0.150)
    arm(parts, BODY, 'purple', SMOKE, thick=1.25, low=0.030, stuff='bare')
    # ---- waistcoat, sash and chain
    smock(parts, 'brocade', low=0.470, wide=WIDE, trim='gold', flare=0.03)
    for z in (0.560, 0.680, 0.800):
        p = round_it(0, z, WIDE, 0.036)
        parts.add(put(ball(0.024, 0.014, 0.024, 10, 6), p), 'gold', mice.SPINE, smooth=80)
    parts.add(tube([round_it(a, 0.600, WIDE, 0.036) for a in spread(0, 360, 33)], 0.032, 8), 'velvet', mice.SPINE, smooth=80)
    parts.add(tube([round_it(a, 0.985 - 0.150 * math.cos(math.radians(a)) ** 3 if abs(a) < 90 else 0.985, WIDE, 0.075) for a in spread(-100, 100, 23)], 0.017, 6), 'gold', 'chest', smooth=80)
    p = round_it(0, 0.815, WIDE, 0.075)
    parts.add(put(lathe([(0.052, -0.010), (0.058, 0.004), (0.040, 0.016), (0.0005, 0.018)], 16), p, (90, 0, 0)), 'gold', 'chest', smooth=50)
    parts.add(put(ball(0.030, 0.018, 0.030, 12, 8), p + Vector((0, -0.018, 0))), 'ruby', 'chest', smooth=80)
    # ---- the robe, open before, down to the floor behind
    down = chain(('chest', 'cloak1', 'cloak2'), (0.900, 0.520, 0.260))

    def robe(u, v, off=0.0):
        a = 62 + 236 * u
        back = between(62, 150, a) * between(298, 210, a)
        z = 1.050 - v * (0.620 + 0.400 * back)
        p = round_it(a, min(max(z, 0.640), 1.050), WIDE, 0.052 + off)
        r = math.radians(a)
        o = Vector((math.sin(r), -math.cos(r), 0))
        fold = 0.026 * v * math.cos(9 * r)
        return Vector((p.x, p.y, z)) + o * (0.115 * v ** 1.4 + fold) + Vector((0, 0.10 * back * max(v - 0.7, 0) / 0.3, 0))
    us, vs = spread(0, 1, 41), spread(0, 1, 13)
    parts.add(shell(robe, us, vs, 0.016), 'purple', down, smooth=60)
    hem = lambda v0, v1: shell(lambda u, v: robe(u, v0 + (v1 - v0) * v, 0.010 if 0 < v < 1 else 0.0), us, (0, 0.2, 0.8, 1.0), 0.030)
    parts.add(paint(hem(0.925, 1.015), white), 'ermine', down, smooth=80)
    for u0, u1 in ((0.0, 0.035), (0.965, 1.0)):
        parts.add(paint(shell(lambda u, v: robe(u0 + (u1 - u0) * u, v, 0.012), (0, 0.5, 1), vs, 0.026), white), 'ermine', down, smooth=80)

    # ---- the ermine collar
    def collar(u, v):
        a = 360 * u + 180
        z = 1.095 - 0.185 * v
        p = round_it(a, min(z, 1.060), WIDE, 0.045 + 0.075 * math.sin(math.pi * min(v * 0.8 + 0.1, 1)))
        dip = 0.075 * math.cos(math.radians(a)) ** 2 * between(-0.2, 0.6, math.cos(math.radians(a))) * v
        return Vector((p.x, p.y, z - dip))
    parts.add(paint(shell(collar, spread(0, 1, 41), spread(0, 1, 8), 0.030), white), 'ermine', 'chest', smooth=80)
    crown(parts)
    fork(parts)
    # bushy brows
    parts.add(tube([(0.165, -0.150, 1.352), (0.120, -0.205, 1.372), (0.070, -0.225, 1.362)], [0.010, 0.022, 0.010], 6), 'whisker', 'head', smooth=80)
    parts.add(tube([(-0.165, -0.150, 1.352), (-0.120, -0.205, 1.372), (-0.070, -0.225, 1.362)], [0.010, 0.022, 0.010], 6), 'whisker', 'head', smooth=80)


dye('whisker', (0.520, 0.480, 0.450), edge=(0.80, 0.78, 0.74), rough=0.9, bump=0.6, scale=3.0)
SHAPES = {}
