"""blender -b --factory-startup --python crowd.py -- <assets folder> [<preview folder>] [quick]: those who come to listen, the notes, and
what is thrown.

Each thing stands about its own origin, its front to -y, and shares one set of pictures with the others. The sky, the beams and the
strings of light have no picture: their shaders draw them.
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

import kit
from kit import ball, between, dye, flesh, lathe, lerp, loft, moved, paint, petal, place, put, rings, spread, toward, tube

rng = random.Random(5)

dye('mudskin', (1, 1, 1), vein=(0.55, 0.50, 0.45), dirt=(0.30, 0.24, 0.20), rough=0.55, kind='skin', spots=9.0, spotted=0.45, warts=16.0, bump=0.12, scale=2.0, wear=0.25)
dye('flesh', (0.86, 0.74, 0.56), vein=(0.66, 0.50, 0.34), edge=(0.98, 0.92, 0.80), dirt=(0.32, 0.21, 0.12), rough=0.7, bump=0.15, scale=2.0)
dye('cap', (0.66, 0.095, 0.035), vein=(0.44, 0.040, 0.018), edge=(0.92, 0.36, 0.16), dirt=(0.18, 0.016, 0.008), rough=0.34, bump=0.08, scale=2.0)
dye('spot', (0.92, 0.86, 0.72), edge=(1.0, 0.97, 0.90), rough=0.7, bump=0.25)
dye('gills', (0.84, 0.70, 0.50), vein=(0.50, 0.35, 0.20), dirt=(0.30, 0.17, 0.08), rough=0.8, bump=0.3)
dye('wing', (0.050, 0.250, 0.230), vein=(0.080, 0.110, 0.360), edge=(0.30, 0.66, 0.48), dirt=(0.010, 0.050, 0.060), rough=0.20, metal=0.35, bump=0.05)
dye('dark', (0.060, 0.042, 0.055), vein=(0.03, 0.02, 0.03), edge=(0.24, 0.18, 0.20), rough=0.45, bump=0.1)
dye('eye', (0.94, 0.92, 0.86), rough=0.10, bump=0.0, clear=True)
dye('black', (0.004, 0.004, 0.005), rough=0.06, bump=0.0, clear=True)
dye('spark', (1.0, 1.0, 1.0), rough=0.2, kind='glow', glow=0.6, clear=True)
dye('mouth', (0.36, 0.030, 0.050), rough=0.4, bump=0.05, clear=True)
dye('tongue', (0.85, 0.22, 0.26), rough=0.4, bump=0.1, clear=True)
dye('leaf', (0.13, 0.30, 0.055), vein=(0.07, 0.18, 0.03), edge=(0.34, 0.52, 0.16), rough=0.6, bump=0.2)
dye('pale', (0.80, 0.78, 0.72), vein=(0.52, 0.50, 0.46), edge=(1.0, 0.98, 0.92), rough=0.55, bump=0.2)
dye('scarf', (0.62, 0.050, 0.120), vein=(0.90, 0.72, 0.30), rough=0.9, kind='stripes', period=0.09, axis='X', bump=0.3)
dye('snow', (0.93, 0.90, 0.90), vein=(0.80, 0.74, 0.78), edge=(1.0, 1.0, 1.0), rough=0.45, bump=0.05, clear=True)
dye('pollen', (1.0, 0.70, 0.14), rough=0.6, kind='glow', glow=0.35, clear=True)
dye('light', (1.0, 1.0, 1.0), rough=0.3, kind='glow', glow=1.0, clear=True)
dye('ring', (0.95, 0.93, 0.88), rough=0.3, kind='glow', glow=0.35, clear=True)
dye('glass', (0.72, 0.76, 0.84), vein=(0.62, 0.66, 0.76), edge=(1.0, 1.0, 1.0), rough=0.07, metal=1.0, bump=0.0)
dye('gold', (0.90, 0.58, 0.16), edge=(1.0, 0.86, 0.50), rough=0.24, metal=1.0, bump=0.04)
dye('tomato', (0.70, 0.030, 0.018), vein=(0.50, 0.014, 0.010), edge=(0.95, 0.25, 0.14), rough=0.20, bump=0.05)
dye('rose', (0.80, 0.020, 0.060), vein=(0.52, 0.008, 0.030), edge=(1.0, 0.24, 0.30), rough=0.5, bump=0.05)
dye('stem', (0.080, 0.210, 0.035), edge=(0.24, 0.42, 0.12), rough=0.6, bump=0.15)


def eyes(parts, at, r, out=0.0, look=0.0):
    """Two round eyes at (+-x, y, z), wide open."""
    for s in (1, -1):
        m = place((s * at[0], at[1], at[2]), (look, 0, s * out))
        parts.add(ball(r, n=16, m=10), 'eye', 'root', at=m, smooth=180)
        parts.add(ball(r * 0.56, r * 0.24, r * 0.60, 14, 8), 'black', 'root', at=m @ place((-s * r * 0.10, -r * 0.84, 0)), smooth=180)
        parts.add(ball(r * 0.17, r * 0.07, r * 0.17, 8, 5), 'spark', 'root', at=m @ place((r * 0.16, -r * 1.08, r * 0.26)))


def grin(parts, middle, wide, deep, y):
    """An open laughing mouth with a tongue in it, set on the skin."""
    m = place((0, y, middle), (-6, 0, 0))
    shape = lambda k: [Vector((wide * k * math.cos(a), 0, deep * k * (math.sin(a) if math.sin(a) < 0 else 0.25 * math.sin(a)))) for a in spread(0, 2 * math.pi, 23)[:-1]]
    parts.add(moved(rings([shape(1.0), [p + Vector((0, 0.05, 0)) for p in shape(0.9)]]), m), 'mouth', 'root', smooth=40)
    parts.add(ball(wide * 0.52, 0.030, deep * 0.42, 12, 7), 'tongue', 'root', at=m @ place((0, -0.004, -deep * 0.58)), smooth=180)


def mudling(parts):
    """A lump of the swamp with a seedling on its head."""
    forms = [put(ball(0.270, 0.240, 0.250, 24, 14), (0, 0, 0.250)), put(ball(0.225, 0.205, 0.200, 24, 14), (0, -0.01, 0.440))]
    body, _ = flesh(forms, 0.018, 7, 1000)
    colour = lambda p, n: lerp(lerp((0.200, 0.115, 0.052), (0.330, 0.215, 0.090), between(0.2, 0.6, p.z)), (0.62, 0.48, 0.24), between(-0.10, -0.22, p.y) * between(0.52, 0.25, p.z))
    parts.add(paint(body, colour), 'mudskin', 'root', smooth=180)
    eyes(parts, (0.095, -0.165, 0.520), 0.072, 14, 4)
    grin(parts, 0.385, 0.100, 0.075, -0.222)
    for s in (1, -1):
        parts.add(paint(put(ball(0.090, 0.125, 0.050, 12, 8), (s * 0.120, -0.075, 0.045)), colour), 'mudskin', 'root', smooth=180)
    parts.add(tube([(0, 0.02, 0.62), (0.01, 0.02, 0.70), (0.0, 0.01, 0.76)], [0.016, 0.012, 0.010], 6), 'leaf', 'root', smooth=80)
    for s in (1, -1):
        petal(parts, (0, 0.01, 0.755), (s, -0.15, 0.45), (0, 0, 1), 0.20, 0.11, 'leaf', 'root', 0.3, lift=0.2, curl=0.35, cup=0.3)
        petal(parts, (0, 0.012, 0.753), (s, -0.15, 0.43), (0, 0, -1), 0.20, 0.11, 'leaf', 'root', 0.3, lift=-0.2, curl=-0.35, cup=-0.3)


def shroom(parts):
    """A mushroom who came with a scarf."""
    parts.add(lathe([(0.02, 0.0), (0.165, 0.004), (0.200, 0.05), (0.196, 0.16), (0.165, 0.30), (0.150, 0.42), (0.150, 0.50)], 26, wave=lambda a: 1 + 0.02 * math.sin(3 * a)), 'flesh', 'root', smooth=80)
    eyes(parts, (0.075, -0.128, 0.375), 0.056, 16)
    grin(parts, 0.268, 0.070, 0.060, -0.168)
    top = [(0.10, 0.445), (0.33, 0.430), (0.385, 0.455), (0.390, 0.500), (0.350, 0.590), (0.260, 0.680), (0.140, 0.735), (0.001, 0.750)]
    parts.add(lathe(top, 30, wave=lambda a: 1 + 0.03 * math.sin(4 * a + 0.5)), 'cap', 'root', smooth=60)
    parts.add(lathe([(0.12, 0.425), (0.345, 0.440), (0.345, 0.446), (0.12, 0.45)], 30, wave=lambda a: 1 + 0.02 * math.sin(30 * a)), 'gills', 'root', smooth=30)
    for ring, count, size in ((0.0, 1, 0.060), (0.17, 5, 0.045), (0.295, 8, 0.036)):
        for i in range(count):
            a = 2 * math.pi * (i + rng.uniform(-0.2, 0.2)) / count + ring * 9
            z = 0.752 if ring == 0 else 0.722 if ring < 0.2 else 0.652
            at = Vector((ring * math.cos(a), ring * math.sin(a), z))
            up = Vector((math.cos(a) * ring * 2.4, math.sin(a) * ring * 2.4, 1))
            k = size * rng.uniform(0.8, 1.2)
            parts.add(lathe([(k, -0.008), (k * 0.9, 0.008), (k * 0.5, 0.015), (0.001, 0.017)], 10), 'spot', 'root', at=toward(at, at + up), smooth=60)
    hoop = [Vector((0.186 * math.cos(a), 0.186 * math.sin(a), 0.195 + 0.012 * math.sin(2 * a))) for a in spread(0, 2 * math.pi, 27)]
    parts.add(tube(hoop, 0.034, 8), 'scarf', 'root', smooth=80)
    parts.add(tube([(0.10, -0.175, 0.19), (0.115, -0.215, 0.12), (0.110, -0.222, 0.03)], [0.030, 0.040, 0.046], 8, flat=0.35), 'scarf', 'root', smooth=80)


def beetle(parts):
    """A beetle in its best shell."""
    parts.add(put(ball(0.235, 0.250, 0.290, 26, 16), (0, 0.020, 0.300)), 'dark', 'root', smooth=180)
    for s in (1, -1):
        half = ball(0.262, 0.275, 0.320, 28, 18)
        bmesh.ops.bisect_plane(half, geom=half.verts[:] + half.edges[:] + half.faces[:], plane_co=(s * 0.008, 0, 0), plane_no=(-s, 0, 0), clear_outer=True)
        bmesh.ops.bisect_plane(half, geom=half.verts[:] + half.edges[:] + half.faces[:], plane_co=(0, -0.02, 0), plane_no=(0, -1, 0.10), clear_outer=True)
        parts.add(put(half, (s * 0.006, 0.025, 0.310), (4, 0, s * -4)), 'wing', 'root', smooth=180, open_=True)
    parts.add(put(ball(0.165, 0.145, 0.135, 20, 12), (0, -0.115, 0.560)), 'dark', 'root', smooth=180)
    eyes(parts, (0.082, -0.205, 0.585), 0.066, 18)
    grin(parts, 0.500, 0.058, 0.048, -0.245)
    for s in (1, -1):
        parts.add(tube([(s * 0.06, -0.13, 0.67), (s * 0.12, -0.18, 0.79), (s * 0.20, -0.17, 0.86)], [0.012, 0.009, 0.007], 6), 'dark', 'root', smooth=80)
        parts.add(ball(0.030, n=10, m=7), 'pollen', 'root', at=place((s * 0.205, -0.168, 0.872)), smooth=180)
        parts.add(put(ball(0.075, 0.110, 0.040, 12, 8), (s * 0.110, -0.090, 0.036)), 'dark', 'root', smooth=180)
        for y, z in ((-0.02, 0.22), (0.06, 0.16)):
            parts.add(tube([(s * 0.20, y, z), (s * 0.30, y - 0.05, z - 0.02), (s * 0.31, y - 0.07, z - 0.12)], [0.020, 0.016, 0.010], 6), 'dark', 'root', smooth=80)
    # its belly shows in front, lighter
    parts.add(put(ball(0.175, 0.060, 0.215, 20, 12), (0, -0.205, 0.285)), 'flesh', 'root', smooth=180)


def arm(parts):
    """An arm that hangs from its shoulder at the origin, straight down: the crowd's is one for all."""
    parts.add(tube([(0, 0, 0.0), (0, -0.006, -0.10), (0, -0.012, -0.21)], [0.030, 0.026, 0.022], 8), 'dark', 'root', smooth=80)
    parts.add(ball(0.040, 0.036, 0.042, 12, 8), 'dark', 'root', at=place((0, -0.014, -0.235)), smooth=180)
    for i in range(3):
        a = (i - 1) * 0.55
        parts.add(tube([(0, -0.014, -0.255), (math.sin(a) * 0.045, -0.018, -0.255 - math.cos(a) * 0.045)], [0.016, 0.013], 6), 'dark', 'root', smooth=80)


def wand(parts):
    """A reed that glows, held at the origin."""
    parts.add(tube([(0, 0, -0.05), (0, 0, 0.05)], [0.013, 0.013], 7), 'stem', 'root', smooth=80)
    parts.add(tube([(0, 0, 0.05), (0, 0, 0.16), (0, 0, 0.33), (0, 0, 0.36)], [0.019, 0.021, 0.019, 0.006], 9), 'light', 'root', smooth=80)


def flower(parts, count, long, wide, open_, material, at=0.0, size=0.02, rows=5, curl=0.0):
    for i in range(count):
        a = 2 * math.pi * (i + at) / count
        out = Vector((math.cos(a), math.sin(a), 0))
        way = out * math.sin(open_) + Vector((0, 0, math.cos(open_)))
        face = Vector((0, 0, math.sin(open_))) - out * math.cos(open_)
        root = out * size
        petal(parts, root, way, -face, long, wide, material, 'root', rng.random(), lift=0.10, curl=0.24 + curl, cup=0.55, rows=rows)
        petal(parts, root + face * 0.002, way, face, long, wide, material, 'root', rng.random(), lift=-0.10, curl=-0.24 - curl, cup=-0.55, rows=rows)


def bud(parts):
    """A note: a water lily that has not opened yet, light at its tip."""
    parts.add(lathe([(0.02, -0.030), (0.085, -0.010), (0.118, 0.040), (0.112, 0.110), (0.070, 0.190), (0.018, 0.245), (0.001, 0.252)], 20, wave=lambda a: 1 + 0.05 * math.cos(5 * a)), 'snow', 'root', smooth=80)
    flower(parts, 5, 0.225, 0.150, math.radians(18), 'snow', 0.0, 0.060)
    flower(parts, 5, 0.130, 0.110, math.radians(40), 'leaf', 0.5, 0.060, 4)
    parts.add(ball(0.026, n=10, m=7), 'light', 'root', at=place((0, 0, 0.262)), smooth=180)


def bloom(parts):
    """The same, struck: open wide."""
    flower(parts, 9, 0.300, 0.115, math.radians(74), 'snow', 0.0, 0.040)
    flower(parts, 8, 0.250, 0.110, math.radians(50), 'snow', 0.5, 0.034)
    flower(parts, 6, 0.180, 0.090, math.radians(26), 'snow', 0.0, 0.026)
    parts.add(ball(0.045, 0.045, 0.032, 14, 9), 'pollen', 'root', at=place((0, 0, 0.040)), smooth=180)
    for i in range(12):
        a = 2.399 * i
        r = 0.018 + 0.030 * (i % 3) / 2
        parts.add(tube([(r * math.cos(a), r * math.sin(a), 0.05), (1.5 * r * math.cos(a), 1.5 * r * math.sin(a), 0.105)], [0.004, 0.007], 5), 'pollen', 'root')


def target(parts):
    """Where a string ends: a small pad with a ring of light on it, that is pressed. The game gives it its string's colour."""
    loops = [[Vector((r * math.cos(a) * (1 + 0.02 * math.sin(5 * a)), r * math.sin(a), z)) for a in [2 * math.pi * i / 36 for i in range(36)]] for r, z in ((0.10, -0.045), (0.235, -0.030), (0.262, 0.0), (0.258, 0.016), (0.236, 0.010), (0.02, 0.004))]
    parts.add(rings(loops), 'pale', 'root', smooth=50)
    for r, w in ((0.196, 0.013), (0.150, 0.005)):
        parts.add(tube([(r * math.cos(a), r * math.sin(a), 0.014) for a in spread(0, 2 * math.pi, 41)], w, 8), 'ring', 'root', smooth=80)


def pad(parts):
    """A leaf large enough to stand on."""
    loops = []
    for k, z in ((0.94, -0.045), (1.0, -0.004), (0.985, 0.022), (0.94, 0.012), (0.55, 0.002), (0.10, 0.006)):
        loops.append([Vector((0.46 * k * math.cos(a) * (1 + 0.025 * math.sin(6 * a)), 0.46 * k * math.sin(a), z)) for a in spread(math.radians(11), math.radians(349), 30)] + [Vector((0.46 * 0.06 * k, 0, z))])
    parts.add(rings(loops), 'leaf', 'root', smooth=50)


def mirrors(parts):
    """A ball of small mirrors that comes down for the songs one dances to."""
    parts.add(ball(0.485, n=30, m=20), 'dark', 'root', smooth=180)
    rows = 17
    for r in range(rows):
        b = math.pi * ((r + 0.5) / rows - 0.5)
        count = max(3, int(round(2 * rows * math.cos(b))))
        for i in range(count):
            a = 2 * math.pi * i / count
            out = Vector((math.cos(a) * math.cos(b), math.sin(a) * math.cos(b), math.sin(b)))
            out_ = (out + Vector((rng.uniform(-1, 1), rng.uniform(-1, 1), rng.uniform(-1, 1))) * 0.02).normalized()
            up = Vector((-math.cos(a) * math.sin(b), -math.sin(a) * math.sin(b), math.cos(b)))
            side = up.cross(out_)
            h, w = 0.5 * math.pi / rows * 0.44, 0.5 * 2 * math.pi * math.cos(b) / count * 0.46
            c = out * 0.497
            parts.add(rings([[c + side * x * w * k + up * y * h * k + out_ * z for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))] for k, z in ((1.0, -0.012), (1.0, 0.004), (0.90, 0.009))]), 'glass', 'root', smooth=20)
    parts.add(lathe([(0.06, 0.485), (0.075, 0.50), (0.06, 0.53), (0.02, 0.55)], 16), 'gold', 'root', smooth=50)
    parts.add(tube([(0, 0, 0.54), (0, 0, 3.4)], 0.014, 6), 'gold', 'root', smooth=80)


def tomato(parts):
    parts.add(lathe([(0.01, -0.095), (0.075, -0.088), (0.118, -0.040), (0.122, 0.020), (0.095, 0.070), (0.045, 0.085), (0.008, 0.070)], 24, wave=lambda a: 1 + 0.05 * math.cos(5 * a)), 'tomato', 'root', smooth=80)
    flower(parts, 5, 0.085, 0.030, math.radians(82), 'stem', 0.0, 0.006, 3)
    for v in (0,):
        parts.add(tube([(0, 0, 0.07), (0.008, 0, 0.115)], [0.009, 0.007], 6), 'stem', 'root')


def rose(parts):
    flower(parts, 5, 0.100, 0.100, math.radians(52), 'rose', 0.0, 0.012, 4)
    flower(parts, 4, 0.092, 0.085, math.radians(28), 'rose', 0.4, 0.010, 4)
    flower(parts, 3, 0.080, 0.070, math.radians(10), 'rose', 0.1, 0.006, 4)
    parts.add(tube([(0, 0, 0.0), (0.006, 0, -0.14), (-0.004, 0, -0.30)], [0.009, 0.007, 0.006], 6), 'stem', 'root', smooth=80)
    for s, z in ((1, -0.10), (-1, -0.17)):
        petal(parts, (0, 0, z), (s, 0.2, 0.5), (0, 0, 1), 0.085, 0.045, 'stem', 'root', 0.5, lift=0.1, curl=0.2, rows=3)
        petal(parts, (0, 0, z - 0.002), (s, 0.2, 0.5), (0, 0, -1), 0.085, 0.045, 'stem', 'root', 0.5, lift=-0.1, curl=-0.2, rows=3)


THINGS = {f.__name__: f for f in (mudling, shroom, beetle, arm, wand, bud, bloom, target, pad, mirrors, tomato, rose)}


# ---- what has no picture

NEAR, FAR_END = -4.45, 1.32


def road(y):
    """How high the strings are over the raft, from the one who plays to the edge of the stage. The game has the same numbers."""
    t = (y - NEAR) / (FAR_END - NEAR)
    return 1.02 + 0.16 * t * t


def sheet(at, us, vs, flip=False):
    bm = bmesh.new()
    uv = bm.loops.layers.uv.new('uv')
    rows = [[bm.verts.new(at(u, v)) for u in us] for v in vs]
    for r in range(len(vs) - 1):
        for c in range(len(us) - 1):
            corners = [(r, c), (r, c + 1), (r + 1, c + 1), (r + 1, c)]
            f = bm.faces.new([rows[i][j] for i, j in (reversed(corners) if flip else corners)])
            for loop in f.loops:
                i, j = next((i, j) for i, j in corners if rows[i][j] is loop.vert)
                loop[uv].uv = (us[j], vs[i])
    return bm


def air():
    """name: (mesh, material)"""
    out = {'strings': sheet(lambda u, v: Vector(((u - 0.5) * 2.56, NEAR + (FAR_END - NEAR) * v, road(NEAR + (FAR_END - NEAR) * v))), spread(0, 1, 9), spread(0, 1, 25), flip=True)}
    # a held note's tail, of length 1 along y
    out['tail'] = moved(rings([kit.oval(0.075, 0.030, z, 10) for z in spread(0, 1, 13)]), Matrix.Rotation(math.radians(-90), 4, 'X'))
    # a beam of length 1 along -y, 1 wide at its end
    out['cone'] = moved(sheet(lambda u, v: Vector((math.cos(2 * math.pi * u) * v, math.sin(2 * math.pi * u) * v, v)), spread(0, 1, 33), [0.0005, 0.05, 0.15, 0.3, 0.5, 0.75, 1.0]), Matrix.Rotation(math.radians(90), 4, 'X'))
    # the night: seen from inside, a dome a little lower than wide, down to under the mud
    out['night'] = sheet(lambda u, v: Vector((math.cos(2 * math.pi * u) * math.cos(v * 1.90 - 0.33), math.sin(2 * math.pi * u) * math.cos(v * 1.90 - 0.33), math.sin(v * 1.90 - 0.33))), spread(0, 1, 49), spread(0, 1, 25), flip=True)
    return out


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    assets, quick = args[0], len(args) > 2
    start = time.time()
    kit.fresh()
    made = {}
    for i, (name, build) in enumerate(THINGS.items()):
        parts = kit.Parts()
        build(parts)
        obj = parts.joined(name)
        which = obj.data.attributes.new('Which', 'INT', 'FACE')
        which.data.foreach_set('value', [i] * len(obj.data.polygons))
        obj.data.transform(Matrix.Translation((4.0 * i, 0, 0)))
        made[name] = obj
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons))
    kit.select(list(made.values()))
    bpy.ops.object.join()
    whole = bpy.context.view_layer.objects.active
    kit.unwrap(whole, 0.0016)
    folder = f'{args[1]}/quick' if quick else f'{assets}/textures/crowd'
    maps = kit.bake_all(whole, 'crowd', folder, 512 if quick else 2048, 0.6)
    print('LOOK baked', round(time.time() - start, 1))
    done = kit.finished('crowd', maps)
    objects = []
    for i, name in enumerate(THINGS):
        part = bpy.data.objects.new(name + '_', whole.data.copy())
        bpy.context.scene.collection.objects.link(part)
        bm = bmesh.new()
        bm.from_mesh(part.data)
        layer = bm.faces.layers.int['Which']
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f[layer] != i], context='FACES')
        bm.to_mesh(part.data)
        bm.free()
        kit.dress(part, done)
        part.vertex_groups.clear()
        part.data.transform(Matrix.Translation((-4.0 * i, 0, 0)))
        for attribute in ('Own', 'Which', 'Colour', 'Col'):
            if attribute in part.data.attributes:
                part.data.attributes.remove(part.data.attributes[attribute])
        objects.append(part)
    bpy.data.objects.remove(whole)
    for name, bm in air().items():
        bm.normal_update()
        mesh = bpy.data.meshes.new(name)
        bm.to_mesh(mesh)
        bm.free()
        mesh.materials.append(bpy.data.materials.new(name))
        mesh.polygons.foreach_set('use_smooth', [True] * len(mesh.polygons))
        obj = bpy.data.objects.new(name + '_', mesh)
        bpy.context.scene.collection.objects.link(obj)
        objects.append(obj)
    for obj in objects:
        name = obj.name[:-1]
        obj.name = obj.data.name = name
        while obj.data.color_attributes:
            obj.data.color_attributes.remove(obj.data.color_attributes[0])
    if not quick:
        os.makedirs(f'{assets}/es/sources', exist_ok=True)
        kit.select(objects)
        bpy.ops.export_scene.gltf(
            filepath=f'{assets}/es/sources/crowd.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
            export_animations=False, export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True,
            export_normals=True, export_tangents=False)
    if len(args) > 1:
        kit.studio()
        for i, obj in enumerate(objects):
            obj.hide_render = i >= len(THINGS)
            obj.location = (0.95 * (i % 6 - 2.5), 0.9 * (i // 6), 0.95 * (i // 6) + (0.5 if obj.name in ('arm', 'rose', 'mirrors') else 0.1 if obj.name in ('tomato',) else 0))
        kit.shoot(f'{args[1]}/crowd.png', (0, -8.4, 2.6), (0, 0.2, 0.90), 55, (1800, 900), 48)
    print('LOOK done', round(time.time() - start, 1))


main()
