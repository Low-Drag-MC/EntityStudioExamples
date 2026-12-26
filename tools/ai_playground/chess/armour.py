"""The pieces of armour and body the chess pieces are put together from."""
import math

from mathutils import Matrix, Vector

from kit import (ball, box, lathe, loft, oval, place, rings, round_plate, shell, slab, spread, toward, tube)


def fist(parts, at, size=1.0, material='stone', bone='hand.L', cuff='metal'):
    """A closed hand round a grip that runs forward, hanging from its wrist; given for the left, mirrored."""
    x, y, z = at
    s = size
    parts.add(box(0.105 * s, 0.125 * s, 0.115 * s, 0.86), material, bone, bevel=0.022 * s, segments=2,
              at=place((x, y, z - 0.055 * s)), mirror=True)
    for i in range(4):
        fy = y - 0.046 * s + 0.0307 * s * i
        parts.add(tube([(x + 0.052 * s, fy, z + 0.035 * s), (x + 0.066 * s, fy, z - 0.02 * s),
                        (x + 0.040 * s, fy, z - 0.068 * s), (x - 0.012 * s, fy, z - 0.066 * s)],
                       [0.0165 * s] * 4, 6), material, bone, at=None, mirror=True)
    parts.add(tube([(x - 0.045 * s, y - 0.03 * s, z + 0.045 * s), (x - 0.062 * s, y - 0.055 * s, z - 0.005 * s),
                    (x - 0.030 * s, y - 0.066 * s, z - 0.05 * s)], [0.021 * s, 0.021 * s, 0.017 * s], 6),
              material, bone, mirror=True)
    parts.add(lathe([(0.058 * s, 0), (0.074 * s, 0.012 * s), (0.074 * s, 0.03 * s), (0.056 * s, 0.045 * s)], 16),
              cuff, bone, at=place((x, y, z + 0.045 * s)), mirror=True)


def arm(parts, m, thick=1.0, cloth='stone2', plate='stone', trim='metal'):
    x, top, elbow, wrist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist']
    t = thick
    parts.add(loft([(x, 0, elbow - 0.01, 0.060 * t, 0.060 * t), (x, 0, (top + elbow) / 2, 0.080 * t, 0.078 * t),
                    (x, 0, top + 0.03, 0.076 * t, 0.078 * t)], 16), cloth, 'uarm.L', mirror=True)
    parts.add(loft([(x, 0, elbow + 0.055, 0.079 * t, 0.077 * t), (x, 0, elbow + 0.085, 0.088 * t, 0.086 * t),
                    (x, 0, elbow + 0.105, 0.081 * t, 0.080 * t)], 16), trim, 'uarm.L', mirror=True, bevel=0.004)
    # the elbow's cop, round, with a rosette outwards
    parts.add(ball(0.078 * t, 0.080 * t, 0.072 * t, 14, 8), trim, 'farm.L', at=place((x, 0.008, elbow)), mirror=True)
    parts.add(lathe([(0.052 * t, 0), (0.052 * t, 0.012), (0.026 * t, 0.022), (0.022 * t, 0.034), (0.004, 0.040)], 14),
              plate, 'farm.L', at=toward((x + 0.066 * t, 0.008, elbow), (x + 0.2, 0.008, elbow)), mirror=True, bevel=0.003)
    # the vambrace, flared at the elbow, a ridge down its outside
    long = elbow - wrist
    parts.add(loft([(x, 0, wrist - 0.004, 0.056 * t, 0.054 * t), (x, 0, wrist + 0.02, 0.062 * t, 0.060 * t),
                    (x, 0, wrist + long * 0.55, 0.078 * t, 0.074 * t), (x, 0, elbow - 0.055, 0.088 * t, 0.084 * t),
                    (x, 0, elbow - 0.035, 0.078 * t, 0.074 * t)], 16), plate, 'farm.L', mirror=True, bevel=0.005)
    parts.add(box(0.012, 0.03, long * 0.62, 0.6), trim, 'farm.L',
              at=place((x + 0.070 * t, 0, wrist + 0.03), (0, 7, 0)), mirror=True, bevel=0.004)
    fist(parts, (x, 0, wrist - m['fist']), t)


def pauldron(parts, m, size=1.0, lames=2, material='stone', trim='metal', spike=0.0):
    x, z = m['shoulder_x'], m['shoulder']
    s = size

    def dome(u, v):
        a, b = math.radians(u), math.radians(v)
        return Vector((x + 0.01 + 0.150 * s * math.cos(b) * math.cos(a), 0.150 * s * math.cos(b) * math.sin(a),
                       z - 0.015 + 0.125 * s * math.sin(b)))
    parts.add(shell(dome, spread(-108, 108, 13), [-8, 12, 34, 58, 84], 0.022 * s), material, 'clav.L',
              mirror=True, bevel=0.004)
    rim = [dome(u, -8) for u in spread(-108, 108, 13)]
    parts.add(tube(rim, 0.013 * s, 6), trim, 'clav.L', mirror=True)
    for i in range(lames):
        low = z - 0.055 * s - 0.050 * s * i
        r = (0.140 - 0.012 * i) * s
        parts.add(round_plate(r, r * 0.98, low - 0.035 * s, low + 0.028 * s, -100, 100, 0.014, lean=0.05, n=11, m=2),
                  material, 'uarm.L', at=place((x, 0, 0)), mirror=True, bevel=0.003)
    parts.add(lathe([(0.030 * s, 0), (0.032 * s, 0.010), (0.016 * s, 0.022), (0.004, 0.027 + spike)], 12), trim, 'clav.L',
              at=toward(dome(0, 48), dome(0, 48) + Vector((0.6, 0, 0.75))), mirror=True)


def leg(parts, m, thick=1.0, plate='stone', cloth='stone2', trim='metal', boot=1.0):
    x, hip, knee, ankle = m['hip_x'], m['hip'], m['knee'], m['ankle']
    t = thick
    parts.add(loft([(x, 0, knee + 0.01, 0.072 * t, 0.075 * t), (x, 0, knee + 0.18, 0.100 * t, 0.104 * t),
                    (x, 0.005, hip + 0.02, 0.106 * t, 0.116 * t)], 16), cloth, 'thigh.L', mirror=True)
    parts.add(round_plate(0.108 * t, 0.114 * t, knee + 0.075, hip - 0.05, -178, 18, 0.016, bulge=0.05, lean=0.04), plate,
              'thigh.L', at=place((x, 0, 0)), mirror=True, bevel=0.004)
    # the knee's cop with its wing
    parts.add(ball(0.080 * t, 0.082 * t, 0.076 * t, 14, 8), trim, 'shin.L', at=place((x, -0.016, knee)), mirror=True)
    parts.add(slab([(0, -0.07 * t), (0.05 * t, -0.045 * t), (0.075 * t, 0), (0.05 * t, 0.05 * t), (0, 0.075 * t)], 0.014),
              trim, 'shin.L', at=place((x + 0.062 * t, -0.02, knee), (0, 0, -68)), mirror=True, bevel=0.003)
    parts.add(loft([(x, 0.004, ankle + 0.005, 0.060 * t, 0.064 * t), (x, 0.004, ankle + 0.05, 0.064 * t, 0.068 * t),
                    (x, 0.012, knee - 0.14, 0.088 * t, 0.094 * t), (x, 0.006, knee - 0.055, 0.084 * t, 0.088 * t),
                    (x, 0.0, knee - 0.03, 0.092 * t, 0.096 * t), (x, 0.0, knee - 0.015, 0.080 * t, 0.084 * t)], 16),
              plate, 'shin.L', mirror=True, bevel=0.004)
    parts.add(tube([(x, -0.071 * t, ankle + 0.06), (x, -0.090 * t, knee - 0.15), (x, -0.094 * t, knee - 0.05)],
                   [0.008, 0.013, 0.010], 8), trim, 'shin.L', mirror=True)
    b = boot * t
    # the foot: three lames over a sole
    parts.add(loft([(x, -0.052 * b, 0.0, 0.074 * b, 0.158 * b), (x, -0.052 * b, 0.028, 0.076 * b, 0.160 * b),
                    (x, -0.050 * b, 0.034, 0.068 * b, 0.150 * b)], 20, 2.6), cloth, 'foot.L', mirror=True, bevel=0.004)
    parts.add(loft([(x, -0.048 * b, 0.030, 0.066 * b, 0.146 * b), (x, -0.036 * b, 0.075, 0.060 * b, 0.118 * b),
                    (x, 0.0, ankle + 0.022, 0.058 * b, 0.066 * b)], 20, 2.4), plate, 'foot.L', mirror=True, bevel=0.004)
    for i, (y, w, h) in enumerate(((-0.145, 0.057, 0.058), (-0.105, 0.065, 0.078), (-0.062, 0.068, 0.099))):
        band = [Vector((x + w * b * math.cos(math.radians(a)), y * b, 0.028 + (h - 0.028) * math.sin(math.radians(a))))
                for a in spread(4, 176, 7)]
        parts.add(tube(band, 0.0075 * b, 5), trim, 'foot.L', mirror=True)


def skirt_plates(parts, hip, rx, ry, length, count=7, material='stone', trim='metal', bone='hips', flare=0.22,
                 thick=0.018, gap=2.5, start=-90.0):
    """Plates hung round the hips, one in front."""
    step = 360 / count
    for i in range(count):
        mid = start + step * i
        parts.add(round_plate(rx, ry, hip - length, hip, mid - step / 2 + gap, mid + step / 2 - gap, thick, bulge=0.0,
                              lean=-flare, n=5, m=3), material, bone, bevel=0.005,
                  at=Matrix.Translation((0, 0, 0)) @ Matrix.Diagonal((1 + flare, 1 + flare, 1, 1)))
    ring = [Vector((rx * 1.03 * math.cos(math.radians(a)), ry * 1.03 * math.sin(math.radians(a)), hip + 0.004))
            for a in spread(0, 360, 25)]
    parts.add(rings([[p + Vector((0, 0, dz)) + Vector((p.x, p.y, 0)).normalized() * dr for p in ring[:-1]]
                     for dr, dz in ((0.0, -0.028), (0.014, -0.022), (0.014, 0.022), (0.0, 0.028))]), trim, bone,
              bevel=0.004)


def gem(parts, at, size, bone, facing=(0, -1, 0), setting='metal'):
    at = Vector(at)
    turn = toward(at, at + Vector(facing))
    parts.add(lathe([(size * 1.35, 0), (size * 1.40, size * 0.35), (size * 1.02, size * 0.5)], 16), setting, bone,
              at=turn, bevel=0.002)
    parts.add(lathe([(size, size * 0.2), (size, size * 0.45), (size * 0.6, size * 0.85), (0.001, size * 0.95)], 16),
              'glow', bone, at=turn)


__all__ = ['fist', 'arm', 'pauldron', 'leg', 'skirt_plates', 'gem', 'oval']
