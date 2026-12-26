"""The pawn: a foot soldier under a round helm with the pawn's ball on it, a round shield and a spear."""
import math

from mathutils import Matrix, Vector

from armour import arm, gem, leg, pauldron, skirt_plates
from human import Human
from kit import ball, box, chain, lathe, loft, place, round_plate, shell, slab, spread, toward, tube

SPEAR = 1.95
BODY = Human(shoulder_x=0.285, extra=(
    ('tab1', (0, -0.165, 0.90), (0, -0.18, 0.72), 'hips'),
    ('tab2', (0, -0.18, 0.72), (0, -0.19, 0.50), 'tab1'),
    ('back1', (0, 0.165, 0.90), (0, 0.18, 0.72), 'hips'),
    ('back2', (0, 0.18, 0.72), (0, 0.19, 0.52), 'back1'),
))


def model(parts):
    m = BODY.m
    # the trunk: mail under a breastplate with a keel down its front
    parts.add(loft([(0, 0, 0.82, 0.155, 0.125), (0, 0, 0.92, 0.165, 0.130), (0, 0, 1.03, 0.148, 0.116),
                    (0, 0, 1.12, 0.160, 0.122)], 20, 2.3), 'stone2',
              lambda p: {'hips': 1 - (z := min(1, max(0, (p.z - 0.92) / 0.12))), 'waist': z})
    keel = lambda a: 1.0 + 0.10 * max(0.0, math.cos(a + math.pi / 2)) ** 10
    parts.add(loft([(0, 0, 1.055, 0.165, 0.128), (0, -0.004, 1.075, 0.184, 0.142), (0, -0.012, 1.20, 0.228, 0.176),
                    (0, -0.008, 1.33, 0.240, 0.168), (0, 0, 1.40, 0.180, 0.130), (0, 0, 1.425, 0.105, 0.100)],
                   24, 2.35, keel), 'stone', 'chest', bevel=0.006)
    parts.add(lathe([(0.112, 1.400), (0.128, 1.412), (0.128, 1.440), (0.100, 1.455)], 20, squash=0.96), 'metal', 'chest',
              bevel=0.004)
    for z, r in ((1.082, 0.187), (1.100, 0.190)):
        parts.add(tube([(r * math.cos(a), -0.008 + r * 0.79 * math.sin(a), z)
                        for a in [2 * math.pi * i / 20 for i in range(21)]], 0.007, 5), 'metal', 'chest')
    gem(parts, (0, -0.196, 1.262), 0.030, 'chest', (0, -1, 0.10))
    parts.add(lathe([(0.062, 1.40), (0.064, 1.50)], 14), 'stone2', 'neck')

    skirt_plates(parts, 0.925, 0.186, 0.150, 0.21, 7, flare=0.34, gap=1.5)
    # the tabard, before and behind, in the court's colour, hemmed
    for side, names in ((-1, ('tab1', 'tab2')), (1, ('back1', 'back2'))):
        def cloth(u, v, side=side):
            down = (0.90 - v) / 0.42
            fold = 0.010 * math.sin(u * 46) * down
            return Vector((u * (1 + 0.16 * down), side * (0.190 + 0.045 * down + fold), v))
        weight = chain(names, (0.78, 0.60))
        point = lambda u, v: Vector((*cloth(u, v)[:2], v - 0.055 * max(0, (0.60 - v) / 0.10) * (1 - abs(u) / 0.105)))
        parts.add(shell(point, spread(-0.105, 0.105, 11), spread(0.50, 0.90, 9), side * 0.012), 'cloth', weight)
        hem = [point(u, 0.50) + Vector((0, side * 0.002, 0)) for u in spread(-0.105, 0.105, 9)]
        parts.add(tube(hem, 0.009, 6), 'metal', weight)
        if side < 0:
            parts.add(lathe([(0.036, 0), (0.036, 0.006), (0.024, 0.011)], 6), 'metal', weight,
                      at=toward((0, -0.198, 0.70), (0, -1.198, 0.70)), bevel=0.002)

    # the helm: a bowl with a brim, cheeks that leave a T of light, the ball
    parts.add(ball(0.128, 0.140, 0.165, 16, 10), 'glow', 'head', at=place((0, 0.012, 1.635)))
    parts.add(lathe([(0.168, 1.690), (0.176, 1.700), (0.172, 1.745), (0.150, 1.815), (0.105, 1.873), (0.048, 1.902),
                     (0.010, 1.908)], 24, squash=1.08), 'stone', 'head', bevel=0.004)
    parts.add(lathe([(0.176, 1.684), (0.205, 1.676), (0.212, 1.690), (0.182, 1.716), (0.170, 1.716)], 24, squash=1.08),
              'metal', 'head', bevel=0.004)
    for a0, a1 in ((-81, 60), (120, 261)):
        parts.add(round_plate(0.158, 0.172, 1.478, 1.652, a0, a1, 0.018, bulge=0.05, lean=0.03, n=13, m=5), 'stone', 'head',
                  bevel=0.005)
    parts.add(round_plate(0.166, 0.182, 1.470, 1.700, 50, 130, 0.020, bulge=0.06, n=11, m=5), 'stone', 'head', bevel=0.005)
    parts.add(tube([(0, 0.186 * math.cos(math.radians(a)), 1.70 + 0.222 * math.sin(math.radians(a)))
                    for a in spread(4, 176, 17)], 0.013, 8, 3.0, 1.4), 'metal', 'head')
    parts.add(lathe([(0.052, 1.905), (0.058, 1.918), (0.030, 1.930), (0.026, 1.942)], 16), 'metal', 'head')
    parts.add(ball(0.064, n=18, m=12), 'stone', 'head', at=place((0, 0, 1.995)))
    parts.add(tube([(0.0645 * math.cos(a), 0.0645 * math.sin(a), 1.995) for a in
                    [2 * math.pi * i / 24 for i in range(25)]], 0.007, 6), 'metal', 'head')

    arm(parts, m)
    pauldron(parts, m, 1.12)
    leg(parts, m)
    spear(parts, m)
    shield(parts, m)


def spear(parts, m):
    """In the right fist, running forward: 1.2 before the grip, the rest behind."""
    x, z = -m['shoulder_x'], m['wrist'] - m['fist']
    ahead, behind = 1.20, SPEAR - 1.20
    parts.add(tube([(x, behind, z), (x, 0.3, z), (x, -0.4, z), (x, -ahead + 0.30, z)], [0.017, 0.019, 0.019, 0.016], 10),
              'stone2', 'item.R')
    for y in (0.10, -0.10):
        parts.add(lathe([(0.019, 0), (0.026, 0.006), (0.026, 0.026), (0.019, 0.032)], 12), 'metal', 'item.R',
                  at=toward((x, y, z), (x, y - 1, z)))
    turn = Matrix.Translation((x, -ahead + 0.33, z)) @ Matrix.Rotation(math.radians(90), 4, 'X')
    parts.add(lathe([(0.017, -0.06), (0.032, -0.045), (0.034, 0.0), (0.022, 0.045), (0.014, 0.08)], 12), 'metal', 'item.R',
              at=turn)
    blade = [(0, 0.02), (0.052, 0.085), (0.060, 0.125), (0.034, 0.24), (0, 0.33), (-0.034, 0.24), (-0.060, 0.125),
             (-0.052, 0.085)]
    parts.add(slab(blade, 0.020), 'metal', 'item.R', at=turn, bevel=0.0085, segments=1)
    parts.add(tube([(0, 0, 0.05), (0, 0, 0.27)], [0.014, 0.006], 8), 'glow', 'item.R', at=turn)
    parts.add(lathe([(0.020, 0), (0.026, 0.02), (0.022, 0.05), (0.003, 0.12)], 10), 'metal', 'item.R',
              at=toward((x, behind - 0.02, z), (x, behind + 1, z)))


def shield(parts, m):
    """On the outside of the left fist, facing left at rest."""
    x, z = m['shoulder_x'] + 0.085, m['wrist'] - m['fist']
    out = Matrix.Translation((x, 0, z)) @ Matrix.Rotation(math.radians(90), 4, 'Y')
    parts.add(lathe([(0.325, 0.000), (0.332, 0.012), (0.300, 0.034), (0.200, 0.068), (0.090, 0.086), (0.004, 0.090)], 30), 'stone', 'item.L', at=out)
    parts.add(tube([(0.328 * math.cos(a), 0.328 * math.sin(a), 0.012) for a in
                    [2 * math.pi * i / 30 for i in range(31)]], 0.019, 6), 'metal', 'item.L', at=out)
    parts.add(tube([(0.205 * math.cos(a), 0.205 * math.sin(a), 0.066) for a in
                    [2 * math.pi * i / 24 for i in range(25)]], 0.009, 5), 'metal', 'item.L', at=out)
    for i in range(8):
        a = 2 * math.pi * (i + 0.5) / 8
        wedge = [Vector((r * math.cos(a + d), r * math.sin(a + d), h + 0.004)) for r, d, h in
                 ((0.222, -0.17, 0.060), (0.222, 0.17, 0.060), (0.296, 0.0, 0.036))]
        low = [Vector((p.x, p.y, p.z - 0.02)) for p in wedge]
        from kit import rings
        parts.add(rings([low, wedge]), 'cloth', 'item.L', at=out, bevel=0.003)
        b = 2 * math.pi * i / 8
        parts.add(ball(0.013, n=8, m=6), 'metal', 'item.L',
                  at=out @ Matrix.Translation((0.262 * math.cos(b), 0.262 * math.sin(b), 0.050)))
    parts.add(lathe([(0.088, 0.080), (0.094, 0.092), (0.080, 0.106), (0.066, 0.108)], 24), 'metal', 'item.L', at=out,
              bevel=0.003)
    parts.add(lathe([(0.064, 0.090), (0.062, 0.112), (0.040, 0.142), (0.002, 0.152)], 20), 'glow', 'item.L', at=out)
    parts.add(tube([(0, 0.11, -0.01), (0, 0.10, -0.05), (0, -0.10, -0.05), (0, -0.11, -0.01)], 0.014, 8), 'stone2',
              'item.L', at=out @ Matrix.Rotation(math.radians(90), 4, 'Z'))
