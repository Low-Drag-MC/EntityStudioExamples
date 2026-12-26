"""blender -b --factory-startup --python pier.py -- <assets folder>: the pier in the bottle's neck, with its counter and all that lies about.

Three meshes with pictures of their own, in the places of the rules: the boards, the hut, and the neck with its door. How the moon, the lanterns
and the sky fall on them is worked out here, with the shadows, into textures/sea/<name>_falls.png: r, g and b. LOOK and ONLY as for the fish."""
import math
import os
import random
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Vector, noise

import kit
from kit import ball, box, dye, lathe, place, put, ring_of, rings, tube
from shapes import TAU, button, facing, gear, smooth_line

DECK = 0.90
DECK_HALF, DECK_TO, JETTY_HALF, JETTY_TO = 4.2, 7.0, 1.15, 14.0
COUNTER, ALBUM = (2.7, 4.6), (-2.7, 4.6)
# as in SeaLook
LANTERNS = [(-0.95, DECK + 2.30, 6.55), (2.55, DECK + 1.95, 4.60), (1.00, DECK + 1.45, 13.55), (1.20, DECK + 1.50, -7.42)]
TO_MOON = Vector((-0.30, 0.42, 0.86)).normalized()

WOOD = dict(kind='wood', wear=0.8, bump=0.42)
dye('board', (0.265, 0.200, 0.140), vein=(0.095, 0.066, 0.044), edge=(0.46, 0.40, 0.32), dirt=(0.030, 0.026, 0.020), rough=0.66, scale=1.0, **WOOD)
dye('board_b', (0.205, 0.165, 0.128), vein=(0.080, 0.060, 0.046), edge=(0.40, 0.36, 0.30), dirt=(0.026, 0.024, 0.020), rough=0.70, scale=1.2, **WOOD)
dye('board_c', (0.33, 0.215, 0.115), vein=(0.130, 0.072, 0.034), edge=(0.54, 0.42, 0.27), dirt=(0.036, 0.028, 0.018), rough=0.60, scale=1.1, **WOOD)
dye('post', (0.115, 0.082, 0.056), vein=(0.040, 0.028, 0.020), edge=(0.29, 0.23, 0.165), dirt=(0.014, 0.014, 0.011), rough=0.70, scale=0.8, **WOOD)
dye('slimy', (0.040, 0.058, 0.032), vein=(0.018, 0.026, 0.018), edge=(0.12, 0.15, 0.08), dirt=(0.008, 0.012, 0.009), rough=0.38, scale=0.8, **WOOD)
dye('varnish', (0.235, 0.098, 0.034), vein=(0.085, 0.028, 0.010), edge=(0.46, 0.25, 0.10), dirt=(0.022, 0.012, 0.007), rough=0.30, scale=1.3, **WOOD)
dye('teal', (0.050, 0.175, 0.180), vein=(0.034, 0.115, 0.122), edge=(0.36, 0.33, 0.25), dirt=(0.014, 0.036, 0.034), rough=0.55, scale=1.4, kind='wood', wear=0.75, bump=0.30)
dye('cream', (0.72, 0.64, 0.46), vein=(0.54, 0.46, 0.31), edge=(0.40, 0.33, 0.23), dirt=(0.17, 0.13, 0.075), rough=0.58, scale=1.4, kind='wood', wear=0.6, bump=0.24)
dye('red', (0.42, 0.050, 0.032), vein=(0.27, 0.030, 0.020), edge=(0.55, 0.38, 0.27), dirt=(0.070, 0.012, 0.010), rough=0.52, scale=1.4, kind='wood', wear=0.7, bump=0.28)
dye('awning', (0.78, 0.71, 0.55), vein=(0.50, 0.062, 0.045), dirt=(0.20, 0.13, 0.09), kind='stripes', axis='Y', period=0.42, rough=0.92, bump=0.16, wear=0.1, fuzz=0.35)
dye('iron', (0.052, 0.050, 0.054), vein=(0.115, 0.050, 0.026), edge=(0.26, 0.25, 0.25), dirt=(0.060, 0.026, 0.012), rough=0.48, metal=0.70, scale=2.0, bump=0.24)
dye('brass', (0.66, 0.43, 0.15), edge=(0.95, 0.76, 0.38), dirt=(0.10, 0.075, 0.030), rough=0.26, metal=0.95, scale=2.0, bump=0.10)
dye('copper', (0.56, 0.235, 0.110), edge=(0.86, 0.50, 0.30), dirt=(0.05, 0.13, 0.10), rough=0.32, metal=0.92, scale=2.0, bump=0.14)
dye('tin', (0.44, 0.46, 0.47), edge=(0.75, 0.77, 0.78), dirt=(0.12, 0.10, 0.08), rough=0.38, metal=0.85, scale=2.0, bump=0.14)
dye('rope', (0.46, 0.34, 0.185), dirt=(0.095, 0.070, 0.035), rough=0.94, relief='wound', times=(1.0, 2.0), sunk=0.8, bump=0.9, wear=0.2, fuzz=0.35)
dye('cord', (0.36, 0.27, 0.16), vein=(0.22, 0.16, 0.09), dirt=(0.09, 0.07, 0.04), rough=0.95, scale=3.0, fuzz=0.3)
dye('sign', (0.7, 0.7, 0.7), kind='paper', sheet='signs', rough=0.50, bump=0.12)
dye('leaf', (0.7, 0.7, 0.7), kind='paper', sheet='signs', rough=0.92, bump=0.05)
dye('edges', (0.70, 0.60, 0.42), vein=(0.46, 0.37, 0.24), rough=0.95, scale=4.0)
dye('leather', (0.155, 0.052, 0.024), edge=(0.42, 0.21, 0.10), dirt=(0.025, 0.010, 0.006), rough=0.46, scale=2.6, bump=0.24)
dye('oilskin', (0.70, 0.385, 0.030), vein=(0.52, 0.26, 0.018), edge=(0.95, 0.68, 0.20), dirt=(0.17, 0.080, 0.012), rough=0.34, scale=1.6, bump=0.22, wear=0.35)
dye('navy', (0.022, 0.042, 0.105), vein=(0.014, 0.026, 0.066), edge=(0.12, 0.17, 0.30), dirt=(0.006, 0.010, 0.022), rough=0.95, scale=2.0, kind='cloth', bump=0.3)
dye('scarf', (0.42, 0.030, 0.026), vein=(0.60, 0.50, 0.36), kind='stripes', axis='Z', period=0.22, rough=0.98, bump=0.3, fuzz=0.8, wear=0.0)
dye('rug', (0.30, 0.040, 0.036), vein=(0.62, 0.48, 0.28), dirt=(0.060, 0.012, 0.012), kind='stripes', axis='Y', period=0.62, rough=1.0, bump=0.3, fuzz=0.7, wear=0.1)
dye('rug_b', (0.040, 0.085, 0.145), vein=(0.62, 0.48, 0.28), dirt=(0.012, 0.020, 0.030), kind='stripes', axis='X', period=0.17, rough=1.0, bump=0.3, fuzz=0.7, wear=0.1)
dye('cork', (0.50, 0.315, 0.165), vein=(0.26, 0.145, 0.066), edge=(0.70, 0.52, 0.33), rough=0.88, scale=5.0, kind='skin', spotted=0.7, spots=26, bump=0.4)
dye('jar_a', (0.070, 0.300, 0.230), vein=(0.05, 0.20, 0.16), edge=(0.40, 0.70, 0.60), rough=0.08, scale=3.0, bump=0.02, wear=0.2)
dye('jar_b', (0.50, 0.225, 0.035), vein=(0.36, 0.14, 0.02), edge=(0.85, 0.60, 0.25), rough=0.08, scale=3.0, bump=0.02, wear=0.2)
dye('jar_c', (0.34, 0.060, 0.120), vein=(0.22, 0.04, 0.09), edge=(0.75, 0.40, 0.50), rough=0.08, scale=3.0, bump=0.02, wear=0.2)
dye('jar_d', (0.090, 0.150, 0.360), vein=(0.06, 0.10, 0.26), edge=(0.45, 0.55, 0.80), rough=0.08, scale=3.0, bump=0.02, wear=0.2)
dye('pearl', (0.80, 0.74, 0.70), vein=(0.62, 0.60, 0.66), edge=(0.95, 0.93, 0.92), rough=0.14, scale=6.0, bump=0.0, wear=0.0)
dye('day', (0.62, 0.86, 1.0), kind='glow', glow=0.42, rough=0.1)
dye('lit', (1.0, 0.60, 0.20), kind='glow', glow=0.75, rough=0.2)
dye('wax', (0.80, 0.72, 0.54), rough=0.5, scale=4.0, bump=0.05)
dye('dark', (0.012, 0.011, 0.012), rough=0.9, wear=0.0, bump=0.0)
dye('float_g', (0.040, 0.230, 0.170), edge=(0.30, 0.65, 0.52), rough=0.07, scale=2.0, bump=0.02, wear=0.2)
dye('float_b', (0.040, 0.130, 0.270), edge=(0.30, 0.45, 0.70), rough=0.07, scale=2.0, bump=0.02, wear=0.2)
dye('book_a', (0.26, 0.030, 0.026), edge=(0.55, 0.32, 0.20), rough=0.62, scale=4.0)
dye('book_b', (0.035, 0.105, 0.080), edge=(0.30, 0.36, 0.26), rough=0.62, scale=4.0)
dye('book_c', (0.040, 0.055, 0.130), edge=(0.30, 0.32, 0.42), rough=0.62, scale=4.0)
dye('blanket', (0.50, 0.42, 0.28), vein=(0.25, 0.045, 0.035), kind='stripes', axis='X', period=0.16, rough=1.0, bump=0.3, fuzz=0.7, wear=0.0)


def at(x, y, z):
    """A place of the rules, as Blender has it."""
    return Vector((-x, z, y))


def radius(z):
    smooth = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(min(1.0, max(0.0, (x - a) / (b - a))))
    if z < 9:
        return 3.2 + 10.8 * smooth(-1, 9, z)
    return 14.0 if z < 54 else 14 * math.sqrt(max(0.0, 1 - ((z - 54) / 7.5) ** 2))


def bed(x, z):
    smooth = lambda a, b, t: (lambda s: s * s * (3 - 2 * s))(min(1.0, max(0.0, (t - a) / (b - a))))
    r = radius(z) - 0.25
    glass = -math.sqrt(max(0.0, r * r - x * x))
    sand = -2.6 - 10.2 * smooth(2, 33, z) + 2.6 * smooth(44, 60, z) + 0.45 * (math.sin(x * 0.52 + z * 0.21) + 0.6 * math.sin(z * 0.47 - x * 0.33))
    return max(glass, sand)


# ---- carpentry

def board(p, a, b, wide, thick, material, up=(0, 0, 1), bevel=0.007, twist=0.0, taper=1.0):
    """A board from a to b whose face looks up; its fibres run along it."""
    a, b, up = Vector(a), Vector(b), Vector(up)
    way = (b - a).normalized()
    up = (up - way * up.dot(way)).normalized()
    side = up.cross(way)
    m = Matrix((side, up, way)).transposed().to_4x4()
    bm = rings([[(x * wide / 2 * k, y * thick / 2, z) for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))] for z, k in ((0, 1.0), ((b - a).length, taper))])
    p.add(bm, material, 'all', bevel=bevel, at=Matrix.Translation(a) @ m @ Matrix.Rotation(math.radians(twist), 4, 'Z'))


def nail(p, where, normal=(0, 0, 1), r=0.014, material='iron'):
    p.add(lathe([(r, -0.002), (r * 0.62, r * 0.38)], 6), material, 'all', smooth=60, at=facing(Vector(where), normal))


def post(p, a, b, r, material='post', top=None, n=10):
    a, b = Vector(a), Vector(b)
    long = (b - a).length
    rows = [(r * 1.02, 0), (r, long * 0.5), (r * 0.97, long - 0.05), (r * 0.80, long)]
    bm = lathe(rows, n, wave=lambda t: 1 + 0.03 * math.sin(3 * t + a.x * 5) + 0.02 * math.sin(5 * t + a.y))
    p.add(bm, material, 'all', smooth=42, at=kit.toward(a, b))


def rope(p, line, r=0.022, steps=5, material='rope', sides=6, ends=True):
    """Laid rope: its strands go round it, by a picture along its own length."""
    line = smooth_line(line, steps) if steps > 1 else [Vector(q) for q in line]
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    side, rows, gone = None, [], 0.0
    for i, q in enumerate(line):
        ahead = (line[min(i + 1, len(line) - 1)] - line[max(i - 1, 0)]).normalized()
        side = (ahead.orthogonal() if side is None else side - ahead * side.dot(ahead)).normalized()
        up = ahead.cross(side)
        gone += (q - line[i - 1]).length if i else 0.0
        row = []
        for k in range(sides + 1):
            t = TAU * k / sides
            v = bm.verts.new(q + (side * math.cos(t) + up * math.sin(t)) * r)
            v[own] = Vector((gone / (r * TAU), k / sides + 0.0, 0))
            row.append(v)
        rows.append(row)
    for a, b in zip(rows, rows[1:]):
        for k in range(sides):
            bm.faces.new((a[k], a[k + 1], b[k + 1], b[k]))
    p.add(bm, material, 'all', smooth=80, open_=True)
    for q in (line[0], line[-1]) if ends else ():
        p.add(ball(r * 1.02, n=sides, m=4), 'cord', 'all', smooth=90, at=Matrix.Translation(q))


def coil(p, where, r, turns, thick=0.024, high=3):
    """A rope laid down in rings."""
    line = []
    for k in range(int(turns * 14)):
        t = TAU * k / 14
        lap = k / 14
        line.append(Vector(where) + Vector(((r - 0.35 * thick * (lap % 1.0) - 0.9 * thick * (lap // high)) * math.cos(t), (r - 0.9 * thick * (lap // high)) * math.sin(t), thick + 1.7 * thick * (lap % high))))
    rope(p, line, thick, 1)


def swag(a, b, sag, n=8):
    a, b = Vector(a), Vector(b)
    return [a.lerp(b, i / n) - Vector((0, 0, sag * 4 * (i / n) * (1 - i / n))) for i in range(n + 1)]


def lashing(p, where, r, turns=4, thick=0.016, way=(0, 0, 1)):
    m = facing(Vector(where), way, (0.3, 1, 0.2))
    for k in range(turns):
        z = (k - (turns - 1) / 2) * thick * 1.9
        line = [m @ Vector(((r + thick * 0.7) * math.cos(TAU * i / 12), (r + thick * 0.7) * math.sin(TAU * i / 12), z)) for i in range(13)]
        rope(p, line, thick, 1, sides=5, ends=False)


def patch_of(sheet, corners, material, p, lift=0.0, cut=(1024, 1024)):
    """A piece of the drawing `sheet` (x0, y0, x1, y1 from its top) on four corners: its top left, top right, foot right, foot left."""
    x0, y0, x1, y1 = sheet
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    q = [Vector(c) for c in corners]
    grid = []
    n, k = 9, 5
    for j in range(k):
        row = []
        for i in range(n):
            u, v = i / (n - 1), j / (k - 1)
            at_ = q[0].lerp(q[1], u).lerp(q[3].lerp(q[2], u), v)
            vert = bm.verts.new(at_)
            vert[own] = Vector(((x0 + (x1 - x0) * u) / cut[0], 1 - (y0 + (y1 - y0) * v) / cut[1], 0))
            row.append(vert)
        grid.append(row)
    for a, b in zip(grid, grid[1:]):
        for i in range(n - 1):
            bm.faces.new((a[i], b[i], b[i + 1], a[i + 1]))
    p.add(bm, material, 'all', smooth=60, open_=True)


NAME, SHOP, PAGES, LOST, PRICES, TONIGHT, BELT = (0, 0, 1024, 256), (0, 256, 1024, 448), (0, 448, 640, 888), (640, 448, 832, 736), (832, 448, 1024, 736), (640, 736, 1024, 1024), (0, 888, 640, 1024)


# ---- the boards

def boards(p):
    rng = random.Random(4)
    stuff = lambda: rng.choices(('board', 'board_b', 'board_c'), (6, 5, 1.4))[0]
    thick = 0.075
    top = DECK - thick / 2
    # across the deck
    z = -1.42
    row = 0
    while z < DECK_TO - 0.05:
        wide = 0.285
        reach = lambda q: math.sqrt(max(0.0, (radius(q) - 0.05) ** 2 - DECK ** 2))
        half = min(DECK_HALF, reach(z - wide / 2), reach(z + wide / 2))
        cut = (-1.4, 1.4, 0.0)[row % 3] if half > 2 else 0.0
        ends = [-half - rng.uniform(-0.02, 0.05) * (half >= DECK_HALF), cut, half + rng.uniform(-0.02, 0.05) * (half >= DECK_HALF)]
        for a, b in zip(ends, ends[1:]):
            lift = rng.uniform(-0.004, 0.004)
            board(p, at(a + 0.004, top + lift, z), at(b - 0.004, top + lift, z), wide - 0.016, thick, stuff(), twist=rng.uniform(-0.5, 0.5))
            for x in (a + 0.09, b - 0.09):
                for dz in (-0.08, 0.08):
                    nail(p, at(x, DECK + 0.004 + lift, z + dz))
        z += wide
        row += 1
    # the jetty
    while z < JETTY_TO:
        wide = 0.27
        half = [JETTY_HALF + rng.uniform(-0.03, 0.07) for _ in (0, 1)]
        lift = rng.uniform(-0.005, 0.005)
        board(p, at(-half[0], top + lift, z), at(half[1], top + lift, z), wide - 0.022, thick, stuff(), twist=rng.uniform(-0.8, 0.8))
        for x in (-0.86, 0.86):
            for dz in (-0.07, 0.07):
                nail(p, at(x + rng.uniform(-0.02, 0.02), DECK + 0.004 + lift, z + dz))
        z += wide
    # along the neck
    count = 19
    for i in range(count):
        x = -2.85 + 5.7 * i / (count - 1)
        cut = -4.2 + 1.9 * math.sin(i * 2.4)
        for a, b in ((-7.86, cut), (cut, -1.57)):
            board(p, at(x, top, a + 0.004), at(x, top, b - 0.004), 0.30, thick, stuff(), twist=rng.uniform(-0.4, 0.4))
            for dz in (a + 0.10, b - 0.10):
                nail(p, at(x, DECK + 0.004, dz))
    # what carries them
    for x in (-3.95, -1.4, 1.4, 3.95):
        z0 = 1.6 if abs(x) > 3 else -1.3
        board(p, at(x, DECK - thick - 0.11, z0), at(x, DECK - thick - 0.11, DECK_TO + 0.03), 0.16, 0.22, 'post')
    for x in (-0.86, 0.86):
        board(p, at(x, DECK - thick - 0.10, DECK_TO - 0.4), at(x, DECK - thick - 0.10, JETTY_TO - 0.03), 0.14, 0.20, 'post')
    board(p, at(-4.24, DECK - 0.13, DECK_TO + 0.05), at(4.24, DECK - 0.13, DECK_TO + 0.05), 0.05, 0.24, 'board_b', up=(0, -1, 0))
    for s in (-1, 1):
        board(p, at(s * 4.27, DECK - 0.13, 1.7), at(s * 4.27, DECK - 0.13, DECK_TO + 0.02), 0.05, 0.24, 'board_b', up=(-s, 0, 0))

    def pile(x, z, top_, r=0.115):
        foot = max(bed(x, z) - 0.2, -7.0)
        post(p, at(x, foot, z), at(x, 0.22, z), r * 1.04, 'slimy')
        post(p, at(x, 0.18, z), at(x, top_, z), r)
    under = DECK - thick - 0.02
    for x in (-3.95, -1.4, 1.4, 3.95):
        for z in (2.6, 6.75):
            pile(x, z, under)
    for z in (8.75, 12.05, 13.86):
        for s in (-1, 1):
            tall = DECK + (0.52 if z < 13.5 else 0.70) + (0.06 if s > 0 else 0)
            if z > 13.5 and s > 0:
                tall = DECK + 1.62
            x = s * (JETTY_HALF + 0.02)
            pile(x, z, tall, 0.105)
            if z < 13.5:
                lashing(p, at(x, DECK + 0.30, z), 0.105, 5, 0.018)
            else:
                lashing(p, at(x, DECK + 0.20, z), 0.105, 3, 0.018)
    # braces, half in the water
    for z in (6.86, 8.75, 12.05):
        half = 3.9 if z < 7 else 1.1
        for s in (-1, 1):
            if half > 2:
                board(p, at(s * 3.9, -0.85, z + 0.12), at(s * 1.45, DECK - 0.2, z + 0.12), 0.13, 0.05, 'slimy', up=(0, 1, 0))
                board(p, at(s * 1.45, -0.85, z + 0.17), at(s * 3.9, DECK - 0.2, z + 0.17), 0.13, 0.05, 'slimy', up=(0, 1, 0))
            else:
                board(p, at(-s * half, -0.95, z + 0.13 * s), at(s * half, DECK - 0.2, z + 0.13 * s), 0.12, 0.05, 'slimy', up=(0, 1, 0))
    # old tyres' forebears: fenders of rope along the jetty where the boats lie
    for s in (-1, 1):
        for z in (9.7, 11.2):
            line = [at(s * 1.27, DECK - 0.12 - 0.44 * k / 5, z) for k in range(6)]
            p.add(tube(line, [0.035, 0.075, 0.085, 0.085, 0.075, 0.035], 8), 'cord', 'all', smooth=70)
            for k in range(1, 9):
                lashing(p, at(s * 1.27, DECK - 0.12 - 0.44 * k / 9, z), 0.066 if k in (1, 8) else 0.082, 1, 0.017)
            rope(p, [at(s * 1.27, DECK - 0.14, z), at(s * 1.20, DECK + 0.02, z), at(s * 1.05, DECK + 0.03, z)], 0.014, 3)
    # a ladder into the water
    for z in (12.62, 13.06):
        post(p, at(-1.27, -1.3, z), at(-1.24, DECK + 0.55, z), 0.036, 'post', n=7)
    for k in range(7):
        y = -1.05 + 0.29 * k
        board(p, at(-1.262, y, 12.60), at(-1.262, y, 13.08), 0.075, 0.032, 'slimy' if y < 0.2 else 'board', up=(0, 0, 1))
    # the rail round the deck: posts, a hand rope and one below it
    spots = {s: [(s * 4.10, 2.05), (s * 4.10, 3.65), (s * 4.10, 5.25), (s * 4.10, 6.86), (s * 2.75, 6.86), (s * 1.42, 6.86)] for s in (-1, 1)}
    for s, line in spots.items():
        for i, (x, z) in enumerate(line):
            if s < 0 and i == 5:
                continue
            post(p, at(x, DECK - 0.02, z), at(x, DECK + 0.86, z), 0.052, 'board_c', n=8)
            p.add(lathe([(0.058, 0), (0.064, 0.02), (0.052, 0.05), (0.010, 0.065)], 8), 'brass', 'all', smooth=50, at=place(at(x, DECK + 0.85, z)))
        for (x0, z0), (x1, z1) in zip(line, line[1:]):
            for y, sag, r in ((0.76, 0.09, 0.022), (0.40, 0.07, 0.016)):
                rope(p, swag(at(x0, DECK + y, z0), at(x1, DECK + y, z1), sag), r, 2)
        for x, z in line:
            if (x, z) != (-1.42, 6.86):
                for y, r in ((0.76, 0.022), (0.40, 0.016)):
                    lashing(p, at(x, DECK + y, z), 0.052, 2, r * 0.8)
    # the lamp's post and its arm
    foot = Vector(at(-1.42, DECK, 6.80))
    p.add(lathe([(0.15, 0), (0.15, 0.05), (0.115, 0.09), (0.095, 0.16)], 12), 'iron', 'all', smooth=40, at=place(foot))
    post(p, foot, foot + Vector((0, 0, 2.72)), 0.072, 'board_c')
    p.add(lathe([(0.080, 0), (0.085, 0.03), (0.055, 0.10), (0.020, 0.14), (0.030, 0.17), (0.004, 0.20)], 10), 'brass', 'all', smooth=50, at=place(foot + Vector((0, 0, 2.70))))
    hook = Vector(at(LANTERNS[0][0], LANTERNS[0][1] + 0.235, LANTERNS[0][2]))
    top_ = foot + Vector((0, 0, 2.52))
    out = Vector((hook.x - foot.x, hook.y - foot.y, 0))
    p.add(tube(smooth_line([top_, top_ + out * 0.5 + Vector((0, 0, 0.16)), top_ + out * 0.95 + Vector((0, 0, 0.12)), hook + Vector((0, 0, 0.02))], 5), 0.016, 6), 'iron', 'all', smooth=70)
    p.add(tube(smooth_line([foot + Vector((0, 0, 2.10)), top_ + out * 0.32 - Vector((0, 0, 0.10)), top_ + out * 0.62 + Vector((0, 0, 0.16))], 4), 0.012, 5), 'iron', 'all', smooth=70)
    for y in (2.12, 2.50):
        p.add(lathe([(0.082, -0.03), (0.082, 0.03)], 12), 'iron', 'all', at=place(foot + Vector((0, 0, y))))
    # a note nailed to it
    c = foot + Vector((0.0, -0.078, 1.52))
    patch_of(LOST, [c + Vector((-0.10, 0, 0.15)), c + Vector((0.10, 0, 0.15)), c + Vector((0.105, -0.012, -0.15)), c + Vector((-0.095, -0.006, -0.15))], 'leaf', p)
    nail(p, c + Vector((0, -0.004, 0.13)), (0, -1, 0), 0.010, 'brass')
    # the crook at the jetty's end
    a = Vector(at(JETTY_HALF + 0.02, DECK + 1.55, 13.86))
    hook = Vector(at(LANTERNS[2][0], LANTERNS[2][1] + 0.235, LANTERNS[2][2]))
    p.add(tube(smooth_line([a, a + Vector((0, 0, 0.28)), a.lerp(hook, 0.5) + Vector((0, 0, 0.30)), hook + Vector((0, 0, 0.03))], 5), 0.013, 6), 'iron', 'all', smooth=70)
    lashing(p, a + Vector((0, 0, -0.05)), 0.103, 3, 0.012)
    clutter(p, rng)


def crate(p, where, x, y, z, turn, material='board_c'):
    """x wide, y deep and z high, of slats."""
    m = place(where, (0, 0, turn))
    n = max(2, round(z / 0.12))
    for s in (-1, 1):
        for k in range(n):
            h = z * (k + 0.5) / n
            for a, b in (((-x / 2, s * y / 2, h), (x / 2, s * y / 2, h)), ((s * x / 2, -y / 2, h), (s * x / 2, y / 2, h))):
                a, b = m @ Vector(a), m @ Vector(b)
                board(p, a, b, z / n - 0.014, 0.018, material, up=(b - a).cross(Vector((0, 0, 1))), bevel=0.003)
        for t in (-1, 1):
            q = m @ Vector((s * (x / 2 - 0.022), t * (y / 2 - 0.022), 0))
            board(p, q, q + Vector((0, 0, z + 0.005)), 0.045, 0.045, material, up=(0, 1, 0), bevel=0.003)
    n = max(2, round(y / 0.12))
    for k in range(n):
        t = y * ((k + 0.5) / n - 0.5)
        board(p, m @ Vector((-x / 2, t, 0.02)), m @ Vector((x / 2, t, 0.02)), y / n - 0.012, 0.018, material, bevel=0.003)
    return m


def barrel(p, where, r, high, lid=True):
    m = place(where)
    bulge = lambda t: r * (0.84 + 0.16 * math.sin(math.pi * t) ** 0.8)
    n = 14
    for k in range(n):
        a = TAU * k / n
        rows = []
        for i in range(7):
            t = i / 6
            half = math.pi / n * 0.985
            rows.append([(q * math.cos(b), q * math.sin(b), t * high) for q, b in ((bulge(t), a - half), (bulge(t), a + half), (bulge(t) - 0.03, a + half), (bulge(t) - 0.03, a - half))])
        p.add(rings(rows), 'board_c' if k % 4 else 'board', 'all', smooth=30, at=m)
    for t in (0.06, 0.26, 0.74, 0.94):
        p.add(lathe([(bulge(t - 0.03) + 0.004, high * t - 0.022), (bulge(t) + 0.008, high * t), (bulge(t + 0.03) + 0.004, high * t + 0.022)], 28), 'iron', 'all', smooth=60, at=m)
    p.add(lathe([(bulge(1) - 0.02, high - 0.05), (0.01, high - 0.045)], 20), 'board_c' if lid else 'dark', 'all', at=m)


def pot(p, where, r, high, turn=0):
    """A lobster pot: hoops, slats and a net."""
    m = place(where, (0, 0, turn))
    n = 9
    for k in range(n + 1):
        a = math.pi * k / n
        y, z = r * math.cos(a), r * 0.95 * math.sin(a) + 0.03
        board(p, m @ Vector((-high / 2, y, z)), m @ Vector((high / 2, y, z)), 0.030, 0.014, 'board', up=m.to_3x3() @ Vector((0, y, z)), bevel=0.0)
    for x in (-high / 2, 0, high / 2):
        p.add(tube([m @ Vector((x, 1.03 * r * math.cos(math.pi * k / 12), 0.99 * r * math.sin(math.pi * k / 12) + 0.03)) for k in range(13)], 0.015, 5), 'board_c', 'all', smooth=60)
    for k in range(5):
        y = r * (0.9 - 0.45 * k)
        board(p, m @ Vector((-high / 2, y, 0.02)), m @ Vector((high / 2, y, 0.02)), 0.05, 0.02, 'board_b', bevel=0.0)
    for x in (-high / 2 + 0.01, high / 2 - 0.01):
        for k in range(8):
            a = math.pi * (k + 0.5) / 8
            p.add(tube([m @ Vector((x, r * math.cos(a), 0.94 * r * math.sin(a) + 0.03)), m @ Vector((x * 0.72, 0.28 * r * math.cos(a), 0.28 * r * math.sin(a) + 0.13))], 0.005, 4), 'cord', 'all')
        p.add(ring_of([m @ Vector((x * 0.72, 0.28 * r * math.cos(TAU * k / 10), 0.24 * r * math.sin(TAU * k / 10) + 0.16)) for k in range(10)], 0.010, 5), 'cord', 'all', smooth=60)


def belt(p, m, r=0.36):
    """A life belt on z = 0, its name on it."""
    thick = 0.075
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    n, k = 40, 10
    grid = []
    for i in range(n + 1):
        a = TAU * i / n
        row = []
        for j in range(k + 1):
            t = TAU * j / k
            q = r + thick * math.cos(t)
            v = bm.verts.new((q * math.cos(a), q * math.sin(a), thick * 0.62 * math.sin(t)))
            face = (r + thick - q) / (2 * thick)
            v[own] = Vector((2 * i / n * 640 / 1024, 1 - (888 + 136 * min(0.98, max(0.02, face))) / 1024, 0))
            row.append(v)
        grid.append(row)
    for i in range(n):
        for j in range(k):
            bm.faces.new((grid[i][j], grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1]))
    p.add(bm, 'sign', 'all', smooth=80, at=m, open_=True)
    for a in (45, 135, 225, 315):
        t = math.radians(a)
        c = m @ Vector((r * math.cos(t), r * math.sin(t), 0))
        way = m.to_3x3() @ Vector((-math.sin(t), math.cos(t), 0))
        side, up = m.to_3x3() @ Vector((math.cos(t), math.sin(t), 0)), m.to_3x3() @ Vector((0, 0, 1))
        loops = [[c + way * w + side * (thick * 1.06 * math.cos(b)) + up * (thick * 0.68 * math.sin(b)) for b in [TAU * j / 12 for j in range(12)]] for w in (-0.045, 0.045)]
        p.add(rings(loops, caps=False), 'red', 'all', smooth=70)
    line = []
    for k in range(33):
        a = TAU * k / 32
        slack = 0.035 * abs(math.sin(2 * (a - math.pi / 4)))
        line.append(m @ Vector(((r + thick + 0.012 + slack) * math.cos(a), (r + thick + 0.012 + slack) * math.sin(a), 0.0)))
    rope(p, line, 0.011, 1, sides=5)


def basket(p, where, r, high):
    m = place(where)
    for k in range(8):
        t = k / 7
        q = r * (0.78 + 0.22 * t)
        p.add(ring_of([m @ Vector((q * (1 + 0.025 * (-1) ** i) * math.cos(TAU * i / 24), q * (1 + 0.025 * (-1) ** i) * math.sin(TAU * i / 24), 0.02 + high * t)) for i in range(24)], 0.022, 5), 'cord', 'all', smooth=80)
    p.add(lathe([(r * 0.70, 0.01), (r * 0.72, high * 0.5), (r * 0.80, high * 0.8)], 16), 'dark', 'all', at=m)
    for s in (-1, 1):
        p.add(tube([m @ Vector((s * r, 0.09 * c, high + z)) for c, z in ((-1, 0), (-0.7, 0.08), (0, 0.11), (0.7, 0.08), (1, 0))], 0.016, 5), 'cord', 'all', smooth=80)


def glass_float(p, where, r, material='float_g'):
    p.add(ball(r, n=16, m=10), material, 'all', smooth=180, at=Matrix.Translation(where))
    m = Matrix.Translation(where) @ Matrix.Rotation(0.4, 4, 'X')
    for k in range(4):
        a = math.pi * k / 4
        p.add(ring_of([m @ Vector((1.02 * r * math.cos(a) * math.cos(t), 1.02 * r * math.sin(a) * math.cos(t), 1.02 * r * math.sin(t))) for t in [TAU * i / 16 for i in range(16)]], 0.007, 4), 'cord', 'all', smooth=80)
    p.add(ring_of([m @ Vector((1.02 * r * math.cos(t), 1.02 * r * math.sin(t), 0)) for t in [TAU * i / 16 for i in range(16)]], 0.007, 4), 'cord', 'all', smooth=80)


def bucket(p, where, r=0.15, high=0.26, stuff='tin', full=None):
    m = place(where)
    p.add(lathe([(r * 0.74, 0), (r * 0.76, 0.012), (r * 0.98, high), (r * 1.03, high + 0.006), (r * 1.0, high + 0.014), (r * 0.93, high), (r * 0.72, 0.03), (0.01, 0.028)], 20), stuff, 'all', smooth=50, at=m)
    if full:
        p.add(lathe([(r * 0.88, high * 0.72), (0.01, high * 0.74)], 16), full, 'all', at=m)
    p.add(tube([m @ Vector((r * 1.03 * math.cos(math.pi * k / 10), -0.02 - 0.10 * math.sin(math.pi * k / 10), high - 0.01 + 0.10 * math.sin(math.pi * k / 10))) for k in range(11)], 0.006, 5), 'iron', 'all', smooth=80)


def clutter(p, rng):
    """What lies about on the boards."""
    # by the lectern's side of the rail
    crate(p, at(-3.62, DECK, 2.55), 0.72, 0.56, 0.42, 4)
    crate(p, at(-3.72, DECK + 0.43, 2.60), 0.56, 0.44, 0.34, -13, 'board')
    glass_float(p, at(-3.74, DECK + 0.62, 2.60), 0.135)
    glass_float(p, at(-3.56, DECK + 0.58, 2.68), 0.105, 'float_b')
    glass_float(p, at(-3.86, DECK + 0.57, 2.48), 0.10, 'float_b')
    barrel(p, at(-3.72, DECK, 3.50), 0.29, 0.78)
    coil(p, at(-3.72, DECK + 0.735, 3.50), 0.17, 5.3, 0.017, 2)
    coil(p, at(-3.18, DECK, 2.98), 0.24, 8.4)
    pot(p, at(-3.55, DECK, 6.25), 0.27, 0.70, 88)
    pot(p, at(-3.00, DECK, 6.35), 0.27, 0.70, 94)
    pot(p, at(-3.28, DECK + 0.29, 6.29), 0.25, 0.66, 80)
    bucket(p, at(-2.35, DECK, 6.42))
    # a bench to look at the sea from
    for z in (4.15, 5.25):
        board(p, at(-3.92, DECK, z), at(-3.92, DECK + 0.42, z), 0.05, 0.05, 'board', up=(0, 1, 0))
        board(p, at(-3.58, DECK, z), at(-3.58, DECK + 0.42, z), 0.05, 0.05, 'board', up=(0, 1, 0))
        board(p, at(-3.95, DECK + 0.40, z), at(-3.54, DECK + 0.40, z), 0.05, 0.06, 'board')
    for x in (-3.90, -3.745, -3.59):
        board(p, at(x, DECK + 0.45, 3.98), at(x, DECK + 0.45, 5.42), 0.145, 0.035, 'teal', bevel=0.006)
    # by the way in
    barrel(p, at(3.32, DECK, 2.42), 0.31, 0.84, False)
    for k in range(5):
        a = 0.5 + 1.2 * k
        foot = at(3.32 + 0.10 * math.cos(a), DECK + 0.30, 2.42 + 0.10 * math.sin(a))
        top_ = at(3.32 + 0.26 * math.cos(a), DECK + 1.72 + 0.12 * (k % 3), 2.42 + 0.26 * math.sin(a))
        p.add(tube([foot, foot.lerp(top_, 0.5), top_], [0.015, 0.011, 0.005], 6), 'board_c' if k % 2 else 'varnish', 'all', smooth=80)
        p.add(tube([foot.lerp(top_, 0.30), foot.lerp(top_, 0.42)], 0.018, 8), 'cork', 'all', smooth=80)
        for t in (0.55, 0.7, 0.85):
            p.add(ring_of([foot.lerp(top_, t) + Vector((0.014 * math.cos(b), 0, 0.014 * math.sin(b))) for b in [TAU * i / 7 for i in range(7)]], 0.003, 4), 'brass', 'all')
    basket(p, at(2.55, DECK, 2.35), 0.26, 0.34)
    # on the jetty
    basket(p, at(-0.86, DECK, 7.65), 0.22, 0.28)
    coil(p, at(0.86, DECK, 13.05), 0.21, 7.3, 0.022)
    bucket(p, at(-0.90, DECK, 11.60), 0.14, 0.24, 'teal')
    crate(p, at(-0.78, DECK, 13.42), 0.50, 0.38, 0.26, 7)
    # the net on the rail
    a, b = at(-4.10, DECK + 0.76, 2.2), at(-4.10, DECK + 0.76, 3.6)
    for side in (1, -1):
        grid = []
        for i in range(15):
            u = i / 14
            root = a.lerp(b, u) + Vector((0, 0, 0.02 - 0.09 * 4 * u * (1 - u)))
            long = (0.62 if side > 0 else 0.46) + 0.12 * math.sin(5 * u + side)
            grid.append([root + Vector((-side * (0.03 + 0.03 * math.sin(9 * u + 4 * t) + 0.05 * t), 0.03 * math.sin(7 * t + u * 5), -long * t)) for t in np.linspace(0, 1, 7)])
        for i in range(14):
            for j in range(6):
                p.add(tube([grid[i][j], grid[i + 1][j + 1]], 0.0045, 3), 'cord', 'all')
                p.add(tube([grid[i + 1][j], grid[i][j + 1]], 0.0045, 3), 'cord', 'all')
        for i in range(0, 15, 3):
            q = grid[i][6]
            p.add(put(lathe([(0.012, -0.05), (0.030, -0.03), (0.030, 0.03), (0.012, 0.05)], 8), q, (90, 0, 20 * i)), 'cork', 'all', smooth=60)


# ---- the hut

def hut(p):
    rng = random.Random(8)
    y = lambda h: DECK + h
    x0, x1, z0, z1 = 2.24, 4.02, 3.36, 5.84
    # its posts
    for x, z, high in ((x0 + 0.02, z0, 2.50), (x0 + 0.02, z1, 2.50), (x1, z0, 3.02), (x1, z1, 3.02)):
        board(p, at(x, y(0), z), at(x, y(high), z), 0.095, 0.095, 'cream', up=(0, 1, 0), bevel=0.010)
        p.add(put(box(0.14, 0.14, 0.10), at(x, y(0), z)), 'teal', 'all', bevel=0.012)
    # the counter's front of upright boards, a skirting, a rail
    n = 9
    for k in range(n):
        z = z0 + 0.06 + (z1 - z0 - 0.12) * (k + 0.5) / n
        board(p, at(x0 + 0.03, y(0.02), z), at(x0 + 0.03, y(0.96), z), (z1 - z0 - 0.12) / n - 0.006, 0.030, 'teal', up=(1, 0, 0), bevel=0.006)
    for h, wide in ((0.07, 0.13), (0.90, 0.10)):
        board(p, at(x0 + 0.005, y(h), z0 + 0.04), at(x0 + 0.005, y(h), z1 - 0.04), wide, 0.022, 'cream', up=(1, 0, 0), bevel=0.005)
    for z in (z0, z1):
        for k in range(4):
            h = 0.12 + 0.235 * k
            board(p, at(x0 + 0.05, y(h), z), at(x1 - 0.05, y(h), z), 0.228, 0.028, 'teal', up=(0, -1 if z == z0 else 1, 0), bevel=0.006)
        board(p, at(x0 + 0.03, y(0.99), z), at(x1, y(0.99), z), 0.11, 0.045, 'cream', bevel=0.008)
    # its top, three boards well oiled
    for k in range(3):
        x = 2.32 + 0.245 * k
        board(p, at(x, y(1.015), z0 - 0.10 if k == 0 else z0 + 0.05), at(x, y(1.015), z1 + 0.10 if k == 0 else z1 - 0.05), 0.242, 0.055, 'varnish', bevel=0.012)
    board(p, at(2.96, y(0.0), z0 + 0.05), at(2.96, y(0.99), z0 + 0.05), 0.03, 0.05, 'board')
    # the wall behind, and its shelves
    n = 11
    for k in range(n):
        z = z0 + (z1 - z0) * (k + 0.5) / n
        board(p, at(x1 + 0.02, y(0.0), z), at(x1 + 0.02, y(2.98), z), (z1 - z0) / n - 0.005, 0.030, 'teal' if k % 5 else 'board', up=(1, 0, 0), bevel=0.005)
    shelves = (1.12, 1.55, 1.98)
    for h in shelves:
        board(p, at(x1 - 0.14, y(h), z0 + 0.05), at(x1 - 0.14, y(h), z1 - 0.05), 0.27, 0.030, 'cream', bevel=0.005)
        for z in (z0 + 0.35, (z0 + z1) / 2, z1 - 0.35):
            board(p, at(x1 - 0.02, y(h - 0.16), z), at(x1 - 0.24, y(h - 0.02), z), 0.030, 0.022, 'iron', up=(0, 1, 0), bevel=0.0)
    goods(p, rng, x1 - 0.14, [y(h + 0.015) for h in shelves], z0, z1)
    # the roof: striped cloth over a frame
    low, high = at(1.74, y(2.36), 0), at(4.16, y(3.04), 0)
    across = np.linspace(z0 - 0.22, z1 + 0.22, 25)
    down = np.linspace(0, 1, 9)
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    top, under = [], []
    for s in down:
        a, b = [], []
        for z in across:
            ribs = math.sin(math.pi * ((z - z0 + 0.22) / (z1 - z0 + 0.44)) * 4) ** 2
            q = Vector((low.x + (high.x - low.x) * s, z, low.z + (high.z - low.z) * s - 0.065 * ribs * math.sin(math.pi * s) - 0.03 * math.sin(math.pi * s)))
            for row, off in ((a, 0.006), (b, -0.006)):
                v = bm.verts.new(q + Vector((0, 0, off)))
                v[own] = Vector((s * 2.5, z - z0 + 0.22, 0))
                row.append(v)
        top.append(a)
        under.append(b)
    for r in range(len(down) - 1):
        for c in range(len(across) - 1):
            bm.faces.new((top[r][c], top[r][c + 1], top[r + 1][c + 1], top[r + 1][c])[::-1])
            bm.faces.new((under[r][c], under[r][c + 1], under[r + 1][c + 1], under[r + 1][c]))
    bm.normal_update()
    if top[4][12].normal.z < 0:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    p.add(bm, 'awning', 'all', smooth=60, open_=True)
    # its hem in scallops
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    fine = np.linspace(across[0], across[-1], 97)
    rows = []
    for t in (0.0, 0.5, 1.0):
        row = []
        for z in fine:
            u = ((z - across[0]) / 0.21) % 1.0
            long = 0.13 + 0.065 * math.sqrt(max(0.0, 1 - (2 * u - 1) ** 2))
            v = bm.verts.new((low.x + 0.012 * math.sin(z * 9) * t, z, low.z - long * t))
            v[own] = Vector((0, z - z0 + 0.22, 0))
            row.append(v)
        rows.append(row)
    for a, b in zip(rows, rows[1:]):
        for c in range(len(fine) - 1):
            bm.faces.new((a[c], a[c + 1], b[c + 1], b[c]))
    bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.008)
    p.add(bm, 'awning', 'all', smooth=60)
    for z in (z0 - 0.02, (z0 + z1) / 2, z1 + 0.02):
        p.add(tube([at(1.80, y(2.33), z), at(4.10, y(2.985), z)], 0.024, 7), 'board', 'all', smooth=70)
    for x, h in ((1.80, 2.335), (4.08, 2.97)):
        p.add(tube([at(x, y(h), z0 - 0.20), at(x, y(h), z1 + 0.20)], 0.024, 7), 'board', 'all', smooth=70)
    for z in (z0, z1):
        p.add(tube([at(x0, y(1.92), z), at(1.82, y(2.32), z)], 0.018, 6), 'iron', 'all')
    # the board over it
    a, b, h0, h1 = 3.30, 5.90, y(2.44), y(2.93)
    board(p, at(1.90, (h0 + h1) / 2, a - 0.03), at(1.90, (h0 + h1) / 2, b + 0.03), h1 - h0 + 0.05, 0.035, 'board', up=(1, 0, 0), bevel=0.010)
    patch_of(SHOP, [at(1.878, h1, a), at(1.878, h1, b), at(1.878, h0, b), at(1.878, h0, a)], 'sign', p)
    for z in (3.6, 5.6):
        p.add(tube([at(1.92, h1 - 0.1, z), at(2.6, y(2.74), z)], 0.012, 5), 'iron', 'all')
    # the lantern's hook
    q = Vector(at(LANTERNS[1][0], LANTERNS[1][1] + 0.235, LANTERNS[1][2]))
    p.add(tube([q, q + Vector((0, 0, 0.40))], 0.007, 5), 'iron', 'all')
    counter_top(p, y(1.043))
    # notes on its front, a belt on its side
    c = at(x0 - 0.012, y(0.62), 5.30)
    patch_of(PRICES, [c + Vector((0.0, -0.11, 0.155)), c + Vector((0.0, 0.11, 0.155)), c + Vector((0.016, 0.115, -0.155)), c + Vector((0.010, -0.105, -0.155))], 'leaf', p)
    nail(p, c + Vector((0.004, 0, 0.135)), (1, 0, 0), 0.011, 'brass')
    belt(p, facing(at(3.18, y(0.55), z0 - 0.095), (0, -1, 0), (0, 0, 1)), 0.33)
    nail(p, at(3.18, y(0.94), z0 - 0.02), (0, -1, 0), 0.03, 'iron')
    # flags from the hut to the lamp
    a, b = at(1.90, y(2.95), z1 + 0.06), at(-1.42, y(2.62), 6.80)
    line = swag(a, b, 0.20, 22)
    p.add(tube(line, 0.006, 4), 'cord', 'all', smooth=80)
    for k in range(1, 21):
        q, ahead = line[k], (line[k + 1] - line[k - 1]).normalized()
        swing = 0.05 * math.sin(k * 1.7)
        side = Vector((-ahead.y, ahead.x, 0)) * swing
        flag = [q - ahead * 0.062, q + ahead * 0.062, q + side - Vector((0, 0, 0.17))]
        thick = Vector((-ahead.y, ahead.x, 0)) * 0.004
        p.add(rings([[v - thick for v in flag], [v + thick for v in flag]]), ('red', 'cream', 'teal', 'oilskin')[k % 4], 'all', bevel=0)
    lectern(p)


def jar(p, where, r, high, stuff, lid='cork'):
    m = place(where)
    p.add(lathe([(r * 0.92, 0), (r, 0.012), (r, high * 0.76), (r * 0.72, high * 0.88), (r * 0.70, high * 0.94), (r * 0.78, high * 0.96), (r * 0.02, high * 0.97)], 14), stuff, 'all', smooth=60, at=m)
    p.add(lathe([(r * 0.62, high * 0.93), (r * 0.68, high * 1.08), (r * 0.60, high * 1.10), (0.002, high * 1.10)], 12), lid, 'all', smooth=50, at=m)
    p.add(put(box(r * 0.95, 0.004, high * 0.30), at(0, 0, 0) + Vector((0, 0, 0))), 'edges', 'all', at=m @ place((r * 0.985, 0, high * 0.26), (0, 0, 90)))


def book(p, where, long, thick, high, stuff, turn=0, lean=0):
    m = place(where, (lean, 0, turn))
    p.add(put(box(thick, long, high), (0, 0, 0)), stuff, 'all', bevel=0.006, at=m)
    p.add(put(box(thick - 0.014, long * 0.98, high - 0.012), (0, 0.004, 0.006)), 'edges', 'all', at=m @ Matrix.Translation((0, 0.004, 0.002)))


def goods(p, rng, x, levels, z0, z1):
    z = z0 + 0.20
    k = 0
    # below: jars of what fish fancy
    while z < z1 - 0.18:
        r, high = rng.uniform(0.055, 0.078), rng.uniform(0.17, 0.25)
        jar(p, at(x + rng.uniform(-0.03, 0.03), levels[0], z), r, high, ('jar_a', 'jar_b', 'jar_c', 'jar_d', 'jar_b', 'jar_a')[k % 6], ('cork', 'brass')[k % 5 == 2])
        z += r * 2 + rng.uniform(0.02, 0.06)
        k += 1
    # in the middle: reels, floats in a row, lamp oil, a coil
    z = z0 + 0.22
    for s in range(3):
        reel(p, at(x, levels[1], z), 0.075, ('brass', 'copper', 'tin')[s])
        z += 0.21
    for s in range(6):
        c = at(x - 0.02, levels[1] + 0.075, z)
        p.add(put(ball(0.036, 0.036, 0.045, 10, 6), c), 'red', 'all', smooth=60)
        p.add(put(ball(0.0345, 0.0345, 0.045, 10, 6), c + Vector((0, 0, 0.010))), 'cream', 'all', smooth=60)
        p.add(tube([c + Vector((0, 0, -0.075)), c + Vector((0, 0, 0.095))], 0.005, 5), 'board_c', 'all')
        z += 0.085
    z += 0.06
    for s in range(3):
        m = place(at(x, levels[1], z), (0, 0, 30 * s))
        p.add(lathe([(0.062, 0), (0.066, 0.01), (0.066, 0.14), (0.050, 0.19), (0.018, 0.225), (0.018, 0.26), (0.010, 0.262)], 14), ('copper', 'tin', 'copper')[s], 'all', smooth=40, at=m)
        p.add(tube([m @ Vector((0.060, 0, 0.13)), m @ Vector((0.11, 0, 0.18)), m @ Vector((0.135, 0, 0.25))], [0.012, 0.008, 0.005], 6), ('copper', 'tin', 'copper')[s], 'all', smooth=60)
        p.add(tube([m @ Vector((-0.062, 0, 0.05)), m @ Vector((-0.115, 0, 0.09)), m @ Vector((-0.105, 0, 0.17)), m @ Vector((-0.050, 0, 0.19))], 0.007, 5), 'iron', 'all', smooth=60)
        z += 0.20
    # above: books, and a bottle with a sea in it
    z = z0 + 0.18
    for s in range(9):
        thick, high = rng.uniform(0.030, 0.058), rng.uniform(0.20, 0.27)
        book(p, at(x, levels[2], z), 0.17, thick, high, ('book_a', 'book_b', 'book_c', 'leather')[(s * 5 + s // 3) % 4], turn=90, lean=0)
        z += thick + 0.004
    c = at(x, levels[2] + 0.115, 4.72)
    m = Matrix.Translation(c) @ Matrix.Rotation(math.radians(-90), 4, 'X')
    p.add(lathe([(0.030, -0.27), (0.036, -0.265), (0.036, -0.25), (0.028, -0.24), (0.028, -0.17), (0.050, -0.12), (0.092, -0.05), (0.095, 0.0), (0.095, 0.17), (0.085, 0.19), (0.01, 0.185)], 18), 'jar_d', 'all', smooth=50, at=m)
    p.add(put(lathe([(0.024, 0), (0.028, 0.06), (0.002, 0.062)], 10), c + Vector((0, -0.262, 0)), (90, 0, 0)), 'cork', 'all', smooth=50)
    for s in (-0.02, 0.12):
        p.add(put(box(0.17, 0.028, 0.045), c + Vector((0, s, -0.115))), 'varnish', 'all', bevel=0.005)
    z = 5.18
    for s in range(4):
        roll = at(x, levels[2] + 0.035 + 0.060 * (s == 3), z + 0.075 * (s % 3) + (0.075 if s == 3 else 0))
        p.add(tube([roll + Vector((-0.12, 0, 0)), roll + Vector((0.12, 0, 0))], 0.034, 10), 'edges', 'all', smooth=50)
        p.add(tube([roll + Vector((-0.012, 0, 0)), roll + Vector((0.012, 0, 0))], 0.037, 10), 'scarf', 'all', smooth=50)
    glass_float(p, at(x, levels[2] + 0.095, 5.55), 0.095, 'float_g')
    # the chart on the wall under the shelves is hidden by the counter: it hangs at its side
    a, b = at(3.10, DECK + 1.95, 5.81), at(3.86, DECK + 1.95, 5.81)
    patch_of(TONIGHT, [b + Vector((0, 0, 0)), a + Vector((0, 0, 0)), a - Vector((0, 0, 0.57)), b - Vector((0, 0, 0.57))], 'leaf', p)
    p.add(rings([[q + Vector((0, 0.004 + off, 0)) for q in (a, b, b - Vector((0, 0, 0.57)), a - Vector((0, 0, 0.57)))] for off in (0, 0.006)]), 'edges', 'all')
    for h in (0.01, -0.58):
        p.add(tube([a + Vector((0.03, 0, h)), b + Vector((-0.03, 0, h))], 0.013, 7), 'varnish', 'all', smooth=60)
    p.add(tube([at(3.30, DECK + 1.96, 5.81), at(3.48, DECK + 2.12, 5.83), at(3.66, DECK + 1.96, 5.81)], 0.004, 4), 'cord', 'all')
    board(p, at(2.26, DECK + 2.13, 5.84), at(4.02, DECK + 2.13, 5.84), 0.07, 0.03, 'cream', up=(0, 1, 0))


def reel(p, where, r, stuff):
    """A reel on its foot, its axle along x."""
    c = Vector(where) + Vector((0, 0, r + 0.02))
    m = Matrix.Translation(c) @ Matrix.Rotation(math.radians(90), 4, 'Y')
    p.add(lathe([(r, -0.036), (r, -0.028), (r * 0.62, -0.024), (r * 0.62, 0.024), (r, 0.028), (r, 0.036), (r * 0.9, 0.040), (0.001, 0.042)], 20), stuff, 'all', smooth=35, at=m)
    p.add(lathe([(r * 0.86, -0.022), (r * 0.86, 0.022)], 18), 'cord', 'all', at=m)
    p.add(put(box(0.05, 0.10, 0.022), Vector(where)), 'iron', 'all', bevel=0.004)
    q = c + Vector((0.050, 0, 0))
    p.add(tube([q, q + Vector((0.004, r * 0.55, r * 0.45))], 0.007, 5), 'iron', 'all')
    p.add(put(ball(0.015, n=8, m=5), q + Vector((0.018, r * 0.55, r * 0.45))), 'varnish', 'all', smooth=80)


def counter_top(p, h):
    # the scales: a beam on a pillar, two pans
    c = Vector(at(2.58, h, 5.22))
    p.add(lathe([(0.135, 0), (0.135, 0.018), (0.10, 0.034), (0.040, 0.050), (0.020, 0.09), (0.028, 0.12), (0.016, 0.15), (0.014, 0.40), (0.026, 0.43), (0.016, 0.46), (0.010, 0.52), (0.020, 0.545), (0.002, 0.57)], 16), 'brass', 'all', smooth=50, at=place(c))
    a, b = c + Vector((0, -0.29, 0.475)), c + Vector((0, 0.29, 0.445))
    p.add(tube(smooth_line([a, a.lerp(b, 0.25) + Vector((0, 0, 0.030)), a.lerp(b, 0.5) + Vector((0, 0, 0.012)), a.lerp(b, 0.75) + Vector((0, 0, 0.030)), b], 4), [0.006 + 0.007 * math.sin(math.pi * k / 16) for k in range(17)], 6), 'brass', 'all', smooth=70)
    for q, load in ((a, True), (b, False)):
        pan = q - Vector((0, 0, 0.29))
        for k in range(3):
            t = TAU * k / 3 + 0.5
            p.add(tube([q, pan + Vector((0.105 * math.cos(t), 0.105 * math.sin(t), 0.01))], 0.0028, 3), 'brass', 'all')
        p.add(lathe([(0.002, -0.022), (0.075, -0.012), (0.116, 0.012), (0.120, 0.016), (0.112, 0.014), (0.07, -0.004), (0.002, -0.014)], 20), 'brass', 'all', smooth=60, at=place(pan))
        if load:
            for k in range(3):
                p.add(lathe([(0.020 + 0.006 * k, 0), (0.022 + 0.006 * k, 0.035 + 0.01 * k), (0.008, 0.042 + 0.01 * k), (0.012, 0.056 + 0.01 * k), (0.001, 0.060 + 0.01 * k)], 10), 'iron', 'all', smooth=40, at=place(pan + Vector((0.045 * math.cos(2.1 * k), 0.045 * math.sin(2.1 * k), -0.006))))
    # pearls in a dish
    d = Vector(at(2.50, h, 4.12))
    p.add(lathe([(0.055, 0), (0.060, 0.012), (0.105, 0.045), (0.112, 0.050), (0.104, 0.050), (0.055, 0.018), (0.002, 0.016)], 20), 'copper', 'all', smooth=60, at=place(d))
    rng = random.Random(2)
    for k in range(26):
        t, r = rng.uniform(0, TAU), 0.078 * math.sqrt(rng.random())
        p.add(ball(rng.uniform(0.011, 0.017), n=8, m=6), 'pearl', 'all', smooth=180, at=Matrix.Translation(d + Vector((r * math.cos(t), r * math.sin(t), 0.034 + 0.030 * (1 - r / 0.08)))))
    # the ledger, a bell, the lures to choose from in a tray
    m = place(at(2.56, h, 4.62), (0, 0, 90 - 8))
    pages(p, m, 0.20, 0.27, 0.035, False)
    q = Vector(at(2.42, h, 5.66))
    p.add(lathe([(0.050, 0), (0.050, 0.010), (0.044, 0.014), (0.040, 0.040), (0.022, 0.058), (0.006, 0.064), (0.006, 0.076), (0.001, 0.080)], 16), 'brass', 'all', smooth=50, at=place(q))
    t = Vector(at(2.66, h, 3.72))
    p.add(put(box(0.24, 0.32, 0.012), t), 'varnish', 'all', bevel=0.003)
    for s in (-1, 1):
        p.add(put(box(0.24, 0.012, 0.035), t + Vector((0, s * 0.16, 0))), 'varnish', 'all', bevel=0.003)
        p.add(put(box(0.012, 0.32, 0.035), t + Vector((s * 0.12, 0, 0))), 'varnish', 'all', bevel=0.003)
    for k in range(3):
        e = t + Vector((0.0, -0.10 + 0.10 * k, 0.030))
        if k == 0:
            p.add(ball(0.026, n=12, m=8), 'jar_a', 'all', smooth=180, at=Matrix.Translation(e))
        elif k == 1:
            p.add(put(ball(0.030, 0.018, 0.006, 12, 6), e), 'tin', 'all', smooth=180)
        else:
            p.add(put(box(0.045, 0.035, 0.030), e - Vector((0, 0, 0.014)), (0, 0, 25)), 'cork', 'all', bevel=0.006)


def pages(p, m, wide, high, thick, drawn=True):
    """An open book that lies on z = 0, its foot towards -y: a cover, and leaves that swell to both sides."""
    p.add(put(box(2 * wide + 0.03, high + 0.03, 0.012), (0, 0, 0)), 'leather', 'all', bevel=0.004, at=m)
    n = 10
    swell = lambda u: thick * (0.35 + 0.65 * math.sin(math.pi * min(1, 0.10 + 0.82 * u)) ** 0.7) * (1 - 0.45 * u)
    for s in (-1, 1):
        rows = []
        for k in range(n + 1):
            u = k / n
            x, z = s * (0.002 + wide * u), 0.012 + swell(u)
            rows.append([(x, -high / 2, 0.012), (x, high / 2, 0.012), (x, high / 2, z), (x, -high / 2, z)])
        p.add(rings(rows), 'edges', 'all', smooth=50, at=m)
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        grid = []
        for k in range(n + 1):
            u = k / n
            row = []
            for t in np.linspace(0, 1, 5):
                v = bm.verts.new((s * (0.002 + wide * u * 0.985), high * (t - 0.5) * 0.985, 0.0135 + swell(u)))
                v[own] = Vector(((320 + s * 318 * u) / 1024, 1 - (888 - 440 * t) / 1024, 0)) if drawn else Vector((0.02 + 0.05 * u, 0.30 + 0.02 * t, 0))
                row.append(v)
            grid.append(row)
        for a, b in zip(grid, grid[1:]):
            for j in range(4):
                f = (a[j], b[j], b[j + 1], a[j + 1])
                bm.faces.new(f if s > 0 else f[::-1])
        p.add(bm, 'leaf', 'all', smooth=60, at=m, open_=True)


def lectern(p):
    c = Vector(at(ALBUM[0], DECK, ALBUM[1]))
    for turn in (0, 90):
        m = place(c, (0, 0, turn))
        rows = [((-0.30, 0.00), (-0.30, 0.05), (-0.16, 0.09), (-0.06, 0.20), (0.06, 0.20), (0.16, 0.09), (0.30, 0.05), (0.30, 0.00))]
        p.add(kit.slab(rows[0], 0.055), 'varnish', 'all', bevel=0.008, at=m)
    p.add(lathe([(0.050, 0.10), (0.056, 0.20), (0.034, 0.24), (0.052, 0.30), (0.036, 0.38), (0.030, 0.62), (0.050, 0.70), (0.034, 0.74), (0.060, 0.82), (0.066, 0.86)], 14), 'varnish', 'all', smooth=50, at=place(c))
    # its desk leans towards who comes from the middle: that is -x in here
    m = Matrix.Translation(c + Vector((0, 0, 0.96))) @ Matrix.Rotation(math.radians(-90), 4, 'Z') @ Matrix.Rotation(math.radians(27), 4, 'X')
    p.add(put(box(0.76, 0.50, 0.030), (0, 0, -0.03)), 'varnish', 'all', bevel=0.008, at=m)
    p.add(put(box(0.76, 0.028, 0.055), (0, -0.25, -0.02)), 'varnish', 'all', bevel=0.006, at=m)
    p.add(put(box(0.16, 0.16, 0.10), (0, 0, -0.12)), 'varnish', 'all', bevel=0.008, at=m)
    pages(p, m, 0.32, 0.44, 0.050)
    # a ribbon, a pen, a candle in a jar
    p.add(tube([m @ Vector((0.01, 0.10, 0.045)), m @ Vector((0.015, -0.18, 0.040)), m @ Vector((0.02, -0.262, 0.030)), m @ Vector((0.03, -0.30, -0.06))], [0.007] * 4, 4, flat=0.2), 'scarf', 'all')
    q = m @ Vector((-0.42, 0.10, 0.0))
    p.add(put(box(0.13, 0.13, 0.016), (-0.40, 0.12, -0.035)), 'varnish', 'all', bevel=0.004, at=m)
    q = m @ Vector((-0.415, 0.12, 0.0))
    p.add(lathe([(0.030, -0.02), (0.032, 0.0), (0.028, 0.075), (0.020, 0.082), (0.004, 0.080)], 12), 'wax', 'all', smooth=50, at=place(q))
    p.add(lathe([(0.002, 0.078), (0.010, 0.095), (0.007, 0.115), (0.001, 0.140)], 8), 'lit', 'all', smooth=80, at=place(q))


# ---- the neck

def neck(p):
    rng = random.Random(12)
    r = 3.12
    front, back = -7.86, -8.16
    # the wall of upright boards with a door in it
    door, tall = 0.62, 1.86
    n = 15
    for k in range(n):
        x = -r + 2 * r * (k + 0.5) / n
        wide = 2 * r / n
        edge = math.sqrt(max(0.05, r * r - (abs(x) + wide / 2) ** 2)) if abs(x) + wide / 2 < r else 0.35
        for z, up, stuff in ((front - 0.05, 1, 'board' if k % 3 else 'board_b'), (back + 0.05, -1, 'teal')):
            if abs(x) < door + 0.02:
                over = DECK + tall
                board(p, at(x, over, z), at(x, edge, z), wide - 0.010, 0.055, stuff, up=(0, up, 0), bevel=0.008)
                board(p, at(x, -edge, z), at(x, DECK - 0.02, z), wide - 0.010, 0.055, stuff, up=(0, up, 0), bevel=0.008)
            else:
                board(p, at(x, -edge, z), at(x, edge, z), wide - 0.010, 0.055, stuff, up=(0, up, 0), bevel=0.008)
    # behind it, where the boards end in steps
    p.add(rings([[at(3.10 * math.cos(TAU * i / 40), 3.10 * math.sin(TAU * i / 40), z) for i in range(40)] for z in (-8.05, -7.965)]), 'post', 'all')
    # a hoop round it, of cork and brass, against the glass
    ring = [at((r + 0.02) * math.cos(TAU * i / 48), (r + 0.02) * math.sin(TAU * i / 48), -8.0) for i in range(48)]
    p.add(ring_of(ring, 0.10, 8, 0.5), 'cork', 'all', smooth=60)
    for z in (front + 0.02, back - 0.02):
        p.add(ring_of([at((r - 0.10) * math.cos(TAU * i / 48), (r - 0.10) * math.sin(TAU * i / 48), z) for i in range(48)], 0.035, 6), 'brass', 'all', smooth=60)
        for i in range(24):
            a = TAU * (i + 0.5) / 24
            nail(p, at((r - 0.10) * math.cos(a), (r - 0.10) * math.sin(a), z + (0.035 if z > -8 else -0.035)), (0, 1 if z > -8 else -1, 0), 0.024, 'brass')
    # the door: five boards with a round head, straps, a porthole
    for face, z in ((1, front + 0.015), (-1, back - 0.015)):
        for k in range(5):
            x = -door + 0.248 * (k + 0.5)
            head = 0.20 * (1 - ((abs(x)) / door) ** 2)
            board(p, at(x, DECK + 0.03, z), at(x, DECK + tall - 0.22 + head, z), 0.240, 0.050, 'red', up=(0, face, 0), bevel=0.008)
        arch = [at(door + 0.05, DECK, z + 0.02 * face)] + [at((door + 0.05) * math.cos(math.pi * i / 12), DECK + tall - 0.24 + 0.27 * math.sin(math.pi * i / 12), z + 0.02 * face) for i in range(13)] + [at(-door - 0.05, DECK, z + 0.02 * face)]
        p.add(tube(arch, 0.062, 4, 3.0), 'varnish', 'all', smooth=40)
        for y in (0.38, 1.42):
            board(p, at(-door + 0.03, DECK + y, z + 0.035 * face), at(door - 0.20, DECK + y, z + 0.035 * face), 0.070, 0.014, 'iron', up=(0, face, 0), bevel=0.003, taper=0.45)
            for k in range(4):
                nail(p, at(-door + 0.10 + 0.24 * k, DECK + y, z + 0.043 * face), (0, face, 0), 0.016, 'brass')
        c = Vector(at(0.0, DECK + 1.36, z + 0.03 * face))
        m = facing(c, (0, face, 0))
        p.add(lathe([(0.185, -0.01), (0.180, 0.022), (0.150, 0.030), (0.140, 0.004)], 24), 'brass', 'all', smooth=40, at=m)
        p.add(lathe([(0.150, 0.004), (0.10, 0.012), (0.001, 0.016)], 20), 'day' if face > 0 else 'lit', 'all', smooth=60, at=m)
        for k in range(8):
            a = TAU * (k + 0.5) / 8
            nail(p, m @ Vector((0.166 * math.cos(a), 0.166 * math.sin(a), 0.026)), (0, face, 0), 0.012, 'iron')
        c = Vector(at(door - 0.13, DECK + 0.92, z + 0.03 * face))
        p.add(put(box(0.075, 0.014, 0.22), c - Vector((0, 0, 0.11))), 'brass', 'all', bevel=0.005)
        p.add(ball(0.034, n=12, m=8), 'brass', 'all', smooth=180, at=Matrix.Translation(c + Vector((0, 0.050 * face, 0.02))))
    # the lantern's bracket beside it
    hook = Vector(at(LANTERNS[3][0], LANTERNS[3][1] + 0.235, LANTERNS[3][2]))
    wall = Vector(at(LANTERNS[3][0], LANTERNS[3][1] + 0.02, front))
    p.add(put(box(0.07, 0.02, 0.20), wall - Vector((0, 0, 0.06))), 'iron', 'all', bevel=0.004)
    p.add(tube(smooth_line([wall, wall.lerp(hook, 0.4) + Vector((0, 0, 0.10)), hook + Vector((0, 0, 0.05)), hook], 4), 0.011, 6), 'iron', 'all', smooth=70)
    # ribs of a ship against the glass, down to the floor
    foot = math.asin(DECK / (r - 0.02))
    for z in (-6.1, -4.0, -1.9):
        inner = [at((r - 0.10) * math.cos(foot + (math.pi - 2 * foot) * i / 28), (r - 0.10) * math.sin(foot + (math.pi - 2 * foot) * i / 28), z) for i in range(29)]
        p.add(tube(inner, 0.095, 4, 5.0), 'board_c', 'all', smooth=40)
        for i in range(2, 28, 4):
            a = foot + (math.pi - 2 * foot) * i / 28
            nail(p, at((r - 0.19) * math.cos(a), (r - 0.19) * math.sin(a), z), (math.cos(a), 0, -math.sin(a)), 0.018, 'brass')
    for a in (62, 90, 118):
        t = math.radians(a)
        board(p, at((r - 0.20) * math.cos(t), (r - 0.20) * math.sin(t), -7.8), at((r - 0.20) * math.cos(t), (r - 0.20) * math.sin(t), -1.85), 0.10, 0.045, 'board', up=at(-math.cos(t), -math.sin(t), 0))
    # lockers to both sides, to sit on
    for s in (-1, 1):
        x0, x1 = 1.98, 2.86
        for k, (a, b) in enumerate(((-7.7, -5.85), (-5.80, -3.92), (-3.87, -2.0))):
            for j in range(3):
                board(p, at(s * x0, DECK + 0.08 + 0.135 * j, a), at(s * x0, DECK + 0.08 + 0.135 * j, b), 0.130, 0.025, 'teal', up=(s, 0, 0), bevel=0.005)
            for z in (a + 0.04, b - 0.04):
                board(p, at(s * (x0 - 0.012), DECK, z), at(s * (x0 - 0.012), DECK + 0.42, z), 0.075, 0.020, 'cream', up=(s, 0, 0), bevel=0.004)
            for j in range(3):
                x = x0 - 0.04 + 0.30 * (j + 0.5)
                board(p, at(s * x, DECK + 0.445, a), at(s * x, DECK + 0.445, b), 0.292, 0.035, 'varnish', bevel=0.007)
            m = Vector(at(s * (x0 - 0.026), DECK + 0.30, (a + b) / 2))
            p.add(ring_of([m + Vector((-s * -0.012, 0.035 * math.cos(TAU * i / 12), -0.03 + 0.035 * math.sin(TAU * i / 12))) for i in range(12)], 0.006, 5), 'brass', 'all', smooth=80)
    seat = DECK + 0.465
    boots(p, at(2.18, seat, -2.40), -70, 'leather')
    boots(p, at(-2.28, DECK, -1.62), 100, 'oilskin')
    for k in range(3):
        c = at(-2.42, seat + 0.012 + 0.075 * k, -3.0)
        p.add(put(kit.lathe([(0.5, 0), (0.52, 0.035), (0.5, 0.07)], 24, 7.0, 0.72), c, (0, 0, 90 + 3 * k), (0.62, 0.62, 1)), ('blanket', 'navy', 'blanket')[k], 'all', smooth=60)
    crate(p, at(2.44, seat, -4.70), 0.50, 0.40, 0.28, 95)
    glass_float(p, at(2.40, seat + 0.33, -4.62), 0.12, 'float_b')
    coil(p, at(-2.38, seat, -5.0), 0.20, 6.3, 0.020)
    basket(p, at(-2.42, seat, -6.70), 0.22, 0.28)
    for k in range(4):
        jar(p, at(2.55 - 0.02 * k, seat, -6.3 - 0.20 * k), 0.065, 0.20 + 0.03 * (k % 2), ('jar_b', 'jar_a', 'jar_c', 'jar_d')[k])
    # coats on the ribs
    coat(p, 1, -4.0, 'oilskin', 1.0)
    coat(p, -1, -4.0, 'navy', 1.05)
    coat(p, -1, -6.1, 'oilskin', 0.95)
    hat(p, 1, -1.9)
    # a runner
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    for stuff, x, low, high in (('rug_b', 0.62, -6.6, -1.7), ('rug', 0.50, -6.45, -1.85)):
        rows = []
        bm = bmesh.new()
        for z in np.linspace(low, high, 24):
            wave = 0.006 * math.sin(z * 7) + 0.004 * math.sin(z * 17)
            lift = 0.012 + (0.006 if stuff == 'rug' else 0) + max(0, wave)
            rows.append([at(-x, DECK, z), at(x, DECK, z), at(x, DECK + lift, z), at(-x, DECK + lift, z)])
        p.add(rings(rows), stuff, 'all', smooth=60)
    for z in (-6.6, -1.7):
        for k in range(26):
            x = -0.60 + 1.2 * k / 25
            q = at(x, DECK + 0.006, z)
            p.add(tube([q, q + Vector((0.01 * math.sin(k * 3), 0.075 * (1 if z > -3 else -1), 0.0))], [0.008, 0.005], 4), 'edges', 'all')


def boots(p, where, turn, stuff):
    for s in (-1, 1):
        m = place(where, (0, 0, turn)) @ Matrix.Translation((0.075 * s, 0.02 * s, 0)) @ Matrix.Rotation(math.radians(6 * s), 4, 'Z')
        p.add(kit.loft([(0, -0.055, 0.0, 0.050, 0.135), (0, -0.055, 0.045, 0.052, 0.135), (0, -0.040, 0.085, 0.050, 0.110), (0, 0.010, 0.125, 0.048, 0.062), (0, 0.020, 0.20, 0.050, 0.055), (0, 0.018, 0.34, 0.060, 0.066),
                         (0, 0.018, 0.36, 0.064, 0.070), (0, 0.018, 0.355, 0.052, 0.058), (0, 0.018, 0.26, 0.048, 0.052)], 14, 2.4), stuff, 'all', smooth=50, at=m)
        p.add(kit.loft([(0, -0.055, -0.004, 0.056, 0.142), (0, -0.055, 0.020, 0.056, 0.142)], 14, 2.6), 'dark', 'all', at=m)


def coat(p, s, z, stuff, size):
    """An oilskin on a hook of a rib, on the side of +x or of -x."""
    a = math.radians(43)
    hook = Vector(at(s * 2.90 * math.cos(a), 2.90 * math.sin(a), z))
    p.add(tube([hook, hook + Vector((s * 0.07, 0, -0.02)), hook + Vector((s * 0.085, 0, 0.03))], 0.010, 5), 'brass', 'all')
    top = hook + Vector((s * 0.05, 0, -0.03))
    long = 0.98 * size
    rows = []
    for t, wide, deep in ((0.0, 0.045, 0.035), (0.05, 0.10, 0.06), (0.12, 0.21, 0.085), (0.30, 0.205, 0.095), (0.60, 0.235, 0.10), (1.0, 0.285, 0.115)):
        row = []
        for i in range(20):
            b = TAU * i / 20
            fold = 1 + 0.13 * t * math.cos(5 * b + s)
            row.append(top + Vector((s * 0.02 * t + deep * fold * math.cos(b), wide * fold * math.sin(b), -long * t)))
        rows.append(row)
    p.add(rings(rows), stuff, 'all', smooth=60)
    for side in (-1, 1):
        shoulder = top + Vector((0, 0.165 * side, -0.115 * long))
        p.add(tube(smooth_line([shoulder, shoulder + Vector((s * 0.02, 0.075 * side, -0.16)), shoulder + Vector((s * 0.035, 0.085 * side, -0.38)), shoulder + Vector((s * 0.04, 0.070 * side, -0.55))], 3), [0.060, 0.062, 0.062, 0.060, 0.058, 0.058, 0.060, 0.062, 0.064, 0.066], 10), stuff, 'all', smooth=70)
    p.add(tube([top + Vector((s * 0.05, 0.05, -0.02)), top + Vector((s * 0.075, 0.0, -0.05)), top + Vector((s * 0.05, -0.05, -0.02)), top + Vector((-s * 0.04, 0, 0.01)), top + Vector((s * 0.05, 0.05, -0.02))], 0.026, 6), stuff, 'all', smooth=70)
    for k in range(4):
        q = top + Vector((s * (0.105 + 0.012 * k), 0.018, -0.16 - 0.17 * k))
        p.add(button(0.016), 'brass', 'all', smooth=50, at=facing(q, (s, 0, 0)))
    if stuff == 'navy':
        p.add(tube(smooth_line([top + Vector((s * 0.07, 0.07, -0.04)), top + Vector((s * 0.11, 0.075, -0.25)), top + Vector((s * 0.125, 0.085, -0.55))], 4), 0.032, 6, flat=0.4), 'scarf', 'all', smooth=70)
        p.add(tube(smooth_line([top + Vector((s * 0.07, -0.06, -0.04)), top + Vector((s * 0.11, -0.065, -0.22)), top + Vector((s * 0.125, -0.07, -0.42))], 4), 0.032, 6, flat=0.4), 'scarf', 'all', smooth=70)


def hat(p, s, z):
    a = math.radians(40)
    c = Vector(at(s * 2.86 * math.cos(a), 2.86 * math.sin(a), z))
    m = facing(c, (s, 0, -0.35), (0, 0, 1))
    p.add(lathe([(0.20, 0.0), (0.205, 0.012), (0.13, 0.030), (0.118, 0.09), (0.085, 0.145), (0.001, 0.165)], 20, squash=1.15), 'oilskin', 'all', smooth=60, at=m)


# ---- building it

MESHES = {'deck': (boards, 44000, 2048), 'hut': (hut, 30000, 2048), 'neck': (neck, 26000, 2048)}


def soften(rows):
    """Less of the grain that chance leaves: each pixel with its neighbours, as far as they are like it."""
    for _ in range(3):
        total, weight = np.zeros_like(rows), np.zeros_like(rows)
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                other = np.roll(rows, (dx, dy), (0, 1))
                w = np.exp(-((np.sqrt(other + 1e-4) - np.sqrt(rows + 1e-4)) / 0.10) ** 2)
                total += other * w
                weight += w
        rows = total / weight
    return rows


def falls(meshes, folder):
    """How much of the moon, of the lanterns and of the sky gets where, each as the shader's own lights would give it: the square root of a quarter of it."""
    scene = bpy.context.scene
    world = bpy.data.worlds.new('falls')
    scene.world = world
    world.use_nodes = True
    sky = world.node_tree.nodes['Background'].inputs
    white = bpy.data.materials.new('white')
    n = kit.Nodes(white)
    out = n.new('ShaderNodeOutputMaterial')
    n.set(out.inputs['Surface'], n.new('ShaderNodeBsdfDiffuse', {'Color': (0.42, 0.42, 0.42)}).outputs[0])
    picture = n.new('ShaderNodeTexImage')
    n.tree.nodes.active = picture
    for obj in meshes:
        kit.dress(obj, white)
    sun = bpy.data.objects.new('moon', bpy.data.lights.new('moon', 'SUN'))
    sun.data.energy, sun.data.angle = math.pi, math.radians(3)
    sun.rotation_euler = at(*TO_MOON).to_track_quat('Z', 'Y').to_euler()
    scene.collection.objects.link(sun)
    lamps = []
    for where in LANTERNS:
        lamp = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'POINT'))
        # at two blocks' distance as bright as the shader has a lantern
        lamp.data.energy, lamp.data.shadow_soft_size = 0.82 * 4 * math.pi * math.pi * 4, 0.045
        lamp.location = at(*where)
        scene.collection.objects.link(lamp)
        lamps.append(lamp)
    scene.cycles.device = 'CPU'
    scene.cycles.samples = 96
    scene.cycles.use_denoising = False
    scene.cycles.max_bounces = 3
    scene.render.bake.margin = 8
    scene.render.bake.use_pass_direct = scene.render.bake.use_pass_indirect = True
    scene.render.bake.use_pass_color = False
    for obj in meshes:
        res = MESHES[obj.name.replace('_mesh', '')][2] // 2
        got = []
        for which in ('moon', 'lamps', 'sky'):
            sun.hide_render = which != 'moon'
            for lamp in lamps:
                lamp.hide_render = which != 'lamps'
            sky[0].default_value = (1, 1, 1, 1)
            sky[1].default_value = 1.0 if which == 'sky' else 0.0
            image = bpy.data.images.new('falls', res, res, float_buffer=True, is_data=True)
            picture.image = image
            kit.select([obj])
            bpy.ops.object.bake(type='DIFFUSE')
            pixels = np.empty(res * res * 4, dtype=np.float32)
            image.pixels.foreach_get(pixels)
            bpy.data.images.remove(image)
            got.append(pixels.reshape(res, res, 4)[:, :, 1])
            print('LOOK', obj.name, which, 'to', round(float(np.percentile(got[-1], 99)), 3), 'mean', round(float(got[-1].mean()), 3))
        rows = np.sqrt(np.clip(soften(np.stack(got, 2)), 0, 4) / 4)
        kit.keep(rows, f'{folder}/{obj.name.replace("_mesh", "")}_falls.png', False)


def build(assets, only, look, wanted):
    import build_fish
    kit.fresh()
    made = []
    for which, (model, faces, res) in MESHES.items():
        if wanted and which not in wanted:
            continue
        start = time.time()
        parts = kit.Parts(5)
        model(parts)
        mesh = parts.joined(which + '_mesh')
        had = build_fish.triangles(mesh)
        if only:
            build_fish.plain(mesh)
            print('LOOK', which, had, 'triangles')
        else:
            build_fish.thinned(mesh, faces)
            kit.unwrap(mesh, 0.0016, finer={'leaf': 2.4, 'sign': 1.7, 'post': 0.8, 'slimy': 0.5, 'dark': 0.5})
            maps = kit.bake_all(mesh, which, f'{assets}/textures/sea', res, 1.0, lean=res // 2)
            print('LOOK', which, had, '->', build_fish.triangles(mesh), 'triangles', round(time.time() - start, 1), 's')
            mesh['maps'] = maps
        made.append(mesh)
    if not only:
        falls(made, f'{assets}/textures/sea')
        for mesh in made:
            while mesh.data.color_attributes:
                mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
            for name in [a.name for a in mesh.data.attributes if a.name in ('Own', 'Paint')]:
                mesh.data.attributes.remove(mesh.data.attributes[name])
            kit.dress(mesh, kit.finished(mesh.name.replace('_mesh', '_done'), mesh['maps'].to_dict()))
    if look:
        views(look, 'q' if only else 'b')
    if only:
        return
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    for mesh in made:
        which = mesh.name.replace('_mesh', '')
        kit.dress(mesh, bpy.data.materials.new(which))
        mesh.vertex_groups.clear()
        kit.export(f'{assets}/es/sources/{which}.glb', [mesh])


def views(folder, mark):
    os.makedirs(folder, exist_ok=True)
    scene = bpy.context.scene
    for obj in [o for o in bpy.data.objects if o.type == 'LIGHT']:
        bpy.data.objects.remove(obj)
    kit.studio(False)
    scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0.10, 0.16, 0.30, 1)
    scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.8
    for obj in [o for o in bpy.data.objects if o.type == 'LIGHT']:
        bpy.data.objects.remove(obj)
    for where in LANTERNS:
        lamp = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'POINT'))
        lamp.data.energy, lamp.data.color, lamp.data.shadow_soft_size = 110, (1, 0.62, 0.30), 0.06
        lamp.location = at(*where)
        scene.collection.objects.link(lamp)
    sun = bpy.data.objects.new('moon', bpy.data.lights.new('moon', 'SUN'))
    sun.data.energy, sun.data.color = 1.4, (0.6, 0.75, 1)
    sun.rotation_euler = at(*TO_MOON).to_track_quat('Z', 'Y').to_euler()
    scene.collection.objects.link(sun)
    eye = DECK + 1.62
    for shot, a, b, lens in (('enter', (0, eye, 0.2), (0, eye - 0.25, 6), 20), ('counter', (0.4, eye, 4.4), (3.2, DECK + 1.25, 4.7), 22), ('album', (-1.3, eye, 4.6), (-3.2, DECK + 0.85, 4.6), 24),
                             ('neck', (0, eye, -0.6), (0, DECK + 1.1, -8), 20), ('boat', (3.6, 1.5, 15.5), (-0.6, 1.1, 6), 24), ('back', (-0.2, eye, 12.6), (0.3, DECK + 1.2, 4), 24)):
        kit.shoot(f'{folder}/pier_{mark}_{shot}.png', at(*a), at(*b), lens, (960, 600), 32)


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:]
    kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/fishing'))
    try:
        build(os.path.abspath(args[0]), bool(os.environ.get('ONLY')), os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK']), args[1:])
    except Exception:
        import traceback
        for line in traceback.format_exc().splitlines()[-9:]:
            print('LOOK', line)
