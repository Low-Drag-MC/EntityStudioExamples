"""The rook: a siege golem of dressed stone, its head a battlemented turret, a portcullis for a belly."""
import math

from mathutils import Matrix, Vector

from armour import fist, gem
from human import Human
from kit import ball, box, lathe, loft, place, rings, round_plate, slab, spread, toward, tube

BODY = Human(hip=0.80, hip_x=0.25, knee=0.46, ankle=0.15, waist=0.98, chest=1.16, neck=1.80, head=1.86, top=2.45,
             shoulder_x=0.66, shoulder=1.66, elbow=1.18, wrist=0.80, fist=0.15, clav=0.30)


def courses(parts, rx, ry, z0, z1, rows, per, bone, power=2.0, proud=0.018, material='stone', gap=0.012, at=None,
            skip=None):
    """Dressed blocks laid in courses round a body, each course half a block on from the last."""
    high = (z1 - z0) / rows
    for r in range(rows):
        z = z0 + r * high
        t = (r + 0.5) / rows
        kx, ky = (rx(t), ry(t)) if callable(rx) else (rx, ry)
        for i in range(per):
            a = 360 / per * (i + 0.5 * (r % 2))
            if skip and skip(a % 360, z + high / 2):
                continue
            out = proud * (0.65 + 0.7 * ((i * 7 + r * 13) % 5) / 5)
            d = 57.3 * gap / max(kx, ky) / 2
            parts.add(round_plate(kx + out, ky + out, z + gap / 2, z + high - gap / 2, a - 180 / per + d, a + 180 / per - d,
                                  out + 0.03, n=4, m=2, power=power), material, bone, bevel=0.007, at=at)


def model(parts):
    m = BODY.m
    # the trunk: a keep that widens upwards, square with its corners off
    front = lambda a, z: 232 < a < 308 and 1.12 < z < 1.62
    wide, deep = lambda t: 0.36 + 0.13 * t, lambda t: 0.27 + 0.10 * t
    parts.add(loft([(0, 0, 0.98, 0.34, 0.26), (0, 0, 1.10, 0.37, 0.28), (0, 0, 1.70, 0.49, 0.37), (0, 0, 1.76, 0.40, 0.32)],
                   20, 4.0), 'stone2', 'chest')
    courses(parts, wide, deep, 1.08, 1.72, 5, 12, 'chest', 4.0, skip=front)
    # the portcullis in its arch, light behind it
    arch = [(-0.17, 1.12), (0.17, 1.12), (0.17, 1.42), (0.13, 1.52), (0.0, 1.60), (-0.13, 1.52), (-0.17, 1.42)]
    parts.add(slab(arch, 0.05), 'glow', 'chest', at=place((0, -0.165, 0), (8.5, 0, 0)))
    frame = [Vector((x * 1.12, -0.385 - 0.105 * (z - 1.12) / 0.5, z)) for x, z in arch[1:] + arch[:1]]
    parts.add(tube(frame, 0.034, 6, 4.0), 'metal', 'chest', bevel=0.004)
    for x in (-0.11, -0.037, 0.037, 0.11):
        top = 1.56 - abs(x) * 0.8
        parts.add(tube([(x, -0.375, 1.13), (x, -0.375 - 0.09 * (top - 1.12) / 0.5, top)], 0.012, 5), 'metal', 'chest')
    for z in (1.20, 1.31, 1.42):
        y = -0.380 - 0.09 * (z - 1.12) / 0.5
        parts.add(tube([(-0.165, y, z), (0.165, y, z)], 0.012, 5), 'metal', 'chest')
    # the walk round its top, where the turret stands
    parts.add(loft([(0, 0, 1.70, 0.50, 0.38), (0, 0, 1.74, 0.545, 0.425), (0, 0, 1.80, 0.545, 0.425)], 20, 4.0), 'stone',
              'chest', bevel=0.010)
    parts.add(loft([(0, 0, 1.725, 0.552, 0.432), (0, 0, 1.755, 0.552, 0.432)], 20, 4.0), 'metal', 'chest', bevel=0.006)

    parts.add(loft([(0, 0, 0.72, 0.27, 0.20), (0, 0, 0.80, 0.33, 0.25), (0, 0, 0.92, 0.33, 0.25), (0, 0, 1.02, 0.28, 0.22)],
                   18, 3.2), 'stone2', 'hips')
    courses(parts, 0.335, 0.255, 0.77, 0.95, 1, 10, 'hips', 3.2)
    parts.add(loft([(0, 0, 0.945, 0.35, 0.27), (0, 0, 0.99, 0.35, 0.27)], 20, 3.2), 'metal', 'hips', bevel=0.007)
    for s in (-1, 1):
        parts.add(slab([(-0.12, 0.93), (0.12, 0.93), (0.13, 0.62), (0, 0.55), (-0.13, 0.62)], 0.03), 'cloth', 'hips',
                  at=place((0, s * 0.285, 0), (-s * 6, 0, 0)))
        parts.add(tube([(-0.13, s * 0.318, 0.625), (0, s * 0.327, 0.555), (0.13, s * 0.318, 0.625)], 0.010, 5), 'metal', 'hips')

    # the turret
    parts.add(lathe([(0.225, 1.78), (0.225, 2.16)], 18), 'stone2', 'head')
    slits = lambda a, z: 1.97 < z < 2.08 and min(abs((a - b + 180) % 360 - 180) for b in (246, 294, 90)) < 14
    courses(parts, 0.232, 0.232, 1.82, 2.16, 4, 8, 'head', skip=slits)
    for a in (246, 294, 90):
        r = math.radians(a)
        parts.add(box(0.085, 0.03, 0.060), 'glow', 'head',
                  at=place((0.233 * math.cos(r), 0.233 * math.sin(r), 1.995), (0, 0, a + 90)))
    parts.add(lathe([(0.235, 2.14), (0.300, 2.20), (0.305, 2.26), (0.290, 2.275), (0.20, 2.275)], 18), 'stone', 'head',
              bevel=0.006)
    parts.add(lathe([(0.250, 2.135), (0.262, 2.145), (0.262, 2.165), (0.250, 2.175)], 18), 'metal', 'head')
    for i in range(6):
        a = 360 / 6 * i + 30
        parts.add(round_plate(0.308, 0.308, 2.26, 2.42, a - 19, a + 19, 0.085, n=5, m=2), 'stone', 'head', bevel=0.010)
        parts.add(round_plate(0.315, 0.315, 2.415, 2.437, a - 20, a + 20, 0.10, n=5, m=2), 'metal', 'head', bevel=0.004)
    parts.add(lathe([(0.20, 2.25), (0.19, 2.29), (0.10, 2.33), (0.003, 2.34)], 12), 'glow', 'head')

    x, top, elbow, wrist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist']
    # shoulders like towers of their own
    parts.add(lathe([(0.17, -0.17), (0.215, -0.13), (0.225, 0.02), (0.20, 0.06), (0.10, 0.075)], 14), 'stone', 'clav.L',
              at=place((x + 0.03, 0, top + 0.02), (0, 14, 0)), mirror=True, bevel=0.010)
    parts.add(lathe([(0.226, -0.055), (0.238, -0.045), (0.238, -0.015), (0.226, -0.005)], 14), 'metal', 'clav.L',
              at=place((x + 0.03, 0, top + 0.02), (0, 14, 0)), mirror=True)
    for i in range(5):
        a = math.radians(-100 + 50 * i)
        parts.add(box(0.085, 0.07, 0.085), 'stone', 'clav.L', mirror=True, bevel=0.008,
                  at=place((x + 0.03, 0, top + 0.02), (0, 14, 0)) @ place((0.165 * math.cos(a), 0.165 * math.sin(a), 0.045),
                                                                       (0, 0, math.degrees(a) + 90)))
    parts.add(lathe([(0.115, elbow), (0.135, elbow + 0.12), (0.135, top)], 14), 'stone2', 'uarm.L', at=place((x, 0, 0)),
              mirror=True)
    parts.add(lathe([(0.150, elbow + 0.10), (0.160, elbow + 0.115), (0.160, elbow + 0.165), (0.150, elbow + 0.18)], 14),
              'metal', 'uarm.L', at=place((x, 0, 0)), mirror=True)
    parts.add(ball(0.135, 0.135, 0.115, 12, 8), 'stone2', 'farm.L', at=place((x, 0, elbow)), mirror=True)
    parts.add(lathe([(0.145, wrist), (0.195, wrist + 0.05), (0.205, elbow - 0.10), (0.170, elbow - 0.04)], 14, 2.8), 'stone2',
              'farm.L', at=place((x, 0, 0)), mirror=True)
    for r in range(2):
        z = wrist + 0.045 + r * 0.135
        for i in range(6):
            a = 60 * i + 30 * (r % 2)
            parts.add(round_plate(0.212, 0.212, z, z + 0.125, a - 28, a + 28, 0.05, n=4, m=2, power=2.8), 'stone', 'farm.L',
                      at=place((x, 0, 0)), mirror=True, bevel=0.008)
    fist(parts, (x, 0, wrist - m['fist'] * 0.78), 2.05, material='stone')

    x, hip, knee, ankle = m['hip_x'], m['hip'], m['knee'], m['ankle']
    parts.add(lathe([(0.125, knee), (0.150, knee + 0.14), (0.145, hip)], 14), 'stone2', 'thigh.L', at=place((x, 0, 0)),
              mirror=True)
    for i in range(5):
        a = 72 * i - 90
        parts.add(round_plate(0.165, 0.165, knee + 0.07, hip - 0.04, a - 33, a + 33, 0.04, n=4, m=2), 'stone', 'thigh.L',
                  at=place((x, 0, 0)), mirror=True, bevel=0.008)
    parts.add(ball(0.135, 0.140, 0.105, 12, 8), 'metal', 'shin.L', at=place((x, -0.015, knee)), mirror=True)
    parts.add(lathe([(0.175, ankle - 0.02), (0.185, ankle + 0.05), (0.160, knee - 0.06), (0.135, knee - 0.03)], 14, 2.6),
              'stone2', 'shin.L', at=place((x, 0, 0)), mirror=True)
    for r in range(2):
        z = ankle + 0.005 + r * 0.115
        for i in range(6):
            a = 60 * i + 30 * (r % 2) - 90
            parts.add(round_plate(0.196 - 0.012 * r, 0.196 - 0.012 * r, z, z + 0.105, a - 28, a + 28, 0.04, n=4, m=2, power=2.6),
                      'stone', 'shin.L', at=place((x, 0, 0)), mirror=True, bevel=0.007)
    parts.add(loft([(x, -0.05, 0.0, 0.205, 0.27), (x, -0.05, 0.06, 0.205, 0.27), (x, -0.035, 0.125, 0.165, 0.205),
                    (x, 0.0, ankle + 0.03, 0.14, 0.14)], 16, 4.0), 'stone', 'foot.L', mirror=True, bevel=0.012)
    parts.add(loft([(x, -0.05, 0.022, 0.211, 0.276), (x, -0.05, 0.045, 0.211, 0.276)], 16, 4.0), 'metal', 'foot.L',
              mirror=True, bevel=0.004)
    gem(parts, (0, -0.44, 1.735), 0.045, 'chest')
