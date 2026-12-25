"""The Nutcracker, who leads the toys: turned and painted wood, a jaw that works, a white beard, a great sword."""
import math
import random

from mathutils import Vector

from body import Human
from kit import ball, box, dye, lathe, loft, petal, place, put, rings, slab, spread, tube
from toys import Trunk, arm, belt, epaulette, hoop, knob, leg, strap, tails

BODY = Human(hip=0.700, hip_x=0.128, knee=0.400, ankle=0.100, waist=0.780, chest=0.950, neck=1.190, head=1.225, top=1.850, shoulder_x=0.345, shoulder=1.115, elbow=0.880, wrist=0.660, fist=0.080, clav=0.14,
             extra=(('jaw', (0, 0.06, 1.330), (0, -0.24, 1.290), 'head'), ('lever', (0, 0.235, 1.36), (0, 0.36, 0.95), 'head')))
BODY.height = 2.38
TRUNK = Trunk((0.640, 0.195, 0.155, 0.0), (0.760, 0.200, 0.155, 0.0), (0.860, 0.205, 0.158, 0.0), (1.020, 0.255, 0.182, 0.0), (1.120, 0.258, 0.175, 0.0), (1.195, 0.180, 0.140, 0.0), (1.240, 0.130, 0.120, 0.0))

dye('cherry', (0.500, 0.022, 0.018), vein=(0.36, 0.012, 0.010), edge=(0.74, 0.36, 0.20), dirt=(0.10, 0.005, 0.004), rough=0.34, kind='wood', bump=0.06, scale=0.8, wear=0.55)
dye('royal', (0.018, 0.060, 0.260), vein=(0.010, 0.038, 0.180), edge=(0.30, 0.34, 0.50), dirt=(0.005, 0.010, 0.05), rough=0.34, kind='wood', bump=0.06, scale=0.8, wear=0.5)
dye('ivory', (0.760, 0.700, 0.560), vein=(0.62, 0.55, 0.40), edge=(0.90, 0.86, 0.76), dirt=(0.28, 0.22, 0.13), rough=0.40, kind='wood', bump=0.05, scale=0.8)
dye('pine', (0.780, 0.480, 0.280), vein=(0.62, 0.33, 0.16), edge=(0.90, 0.66, 0.44), dirt=(0.28, 0.13, 0.05), rough=0.40, kind='wood', bump=0.05, scale=0.7)
dye('ebony', (0.018, 0.016, 0.018), vein=(0.010, 0.009, 0.010), edge=(0.16, 0.13, 0.11), rough=0.28, kind='wood', bump=0.04)
dye('wool', (0.780, 0.760, 0.700), vein=(0.56, 0.53, 0.46), edge=(0.96, 0.95, 0.90), dirt=(0.30, 0.27, 0.21), rough=0.95, kind='fur', bump=0.6)
dye('iris', (0.030, 0.180, 0.420), edge=(0.2, 0.4, 0.7), rough=0.15)
dye('cheek', (0.800, 0.130, 0.090), edge=(0.9, 0.4, 0.3), rough=0.36)
dye('ruby', (0.620, 0.010, 0.030), edge=(1.0, 0.4, 0.4), rough=0.08)


def tuft(parts, rng, root, along, out, long, wide, bone, count, spread_=0.35, curl=0.35):
    for i in range(count):
        jitter = Vector((rng.uniform(-1, 1), rng.uniform(-1, 1), rng.uniform(-1, 1))) * spread_
        petal(parts, Vector(root) + jitter * wide * 0.55, Vector(along) + jitter * 0.7, Vector(out) + jitter * 0.4, long * rng.uniform(0.75, 1.1), wide * rng.uniform(0.8, 1.15), 'wool', bone, rng.random(), lift=0.10, curl=curl, cup=0.35,
              rows=4)


def model(parts):
    rng = random.Random(8)
    leg(parts, BODY, 'ebony', 'royal', 0.40, 'gold', 1.18, 16)
    parts.add(TRUNK.mesh(0.625, 0.80, 22, 5), 'royal', 'hips', smooth=70)
    parts.add(TRUNK.mesh(0.775, 1.215, 24, 12, 0.008), 'cherry', lambda p: {'waist': 1.0} if p.z < 0.93 else ({'chest': 1.0} if p.z > 1.0 else {'waist': (1.0 - p.z) / 0.07, 'chest': (p.z - 0.93) / 0.07}), smooth=70)
    tails(parts, TRUNK, 'cherry', 'gold', 0.800, 0.500, gap=30, flare=0.070)
    hoop(parts, TRUNK, 0.810, 0.070, 0.018, 'ebony', 'waist')
    parts.add(put(slab([(-0.055, -0.046), (0.055, -0.046), (0.055, 0.046), (-0.055, 0.046)], 0.026), TRUNK.at(0, 0.810, 0.026)), 'gold', 'waist', bevel=0.008)
    # frogs across his chest
    for i, z in enumerate((0.905, 0.985, 1.065)):
        wide = 34 + 7 * i
        belt(parts, TRUNK, [(-wide, z + 0.012), (0, z), (wide, z + 0.012)], 0.022, 0.012, 'gold', 'chest' if i else 'waist', 0.010, 8)
        for a in (-wide, 0, wide):
            zz = z + (0.012 if a else 0)
            knob(parts, TRUNK.at(a, zz, 0.018), TRUNK.out(a, zz), 0.024, 'gold', 'chest' if i else 'waist')
    parts.add(put(lathe([(0.135, 0), (0.160, 0.02), (0.158, 0.060), (0.120, 0.064)], 22), (0, 0, 1.180)), 'gold', 'neck', smooth=50)
    arm(parts, BODY, 'cherry', 'gold', 'white', 1.18, 14, 0.09)
    epaulette(parts, BODY, 'gold', 1.35)
    # ---- the head: a turned block with a gap for the jaw
    low, high = 1.250, 1.800
    ring = lambda z, k=1.0: (0, 0, z, 0.250 * k, 0.225 * k)
    parts.add(loft([ring(1.395, 0.985), ring(1.400), ring(1.60, 1.01), ring(1.76, 1.0), ring(1.80, 0.96)], 28, 2.7), 'pine', 'head', smooth=60)
    parts.add(loft([(0, 0.075, low, 0.195, 0.130), (0, 0.075, 1.400, 0.225, 0.150)], 24, 2.7), 'pine', 'head', smooth=60)
    parts.add(loft([ring(1.392, 0.90), ring(1.402, 0.90)], 24, 2.7), 'ebony', 'head', smooth=60)
    # upper teeth, and the jaw with the lower ones
    parts.add(put(box(0.250, 0.030, 0.050), (0, -0.192, 1.358)), 'ivory', 'head', bevel=0.006)
    for i in range(1, 6):
        parts.add(put(box(0.006, 0.034, 0.052), (-0.125 + 0.250 * i / 6, -0.194, 1.357)), 'ebony', 'head')
    parts.add(put(box(0.262, 0.300, 0.082), (0, -0.085, 1.258)), 'pine', 'jaw', bevel=0.014)
    parts.add(put(box(0.242, 0.040, 0.028), (0, -0.200, 1.336)), 'ivory', 'jaw', bevel=0.004)
    for i in range(1, 6):
        parts.add(put(box(0.006, 0.044, 0.030), (-0.121 + 0.242 * i / 6, -0.202, 1.336)), 'ebony', 'jaw')
    parts.add(put(box(0.262, 0.020, 0.026), (0, -0.232, 1.312)), 'cheek', 'jaw', bevel=0.008)
    # ---- face
    parts.add(put(loft([(0, -0.030, 0, 0.052, 0.050), (0, -0.022, 0.045, 0.046, 0.046), (0, 0.010, 0.140, 0.020, 0.020)], 12, 2.4), (0, -0.215, 1.468)), 'pine', 'head', smooth=70)
    for s in (1, -1):
        p = Vector((s * 0.108, -0.212, 1.600))
        parts.add(put(ball(0.066, 0.026, 0.072, 18, 8), p), 'ivory', 'head', smooth=80)
        parts.add(put(ball(0.042, 0.020, 0.046, 16, 8), p + Vector((-s * 0.006, -0.014, -0.004))), 'iris', 'head', smooth=80)
        parts.add(put(ball(0.021, 0.014, 0.024, 12, 6), p + Vector((-s * 0.006, -0.025, -0.004))), 'eye', 'head', smooth=80)
        brow = [p + Vector((-s * 0.075, -0.012, 0.075)), p + Vector((-s * 0.010, -0.022, 0.112)), p + Vector((s * 0.070, 0.004, 0.088))]
        parts.add(tube(brow, [0.012, 0.022, 0.009], 7), 'ebony', 'head', smooth=80)
        parts.add(put(lathe([(0.050, 0), (0.044, 0.010), (0.0005, 0.013)], 18), (s * 0.152, -0.188, 1.470), (90, 0, s * 26)), 'cheek', 'head', smooth=70)
        curl = [(s * 0.010, -0.244, 1.432), (s * 0.075, -0.258, 1.414), (s * 0.150, -0.244, 1.424), (s * 0.196, -0.216, 1.462), (s * 0.190, -0.216, 1.496)]
        parts.add(tube(curl, [0.022, 0.030, 0.024, 0.014, 0.007], 8), 'ebony', 'head', smooth=80)
    # ---- hair and beard
    for i in range(26):
        a = math.radians(72 + 216 * rng.random())
        z = 1.48 + 0.27 * rng.random()
        out = Vector((math.sin(a), -math.cos(a), 0))
        root = Vector((0.245 * math.sin(a), -0.220 * math.cos(a), z))
        tuft(parts, rng, root, (out.x * 0.5, out.y * 0.5, -1), out, 0.200, 0.110, 'head', 1, 0.25, 0.25)
    for i in range(24):
        a = math.radians(-78 + 156 * (i % 8) / 7 + rng.uniform(-6, 6))
        row = i // 8
        root = Vector((0.138 * math.sin(a), -0.080 - 0.165 * math.cos(a), 1.282 - 0.030 * row))
        out = Vector((math.sin(a), -math.cos(a) * 1.2, 0))
        tuft(parts, rng, root, (math.sin(a) * 0.35, -0.10 + 0.05 * row, -1), out, 0.250 + 0.05 * math.cos(a), 0.105, 'jaw', 1, 0.15, 0.45)
    # ---- the hat: a tall round one with a crown on it
    parts.add(put(lathe([(0.268, 0), (0.276, 0.012), (0.276, 0.034), (0.262, 0.046)], 30), (0, 0, 1.775)), 'gold', 'head', smooth=50)
    parts.add(put(lathe([(0.250, 0), (0.256, 0.10), (0.268, 0.300), (0.260, 0.318), (0.150, 0.340), (0.0005, 0.348)], 30), (0, 0, 1.812)), 'royal', 'head', smooth=60)
    n = 10
    crown = []
    outer, inner = [], []
    for i in range(n * 4):
        a = 2 * math.pi * i / (n * 4)
        up = [0.0, 0.055, 0.115, 0.055][i % 4]
        r = 0.276 + 0.03 * up / 0.115
        outer.append((a, r, up))
    base, top = 1.990, 2.070
    loops = [[Vector((r_ * math.sin(a), -r_ * math.cos(a), z)) for a, r_, z in row] for row in (
        [(a, 0.272, base) for a, r, u in outer], [(a, r + 0.004, top + u) for a, r, u in outer], [(a, r - 0.016, top + u) for a, r, u in outer], [(a, 0.258, base) for a, r, u in outer])]
    parts.add(rings(loops, close=True), 'gold', 'head', smooth=25)
    for i in range(n):
        a = 2 * math.pi * (i * 4 + 2) / (n * 4)
        parts.add(ball(0.024, n=10, m=7), 'gold', 'head', at=place((0.308 * math.sin(a), -0.308 * math.cos(a), top + 0.122)), smooth=80)
        parts.add(ball(0.018, 0.012, 0.022, 8, 6), 'ruby' if i % 2 else 'iris', 'head', at=place((0.284 * math.sin(a), -0.284 * math.cos(a), base + 0.045), (0, 0, math.degrees(a))), smooth=80)
    parts.add(put(ball(0.044, 0.026, 0.052, 14, 8), (0, -0.292, base - 0.090)), 'ruby', 'head', smooth=80)
    parts.add(put(lathe([(0.060, 0), (0.060, 0.012), (0.040, 0.020)], 16), (0, -0.268, base - 0.090), (90, 0, 0)), 'gold', 'head', smooth=50)
    parts.add(put(lathe([(0.030, 0), (0.060, 0.03), (0.062, 0.06), (0.030, 0.10), (0.0005, 0.11)], 14), (0, 0, 2.150)), 'gold', 'head', smooth=70)
    # ---- the lever in his back that works the jaw
    parts.add(tube([(0, 0.225, 1.420), (0, 0.290, 1.300), (0, 0.345, 1.100), (0, 0.330, 0.960)], [0.024, 0.030, 0.030, 0.034], 8, flat=0.7), 'pine', 'lever', smooth=60)
    # ---- the great sword
    x, z = -BODY.m['shoulder_x'], BODY.m['wrist'] - BODY.m['fist']
    bone = 'item.R'
    parts.add(tube([(x, 0.150, z), (x, -0.100, z)], [0.026, 0.026], 10), 'ebony', bone, smooth=80)
    parts.add(put(ball(0.046, n=14, m=10), (x, 0.175, z)), 'gold', bone, smooth=80)
    parts.add(tube([(x, -0.080, z + 0.190), (x, -0.112, z + 0.100), (x, -0.112, z - 0.100), (x, -0.080, z - 0.190)], [0.026, 0.024, 0.024, 0.026], 9), 'gold', bone, smooth=80)
    parts.add(put(ball(0.030, 0.030, 0.034, 10, 8), (x, -0.112, z)), 'ruby', bone, smooth=80)
    loops = []
    for t in spread(0, 1, 7):
        w, y = (0.074 if t < 0.95 else 0.004) * (1 - 0.22 * t), -0.120 - 1.050 * t
        loops.append([(x, y, z + w), (x + 0.017 * (1 - 0.4 * t), y, z), (x, y, z - w), (x - 0.017 * (1 - 0.4 * t), y, z)])
    parts.add(rings(loops), 'steel', bone, smooth=20)


SHAPES = {}
