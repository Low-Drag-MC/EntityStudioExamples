"""The tin cannon and the gunner who pushes it."""
import math

from mathutils import Vector

from body import Crew, Placed
from kit import ball, between, box, curved, dye, lathe, loft, place, put, slab, spread, tube
from soldier import TRUNK, buttons, trunk
from toys import arm, epaulette, features, head, leg, tails, tin_man

GUNNER, STANDS = tin_man(), Vector((0, 1.16, 0))
AXLE, REACH, WHEEL = Vector((0, -0.10, 0.563)), 0.62, 0.563
BARREL = Vector((0, -0.12, 0.90))
BODY = Crew({'g_': (GUNNER, STANDS, 'root')}, (
    ('carriage', (0, -0.10, 0.563), (0, -0.40, 0.563), 'root'),
    ('barrel', BARREL, BARREL + Vector((0, -0.5, 0)), 'carriage'),
    ('wheel.L', AXLE + Vector((REACH, 0, 0)), AXLE + Vector((REACH + 0.2, 0, 0)), 'carriage'),
    ('wheel.R', AXLE - Vector((REACH, 0, 0)), AXLE - Vector((REACH + 0.2, 0, 0)), 'carriage')))
BODY.height = 2.16

dye('brass', (0.880, 0.500, 0.110), vein=(0.66, 0.33, 0.055), edge=(1.0, 0.84, 0.46), dirt=(0.20, 0.09, 0.02), rough=0.22, metal=0.9, bump=0.03)
dye('yellow', (0.880, 0.500, 0.050), vein=(0.72, 0.36, 0.03), edge=(1.0, 0.80, 0.40), dirt=(0.24, 0.10, 0.01), rough=0.32, wear=0.5, bump=0.03)
dye('tyre', (0.080, 0.078, 0.084), edge=(0.40, 0.40, 0.43), rough=0.35, metal=0.7)
dye('ember', (1.0, 0.240, 0.040), rough=0.5, kind='glow', glow=1.0, clear=True)


def gunner(parts):
    leg(parts, GUNNER, 'black', 'white', 0.34, 'blue')
    trunk(parts, 'blue', 'red', 'red')
    tails(parts, TRUNK, 'blue', 'yellow', 0.800, 0.520)
    buttons(parts)
    arm(parts, GUNNER, 'blue', 'red', 'white')
    epaulette(parts, GUNNER, 'red', 0.9, False)
    head(parts, 1.465, 0.205)
    features(parts, 1.465, 0.205)
    # a round cap with a band and a peak
    parts.add(put(lathe([(0.196, 0), (0.202, 0.02), (0.202, 0.085), (0.196, 0.095)], 24), (0, 0.01, 1.560), (5, 0, 0)), 'red', 'head', smooth=50)
    parts.add(put(lathe([(0.194, 0.09), (0.212, 0.13), (0.226, 0.215), (0.200, 0.245), (0.0005, 0.256)], 24), (0, 0.01, 1.560), (5, 0, 0)), 'blue', 'head', smooth=70)
    parts.add(put(lathe([(0.030, 0), (0.026, 0.024), (0.0005, 0.030)], 12), (0, 0.0, 1.812), (5, 0, 0)), 'gold', 'head', smooth=70)
    peak = [[Vector(((0.200 + d) * math.sin(a), 0.01 - (0.198 + d * 1.25) * math.cos(a), 1.572 - 0.32 * d)) for a in spread(-1.15, 1.15, 13)] for d in (0.0, 0.075, 0.085, 0.0)]
    from kit import rings
    parts.add(rings([[row[i] for row in peak] for i in range(13)]), 'black', 'head', smooth=50)


def wheel(parts):
    x = REACH
    at = AXLE + Vector((x, 0, 0))
    turn = (0, 90, 0)
    rim = curved([(WHEEL - 0.085, -0.040), (WHEEL - 0.085, -0.040), (WHEEL - 0.020, -0.046), (WHEEL - 0.020, -0.046), (WHEEL - 0.020, 0.046), (WHEEL - 0.020, 0.046), (WHEEL - 0.085, 0.040), (WHEEL - 0.085, 0.040), (WHEEL - 0.085, -0.040)], 1)
    n = 30
    loops = [[Vector((r * math.cos(a), r * math.sin(a), h)) for r, h in ((WHEEL - 0.085, -0.038), (WHEEL - 0.018, -0.044), (WHEEL - 0.018, 0.044), (WHEEL - 0.085, 0.038))] for a in [2 * math.pi * i / n for i in range(n)]]
    from kit import rings
    parts.add(rings(loops, close=True), 'red', 'wheel.L', at=place(at, turn), mirror=True, smooth=40)
    loops = [[Vector((r * math.cos(a), r * math.sin(a), h)) for r, h in ((WHEEL - 0.020, -0.047), (WHEEL, -0.047), (WHEEL, 0.047), (WHEEL - 0.020, 0.047))] for a in [2 * math.pi * i / n for i in range(n)]]
    parts.add(rings(loops, close=True), 'tyre', 'wheel.L', at=place(at, turn), mirror=True, smooth=40)
    for i in range(8):
        a = 2 * math.pi * i / 8
        d = Vector((0, math.cos(a), math.sin(a)))
        parts.add(tube([at + d * 0.070, at + d * 0.26, at + d * (WHEEL - 0.070)], [0.036, 0.026, 0.034], 8), 'yellow', 'wheel.L', mirror=True, smooth=80)
    parts.add(put(lathe([(0.105, -0.070), (0.110, -0.040), (0.110, 0.050), (0.080, 0.075), (0.055, 0.110), (0.0005, 0.120)], 18), at, turn), 'gold', 'wheel.L', mirror=True, smooth=50)


def model(parts):
    # ---- the gun
    b = BARREL
    gun = [(0.0005, -0.560), (0.050, -0.555), (0.068, -0.520), (0.050, -0.480), (0.040, -0.460), (0.150, -0.430), (0.205, -0.390), (0.215, -0.370), (0.215, -0.330), (0.200, -0.320), (0.196, -0.120), (0.206, -0.110), (0.206, -0.060), (0.190, -0.050),
           (0.172, 0.330), (0.184, 0.340), (0.184, 0.390), (0.166, 0.400), (0.150, 0.800), (0.160, 0.830), (0.206, 0.915), (0.212, 0.950), (0.200, 0.970), (0.130, 0.970), (0.120, 0.900), (0.120, 0.500), (0.0005, 0.490)]
    parts.add(put(lathe(gun, 26), b, (90, 0, 0)), 'brass', 'barrel', smooth=45)
    parts.add(put(lathe([(0.118, 0.880), (0.0005, 0.880)], 20), b, (90, 0, 0)), 'black', 'barrel', smooth=45)
    parts.add(tube([b + Vector((0, 0.10, 0.190)), b + Vector((0, 0.05, 0.300)), b + Vector((0, -0.07, 0.300)), b + Vector((0, -0.12, 0.185))], 0.022, 8), 'brass', 'barrel', smooth=80)
    parts.add(put(lathe([(0.034, 0), (0.040, 0.020), (0.022, 0.034)], 12), b + Vector((0, 0.35, 0.205))), 'brass', 'barrel', smooth=50)
    # ---- its carriage: two cheeks, the trail, the axle
    cheek = [(-0.560, 0.500), (-0.480, 0.840), (-0.300, 0.905), (-0.140, 0.940), (0.060, 0.900), (0.220, 0.760), (0.620, 0.330), (0.780, 0.120), (0.700, 0.090), (0.420, 0.260), (0.060, 0.430), (-0.300, 0.420)]
    for s in (1,):
        side = [[Vector((s * 0.235 + d, y, z)) for y, z in cheek] for d in (0.045, -0.045)]
        from kit import rings
        parts.add(rings(side), 'blue', 'carriage', bevel=0.014, mirror=True, smooth=30)
        parts.add(put(lathe([(0.050, 0), (0.052, 0.012), (0.024, 0.024), (0.0005, 0.024)], 12), (0.280, -0.36, 0.740), (0, 90, 0)), 'gold', 'carriage', mirror=True, smooth=50)
        parts.add(put(lathe([(0.050, 0), (0.052, 0.012), (0.024, 0.024), (0.0005, 0.024)], 12), (0.280, 0.16, 0.660), (0, 90, 0)), 'gold', 'carriage', mirror=True, smooth=50)
        parts.add(put(lathe([(0.074, 0), (0.078, 0.014), (0.050, 0.030), (0.0005, 0.032)], 14), (0.280, -0.12, 0.880), (0, 90, 0)), 'gold', 'carriage', mirror=True, smooth=50)
    parts.add(put(box(0.44, 0.10, 0.10), (0, -0.42, 0.560)), 'blue', 'carriage', bevel=0.012)
    parts.add(put(box(0.44, 0.12, 0.10), (0, 0.30, 0.450)), 'blue', 'carriage', bevel=0.012)
    parts.add(put(box(0.46, 0.16, 0.09), (0, 0.68, 0.110)), 'blue', 'carriage', bevel=0.012)
    parts.add(put(lathe([(0.050, -0.62), (0.050, 0.62)], 12), AXLE, (0, 90, 0)), 'steel', 'carriage', smooth=60)
    parts.add(tube([(0, 0.76, 0.17), (0, 0.86, 0.22), (0, 0.94, 0.33)], [0.026, 0.028, 0.024], 8), 'gold', 'carriage', smooth=80)
    wheel(parts)
    crew = Placed(parts, 'g_', STANDS)
    gunner(crew)
    # what he lights it with
    x, z = GUNNER.m['shoulder_x'], GUNNER.m['wrist'] - GUNNER.m['fist']
    crew.add(tube([(-x, 0.25, z), (-x, -0.70, z)], [0.018, 0.018], 8), 'stock', 'item.R', smooth=80)
    crew.add(put(ball(0.034, 0.060, 0.034, 10, 8), (-x, -0.72, z)), 'ember', 'item.R', smooth=80)


SHAPES = {}
