"""The queen: a masked duellist in a gown of petals, a coronet of points, a curved blade in each hand."""
import math

from mathutils import Matrix, Vector

from armour import fist, gem
from human import Human
from kit import (ball, chain, lathe, loft, place, rings, round_plate, shell, slab, spread, toward, tube)
from robes import bones, gown, hem, sheet, weights

BODY = Human(hip=1.14, hip_x=0.10, knee=0.62, ankle=0.12, waist=1.30, chest=1.46, neck=1.78, head=1.87, top=2.24,
             shoulder_x=0.235, shoulder=1.70, elbow=1.36, wrist=1.06, fist=0.075,
             extra=bones(1.22, 0.64, 0.04, 0.19, 0.31, 0.46) + [
                 ('veil1', (0, 0.13, 2.02), (0, 0.24, 1.55), 'head'), ('veil2', (0, 0.24, 1.55), (0, 0.36, 1.02), 'veil1'),
                 ('veil3', (0, 0.36, 1.02), (0, 0.50, 0.45), 'veil2')])


def model(parts):
    m = BODY.m
    drape = weights(1.24, 0.64, 0.04)
    under, low = gown([(0.440, 0.035), (0.375, 0.25), (0.300, 0.55), (0.225, 0.90), (0.165, 1.20)], 11, 0.07, 0.95, 44)
    parts.add(under, 'cloth', drape, smooth=60)
    parts.add(hem(low, 0.016), 'metal', drape)
    # petals of stone over the cloth, long behind and at the sides, parted before
    for row, (count, long, r0, r1, first) in enumerate(((7, 0.98, 0.200, 0.440, -90 + 360 / 14), (7, 0.62, 0.210, 0.375, -90))):
        for i in range(count):
            a = first + 360 / count * i
            half = 180 / count * (0.94 if row == 0 else 0.80)

            def petal(u, v, a=a, half=half, long=long, r0=r0, r1=r1):
                t = v
                wide = half * (1 - max(0, (t - 0.55) / 0.45) ** 2.2 * 0.96) * (0.62 + 0.38 * min(1, t * 2.2))
                b = math.radians(a + u * wide)
                r = (r0 + (r1 - r0) * t ** 1.25) * (1 + 0.035 * (1 - u * u))
                return Vector((r * math.cos(b), 0.93 * r * math.sin(b), 1.255 - long * t))
            us, vs = spread(-1, 1, 5), [0, 0.2, 0.45, 0.65, 0.8, 0.92, 1.0]
            parts.add(shell(petal, us, vs, -0.013), 'stone', drape, smooth=50)
            rim = [petal(-1, v) for v in vs[1:]] + [petal(1, v) for v in reversed(vs[1:-1])]
            parts.add(tube(rim, 0.0085, 4), 'metal', drape)
    parts.add(lathe([(0.195, 1.225), (0.210, 1.235), (0.200, 1.275), (0.175, 1.285)], 20, squash=0.88), 'metal', 'hips', bevel=0.004)
    gem(parts, (0, -0.182, 1.252), 0.028, 'hips')

    # a bodice drawn in at the waist
    parts.add(loft([(0, 0, 1.24, 0.160, 0.128), (0, 0, 1.33, 0.132, 0.106), (0, -0.006, 1.44, 0.155, 0.126),
                    (0, -0.022, 1.56, 0.192, 0.160), (0, -0.010, 1.65, 0.190, 0.138), (0, 0, 1.73, 0.125, 0.095),
                    (0, 0, 1.78, 0.060, 0.060)], 20, 2.15), 'stone',
              lambda p: {'waist': 1 - (t := min(1, max(0, (p.z - 1.34) / 0.12))), 'chest': t}, smooth=50)
    for s in (-1, 1):
        parts.add(tube([(s * 0.020, -0.112, 1.31), (s * 0.075, -0.140, 1.44), (s * 0.130, -0.150, 1.57), (s * 0.165, -0.105, 1.67)],
                       0.009, 5), 'metal', lambda p: {'waist': 1 - (t := min(1, max(0, (p.z - 1.34) / 0.12))), 'chest': t})
    gem(parts, (0, -0.176, 1.575), 0.030, 'chest')
    parts.add(lathe([(0.056, 1.74), (0.050, 1.80), (0.052, 1.88)], 12), 'stone2', 'neck')
    parts.add(lathe([(0.064, 1.755), (0.072, 1.765), (0.066, 1.80), (0.058, 1.805)], 14), 'metal', 'neck')
    # the collar, a fan stood up behind the head
    def fan(u, v):
        a = math.radians(u)
        t = v
        r = 0.150 + 0.155 * t
        return Vector((r * math.cos(a) * 1.05, 0.055 + 0.80 * r * math.sin(a) * (0.85 + 0.15 * t), 1.68 + (0.34 + 0.05 * math.cos(9 * (a - math.pi / 2))) * t ** 0.85))
    parts.add(shell(fan, spread(2, 178, 25), spread(0, 1, 5), 0.012), 'cloth', 'chest', smooth=50)
    parts.add(tube([fan(u, 1.0) for u in spread(2, 178, 25)], 0.011, 5), 'metal', 'chest')
    for u in (30, 60, 90, 120, 150):
        parts.add(tube([fan(u, v) + Vector((0, 0.004, 0)) for v in (0.05, 0.5, 1.0)], 0.008, 4), 'metal', 'chest')

    # the mask and the coronet
    parts.add(loft([(0, -0.024, 1.835, 0.030, 0.030), (0, -0.018, 1.865, 0.062, 0.066), (0, -0.006, 1.93, 0.092, 0.104),
                    (0, 0, 2.00, 0.104, 0.116), (0, 0.004, 2.08, 0.102, 0.114), (0, 0.006, 2.15, 0.070, 0.080), (0, 0.006, 2.175, 0.02, 0.02)],
                   18, 2.1), 'stone', 'head', smooth=60)
    for s in (-1, 1):
        eye = [(s * 0.016, 0.000), (s * 0.040, 0.014), (s * 0.068, 0.018), (s * 0.044, -0.006)]
        parts.add(slab(eye if s > 0 else list(reversed(eye)), 0.030), 'glow', 'head', at=place((0, -0.096, 1.985), (-6, 0, 0)))
        parts.add(tube([(s * 0.010, -0.116, 2.003), (s * 0.045, -0.108, 2.018), (s * 0.080, -0.078, 2.020)], [0.004, 0.006, 0.003], 5),
                  'metal', 'head')
    parts.add(tube([(0, -0.120, 2.00), (0, -0.124, 1.955), (0, -0.112, 1.945)], [0.005, 0.010, 0.006], 6), 'stone', 'head')
    parts.add(slab([(-0.016, 1.898), (0, 1.905), (0.016, 1.898), (0, 1.888)], 0.012), 'metal', 'head', at=place((0, -0.082, 0)))
    parts.add(lathe([(0.112, 2.055), (0.124, 2.065), (0.128, 2.100), (0.116, 2.105)], 22, squash=1.10), 'metal', 'head', bevel=0.003)
    for i in range(9):
        a = math.radians(-90 + 40 * i)
        tall = 0.215 if i == 0 else 0.150 if i % 2 else 0.175
        foot = Vector((0.121 * math.cos(a), 0.133 * math.sin(a), 2.09))
        tip = Vector((0.160 * math.cos(a), 0.172 * math.sin(a), 2.09 + tall))
        parts.add(tube([foot, foot.lerp(tip, 0.45), tip], [0.022, 0.013, 0.005], 6, 2, 0.6), 'metal', 'head')
        parts.add(ball(0.019 if i else 0.026, n=10, m=6), 'glow' if i % 2 == 0 else 'stone', 'head', at=place(tuple(tip + Vector((0, 0, 0.012)))))
    skin, edge = sheet([(0.115, 2.09, 0.095, 0.02), (0.20, 1.75, 0.150, 0.05), (0.31, 1.25, 0.225, 0.06), (0.44, 0.72, 0.30, 0.06),
                        (0.56, 0.36, 0.34, 0.05)], 0)
    fall = chain(('veil1', 'veil2', 'veil3'), (1.78, 1.28, 0.75))
    parts.add(skin, 'cloth', fall, smooth=60)
    parts.add(tube(edge, 0.012, 5), 'metal', fall)

    x, top, elbow, wrist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist']
    parts.add(loft([(x, 0, elbow, 0.042, 0.042), (x, 0, elbow + 0.18, 0.052, 0.052), (x, 0, top + 0.01, 0.052, 0.052)], 12), 'stone2',
              'uarm.L', mirror=True)
    # leaves for shoulders
    for i, (lift, long) in enumerate(((0.050, 0.165), (0.020, 0.150), (-0.015, 0.130))):
        def leaf(u, v, lift=lift, long=long):
            wide = 0.085 * math.sin(math.pi * min(1, 0.22 + 0.78 * v)) ** 0.8 + 0.002
            return Vector((x - 0.055 + long * v * 1.05, u * wide, top + lift + 0.035 * math.sin(math.pi * v * 0.8) - 0.09 * v * v - 0.03 * u * u))
        parts.add(shell(leaf, spread(-1, 1, 7), spread(0, 1, 6), 0.011), 'stone', 'clav.L', mirror=True, smooth=50)
        parts.add(tube([leaf(0, v) + Vector((0, 0, 0.005)) for v in spread(0, 1, 5)], [0.008, 0.008, 0.007, 0.006, 0.003], 4), 'metal', 'clav.L', mirror=True)
    parts.add(loft([(x, 0, wrist, 0.036, 0.036), (x, 0, wrist + 0.16, 0.050, 0.052), (x, 0, elbow - 0.03, 0.058, 0.060), (x, 0.012, elbow + 0.055, 0.046, 0.058)],
                   12), 'stone', 'farm.L', mirror=True, bevel=0.003)
    parts.add(lathe([(0.058, elbow - 0.055), (0.066, elbow - 0.045), (0.060, elbow - 0.025)], 12), 'metal', 'farm.L', at=place((x, 0, 0)), mirror=True)
    fist(parts, (x, 0, wrist - m['fist']), 0.72, material='stone2')
    blades(parts, m)


def blades(parts, m):
    """One in each fist, running forward, the edge down."""
    x, z = m['shoulder_x'], m['wrist'] - m['fist']
    turn = Matrix.Translation((x, 0, z)) @ Matrix.Rotation(math.radians(90), 4, 'Z') @ Matrix.Rotation(math.radians(90), 4, 'Y')
    # in a plane: along is before the grip, up is the back of the blade
    def spot(along, up, side=0.0):
        return Vector((x + side, -along, z + up))
    parts.add(tube([spot(-0.10, 0.0), spot(0.10, 0.0)], 0.015, 8), 'stone2', 'item.L', mirror=True)
    parts.add(ball(0.024, n=10, m=6), 'glow', 'item.L', at=place(tuple(spot(-0.118, 0))), mirror=True)
    parts.add(tube([spot(0.070, 0.085), spot(0.105, 0.045), spot(0.108, 0), spot(0.105, -0.045), spot(0.055, -0.095)],
                   [0.007, 0.013, 0.016, 0.013, 0.007], 6), 'metal', 'item.L', mirror=True)
    back, edge = [], []
    for t in spread(0, 1, 10):
        along = 0.11 + 0.98 * t
        curve = 0.20 * t ** 1.9
        wide = 0.030 + 0.030 * math.sin(math.pi * min(1, t * 1.15) ** 1.2) - 0.030 * t ** 4
        back.append((along - 0.10 * t * t, curve + wide * 0.45))
        edge.append((along, curve - wide * 0.75 * (1 - t ** 5)))
    loops = []
    for (ba, bu), (ea, eu) in zip(back, edge):
        ma, mu = ba * 0.62 + ea * 0.38, bu * 0.62 + eu * 0.38
        loops.append([spot(ba, bu), spot(ma, mu, 0.0075), spot(ea, eu), spot(ma, mu, -0.0075)])
    parts.add(rings(loops), 'metal', 'item.L', mirror=True, smooth=12)
    line = [spot(b[0] * 0.8 + e[0] * 0.2, b[1] * 0.75 + e[1] * 0.25) for b, e in zip(back[1:8], edge[1:8])]
    parts.add(tube(line, [0.0088] * 6 + [0.004], 5), 'glow', 'item.L', mirror=True)
