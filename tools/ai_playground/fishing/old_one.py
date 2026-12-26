"""blender -b --factory-startup --python old_one.py -- <assets folder>: the Old One, in blocks, its neck at y = 0, its nose at y = -1.35.

A thing as old as the bottle, that has put on every ship that was ever lost in there: hulls for a back, sails for fins, a lighthouse on top.
Three meshes on one skeleton, each with pictures of its own: its head, its body, and the island it carries. LOOK and ONLY as for the fish."""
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
import rigs
from kit import ball, between, box, dye, lathe, lerp, paint, place, put, ring_of, rings, tube
from shapes import TAU, Body, facing, smooth_line

dye('hull', (0.7, 0.7, 0.7), kind='paper', sheet='strakes', painted=True, relief='strakes_high', sunk=0.25, beyond='REPEAT', rough=0.66, bump=0.8,
    wear=0.7, edge=(0.42, 0.36, 0.28), dirt=(0.020, 0.030, 0.026))
dye('hide', (0.3, 0.35, 0.4), vein=(0.72, 0.76, 0.80), kind='skin', painted=True, spotted=0.55, spots=3.2, rough=0.40, scale=1.0, bump=0.34, wear=0.25)
dye('palate', (0.20, 0.050, 0.055), vein=(0.10, 0.020, 0.030), rough=0.34, scale=1.2, bump=0.3)
dye('tongue', (0.42, 0.060, 0.065), vein=(0.22, 0.02, 0.03), edge=(0.62, 0.2, 0.2), rough=0.40, scale=1.6, bump=0.25)
dye('bone', (0.66, 0.56, 0.38), vein=(0.40, 0.30, 0.17), edge=(0.86, 0.80, 0.64), dirt=(0.12, 0.09, 0.04), rough=0.5, scale=2.0)
dye('timber', (0.150, 0.095, 0.055), vein=(0.050, 0.030, 0.018), edge=(0.36, 0.28, 0.19), dirt=(0.018, 0.022, 0.016), rough=0.68, scale=1.0, kind='wood', bump=0.4, wear=0.8)
dye('spar', (0.33, 0.215, 0.115), vein=(0.12, 0.070, 0.035), edge=(0.55, 0.44, 0.29), dirt=(0.040, 0.040, 0.025), rough=0.62, scale=1.4, kind='wood', bump=0.4)
dye('sail', (0.7, 0.7, 0.7), kind='paper', sheet='canvas', rough=0.9, beyond='REPEAT', bump=0.12, painted=True)
dye('rope', (0.40, 0.29, 0.155), dirt=(0.075, 0.060, 0.030), rough=0.92, relief='wound', times=(1.0, 2.0), sunk=0.8, bump=0.9, wear=0.2)
dye('iron', (0.070, 0.062, 0.060), vein=(0.16, 0.060, 0.026), edge=(0.30, 0.28, 0.27), dirt=(0.10, 0.036, 0.014), rough=0.62, metal=0.55, scale=1.6, kind='skin', spotted=0.5, spots=5.0, painted=True, bump=0.35)
dye('brass', (0.60, 0.39, 0.14), edge=(0.92, 0.70, 0.32), dirt=(0.03, 0.12, 0.09), rough=0.34, metal=0.90, scale=1.6, bump=0.14)
dye('copper', (0.125, 0.33, 0.265), vein=(0.10, 0.24, 0.20), edge=(0.72, 0.33, 0.15), dirt=(0.070, 0.115, 0.080), rough=0.52, metal=0.45, scale=1.4, bump=0.3, wear=0.9)
dye('eye', (1.0, 0.52, 0.09), vein=(0.55, 0.16, 0.01), kind='glow', glow=0.62, rough=0.05)
dye('pupil', (0.012, 0.010, 0.014), rough=0.05, wear=0.0, bump=0.0)
dye('window', (1.0, 0.62, 0.22), kind='glow', glow=0.75, rough=0.2)
dye('board', (0.7, 0.7, 0.7), kind='paper', sheet='boards', rough=0.55, bump=0.2)
dye('shell', (0.66, 0.60, 0.50), vein=(0.42, 0.40, 0.38), dirt=(0.09, 0.08, 0.07), rough=0.80, scale=3.0, bump=0.4, wear=0.8)
dye('mussel', (0.022, 0.026, 0.055), edge=(0.20, 0.20, 0.30), rough=0.25, scale=3.0)
dye('weed', (0.055, 0.115, 0.040), vein=(0.10, 0.085, 0.020), edge=(0.14, 0.24, 0.07), rough=0.55, scale=2.0)
dye('star', (0.62, 0.17, 0.05), edge=(0.90, 0.45, 0.2), rough=0.75, scale=3.0)
dye('land', (0.3, 0.3, 0.3), kind='skin', painted=True, rough=0.90, scale=2.4, spotted=0.0, bump=0.6, wear=0.35)
dye('white', (0.80, 0.77, 0.69), vein=(0.62, 0.58, 0.50), dirt=(0.22, 0.17, 0.11), rough=0.75, scale=3.0, bump=0.14)
dye('red', (0.46, 0.040, 0.030), vein=(0.30, 0.028, 0.022), edge=(0.80, 0.70, 0.58), dirt=(0.10, 0.012, 0.010), rough=0.60, scale=3.0, bump=0.14)
dye('slate', (0.075, 0.085, 0.105), edge=(0.22, 0.24, 0.27), rough=0.6, scale=3.0, kind='wood')
dye('light', (1.0, 0.83, 0.48), kind='glow', glow=1.0, rough=0.1)
dye('pine', (0.030, 0.090, 0.050), edge=(0.09, 0.20, 0.10), rough=0.9, scale=3.0, bump=0.5)
dye('dark', (0.010, 0.010, 0.012), rough=0.9, wear=0.0, bump=0.0)

# how it is built, from its nose to its tail: (y, height of the middle, half its breadth, half its height)
SHIP = Body([(-1.50, 0.02, 0.03, 0.03), (-1.46, 0.035, 0.21, 0.13), (-1.36, 0.075, 0.47, 0.29), (-1.18, 0.12, 0.78, 0.54), (-0.80, 0.14, 1.04, 0.84), (0.0, 0.14, 1.27, 1.12), (1.0, 0.10, 1.37, 1.28), (2.2, 0.05, 1.37, 1.33),
             (4.0, 0.02, 1.26, 1.25), (6.0, 0.05, 1.02, 1.06), (8.0, 0.10, 0.72, 0.81), (10.0, 0.16, 0.41, 0.54), (11.3, 0.20, 0.21, 0.36), (12.05, 0.21, 0.11, 0.27)], power=2.25)
PLANKS = 9
EDGE = 114.0
SEAM = 1.5
# where its mouth is, by y
MOUTH = lambda y: -0.13 - 0.30 * between(-0.9, 0.6, y) - 0.03 * math.sin(5 * y)


def old(parts, w, which):
    if which == 'head':
        head(parts, w)
    elif which == 'body':
        body(parts, w)
    else:
        isle(parts, w)


def noisy(p, scale=1.0, seed=0.0):
    return noise.noise(Vector(p) * scale + Vector((seed, 3.1 * seed, -seed)))


def painted_hull(y, plank, side):
    """What each plank was painted once: a tarred back, a gun deck in cream, a bottom in red lead."""
    wave = noisy((y * 0.6, plank * 0.7, side * 3), 1.0, 2.0)
    if plank < 4:
        return lerp((0.155, 0.170, 0.160), (0.215, 0.190, 0.150), max(0, wave) * 1.6)
    if plank < 6:
        return lerp((0.86, 0.68, 0.42), (0.66, 0.50, 0.32), max(0, wave) * 1.6)
    return lerp((0.52, 0.105, 0.060), (0.36, 0.095, 0.070), max(0, wave) * 1.6)


def strakes(p, w, start, end, step, mouth=False):
    """The hull it wears, as planks that lie over each other."""
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    tint = bm.verts.layers.float_color.new('Paint')
    ys = [start + (end - start) * i / round((end - start) / step) for i in range(round((end - start) / step) + 1)]
    for side in (1, -1):
        rows = []
        for y in ys:
            row = []
            for i in range(PLANKS):
                for part, out in ((0.0, -0.012), (0.5, 0.016), (1.0, 0.042)):
                    a = EDGE * (i + part) / PLANKS
                    q, _ = SHIP.on(y, 90 - side * a, out * between(12.4, 9.5, y) if y > 9 else out)
                    if mouth:
                        q.z = max(q.z, MOUTH(y) + 0.02 * (1 - part))
                    v = bm.verts.new(q)
                    v[own] = Vector((y / 4 + (0.37 if side < 0 else 0.0), -(i + min(part, 0.97)) / 8 - (0.25 if side < 0 else 0), 0))
                    v[tint] = (*painted_hull(y, i, side), 1)
                    row.append(v)
            rows.append(row)
        for a, b in zip(rows, rows[1:]):
            for i in range(len(a) - 1):
                f = (a[i], b[i], b[i + 1], a[i + 1])
                bm.faces.new(f if side > 0 else f[::-1])
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-4)
    p.add(bm, 'hull', w, smooth=28, open_=True)


def hide(p, w, start, end, step, more=None):
    """The beast itself, where the ships leave it bare: its throat in folds, its belly."""
    bm = bmesh.new()
    tint = bm.verts.layers.float_color.new('Paint')
    ys = [start + (end - start) * i / round((end - start) / step) for i in range(round((end - start) / step) + 1)]
    n = 60
    rows = []
    for y in ys:
        row = []
        for i in range(n + 1):
            a = EDGE - 6 + (360 - 2 * EDGE + 12) * i / n
            under = 1 - abs(2 * i / n - 1)
            fold = math.cos(i * TAU / 5) * between(0.05, 0.30, under) * between(7.0, 3.0, y)
            q, _ = SHIP.on(y, 90 - a, -0.035 + 0.032 * fold)
            v = bm.verts.new(q)
            pale = between(0.10, 0.62, under) * (0.85 + 0.3 * noisy(q, 1.3))
            colour = lerp((0.060, 0.090, 0.110), (0.86, 0.75, 0.56), pale)
            v[tint] = (*lerp(colour, tuple(0.40 * c for c in colour), max(0.0, -fold)), 1)
            row.append(v)
        rows.append(row)
    for a, b in zip(rows, rows[1:]):
        for i in range(n):
            bm.faces.new((a[i], b[i], b[i + 1], a[i + 1]))
    p.add(bm, 'hide', w, smooth=80, open_=True)


def strap(p, w, y, wide=0.10, out=0.045, material='iron', start=0, end=360, n=48, nails=True):
    """An iron hoop round it."""
    bm = bmesh.new()
    tint = bm.verts.layers.float_color.new('Paint')
    loops = []
    whole = end - start >= 360
    for i in range(n + (0 if whole else 1)):
        a = start + (end - start) * i / n
        loops.append([])
        for dy, o in ((-wide / 2, -0.02), (-wide / 2, out), (0, out + 0.012), (wide / 2, out), (wide / 2, -0.02)):
            q, _ = SHIP.on(y + dy, 90 - a, o + 0.012)
            v = bm.verts.new(q)
            v[tint] = (*lerp((0.070, 0.062, 0.060), (0.19, 0.075, 0.035), between(-0.1, 0.5, noisy(q, 3.0, 5.0))), 1)
            loops[-1].append(v)
    pairs = list(zip(loops, loops[1:])) + ([(loops[-1], loops[0])] if whole else [])
    for a, b in pairs:
        for k in range(4):
            bm.faces.new((a[k], a[k + 1], b[k + 1], b[k]))
    p.add(bm, material, w, smooth=40)
    if nails:
        for i in range(0, n, 3):
            q, normal = SHIP.on(y, 90 - (start + (end - start) * (i + 0.5) / n), out + 0.022)
            knob(p, q, normal, 0.024, w)


def knob(p, where, normal, r, w, material='brass'):
    p.add(lathe([(r, 0), (r * 0.86, r * 0.45), (r * 0.4, r * 0.75), (0.01 * r, r * 0.8)], 6), material, w, smooth=60, at=facing(where, normal))


def patch(p, w, y0, y1, a0, a1, out, material, thick=0.02, nails=0.13, warp=0.02, seed=1, own=None, cols=6, rows=5):
    """A plate that lies on it: from y0 to y1, and between two angles from its back, left positive."""
    bm = bmesh.new()
    layer = bm.verts.layers.float_vector.new('Own')
    skins = []
    rng = random.Random(seed)
    shake = [[rng.uniform(-1, 1) * warp for _ in range(cols + 1)] for _ in range(rows + 1)]
    for k, o in enumerate((out + thick, out - 0.03)):
        grid = []
        for r in range(rows + 1):
            row = []
            for c in range(cols + 1):
                u, t = c / cols, r / rows
                a = a0 + (a1 - a0) * t
                q, _ = SHIP.on(y0 + (y1 - y0) * u, 90 - a, o + (shake[r][c] if k == 0 else 0))
                v = bm.verts.new(q)
                v[layer] = Vector(own(u, t)) if own else q
                row.append(v)
            grid.append(row)
        skins.append(grid)
    top, foot = skins
    turned = (a1 > a0) != (y1 > y0)
    for r in range(rows):
        for c in range(cols):
            f = (top[r][c], top[r][c + 1], top[r + 1][c + 1], top[r + 1][c])
            bm.faces.new(f if not turned else f[::-1])
    rim = [(r, 0) for r in range(rows)] + [(rows, c) for c in range(cols)] + [(r, cols) for r in range(rows, 0, -1)] + [(0, c) for c in range(cols, 0, -1)]
    for (r, c), (r2, c2) in zip(rim, rim[1:] + rim[:1]):
        f = (top[r][c], top[r2][c2], foot[r2][c2], foot[r][c])
        bm.faces.new(f if not turned else f[::-1])
    bm.normal_update()
    middle = top[rows // 2][cols // 2]
    if middle.normal.dot(SHIP.on((y0 + y1) / 2, 90 - (a0 + a1) / 2)[1]) < 0:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    p.add(bm, material, w, smooth=35, open_=True)
    if nails:
        count = lambda long: max(2, int(long / nails))
        q0, q1 = SHIP.on(y0, 90 - a0, 0)[0], SHIP.on(y0, 90 - a1, 0)[0]
        across, down = count(abs(y1 - y0)), count((q1 - q0).length)
        spots = [(i / across, k) for i in range(across + 1) for k in (0.05, 0.95)] + [(k, i / down) for i in range(1, down) for k in (0.03, 0.97)]
        for u, t in spots:
            u = 0.03 + 0.94 * u
            q, normal = SHIP.on(y0 + (y1 - y0) * u, 90 - (a0 + (a1 - a0) * t), out + thick)
            knob(p, q, normal, 0.017, w, 'iron')


def rope(p, w, line, r=0.022, steps=5, material='rope', sides=6):
    line = smooth_line(line, steps) if steps > 1 else [Vector(q) for q in line]
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    side, far, rows = None, 0.0, []
    for i, q in enumerate(line):
        ahead = (line[min(i + 1, len(line) - 1)] - line[max(i - 1, 0)]).normalized()
        side = ahead.orthogonal() if side is None else side
        side = (side - ahead * side.dot(ahead)).normalized()
        up = ahead.cross(side)
        far += (q - line[i - 1]).length if i else 0
        row = []
        for k in range(sides + 1):
            a = TAU * k / sides
            v = bm.verts.new(q + (side * math.cos(a) + up * math.sin(a)) * r)
            # its strands go round slantwise
            v[own] = Vector((k / sides, far / (r * 9) + k / sides / 2.5, 0))
            row.append(v)
        rows.append(row)
    for a, b in zip(rows, rows[1:]):
        for k in range(sides):
            bm.faces.new((a[k], a[k + 1], b[k + 1], b[k]))
    p.add(bm, material, w, smooth=80, open_=True)
    for q, way in ((line[0], line[0] - line[1]), (line[-1], line[-1] - line[-2])):
        p.add(put(ball(r * 1.02, n=sides, m=4), q), material, w, smooth=80)


def round_it(w, y, a0, a1, out=0.05, n=16):
    return [SHIP.on(y if not callable(y) else y(i / n), 90 - (a0 + (a1 - a0) * i / n), out)[0] for i in range(n + 1)]


def barnacles(p, w, spots, seed, count, near_=0.16):
    """Clusters of them. spots: (y, angle from its back)."""
    rng = random.Random(seed)
    for y, a in spots:
        for k in range(count):
            far = abs(rng.gauss(0, 1)) * near_
            t = rng.uniform(0, TAU)
            r = rng.uniform(0.028, 0.075) * (1.25 - min(1, far / near_ / 2.4) * 0.6)
            q, normal = SHIP.on(y + far * math.cos(t) * 1.5, 90 - (a + math.degrees(far * math.sin(t) / 1.2)), 0.02)
            if y < 0.5 and q.z < MOUTH(q.y) + 0.10:
                continue
            m = facing(q, normal + Vector([rng.uniform(-0.25, 0.25) for _ in range(3)]))
            high = r * rng.uniform(0.75, 1.15)
            p.add(lathe([(r, -0.01), (r * 0.80, high * 0.55), (r * 0.46, high), (r * 0.34, high * 0.96), (r * 0.16, high * 0.45)], 7, wave=lambda b: 1 + 0.10 * math.cos(6 * b)), 'shell', w, smooth=30, at=m)


def strand(p, w, q, long, wide, back=0.5, seed=0, material='weed'):
    """A ribbon of weed that hangs from it and is drawn backwards."""
    rng = random.Random(seed)
    phase = rng.uniform(0, 6)
    bm = bmesh.new()
    rows = []
    for k in range(7):
        t = k / 6
        at = q + Vector((0.05 * math.sin(5 * t + phase), back * long * t ** 1.3, -long * (t - 0.25 * t * t)))
        half = wide * (0.45 + 0.75 * math.sin(math.pi * min(1, 0.15 + t * 0.9)))
        turn = 0.7 * math.sin(3 * t + phase)
        across = Vector((math.sin(turn), math.cos(turn), 0.15))
        rows.append([bm.verts.new(at - across * half), bm.verts.new(at + Vector((0.012, 0, 0))), bm.verts.new(at + across * half)])
    for a, b in zip(rows, rows[1:]):
        for i in range(2):
            bm.faces.new((a[i], a[i + 1], b[i + 1], b[i]))
    bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.008)
    p.add(bm, material, w, smooth=80)


def porthole(p, w, y, a, r=0.15, lit=True):
    q, normal = SHIP.on(y, 90 - a, 0.03)
    m = facing(q, normal)
    p.add(lathe([(r * 1.36, -0.02), (r * 1.34, 0.030), (r * 1.18, 0.050), (r * 1.02, 0.040), (r * 0.98, 0.0)], 18), 'brass', w, smooth=40, at=m)
    p.add(lathe([(r, 0.004), (r * 0.6, 0.020), (0.001, 0.026)], 16), 'window' if lit else 'pupil', w, smooth=80, at=m)
    p.add(box(r * 0.12, r * 2, 0.034), 'brass', w, at=m)
    for k in range(6):
        t = TAU * (k + 0.5) / 6
        p.add(lathe([(0.018, 0), (0.014, 0.012), (0.001, 0.016)], 5), 'iron', w, at=m @ Matrix.Translation((r * 1.22 * math.cos(t), r * 1.22 * math.sin(t), 0.046)))


def board(p, w, y0, y1, a0, a1, which, side):
    """A ship's name on its side."""
    def own(u, t):
        u = u if side > 0 else 1 - u
        return (0.012 + 0.976 * u, 1 - (which + 0.03 + 0.94 * t) / 3, 0)
    patch(p, w, y0, y1, side * a0, side * a1, 0.060, 'board', 0.035, 0, 0.0, 1, own, 10, 3)
    for u in (0.04, 0.96):
        for t in (0.2, 0.8):
            q, normal = SHIP.on(y0 + (y1 - y0) * u, 90 - side * (a0 + (a1 - a0) * t), 0.095)
            knob(p, q, normal, 0.022, w, 'iron')


# ---- its head

def head(p, w):
    strakes(p, w, -1.495, SEAM, 0.0925, mouth=True)
    hide(p, w, 0.34, SEAM, 0.10)
    # the roof of its mouth
    bm = bmesh.new()
    rows = []
    for i in range(20):
        y = -1.33 + 1.95 * i / 19
        half = SHIP.level(y, max(MOUTH(y), SHIP.at(y)[0] - SHIP.at(y)[2] * 0.97))[0].x - 0.03
        rows.append([bm.verts.new((half * u, y, MOUTH(y) + 0.02 + 0.34 * (1 - u * u) ** 0.8 * between(-1.4, -0.7, y))) for u in np.linspace(-1, 1, 13)])
    for a, b in zip(rows, rows[1:]):
        for i in range(12):
            bm.faces.new((a[i], a[i + 1], b[i + 1], b[i]))
    p.add(bm, 'palate', 'spine_0', smooth=80, open_=True)
    gullet = ball(0.95, 0.22, 0.55, 16, 8)
    p.add(put(gullet, (0, 0.62, -0.42)), 'dark', w, smooth=80)
    # a boss of brass where all the planks meet, and ropes along its lip
    nose = facing(SHIP.on(-1.455, 70, 0.0)[0] - Vector((SHIP.on(-1.455, 70)[0].x, 0, 0)), (0, -1, 0.42))
    p.add(lathe([(0.175, -0.10), (0.170, 0.010), (0.140, 0.036), (0.118, 0.024), (0.080, 0.050), (0.045, 0.080), (0.002, 0.088)], 20), 'brass', 'spine_0', smooth=45, at=nose)
    for k in range(8):
        t = TAU * k / 8
        p.add(lathe([(0.016, 0), (0.012, 0.012), (0.001, 0.015)], 5), 'iron', 'spine_0', at=nose @ Matrix.Translation((0.156 * math.cos(t), 0.156 * math.sin(t), 0.026)))
    lip = []
    for side in (1, -1):
        run = []
        for i in range(19):
            y = 0.62 - 2.02 * i / 18
            q = SHIP.level(y, MOUTH(y) + 0.035, 0.050)[0]
            run.append(Vector((side * q.x, q.y, q.z)))
        lip.append(run)
    whole = lip[0] + [Vector((x, -1.475 - 0.03 * (abs(x) < 0.1), MOUTH(-1.4) + 0.035)) for x in (0.26, 0.0, -0.26)] + lip[1][::-1]
    rope(p, 'spine_0', whole, 0.060, 1, sides=8)
    rope(p, 'spine_0', [q + Vector((0, 0, 0.115)) + Vector((q.x, 0, 0)).normalized() * -0.004 if abs(q.x) > 0.01 else q + Vector((0, 0, 0.115)) for q in whole], 0.052, 1, sides=8)
    # teeth: pegs that belayed ropes once
    rng = random.Random(5)
    for side in (1, -1):
        for i in range(8):
            y = -1.16 + 0.20 * i + rng.uniform(-0.03, 0.03)
            q = SHIP.level(y, MOUTH(y) + 0.02, -0.17)[0]
            tooth(p, Vector((side * q.x, y, MOUTH(y) + 0.06)), -rng.uniform(0.17, 0.30) * (1 - 0.05 * i), 0.046, 'spine_0', rng, 'brass' if (side, i) == (1, 2) else 'bone')
    jaw(p, rng)
    # its eyes: a porthole each, half shut
    for side in (1, -1):
        y, z = 0.10, 0.46
        q, normal = SHIP.level(y, z, 0.045)
        q.x, normal.x = side * q.x, side * normal.x
        normal = (normal + Vector((0, -0.34, 0.03))).normalized()
        m = facing(q, normal)
        p.add(lathe([(0.40, -0.10), (0.385, 0.030), (0.345, 0.072), (0.292, 0.066), (0.262, 0.030), (0.255, -0.05)], 28), 'brass', 'spine_0', smooth=40, at=m)
        for k in range(10):
            t = TAU * (k + 0.5) / 10
            p.add(lathe([(0.026, 0), (0.022, 0.016), (0.001, 0.022)], 6), 'iron', 'spine_0', at=m @ Matrix.Translation((0.342 * math.cos(t), 0.342 * math.sin(t), 0.066)))
        p.add(put(ball(0.262, n=24, m=12), (0, 0, -0.03), scale=(1, 1, 0.52)), 'eye', 'spine_0', smooth=180, at=m)
        # both look where it goes
        p.add(put(ball(0.118, n=16, m=8), (-side * -0.065, 0.012, 0.070), scale=(0.72, 1.12, 0.40)), 'pupil', 'spine_0', smooth=180, at=m)
        p.add(put(ball(0.030, n=8, m=5), (side * 0.10, 0.075, 0.105), scale=(1, 1, 0.4)), 'window', 'spine_0', smooth=180, at=m)
        # lids of copper: the upper one hangs, the lower one is a rim
        lid = bmesh.new()
        grid = []
        for r in range(7):
            down = math.radians(4 + 62 * r / 6)
            grid.append([])
            for c in range(17):
                t = math.pi * c / 16
                # from the hinge at both sides over the ball
                axis = Vector((math.cos(t), math.sin(t) * math.cos(down), math.sin(t) * math.sin(down)))
                grid[-1].append(lid.verts.new((0.274 * axis.x, 0.274 * axis.y, -0.03 + 0.165 * axis.z + 0.01)))
        for a, b in zip(grid, grid[1:]):
            for c in range(16):
                lid.faces.new((a[c], b[c], b[c + 1], a[c + 1]))
        bmesh.ops.solidify(lid, geom=lid.faces[:], thickness=0.018)
        p.add(lid, 'copper', 'spine_0', smooth=50, at=m)
        for c in (3, 8, 13):
            t = math.pi * c / 16
            down = math.radians(20)
            p.add(put(ball(0.016, n=6, m=4), (0.274 * math.cos(t), 0.274 * math.sin(t) * math.cos(down), -0.01 + 0.165 * math.sin(t) * math.sin(down))), 'brass', 'spine_0', at=m)
        # a brow of a broken timber, with weed on it: it looks tired, not cross
        a, b = SHIP.level(y - 0.44, z + 0.47, 0.06)[0], SHIP.level(y + 0.50, z + 0.30, 0.09)[0]
        a.x, b.x = side * a.x, side * b.x
        p.add(tube([a, a.lerp(b, 0.35) + Vector((side * 0.05, 0, 0.055)), a.lerp(b, 0.7) + Vector((side * 0.05, 0, 0.04)), b], [0.060, 0.092, 0.088, 0.055], 7, 3.0), 'timber', 'spine_0', smooth=30)
        for k in range(8):
            t = (k + 0.5) / 8
            strand(p, 'spine_0', a.lerp(b, t) + Vector((side * 0.07, 0, 0.03)), 0.16 + 0.07 * (k % 3), 0.030, 1.2, 40 + k)
        # what hangs from its lip: old ropes
        for k, (yy, long) in enumerate(((-0.95, 1.25), (-0.66, 0.90))):
            q = SHIP.level(yy, MOUTH(yy) + 0.10, 0.09)[0]
            line = [Vector((side * (q.x + 0.05 * math.sin(4 * t) + 0.18 * t), q.y + 0.95 * long * t ** 1.4, q.z - long * (t - 0.42 * t * t))) for t in np.linspace(0, 1, 6)]
            rope(p, 'spine_0', line, 0.034, 3)
            for s in range(5):
                end = line[-1]
                rope(p, 'spine_0', [end, end + Vector((0.05 * math.cos(s * 1.3), 0.09 + 0.02 * s, -0.07 + 0.05 * math.sin(s * 1.3)))], 0.010, 1, sides=4)
            p.add(lathe([(0.050, -0.03), (0.055, 0.0), (0.050, 0.03)], 8), 'brass', 'spine_0', at=facing(line[1], line[2] - line[0]))
    # a broken bowsprit for a horn
    foot, top = Vector((0, -0.62, 0.88)), Vector((0, -2.02, 1.52))
    way = (top - foot).normalized()
    p.add(tube([foot - way * 0.3, foot, foot.lerp(top, 0.5), top], [0.13, 0.125, 0.108, 0.092], 10), 'spar', 'spine_0', smooth=60)
    for k in range(7):
        t = TAU * k / 7
        root = top + (Vector((1, 0, 0)) * math.cos(t) + way.cross(Vector((1, 0, 0))) * math.sin(t)) * 0.055 - way * 0.04
        p.add(tube([root, root + way * (0.12 + 0.16 * ((k * 5) % 7) / 7)], [0.036, 0.004], 4), 'spar', 'spine_0')
    for at, wide in ((0.16, 7), (0.72, 4)):
        for k in range(wide):
            c = foot.lerp(top, at) + way * 0.040 * k
            ring = facing(c, way)
            p.add(ring_of([ring @ Vector((0.118 * math.cos(TAU * i / 12), 0.118 * math.sin(TAU * i / 12), 0)) for i in range(12)], 0.022, 5), 'rope', 'spine_0', smooth=80)
    for side in (1, -1):
        a = foot.lerp(top, 0.78)
        b = SHIP.level(-0.30, 0.62, 0.05)[0]
        rope(p, 'spine_0', [a, a.lerp(Vector((side * b.x, b.y, b.z)), 0.5) + Vector((0, 0, -0.07)), Vector((side * b.x, b.y, b.z))], 0.018, 4, sides=5)
    # its nostrils, two hawse holes, and a chain out of one of them
    for side in (1, -1):
        q, normal = SHIP.level(-1.02, 0.30, 0.040)
        q.x, normal.x = side * q.x, side * normal.x
        m = facing(q, normal)
        p.add(lathe([(0.135, -0.03), (0.130, 0.035), (0.100, 0.055), (0.074, 0.035), (0.070, -0.02)], 14), 'iron', 'spine_0', smooth=50, at=m)
        p.add(lathe([(0.076, 0.0), (0.001, 0.002)], 12), 'dark', 'spine_0', at=m)
    # plates and nails, what grows on it
    patch(p, 'spine_0', -0.55, 0.35, 16, 44, 0.045, 'copper', seed=3)
    patch(p, w, 0.72, 1.38, -20, -58, 0.045, 'copper', seed=4)
    patch(p, 'spine_0', -0.62, 0.10, -8, -30, 0.045, 'timber', 0.04, seed=6)
    barnacles(p, w, [(-0.9, 34), (0.62, 66), (0.9, 30), (0.70, 92), (-0.3, 58)], 11, 11)
    barnacles(p, w, [(-0.72, -48), (0.5, -36), (1.1, -78), (0.75, -100)], 12, 11)
    for k in range(12):
        side = 1 if k % 2 else -1
        q, _ = SHIP.on(0.66 + 0.07 * k, 90 - side * (EDGE - 4), 0.03)
        strand(p, w, q, 0.40 + 0.22 * ((k * 7) % 5) / 5, 0.045, 0.55, k)
    starfish(p, w, 0.86, 48, 0.15)
    starfish(p, w, -0.42, -62, 0.12)


def starfish(p, w, y, a, r):
    q, normal = SHIP.on(y, 90 - a, 0.05)
    bm = lathe([(r, 0.0), (r * 0.8, 0.030), (r * 0.35, 0.045), (0.002, 0.050)], 30, wave=lambda t: 0.42 + 0.58 * (0.5 + 0.5 * math.cos(5 * t)) ** 1.6)
    p.add(bm, 'star', w, smooth=60, at=facing(q, normal, (0.3, 0.5, 1)))


def tooth(p, q, long, r, bone, rng, material='bone'):
    lean = Vector((rng.uniform(-0.12, 0.12), rng.uniform(-0.16, 0.10), 1)) * long
    p.add(tube([q - lean * 0.2, q, q + lean * 0.25, q + lean * 0.7, q + lean], [r * 0.9, r * 1.15, r * 0.95, r * 0.82, r * 0.42], 8), material, bone, smooth=50)


def jaw_at(y):
    """Half its breadth and how deep it is."""
    upper = SHIP.level(y, max(MOUTH(y), SHIP.at(y)[0] - SHIP.at(y)[2] * 0.97))[0].x if y > -1.2 else 0.0
    bow = math.sqrt(max(0.0, 1 - (max(0.0, -1.10 - y) / 0.565) ** 2))
    return max(0.012, (max(upper, 0.62 + 0.55 * between(-1.5, -0.7, y)) + 0.045) * bow), max(0.02, (0.34 + 0.56 * between(-1.5, 0.5, y) ** 0.8) * bow ** 0.8)


def jaw(p, rng):
    bm = bmesh.new()
    tint = bm.verts.layers.float_color.new('Paint')
    ys = [-1.664, -1.655, -1.635, -1.59, -1.52, -1.42, -1.29, -1.14, -0.98, -0.80, -0.6, -0.4, -0.2, 0.0, 0.2, 0.42]
    n = 40
    rows = []
    for y in ys:
        half, deep = jaw_at(y)
        top = MOUTH(y) - 0.035 - 0.05 * between(-1.2, -1.6, y)
        row = []
        for i in range(n + 1):
            a = math.pi * i / n
            under = math.sin(a)
            fold = math.cos(i * TAU / 5) * between(0.25, 0.7, under) * between(-1.35, -0.7, y)
            c, s = math.cos(a), math.sin(a)
            q = Vector(((half - 0.0) * math.copysign(abs(c) ** 0.72, c), y, top - (deep + 0.030 * fold) * s ** 0.86))
            v = bm.verts.new(q)
            pale = between(0.25, 0.85, under) * (0.85 + 0.3 * noisy(q, 1.3))
            colour = lerp((0.075, 0.110, 0.130), (0.88, 0.77, 0.58), pale)
            v[tint] = (*lerp(colour, tuple(0.40 * k for k in colour), max(0.0, -fold)), 1)
            row.append(v)
        # and within
        for i in range(17):
            a = math.pi * (1 - i / 16)
            c, s = math.cos(a), math.sin(a)
            q = Vector((max(half - 0.11, 0.05) * math.copysign(abs(c) ** 0.72, c), max(y, -1.55), top - 0.015 - deep * 0.42 * s ** 0.8))
            v = bm.verts.new(q)
            v[tint] = (0.20, 0.050, 0.055, 1)
            row.append(v)
        rows.append(row)
    m = len(rows[0])
    for a, b in zip(rows, rows[1:]):
        for i in range(m):
            j = (i + 1) % m
            bm.faces.new((a[i], b[i], b[j], a[j]))
    bm.faces.new(rows[-1][::-1])
    bm.faces.new(rows[0])
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
    p.add(bm, 'hide', 'jaw', smooth=80)
    # its lip, two ropes as well
    run = []
    for side in (1, -1):
        one = []
        for y in (0.40, 0.2, 0.0, -0.2, -0.4, -0.6, -0.8, -0.98, -1.14, -1.29, -1.42, -1.52, -1.59, -1.64):
            half, _ = jaw_at(y)
            one.append(Vector((side * (half - 0.030), y, MOUTH(y) - 0.030 - 0.05 * between(-1.2, -1.6, y))))
        run.append(one)
    whole = run[0] + [Vector((0, -1.665, MOUTH(-1.6) - 0.08))] + run[1][::-1]
    rope(p, 'jaw', whole, 0.062, 1, sides=8)
    # a tongue, a cushion of red cloth
    line = [((0, 0.35, -0.62), 0.50, 0.16), ((0, -0.2, -0.50), 0.56, 0.17), ((0, -0.7, -0.40), 0.48, 0.14), ((0, -1.05, -0.33), 0.32, 0.10), ((0, -1.22, -0.31), 0.10, 0.04)]
    p.add(kit.swept([(Vector(q), a, b) for q, a, b in line], 16), 'tongue', 'jaw', smooth=80)
    for side in (1, -1):
        for i in range(8):
            y = -1.30 + 0.205 * i + rng.uniform(-0.03, 0.03)
            half, _ = jaw_at(y)
            tooth(p, Vector((side * (half - 0.17), y + (0.09 if i == 0 else 0), MOUTH(y) - 0.07)), rng.uniform(0.16, 0.27) * (1 - 0.05 * i), 0.046, 'jaw', rng)
    # it has an anchor in its lip, for a ring
    at = Vector((jaw_at(-0.80)[0] - 0.01, -0.80, MOUTH(-0.80) - 0.14))
    p.add(ring_of([at + Vector((0.075 * math.cos(TAU * i / 14), 0, 0.075 * math.sin(TAU * i / 14) - 0.03)) for i in range(14)], 0.020, 6), 'iron', 'jaw', smooth=80)
    for k in range(4):
        c = at + Vector((0.045, 0.02 * k, -0.115 - 0.085 * k))
        across = Vector((1, 0, 0)) if k % 2 else Vector((0, 1, 0))
        p.add(ring_of([c + across * 0.034 * math.cos(TAU * i / 10) + Vector((0, 0, 0.060 * math.sin(TAU * i / 10))) for i in range(10)], 0.014, 5), 'iron', 'jaw', smooth=80)
    top = at + Vector((0.045, 0.08, -0.45))
    p.add(ring_of([top + Vector((0, 0.05 * math.cos(TAU * i / 12), 0.05 * math.sin(TAU * i / 12))) for i in range(12)], 0.014, 5), 'iron', 'jaw', smooth=80)
    p.add(tube([top + Vector((0, 0, -0.04)), top + Vector((0, 0, -0.62))], [0.030, 0.042], 8), 'iron', 'jaw', smooth=60)
    p.add(tube([top + Vector((-0.24, 0, -0.12)), top + Vector((0.24, 0, -0.12))], [0.022, 0.022], 8), 'timber', 'jaw', smooth=60)
    for s in (1, -1):
        arm = [top + Vector((0, s * 0.30 * math.sin(t), -0.62 - 0.0 + 0.30 * (1 - math.cos(t)))) for t in np.linspace(0, 1.15, 6)]
        p.add(tube(arm, [0.044, 0.042, 0.038, 0.034, 0.028, 0.012], 7), 'iron', 'jaw', smooth=60)
        fluke = arm[4]
        p.add(put(kit.slab([(-0.075, -0.05), (0.075, -0.05), (0.0, 0.12)], 0.018), fluke + Vector((0, 0, 0.02)), (s * 40, 0, 0)), 'iron', 'jaw')
    for y, a in ((-1.25, 0.35), (-0.55, 0.75)):
        rng2 = random.Random(int(a * 100))
        for k in range(9):
            half, deep = jaw_at(y)
            t = a + rng2.gauss(0, 0.16)
            yy = y + rng2.gauss(0, 0.12)
            half, deep = jaw_at(yy)
            c, s = math.cos(t), math.sin(t)
            q = Vector((-half * c ** 0.72, yy, MOUTH(yy) - 0.035 - deep * s ** 0.86))
            r = rng2.uniform(0.03, 0.065)
            p.add(lathe([(r, -0.01), (r * 0.80, r * 0.5), (r * 0.46, r * 0.9), (r * 0.34, r * 0.86), (r * 0.16, r * 0.4)], 7), 'shell', 'jaw', smooth=30, at=facing(q, (-c, 0, -s * 0.8)))


# ---- its body

def body(p, w):
    strakes(p, w, SEAM, 12.05, 0.20)
    hide(p, w, SEAM, 12.05, 0.20)
    strap(p, w, SEAM + 0.02, 0.13)
    strap(p, w, 5.05, 0.10)
    strap(p, w, 7.55, 0.09, n=40)
    strap(p, w, 9.9, 0.08, n=32)
    # its gills: plates that stand off, and light behind them
    for i in range(3):
        y = 1.86 + 0.24 * i
        spot = lambda dy, k, out: SHIP.on(y + dy - 0.13 * math.cos(math.pi * k / 16), 90 + 52 + 66 * k / 16, out)
        outer = [[spot(dy, k, out * math.sin(math.pi * (0.10 + 0.80 * k / 16)))[0] for k in range(17)] for dy, out in ((0.0, 0.035), (0.12, 0.085), (0.25, 0.150))]
        inner = [[spot(dy, k, out * math.sin(math.pi * (0.10 + 0.80 * k / 16)) - 0.024)[0] for k in range(17)] for dy, out in ((0.0, 0.035), (0.12, 0.085), (0.25, 0.150))]
        p.add(rings([a + b[::-1] for a, b in zip(outer, inner)]), 'copper', w, smooth=50, mirror=True)
        for k in range(3, 15, 3):
            q, normal = spot(0.03, k, 0.055)
            for side in (1, -1):
                knob(p, Vector((side * q.x, q.y, q.z)), Vector((side * normal.x, normal.y, normal.z)), 0.018, w)
        p.add(tube([spot(0.20, k, 0.050)[0] for k in range(3, 14)], [0.008] + [0.026] * 9 + [0.008], 5), 'window', w, smooth=80, mirror=True)
    middle = 90 * 1.0
    stripe = EDGE * 5.0 / PLANKS
    for i, y in enumerate((3.35, 4.25, 5.55, 6.35, 7.05, 8.15, 8.8)):
        r = 0.150 * between(12, 4, y) ** 0.5 + 0.02
        for side in (1, -1):
            porthole(p, w, y, side * stripe, r, (i * 5 + (side > 0) * 3) % 7 not in (1, 4))
    board(p, w, 2.72, 4.55, 33, 47, 0, 1)
    board(p, w, 2.72, 4.55, 33, 47, 1, -1)
    board(p, w, 5.45, 6.75, 34, 47, 2, 1)
    board(p, w, 7.9, 9.1, 66, 84, 0, -1)
    patch(p, w, 5.3, 6.4, 78, 108, 0.045, 'copper', seed=21)
    patch(p, w, 5.6, 6.9, -84, -110, 0.045, 'copper', seed=22)
    patch(p, w, 8.0, 9.0, 20, 52, 0.045, 'copper', seed=23)
    patch(p, w, 3.4, 4.5, -72, -92, 0.045, 'timber', 0.045, seed=24)
    patch(p, w, 6.0, 7.1, -18, -40, 0.045, 'timber', 0.045, seed=25)
    patch(p, w, 9.3, 9.75, -15, -70, 0.045, 'copper', seed=26, cols=3)
    fins(p, w)
    tail(p, w)
    mast(p, w)
    # ropes round it, and a net over its back
    for y in (4.72, 4.79, 4.86):
        rope(p, w, round_it(w, y, -180, 180, 0.050, 40), 0.030, 1)
    for y in (9.05, 9.11, 9.17, 9.23, 11.02, 11.07, 11.12, 11.17, 11.22):
        rope(p, w, round_it(w, y, -180, 180, 0.040, 24), 0.026, 1)
    for k in range(7):
        for way in (1, -1):
            mid = way * (k - 3) * 17
            rope(p, w, round_it(w, lambda t: 5.15 + 1.35 * t, mid - 44 * way, mid + 44 * way, 0.062, 11), 0.013, 1, sides=4)
    for k in range(5):
        side = 1 if k % 2 else -1
        q, normal = SHIP.on(5.25 + 0.27 * k, 90 - side * (30 + 9 * k), 0.10)
        # floats of cork and green glass in it
        p.add(put(ball(0.095, n=12, m=7), q), 'spar' if k % 2 else 'eye', w, smooth=180)
    barnacles(p, w, [(2.0, 26), (3.1, 92), (4.4, 100), (6.6, 98), (7.6, 50), (9.4, 60), (2.5, 128)], 31, 11)
    barnacles(p, w, [(1.9, -30), (3.0, -98), (4.9, -88), (6.9, -60), (7.8, -100), (10.3, -40)], 32, 11)
    for k in range(34):
        side = 1 if k % 2 else -1
        y = 1.75 + 0.27 * k
        q, _ = SHIP.on(y, 90 - side * (EDGE - 3), 0.03)
        strand(p, w, q, (0.34 + 0.34 * ((k * 7) % 5) / 5) * between(13, 7, y), 0.050, 0.60, 100 + k)
    for y, a, r in ((3.9, 62, 0.15), (7.3, -72, 0.13), (2.6, -58, 0.14)):
        starfish(p, w, y, a, r)


def cloth(p, weights, spars, count, sag=0.16, billow=0.06, normal=(0, 0, 1), rows=9, torn=0.0, seed=1, own=0.35, wet=True):
    """Sailcloth between spars; each is (root, tip). Its edge hangs in bows from tip to tip."""
    rng = random.Random(seed)
    normal = Vector(normal).normalized()
    bm = bmesh.new()
    layer = bm.verts.layers.float_vector.new('Own')
    tint = bm.verts.layers.float_color.new('Paint')
    grid = []
    for i in range(len(spars) - 1):
        (r0, t0), (r1, t1) = spars[i], spars[i + 1]
        for k in range(count + (1 if i == len(spars) - 2 else 0)):
            u = k / count
            bow = math.sin(math.pi * u)
            line = []
            ragged = torn * rng.uniform(0, 1) * bow
            for j in range(rows + 1):
                v = j / rows
                reach = v * (1 - (sag + ragged) * bow)
                q = r0.lerp(r1, u).lerp(t0.lerp(t1, u), reach) + normal * billow * bow * math.sin(math.pi * v ** 0.8)
                vert = bm.verts.new(q)
                vert[layer] = Vector(((i + u) * own * 0.62 + 0.09 * seed, 0.02 + 0.93 * (1 - v), 0))
                shade = 1.0 - 0.25 * between(0.4, 0.0, v)
                vert[tint] = (shade, shade, shade, 1)
                line.append(vert)
            grid.append(line)
    for a, b in zip(grid, grid[1:]):
        for j in range(rows):
            bm.faces.new((a[j], b[j], b[j + 1], a[j + 1]))
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.016)
    p.add(bm, 'sail', weights, smooth=60)


def fins(p, w):
    """Its fins: the sails of a junk, on spars that spread like fingers."""
    root = Vector((1.16, 2.34, -0.60))
    out, back = Vector((0.86, 0.0, -0.51)), Vector((0.05, 1.0, 0.05))
    tips = [(1.25, -0.30), (2.10, 0.10), (2.42, 0.68), (2.18, 1.30), (1.62, 1.72), (0.95, 1.80)]
    spars = []
    for i, (a, b) in enumerate(tips):
        near_ = root + back * (-0.34 + 0.15 * i)
        spars.append((near_, root + out * a + back * b))

    def held(q):
        k = between(0.0, 0.35, (q - root).dot(out))
        side = {b: v * (1 - k) for b, v in w(q).items()}
        side['fin_L'] = side.get('fin_L', 0) + k
        return side
    normal = out.cross(back)
    for i, (a, b) in enumerate(spars):
        p.add(tube([a - (b - a) * 0.06, a.lerp(b, 0.5) + normal * 0.03, b + (b - a) * 0.03], [0.070, 0.050, 0.022], 7), 'spar', held, smooth=60, mirror=True)
        p.add(put(ball(0.040, n=8, m=5), b + (b - a) * 0.03), 'brass', held, smooth=180, mirror=True)
        for t in (0.30, 0.62, 0.90):
            q = a.lerp(b, t) + normal * 0.028 * math.sin(math.pi * t)
            ring = facing(q, b - a)
            r = 0.066 - 0.030 * t
            p.add(ring_of([ring @ Vector((r * math.cos(TAU * k / 8), r * math.sin(TAU * k / 8), 0)) for k in range(8)], 0.014, 4), 'rope', held, smooth=80, mirror=True)
    for sign, seed in ((1, 2),):
        flat = []
        for a, b in spars:
            flat.append((a, b))
        both = [flat]
        cloth(p, held, flat, 5, 0.11, 0.09, normal, 8, 0.10, seed)
        turned = lambda q: Vector((-q.x, q.y, q.z))
        other = lambda q: kit.swap(held)(q)
        cloth(p, other, [(turned(a), turned(b)) for a, b in flat], 5, 0.11, 0.09, turned(normal), 8, 0.10, seed + 3)
    # lashed to its sides
    for side in (1, -1):
        for k in range(3):
            c = Vector((side * 1.20, 2.06 + 0.26 * k, -0.62))
            p.add(put(ball(0.15, 0.17, 0.12, 10, 6), c), 'rope', w, smooth=80)


def tail(p, w):
    """A sail for a tail, ragged behind."""
    foot = lambda t: Vector((0, 11.45 + 0.35 * abs(t), 0.21 + 0.30 * t))
    tips = [(12.15, 2.45, 1.0), (13.05, 2.30, 0.72), (13.42, 1.52, 0.42), (13.02, 0.62, 0.14), (13.02, -0.16, -0.14), (13.32, -0.94, -0.42), (12.92, -1.60, -0.72), (12.05, -1.78, -1.0)]
    spars = [(foot(t), Vector((0, y, z))) for y, z, t in tips]
    for i, (a, b) in enumerate(spars):
        p.add(tube([a - (b - a) * 0.05, a.lerp(b, 0.5), b + (b - a) * 0.03], [0.060, 0.044, 0.018], 7), 'spar', w, smooth=60)
        p.add(put(ball(0.034, n=8, m=5), b + (b - a) * 0.03), 'brass', w, smooth=180)
    cloth(p, w, spars, 5, 0.11, 0.06, (1, 0, 0), 9, 0.16, 4)
    p.add(put(ball(0.17, 0.40, 0.36, 12, 8), (0, 11.55, 0.21)), 'rope', w, smooth=80)


def mast(p, w):
    """A mast that broke, a rag of sail on it still: its back fin."""
    ridge = lambda y: SHIP.at(y)[0] + SHIP.at(y)[2]
    foot, top = Vector((0, 6.60, ridge(6.6) - 0.15)), Vector((0, 7.35, ridge(6.6) + 1.72))
    m = lambda q: w(Vector((0, 6.60 + 0.25 * (q.y - 6.6), 0)))
    p.add(tube([foot, foot.lerp(top, 0.5), top], [0.090, 0.076, 0.055], 9), 'spar', m, smooth=60)
    p.add(lathe([(0.20, 0), (0.19, 0.08), (0.11, 0.12), (0.10, 0.02)], 12), 'iron', m, at=place((0, 6.62, ridge(6.62) - 0.01)))
    for k in range(5):
        t = TAU * k / 5
        p.add(tube([top + Vector((0.03 * math.cos(t), 0.03 * math.sin(t), -0.05)), top + Vector((0.05 * math.cos(t), 0.05 * math.sin(t), 0.10 + 0.05 * (k % 3)))], [0.024, 0.003], 4), 'spar', m)
    for t, long in ((0.93, 0.34), (0.42, 0.26)):
        c = foot.lerp(top, t)
        p.add(tube([c + Vector((-long, 0.02, 0.05)), c, c + Vector((long, 0.02, -0.05))], [0.022, 0.032, 0.022], 6), 'spar', m, smooth=60)
    # from the mast down to its back
    spars = []
    for i in range(6):
        t = i / 5
        a = top.lerp(foot, 0.05 + 0.80 * t)
        y = 9.75 - 2.55 * t
        spars.append((a, Vector((0, y, ridge(y) + 0.06 + 0.50 * (1 - t) ** 2))))
    weights = lambda q: w(Vector((0, max(q.y - 0.4, 6.6), 0)))
    cloth(p, weights, spars, 4, 0.05, 0.05, (1, 0, 0), 10, 0.10, 6)
    for a, b in ((top - Vector((0, 0, 0.12)), Vector((0, 10.6, ridge(10.6) + 0.02))), (top - Vector((0, 0, 0.12)), Vector((0, 4.95, ridge(4.95) + 0.04)))):
        rope(p, weights if b.y > 7 else w, [a, a.lerp(b, 0.5) - Vector((0, 0, 0.10)), b], 0.016, 5, sides=5)
    for side in (1, -1):
        for y in (6.1, 7.0):
            b = SHIP.on(y, 90 - side * 42, 0.05)[0]
            rope(p, m, [top.lerp(foot, 0.18), b], 0.014, 1, sides=5)
            p.add(put(ball(0.045, n=8, m=5), b), 'timber', w, smooth=80)


# ---- what it carries

def isle(p, w):
    ridge = 1.27
    stone = lambda q: {'spine_3': 1.0} if q.z > ridge + 0.12 else {b: v * between(ridge + 0.12, ridge - 0.15, q.z) for b, v in w(q).items()} | {'spine_3': between(ridge - 0.15, ridge + 0.12, q.z) + w(q).get('spine_3', 0) * between(ridge + 0.12, ridge - 0.15, q.z)}
    c = Vector((0, 3.23, ridge - 0.02))
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=5, radius=1.0)

    def land(d):
        a = math.atan2(d.y, d.x)
        edge = 1 + 0.12 * math.sin(3 * a + 1.0) + 0.07 * math.sin(7 * a) + 0.10 * noisy(d, 2.0, 3)
        x, y = d.x * 0.92 * edge, d.y * 1.52 * edge
        up = d.z
        high = (0.52 * (1 - math.exp(-3.4 * max(0, up)))) if up > 0 else 0.42 * up
        q = Vector((x, y, high))
        if up > 0:
            # a knoll for the tower, a lower green towards the tail
            q.z += 0.20 * math.exp(-((x / 0.42) ** 2 + ((y + 0.42) / 0.46) ** 2)) + 0.05 * noisy(q, 2.2, 7)
        q += d * 0.05 * noise.fractal(q * 4.0, 0.9, 2.0, 4)
        return c + q
    for v in bm.verts:
        v.co = land(v.co.copy())
    rng = random.Random(9)

    def tone(q, n):
        steep = 1 - n.z
        rock = lerp((0.115, 0.115, 0.120), (0.26, 0.245, 0.22), 0.5 + 0.7 * noisy(q, 5.0))
        rock = lerp(rock, (0.05, 0.075, 0.055), between(0.10, -0.12, q.z - ridge))
        grass = lerp((0.085, 0.165, 0.040), (0.17, 0.215, 0.060), 0.5 + 0.8 * noisy(q, 3.4, 4))
        k = between(0.46, 0.22, steep + 0.18 * noisy(q, 9.0, 2)) * between(ridge + 0.20, ridge + 0.34, q.z)
        return lerp(rock, grass, k)
    p.add(paint(bm, tone), 'land', stone, smooth=48)
    ground = lambda x, y: max((v.co.z for v in bm_top if (v.co.x - x) ** 2 + (v.co.y - 0 - y) ** 2 < 0.012), default=ridge + 0.5)
    probe = p.objects[-1].data
    bm_top = [v for v in probe.vertices if v.co.z > ridge + 0.1]
    for k in range(16):
        a = rng.uniform(0, TAU)
        r = rng.uniform(0.10, 0.24)
        q = Vector((0.90 * math.cos(a), 3.23 + 1.48 * math.sin(a), ridge + 0.06 * rng.random()))
        rock = ball(r, r * 0.85, r * 0.8, 8, 6)
        for v in rock.verts:
            v.co *= 1 + 0.35 * noisy(v.co, 5.0, k)
        p.add(paint(put(rock, q, (rng.uniform(0, 90), rng.uniform(0, 90), 0)), tone), 'land', stone, smooth=30)
    hold = 'spine_3'
    # the tower: bands of white and red
    foot = Vector((0, 2.80, ground(0, 2.80) - 0.05))
    r_at = lambda t: 0.335 - 0.115 * t + 0.035 * (1 - t) ** 4
    high, bands = 1.02, 5
    for i in range(bands):
        t0, t1 = i / bands, (i + 1) / bands
        p.add(lathe([(r_at(t0), high * t0), (r_at((t0 + t1) / 2), high * (t0 + t1) / 2), (r_at(t1), high * t1)], 20), 'white' if i % 2 else 'red', hold, smooth=50, at=place(foot))
    p.add(lathe([(0.40, -0.06), (0.40, 0.04), (0.37, 0.07), (0.33, 0.07)], 20), 'land' if False else 'slate', hold, smooth=40, at=place(foot))
    top = foot + Vector((0, 0, high))
    p.add(lathe([(0.22, -0.05), (0.31, 0.0), (0.325, 0.03), (0.325, 0.055), (0.18, 0.06)], 20), 'slate', hold, smooth=40, at=place(top))
    for k in range(12):
        a = TAU * k / 12
        q = top + Vector((0.305 * math.cos(a), 0.305 * math.sin(a), 0.05))
        p.add(tube([q, q + Vector((0, 0, 0.13))], [0.008, 0.008], 5), 'iron', hold)
    for z in (0.115, 0.18):
        p.add(ring_of([top + Vector((0.305 * math.cos(TAU * i / 24), 0.305 * math.sin(TAU * i / 24), z)) for i in range(24)], 0.008, 5), 'iron', hold, smooth=80)
    p.add(lathe([(0.165, 0.05), (0.165, 0.10), (0.15, 0.105)], 16), 'white', hold, smooth=40, at=place(top))
    p.add(lathe([(0.130, 0.10), (0.140, 0.23), (0.130, 0.36)], 12), 'light', hold, smooth=80, at=place(top))
    for k in range(8):
        a = TAU * k / 8
        q = Vector((0.150 * math.cos(a), 0.150 * math.sin(a), 0))
        p.add(tube([top + q + Vector((0, 0, 0.10)), top + q + Vector((0, 0, 0.37))], [0.010, 0.010], 5), 'iron', hold)
    p.add(lathe([(0.205, 0.355), (0.205, 0.38), (0.165, 0.46), (0.085, 0.535), (0.022, 0.565), (0.020, 0.60), (0.034, 0.625), (0.020, 0.65), (0.004, 0.74)], 18), 'red', hold, smooth=50, at=place(top))
    door = foot + Vector((0, r_at(0.1) + 0.002, 0.02))
    p.add(put(box(0.17, 0.05, 0.27), door), 'slate', hold, bevel=0.01)
    p.add(put(box(0.12, 0.07, 0.23), door), 'timber', hold, bevel=0.01)
    for t, a in ((0.42, 60), (0.66, 150), (0.52, 250), (0.80, 330)):
        t_ = math.radians(a)
        q = foot + Vector((math.cos(t_), math.sin(t_), 0)) * (r_at(t) - 0.012) + Vector((0, 0, high * t))
        m = facing(q, (math.cos(t_), math.sin(t_), 0.1))
        p.add(put(box(0.085, 0.125, 0.026), (0, 0, 0)), 'slate', hold, at=m)
        p.add(put(box(0.052, 0.090, 0.032), (0, 0, 0)), 'window', hold, at=m)
    # the keeper's house
    hx, hy = 0.16, 3.72
    base = Vector((hx, hy, ground(hx, hy) - 0.03))
    p.add(put(box(0.46, 0.34, 0.24), base), 'white', hold, bevel=0.008)
    roof = rings([[Vector((x, y, z)) for y, z in ((-0.215, 0.21), (0.215, 0.21), (0.0, 0.42))] for x in (-0.26, 0.26)])
    p.add(put(roof, base), 'slate', hold)
    p.add(put(box(0.075, 0.075, 0.16), base + Vector((0.13, 0.05, 0.31))), 'red', hold, bevel=0.006)
    for x, y, turn in ((-0.12, 0.17, 0), (0.12, 0.17, 0), (0.12, -0.17, 0), (0.23, 0, 90)):
        p.add(put(box(0.075, 0.016, 0.085), base + Vector((x, y, 0.09)), (0, 0, turn)), 'window', hold)
        p.add(put(box(0.095, 0.012, 0.105), base + Vector((x, y, 0.08)), (0, 0, turn)), 'timber', hold)
    p.add(put(box(0.085, 0.02, 0.15), base + Vector((-0.12, -0.17, 0.0))), 'timber', hold)
    # trees that lean from the wind
    for x, y, h in ((-0.42, 3.55, 0.50), (-0.30, 3.92, 0.38), (0.42, 4.10, 0.42), (-0.52, 3.10, 0.34), (-0.10, 4.22, 0.30)):
        q = Vector((x, y, ground(x, y) - 0.02))
        lean = Vector((0.02, 0.10, 0)) * h
        p.add(tube([q, q + Vector((0, 0, h * 0.35)) + lean * 0.3], [0.020, 0.016], 6), 'timber', hold)
        for k in range(4):
            t = k / 4
            z = h * (0.22 + 0.72 * t)
            r = h * 0.36 * (1 - t * 0.78)
            p.add(lathe([(r, 0), (r * 0.96, 0.015), (r * 0.30, h * 0.26), (0.004, h * 0.32)], 9, wave=lambda b: 1 + 0.13 * math.cos(5 * b + k)), 'pine', hold, smooth=40, at=place(q + lean * (0.3 + t) + Vector((0, 0, z - 0.03))))
    # a jetty and the keeper's boat, high and dry as often as not
    q = Vector((-0.80, 3.55, ridge + 0.27))
    for k in range(6):
        p.add(put(box(0.075, 0.24, 0.022), q + Vector((-0.085 * k + 0.10, 0, 0))), 'spar', hold, bevel=0.004)
    for x in (-0.22, -0.34):
        for y in (-0.10, 0.10):
            p.add(put(tube([(0, 0, -0.40), (0, 0, 0.07)], [0.020, 0.018], 6), q + Vector((x, y, 0))), 'timber', hold)
    # a wall down to it, and washing on a line
    a, b = Vector((0.40, 3.55, ground(0.40, 3.55))), Vector((0.45, 3.98, ground(0.45, 3.98)))
    for v in (a, b):
        p.add(tube([v, v + Vector((0, 0, 0.26))], [0.011, 0.009], 5), 'timber', hold)
    p.add(tube([a + Vector((0, 0, 0.25)), a.lerp(b, 0.5) + Vector((0, 0, 0.225)), b + Vector((0, 0, 0.25))], 0.004, 4), 'rope', hold)
    for k, stuff in enumerate(('red', 'white', 'white')):
        c = a.lerp(b, 0.22 + 0.26 * k) + Vector((0, 0, 0.235))
        p.add(put(box(0.008, 0.085, 0.11), c - Vector((0, 0, 0.11)), (0, 6, 0)), stuff, hold)


# ---- building it

MESHES = {'head': (16000, 2048), 'body': (26000, 2048), 'isle': (9500, 1024)}


def build(assets, only, look, wanted):
    import build_fish
    spec = rigs.FISH['old_one']
    kit.fresh()
    bpy.context.scene.render.fps = rigs.FPS
    armature, bones = rigs.armature('old_one', spec)
    w = lambda p: rigs.carried(spec, bones, p.y)
    made = []
    for which, (faces, res) in MESHES.items():
        if wanted and which not in wanted:
            continue
        start = time.time()
        parts = kit.Parts(3)
        old(parts, w, which)
        mesh = parts.joined(f'old_one_{which}_mesh')
        held = {g.name for g in mesh.vertex_groups}
        assert held <= set(bones), sorted(held - set(bones))
        had = build_fish.triangles(mesh)
        if only:
            build_fish.plain(mesh)
            print('LOOK', which, had, 'triangles')
        else:
            build_fish.thinned(mesh, faces)
            kit.unwrap(mesh, 0.0025)
            maps = kit.bake_all(mesh, f'old_one_{which}', f'{assets}/textures/fish', res, 1.6 if which != 'isle' else 0.8)
            while mesh.data.color_attributes:
                mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
            kit.dress(mesh, kit.finished(f'old_one_{which}_done', maps))
            print('LOOK', which, had, '->', build_fish.triangles(mesh), 'triangles', round(time.time() - start, 1), 's')
        made.append(mesh)
    if look:
        views(look, 'q' if only else 'b')
    if only:
        return
    for mesh in made:
        kit.dress(mesh, bpy.data.materials.new(mesh.name.replace('_mesh', '')))
        kit.bind(mesh, armature)
    for clip, (seconds, pose) in rigs.clips('old_one', spec).items():
        rigs.bake(armature, clip, seconds, pose)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.rest_pose(armature)
    for track in armature.animation_data.nla_tracks:
        track.mute = False
    kit.select([armature] + made)
    bpy.ops.export_scene.gltf(
        filepath=f'{assets}/es/sources/old_one.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False, export_optimize_animation_size=True, export_skins=True,
        export_def_bones=False, export_leaf_bone=False, export_extras=False, export_materials='EXPORT', export_image_format='AUTO',
        export_texcoords=True, export_normals=True, export_tangents=False, export_unused_images=False)


def views(folder, mark):
    os.makedirs(folder, exist_ok=True)
    kit.studio(False)
    bpy.context.scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.55
    for obj in bpy.data.objects:
        if obj.type == 'LIGHT':
            obj.location = Vector(obj.location) * 2.2 + Vector((0, 4, 0))
            obj.data.energy *= 6.5
            obj.data.size *= 3
            obj.rotation_euler = (Vector((0, 4, 0)) - obj.location).to_track_quat('-Z', 'Y').to_euler()
    for shot, at, to, lens in (('side', (19, 3, 3.0), (0, 5.4, 0.3), 42), ('face', (4.2, -6.2, 1.6), (0, 0.4, 0.1), 45), ('front', (0.6, -6.6, 0.4), (0, 0, 0.1), 40),
                               ('isle', (3.4, 0.2, 3.6), (0, 3.4, 1.9), 45), ('back', (6.5, 14.5, 5.0), (0, 6.5, 0.4), 40), ('low', (5.0, -3.0, -4.5), (0, 3.0, -0.2), 35)):
        kit.shoot(f'{folder}/old_{mark}_{shot}.png', Vector(at), Vector(to), lens, (1120, 700), 24)
    for obj in [o for o in bpy.data.objects if o.type in ('LIGHT', 'CAMERA')]:
        bpy.data.objects.remove(obj)


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--') + 1:]
    kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/fishing'))
    try:
        build(os.path.abspath(args[0]), bool(os.environ.get('ONLY')), os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK']), args[1:])
    except Exception:
        import traceback
        for line in traceback.format_exc().splitlines()[-9:]:
            print('LOOK', line)
