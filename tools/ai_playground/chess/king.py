"""The king: the heaviest armour on the board, a crown with a cross, a beard of carved stone, a sword as tall as a pawn."""
import math

from mathutils import Matrix, Vector

from armour import arm, gem, leg, pauldron, skirt_plates
from human import Human
from kit import (ball, chain, lathe, loft, place, rings, round_plate, shell, slab, spread, toward, tube)
from robes import sheet

BODY = Human(hip=1.16, hip_x=0.18, knee=0.62, ankle=0.13, waist=1.34, chest=1.56, neck=1.94, head=2.03, top=2.52,
             shoulder_x=0.40, shoulder=1.86, elbow=1.45, wrist=1.10, fist=0.11, clav=0.14, extra=(
                 ('tab1', (0, -0.23, 1.20), (0, -0.25, 0.92), 'hips'), ('tab2', (0, -0.25, 0.92), (0, -0.27, 0.58), 'tab1'),
                 ('cape1', (0, 0.24, 1.86), (0, 0.33, 1.38), 'chest'), ('cape2', (0, 0.33, 1.38), (0, 0.42, 0.88), 'cape1'),
                 ('cape3', (0, 0.42, 0.88), (0, 0.52, 0.36), 'cape2')))


def model(parts):
    m = BODY.m
    parts.add(loft([(0, 0, 1.10, 0.215, 0.170), (0, 0, 1.24, 0.225, 0.175), (0, 0, 1.38, 0.205, 0.160), (0, 0, 1.50, 0.22, 0.168)],
                   18, 2.3), 'stone2', lambda p: {'hips': 1 - (t := min(1, max(0, (p.z - 1.24) / 0.14))), 'waist': t})
    keel = lambda a: 1.0 + 0.08 * max(0.0, math.cos(a + math.pi / 2)) ** 10
    parts.add(loft([(0, 0, 1.41, 0.222, 0.172), (0, -0.006, 1.44, 0.250, 0.195), (0, -0.016, 1.62, 0.310, 0.240),
                    (0, -0.010, 1.80, 0.330, 0.228), (0, 0, 1.90, 0.245, 0.175), (0, 0, 1.94, 0.140, 0.130)], 24, 2.4, keel), 'stone', 'chest',
              bevel=0.008)
    for s in (-1, 1):
        parts.add(round_plate(0.262, 0.206, 1.355, 1.475, -90 + s * 4 if s > 0 else -178, -2 if s > 0 else -94, 0.020, lean=0.12, n=8, m=3),
                  'stone', 'waist', bevel=0.004)
        # a lion's paw of trim over each breast
        parts.add(tube([(s * 0.035, -0.258, 1.50), (s * 0.12, -0.268, 1.60), (s * 0.225, -0.215, 1.70), (s * 0.275, -0.12, 1.79)],
                       [0.010, 0.016, 0.014, 0.008], 6), 'metal', 'chest')
    parts.add(lathe([(0.255, 1.425), (0.268, 1.437), (0.268, 1.458), (0.255, 1.47)], 24, squash=0.79), 'metal', 'chest', bevel=0.003)
    gem(parts, (0, -0.286, 1.665), 0.050, 'chest', (0, -1, 0.08))
    parts.add(lathe([(0.150, 1.905), (0.178, 1.92), (0.182, 1.985), (0.160, 2.00)], 20, squash=0.95), 'metal', 'chest', bevel=0.005)
    parts.add(lathe([(0.085, 1.90), (0.085, 2.06)], 12), 'stone2', 'neck')

    skirt_plates(parts, 1.245, 0.262, 0.212, 0.30, 7, flare=0.34, gap=1.5, thick=0.024)
    skirt_plates(parts, 1.255, 0.268, 0.220, 0.15, 7, flare=0.30, gap=1.5, thick=0.022, start=-90 + 180 / 7)
    parts.add(ball(0.052, 0.03, 0.052, 12, 8), 'metal', 'hips', at=place((0, -0.232, 1.245)))
    fall = chain(('tab1', 'tab2'), (1.04, 0.80))
    cloth = lambda u, v: Vector((u * (1 + 0.25 * (1.22 - v) / 0.66), -0.262 - 0.075 * (1.22 - v) / 0.66 - 0.010 * math.sin(u * 40) * (1.22 - v), v - 0.075 * max(0, (0.72 - v) / 0.16) * (1 - abs(u) / 0.13)))
    parts.add(shell(cloth, spread(-0.13, 0.13, 9), spread(0.56, 1.22, 9), -0.014), 'cloth', fall)
    parts.add(tube([cloth(u, 0.56) for u in spread(-0.13, 0.13, 7)], 0.012, 5), 'metal', fall)
    at = cloth(0, 0.86) + Vector((0, -0.012, 0))
    for w, h in ((0.022, 0.15), (0.095, 0.022), (0.055, 0.018)):
        parts.add(slab([(-w / 2, -h / 2), (w / 2, -h / 2), (w / 2, h / 2), (-w / 2, h / 2)], 0.014), 'metal', fall,
                  at=place((at.x, at.y, at.z + (0.028 if w > 0.03 else 0) - (0.06 if w == 0.055 else 0)), (-6, 0, 0)))

    # the head: brow, cheeks, light between them, the beard, the crown
    parts.add(ball(0.112, 0.125, 0.140, 14, 10), 'glow', 'head', at=place((0, 0.008, 2.185)))
    parts.add(lathe([(0.142, 2.215), (0.150, 2.225), (0.146, 2.30), (0.10, 2.37), (0.01, 2.385)], 20, squash=1.10), 'stone', 'head', bevel=0.004)
    for a0, a1 in ((-80, 92), (88, 260)):
        parts.add(round_plate(0.140, 0.154, 2.045, 2.190, a0, a1, 0.018, bulge=0.04, lean=0.03, n=11, m=4), 'stone', 'head', bevel=0.005)
    parts.add(round_plate(0.146, 0.160, 2.045, 2.225, 25, 155, 0.018, n=9, m=3), 'stone', 'head', bevel=0.004)
    parts.add(tube([(0, -0.166, 2.235), (0, -0.176, 2.15), (0, -0.160, 2.09)], [0.010, 0.016, 0.010], 6), 'metal', 'head')
    for i, (bx, long, thick) in enumerate(((0.0, 0.27, 0.036), (0.040, 0.235, 0.032), (-0.040, 0.235, 0.032), (0.078, 0.185, 0.028),
                                           (-0.078, 0.185, 0.028), (0.108, 0.125, 0.024), (-0.108, 0.125, 0.024))):
        y = -0.150 + 0.35 * abs(bx) ** 1.2
        parts.add(tube([(bx, y, 2.10), (bx * 1.05, y - 0.040, 2.10 - long * 0.35), (bx * 0.86, y - 0.045, 2.10 - long * 0.72),
                        (bx * 0.60, y - 0.020, 2.10 - long)], [thick * 0.8, thick, thick * 0.8, 0.005], 7), 'stone2', 'head')
    parts.add(lathe([(0.152, 2.235), (0.168, 2.245), (0.176, 2.315), (0.162, 2.32)], 24, squash=1.09), 'metal', 'head', bevel=0.004)
    for i in range(8):
        a = math.radians(-90 + 45 * i)
        foot = Vector((0.166 * math.cos(a), 0.181 * math.sin(a), 2.31))
        out = Vector((math.cos(a), math.sin(a), 0))
        if i % 2 == 0:
            leafs = [(0, 0), (0.034, 0.0), (0.024, 0.045), (0.048, 0.075), (0.020, 0.085), (0, 0.135), (-0.020, 0.085), (-0.048, 0.075), (-0.024, 0.045), (-0.034, 0)]
            parts.add(slab(leafs[1:], 0.018), 'metal', 'head', at=place(tuple(foot), (0, 0, -90 + 45 * i + 90)) , bevel=0.003)
        else:
            parts.add(ball(0.022, n=10, m=6), 'glow', 'head', at=place(tuple(foot + Vector((0, 0, 0.022)))))
        gem(parts, Vector((0.172 * math.cos(a + 0.39), 0.188 * math.sin(a + 0.39), 2.28)), 0.013, 'head', Vector((math.cos(a + 0.39), math.sin(a + 0.39), 0)))
    for a in (0, 90):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        parts.add(tube([(0.166 * math.cos(b) * c, 0.181 * math.cos(b) * s, 2.31 + 0.145 * math.sin(b)) for b in spread(0, math.pi, 11)], 0.013, 6, 3), 'metal', 'head')
    parts.add(ball(0.036, n=12, m=8), 'stone', 'head', at=place((0, 0, 2.485)))
    cross = [(-0.016, 0), (0.016, 0), (0.013, 0.052), (0.058, 0.046), (0.058, 0.086), (0.013, 0.080), (0.018, 0.135), (-0.018, 0.135),
             (-0.013, 0.080), (-0.058, 0.086), (-0.058, 0.046), (-0.013, 0.052)]
    parts.add(slab(cross, 0.024), 'metal', 'head', at=place((0, 0, 2.512)), bevel=0.004)

    arm(parts, m, 1.32)
    pauldron(parts, m, 1.50, lames=3, spike=0.05)
    leg(parts, m, 1.32, boot=0.98)
    # the cape from clasp to clasp
    skin, edge = sheet([(0.185, 1.925, 0.27, 0.02), (0.285, 1.72, 0.36, 0.03), (0.355, 1.30, 0.42, 0.06), (0.44, 0.80, 0.48, 0.07),
                        (0.55, 0.22, 0.54, 0.06)], 0, 11, 0.018)
    fall = chain(('cape1', 'cape2', 'cape3'), (1.62, 1.12, 0.62))
    parts.add(skin, 'cloth', fall, smooth=60)
    parts.add(tube(edge, 0.017, 5), 'metal', fall)
    for s in (-1, 1):
        gem(parts, (s * 0.205, -0.150, 1.885), 0.030, 'chest', (s * 0.4, -1, 0.5))
    fur = [Vector((0.330 * math.cos(math.radians(a)), 0.045 + 0.200 * math.sin(math.radians(a)), 1.925 + 0.012 * (i % 2))) for i, a in enumerate(spread(-8, 188, 19))]
    parts.add(tube(fur, [0.050 + 0.010 * (i % 2) for i in range(19)], 7), 'stone2', 'chest')
    sword(parts, m)


def sword(parts, m):
    """In the right fist, running forward: 1.62 of blade before the grip."""
    x, z = -m['shoulder_x'], m['wrist'] - m['fist']
    turn = Matrix.Translation((x, 0, z)) @ Matrix.Rotation(math.radians(90), 4, 'X')
    parts.add(tube([(0, 0, -0.33), (0, 0, 0.12)], 0.021, 8), 'cloth', 'item.R', at=turn)
    for h in (-0.24, -0.14, -0.04, 0.06):
        parts.add(lathe([(0.021, h - 0.012), (0.026, h - 0.005), (0.026, h + 0.005), (0.021, h + 0.012)], 8), 'metal', 'item.R', at=turn)
    parts.add(ball(0.050, 0.030, 0.050, 12, 8), 'metal', 'item.R', at=turn @ place((0, 0, -0.365)))
    parts.add(ball(0.026, 0.036, 0.026, 10, 6), 'glow', 'item.R', at=turn @ place((0, 0, -0.365)))
    parts.add(tube([(-0.235, 0, 0.185), (-0.19, 0, 0.150), (-0.06, 0, 0.130), (0.06, 0, 0.130), (0.19, 0, 0.150), (0.235, 0, 0.185)],
                   [0.012, 0.027, 0.030, 0.030, 0.027, 0.012], 7), 'metal', 'item.R', at=turn)
    loops = []
    for t in spread(0, 1, 9):
        w = 0.072 - 0.020 * t if t < 0.86 else 0.0548 * (1 - (t - 0.86) / 0.14) + 0.001
        h = 0.145 + 1.52 * t
        loops.append([Vector((w, 0, h)), Vector((w * 0.30, 0.016, h)), Vector((-w * 0.30, 0.016, h)), Vector((-w, 0, h)),
                      Vector((-w * 0.30, -0.016, h)), Vector((w * 0.30, -0.016, h))])
    parts.add(rings(loops), 'metal', 'item.R', at=turn, smooth=10)
    parts.add(tube([(0, 0, 0.17), (0, 0, 1.18)], [0.0185, 0.012], 4, 2), 'glow', 'item.R', at=turn)
    parts.add(slab([(-0.045, 0.14), (0.045, 0.14), (0.062, 0.21), (0, 0.32), (-0.062, 0.21)], 0.040), 'metal', 'item.R', at=turn, bevel=0.005)
