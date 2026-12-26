"""The knight: a warhorse in full barding, no rider, a blade on its brow."""
import math

from mathutils import Matrix, Vector

from armour import gem
from horse import FRONT, HIND, Horse
from kit import (ball, between, lathe, loft, place, rings, round_plate, shell, slab, spread, toward, tube)

BODY = Horse()


def halves(p):
    t = between(-0.22, 0.22, p.y)
    return {'chest': 1 - t, 'rump': t}


def along(bones, points):
    """Weights by the nearest place on a line through points, bones[i] owning from points[i] to points[i + 1]."""
    points = [Vector(p) for p in points]

    def of(p):
        best, spot = 1e9, 0.0
        for i, (a, b) in enumerate(zip(points, points[1:])):
            d = b - a
            t = min(1.0, max(0.0, (p - a).dot(d) / d.length_squared))
            far = (a + d * t - p).length
            if far < best:
                best, spot = far, i + t
        i = min(len(bones) - 1, int(spot))
        t = spot - i
        if t < 0.3 and i > 0:
            w = 0.5 + t / 0.6
            return {bones[i]: w, bones[i - 1]: 1 - w}
        if t > 0.7 and i < len(bones) - 1:
            w = 0.5 + (1 - t) / 0.6
            return {bones[i]: w, bones[i + 1]: 1 - w}
        return {bones[i]: 1.0}
    return of


NECK = [(0, -0.36, 1.20), (0, -0.50, 1.40), (0, -0.61, 1.62), (0, -0.67, 1.82), (0, -0.73, 1.97)]
NECK_BONES = along(('chest', 'neck1', 'neck2', 'head'), [(0, -0.30, 1.12), (0, -0.46, 1.32), (0, -0.62, 1.66), (0, -0.70, 1.98), (0, -0.95, 1.90)])


def neck_at(t):
    i = min(len(NECK) - 2, int(t * (len(NECK) - 1)))
    u = t * (len(NECK) - 1) - i
    p0, p1 = Vector(NECK[max(0, i - 1)]), Vector(NECK[i])
    p2, p3 = Vector(NECK[i + 1]), Vector(NECK[min(len(NECK) - 1, i + 2)])
    here = 0.5 * (2 * p1 + (p2 - p0) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u + (3 * p1 - p0 - 3 * p2 + p3) * u ** 3)
    way = 0.5 * ((p2 - p0) + 2 * (2 * p0 - 5 * p1 + 4 * p2 - p3) * u + 3 * (3 * p1 - p0 - 3 * p2 + p3) * u * u)
    return here, way.normalized()


def model(parts):
    # the barrel
    trunk = [((0, 0.62, 1.16), 0.10), ((0, 0.57, 1.14), 0.20), ((0, 0.40, 1.12), 0.285), ((0, 0.15, 1.09), 0.285), ((0, -0.12, 1.08), 0.290),
             ((0, -0.36, 1.12), 0.290), ((0, -0.52, 1.16), 0.215), ((0, -0.60, 1.18), 0.09)]
    parts.add(tube([p for p, _ in trunk], [r for _, r in trunk], 18, 2.1, 1.08), 'stone', halves, smooth=60)
    skin = [neck_at(t)[0] for t in spread(0, 1, 9)]
    parts.add(tube(skin, [0.215, 0.205, 0.185, 0.165, 0.148, 0.134, 0.122, 0.116, 0.098], 16, 2.1, 1.28), 'stone', NECK_BONES, smooth=60)

    head(parts)
    # the neck's lames, open below
    for i in range(7):
        t = 0.16 + 0.112 * i
        here, way = neck_at(t)
        wide = 0.212 - 0.013 * i
        up = Vector((1, 0, 0)).cross(way)
        if up.y < 0:
            up = -up

        def lame(u, v, here=here, way=way, wide=wide, up=up):
            a = math.radians(u)
            r = wide * (1 + 0.10 * (1 - v))
            return here + way * (0.105 * v - 0.055) + Vector((1, 0, 0)) * r * math.cos(a) + up * r * 1.30 * math.sin(a)
        parts.add(shell(lame, spread(-12, 192, 13), (0, 0.5, 1), 0.014), 'stone' if i % 2 else 'stone2', NECK_BONES, bevel=0.003)
        parts.add(tube([lame(u, 0) for u in spread(-12, 192, 13)], 0.0085, 4), 'metal', NECK_BONES)
    mane(parts)
    peytral(parts)
    cloths(parts)
    crupper(parts)
    # the saddle: a block with a high back, for whoever would dare
    parts.add(loft([(0, 0.02, 1.36, 0.17, 0.24), (0, 0.02, 1.41, 0.16, 0.23), (0, 0.02, 1.43, 0.13, 0.19)], 16, 2.6), 'cloth', 'body', bevel=0.008)
    for y, tall, lean in ((-0.20, 0.13, -14), (0.24, 0.20, 16)):
        parts.add(slab([(-0.15, -0.05), (0.15, -0.05), (0.13, tall * 0.6), (0.06, tall), (-0.06, tall), (-0.13, tall * 0.6)], 0.035), 'stone', 'body',
                  at=place((0, y, 1.42), (-lean, 0, 0)), bevel=0.008)
        parts.add(tube([(0.13, 0, tall * 0.6), (0.06, 0, tall), (-0.06, 0, tall), (-0.13, 0, tall * 0.6)], 0.014, 5), 'metal', 'body',
                  at=place((0, y, 1.42), (-lean, 0, 0)))
    legs(parts)
    tail = [(0, 0.585, 1.27), (0, 0.70, 1.26), (0, 0.80, 1.10), (0, 0.85, 0.86), (0, 0.87, 0.62), (0, 0.85, 0.42)]
    hung = along(('rump', 'tail1', 'tail2', 'tail3'), [(0, 0.45, 1.26), (0, 0.60, 1.26), (0, 0.77, 1.12), (0, 0.84, 0.86), (0, 0.86, 0.40)])
    for dx, d, k in ((0, 0, 1.0), (0.030, 0.012, 0.8), (-0.030, 0.012, 0.8), (0.0, 0.035, 0.75)):
        parts.add(tube([Vector(p) + Vector((dx * min(1, i / 2) * (1.6 - i * 0.12), d, 0.02 * i * (k - 1) * 3)) for i, p in enumerate(tail)],
                       [0.030 * k, 0.045 * k, 0.055 * k, 0.050 * k, 0.034 * k, 0.004], 7), 'stone2', hung, smooth=60)
    parts.add(lathe([(0.045, -0.02), (0.058, -0.012), (0.058, 0.012), (0.045, 0.02)], 12), 'metal', 'tail1', at=toward((0, 0.70, 1.255), (0, 0.80, 1.10)))


def head(parts):
    # from the poll down to the muzzle
    spine = [(0, -0.665, 2.03), (0, -0.74, 1.995), (0, -0.84, 1.90), (0, -0.93, 1.795), (0, -1.00, 1.70), (0, -1.035, 1.64)]
    parts.add(tube(spine, [0.075, 0.112, 0.105, 0.082, 0.074, 0.045], 14, 2.3, 1.18), 'stone', 'head', smooth=55)
    parts.add(tube([(0, -0.70, 1.90), (0, -0.80, 1.80), (0, -0.90, 1.69), (0, -0.955, 1.635)], [0.055, 0.068, 0.050, 0.030], 12, 2.3), 'stone', 'head', smooth=55)
    for s in (-1, 1):
        parts.add(ball(0.058, 0.062, 0.070, 12, 8), 'stone', 'head', at=place((s * 0.055, -0.760, 1.865)))
        parts.add(ball(0.020, 0.028, 0.022, 10, 6), 'glow', 'head', at=place((s * 0.099, -0.842, 1.935), (40, 0, 0)))
        parts.add(ball(0.014, 0.018, 0.010, 8, 6), 'stone2', 'head', at=place((s * 0.052, -1.045, 1.690)))
        ear = [(-0.034, 0), (0.030, 0), (0.036, 0.055), (0.004, 0.150), (-0.034, 0.055)]
        parts.add(slab(ear, 0.026), 'stone', 'head', at=place((s * 0.060, -0.690, 2.075), (-6, s * 14, s * 24)), bevel=0.007)
    # the chamfron down its face, the blade out of it
    way = (Vector(spine[4]) - Vector(spine[1])).normalized()
    up = Vector((1, 0, 0)).cross(way)
    up = up if up.z > 0 else -up

    def plate(u, v):
        t = v
        here = Vector(spine[1]).lerp(Vector(spine[4]), t)
        wide = (0.128 - 0.040 * t) * (1 + 0.10 * math.sin(math.pi * t))
        a = math.radians(u)
        return here + Vector((1, 0, 0)) * wide * math.cos(a) + up * wide * 1.22 * math.sin(a) * (1 + 0.10 * math.sin(a) ** 12)
    parts.add(shell(plate, spread(28, 152, 11), spread(-0.10, 1.02, 7), 0.016), 'stone2', 'head', bevel=0.003)
    for u in (28, 152):
        parts.add(tube([plate(u, v) for v in spread(-0.10, 1.02, 7)], 0.0085, 5), 'metal', 'head')
    for v in (-0.10, 1.02):
        parts.add(tube([plate(u, v) for u in spread(28, 152, 9)], 0.0085, 5), 'metal', 'head')
    parts.add(tube([plate(90, v) + up * 0.004 for v in spread(0.25, 1.0, 6)], [0.012, 0.013, 0.012, 0.011, 0.010, 0.006], 5), 'metal', 'head')
    foot = plate(90, 0.16)
    out = (up * 0.72 - way * -0.70).normalized()
    turn = toward(foot, foot + out)
    parts.add(lathe([(0.052, -0.015), (0.056, 0.0), (0.040, 0.020), (0.030, 0.035)], 14), 'metal', 'head', at=turn, bevel=0.002)
    loops = []
    for t in spread(0, 1, 8):
        w = 0.030 * (1 - t) ** 0.75 + 0.0015
        twist = 1.9 * t
        loops.append([Vector((w * k * math.cos(twist + b), w * k * math.sin(twist + b), 0.02 + 0.52 * t)) for b, k in
                      [(math.pi / 4 * j, 1.0 if j % 2 == 0 else 0.55) for j in range(8)]])
    parts.add(rings(loops), 'metal', 'head', at=turn, smooth=20)
    # the bridle
    for v in (0.42, 0.86):
        ring = []
        here = Vector(spine[1]).lerp(Vector(spine[4]), v)
        for a in spread(0, 360, 17):
            r = 0.118 - 0.030 * v
            ring.append(here - up * 0.022 + Vector((1, 0, 0)) * r * math.cos(math.radians(a)) + up * r * 1.36 * math.sin(math.radians(a)))
        parts.add(tube(ring, 0.008, 5), 'metal', 'head')


def mane(parts):
    for i in range(11):
        t = 0.98 - 0.082 * i
        here, way = neck_at(t)
        up = Vector((1, 0, 0)).cross(way)
        up = up if up.y > 0 else -up
        base = here + up * (0.150 + 0.112 * (1 - t))
        lean = 0.012 * (-1) ** i
        long = 0.175 + 0.05 * math.sin(math.pi * t)
        tip = base + up * long * 0.62 - way * long * 0.75
        mid = base + up * long * 0.58 - way * long * 0.18
        parts.add(tube([base - up * 0.05, base + up * 0.03, mid + Vector((lean, 0, 0)), tip + Vector((lean * 2.5, 0, 0))],
                       [0.034, 0.042, 0.032, 0.003], 7, 2, 1.5), 'stone2', NECK_BONES, smooth=55)
    lock = [(0, -0.70, 2.10), (0, -0.80, 2.10), (0.012, -0.86, 2.02), (0.02, -0.875, 1.94)]
    parts.add(tube(lock, [0.030, 0.036, 0.024, 0.003], 7), 'stone2', 'head', smooth=55)


def peytral(parts):
    """Its breastplate."""
    def plate(u, v):
        a = math.radians(u)
        t = (v - 0.86) / 0.50
        k = 1 + 0.10 * math.sin(math.pi * t) + 0.16 * (1 - t) ** 2
        return Vector((0.315 * k * math.cos(a), -0.20 + 0.440 * k * math.sin(a) * (1 + 0.06 * math.sin(-a) ** 14), v - 0.05 * math.sin(a) ** 8))
    parts.add(shell(plate, spread(-172, -8, 19), spread(0.86, 1.36, 7), 0.020), 'stone', 'chest', bevel=0.005)
    for v in (0.86, 1.36):
        parts.add(tube([plate(u, v) for u in spread(-172, -8, 19)], 0.014, 6), 'metal', 'chest')
    parts.add(tube([plate(-90, v) for v in spread(0.88, 1.34, 6)], 0.012, 5), 'metal', 'chest')
    gem(parts, plate(-90, 1.16) + Vector((0, 0.008, 0)), 0.048, 'chest')
    for s in (-1, 1):
        spot = plate(-90 + s * 52, 1.12)
        parts.add(lathe([(0.062, -0.01), (0.066, 0.006), (0.040, 0.020), (0.030, 0.034), (0.004, 0.044)], 14), 'metal', 'chest',
                  at=toward(spot, spot + Vector((s * 0.78, -0.62, 0))), bevel=0.002)


def cloths(parts):
    """The caparison: a cloth down either side behind the breastplate."""
    for s, name in ((1, '.L'), (-1, '.R')):
        def side(u, v, s=s):
            t = (1.30 - v) / 0.76
            fold = 0.016 * math.sin(u * 34) * t
            over = 0.300 + 0.115 * math.sin(min(1, t * 1.6) * math.pi / 2) + 0.03 * t + fold
            return Vector((s * over * (1 - 0.10 * (abs(u - 0.06) / 0.30) ** 2), u, v))
        weight = lambda p, name=name: {'body': (h := between(1.02, 1.16, p.z)), 'flank' + name: (1 - h) * (k := between(0.76, 0.94, p.z)),
                                       'hem' + name: (1 - h) * (1 - k)}
        cut = lambda u: 0.54 + 0.045 * abs(((u + 0.24) / 0.15) % 1 - 0.5) * 2
        skin = lambda u, v: side(u, cut(u) + (1.30 - cut(u)) * v)
        parts.add(shell(skin, spread(-0.24, 0.36, 17), spread(0, 1, 8), -s * 0.014), 'cloth', weight, smooth=60)
        parts.add(tube([skin(u, 0) for u in spread(-0.24, 0.36, 17)], 0.012, 5), 'metal', weight)
        for u in (-0.24, 0.36):
            parts.add(tube([skin(u, v) for v in spread(0, 1, 7)], 0.009, 4), 'metal', weight)
        at = skin(0.06, 0.40)
        # a horse's head would be too fine to read: a rowel
        star = [(0.085 * (1 if i % 2 == 0 else 0.42) * math.cos(math.pi * i / 8), 0.085 * (1 if i % 2 == 0 else 0.42) * math.sin(math.pi * i / 8)) for i in range(16)]
        parts.add(slab(star, 0.014), 'metal', weight, at=place(tuple(at + Vector((s * 0.012, 0, 0))), (0, 0, 90)))


def crupper(parts):
    """Plates over its rump."""
    def dome(u, v, lift=0.0):
        a, t = math.radians(u), v
        r = 0.325 + lift + 0.035 * t
        return Vector((r * math.cos(a), 0.14 + 0.46 * t, 1.09 + r * 1.06 * math.sin(a) * (1 - 0.32 * t ** 3)))
    for i in range(3):
        lo, hi = i / 3, (i + 1.18) / 3
        parts.add(shell(lambda u, v: dome(u, min(1.05, lo + (hi - lo) * v), 0.012 * (3 - i) + 0.012 * v), spread(-14, 194, 17), (0, 0.5, 1), -0.016),
                  'stone' if i % 2 == 0 else 'stone2', 'rump', bevel=0.004)
        parts.add(tube([dome(u, min(1.05, hi), 0.012 * (3 - i) + 0.014) for u in spread(-14, 194, 17)], 0.011, 5), 'metal', 'rump')
    for s in (-1, 1):
        spot = dome(90 - s * 62, 0.55, 0.03)
        parts.add(lathe([(0.055, -0.01), (0.058, 0.006), (0.030, 0.022), (0.004, 0.032)], 14), 'metal', 'rump', at=toward(spot, spot + Vector((s, 0.1, 0.45))))


def legs(parts):
    f, h = FRONT, HIND
    x = f['x']
    top, knee, fet = Vector((x, f['y'], f['top'])), Vector((x, *f['knee'])), Vector((x, *f['fetlock']))
    parts.add(tube([top + Vector((0.02, 0.02, 0.10)), top, top.lerp(knee, 0.5), knee], [0.13, 0.125, 0.090, 0.062], 12, 2, 1.25), 'stone', 'arm.L', mirror=True, smooth=55)
    parts.add(ball(0.064, 0.070, 0.066, 12, 8), 'metal', 'cannon.L', at=place(tuple(knee + Vector((0, -0.010, 0)))), mirror=True)
    parts.add(tube([knee, knee.lerp(fet, 0.5), fet + Vector((0, 0, 0.02))], [0.055, 0.044, 0.050], 10), 'stone', 'cannon.L', mirror=True)
    parts.add(round_plate(0.066, 0.070, fet.z + 0.05, knee.z - 0.045, -170, -10, 0.014, bulge=0.05, lean=0.10, n=8, m=3), 'stone2', 'cannon.L',
              at=place((x, (knee.y + fet.y) / 2, 0)), mirror=True, bevel=0.003)
    hoof(parts, x, fet, 'hoof.L')
    x = h['x']
    hip, stifle, hock, fet = Vector((x, h['y'], h['top'])), Vector((x, *h['stifle'])), Vector((x, *h['hock'])), Vector((x, *h['fetlock']))
    parts.add(tube([hip + Vector((-0.02, 0.02, 0.10)), hip, hip.lerp(stifle, 0.6), stifle], [0.12, 0.165, 0.150, 0.095], 12, 2, 1.25), 'stone', 'thigh.L', mirror=True, smooth=55)
    parts.add(tube([stifle + Vector((0, -0.01, 0.03)), stifle.lerp(hock, 0.4), hock], [0.098, 0.088, 0.055], 12, 2, 1.15), 'stone', 'gaskin.L', mirror=True, smooth=55)
    parts.add(ball(0.056, 0.068, 0.062, 12, 8), 'metal', 'shank.L', at=place(tuple(hock)), mirror=True)
    parts.add(tube([hock, hock.lerp(fet, 0.5), fet + Vector((0, 0, 0.02))], [0.054, 0.045, 0.050], 10), 'stone', 'shank.L', mirror=True)
    parts.add(round_plate(0.066, 0.068, fet.z + 0.05, hock.z - 0.045, -170, -10, 0.014, bulge=0.05, lean=0.08, n=8, m=3), 'stone2', 'shank.L',
              at=place((x, (hock.y + fet.y) / 2, 0)), mirror=True, bevel=0.003)
    hoof(parts, x, fet, 'pastern.L')


def hoof(parts, x, fet, bone):
    y = fet.y
    parts.add(loft([(x, y - 0.050, 0.070, 0.062, 0.068), (x, y - 0.012, 0.125, 0.054, 0.058), (x, y, fet.z + 0.02, 0.052, 0.054)], 12), 'stone', bone, mirror=True)
    # the hair over the hoof, cut in stone
    for i in range(8):
        a = math.radians(45 * i)
        parts.add(tube([(x + 0.048 * math.cos(a), y - 0.012 + 0.050 * math.sin(a), 0.165), (x + 0.074 * math.cos(a), y - 0.022 + 0.078 * math.sin(a), 0.110),
                        (x + 0.082 * math.cos(a), y - 0.030 + 0.088 * math.sin(a), 0.055)], [0.018, 0.024, 0.003], 5), 'stone2', bone, mirror=True)
    parts.add(loft([(x, y - 0.050, 0.0, 0.082, 0.092), (x, y - 0.046, 0.055, 0.070, 0.078), (x, y - 0.042, 0.075, 0.060, 0.066)], 14, 2.2), 'metal', bone, mirror=True, bevel=0.004)
