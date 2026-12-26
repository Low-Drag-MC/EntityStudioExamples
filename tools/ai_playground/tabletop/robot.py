"""The wind-up robot: a box of printed tin with hose for arms, a key that turns in its back and a hammer."""
import math

from mathutils import Vector

from body import Human
from kit import ball, box, dye, lathe, loft, place, put, rings, slab, spread, toward, tube
from toys import knob

BODY = Human(hip=0.500, hip_x=0.150, knee=0.300, ankle=0.130, waist=0.560, chest=0.700, neck=1.120, head=1.160, top=1.560, shoulder_x=0.385, shoulder=0.985, elbow=0.785, wrist=0.585, fist=0.085, clav=0.12,
             extra=(('key', (0, 0.20, 0.86), (0, 0.42, 0.86), 'chest'), ('antenna', (0, 0.02, 1.555), (0, 0.02, 1.70), 'head'), ('load', (0, -0.430, 0.800), (0, -0.430, 0.900), 'chest')))
BODY.height = 1.74

dye('teal', (0.025, 0.270, 0.250), vein=(0.014, 0.190, 0.180), edge=(0.30, 0.56, 0.54), dirt=(0.006, 0.050, 0.050), rough=0.32, wear=0.6, bump=0.03)
dye('orange', (0.780, 0.210, 0.025), vein=(0.60, 0.13, 0.014), edge=(0.95, 0.55, 0.28), dirt=(0.18, 0.040, 0.006), rough=0.32, wear=0.5, bump=0.03)
dye('chrome', (0.560, 0.580, 0.600), vein=(0.42, 0.44, 0.47), edge=(0.90, 0.92, 0.95), dirt=(0.10, 0.10, 0.12), rough=0.22, metal=0.9, bump=0.02)
dye('rubber', (0.030, 0.030, 0.034), edge=(0.12, 0.12, 0.13), rough=0.75, bump=0.2)
dye('bulb', (1.0, 0.560, 0.120), rough=0.2, kind='glow', glow=1.0, clear=True)
dye('lamp', (1.0, 0.070, 0.040), rough=0.2, kind='glow', glow=0.8, clear=True)
dye('dial', (0.850, 0.820, 0.700), edge=(0.95, 0.93, 0.85), rough=0.35)
dye('handle', (0.460, 0.250, 0.100), vein=(0.28, 0.13, 0.04), edge=(0.70, 0.47, 0.25), rough=0.5, kind='wood', bump=0.1)


def crate(x, y, z0, z1, n=28, power=6.0, top=1.0, cy=0.0):
    """A box with round corners and edges."""
    e = 0.022
    return loft([(0, cy, z0, x - e, y - e), (0, cy, z0 + e * 0.35, x - e * 0.3, y - e * 0.3), (0, cy, z0 + e, x, y), (0, cy, z1 - e, x * top, y * top), (0, cy, z1 - e * 0.35, x * top - e * 0.3, y * top - e * 0.3), (0, cy, z1, x * top - e, y * top - e)], n, power)


def hose(a, b, r, count, bone, parts, mirror=True):
    """Rings on a string."""
    a, b = Vector(a), Vector(b)
    long = (b - a).length
    profile = []
    for i in range(count):
        z = long * i / count
        w = long / count
        profile += [(r * 0.80, z), (r, z + w * 0.30), (r, z + w * 0.70)]
    profile.append((r * 0.8, long))
    parts.add(lathe(profile, 12), 'chrome', bone, at=toward(a, b), mirror=mirror, smooth=60)


def hammer(parts, grip, bone='item.R', stuff='chrome'):
    x, _, z = grip
    parts.add(tube([(x, 0.120, z), (x, -0.420, z)], [0.021, 0.024], 9), 'handle', bone, smooth=80)
    parts.add(put(lathe([(0.052, -0.110), (0.058, -0.100), (0.058, -0.045), (0.040, -0.030), (0.040, 0.030), (0.058, 0.045), (0.058, 0.100), (0.052, 0.110)], 14), (x, -0.420, z)), stuff, bone, smooth=50)


def key(parts, at, r=0.150, bone='key', metal='gold'):
    """A butterfly key on its shaft, standing out behind."""
    x, y, z = at
    parts.add(put(lathe([(0.026, 0), (0.026, 0.210), (0.018, 0.220)], 12), (x, y, z), (-90, 0, 0)), metal, bone, smooth=50)
    parts.add(put(lathe([(0.052, 0), (0.052, 0.012), (0.030, 0.022)], 16), (x, y, z), (-90, 0, 0)), metal, bone, smooth=50)
    for s in (1, -1):
        ring = [Vector((x + s * (r * 0.62 + r * 0.60 * math.cos(a)), y + 0.200, z + r * 0.72 * math.sin(a))) for a in spread(0, 2 * math.pi, 21)]
        parts.add(tube(ring, 0.026, 7), metal, bone, smooth=80)


def model(parts):
    m = BODY.m
    x = m['hip_x']
    # ---- legs
    for side, s in (('.L', 1),):
        parts.add(put(lathe([(0.062, 0), (0.066, 0.02), (0.066, 0.17), (0.062, 0.19)], 14), (x, 0, m['ankle'] - 0.01)), 'chrome', 'shin.L', mirror=True, smooth=50)
        hose((x, 0, m['knee'] - 0.02), (x, 0, m['hip'] + 0.03), 0.074, 4, 'thigh.L', parts)
        foot = [[(x + dx * w, y, z) for dx, z in ((-1, 0.020), (1, 0.020), (1, h * 0.72), (0.72, h), (-0.72, h), (-1, h * 0.72))] for y, w, h in ((0.115, 0.092, 0.120), (0.085, 0.108, 0.150), (-0.060, 0.112, 0.150), (-0.170, 0.108, 0.095), (-0.195, 0.092, 0.070))]
        parts.add(rings(foot), 'orange', 'foot.L', mirror=True, bevel=0.010, smooth=40)
        parts.add(put(box(0.232, 0.325, 0.034), (x, -0.040, 0)), 'rubber', 'foot.L', mirror=True, bevel=0.008)
    # ---- trunk
    parts.add(crate(0.215, 0.150, 0.480, 0.625), 'chrome', 'hips', smooth=50)
    parts.add(crate(0.285, 0.205, 0.600, 1.095, top=0.95), 'teal', 'chest', smooth=50)
    parts.add(crate(0.292, 0.212, 0.640, 0.672), 'orange', 'chest', smooth=50)
    parts.add(crate(0.279, 0.202, 1.030, 1.056), 'orange', 'chest', smooth=50)
    front = -0.204
    parts.add(put(slab([(-0.200, -0.135), (0.200, -0.135), (0.200, 0.135), (-0.200, 0.135)], 0.020), (0, front - 0.002, 0.850)), 'orange', 'chest', bevel=0.008)
    parts.add(put(slab([(-0.182, -0.117), (0.182, -0.117), (0.182, 0.117), (-0.182, 0.117)], 0.014), (0, front - 0.011, 0.850)), 'dial', 'chest', bevel=0.004)
    at = Vector((0.080, front - 0.018, 0.862))
    parts.add(put(lathe([(0.082, 0), (0.086, 0.012), (0.070, 0.018), (0.068, 0.010), (0.0005, 0.010)], 24), at, (90, 0, 0)), 'chrome', 'chest', smooth=50)
    parts.add(put(lathe([(0.066, 0.011), (0.0005, 0.0115)], 24), at, (90, 0, 0)), 'dial', 'chest', smooth=50)
    parts.add(put(slab([(-0.009, -0.012), (0.009, -0.012), (0.003, 0.058), (-0.003, 0.058)], 0.006), at + Vector((0, -0.016, 0)), (0, 38, 0)), 'lamp', 'chest')
    for i, stuff in enumerate(('lamp', 'bulb', 'teal')):
        p = Vector((-0.125 + 0.0 * i, front - 0.016, 0.925 - 0.070 * i))
        parts.add(put(lathe([(0.030, 0), (0.030, 0.008), (0.022, 0.010)], 14), p, (90, 0, 0)), 'chrome', 'chest', smooth=50)
        parts.add(put(ball(0.021, 0.014, 0.021, 12, 6), p + Vector((0, -0.010, 0))), stuff, 'chest', smooth=80)
    for sx in (-1, 1):
        for z in (0.71, 0.99):
            for y in (-0.12, 0.12):
                knob(parts, (sx * 0.284, y, z), (sx, 0, 0), 0.016, 'chrome', 'chest', 8)
    parts.add(put(lathe([(0.115, 0), (0.115, 0.018), (0.080, 0.036), (0.080, 0.062)], 20), (0, 0, 1.092)), 'chrome', 'neck', smooth=50)
    # ---- head
    parts.add(crate(0.225, 0.185, 1.145, 1.530, top=0.94), 'teal', 'head', smooth=50)
    parts.add(put(lathe([(0.120, 0), (0.105, 0.022), (0.045, 0.040), (0.0005, 0.042)], 20), (0, 0.0, 1.526)), 'orange', 'head', smooth=70)
    for s in (1, -1):
        p = Vector((s * 0.098, -0.180, 1.390))
        parts.add(put(lathe([(0.074, 0), (0.078, 0.020), (0.064, 0.030), (0.060, 0.018)], 22), p, (90, 0, 0)), 'chrome', 'head', smooth=50)
        parts.add(put(ball(0.058, 0.026, 0.058, 16, 8), p + Vector((0, -0.016, 0))), 'bulb', 'head', smooth=80)
        parts.add(put(lathe([(0.070, 0), (0.074, 0.016), (0.052, 0.034), (0.030, 0.036), (0.028, 0.070), (0.0005, 0.074)], 18), (s * 0.214, 0.0, 1.360), (0, s * 90, 0)), 'orange', 'head', smooth=50)
    parts.add(put(slab([(-0.125, -0.036), (0.125, -0.036), (0.125, 0.036), (-0.125, 0.036)], 0.014), (0, -0.190, 1.232)), 'rubber', 'head', bevel=0.006)
    for i in range(6):
        parts.add(put(box(0.014, 0.018, 0.066), (-0.100 + 0.040 * i, -0.196, 1.199)), 'chrome', 'head')
    # ---- antenna, on a spring
    coil = [Vector((0.022 * math.cos(a), 0.02 + 0.022 * math.sin(a), 1.560 + 0.0085 * a / 1.0)) for a in spread(0, 6 * math.pi * 0.72, 34)]
    parts.add(tube(coil, 0.0075, 5), 'chrome', 'antenna', smooth=80)
    parts.add(put(ball(0.045, n=14, m=10), (0, 0.02, 1.695)), 'lamp', 'antenna', smooth=80)
    # ---- arms: a ball, a hose, a claw
    ax, top, elbow, wrist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist']
    parts.add(put(ball(0.078, n=16, m=10), (ax - 0.030, 0, top)), 'orange', 'clav.L', mirror=True, smooth=80)
    hose((ax, 0, top - 0.03), (ax, 0, elbow - 0.01), 0.050, 4, 'uarm.L', parts)
    hose((ax, 0, elbow + 0.01), (ax, 0, wrist + 0.07), 0.050, 3, 'farm.L', parts)
    parts.add(put(lathe([(0.056, 0), (0.066, 0.014), (0.066, 0.070), (0.050, 0.080)], 14), (ax, 0, wrist - 0.005)), 'orange', 'farm.L', mirror=True, smooth=50)
    grip = wrist - m['fist']
    for s in (1, -1):
        path = [(ax + s * 0.018, 0, wrist), (ax + s * 0.066, 0, grip + 0.040), (ax + s * 0.064, 0, grip - 0.030), (ax + s * 0.022, 0, grip - 0.070)]
        loops = []
        from kit import curved
        for i, p in enumerate(path):
            p = Vector(p)
            loops.append([p + Vector((dx, dy, 0)) for dx, dy in ((-0.011, -0.044), (0.011, -0.044), (0.011, 0.044), (-0.011, 0.044))])
        parts.add(rings(loops), 'chrome', 'hand.L', mirror=True, bevel=0.005, smooth=50)
    key(parts, (0, 0.196, 0.860))
    hammer(parts, (-ax, 0, grip))


SHAPES = {}
