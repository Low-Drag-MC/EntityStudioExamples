"""blender -b --factory-startup --python tackle.py -- <assets folder>: the rod in its pieces, what hangs from it, the message, and the lanterns.

Each is built about the origin its prefab gives it: a rod points along -Y. LOOK and ONLY as for the fish."""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from mathutils import Matrix, Vector

import atlas
import kit
import pier
from boat import _In
from kit import ball, box, dye, lathe, place, put, ring_of, rings, tube
from pier import rope
from shapes import TAU, facing, smooth_line

dye('cane', (0.52, 0.315, 0.110), vein=(0.30, 0.150, 0.042), edge=(0.72, 0.54, 0.28), dirt=(0.12, 0.060, 0.020), rough=0.26, scale=9.0, kind='wood', bump=0.12, wear=0.3)
dye('knot', (0.24, 0.115, 0.036), edge=(0.55, 0.36, 0.16), rough=0.3, scale=6.0)
dye('silk', (0.44, 0.030, 0.026), vein=(0.26, 0.016, 0.016), edge=(0.75, 0.25, 0.18), rough=0.35, scale=12, bump=0.5)
dye('grip', (0.52, 0.335, 0.180), vein=(0.26, 0.145, 0.066), edge=(0.70, 0.52, 0.33), rough=0.86, scale=9.0, kind='skin', spotted=0.7, spots=60, bump=0.4)
dye('steel', (0.50, 0.52, 0.54), edge=(0.85, 0.87, 0.88), dirt=(0.12, 0.11, 0.10), rough=0.20, metal=0.95, scale=5.0, bump=0.05)
dye('hook', (0.20, 0.20, 0.22), edge=(0.65, 0.65, 0.68), rough=0.25, metal=0.95, scale=5.0)
dye('silver', (0.72, 0.74, 0.76), edge=(0.95, 0.96, 0.97), dirt=(0.10, 0.09, 0.09), rough=0.10, metal=1.0, scale=6.0, bump=0.02)
dye('bead', (0.28, 0.88, 1.0), vein=(0.1, 0.5, 0.8), kind='glow', glow=0.85, rough=0.05)
dye('crust', (0.46, 0.225, 0.075), vein=(0.30, 0.120, 0.034), edge=(0.70, 0.46, 0.22), rough=0.92, scale=9.0, bump=0.8, kind='skin', spotted=0.4, spots=40)
dye('crumb', (0.76, 0.60, 0.36), vein=(0.52, 0.36, 0.18), dirt=(0.36, 0.22, 0.10), rough=0.95, scale=14.0, bump=1.0, kind='skin', spotted=0.7, spots=60)
dye('tip', (1.0, 0.72, 0.25), kind='glow', glow=0.95, rough=0.1)
dye('red_l', (0.52, 0.040, 0.026), vein=(0.40, 0.03, 0.02), edge=(0.80, 0.45, 0.35), rough=0.16, scale=8.0, bump=0.03)
dye('white_l', (0.80, 0.76, 0.66), vein=(0.70, 0.64, 0.52), edge=(0.5, 0.42, 0.3), rough=0.16, scale=8.0, bump=0.03)
dye('scroll', (0.74, 0.63, 0.42), vein=(0.58, 0.46, 0.27), edge=(0.50, 0.36, 0.18), dirt=(0.28, 0.18, 0.08), rough=0.94, scale=4.0, bump=0.3)
dye('wax_', (0.42, 0.018, 0.022), edge=(0.75, 0.15, 0.12), rough=0.22, scale=6.0)
dye('thread', (0.82, 0.88, 0.92), kind='glow', glow=0.10, rough=0.5)
dye('pane', (1.0, 0.56, 0.17), kind='glow', glow=0.80, rough=0.1)
dye('flame', (1.0, 0.86, 0.52), kind='glow', glow=1.0, rough=0.1)

PIECE = 0.18
WIDE = lambda i: 0.0150 - 0.0014 * i


def rod(p):
    out = lambda y: Vector((0, -y, 0))
    for i in range(8):
        q = _In(p, f'rod_{i}')
        r0, r1 = WIDE(i), WIDE(i + 1)
        q.add(tube([out(-0.002), out(0.05), out(0.12), out(PIECE + 0.003)], [r0, r0 * 0.99, (r0 + r1) / 2, r1 * 1.01], 8), 'cane', None, smooth=70)
        # a joint of the bamboo, silk wound round it, and a ring for the line
        for at in ((0.066, 0.140) if i < 5 else (0.10,)):
            r = r0 + (r1 - r0) * at / PIECE
            q.add(tube([out(at - 0.005), out(at - 0.001), out(at + 0.001), out(at + 0.005)], [r * 1.02, r * 1.16, r * 1.16, r * 1.02], 8), 'knot', None, smooth=60)
        if i:
            r = r1 * 1.1
            q.add(tube([out(PIECE - 0.030), out(PIECE - 0.028), out(PIECE - 0.004), out(PIECE - 0.002)], [r * 0.95, r * 1.18, r * 1.18, r * 0.95], 8), 'silk', None, smooth=60)
            big = 0.0135 - 0.0009 * i
            c = out(PIECE - 0.016) + Vector((0, 0, -r - big))
            q.add(ring_of([c + Vector((big * math.cos(TAU * k / 12), 0, big * math.sin(TAU * k / 12))) for k in range(12)], 0.0022, 5), 'brass', None, smooth=80)
            for s in (-1, 1):
                q.add(tube([c + Vector((0, 0, big)) + out(0.0), out(PIECE - 0.016 + 0.012 * s) + Vector((0, 0, -r))], 0.0016, 4), 'brass', None)
    # what the hand holds
    q = _In(p, 'handle')
    line = [(-0.035, 0.0165), (0.0, 0.0185), (0.05, 0.0185), (0.10, 0.0165), (0.15, 0.0180), (0.205, 0.0185), (0.215, 0.0165)]
    q.add(tube([out(-y) for y, _ in line], [r for _, r in line], 12), 'grip', None, smooth=60)
    for y in (-0.040, 0.215):
        q.add(tube([out(-y + 0.006), out(-y + 0.004), out(-y - 0.004), out(-y - 0.006)], [0.0165, 0.0190, 0.0190, 0.0165], 14), 'brass', None, smooth=50)
    q.add(tube([out(-0.218), out(-0.236), out(-0.243), out(-0.246)], [0.0165, 0.0175, 0.0140, 0.001], 14), 'leather', None, smooth=60)
    q.add(put(box(0.012, 0.085, 0.006), (0, 0.020, -0.0235)), 'brass', None, bevel=0.002)
    q.add(put(box(0.010, 0.030, 0.024), (0, 0.020, -0.046)), 'brass', None, bevel=0.002)
    # the reel, about its axle along X
    q = _In(p, 'reel')
    m = Matrix.Rotation(math.radians(90), 4, 'Y')
    for s in (-1, 1):
        q.add(lathe([(0.044, 0.0185), (0.0465, 0.0200), (0.0465, 0.0235), (0.044, 0.0250), (0.030, 0.0250), (0.026, 0.0235), (0.014, 0.0240), (0.011, 0.0280), (0.001, 0.0285)], 26), 'brass', None, smooth=35, at=m @ Matrix.Scale(s, 4, (0, 0, 1)))
        for k in range(8):
            a = TAU * k / 8
            q.add(lathe([(0.0055, 0.0240), (0.0045, 0.0256), (0.001, 0.0257)], 7), 'tar', None, at=m @ Matrix.Scale(s, 4, (0, 0, 1)) @ Matrix.Translation((0.0365 * math.cos(a), 0.0365 * math.sin(a), 0)))
    q.add(lathe([(0.0375, -0.0186), (0.0375, 0.0186)], 22), 'cord', None, smooth=60, at=m)
    for k in range(7):
        x = -0.016 + 0.032 * k / 6
        q.add(ring_of([Vector((x, 0.0375 * math.cos(TAU * i / 22), 0.0375 * math.sin(TAU * i / 22))) for i in range(22)], 0.0026, 5), 'cord', None, smooth=80)
    for k in range(4):
        a = TAU * k / 4 + 0.4
        q.add(put(tube([(-0.022, 0, 0), (0.022, 0, 0)], 0.0028, 6), (0, 0.043 * math.cos(a), 0.043 * math.sin(a))), 'steel', None)
    # its crank is on the left, where the other hand is
    c = Vector((0.0285, 0, 0))
    q.add(tube(smooth_line([c, c + Vector((0.006, 0, 0.016)), c + Vector((0.007, 0, 0.034)), c + Vector((0.007, 0, 0.044))], 3), 0.0042, 7), 'steel', None, smooth=70)
    q.add(put(lathe([(0.0050, 0), (0.0085, 0.006), (0.0098, 0.018), (0.0075, 0.028), (0.001, 0.031)], 12), c + Vector((0.006, 0, 0.044)), (0, 90, 0)), 'red_l', None, smooth=70)


def small(p):
    # the float
    q = _In(p, 'cork')
    q.add(lathe([(0.001, -0.062), (0.030, -0.052), (0.058, -0.025), (0.073, 0.012), (0.0745, 0.028)], 20), 'white_l', None, smooth=80)
    q.add(lathe([(0.0745, 0.028), (0.073, 0.045), (0.056, 0.082), (0.026, 0.108), (0.012, 0.114), (0.001, 0.115)], 20), 'red_l', None, smooth=80)
    q.add(lathe([(0.0752, 0.021), (0.0765, 0.024), (0.0765, 0.032), (0.0752, 0.035)], 20), 'brass', None, smooth=60)
    q.add(tube([(0, 0, -0.100), (0, 0, 0.215)], 0.0065, 7), 'cane', None, smooth=80)
    q.add(ring_of([(0.011 * math.cos(TAU * i / 10), 0, -0.108 + 0.011 * math.sin(TAU * i / 10)) for i in range(10)], 0.0025, 5), 'brass', None, smooth=80)
    q.add(put(ball(0.021, n=14, m=9), (0, 0, 0.228)), 'tip', None, smooth=180)
    for k in range(4):
        a = TAU * k / 4
        q.add(tube([(0.0065 * math.cos(a), 0.0065 * math.sin(a), 0.200), (0.0225 * math.cos(a), 0.0225 * math.sin(a), 0.226), (0.003 * math.cos(a), 0.003 * math.sin(a), 0.251)], 0.0018, 4), 'brass', None)

    def hook(q, top, size=1.0):
        line = [Vector((0, 0, 0)), Vector((0, 0.002, -0.045)), Vector((0, 0.010, -0.068)), Vector((0, 0.026, -0.076)), Vector((0, 0.041, -0.064)), Vector((0, 0.044, -0.046))]
        line = [Vector((0, 0, top)) + v * size for v in smooth_line(line, 4)]
        q.add(tube(line, [0.0036 * size] * (len(line) - 3) + [0.0030 * size, 0.0020 * size, 0.0004], 6), 'hook', None, smooth=80)
        q.add(tube([line[-3], line[-3] + Vector((0, -0.010, -0.012)) * size], [0.0022 * size, 0.0004], 4), 'hook', None)
        q.add(ring_of([Vector((0.006 * math.cos(TAU * i / 8), 0, top + 0.005 + 0.006 * math.sin(TAU * i / 8))) for i in range(8)], 0.0018, 4), 'hook', None, smooth=80)

    # a bead that has light in it, in a cage of wire
    q = _In(p, 'bead')
    q.add(put(ball(0.046, n=20, m=12), (0, 0, -0.050)), 'bead', None, smooth=180)
    for k in range(3):
        a = math.pi * k / 3
        q.add(ring_of([Vector((0.0485 * math.cos(a) * math.cos(t), 0.0485 * math.sin(a) * math.cos(t), -0.050 + 0.0485 * math.sin(t))) for t in [TAU * i / 20 for i in range(20)]], 0.0022, 4), 'brass', None, smooth=80)
    for z in (0.000, -0.100):
        q.add(lathe([(0.014, z - 0.004), (0.016, z), (0.013, z + 0.005), (0.001, z + 0.006)], 12), 'brass', None, smooth=50)
    hook(q, -0.108, 0.85)
    # the bowl of a teaspoon
    q = _In(p, 'spoon')
    rows = []
    for t in np.linspace(0, 1, 11):
        half = 0.040 * math.sin(math.pi * min(1, 0.06 + 0.92 * t) ** 0.8) ** 0.75
        z = -0.020 - 0.118 * t
        deep = 0.020 * math.sin(math.pi * t) ** 0.8
        front = [Vector((half * u, -deep * (1 - u * u) + 0.002, z)) for u in np.linspace(-1, 1, 9)]
        rows.append(front + [v + Vector((0, 0.0028, 0)) for v in front[::-1]])
    q.add(rings(rows), 'silver', None, smooth=70)
    q.add(tube([(0, 0.002, -0.022), (0, 0.001, -0.005), (0, 0.001, 0.014)], [0.0085, 0.0048, 0.0060], 8, flat=0.5), 'silver', None, smooth=70)
    q.add(ring_of([Vector((0.008 * math.cos(TAU * i / 10), 0.001, 0.021 + 0.008 * math.sin(TAU * i / 10))) for i in range(10)], 0.0019, 5), 'steel', None, smooth=80)
    q.add(tube([(0, 0.004, -0.134), (0, 0.004, -0.146)], 0.0040, 6), 'red_l', None)
    for k in range(7):
        a = TAU * k / 7
        q.add(tube([(0, 0.004, -0.144), (0.010 * math.cos(a), 0.004 + 0.010 * math.sin(a), -0.166), (0.013 * math.cos(a), 0.004 + 0.013 * math.sin(a), -0.190)], [0.003, 0.0024, 0.0008], 4), 'silk', None)
    hook(q, -0.140, 0.8)
    # a crust of bread
    q = _In(p, 'crumb')
    bm = ball(0.052, 0.040, 0.044, 16, 11)
    for v in bm.verts:
        n = kit.noise.noise(v.co * 34)
        v.co *= 1 + 0.24 * n
        v.co.y = max(v.co.y, -0.022 + 0.005 * n)
    q.add(put(bm, (0, 0, -0.052), (0, 0, 25)), 'crust', None, smooth=50)
    q.add(put(rings([[Vector((0.044 * (1 + 0.10 * math.sin(3 * t + 1) + 0.06 * math.sin(7 * t)) * math.cos(t), y, 0.037 * (1 + 0.10 * math.sin(3 * t + 1) + 0.06 * math.sin(7 * t)) * math.sin(t))) for t in [TAU * k / 22 for k in range(22)]] for y in (-0.030, -0.012)]), (0, 0, -0.052), (0, 0, 25)), 'crumb', None, smooth=40)
    q.add(ring_of([Vector((0.053 * math.cos(TAU * i / 20), 0.004 + 0.043 * math.sin(TAU * i / 20), -0.050 + 0.006 * math.sin(TAU * i / 7))) for i in range(20)], 0.0026, 5), 'cord', None, smooth=80)
    q.add(ring_of([Vector((0.006 * math.sin(TAU * i / 20), 0.044 * math.cos(TAU * i / 20) + 0.004, -0.052 + 0.049 * math.sin(TAU * i / 20))) for i in range(20)], 0.0026, 5), 'cord', None, smooth=80)
    hook(q, -0.092, 0.9)
    # one block of line, along -Y, a block across too: it is drawn much thinner
    _In(p, 'thread').add(tube([(0, 0, 0), (0, -1, 0)], 0.5, 6), 'thread', None, smooth=80)


def message(p):
    """The letter that was in the bottle: rolled up, tied with ribbon, sealed."""
    q = _In(p, 'message')
    n, turns = 40, 2.6
    rows = []
    for x, more in ((-0.31, 0.0), (-0.305, 0.002), (0.305, 0.002), (0.31, 0.0)):
        outer, inner = [], []
        for k in range(n + 1):
            t = k / n
            a = TAU * turns * t
            r = 0.030 + 0.046 * t
            outer.append(Vector((x + 0.012 * math.sin(5 * t), (r + more) * math.cos(a), (r + more) * math.sin(a))))
            inner.append(Vector((x + 0.012 * math.sin(5 * t), (r - 0.0035) * math.cos(a), (r - 0.0035) * math.sin(a))))
        rows.append(outer + inner[::-1])
    q.add(rings(rows, caps=False), 'scroll', None, smooth=50)
    for x in (-0.035, 0.035):
        q.add(ring_of([Vector((x, 0.0795 * math.cos(TAU * i / 24), 0.0795 * math.sin(TAU * i / 24))) for i in range(24)], 0.010, 6, 0.35), 'silk', None, smooth=80)
    m = facing(Vector((0, -0.020, 0.0775)), (0, -0.25, 1))
    q.add(lathe([(0.036, 0), (0.038, 0.006), (0.034, 0.012), (0.026, 0.0105), (0.024, 0.0075), (0.001, 0.0075)], 18, wave=lambda t: 1 + 0.06 * math.sin(3 * t) + 0.05 * math.sin(5 * t + 1)), 'wax_', None, smooth=50, at=m)
    # a boat on the seal
    q.add(kit.moved(kit.slab([(-0.014, 0.0), (-0.008, -0.007), (0.008, -0.007), (0.014, 0.0)], 0.004), m @ Matrix.Translation((0, 0, 0.0085)) @ Matrix.Rotation(math.radians(-90), 4, 'X')), 'wax_', None)
    q.add(kit.moved(kit.slab([(0.0, 0.002), (0.009, 0.002), (0.0, 0.015)], 0.004), m @ Matrix.Translation((0, 0, 0.0085)) @ Matrix.Rotation(math.radians(-90), 4, 'X')), 'wax_', None)
    for s in (-1, 1):
        q.add(tube(smooth_line([Vector((0.01 * s, -0.06, 0.055)), Vector((0.05 * s, -0.10, 0.02)), Vector((0.075 * s, -0.10, -0.06)), Vector((0.06 * s, -0.115, -0.11))], 4), 0.010, 5, flat=0.25), 'silk', None, smooth=80)


def lantern(p):
    """A ship's lantern about its flame: what it is of, and what shines in it. It hangs 0.235 over that."""
    q = _In(p, 'lantern')
    q.add(lathe([(0.001, -0.150), (0.085, -0.150), (0.098, -0.142), (0.098, -0.120), (0.080, -0.110), (0.072, -0.095), (0.001, -0.094)], 20), 'brass', None, smooth=40)
    q.add(lathe([(0.072, 0.100), (0.092, 0.104), (0.096, 0.112), (0.080, 0.128), (0.050, 0.150), (0.044, 0.158), (0.044, 0.176), (0.058, 0.180), (0.050, 0.192), (0.018, 0.202), (0.001, 0.203)], 20), 'brass', None, smooth=40)
    for k in range(6):
        a = TAU * k / 6
        x, y = 0.086 * math.cos(a), 0.086 * math.sin(a)
        q.add(tube([(x, y, -0.118), (x * 1.05, y * 1.05, -0.01), (x, y, 0.110)], 0.0050, 5), 'brass', None, smooth=60)
    for z in (-0.045, 0.045):
        q.add(ring_of([(0.0905 * math.cos(TAU * i / 24), 0.0905 * math.sin(TAU * i / 24), z) for i in range(24)], 0.0042, 5), 'brass', None, smooth=70)
    q.add(ring_of([(0.026 * math.cos(TAU * i / 14), 0, 0.216 + 0.022 * math.sin(TAU * i / 14)) for i in range(14)], 0.0050, 5), 'iron', None, smooth=70)
    q.add(tube(smooth_line([Vector((-0.098, 0, 0.06)), Vector((-0.115, 0, 0.13)), Vector((-0.06, 0, 0.205)), Vector((0.0, 0, 0.222)), Vector((0.06, 0, 0.205)), Vector((0.115, 0, 0.13)), Vector((0.098, 0, 0.06))], 4), 0.0040, 5), 'iron', None, smooth=70)
    q = _In(p, 'light')
    q.add(lathe([(0.062, -0.095), (0.074, -0.05), (0.078, 0.0), (0.074, 0.05), (0.064, 0.100)], 20), 'pane', None, smooth=80)
    q.add(lathe([(0.001, -0.070), (0.020, -0.055), (0.030, -0.030), (0.024, 0.005), (0.010, 0.040), (0.001, 0.062)], 12), 'flame', None, smooth=80)


def model(p):
    rod(p)
    small(p)
    message(p)
    lantern(p)


APART = {f'rod_{i}': Vector((0.09 * i, 0, 0)) for i in range(8)}
APART |= {'handle': Vector((-0.12, 0, 0)), 'reel': Vector((-0.28, 0.1, 0)), 'cork': Vector((-0.55, 0, 0)), 'bead': Vector((-0.80, 0, 0)), 'spoon': Vector((-1.0, 0, 0)), 'crumb': Vector((-1.2, 0, 0)),
          'message': Vector((-0.1, 0.65, 0)), 'lantern': Vector((-0.75, 0.65, 0)), 'light': Vector((-1.15, 0.65, 0)), 'thread': Vector((3, 3, 0))}


def views(folder, mark, mesh):
    atlas.shots(folder, mark, 'tackle', (('rod', (0.35, -1.2, 0.8), (0.28, -0.05, 0), 45), ('reel', (-0.05, -0.42, 0.22), (-0.24, 0.07, 0), 50), ('lures', (-0.86, -0.75, 0.10), (-0.88, 0, -0.03), 38), ('big', (-0.55, -0.35, 0.40), (-0.55, 0.65, 0), 36)),
                light=0.35)


if __name__ == '__main__':
    atlas.run(lambda assets: atlas.build('tackle', model, assets, 26000, 1024, 0.12, APART, views, finer={'thread': 0.02, 'pane': 0.4}, margin=0.003))
