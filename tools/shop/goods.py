"""blender -b --factory-startup --python goods.py -- <assets folder> [<preview folder>]: the twelve goods.

Each stands on its own origin, about half a block tall, its best side to -y, and shares one set of pictures with the
others; glass is a slot of its own. flaw0 to flaw3 on each are small sheets laid on its skin: the places where one of a
kind may turn out to be cracked, mouldy or worn through.
"""
import math
import os
import random
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

import kit
from kit import ball, box, dye, lathe, loft, place, rings, shell, slab, spread, toward, tube

rng = random.Random(8)

dye('crust', (0.46, 0.205, 0.055), vein=(0.26, 0.095, 0.022), edge=(0.70, 0.42, 0.17), dirt=(0.14, 0.05, 0.012), rough=0.75, bump=0.5, scale=3.0)
dye('crumb', (0.86, 0.66, 0.38), vein=(0.70, 0.46, 0.20), edge=(0.96, 0.84, 0.62), rough=0.9, bump=0.6, scale=5.0)
dye('linen', (0.80, 0.76, 0.66), vein=(0.62, 0.57, 0.47), edge=(0.95, 0.92, 0.84), rough=0.9, kind='cloth', bump=0.3)
dye('gingham', (0.86, 0.80, 0.72), vein=(0.58, 0.035, 0.035), rough=0.85, kind='stripes', period=0.055, axis='X', bump=0.2)
dye('jam', (0.36, 0.010, 0.022), vein=(0.18, 0.004, 0.010), edge=(0.72, 0.06, 0.06), rough=0.15, bump=0.35, scale=3.0, clear=True)
dye('paper', (0.82, 0.72, 0.52), vein=(0.62, 0.48, 0.28), edge=(0.95, 0.88, 0.72), rough=0.85, scale=2.0)
dye('ink', (0.10, 0.045, 0.030), rough=0.7)
dye('twine', (0.52, 0.36, 0.17), rough=0.9, bump=0.5, scale=6.0)
dye('rind', (0.80, 0.33, 0.045), vein=(0.60, 0.20, 0.02), edge=(0.95, 0.58, 0.20), dirt=(0.30, 0.09, 0.01), rough=0.45, bump=0.2, scale=2.0)
dye('cheese', (0.93, 0.66, 0.20), vein=(0.86, 0.52, 0.11), edge=(1.0, 0.86, 0.48), dirt=(0.52, 0.25, 0.04), rough=0.5, scale=2.0)
dye('hole', (0.66, 0.36, 0.07), rough=0.6, clear=True)
dye('glaze', (0.66, 0.74, 0.74), vein=(0.50, 0.62, 0.66), edge=(0.92, 0.95, 0.94), dirt=(0.20, 0.27, 0.32), rough=0.16, bump=0.04, wear=0.25)
dye('cobalt', (0.025, 0.080, 0.30), edge=(0.12, 0.24, 0.55), rough=0.18, bump=0.04, wear=0.25)
dye('gold', (0.90, 0.60, 0.18), vein=(0.66, 0.38, 0.08), edge=(1.0, 0.86, 0.50), dirt=(0.24, 0.13, 0.03), rough=0.24, metal=1.0, bump=0.05)
dye('iron', (0.12, 0.12, 0.13), edge=(0.42, 0.41, 0.40), dirt=(0.03, 0.028, 0.026), rough=0.42, metal=0.8, bump=0.15)
dye('oak', (0.40, 0.205, 0.085), vein=(0.21, 0.095, 0.035), edge=(0.66, 0.42, 0.21), dirt=(0.10, 0.045, 0.018), rough=0.62, kind='wood', bump=0.22, scale=3.0)
dye('walnut', (0.165, 0.075, 0.034), vein=(0.080, 0.034, 0.015), edge=(0.36, 0.20, 0.10), dirt=(0.035, 0.015, 0.008), rough=0.45, kind='wood', bump=0.18, scale=3.0)
dye('firefly', (1.0, 0.86, 0.30), rough=0.4, kind='glow', glow=1.0, clear=True)
dye('leafy', (0.13, 0.30, 0.055), vein=(0.07, 0.18, 0.03), edge=(0.34, 0.52, 0.16), rough=0.7, bump=0.2)
dye('plaid', (0.46, 0.045, 0.040), vein=(0.035, 0.085, 0.060), edge=(0.85, 0.74, 0.50), rough=0.95, kind='tartan', period=0.170, bump=0.5)
dye('fringe', (0.80, 0.70, 0.52), rough=0.95, bump=0.4)
dye('hide', (0.30, 0.125, 0.045), vein=(0.17, 0.065, 0.022), edge=(0.58, 0.32, 0.15), dirt=(0.06, 0.022, 0.008), rough=0.50, bump=0.28, scale=3.0, wear=0.8)
dye('sole', (0.085, 0.045, 0.026), edge=(0.26, 0.16, 0.09), rough=0.8, bump=0.3)
dye('wool', (0.84, 0.78, 0.66), vein=(0.68, 0.60, 0.47), edge=(0.97, 0.93, 0.85), rough=1.0, bump=0.9, scale=6.0)
dye('lace', (0.62, 0.060, 0.045), rough=0.8, bump=0.3)
dye('duckling', (0.92, 0.60, 0.075), vein=(0.80, 0.44, 0.04), edge=(1.0, 0.82, 0.36), dirt=(0.36, 0.19, 0.03), rough=0.36, kind='wood', bump=0.12, scale=2.0, wear=0.9)
dye('bottle', (0.040, 0.200, 0.120), edge=(0.16, 0.42, 0.27), rough=0.34, bump=0.08, wear=0.8)
dye('bill', (0.86, 0.22, 0.030), edge=(1.0, 0.48, 0.16), rough=0.36, wear=0.8)
dye('cream', (0.88, 0.82, 0.68), vein=(0.78, 0.68, 0.50), edge=(0.98, 0.95, 0.88), rough=0.4, bump=0.05)
dye('eyedot', (0.006, 0.006, 0.008), rough=0.1, bump=0.0, clear=True)
dye('shingle', (0.42, 0.095, 0.045), vein=(0.28, 0.055, 0.028), edge=(0.70, 0.27, 0.15), dirt=(0.10, 0.025, 0.012), rough=0.7, kind='wood', bump=0.3, scale=3.0)
dye('mist', (0.46, 0.16, 0.86), vein=(0.10, 0.30, 0.95), edge=(0.92, 0.55, 1.0), rough=0.3, scale=2.6, glow=0.55, clear=True)
dye('earth', (0.030, 0.150, 0.400), vein=(0.10, 0.30, 0.10), edge=(0.30, 0.55, 0.80), rough=0.35, scale=3.0)
dye('brew', (0.020, 0.560, 0.480), vein=(0.010, 0.300, 0.360), edge=(0.30, 0.95, 0.75), rough=0.12, glow=0.45, scale=3.0, clear=True)
dye('cork', (0.52, 0.32, 0.15), vein=(0.34, 0.18, 0.07), edge=(0.72, 0.52, 0.30), rough=0.95, bump=0.6, scale=6.0)
dye('glass', (0.80, 0.92, 0.95), rough=0.05, bump=0.0)


class Good(kit.Parts):
    def put(self, bm, material, **how):
        self.add(bm, material, 'root', **how)
        return self


def cloth_disc(radius, z, drop, waves=9, thin=0.006):
    def of(u, v):
        a = math.radians(u)
        k = v
        hang = max(0.0, k - 0.72) / 0.28
        r = radius * (k if k < 0.72 else 0.72 + 0.28 * (1 - 0.55 * hang) * hang + 0.0)
        r *= 1 + 0.05 * hang * math.sin(waves * a)
        return Vector((r * math.cos(a), r * math.sin(a), z - drop * hang ** 1.3))
    return shell(of, spread(0, 360, 33), [0.02, 0.35, 0.7, 0.78, 0.86, 0.94, 1.0], -thin)


def bread(g):
    # a boule on a linen cloth, slashed crosswise, floured
    def loaf(u, v):
        a, b = math.radians(u), math.radians(v)
        r = 0.255 * (1 + 0.02 * math.sin(3 * a + 1))
        return Vector((r * math.cos(a) * math.cos(b) ** 0.75, r * math.sin(a) * math.cos(b) ** 0.75, 0.035 + 0.205 * math.sin(b) ** 0.85 if b > 0 else 0.035))
    loops = [[loaf(360 * i / 28, d) for i in range(28)] for d in (2, 14, 28, 42, 56, 70, 82)]
    g.put(rings(loops), 'crust', smooth=80)
    for k in (-1, 0, 1):
        points = []
        for t in spread(-1, 1, 9):
            x, y = 0.075 * k * (1 - 0.3 * t * t) + 0.02 * t, 0.165 * t * (1 - 0.15 * abs(k))
            h = max(0.0, 1 - (math.hypot(x, y) / 0.255) ** 2.2)
            points.append((x, y, 0.028 + 0.205 * h ** 0.52))
        g.put(tube(points, [0.004, 0.018, 0.026, 0.030, 0.031, 0.030, 0.026, 0.018, 0.004], 7, flat=0.62), 'crumb', smooth=80)
    g.put(shell(lambda u, v: Vector((u + 0.01 * math.sin(v * 30), v + 0.012 * math.sin(u * 26), 0.012 + 0.012 * math.sin(u * 17 + v * 9) * (abs(u) + abs(v)))),
                spread(-0.21, 0.21, 13), spread(-0.21, 0.21, 13), 0.008), 'linen', smooth=80, at=place((0, 0, 0), (0, 0, 38)))


def jam(g):
    g.put(lathe([(0.118, 0.022), (0.132, 0.05), (0.132, 0.225), (0.120, 0.250)], 24), 'jam', smooth=70)
    g.put(lathe([(0.02, 0.0), (0.135, 0.004), (0.150, 0.025), (0.150, 0.265), (0.132, 0.300), (0.122, 0.315), (0.122, 0.340)], 24), 'glass', smooth=70)
    g.put(cloth_disc(0.225, 0.372, 0.105), 'gingham', smooth=80, bevel=0)
    g.put(lathe([(0.134, 0.335), (0.134, 0.368), (0.06, 0.374)], 20), 'gingham', smooth=60)
    hoop = [(0.139 * math.cos(a), 0.139 * math.sin(a), 0.318) for a in [2 * math.pi * i / 20 for i in range(21)]]
    g.put(tube(hoop, 0.008, 6), 'twine')
    for s in (1, -1):
        loop = [(s * 0.004, -0.140, 0.318), (s * 0.045, -0.162, 0.345), (s * 0.070, -0.166, 0.325), (s * 0.045, -0.166, 0.302), (s * 0.004, -0.148, 0.316), (s * 0.03, -0.172, 0.262)]
        g.put(tube(loop, 0.006, 5), 'twine')
    label = lambda grow: (lambda u, v: Vector(((0.153 + grow) * math.cos(math.radians(u)), (0.153 + grow) * math.sin(math.radians(u)), v)))
    g.put(shell(label(0), spread(-128, -52, 9), spread(0.075, 0.215, 3), 0.004), 'paper')
    # three berries drawn on it
    for x, z in ((-0.024, 0.140), (0.024, 0.140), (0.0, 0.108)):
        a = -math.pi / 2 + x / 0.153
        at = Vector((0.158 * math.cos(a), 0.158 * math.sin(a), z))
        g.put(lathe([(0.021, 0), (0.021, 0.0015), (0.0005, 0.002)], 12), 'jam', at=toward(at, at + Vector((math.cos(a), math.sin(a), 0))))
    g.put(tube([(-0.024, -0.1575, 0.160), (0.0, -0.1585, 0.190), (0.024, -0.1575, 0.160)], 0.0035, 5), 'ink')


def cheese(g):
    r, h = 0.255, 0.185
    a0, a1 = -62, 235
    angles = [math.radians(a) for a in spread(a0, a1, 27)]
    ring = lambda k, z: [(0.0, 0.0, z)] + [(k * r * math.cos(a), k * r * math.sin(a), z) for a in angles]
    g.put(rings([ring(0.965, 0.0), ring(1.0, 0.018), ring(1.0, h - 0.018), ring(0.965, h)]), 'rind', smooth=40)
    # the cut faces, set a hair out of the rind, and their holes
    for a, side in ((math.radians(a0), -1), (math.radians(a1), 1)):
        d, n = Vector((math.cos(a), math.sin(a), 0)), Vector((-math.sin(a), math.cos(a), 0)) * side
        face = [Vector((0, 0, 0.004)), d * r * 0.985 + Vector((0, 0, 0.006)), d * r * 0.985 + Vector((0, 0, h - 0.006)), Vector((0, 0, h - 0.004))]
        g.put(rings([[p - n * 0.004 for p in face], [p + n * 0.005 for p in face]]), 'cheese')
        for t, z, size in ((0.25, 0.060, 0.022), (0.55, 0.125, 0.030), (0.80, 0.060, 0.026), (0.42, 0.045, 0.012), (0.74, 0.135, 0.012)):
            at = d * r * t + Vector((0, 0, z)) + n * 0.0035
            g.put(lathe([(size, 0), (size * 0.98, 0.0022), (size * 0.7, 0.0028), (0.0005, 0.003)], 14), 'hole', at=toward(at, at + n))
    # the piece cut out, lying before it
    wedge = [math.radians(a) for a in spread(-24, 24, 6)]
    part = lambda k, z: [(0, 0, z)] + [(k * 0.215 * math.sin(a), -k * 0.215 * math.cos(a), z) for a in wedge]
    turn = place((0.095, -0.080, 0.0), (0, 0, 26))
    g.put(rings([part(0.97, 0.0), part(1.0, 0.012), part(1.0, 0.098), part(0.97, 0.110)]), 'cheese', at=turn, bevel=0.004)
    g.put(rings([[(0.219 * math.sin(a), -0.219 * math.cos(a), z) for a in wedge] + [(0.211 * math.sin(a), -0.211 * math.cos(a), z) for a in reversed(wedge)] for z in (0.004, 0.106)]), 'rind',
          at=turn)
    # a small flag
    g.put(lathe([(0.0035, 0.0), (0.0035, 0.20)], 6), 'oak', at=place((-0.06, 0.05, h - 0.02)))
    g.put(rings([[(0, -0.002, 0.12), (0.085, -0.002, 0.150), (0, -0.002, 0.185)], [(0, 0.002, 0.12), (0.085, 0.002, 0.150), (0, 0.002, 0.185)]]), 'lace', at=place((-0.06, 0.05, h - 0.02)))


def teapot(g):
    body = [(0.075, 0.0), (0.098, 0.006), (0.098, 0.018), (0.112, 0.024), (0.178, 0.075), (0.205, 0.140), (0.196, 0.205), (0.150, 0.262), (0.092, 0.285)]
    g.put(lathe(body, 28), 'glaze', smooth=70)
    g.put(lathe([(0.100, 0.276), (0.106, 0.284), (0.094, 0.306), (0.050, 0.330), (0.014, 0.338)], 24), 'glaze', smooth=70)
    g.put(lathe([(0.012, 0.330), (0.016, 0.345), (0.030, 0.360), (0.030, 0.374), (0.012, 0.392), (0.001, 0.396)], 12), 'gold', smooth=80)
    for z, r in ((0.100, 0.1965), (0.186, 0.2035)):
        g.put(tube([((r) * math.cos(a), r * math.sin(a), z) for a in [2 * math.pi * i / 28 for i in range(29)]], 0.0045, 5), 'cobalt')
    # a branch of blossom round the belly
    for i in range(9):
        a = 2 * math.pi * i / 9 - math.pi / 2
        at = Vector((0.2085 * math.cos(a), 0.2085 * math.sin(a), 0.143 + 0.012 * (-1) ** i))
        out = Vector((math.cos(a), math.sin(a), 0.02))
        for k in range(5):
            b = 2 * math.pi * k / 5
            side = out.cross(Vector((0, 0, 1))).normalized()
            p = at + (side * math.cos(b) + Vector((0, 0, 1)) * math.sin(b)) * 0.0145
            g.put(ball(0.0105, 0.0105, 0.003, 8, 4), 'cobalt', at=toward(p, p + out), smooth=80)
        g.put(ball(0.0065, 0.0065, 0.004, 8, 4), 'gold', at=toward(at, at + out), smooth=80)
    spout = [(-0.165, 0, 0.115), (-0.225, 0, 0.135), (-0.262, 0, 0.190), (-0.285, 0, 0.255), (-0.315, 0, 0.290)]
    g.put(tube(spout, [0.050, 0.042, 0.032, 0.025, 0.026], 12), 'glaze', smooth=80)
    g.put(tube([(-0.309, 0, 0.283), (-0.317, 0, 0.293)], [0.029, 0.029], 12), 'gold', smooth=80)
    handle = [(0.165, 0, 0.225), (0.225, 0, 0.255), (0.282, 0, 0.225), (0.290, 0, 0.160), (0.245, 0, 0.105), (0.182, 0, 0.095)]
    g.put(tube(handle, [0.020, 0.019, 0.019, 0.019, 0.017, 0.019], 10), 'glaze', smooth=80)


def fireflies(g):
    g.put(lathe([(0.10, 0.0), (0.158, 0.004), (0.166, 0.030), (0.150, 0.044)], 20), 'walnut', smooth=50, bevel=0.004)
    g.put(lathe([(0.125, 0.040), (0.150, 0.055), (0.156, 0.120), (0.150, 0.270), (0.120, 0.330), (0.100, 0.345)], 24), 'glass', smooth=70)
    g.put(lathe([(0.112, 0.335), (0.124, 0.345), (0.124, 0.375), (0.095, 0.392), (0.020, 0.402)], 20), 'walnut', smooth=50, bevel=0.004)
    g.put(tube([(0.128 * math.cos(a), 0.128 * math.sin(a), 0.360) for a in [2 * math.pi * i / 20 for i in range(21)]], 0.007, 6), 'gold')
    arch = [(0.126 * math.cos(a), 0, 0.365 + 0.165 * math.sin(a)) for a in [math.pi * i / 14 for i in range(15)]]
    g.put(tube(arch, 0.009, 6), 'twine')
    # a twig in it, two leaves, and the lights
    g.put(tube([(-0.05, 0.02, 0.045), (-0.02, 0.0, 0.13), (0.03, 0.01, 0.20), (0.06, -0.02, 0.275)], [0.010, 0.008, 0.006, 0.003], 6), 'walnut')
    for x, y, z, turn in ((0.0, 0.0, 0.165, 40), (0.045, -0.005, 0.235, 200), (-0.025, 0.005, 0.105, 150)):
        leaf = slab([(0, 0), (0.026, 0.028), (0.020, 0.065), (0, 0.090), (-0.020, 0.065), (-0.026, 0.028)], 0.003)
        g.put(leaf, 'leafy', at=place((x, y, z), (34, 0, turn)))
    for x, y, z, r in ((-0.06, -0.05, 0.22, 0.013), (0.055, -0.07, 0.13, 0.015), (0.02, 0.07, 0.26, 0.012), (-0.08, 0.03, 0.12, 0.011), (0.085, 0.03, 0.20, 0.012), (-0.01, -0.09, 0.29, 0.010),
                       (0.0, 0.0, 0.085, 0.010)):
        g.put(ball(r, n=10, m=7), 'firefly', at=place((x, y, z)), smooth=180)


def blanket(g):
    # rolled up, two straps round it, its fringe out
    lying = place((0, 0, 0.158), (0, 90, 0))
    g.put(lathe([(0.138, -0.255), (0.150, -0.248), (0.153, 0.0), (0.150, 0.248), (0.138, 0.255)], 30), 'plaid', at=lying, smooth=70)
    for s in (1, -1):
        whirl = [(0.139 * (1 - 0.90 * t) * math.cos(2 * math.pi * 3.2 * t), 0.139 * (1 - 0.90 * t) * math.sin(2 * math.pi * 3.2 * t), s * 0.255) for t in spread(0, 1, 60)]
        g.put(tube(whirl, 0.0155, 6), 'fringe' if s > 0 else 'plaid', at=lying, smooth=80)
    for x in (-0.135, 0.135):
        loops = []
        for i in range(25):
            a = 2 * math.pi * i / 24
            loops.append(Vector((0, 0.170 * math.cos(a), 0.158 + 0.170 * math.sin(a))))
        g.put(rings([[p + Vector((dx, 0, 0)) + (p - Vector((0, 0, 0.158))) * k for dx, k in ((-0.019, 0), (0.019, 0), (0.019, 0.055), (-0.019, 0.055))] for p in loops[:-1]], close=True), 'hide',
              at=place((x, 0, 0)), smooth=50)
        g.put(rings([[(x + 0.026 * a, -0.176 - d, 0.175 + 0.022 * b) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))] for d in (0, 0.010)]), 'gold', bevel=0.003)
    handle = [(-0.135, 0, 0.330), (-0.10, 0, 0.375), (0, 0, 0.392), (0.10, 0, 0.375), (0.135, 0, 0.330)]
    g.put(tube(handle, 0.013, 7, flat=0.6), 'hide', smooth=70)
    for i in range(23):
        x = -0.245 + 0.49 * i / 22
        p = Vector((x, -0.146, 0.110))
        g.put(tube([p, p + Vector((0.004 * (-1) ** i, -0.010, -0.030)), p + Vector((0.006 * (-1) ** i, -0.006, -0.060))], [0.0065, 0.006, 0.003], 5), 'fringe')


def boots(g):
    for s, x, turn in ((1, 0.108, 7), (-1, -0.108, -10)):
        b = Good()
        b.put(rings([[Vector((px, py, z)) for px, py in foot] for z, foot in ((0.0, foot_print(1.04)), (0.030, foot_print(1.05)))]), 'sole', bevel=0.004)
        b.put(rings([[Vector((px, py, z)) for px, py in foot_print(1.0, -0.065, 0.075)] for z in (-0.026, 0.002)]), 'sole')
        b.put(rings([[Vector((px * k, (py + shift) * ky, z)) for px, py in foot_print(1.0)] for z, k, ky, shift in
                     ((0.028, 0.98, 0.985, 0), (0.060, 1.0, 0.99, 0), (0.090, 0.92, 0.93, 0.008))]), 'hide', smooth=60)
        # the upper: over the foot's back, up the leg
        b.put(loft([(0, -0.045, 0.080, 0.062, 0.125), (0, -0.010, 0.120, 0.060, 0.098), (0, 0.030, 0.165, 0.062, 0.076), (0, 0.040, 0.230, 0.066, 0.076), (0, 0.040, 0.330, 0.074, 0.084),
                    (0, 0.040, 0.360, 0.076, 0.086)], 18, 2.3), 'hide', smooth=70)
        b.put(loft([(0, 0.040, 0.330, 0.080, 0.090), (0, 0.040, 0.345, 0.096, 0.106), (0, 0.040, 0.385, 0.098, 0.108), (0, 0.040, 0.402, 0.082, 0.092)], 18, 2.2), 'wool', smooth=80)
        b.put(lathe([(0.066, 0.398), (0.060, 0.360)], 16), 'sole', at=place((0, 0.04, 0)))
        for i in range(5):
            z = 0.150 + 0.037 * i
            y = -0.062 + 0.016 * min(i, 2) + 0.034 * max(0, 1 - i * 0.9) * -1
            for sx in (1, -1):
                b.put(tube([(sx * 0.030, y, z), (0, y - 0.012, z + 0.018), (-sx * 0.030, y, z + 0.036)], 0.0055, 5), 'lace')
                b.put(lathe([(0.008, 0), (0.008, 0.004), (0.004, 0.005)], 8), 'gold', at=toward((sx * 0.033, y + 0.006, z), (sx * 0.045, y - 0.12, z)))
        for sx in (1, -1):
            b.put(tube([(0, -0.055, 0.332), (sx * 0.030, -0.082, 0.352), (sx * 0.048, -0.080, 0.330), (sx * 0.025, -0.074, 0.318), (0, -0.058, 0.330), (sx * 0.02, -0.088, 0.285)], 0.0055, 5), 'lace')
        for obj in b.objects:
            obj.data.transform(place((x, 0.03, 0.026), (0, 0, turn)) @ Matrix.Scale(0.98, 4))
        g.objects += b.objects


def foot_print(k, y0=None, y1=None):
    """A boot's sole from above."""
    points = []
    for i in range(20):
        a = 2 * math.pi * i / 20
        y = 0.158 * math.sin(a) - 0.028
        wide = 0.066 if y < -0.05 else 0.066 - 0.013 * min(1, (y + 0.05) / 0.10)
        points.append((k * wide * math.copysign(abs(math.cos(a)) ** 0.8, math.cos(a)), k * y))
    if y0 is not None:
        points = [(x * 0.98, max(0.045, y)) for x, y in points]
    return points


def duck(g):
    g.put(box(0.30, 0.150, 0.026), 'oak', at=place((0, 0, 0.066)), bevel=0.006)
    for x in (0.105, -0.105):
        g.put(tube([(x, -0.100, 0.062), (x, 0.100, 0.062)], 0.008, 6), 'iron')
        for s in (1, -1):
            g.put(lathe([(0.010, -0.013), (0.056, -0.013), (0.062, -0.008), (0.062, 0.008), (0.056, 0.013), (0.010, 0.013)], 18), 'bill', at=place((x, s * 0.095, 0.062), (90, 0, 0)), smooth=40)
            g.put(lathe([(0.018, 0), (0.018, 0.006), (0.004, 0.010)], 10), 'gold', at=toward((x, s * 0.106, 0.062), (x, s * 0.2, 0.062)))
    # it swims to its left
    body = [(0.170, 0, 0.215, 0.012, 0.018), (0.130, 0, 0.190, 0.055, 0.060), (0.060, 0, 0.170, 0.088, 0.078), (-0.020, 0, 0.168, 0.096, 0.080), (-0.085, 0, 0.180, 0.080, 0.076),
            (-0.125, 0, 0.200, 0.042, 0.050)]
    loops = [[Vector((x, ry * math.cos(a), z + rz * math.sin(a))) for a in [2 * math.pi * i / 16 for i in range(16)]] for x, _, z, ry, rz in body]
    g.put(rings(loops), 'duckling', smooth=80)
    g.put(loft([(-0.070, 0, 0.215, 0.054, 0.052), (-0.085, 0, 0.270, 0.044, 0.044), (-0.090, 0, 0.300, 0.046, 0.046)], 16), 'cream', smooth=80)
    g.put(ball(0.078, 0.070, 0.070, 18, 12), 'bottle', at=place((-0.100, 0, 0.350)), smooth=80)
    g.put(loft([(0, 0, 0, 0.042, 0.018), (0, 0, 0.040, 0.034, 0.013), (0, 0, 0.074, 0.038, 0.010), (0, 0, 0.086, 0.022, 0.006)], 12, 2.4), 'bill', at=toward((-0.160, 0, 0.342), (-0.250, 0, 0.330)) @ Matrix.Rotation(math.radians(90), 4, 'Z'), smooth=70)
    for s in (1, -1):
        g.put(ball(0.0115, n=10, m=7), 'eyedot', at=place((-0.138, s * 0.054, 0.368)), smooth=180)
        wing = shell(lambda u, v, s=s: Vector((0.012 + 0.100 * u, s * (0.090 + 0.012 * (1 - u * u) - 0.020 * v * v), 0.185 + 0.045 * v * (1 - 0.35 * u) + 0.020 * u)), spread(-1, 1, 9), spread(-1, 1, 5), s * 0.012)
        g.put(wing, 'bottle', smooth=60, bevel=0.003)
    rope = [(-0.152, 0, 0.080), (-0.195, -0.02, 0.045), (-0.205, -0.08, 0.014), (-0.150, -0.150, 0.008), (-0.060, -0.165, 0.008), (0.010, -0.140, 0.008)]
    g.put(tube(rope, 0.0055, 6), 'twine')
    g.put(ball(0.017, n=10, m=7), 'bill', at=place((0.018, -0.138, 0.017)))


def clock(g):
    g.put(box(0.40, 0.200, 0.035, 0.96), 'walnut', bevel=0.007)
    g.put(box(0.320, 0.150, 0.300), 'oak', at=place((0, 0, 0.034)), bevel=0.005)
    # the gable and its shingles
    g.put(rings([[(-0.160, y, 0.330), (0.160, y, 0.330), (0, y, 0.480)] for y in (-0.075, 0.075)]), 'oak')
    for s in (1, -1):
        for row in range(4):
            for col in range(4):
                t = row / 4
                p = Vector((s * (0.225 - 0.205 * t), -0.093 + 0.062 * col + 0.010 * (row % 2), 0.294 + 0.195 * t))
                g.put(box(0.058, 0.066, 0.012, 0.95), 'shingle', at=place(tuple(p), (0, s * 43.5, 0)), bevel=0.003)
    g.put(tube([(0, -0.112, 0.497), (0, 0.112, 0.497)], 0.014, 7), 'walnut')
    # the dial
    g.put(lathe([(0.108, 0), (0.114, 0.006), (0.108, 0.016), (0.096, 0.016)], 28), 'gold', at=toward((0, -0.075, 0.205), (0, -1, 0.205)), smooth=60)
    g.put(lathe([(0.095, 0.010), (0.095, 0.0185), (0.0005, 0.0190)], 28), 'cream', at=toward((0, -0.075, 0.205), (0, -1, 0.205)))
    for h in range(12):
        a = 2 * math.pi * h / 12
        big = h % 3 == 0
        p = Vector((0.080 * math.sin(a), -0.0942, 0.205 + 0.080 * math.cos(a)))
        g.put(box(0.009 if big else 0.005, 0.003, 0.021 if big else 0.012), 'ink', at=place(tuple(p), (0, math.degrees(a), 0)) @ place((0, 0, -0.008)))
    for a, long, wide in ((-52, 0.046, 0.011), (62, 0.070, 0.007)):
        g.put(slab([(-wide / 2, -0.010), (wide / 2, -0.010), (wide / 2, long * 0.7), (0, long), (-wide / 2, long * 0.7)], 0.004), 'iron', at=place((0, -0.0975, 0.205), (0, a, 0)))
    g.put(lathe([(0.009, 0), (0.009, 0.006), (0.001, 0.009)], 10), 'gold', at=toward((0, -0.096, 0.205), (0, -1, 0.205)))
    # the cuckoo's door, open, and the cuckoo
    g.put(lathe([(0.036, 0), (0.036, 0.004)], 16), 'ink', at=toward((0, -0.0765, 0.385), (0, -1, 0.385)))
    for s in (1, -1):
        g.put(slab([(0, -0.034), (s * 0.032, -0.030), (s * 0.034, 0.022), (0, 0.036)], 0.006), 'lace', at=place((s * 0.037, -0.080, 0.385), (0, 0, -s * 62)))
    g.put(ball(0.020, 0.024, 0.021, 12, 8), 'cobalt', at=place((0, -0.100, 0.383)), smooth=80)
    g.put(lathe([(0.007, 0), (0.0005, 0.018)], 8), 'bill', at=toward((0, -0.122, 0.386), (0, -1, 0.380)))
    # carved leaves in the corners, two cones on chains
    for s in (1, -1):
        for a in (20, 65):
            leaf = slab([(0, 0), (0.020, 0.022), (0.014, 0.055), (0, 0.075), (-0.014, 0.055), (-0.020, 0.022)], 0.008)
            g.put(leaf, 'leafy', at=place((s * 0.135, -0.080, 0.055), (0, -s * a + 0, 0)))
        g.put(tube([(s * 0.060, -0.086, 0.100), (s * 0.060, -0.090, 0.062)], 0.0035, 5), 'gold')
        g.put(lathe([(0.004, 0.0), (0.015, 0.012), (0.016, 0.030), (0.010, 0.046), (0.003, 0.052)], 8), 'sole', at=place((s * 0.060, -0.092, 0.036)))


def crystal(g):
    g.put(lathe([(0.12, 0.0), (0.150, 0.004), (0.150, 0.020), (0.128, 0.032), (0.100, 0.040)], 24), 'walnut', smooth=40, bevel=0.003)
    g.put(lathe([(0.098, 0.036), (0.108, 0.044), (0.090, 0.070), (0.070, 0.074)], 24), 'gold', smooth=60)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        d = Vector((math.cos(a), math.sin(a), 0))
        foot = [d * 0.082 + Vector((0, 0, 0.060)), d * 0.138 + Vector((0, 0, 0.100)), d * 0.168 + Vector((0, 0, 0.165)), d * 0.156 + Vector((0, 0, 0.212)), d * 0.134 + Vector((0, 0, 0.228))]
        g.put(tube(foot, [0.016, 0.015, 0.012, 0.010, 0.003], 8), 'gold', smooth=80)
    g.put(ball(0.165, n=28, m=18), 'glass', at=place((0, 0, 0.230)), smooth=180)
    # what one sees in it: a slow whirl of light
    for i in range(3):
        path, radii = [], []
        for t in spread(0, 1, 16):
            a = 2 * math.pi * (i / 3 + 0.95 * t)
            r = 0.118 * math.sin(math.pi * min(1, 0.12 + 0.88 * t)) ** 0.8
            path.append((r * math.cos(a), r * math.sin(a), 0.150 + 0.170 * t))
            radii.append(0.004 + 0.021 * math.sin(math.pi * t))
        g.put(tube(path, radii, 7), 'mist', smooth=180)
    g.put(ball(0.040, n=14, m=9), 'mist', at=place((0, 0, 0.232)), smooth=180)


def astrolabe(g):
    g.put(lathe([(0.13, 0.0), (0.158, 0.004), (0.158, 0.022), (0.120, 0.034), (0.060, 0.044), (0.030, 0.070), (0.026, 0.100), (0.034, 0.112)], 20), 'walnut', smooth=45, bevel=0.003)
    g.put(lathe([(0.036, 0.108), (0.040, 0.118), (0.020, 0.130), (0.012, 0.150)], 14), 'gold', smooth=60)
    c = Vector((0, 0, 0.335))

    def band(r, wide, thick, turn):
        loops = []
        for i in range(36):
            a = 2 * math.pi * i / 36
            d = Vector((math.cos(a), math.sin(a), 0))
            loops.append([d * r + Vector((0, 0, wide / 2)), d * (r + thick) + Vector((0, 0, wide / 2)), d * (r + thick) - Vector((0, 0, wide / 2)), d * r - Vector((0, 0, wide / 2))])
        g.put(rings(loops, close=True), 'gold', at=Matrix.Translation(c) @ turn, smooth=40)
    turn = lambda x, y, z=0: place((0, 0, 0), (x, y, z))
    band(0.198, 0.022, 0.008, turn(90, 0))
    band(0.182, 0.020, 0.007, turn(90, 0, 90))
    band(0.170, 0.040, 0.005, turn(23, 0, 30))
    band(0.150, 0.012, 0.006, turn(0, 40))
    band(0.124, 0.010, 0.005, turn(65, 20))
    for i in range(12):
        a = 2 * math.pi * i / 12
        p = Matrix.Translation(c) @ turn(23, 0, 30) @ Vector((0.177 * math.cos(a), 0.177 * math.sin(a), 0))
        g.put(ball(0.0065, n=8, m=5), 'cobalt', at=place(tuple(p)))
    axis = turn(0, 23) @ Vector((0, 0, 1))
    g.put(tube([c - axis * 0.225, c + axis * 0.225], 0.005, 6), 'gold')
    for s in (1, -1):
        g.put(ball(0.014, n=10, m=7), 'gold', at=place(tuple(c + axis * 0.225 * s)))
    g.put(ball(0.058, n=20, m=14), 'earth', at=place(tuple(c)), smooth=180)
    for r, size, a in ((0.124, 0.014, 40), (0.150, 0.011, 200)):
        p = c + Vector((r * math.cos(math.radians(a)), r * math.sin(math.radians(a)) * 0.6, r * math.sin(math.radians(a)) * 0.75))
        g.put(ball(size, n=10, m=7), 'cream' if r < 0.13 else 'bill', at=place(tuple(p)), smooth=180)


def potion(g):
    g.put(lathe([(0.06, 0.018), (0.118, 0.036), (0.150, 0.095), (0.146, 0.150), (0.122, 0.182)], 24), 'brew', smooth=80)
    g.put(lathe([(0.02, 0.0), (0.090, 0.004), (0.140, 0.040), (0.168, 0.105), (0.156, 0.180), (0.105, 0.245), (0.050, 0.285), (0.042, 0.300), (0.042, 0.365), (0.058, 0.372), (0.058, 0.388), (0.042, 0.392)], 26), 'glass', smooth=70)
    g.put(lathe([(0.036, 0.350), (0.036, 0.392), (0.046, 0.420), (0.044, 0.438), (0.004, 0.442)], 14), 'cork', smooth=50)
    hoop = lambda z, r: [(r * math.cos(a), r * math.sin(a), z) for a in [2 * math.pi * i / 14 for i in range(15)]]
    for z in (0.312, 0.322, 0.332):
        g.put(tube(hoop(z, 0.047), 0.0052, 6), 'twine')
    # a tag with a star, on a string
    g.put(tube([(0.02, -0.047, 0.322), (0.050, -0.085, 0.292), (0.072, -0.120, 0.262)], 0.0035, 5), 'twine')
    tag = place((0.092, -0.150, 0.180), (24, -10, 24))
    g.put(slab([(-0.036, 0), (0.036, 0), (0.036, 0.070), (0.016, 0.092), (-0.016, 0.092), (-0.036, 0.070)], 0.005), 'paper', at=tag)
    star = [((0.024 if i % 2 == 0 else 0.0105) * math.sin(math.pi * i / 5), 0.036 + (0.024 if i % 2 == 0 else 0.0105) * math.cos(math.pi * i / 5)) for i in range(10)]
    g.put(slab(star, 0.002), 'cobalt', at=tag @ place((0, -0.0035, 0)))
    for i in range(7):
        a, z = i * 2.4, 0.060 + 0.016 * i
        r = 0.105 + 0.012 * math.sin(i)
        g.put(ball(0.006 + 0.004 * (i % 3), n=8, m=6), 'glaze', at=place((r * math.cos(a), r * math.sin(a), z)), smooth=180)


# what each is, and where it may be flawed: the way to look at it from, degrees round it (-90 its front) and a height
GOODS = {
    'bread': (bread, ((-150, 0.13), (-20, 0.14), (60, 0.13), (140, 0.12))),
    'jam': (jam, ((-165, 0.14), (0, 0.11), (75, 0.17), (125, 0.12))),
    'cheese': (cheese, ((-20, 0.10), (35, 0.09), (100, 0.10), (170, 0.09))),
    'teapot': (teapot, ((-125, 0.215), (-40, 0.225), (55, 0.13), (120, 0.21))),
    'fireflies': (fireflies, ((-140, 0.20), (-25, 0.25), (70, 0.18), (135, 0.24))),
    'blanket': (blanket, ((-60, 0.21), (-117, 0.12), (62, 0.20), (120, 0.13))),
    'boots': (boots, ((-128, 0.08), (0, 0.24), (62, 0.26), (180, 0.22))),
    'duck': (duck, ((-68, 0.20), (-115, 0.20), (80, 0.19), (150, 0.18))),
    'clock': (clock, ((-108, 0.075), (0, 0.17), (90, 0.20), (180, 0.22))),
    'crystal': (crystal, ((-120, 0.27), (-30, 0.20), (80, 0.29), (180, 0.24))),
    'astrolabe': (astrolabe, ((-100, 0.025, 0.118), (-10, 0.025, 0.118), (75, 0.025, 0.118), (165, 0.025, 0.118))),
    'potion': (potion, ((-150, 0.11), (-30, 0.09), (45, 0.15), (120, 0.10))),
}


def flaws(name, obj):
    """The sheets, laid on the skin from outside."""
    tree = BVHTree.FromObject(obj, bpy.context.evaluated_depsgraph_get())
    out = []
    size, n = 0.052, 7
    for i, (deg, z, *far_out) in enumerate(GOODS[name][1]):
        a = math.radians(deg)
        d = Vector((math.cos(a), math.sin(a), 0))
        aimed = Vector((0, 0, z))
        if far_out:
            # looked for from above, so far out from the middle
            aimed, d = aimed + d * far_out[0], (d * 0.45 + Vector((0, 0, 1))).normalized()
        hit, normal, _, _ = tree.ray_cast(aimed + d * (0.15 if far_out else 1.0), -d)
        assert hit is not None, (name, i)
        way = (normal * 0.6 + d * 0.4).normalized() if normal.dot(d) > 0 else d
        right = Vector((0, 0, 1)).cross(way).normalized()
        up = way.cross(right)
        bm = bmesh.new()
        uv = bm.loops.layers.uv.new('uv')
        grid, far = [], []
        for r in range(n):
            for c in range(n):
                p = hit + right * size * (2 * c / (n - 1) - 1) + up * size * (2 * r / (n - 1) - 1)
                q, m, _, _ = tree.ray_cast(p + way * 0.12, -way, 0.24)
                grid.append(p if q is None else q)
                far.append(None if q is None else (q - p).dot(way))
        middle = sorted(q for q in far if q is not None)[sum(q is not None for q in far) // 2]
        verts = []
        for k, p in enumerate(grid):
            # over an edge the sheet goes on level instead of falling down behind
            drop = 0.0 if far[k] is None else far[k] - middle
            if abs(drop) > 0.030:
                p = p - way * (drop - math.copysign(0.030, drop))
            verts.append(bm.verts.new(p + way * 0.0035))
        off = [q is None or abs(q - middle) > 0.045 for q in far]
        for r in range(n - 1):
            for c in range(n - 1):
                if all(off[k] for k in (r * n + c, r * n + c + 1, (r + 1) * n + c + 1, (r + 1) * n + c)):
                    continue
                f = bm.faces.new((verts[r * n + c], verts[r * n + c + 1], verts[(r + 1) * n + c + 1], verts[(r + 1) * n + c]))
                f.smooth = True
                for loop, (u, v) in zip(f.loops, ((c, r), (c + 1, r), (c + 1, r + 1), (c, r + 1))):
                    loop[uv].uv = (u / (n - 1), v / (n - 1))
        bm.normal_update()
        mesh = bpy.data.meshes.new(f'flaw{i}')
        mesh.materials.append(bpy.data.materials.get('flaw') or bpy.data.materials.new('flaw'))
        bm.to_mesh(mesh)
        bm.free()
        sheet = bpy.data.objects.new(f'flaw{i}', mesh)
        bpy.context.scene.collection.objects.link(sheet)
        out.append((sheet, hit, way))
    return out


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    assets = args[0]
    # quick: small pictures, written beside the preview
    quick = len(args) > 2
    assets = args[1] + '/quick' if quick else assets
    start = time.time()
    kit.fresh()
    made, spots = {}, {}
    for i, (name, (build, _)) in enumerate(GOODS.items()):
        g = Good(seed=i + 1)
        build(g)
        obj = g.joined(name)
        # they are baked side by side in one picture, too far apart to shade each other
        which = obj.data.attributes.new('Which', 'INT', 'FACE')
        which.data.foreach_set('value', [i] * len(obj.data.polygons))
        bpy.context.view_layer.update()
        spots[name] = flaws(name, obj)
        obj.data.transform(Matrix.Translation((3.0 * i, 0, 0)))
        made[name] = obj
        size = [round(max(v.co[a] for v in obj.data.vertices) - min(v.co[a] for v in obj.data.vertices), 2) for a in range(3)]
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons), size)
    kit.select(list(made.values()))
    bpy.ops.object.duplicate()
    copies = bpy.context.selected_objects[:]
    kit.select(copies)
    bpy.ops.object.join()
    whole = bpy.context.view_layer.objects.active
    for obj in made.values():
        obj.hide_render = True
    for name in GOODS:
        for sheet, _, _ in spots[name]:
            sheet.hide_render = True
    kit.unwrap(whole, 0.0016)
    # glass is drawn by itself: it takes no room in the picture, and what is behind it is baked as if it weren't there
    glass = [i for i, s in enumerate(whole.material_slots) if s.material.name == 'glass']
    bm = bmesh.new()
    bm.from_mesh(whole.data)
    panes = [f for f in bm.faces if f.material_index in glass]
    clear = bm.copy()
    clear.faces.ensure_lookup_table()
    bmesh.ops.delete(clear, geom=[f for f in clear.faces if f.material_index in glass], context='FACES')
    clear.to_mesh(whole.data)
    clear.free()
    bm.free()
    kit.unwrap(whole, 0.0016)
    maps = kit.bake_all(whole, 'goods', f'{assets}/textures/goods', 256 if quick else 2048, 0.6)
    print('LOOK baked', round(time.time() - start, 1))
    # the unwrapped whole is cut up again; each good gets its glass and its flaws back
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    done = kit.finished('goods_done', maps)
    pane = bpy.data.materials.new('glass_done')
    lines = []
    for i, name in enumerate(GOODS):
        part = bpy.data.objects.new(name, whole.data.copy())
        bpy.context.scene.collection.objects.link(part)
        bm = bmesh.new()
        bm.from_mesh(part.data)
        layer = bm.faces.layers.int['Which']
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f[layer] != i], context='FACES')
        # append first: clearing the slots would set every face's to the first
        bm.to_mesh(part.data)
        bm.free()
        kit.dress(part, done)
        shell_ = made[name]
        bm = bmesh.new()
        bm.from_mesh(shell_.data)
        slots = [k for k, s in enumerate(shell_.material_slots) if s.material.name == 'glass']
        objects = [part]
        if slots:
            bmesh.ops.delete(bm, geom=[f for f in bm.faces if f.material_index not in slots], context='FACES')
            mesh = bpy.data.meshes.new(name + '_glass')
            mesh.materials.append(pane)
            for f in bm.faces:
                f.material_index = 0
            bm.to_mesh(mesh)
            over = bpy.data.objects.new('glass', mesh)
            bpy.context.scene.collection.objects.link(over)
            objects.append(over)
        bm.free()
        for obj in objects:
            obj.vertex_groups.clear()
            obj.data.transform(Matrix.Translation((-3.0 * i, 0, 0)))
            for attribute in ('Own', 'Which'):
                if attribute in obj.data.attributes:
                    obj.data.attributes.remove(obj.data.attributes[attribute])
        objects += [sheet for sheet, _, _ in spots[name]]
        # each file by the same names: whatever has them already makes way
        for obj, called in zip(objects, [name] + ['glass'] * bool(slots) + [f'flaw{k}' for k in range(4)]):
            for every, own in ((bpy.data.objects, obj), (bpy.data.meshes, obj.data)):
                other = every.get(called)
                if other is not None and other is not own:
                    other.name = 'was'
            obj.name = obj.data.name = called
        kit.select(objects)
        bpy.ops.export_scene.gltf(
            filepath=f'{assets}/es/sources/{name}.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
            export_animations=False, export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True,
            export_normals=True, export_tangents=False)
        # the game's axes: x to its left stays, up is y, and the front is +z before the import turns it round
        lines.append(f'{name} ' + ' '.join(f'{hit.x:.3f},{hit.z:.3f},{-hit.y:.3f}' for _, hit, _ in spots[name]))
        for obj in objects:
            obj.hide_render = True
        made[name] = objects
    print('LOOK exported', round(time.time() - start, 1))
    for line in lines:
        print('LOOK spot', line)
    if len(args) > 1:
        preview(args[1], made, pane)
    print('LOOK done', round(time.time() - start, 1))


def preview(folder, made, pane):
    whole = [o for o in bpy.data.objects if o.type == 'MESH']
    for obj in whole:
        obj.hide_render = True
    n = kit.Nodes(pane)
    clear = n.new('ShaderNodeBsdfPrincipled', {'Base Color': (0.9, 1, 1), 'Roughness': 0.02, 'Alpha': 0.16})
    n.set(n.new('ShaderNodeOutputMaterial').inputs['Surface'], clear.outputs[0])
    crack = kit.Nodes(bpy.data.materials['flaw'])
    crack.set(crack.new('ShaderNodeOutputMaterial').inputs['Surface'], crack.new('ShaderNodeBsdfDiffuse', {'Color': (1, 0, 1)}).outputs[0])
    for i, objects in enumerate(made.values()):
        for obj in objects:
            obj.hide_render = False
            obj.location = (0.66 * (i % 6 - 2.5), 0.85 * (i // 6), 0.60 * (i // 6))
    kit.studio()
    kit.shoot(f'{folder}/goods.png', (0, -6.4, 2.5), (0, 0.2, 0.44), 55, (1800, 900), 48)
    for objects in made.values():
        for obj in objects:
            obj.rotation_euler.z = math.radians(180)
    kit.shoot(f'{folder}/goods_back.png', (0, -6.4, 2.5), (0, 0.2, 0.44), 55, (1800, 900), 48)


main()
