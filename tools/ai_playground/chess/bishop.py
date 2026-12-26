"""The bishop: a mage under a split mitre, a gown that hides that there is nothing under it, a crosier with a crystal."""
import math

from mathutils import Matrix, Vector

from armour import fist, gem
from human import Human
from kit import (ball, chain, lathe, loft, place, rings, round_plate, shell, slab, spread, toward, tube)
from robes import bones, gown, hem, weights

BODY = Human(hip=1.02, hip_x=0.10, knee=0.56, ankle=0.12, waist=1.16, chest=1.34, neck=1.62, head=1.70, top=2.30,
             shoulder_x=0.225, shoulder=1.52, elbow=1.24, wrist=0.95, fist=0.08,
             extra=bones(1.10, 0.58, 0.04, 0.20, 0.30, 0.42) + [
                 ('stole1', (0, -0.20, 1.28), (0, -0.24, 0.92), 'waist'), ('stole2', (0, -0.24, 0.92), (0, -0.33, 0.52), 'stole1')])


def model(parts):
    m = BODY.m
    drape = weights(1.12, 0.58, 0.04)
    skin, foot = gown([(0.440, 0.045), (0.385, 0.22), (0.320, 0.50), (0.255, 0.82), (0.205, 1.08), (0.170, 1.20)], 9, 0.075, 0.92)
    parts.add(skin, 'stone', drape, smooth=60)
    parts.add(hem(foot, 0.020), 'metal', drape)
    under, low = gown([(0.350, 0.02), (0.30, 0.25), (0.22, 0.60)], 7, 0.05, 0.92, 28)
    parts.add(under, 'cloth', drape, smooth=60)
    parts.add(loft([(0, 0, 1.12, 0.175, 0.145), (0, 0, 1.24, 0.165, 0.135), (0, -0.005, 1.40, 0.205, 0.160),
                    (0, 0, 1.54, 0.195, 0.145), (0, 0, 1.62, 0.090, 0.085)], 18, 2.2), 'stone2',
              lambda p: {'waist': 1 - (t := min(1, max(0, (p.z - 1.22) / 0.14))), 'chest': t})
    parts.add(lathe([(0.190, 1.105), (0.202, 1.115), (0.202, 1.160), (0.188, 1.172)], 20, squash=0.84), 'metal', 'hips',
              bevel=0.004)
    gem(parts, (0, -0.172, 1.138), 0.026, 'hips')

    # the mantle over its shoulders, in two tiers, hemmed
    for r, z0, z1, mat in ((0.385, 1.28, 1.575, 'stone'), (0.300, 1.41, 1.61, 'cloth')):
        def cape(u, v, r=r, z0=z0, z1=z1):
            t = (z1 - v) / (z1 - z0)
            a = math.radians(u)
            k = 0.105 + (r - 0.105) * math.sin(t * math.pi / 2) ** 0.62 * (1 + 0.03 * math.cos(6 * a) * t)
            return Vector((k * math.cos(a), 0.80 * k * math.sin(a), v + 0.05 * (t ** 2) * math.sin(a) ** 2))
        hung = lambda p: {'chest': 1 - 0.35 * min(1, max(0, abs(p.x) - 0.20) / 0.12),
                          'clav.L' if p.x > 0 else 'clav.R': 0.35 * min(1, max(0, abs(p.x) - 0.20) / 0.12)}
        parts.add(shell(cape, spread(-84, 264, 31), spread(z0, z1, 6), -0.014), mat, hung, smooth=50)
        parts.add(tube([cape(u, z0) for u in spread(-84, 264, 31)], 0.011, 5), 'metal', hung)
    gem(parts, (0, -0.150, 1.535), 0.034, 'chest', (0, -1, 0.35))
    # the stole down its front, a cross on each end
    fall = chain(('stole1', 'stole2'), (1.10, 0.75))
    for s in (-1, 1):
        def band(u, v, s=s):
            t = (1.50 - v) / 0.98
            return Vector((s * (0.075 + 0.02 * t) + u, -0.165 - 0.225 * t ** 1.15 - 0.02 * math.sin(math.pi * t), v))
        parts.add(shell(band, spread(-0.042, 0.042, 4), spread(0.52, 1.50, 10), -0.012), 'cloth', fall)
        parts.add(tube([band(u, 0.52) for u in (-0.042, 0, 0.042)], 0.010, 5), 'metal', fall)
        at = band(0, 0.63) + Vector((0, -0.012, 0))
        for w, h in ((0.014, 0.075), (0.055, 0.018)):
            parts.add(slab([(-w / 2, -h / 2), (w / 2, -h / 2), (w / 2, h / 2), (-w / 2, h / 2)], 0.012), 'metal', fall,
                      at=place(tuple(at), (-13, 0, 0)))

    # the head: a mask of light in a hood, the mitre split down the middle
    parts.add(ball(0.098, 0.105, 0.130, 14, 10), 'glow', 'head', at=place((0, 0.004, 1.795)))
    for a0, a1 in ((-74, 90), (90, 254)):
        parts.add(round_plate(0.128, 0.138, 1.665, 1.935, a0, a1, 0.018, bulge=0.10, n=11, m=6), 'stone2', 'head', bevel=0.004)
    parts.add(slab([(-0.030, 1.69), (0.030, 1.69), (0.052, 1.775), (0.034, 1.79), (0, 1.772), (-0.034, 1.79), (-0.052, 1.775)], 0.016),
              'stone', 'head', at=place((0, -0.128, 0)), bevel=0.004)
    parts.add(lathe([(0.140, 1.905), (0.156, 1.915), (0.156, 1.965), (0.142, 1.975)], 20, squash=1.06), 'metal', 'head',
              bevel=0.004)
    for s in (-1, 1):
        def horn(u, v, s=s):
            t = (v - 1.95) / 0.40
            a = math.radians(u)
            wide = 0.146 * (1 + 0.16 * math.sin(math.pi * min(1, t * 1.3))) * (1 - t ** 2.6) + 0.004
            return Vector((wide * math.cos(a), s * (0.012 + (0.150 * (1 - t ** 1.7)) * math.sin(a)) + s * 0.028 * t, v))
        parts.add(shell(horn, spread(0, 180, 11), spread(1.95, 2.345, 8), s * 0.016), 'stone', 'head', bevel=0.004)
        ridge = [horn(90, z) + Vector((0, s * 0.004, 0)) for z in spread(1.965, 2.33, 7)]
        parts.add(tube(ridge, 0.010, 5), 'metal', 'head')
        edge = [horn(u, z) for u, zs in ((0, spread(1.965, 2.34, 6)), (180, list(reversed(spread(1.965, 2.34, 6))))) for z in zs]
        parts.add(tube(edge, 0.009, 5), 'metal', 'head')
    parts.add(slab([(-0.10, 1.97), (0.10, 1.97), (0.075, 2.17), (0, 2.27), (-0.075, 2.17)], 0.016), 'glow', 'head')
    parts.add(ball(0.030, n=12, m=8), 'metal', 'head', at=place((0, 0, 2.372)))
    for s in (-1, 1):
        lappet = lambda u, v, s=s: Vector((s * 0.055 + u, 0.145 + 0.10 * ((1.93 - v) / 0.42) ** 1.4, v))
        parts.add(shell(lappet, spread(-0.025, 0.025, 3), spread(1.52, 1.93, 6), 0.010), 'cloth', 'head')

    # sleeves like bells
    x, top, elbow, wrist = m['shoulder_x'], m['shoulder'], m['elbow'], m['wrist']
    parts.add(loft([(x, 0, elbow - 0.02, 0.075, 0.078), (x, 0, elbow + 0.12, 0.085, 0.085), (x - 0.03, 0, top - 0.02, 0.070, 0.075)],
                   14), 'stone', 'uarm.L', mirror=True)
    parts.add(loft([(x, 0.05, wrist - 0.055, 0.115, 0.165), (x, 0.03, wrist + 0.05, 0.100, 0.130), (x, 0.01, elbow - 0.08, 0.082, 0.090),
                    (x, 0, elbow + 0.05, 0.070, 0.072)], 16), 'stone', 'farm.L', mirror=True, smooth=50)
    parts.add(tube([(x + 0.115 * math.cos(a), 0.05 + 0.165 * math.sin(a), wrist - 0.055) for a in
                    [2 * math.pi * i / 18 for i in range(19)]], 0.012, 5), 'metal', 'farm.L', mirror=True)
    parts.add(loft([(x, 0.03, wrist - 0.05, 0.088, 0.125), (x, 0.02, wrist + 0.06, 0.07, 0.09)], 14), 'cloth', 'farm.L', mirror=True)
    fist(parts, (x, 0, wrist - m['fist']), 0.88, material='stone2')
    crosier(parts, m)


def crosier(parts, m):
    """In the right fist, running forward like the pawn's spear: the crook 1.25 before the grip."""
    x, z = -m['shoulder_x'], m['wrist'] - m['fist']
    turn = Matrix.Translation((x, 0, z)) @ Matrix.Rotation(math.radians(90), 4, 'X')
    parts.add(tube([(0, 0, -1.0), (0, 0, 0), (0, 0, 0.78)], [0.016, 0.018, 0.018], 8), 'stone2', 'item.R', at=turn)
    for h in (-0.98, -0.12, 0.12, 0.62, 0.78):
        parts.add(lathe([(0.018, h - 0.02), (0.028, h - 0.010), (0.028, h + 0.010), (0.018, h + 0.02)], 10), 'metal', 'item.R',
                  at=turn)
    curl = []
    for i in range(27):
        t = i / 26
        a = math.radians(-180 + 560 * t)
        r = 0.150 * (1 - 0.62 * t)
        curl.append(Vector((0.0 + (-0.150 + 0.150) + r * math.cos(a) + 0.150, 0, 1.00 + r * math.sin(a))))
    stem = [Vector((0, 0, 0.78)), Vector((0, 0, 0.90))]
    parts.add(tube(stem + curl, [0.020] * 2 + spread(0.022, 0.010, 27), 7), 'metal', 'item.R', at=turn)
    for i in range(1, 7):
        p, a = curl[i * 2 + 1], math.radians(-180 + 560 * (i * 2 + 1) / 26)
        out = Vector((math.cos(a), 0, math.sin(a)))
        parts.add(lathe([(0.012, 0), (0.014, 0.012), (0.002, 0.042)], 6), 'metal', 'item.R', at=turn @ toward(p + out * 0.014, p + out))
    parts.add(rings([[Vector((0.150 + 0.050 * k * math.cos(a), 0.050 * k * math.sin(a), 1.0 + h)) for a in
                      [2 * math.pi * i / 6 for i in range(6)]] for k, h in ((0.05, -0.095), (1, -0.02), (1, 0.025), (0.05, 0.105))]),
              'glow', 'item.R', at=turn, smooth=10)
