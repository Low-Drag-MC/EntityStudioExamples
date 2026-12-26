"""blender -b --factory-startup --python boat.py -- <assets folder>: the rowing boat, its bow at -Y and calm water at z = 0.

Its shell is the one of the rules (rules/Hull.java, and the water's shader cuts itself out by it). Its planks that break and its oars are
meshes of their own. LOOK and ONLY as for the fish."""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import numpy as np
from mathutils import Matrix, Vector

import atlas
import kit
import pier
from kit import ball, box, dye, lathe, lerp, place, put, ring_of, rings, tube
from pier import board, lashing, nail, rope
from shapes import TAU, facing, smooth_line

LONG, WIDE = 3.3, 1.45
dye('shell', (0.5, 0.5, 0.5), kind='wood', painted=True, wear=0.75, edge=(0.42, 0.34, 0.24), rough=0.46, scale=1.3, bump=0.34)
dye('inside', (0.345, 0.185, 0.072), vein=(0.150, 0.066, 0.022), edge=(0.56, 0.38, 0.19), dirt=(0.040, 0.024, 0.012), rough=0.42, scale=1.2, **pier.WOOD)
dye('rib', (0.235, 0.115, 0.044), vein=(0.10, 0.044, 0.016), edge=(0.48, 0.30, 0.14), dirt=(0.028, 0.016, 0.008), rough=0.40, scale=1.5, **pier.WOOD)
dye('hole', (0.010, 0.008, 0.007), rough=0.95, wear=0.0, bump=0.1)
dye('raw', (0.52, 0.36, 0.19), vein=(0.30, 0.18, 0.08), rough=0.85, scale=2.0, **pier.WOOD)
dye('ash', (0.46, 0.315, 0.165), vein=(0.24, 0.145, 0.066), edge=(0.66, 0.52, 0.33), dirt=(0.075, 0.050, 0.026), rough=0.50, scale=1.4, **pier.WOOD)
dye('name', (0.7, 0.7, 0.7), kind='paper', sheet='nut', rough=0.45, bump=0.14)
dye('tar', (0.030, 0.026, 0.024), rough=0.5, scale=2.0)

PLANKS = 7
STATIONS = 27


def sizes(part):
    """Of a section: half its breadth, the height of its rim and of its keel. part: 0 at the bow, 1 at the stern."""
    broad = (part / 0.62) ** 0.62 if part < 0.62 else 1 - 0.28 * ((part - 0.62) / 0.38) ** 2
    return max(0.02, WIDE / 2 * broad), 0.42 + 0.16 * (1 - part) ** 2 + 0.05 * part ** 2, -0.30 + 0.26 * (1 - part) ** 3


def skin(part, s, out=0.0, side=1):
    """s: 0 at the rim, 1 at the keel."""
    half, top, keel = sizes(part)
    turn = math.pi / 2 * s
    x, down = math.cos(turn), math.sin(turn) ** 0.6
    q = Vector((half * x, LONG * (part - 0.5), top + (keel - top) * down))
    if out:
        e = 1e-3
        a, b = skin(part, min(1, s + e)), skin(part, max(0, s - e))
        c, d = skin(min(1, part + e), s), skin(max(0, part - e), s)
        n = (b - a).cross(d - c).normalized()
        if n.x < 0 or n.z > 0.5:
            n = -n
        q += n * out
        q.x = max(q.x, 0.0)
    return Vector((side * q.x, q.y, q.z))


def along(z):
    return z / LONG + 0.5


def paints(plank, part, z):
    if plank == 0:
        return (0.40, 0.055, 0.040)
    if plank > 4:
        return (0.030, 0.070, 0.085)
    return (0.70, 0.62, 0.45)


# by even lengths of the section, not by its angle: the sides fall steeply
def by_length(part):
    s = np.linspace(0, 1, 200)
    q = [skin(part, t) for t in s]
    gone = np.concatenate([[0], np.cumsum([(b - a).length for a, b in zip(q, q[1:])])])
    return lambda t: float(np.interp(t * gone[-1], gone, s))


def hull(p):
    parts = [0.004] + [i / (STATIONS - 1) for i in range(1, STATIONS)]
    for side in (1, -1):
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        tint = bm.verts.layers.float_color.new('Paint')
        rows = []
        for part in parts:
            at = by_length(part)
            thin = kit.between(0.0, 0.12, part)
            row = []
            for i in range(PLANKS):
                for t, out in ((0.0, -0.003), (0.5, 0.006), (1.0, 0.017)):
                    q = skin(part, at((i + t) / PLANKS), out * (0.35 + 0.65 * thin) + 0.001, side)
                    v = bm.verts.new(q)
                    # the grain runs along the boat
                    v[own] = Vector((i * 1.7 + side + 0.1 * t, 0.13 * t + i, q.y))
                    v[tint] = (*paints(i, part, q.z), 1)
                    row.append(v)
            rows.append(row)
        for a, b in zip(rows, rows[1:]):
            for i in range(len(a) - 1):
                f = (a[i], a[i + 1], b[i + 1], b[i])
                bm.faces.new(f if side > 0 else f[::-1])
        bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-4)
        p.add(bm, 'shell', 'hull', smooth=32, open_=True)
        # within
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        rows = []
        for part in [0.012] + parts[1:]:
            at = by_length(part)
            row = []
            for i in range(PLANKS):
                for t, out in ((0.02, -0.020), (0.98, -0.014)):
                    q = skin(part, at((i + t) / PLANKS), out, side)
                    v = bm.verts.new(q)
                    v[own] = Vector((i * 1.3 + 9 * side + 0.13 * t, i, q.y))
                    row.append(v)
            rows.append(row)
        for a, b in zip(rows, rows[1:]):
            for i in range(len(a) - 1):
                f = (a[i], b[i], b[i + 1], a[i + 1])
                bm.faces.new(f if side > 0 else f[::-1])
        p.add(bm, 'inside', 'hull', smooth=32, open_=True)
        # nails in rows, along the laps
        for part in np.linspace(0.12, 0.97, 13):
            at = by_length(part)
            for i in range(1, PLANKS - 1):
                q, n = skin(part, at((i - 0.12) / PLANKS), 0.016, side), skin(part, at((i - 0.12) / PLANKS), 0.05, side)
                nail(p, q, n - q, 0.009, 'copper')
        # the rail along the rim, and a rubbing band under it
        line = [skin(part, 0.0, 0.0, side) for part in parts]
        p.add(tube([q + Vector((-side * 0.006, 0, 0.010)) for q in line], [0.026] + [0.033] * (len(line) - 1), 4, 5.0, 0.55), 'rib', 'hull', smooth=40)
        band = [skin(part, by_length(part)(0.92 / PLANKS), 0.022, side) for part in parts]
        p.add(tube(band, 0.017, 6), 'rib', 'hull', smooth=60)
        rope(p, [q + Vector((side * 0.012, 0, -0.030)) for q in band[3:-1]], 0.013, 2, sides=5, ends=True)
        for k in range(4, STATIONS - 1, 4):
            nail(p, band[k] + Vector((side * 0.026, 0, -0.030)), (side, 0, 0), 0.014, 'brass')
    # ribs
    for part in np.linspace(0.17, 0.93, 10):
        at = by_length(part)
        line = [skin(part, at(t), -0.027, 1) for t in np.linspace(0.03, 0.97, 9)]
        line = line + [Vector((-q.x, q.y, q.z)) for q in line[::-1]]
        p.add(tube(line, 0.019, 4, 5.0, 0.7), 'rib', 'hull', smooth=50)
        for q in line[1:8:3] + line[-8:-1:3]:
            nail(p, q + Vector((-math.copysign(0.013, q.x), 0, 0.006)), (-q.x, 0, 0.3), 0.007, 'copper')
    # stem and keel, the stern board
    stem = [skin(0.004, t) for t in np.linspace(0, 1, 9)]
    p.add(tube([Vector((0, q.y - 0.014, q.z + 0.05 * (i == 0))) for i, q in enumerate(stem)], 0.026, 4, 4.0), 'rib', 'hull', smooth=50)
    keel = [Vector((0, LONG * (part - 0.5), sizes(part)[2] - 0.012)) for part in parts]
    p.add(tube(keel, 0.027, 4, 5.0), 'tar', 'hull', smooth=50)
    end = [skin(1.0, by_length(1.0)(t), 0.004) for t in np.linspace(0, 1, 13)]
    ring = [Vector((q.x, q.y, q.z)) for q in end] + [Vector((-q.x, q.y, q.z)) for q in end[-2::-1]]
    for y0, y1, stuff in ((0.012, 0.030, 'shell'), (-0.030, 0.011, 'inside')):
        bm = rings([[q + Vector((0, y0, 0)) for q in ring], [q + Vector((0, y1, 0)) for q in ring]])
        if stuff == 'shell':
            kit.paint(bm, lambda q, n: (0.70, 0.62, 0.45))
            own = bm.verts.layers.float_vector.new('Own')
            for v in bm.verts:
                v[own] = Vector((v.co.z, 0, v.co.x))
        p.add(bm, stuff, 'hull', smooth=30)
    low = [q for q in ring if q.z < -0.07]
    bm = rings([[q + Vector((0, y, 0)) for q in low] for y in (0.020, 0.0335)])
    kit.paint(bm, lambda q, n: (0.030, 0.070, 0.085))
    p.add(bm, 'shell', 'hull', smooth=30)
    top = sizes(1.0)[1]
    p.add(tube([Vector((x, LONG / 2 + 0.005, top + 0.012)) for x in (-0.53, -0.25, 0, 0.25, 0.53)], 0.034, 4, 5.0, 0.55), 'rib', 'hull', smooth=50)
    a, b, h0, h1 = -0.34, 0.34, top - 0.27, top - 0.055
    pier.patch_of((0, 0, 512, 160), [Vector((b, LONG / 2 + 0.034, h1)), Vector((a, LONG / 2 + 0.034, h1)), Vector((a, LONG / 2 + 0.034, h0)), Vector((b, LONG / 2 + 0.034, h0))], 'name', _In(p, 'hull'), cut=(512, 160))
    bow = [skin(part, 0.02, 0.0) for part in (0.03, 0.06, 0.10, 0.145)]
    p.add(rings([[Vector((q.x * s, q.y, q.z + h)) for s in (-1, 1) for q in (bow if s > 0 else bow[::-1])] for h in (-0.035, 0.012)]), 'rib', 'hull', bevel=0.006)
    p.add(ring_of([Vector((0.028 * math.cos(TAU * i / 12), -1.47, sizes(0.05)[1] + 0.045 + 0.028 * math.sin(TAU * i / 12))) for i in range(12)], 0.007, 5), 'brass', 'hull', smooth=70)
    # what one's feet stand on
    for i in range(6):
        x = -0.30 + 0.12 * i
        board(_In(p, 'hull'), (x, -0.52 + 0.28 * (abs(x) / 0.30) ** 2, -0.145), (x, 1.32, -0.145), 0.108, 0.022, 'inside' if i % 2 else 'ash', bevel=0.004)
    for y in (0.0, 0.70, 1.22):
        board(_In(p, 'hull'), (-0.31, y, -0.165), (0.31, y, -0.165), 0.05, 0.020, 'rib', bevel=0.003)
    # seats
    for y, h, deep, half in ((0.25, 0.16, 0.36, None), (-0.95, 0.16, 0.34, None), (1.36, 0.20, 0.40, None)):
        for k in range(2):
            z = y + deep * (k - 0.5) / 2
            half = inside(along(z), h) - 0.012
            board(_In(p, 'hull'), (-half, z, h + 0.012), (half, z, h + 0.012), deep / 2 - 0.006, 0.032, 'ash', bevel=0.006)
        for s in (-1, 1):
            x = inside(along(y), h) - 0.05
            board(_In(p, 'hull'), (s * x, y - deep / 2 + 0.01, h - 0.022), (s * x, y + deep / 2 - 0.01, h - 0.022), 0.05, 0.035, 'rib', bevel=0.004)
            knee = [(x * s, y, h + 0.03), ((x + 0.045) * s, y, h + 0.20), ((x - 0.12) * s, y, h + 0.035)]
            p.add(rings([[Vector(q) + Vector((0, off, 0)) for q in knee] for off in (-0.014, 0.014)]), 'rib', 'hull', bevel=0.004)
    # what the oars turn in
    for s in (-1, 1):
        rim = sizes(along(-0.10))
        p.add(put(box(0.24, 0.24, 0.030), (s * (rim[0] + 0.045), -0.10, rim[1] + 0.008)), 'rib', 'hull', bevel=0.008)
        c = Vector((s * 0.72, -0.10, 0.52))
        p.add(tube([c + Vector((0, 0.042 * math.cos(t), 0.042 * math.sin(t) + (0.018 if abs(math.cos(t)) > 0.9 else 0))) for t in np.linspace(math.radians(12), math.radians(-192), 11)], [0.006] + [0.009] * 9 + [0.006], 6), 'brass', 'hull', smooth=70)
        p.add(tube([c - Vector((0, 0, 0.042)), c - Vector((0, 0, 0.12))], 0.010, 6), 'brass', 'hull', smooth=70)
        p.add(put(box(0.05, 0.085, 0.010), c - Vector((0, 0, 0.068 - 0.0))), 'brass', 'hull', bevel=0.003)
    lamp_pole(p)
    # what lies in it: a bailer, a rope, a tin for the catch
    pier.bucket(_In(p, 'hull'), Vector((-0.33, 1.02, -0.13)), 0.10, 0.17)
    pier.coil(_In(p, 'hull'), Vector((-0.13, -0.40, -0.135)), 0.12, 5.4, 0.014)
    pier.basket(_In(p, 'hull'), Vector((0.30, 0.86, -0.13)), 0.15, 0.20)
    # where planks have broken away: dark, with what is left of them round it
    rng = random.Random(3)
    for i in range(3):
        for side in (1, -1):
            low, high = along(0.95 - 0.85 * i - 0.33), min(0.985, along(0.95 - 0.85 * i + 0.33))
            for stuff, more, out in (('raw', 0.0, 0.0225), ('hole', -0.012, 0.0245)):
                n = 13
                up = [skin(low + (high - low) * k / n + 0.010 * rng.uniform(-1, 1), by_length(low + (high - low) * k / n)((1.16 + (0.16 * rng.random() if k % 2 else 0) - more * 6) / PLANKS), out, side) for k in range(n + 1)]
                down = [skin(low + (high - low) * k / n + 0.010 * rng.uniform(-1, 1), by_length(low + (high - low) * k / n)((1.82 - (0.16 * rng.random() if k % 2 else 0) + more * 6) / PLANKS), out, side) for k in range(n + 1)]
                bm = bmesh.new()
                a, b = [bm.verts.new(q) for q in up], [bm.verts.new(q) for q in down]
                for k in range(n):
                    f = (a[k], b[k], b[k + 1], a[k + 1])
                    bm.faces.new(f if side > 0 else f[::-1])
                bm.normal_update()
                if sum(f.normal.x for f in bm.faces) * side < 0:
                    bmesh.ops.reverse_faces(bm, faces=bm.faces)
                p.add(bm, stuff, 'hull', smooth=60, open_=True)


def inside(part, z):
    """Half the breadth within, at a height."""
    best = min(np.linspace(0, 1, 160), key=lambda t: abs(skin(part, t).z - z))
    return skin(part, best, -0.02).x


class _In:
    """Has the pier's carpentry build into a part of the boat."""

    def __init__(self, p, bone):
        self.p, self.bone = p, bone

    def add(self, bm, material, bone, **more):
        return self.p.add(bm, material, self.bone, **more)


LAMP = Vector((0.0, 1.45, 1.30))


def lamp_pole(p):
    """Bent over the stern, for the light to hang from: behind who fishes, where it blinds nobody."""
    foot = Vector((0.16, 1.60, 0.40))
    hook = LAMP + Vector((0, 0, 0.235 * 0.8))
    line = smooth_line([foot - Vector((0, 0, 0.25)), foot, foot + Vector((-0.01, 0.035, 0.45)), foot + Vector((-0.04, 0.055, 0.92)), Vector((0.075, 1.60, 1.62)), Vector((0.02, 1.49, 1.63)), hook], 5)
    p.add(tube(line, [0.017 - 0.009 * i / (len(line) - 1) for i in range(len(line))], 7), 'iron', 'hull', smooth=70)
    for h in (0.10, 0.34):
        p.add(put(box(0.07, 0.05, 0.03), (0.16, 1.608, h)), 'brass', 'hull', bevel=0.004)


def planks(p):
    """Three on each side that break off, one after another, from the stern: the second plank from the rim."""
    for i in range(3):
        for side in (1, -1):
            low, high = along(0.95 - 0.85 * i - 0.39), min(0.996, along(0.95 - 0.85 * i + 0.39))
            bm = bmesh.new()
            own = bm.verts.layers.float_vector.new('Own')
            tint = bm.verts.layers.float_color.new('Paint')
            loops = []
            for part in np.linspace(low, high, 9):
                at = by_length(part)
                row = []
                for t, out in ((1.02, 0.026), (1.5, 0.033), (1.98, 0.040), (1.98, 0.020), (1.02, 0.012)):
                    v = bm.verts.new(skin(part, at(t / PLANKS), out, side))
                    v[own] = Vector((t * 3 + i, side, v.co.y))
                    v[tint] = (0.76, 0.52, 0.20, 1)
                    row.append(v)
                loops.append(row)
            for a, b in zip(loops, loops[1:]):
                for k in range(5):
                    bm.faces.new((a[k], a[(k + 1) % 5], b[(k + 1) % 5], b[k]))
            bm.faces.new(loops[0][::-1])
            bm.faces.new(loops[-1])
            p.add(bm, 'shell', f'plank_{i}', smooth=30, bevel=0.003)
            for part in (low + 0.012, high - 0.012):
                for t in (1.2, 1.8):
                    q = skin(part, by_length(part)(t / PLANKS), 0.036, side)
                    nail(_In(p, f'plank_{i}'), q, skin(part, by_length(part)(t / PLANKS), 0.08, side) - q, 0.012, 'brass')


def oar(p):
    """Along +X from where it turns: 0.52 inboard, its blade upright. What the hands hold is at x = -0.40."""
    line = [Vector((x, 0, 0)) for x in (-0.56, -0.54, -0.40, -0.30, 0.0, 0.5, 0.95, 1.18)]
    p.add(tube(line, [0.017, 0.021, 0.019, 0.025, 0.027, 0.024, 0.020, 0.019], 10), 'ash', 'oar', smooth=60)
    p.add(tube([Vector((x, 0, 0)) for x in (-0.555, -0.545, -0.32, -0.31)], [0.020, 0.0235, 0.0235, 0.020], 10), 'leather', 'oar', smooth=60)
    p.add(tube([Vector((x, 0, 0)) for x in (-0.10, -0.09, 0.09, 0.10)], [0.028, 0.034, 0.034, 0.028], 12), 'leather', 'oar', smooth=60)
    p.add(tube([Vector((x, 0, 0)) for x in (-0.115, -0.10)], 0.040, 12), 'leather', 'oar', smooth=40)
    rows = []
    for x, half, thick in ((1.02, 0.017, 0.017), (1.12, 0.030, 0.015), (1.24, 0.066, 0.012), (1.40, 0.082, 0.010), (1.58, 0.086, 0.009), (1.72, 0.083, 0.008), (1.76, 0.074, 0.006)):
        rows.append([Vector((x, thick * math.copysign(abs(math.sin(t)) ** 0.8, math.sin(t)) + 0.010 * ((x - 1.02) / 0.74) ** 2, half * math.cos(t))) for t in [TAU * k / 14 for k in range(14)]])
    p.add(rings(rows), 'ash', 'oar', smooth=60)
    rows = []
    for x in (1.585, 1.63, 1.67):
        rows.append([Vector((x, (0.0105 * math.copysign(abs(math.sin(t)) ** 0.8, math.sin(t)) + 0.010 * ((x - 1.02) / 0.74) ** 2), 0.0875 * math.cos(t))) for t in [TAU * k / 14 for k in range(14)]])
    p.add(rings(rows, caps=False), 'red', 'oar', smooth=60)


def model(p):
    hull(_In(p, 'hull'))
    planks(p)
    oar(p)


def views(folder, mark, mesh):
    atlas.shots(folder, mark, 'boat', (('side', (3.4, -2.6, 1.5), (0.0, -0.1, 0.15), 40), ('above', (-1.6, 2.9, 2.6), (0.0, 0.1, 0.0), 36), ('rower', (0, 0.25, 1.29), (0, -1.5, 0.15), 18),
                                        ('front', (1.3, -3.6, 0.6), (0, 0, 0.2), 42), ('oar', (3.2, -1.6, 1.3), (3.1, 0.2, 0.0), 40), ('stern', (-1.7, 3.6, 1.2), (0, 0.6, 0.3), 42)))


if __name__ == '__main__':
    atlas.run(lambda assets: atlas.build('boat', model, assets, 46000, 2048, 0.6, {'oar': Vector((2.6, 0, 0)), 'plank_0': Vector((0, 0, 0))}, views, margin=0.0022))
