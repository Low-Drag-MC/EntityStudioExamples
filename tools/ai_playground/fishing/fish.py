"""The twelve kinds, each made of something that got lost. Every one is two units long, its nose at y = -1, its left at +X; see shapes.py."""
import math

import bmesh
import numpy as np
from mathutils import Matrix, Vector, noise

import kit
from kit import ball, between, box, dye, lathe, lerp, paint, place, put, ring_of, rings, slab, tube
from shapes import TAU, Body, bead_eye, button, facing, gear, outline, plate, rivet, sewn, smooth_line, stitches

# ---- what they are made of

dye('silver', (0.76, 0.77, 0.78), dirt=(0.07, 0.07, 0.08), rough=0.24, metal=0.95, scale=1.6, wear=0.3, bump=0.05)
dye('brass', (0.72, 0.47, 0.17), dirt=(0.07, 0.10, 0.06), rough=0.30, metal=0.95, scale=1.6, bump=0.08)
dye('bronze', (0.34, 0.20, 0.085), edge=(0.80, 0.55, 0.24), dirt=(0.05, 0.19, 0.15), rough=0.42, metal=0.80, scale=2.0, bump=0.18)
dye('verdigris', (0.10, 0.31, 0.25), edge=(0.55, 0.40, 0.18), dirt=(0.03, 0.07, 0.05), rough=0.62, metal=0.35, scale=2.4, bump=0.3)
dye('steel', (0.40, 0.42, 0.46), dirt=(0.05, 0.05, 0.06), rough=0.22, metal=0.95, scale=2.0, bump=0.04)
dye('iron', (0.065, 0.068, 0.078), edge=(0.30, 0.30, 0.33), rough=0.46, metal=0.7, scale=2.0)
dye('jet', (0.010, 0.010, 0.014), edge=(0.02, 0.02, 0.03), rough=0.06, bump=0.0, wear=0.0)
dye('pearl', (0.86, 0.82, 0.74), dirt=(0.45, 0.36, 0.26), rough=0.16, bump=0.02, wear=0.1)
dye('thread', (0.80, 0.72, 0.55), dirt=(0.30, 0.22, 0.13), rough=0.85, wear=0.0, bump=0.3)
dye('dark_thread', (0.040, 0.020, 0.030), rough=0.85, wear=0.0, bump=0.3)
dye('hole', (0.020, 0.013, 0.010), rough=0.9, bump=0.0, wear=0.0)
dye('enamel', (0.52, 0.030, 0.022), edge=(0.70, 0.55, 0.40), dirt=(0.12, 0.01, 0.01), rough=0.16, scale=1.6, bump=0.05)
dye('wood', (0.34, 0.165, 0.060), vein=(0.13, 0.055, 0.020), rough=0.42, scale=2.2, kind='wood')

dye('news', (0.8, 0.76, 0.62), kind='paper', sheet='newsprint', rough=0.88, bump=0.10, beyond='REPEAT')
dye('red_paper', (0.50, 0.048, 0.035), vein=(0.30, 0.02, 0.02), edge=(0.86, 0.62, 0.52), dirt=(0.16, 0.015, 0.015), rough=0.80, scale=1.5, bump=0.10)
dye('paper', (0.78, 0.71, 0.56), vein=(0.62, 0.50, 0.34), dirt=(0.34, 0.24, 0.13), rough=0.88, scale=1.3, bump=0.10)
dye('ink', (0.045, 0.040, 0.050), rough=0.7, bump=0.0, wear=0.0)

dye('coral_felt', (0.62, 0.135, 0.075), edge=(0.86, 0.42, 0.30), rough=0.95, kind='felt', bump=0.4)
dye('cream_felt', (0.80, 0.64, 0.42), rough=0.95, kind='felt', bump=0.4)
dye('coral', (0.70, 0.12, 0.060), rough=0.22, scale=1.6, bump=0.04)
dye('mother', (0.84, 0.80, 0.74), vein=(0.60, 0.68, 0.70), dirt=(0.36, 0.26, 0.20), rough=0.14, scale=3.0, bump=0.03)
dye('horn', (0.24, 0.085, 0.030), vein=(0.62, 0.34, 0.12), rough=0.20, scale=3.4, bump=0.04)
dye('amber', (0.75, 0.33, 0.055), vein=(0.40, 0.12, 0.02), rough=0.12, scale=2.0, bump=0.02)

dye('china', (0.9, 0.9, 0.9), kind='paper', sheet='cup', rough=0.10, bump=0.02, beyond='REPEAT')
dye('glaze', (0.86, 0.875, 0.88), vein=(0.80, 0.82, 0.85), dirt=(0.42, 0.40, 0.36), rough=0.10, bump=0.02, wear=0.1)
dye('gold', (0.86, 0.58, 0.20), dirt=(0.32, 0.17, 0.05), rough=0.22, metal=0.95, bump=0.04)
dye('crabshell', (0.46, 0.085, 0.040), vein=(0.16, 0.020, 0.018), edge=(0.80, 0.38, 0.22), rough=0.46, scale=2.6, kind='skin', spotted=0.5, spots=16, bump=0.3)

dye('tin', (0.135, 0.255, 0.215), vein=(0.10, 0.19, 0.17), edge=(0.62, 0.62, 0.60), dirt=(0.11, 0.055, 0.028), rough=0.48, metal=0.25, scale=2.4, wear=0.9, bump=0.16)
dye('rust', (0.20, 0.080, 0.036), vein=(0.09, 0.035, 0.020), edge=(0.46, 0.26, 0.15), rough=0.8, metal=0.2, scale=3.0, bump=0.3)
dye('flame', (1.0, 0.50, 0.11), kind='plain', painted=True, glow=0.80, rough=0.10, bump=0.0, wear=0.0, clear=True)

dye('scales', (0.70, 0.72, 0.74), dirt=(0.05, 0.055, 0.07), rough=0.24, metal=0.92, painted=True, relief='scales', times=(1.35, 2.0), sunk=0.55, bump=0.35, wear=0.2)
dye('sapphire', (0.010, 0.040, 0.16), edge=(0.05, 0.10, 0.3), rough=0.05, bump=0.0, wear=0.0)

dye('plates', (0.58, 0.40, 0.17), edge=(0.90, 0.66, 0.30), dirt=(0.05, 0.06, 0.035), rough=0.34, metal=0.90, scale=2.0, bump=0.14)
dye('lens', (0.030, 0.17, 0.085), edge=(0.1, 0.3, 0.2), rough=0.04, glow=0.25, bump=0.0, wear=0.0)
dye('soot', (0.022, 0.020, 0.022), rough=0.7, metal=0.4, wear=0.1)

dye('silk', (0.5, 0.5, 0.5), kind='cloth', painted=True, rough=0.42, scale=1.4, bump=0.12, wear=0.2)
dye('ribbon', (0.62, 0.46, 0.80), vein=(0.40, 0.26, 0.62), rough=0.5, scale=1.6, kind='cloth', glow=0.10, bump=0.12)
dye('dew', (0.72, 0.62, 1.0), kind='glow', glow=0.85, rough=0.1)

dye('envelope', (0.8, 0.75, 0.6), kind='paper', sheet='envelope', rough=0.86, bump=0.08)
dye('written', (0.8, 0.75, 0.6), kind='paper', sheet='written', rough=0.86, bump=0.08, beyond='REPEAT')
dye('wax', (0.42, 0.018, 0.016), edge=(0.70, 0.12, 0.09), dirt=(0.10, 0.005, 0.005), rough=0.26, bump=0.10)
dye('twine', (0.46, 0.30, 0.13), dirt=(0.13, 0.08, 0.03), rough=0.95, bump=0.5, wear=0.2)
dye('tag', (0.7, 0.6, 0.4), kind='paper', sheet='tag', rough=0.9, bump=0.08)

dye('leather', (0.215, 0.022, 0.034), vein=(0.10, 0.008, 0.016), edge=(0.46, 0.15, 0.12), dirt=(0.040, 0.004, 0.010), rough=0.38, scale=2.4, bump=0.30, wear=0.8)
dye('lining', (0.42, 0.16, 0.17), rough=0.9, kind='felt', bump=0.3)
dye('lace', (0.74, 0.66, 0.54), dirt=(0.34, 0.24, 0.18), rough=0.9, kind='cloth', scale=2.4, bump=0.3)
dye('moonpearl', (1.0, 0.80, 0.52), kind='glow', glow=0.75, rough=0.1)

dye('spool', (0.05, 0.12, 0.35), painted=True, relief='wound', times=(2.0, 3.0), sunk=0.55, rough=0.62, bump=0.5, wear=0.1)
dye('thimble', (0.74, 0.74, 0.75), dirt=(0.09, 0.09, 0.10), rough=0.26, metal=0.95, relief='dimples', times=(4.0, 7.0), sunk=0.6, bump=0.5, wear=0.3)
dye('dotted', (0.56, 0.045, 0.040), vein=(0.86, 0.80, 0.70), rough=0.9, kind='spots', period=9.0, bump=0.10)
dye('pin_red', (0.62, 0.03, 0.03), rough=0.1, bump=0.0, wear=0.0)
dye('pin_yellow', (0.80, 0.48, 0.04), rough=0.1, bump=0.0, wear=0.0)
dye('pin_green', (0.04, 0.36, 0.16), rough=0.1, bump=0.0, wear=0.0)

dye('moon', (0.8, 0.78, 0.7), painted=True, rough=0.72, scale=1.6, glow=0.42, bump=0.16, wear=0.25, dirt=(0.30, 0.28, 0.34))
dye('night', (0.05, 0.08, 0.25), kind='paper', sheet='night', rough=0.16, bump=0.03, beyond='REPEAT')


def fin(bone, body, root, reach=0.10):
    """Weights of a paired fin: the body's at its root, its own bone's further out."""
    root = Vector(root)

    def of(p):
        k = between(0.0, reach, (Vector((abs(p.x), p.y, p.z)) - root).length)
        out = {b: w * (1 - k) for b, w in body(p).items()}
        out[bone] = out.get(bone, 0) + k
        return out
    return of


def own_by(bm, f):
    layer = bm.verts.layers.float_vector.get('Own') or bm.verts.layers.float_vector.new('Own')
    for v in bm.verts:
        v[layer] = Vector((*f(v.co), 0.0))
    return bm


def sheet(rows, thick):
    """A sheet of paper through rows of places, all of the same count, as thick as that."""
    bm = bmesh.new()
    grid = [[bm.verts.new(p) for p in row] for row in rows]
    faces = [bm.faces.new((a[i], a[i + 1], b[i + 1], b[i])) for a, b in zip(grid, grid[1:]) for i in range(len(a) - 1)]
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-4)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=thick)
    return bm


def along(points, count):
    """Points at even steps along a broken line, its corners kept."""
    points = [Vector(p) for p in points]
    lengths = [(b - a).length for a, b in zip(points, points[1:])]
    out = [points[0]]
    for a, b, long in zip(points, points[1:], lengths):
        n = max(1, round(count * long / sum(lengths)))
        out += [a.lerp(b, k / n) for k in range(1, n + 1)]
    return out


# ---- 1: a boat folded from the evening paper

def boatfish(p, w):
    def side(s, t):
        """The hull's left side: s from bow to stern, t from its keel to its edge."""
        top = [(-1.0, 0.36, 0.0), (-0.30, 0.02, 0.215), (-0.12, -0.01, 0.235), (0.06, 0.02, 0.215), (0.66, 0.33, 0.0)]
        low = [(-1.0, 0.36, 0.0), (-0.55, -0.32, 0.045), (-0.12, -0.33, 0.06), (0.26, -0.32, 0.045), (0.66, 0.33, 0.0)]

        def on(line):
            u = s * (len(line) - 1)
            i = min(int(u), len(line) - 2)
            return Vector(line[i]).lerp(Vector(line[i + 1]), u - i)
        q = on(low).lerp(on(top), t)
        return Vector((q.z + 0.045 * math.sin(math.pi * t) * math.sin(math.pi * s), q.x, q.y))
    across = 12
    news = lambda turn: (lambda c: (0.5 + 0.55 * c.y, 0.40 + 0.75 * c.z) if not turn else (0.12 + 0.75 * c.z, 0.62 - 0.55 * c.y))
    for sign in (1, -1):
        hull = sheet([[side(i / across, t) for i in range(across + 1)] for t in (0, 0.25, 0.5, 0.75, 1)], 0.022)
        # the edge is folded over once more
        band = sheet([[side(i / across, t) + Vector((0.030 if t < 1 else 0.022, 0, 0)) for i in range(across + 1)] for t in (0.52, 0.75, 1.0)], 0.016)
        for bm, turn in ((hull, False), (band, True)):
            own_by(bm, news(turn))
            p.add(bm, 'news', w, smooth=20, at=Matrix.Scale(sign, 4, (1, 0, 0)) if sign < 0 else None)
    p.add(own_by(rings([[(x, y, z) for x, z in ((0.050, -0.325), (0.02, -0.345), (-0.02, -0.345), (-0.050, -0.325))] for y in (-0.55, -0.35, -0.12, 0.08, 0.26)]), news(False)), 'news', w, smooth=20)
    # the sail
    peak = Vector((0, -0.14, 0.80))
    for sign in (1, -1):
        for foot, beam in (((0.0, -0.66, 0.10), (0.205 * sign, -0.14, -0.02)), ((0.205 * sign, -0.14, -0.02), (0.0, 0.40, 0.10))):
            a, b = Vector(foot), Vector(beam)
            rows = [[peak.lerp(a.lerp(b, i / 5), k / 5) for i in range(6)] for k in range(6)]
            p.add(own_by(sheet(rows, 0.020), news(True)), 'news', w, smooth=20)
    # its flag, on a straw
    p.add(tube([(0, -0.14, 0.72), (0, -0.14, 1.02)], 0.011, 6), 'wood', w)
    flag = [[(0.018 * math.sin(5 * i / 6 + 1), -0.14 + 0.26 * i / 6, 1.0 - 0.075 * i / 6 - k * (0.15 - 0.15 * i / 6)) for i in range(7)] for k in (0, 0.5, 1)]
    p.add(sheet(flag, 0.012), 'red_paper', w, smooth=40)
    # a fan for a tail, and folded fins
    root = Vector((0, 0.56, 0.04))
    fan = []
    for k in (0.08, 0.45, 0.75, 1.0):
        row = []
        for i in range(17):
            a = math.radians(-64 + 128 * i / 16)
            reach = 0.46 * k * (1 - 0.20 * math.cos(a * 1.4))
            row.append(root + Vector(((0.030 if i % 2 else -0.030) * k ** 0.5, reach * math.cos(a), reach * math.sin(a) * 1.05)))
        fan.append(row)
    p.add(sheet(fan, 0.012), 'red_paper', w, smooth=12)
    p.add(tube([(-0.055, 0.60, 0.04), (0.055, 0.60, 0.04)], 0.05, 8), 'red_paper', w)
    at = (0.215, -0.18, -0.06)
    wing = [[Vector(at) + Vector((0.42 * u, 0.36 * v * (1 - 0.2 * u) + 0.20 * u, -0.10 * u - (0.055 if j % 2 else 0.0) * u)) for j, v in enumerate((0, 0.25, 0.5, 0.75, 1.0))]
            for u in (0, 0.35, 0.7, 1.0)]
    p.add(sheet(wing, 0.014), 'red_paper', fin('fin_L', w, at), smooth=12, mirror=True)
    # eyes: a ring of ink, a bead
    q = side(0.20, 0.60)
    q, n = q + Vector((0.030, 0, 0)), (side(0.24, 0.60) - side(0.16, 0.60)).cross(side(0.20, 0.70) - side(0.20, 0.50)).normalized()
    n = n if n.x > 0 else -n
    m = facing(q, n)
    p.add(lathe([(0.105, 0), (0.105, 0.012), (0.01, 0.014)], 18), 'paper', w, at=m, mirror=True)
    p.add(lathe([(0.080, 0.010), (0.080, 0.018), (0.01, 0.020)], 18), 'ink', w, at=m, mirror=True)
    p.add(put(ball(0.030, n=10, m=5), (-0.018, 0.022, 0.018), scale=(1, 1, 0.5)), 'paper', w, at=m, mirror=True)


# ---- 2: what was in the button box

def bream(p, w):
    body = Body([(-0.94, 0.02, 0.028, 0.045), (-0.76, 0.03, 0.105, 0.21), (-0.45, 0.03, 0.18, 0.44), (-0.08, 0.02, 0.21, 0.56), (0.26, 0.00, 0.16, 0.42),
                 (0.52, 0.00, 0.080, 0.20), (0.70, 0.00, 0.034, 0.115)], 22, 4)
    p.add(body.skin(), 'coral_felt', w, smooth=180)
    stuffs = ('coral', 'mother', 'horn', 'amber', 'mother', 'coral', 'amber', 'mother', 'coral', 'horn', 'mother')
    k = 0
    for i, y in enumerate((-0.24, -0.03, 0.18, 0.37)):
        for j in range(-3, 4):
            z = 0.02 + 0.215 * (j + (0.5 if i % 2 else 0))
            _, _, high = body.at(y)
            if abs(z - body.at(y)[0]) > high - 0.10:
                continue
            q, n = body.level(y, z, 0.012)
            sewn(p, q, n + Vector((0, 0.10, 0)), 0.122 if (i + j) % 3 else 0.108, stuffs[k % len(stuffs)], w, turn=37 * k, n=13)
            k += 1
    # the eye is the best of the box
    q, n = body.level(-0.56, 0.11, 0.0)
    p.add(button(0.135, 0.22, 20), 'mother', w, smooth=50, at=facing(q, n), mirror=True)
    sewn(p, q + n * 0.028, n, 0.075, 'jet', w, turn=12, n=14)
    p.add(tube(smooth_line([body.level(y, z, 0.004)[0] for y, z in ((-0.93, -0.01), (-0.84, -0.06), (-0.74, -0.045))], 4), 0.013, 6), 'dark_thread', w, mirror=True)
    stitches(p, smooth_line([body.level(y, z, 0.006)[0] for y, z in ((-0.42, 0.36), (-0.36, 0.18), (-0.35, 0.0), (-0.40, -0.18), (-0.47, -0.33))], 5), 0.055, 'thread', w, 0.012)
    # fins of felt, sewn round
    for line, height in ((outline([(-0.36, 0.42), (-0.24, 0.66), (0.0, 0.78), (0.24, 0.66), (0.40, 0.44), (0.40, 0.24), (0.40, 0.24), (0.0, 0.40), (-0.36, 0.42), (-0.36, 0.42)][:-1], 4), 0),
                         (outline([(-0.10, -0.46), (0.02, -0.68), (0.22, -0.70), (0.38, -0.46), (0.40, -0.22), (0.40, -0.22), (0.10, -0.38)], 4), 0),
                         (outline([(0.60, 0.07), (0.78, 0.30), (0.98, 0.46), (1.02, 0.34), (0.90, 0.0), (1.02, -0.34), (0.98, -0.46), (0.78, -0.30), (0.60, -0.07)], 4), 0)):
        p.add(plate(line, 0.030, 0.012), 'cream_felt', w, smooth=60)
        middle = sum((Vector(q) for q in line), Vector((0, 0))) / len(line)
        inner = [Vector((0.026, *(middle + (Vector(q) - middle) * 0.84))) for q in line]
        stitches(p, inner + inner[:1], 0.050, 'coral_felt', w, 0.010, 0.7)
    at = (0.19, -0.16, -0.09)
    leaf = plate(outline([(0, 0.03), (0.16, 0.10), (0.33, 0.04), (0.36, -0.08), (0.20, -0.15), (0, -0.06)], 4), 0.026, 0.012)
    p.add(leaf, 'cream_felt', fin('fin_L', w, at), smooth=60, at=place(at, (0, 14, -34)), mirror=True)


# ---- 3: a cup, upside down

def crab(p, w):
    lean = place((0, 0.02, 0.0), (-7, 0, 0))
    shape = kit.curved([(0.645, 0.235), (0.640, 0.34), (0.585, 0.58), (0.455, 0.80), (0.335, 0.885)], 5)
    cup = lathe(shape + [(0.330, 0.930), (0.300, 0.930), (0.290, 0.895), (0.01, 0.885)], 36)
    high = [q for q in cup.verts]

    def wrap(c):
        return ((math.atan2(c.y, c.x) / TAU) % 1.0, min(1, max(0, (c.z - 0.235) / (0.885 - 0.235))))
    # the seam would run the whole print through one face: that face is cut off and given its own end
    cup.free()
    n = 36
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    rows = []
    for r, z in shape:
        row = []
        for i in range(n + 1):
            a = TAU * i / n + math.pi / 2
            v = bm.verts.new((r * math.cos(a), r * math.sin(a), z))
            v[own] = Vector((i / n, (z - 0.235) / 0.65, 0))
            row.append(v)
        rows.append(row)
    for low, up in zip(rows, rows[1:]):
        for i in range(n):
            bm.faces.new((low[i], low[i + 1], up[i + 1], up[i]))
    p.add(bm, 'china', 'spine_0', smooth=60, at=lean, open_=True)
    p.add(lathe([(0.335, 0.885), (0.338, 0.930), (0.318, 0.945), (0.296, 0.930), (0.285, 0.893), (0.01, 0.885)], 36), 'glaze', 'spine_0', at=lean)
    inside = lathe([(q[0] - 0.045, q[1] - 0.02) for q in shape[:-3]] + [(0.30, 0.78), (0.01, 0.78)], 28)
    bmesh.ops.reverse_faces(inside, faces=inside.faces)
    p.add(inside, 'glaze', 'spine_0', at=lean, open_=True)
    p.add(ring_of([(0.624 * math.cos(TAU * i / 40), 0.624 * math.sin(TAU * i / 40), 0.232) for i in range(40)], 0.024, 8), 'gold', 'spine_0', at=lean)
    ear = smooth_line([(0, 0.54, 0.72), (0, 0.78, 0.80), (0, 0.95, 0.68), (0, 0.92, 0.48), (0, 0.74, 0.36), (0, 0.60, 0.40)], 5)
    p.add(tube(ear, [0.045, 0.043, 0.040, 0.038] + [0.036] * (len(ear) - 6) + [0.040, 0.045], 10, flat=1.0), 'glaze', 'spine_1', at=lean)
    p.add(tube(smooth_line([(0, 0.70, 0.815), (0, 0.83, 0.835), (0, 0.93, 0.76)], 4), [0.012] + [0.022] * 7 + [0.012], 6), 'gold', 'spine_1', at=lean)
    # who lives in it
    p.add(put(ball(0.54, 0.52, 0.17, 24, 12), (0, -0.02, 0.27)), 'crabshell', 'spine_0', smooth=180)
    for v in ():
        pass
    p.add(put(ball(0.30, 0.16, 0.13, 16, 8), (0, -0.50, 0.25)), 'crabshell', 'spine_0', smooth=180)
    stalk = [(0.13, -0.56, 0.30), (0.16, -0.70, 0.42), (0.185, -0.76, 0.54)]
    p.add(tube(stalk, [0.040, 0.030, 0.034], 8), 'crabshell', 'spine_0', smooth=60, mirror=True)
    bead_eye(p, (0.19, -0.785, 0.60), (0.25, -0.9, 0.25), 0.082, 'spine_0', ring='silver', look=(0.05, 0.0))
    for s in (-0.05, 0.05):
        p.add(tube([(s, -0.655, 0.22), (s * 1.8, -0.70, 0.17), (s * 0.8, -0.71, 0.12)], [0.022, 0.018, 0.008], 6), 'silver', 'spine_0')
    # its legs are the handles of coffee spoons, its claws are sugar tongs
    for i in range(3):
        y = -0.25 + 0.25 * i
        out = (i - 1) * 0.34
        line = smooth_line([(0.40, y, 0.27), (0.66, y + out * 0.3, 0.37), (0.90, y + out * 0.75, 0.36), (1.06, y + out * 1.05, 0.17), (1.13, y + out * 1.2, 0.0)], 4)
        radii = [0.060 - 0.028 * k / (len(line) - 1) for k in range(len(line))]
        p.add(tube(line, radii, 8, flat=0.5), 'silver', fin(f'leg_L{i}', lambda q: {'spine_0': 1.0}, (0.42, y, 0.27), 0.14), smooth=60, mirror=True)
        p.add(put(ball(0.058, 0.058, 0.03, 10, 6), line[8]), 'silver', f'leg_L{i}', mirror=True)
    arm = fin('fin_L', lambda q: {'spine_0': 1.0}, (0.36, -0.40, 0.26), 0.16)
    line = smooth_line([(0.34, -0.38, 0.26), (0.60, -0.50, 0.33), (0.74, -0.68, 0.33)], 4)
    p.add(tube(line, [0.060, 0.056, 0.052, 0.050, 0.048, 0.048, 0.050, 0.054, 0.060], 8, flat=0.6), 'silver', arm, smooth=60, mirror=True)
    for s in (1, -1):
        prong = smooth_line([(0.74, -0.67, 0.33), (0.74 + 0.10 * s, -0.79, 0.335), (0.72 + 0.10 * s, -0.94, 0.33), (0.69 + 0.035 * s, -1.02, 0.32)], 4)
        p.add(tube(prong, [0.050 - 0.012 * k / 12 for k in range(13)], 8, flat=0.42), 'silver', 'fin_L', smooth=60, mirror=True)
        # each ends in a little shell
        shell_ = put(lathe([(0.012, 0), (0.060, 0.012), (0.072, 0.034), (0.060, 0.034), (0.010, 0.014)], 14, wave=lambda a: 1 + 0.10 * abs(math.sin(4 * a))),
                     (0.685 + 0.050 * s, -1.03, 0.32), (0, -90 * s, 0))
        p.add(shell_, 'silver', 'fin_L', smooth=40, mirror=True)
    p.add(put(ball(0.062, n=12, m=6), (0.74, -0.67, 0.335), scale=(1, 1, 0.8)), 'gold', 'fin_L', mirror=True)


# ---- 4: the key of a house nobody knows any more

def eel(p, w):
    body = Body([(-0.72, 0.0, 0.050, 0.062), (-0.62, 0.0, 0.070, 0.085), (-0.35, 0, 0.078, 0.096), (0.05, 0, 0.074, 0.090), (0.40, 0, 0.062, 0.074),
                 (0.70, 0, 0.048, 0.056), (0.96, 0, 0.040, 0.044)], 14, 7)
    p.add(body.skin(), 'bronze', w, smooth=180)
    for y, r, wide in ((-0.69, 0.040, 0.020), (-0.64, 0.024, 0.014), (-0.30, 0.018, 0.012), (-0.26, 0.030, 0.018), (-0.22, 0.018, 0.012), (0.22, 0.018, 0.012), (0.26, 0.028, 0.017),
                       (0.30, 0.018, 0.012), (0.66, 0.022, 0.014), (0.98, 0.016, 0.014)):
        _, hx, hz = body.at(y)
        ring = [(hx * math.cos(TAU * i / 18), y, hz * math.sin(TAU * i / 18)) for i in range(18)]
        p.add(ring_of(ring, r, 8, flat=0.9), 'brass', w, smooth=180)
    # the bow is its head: a trefoil, its hole an eye
    def loop(cy, cz, ry, rz, r, stuff='brass', bone='spine_0', n=22):
        p.add(ring_of([(0, cy + ry * math.cos(TAU * i / n), cz + rz * math.sin(TAU * i / n)) for i in range(n)], r, 8), stuff, bone, smooth=180)
    loop(-0.855, 0.0, 0.115, 0.135, 0.032)
    loop(-0.800, 0.175, 0.060, 0.062, 0.022, n=16)
    loop(-0.800, -0.175, 0.060, 0.062, 0.022, n=16)
    p.add(put(ball(0.055, 0.115, 0.135, 16, 10), (0, -0.855, 0)), 'soot', 'spine_0', smooth=180)
    p.add(put(ball(0.052, 0.082, 0.082, 16, 10), (0.030, -0.862, 0.010)), 'amber', 'spine_0', smooth=180, mirror=True)
    p.add(put(ball(0.018, 0.026, 0.060, 10, 8), (0.071, -0.866, 0.010)), 'jet', 'spine_0', smooth=180, mirror=True)
    for s, long in ((1, 0.13), (-1, 0.115)):
        snout = put(kit.soft([(0, 0, 0, 0.052, 0.030), (0, 0.004, 0.05, 0.050, 0.030), (0, 0.010, long, 0.022, 0.014)], 10, 3), (0, -0.945, 0.028 * s), (90 + 9 * s, 0, 0))
        p.add(snout, 'brass', 'spine_0', smooth=70)
        for k in range(3):
            tooth = lathe([(0.011, 0), (0.007, 0.018), (0.001, 0.034)], 5)
            p.add(put(tooth, (0.032 - 0.006 * k, -0.975 - 0.034 * k, 0.014 * s + 0.004 * s), (0 if s < 0 else 180, 0, 0)), 'pearl', 'spine_0', mirror=True)
    # the wards of other keys stand along its back
    rng = p.rng
    for k in range(17):
        y = -0.55 + 0.068 * k
        top = body.at(y)[2]
        high = (0.070, 0.115, 0.055, 0.135, 0.090)[k % 5] * (1 - 0.35 * k / 17)
        lean = place((0, y, top - 0.02), (-16, 0, 0))
        p.add(box(0.026, 0.046, high + 0.02, 0.9), 'verdigris' if k % 3 == 1 else 'bronze', w, bevel=0.006, at=lean)
        if k % 5 == 3:
            p.add(put(box(0.027, 0.030, 0.030), (0, 0.036, high - 0.018)), 'bronze', w, bevel=0.005, at=lean)
    # and its own bit is its tail
    bit = [(0.70, -0.02), (0.70, -0.26), (0.765, -0.26), (0.765, -0.16), (0.80, -0.16), (0.80, -0.33), (0.865, -0.33), (0.865, -0.20), (0.90, -0.20), (0.90, -0.29), (0.955, -0.29), (0.955, -0.02)]
    p.add(slab(bit, 0.050), 'bronze', w, smooth=30, bevel=0.008, at=Matrix.Rotation(math.pi / 2, 4, 'Z'))
    p.add(slab([(0.74, 0.02), (0.76, 0.16), (0.83, 0.20), (0.90, 0.13), (0.92, 0.02)], 0.036), 'bronze', w, smooth=30, bevel=0.008, at=Matrix.Rotation(math.pi / 2, 4, 'Z'))
    at = (0.070, -0.52, -0.01)
    leaf = plate(outline([(0, 0.022), (0.10, 0.075), (0.20, 0.055), (0.20, 0.055), (0.155, 0.01), (0.22, -0.02), (0.22, -0.02), (0.10, -0.065), (0, -0.022)], 4), 0.018, 0.010)
    p.add(leaf, 'brass', fin('fin_L', w, at, 0.06), smooth=60, at=place(at, (0, 20, -46)), mirror=True)
    # whose it was
    p.add(tube(smooth_line([(0.0, 0.60, 0.05), (0.075, 0.60, 0.0), (0.03, 0.605, -0.10), (0.0, 0.62, -0.13)], 4), 0.008, 5), 'twine', w)
    card = [[(0.010 * math.sin(3 * u), 0.62 + 0.24 * (u - 0.5) * 0.55, -0.125 - 0.24 * v) for u in (0, 0.33, 0.66, 1)] for v in (0, 0.33, 0.66, 1)]
    p.add(own_by(sheet(card, 0.010), lambda c: ((-0.125 - c.z) / 0.24, 0.5 + (c.y - 0.62) / 0.26 * 0.95)), 'tag', w, smooth=30)


# ---- 5: a storm lamp that never went out

def puffer(p, w):
    y0 = -0.22
    at = place((0, y0, 0))
    glass = kit.curved([(0.36, -0.52), (0.60, -0.36), (0.70, -0.06), (0.62, 0.24), (0.40, 0.44)], 5)
    bm = lathe(glass, 28)

    def shine(c, n):
        # a flame stands in it, and lights the glass near it most
        near = math.exp(-((c.z + 0.12) / 0.26) ** 2)
        low = lerp((0.50, 0.10, 0.012), (1.0, 0.46, 0.085), near)
        return lerp(low, (1.0, 0.80, 0.40), near ** 5 * 0.8)
    p.add(paint(bm, shine), 'flame', w, smooth=180, at=at)
    p.add(lathe([(0.01, -0.80), (0.36, -0.80), (0.40, -0.77), (0.46, -0.72), (0.47, -0.62), (0.44, -0.57), (0.40, -0.55), (0.39, -0.49), (0.01, -0.48)], 26), 'tin', w, smooth=40, at=at)
    p.add(lathe([(0.01, 0.41), (0.43, 0.41), (0.45, 0.44), (0.43, 0.48), (0.36, 0.52), (0.28, 0.60), (0.26, 0.68), (0.32, 0.70), (0.33, 0.73), (0.20, 0.80), (0.07, 0.84), (0.01, 0.845)], 26), 'tin', w, smooth=40, at=at)
    for k in range(8):
        a = TAU * (k + 0.5) / 8
        p.add(put(ball(0.030, 0.030, 0.045, 8, 5), (0.268 * math.cos(a), y0 + 0.268 * math.sin(a), 0.635)), 'soot', w)
    # the cage: its wires leave the face free
    for a in (42, 90, 138, 180 + 42, 270 - 48 + 90 - 0, 0):
        pass
    for deg in (18, 162, 65, 115):
        a = math.radians(deg)
        line = [(0.46, -0.60), (0.60, -0.44), (0.735, -0.10), (0.68, 0.20), (0.50, 0.42), (0.40, 0.50)]
        p.add(tube(smooth_line([(r * math.cos(a), y0 + r * math.sin(a), z) for r, z in line], 4), 0.020, 6), 'rust', w, smooth=60)
    back = [(0.735 * math.cos(math.radians(d)), y0 + 0.735 * math.sin(math.radians(d)), -0.08) for d in range(-14, 195, 9)]
    p.add(tube(back, 0.018, 6), 'rust', w, smooth=60)
    # the handle, thrown back
    hoop = smooth_line([(0.44, y0 + 0.02, 0.44), (0.52, y0 + 0.16, 0.62), (0.36, y0 + 0.34, 0.90), (0.0, y0 + 0.40, 1.00), (-0.36, y0 + 0.34, 0.90), (-0.52, y0 + 0.16, 0.62), (-0.44, y0 + 0.02, 0.44)], 5)
    p.add(tube(hoop, 0.018, 6), 'rust', w, smooth=60)
    p.add(tube([(0.14, y0 + 0.392, 0.985), (0, y0 + 0.402, 1.0), (-0.14, y0 + 0.392, 0.985)], 0.040, 10), 'wood', w)
    # nails, for spines
    for count, r, z, lean in ((12, 0.455, -0.67, 100), (10, 0.42, 0.50, 58), (7, 0.24, 0.755, 34)):
        for k in range(count):
            a = TAU * (k + 0.25) / count
            way = Matrix.Rotation(a, 4, 'Z') @ Matrix.Rotation(math.radians(lean), 4, 'Y')
            nail = lathe([(0.026, 0), (0.020, 0.02), (0.017, 0.10), (0.001, 0.17)], 6)
            p.add(nail, 'iron', w, smooth=60, at=Matrix.Translation((r * math.cos(a), y0 + r * math.sin(a), z)) @ way)
    # a face
    for x in (0.30,):
        q = Vector((x, y0 - 0.60, 0.13))
        n = Vector((0.45, -0.88, 0.16))
        bead_eye(p, q, n, 0.135, w, ring='brass', look=(-0.12, 0.05))
        brow = smooth_line([(x - 0.13, y0 - 0.70, 0.30), (x + 0.02, y0 - 0.64, 0.355), (x + 0.17, y0 - 0.50, 0.32)], 4)
        p.add(tube(brow, [0.012] + [0.030] * 7 + [0.012], 7), 'tin', w, mirror=True)
    mouth = place((0, y0 - 0.70, -0.20), (90, 0, 0))
    p.add(lathe([(0.088, -0.03), (0.104, 0.02), (0.098, 0.075), (0.070, 0.085), (0.050, 0.05), (0.01, 0.03)], 18), 'brass', w, smooth=60, at=mouth)
    p.add(put(ball(0.052, 0.052, 0.02, 12, 5), (0, 0, 0.055)), 'soot', w, at=mouth)
    # its tail is a tin fan
    p.add(put(lathe([(0.20, 0.0), (0.17, 0.05), (0.10, 0.22), (0.060, 0.36), (0.01, 0.38)], 16), (0, y0 + 0.60, -0.08), (-90, 0, 0)), 'tin', w, smooth=40)
    root = Vector((0, 0.62, -0.08))

    def fan(root, long, open_, folds, away):
        rows = []
        for k in (0.12, 0.5, 0.8, 1.0):
            row = []
            for i in range(2 * folds + 1):
                a = math.radians(-open_ + 2 * open_ * i / (2 * folds))
                row.append(root + away @ Vector(((0.018 if i % 2 else -0.018) * k, long * k * math.cos(a), long * k * math.sin(a))))
            rows.append(row)
        return sheet(rows, 0.016)
    p.add(fan(root, 0.42, 56, 7, Matrix.Identity(3)), 'tin', w, smooth=14)
    at = Vector((0.60, 0.02, -0.12))
    p.add(fan(at, 0.40, 40, 5, Matrix.Rotation(math.radians(-48), 3, 'Z') @ Matrix.Rotation(math.radians(24), 3, 'Y')), 'tin', fin('fin_L', w, at, 0.12), smooth=14, mirror=True)
    p.add(put(ball(0.05), at), 'brass', w, mirror=True)


# ---- 6: a spoon, a fork, and what they were given for the silver wedding

def trout(p, w):
    body = Body([(-0.80, 0.0, 0.036, 0.028), (-0.70, 0.005, 0.070, 0.080), (-0.50, 0.01, 0.125, 0.180), (-0.22, 0.01, 0.155, 0.240), (0.10, 0.0, 0.140, 0.220),
                 (0.42, 0.0, 0.085, 0.130), (0.66, 0.0, 0.044, 0.078), (0.80, 0.0, 0.030, 0.062)], 22, 4)

    def tone(c, n):
        z = c.z - body.at(c.y)[0]
        line = math.exp(-((z + 0.005) / 0.036) ** 2) * between(-0.66, -0.52, c.y)
        silver = lerp((0.86, 0.87, 0.86), (0.30, 0.38, 0.44), between(-0.02, 0.17, z))
        return lerp(silver, (0.80, 0.34, 0.24), line)
    p.add(paint(body.skin(-0.50, None), tone), 'scales', w, smooth=180)
    p.add(body.skin(None, -0.50), 'silver', w, smooth=180)
    # a gill cover, engraved round
    line = [body.level(-0.50 + 0.055 * math.cos(t), 0.01 + 0.165 * math.sin(t), 0.004)[0] for t in np.linspace(-1.25, 1.25, 14)]
    p.add(tube(line, [0.006] + [0.017] * 12 + [0.006], 7), 'silver', w, smooth=180, mirror=True)
    for k in range(3):
        q, n = body.level(-0.56 - 0.012 * k, -0.075 + 0.028 * k, 0)
    # the bowl of a spoon before its mouth
    def bowl(u, v):
        a, r = u, v
        wide = 0.150 * r * (1 - 0.10 * math.cos(a))
        return (wide * math.sin(a), -0.955 - 0.155 * r * math.cos(a), 0.012 - 0.060 * (1 - r * r) + 0.012 * r)
    us = [TAU * i / 26 for i in range(27)]
    rows = [[bowl(u, v) for u in us] for v in (1.0, 0.93, 0.75, 0.5, 0.25, 0.02)]
    p.add(sheet(rows, 0.018), 'silver', 'spine_0', smooth=70)
    neck = smooth_line([(0, -0.815, 0.010), (0, -0.78, 0.034), (0, -0.70, 0.050), (0, -0.62, 0.115)], 4)
    p.add(tube(neck, [0.040, 0.034, 0.030, 0.028, 0.026, 0.026, 0.026, 0.025, 0.024, 0.022, 0.018, 0.012, 0.006], 8, flat=0.7), 'silver', 'spine_0', smooth=180)
    q, n = body.level(-0.635, 0.048, -0.012)
    bead_eye(p, q, n, 0.055, 'spine_0', white='sapphire', black='jet', ring='gold', look=(0, 0))
    # a fork for a tail
    p.add(tube([(0, 0.74, 0), (0, 0.80, 0), (0, 0.84, 0)], [0.042, 0.058, 0.075], 10), 'silver', w, smooth=60)
    p.add(plate(outline([(0.79, 0.07), (0.84, 0.13), (0.88, 0.165), (0.905, 0.165), (0.905, 0.165), (0.905, -0.165), (0.905, -0.165), (0.88, -0.165), (0.84, -0.13), (0.79, -0.07)], 3), 0.030, 0.006), 'silver', w, smooth=50)
    for k in range(4):
        z = -0.142 + 0.0947 * k
        tine = smooth_line([(0, 0.895, z), (0, 0.98, z * 1.22), (0, 1.08, z * 1.50 + 0.012 * (1 if z > 0 else -1)), (0, 1.15, z * 1.78)], 3)
        p.add(tube(tine, [0.022, 0.021, 0.020, 0.019, 0.018, 0.017, 0.016, 0.013, 0.010, 0.006], 7, flat=1.3), 'silver', w, smooth=60)
    # the blade of a butter knife on its back
    p.add(plate(outline([(-0.16, 0.22), (-0.10, 0.38), (0.06, 0.46), (0.26, 0.42), (0.26, 0.42), (0.20, 0.30), (0.20, 0.17), (0.0, 0.18)], 4), 0.014, 0.010), 'silver', w, smooth=60)
    p.add(plate(outline([(0.24, -0.15), (0.30, -0.29), (0.42, -0.33), (0.46, -0.28), (0.46, -0.28), (0.40, -0.18), (0.42, -0.11)], 4), 0.014, 0.008), 'silver', w, smooth=60)
    at = (0.135, -0.27, -0.10)
    leaf = plate(outline([(0, 0.022), (0.10, 0.030), (0.20, 0.060), (0.30, 0.045), (0.34, 0.0), (0.30, -0.045), (0.20, -0.055), (0.10, -0.028), (0, -0.022)], 4), 0.014, 0.012)
    p.add(leaf, 'silver', fin('fin_L', w, at, 0.08), smooth=60, at=place(at, (0, 26, -40)), mirror=True)


# ---- 7: a toy that somebody wound up too far

def pike(p, w):
    core = Body([(-0.50, 0.0, 0.080, 0.095), (-0.30, 0, 0.100, 0.125), (0.30, 0, 0.100, 0.125), (0.62, 0, 0.055, 0.075), (0.80, 0, 0.030, 0.045)], 12, 2)
    p.add(core.skin(), 'soot', w, smooth=60)
    outer = Body([(-0.54, 0.0, 0.095, 0.115), (-0.30, 0.0, 0.126, 0.155), (0.10, 0.0, 0.126, 0.158), (0.40, 0, 0.094, 0.120), (0.66, 0, 0.056, 0.080), (0.80, 0, 0.040, 0.062)], 20, 3, power=2.5)
    ends = (-0.54, -0.33, -0.12, 0.09, 0.29, 0.47, 0.63, 0.79)
    for k, (a, b) in enumerate(zip(ends, ends[1:])):
        stuff = 'enamel' if k in (1, 4) else 'plates'
        p.add(outer.skin(a + 0.012, b - 0.012, grow=0.004), stuff, w, smooth=50, bevel=0.006)
        for y, r in ((a + 0.022, 0.012), (b - 0.022, 0.010)):
            z, hx, hz = outer.at(y)
            loop = [outer.on(y, 360 * i / 26, 0.004)[0] for i in range(26)]
            p.add(ring_of(loop, r, 6), 'brass', w, smooth=180)
        for deg in (28, 62, -28, -62):
            q, n = outer.on((a + b) / 2 - 0.045, deg, 0.004)
            rivet(p, q, n, 0.015, 'brass', w)
            q, n = outer.on((a + b) / 2 + 0.045, deg, 0.004)
            rivet(p, q, n, 0.013, 'brass', w)
    # works that show in its sides
    for y, z, r, teeth in ((-0.015, 0.01, 0.092, 12), (0.105, -0.045, 0.060, 8)):
        q, n = outer.level(y, z, 0.006)
        m = facing(q, (1, 0, 0))
        p.add(gear(r, r * 0.30, teeth, 0.022), 'brass' if teeth == 12 else 'steel', w, smooth=30, bevel=0.003, at=m, mirror=True)
        for i in range(4):
            a = TAU * i / 4 + 0.4
            p.add(tube([(r * 0.28 * math.cos(a), r * 0.28 * math.sin(a), 0.012), (r * 0.8 * math.cos(a), r * 0.8 * math.sin(a), 0.012)], 0.009, 5), 'steel', w, at=m, mirror=True)
        p.add(lathe([(0.022, 0), (0.022, 0.034), (0.012, 0.042), (0.001, 0.042)], 10), 'enamel', w, at=m, mirror=True)
    # a long snout, its two halves full of teeth
    upper = Body([(-1.0, 0.012, 0.040, 0.016), (-0.90, 0.018, 0.050, 0.026), (-0.74, 0.034, 0.066, 0.046), (-0.60, 0.050, 0.090, 0.078), (-0.52, 0.040, 0.098, 0.095)], 16, 3, power=2.4)
    lower = Body([(-0.98, -0.040, 0.036, 0.012), (-0.88, -0.044, 0.044, 0.017), (-0.72, -0.052, 0.060, 0.026), (-0.56, -0.066, 0.086, 0.044), (-0.50, -0.060, 0.092, 0.060)], 14, 3, power=2.4)
    p.add(upper.skin(), 'plates', 'spine_0', smooth=60)
    p.add(lower.skin(), 'plates', 'spine_0', smooth=60)
    for k in range(6):
        y = -0.965 + 0.062 * k
        for body, s in ((upper, -1), (lower, 1)):
            z, hx, hz = body.at(y + (0.03 if s > 0 else 0))
            tooth = lathe([(0.010, 0), (0.007, 0.022), (0.001, 0.046)], 5)
            p.add(put(tooth, (hx * 0.86, y + (0.03 if s > 0 else 0), z + s * hz * 0.6), (180 if s < 0 else 0, 0, 0)), 'steel', 'spine_0', mirror=True)
    p.add(tube([upper.level(y, z, 0.002)[0] for y, z in ((-0.96, 0.020), (-0.80, 0.036), (-0.62, 0.060))], 0.008, 6), 'brass', 'spine_0', mirror=True)
    q, n = upper.level(-0.585, 0.078, -0.004)
    m = facing(q, n)
    p.add(lathe([(0.058, -0.01), (0.060, 0.020), (0.050, 0.030), (0.042, 0.016)], 16), 'brass', 'spine_0', smooth=50, at=m, mirror=True)
    p.add(put(ball(0.045, n=14, m=8), (0, 0, 0.006), scale=(1, 1, 0.7)), 'lens', 'spine_0', smooth=180, at=m, mirror=True)
    p.add(put(ball(0.018, n=10, m=5), (0, 0, 0.034), scale=(1, 1, 0.4)), 'jet', 'spine_0', at=m, mirror=True)
    # the key
    y = 0.044
    top = outer.at(y)[2]
    p.add(lathe([(0.050, top - 0.02), (0.050, top + 0.010), (0.030, top + 0.018), (0.001, top + 0.018)], 14), 'brass', w, at=place((0, y, 0)))
    p.add(tube([(0, y, top), (0, y, top + 0.17)], 0.016, 8), 'steel', 'key')
    p.add(lathe([(0.026, top + 0.10), (0.030, top + 0.12), (0.024, top + 0.17), (0.016, top + 0.18)], 10), 'brass', 'key', at=place((0, y, 0)))
    for s in (1, -1):
        loop = [(0, y + s * (0.088 + 0.080 * math.cos(TAU * i / 18)), top + 0.215 + 0.070 * math.sin(TAU * i / 18) + 0.02 * s * math.cos(TAU * i / 18) * s) for i in range(18)]
        p.add(ring_of(loop, 0.022, 8), 'brass', 'key', smooth=180)
        p.add(put(ball(0.012, 0.062, 0.052, 12, 6), (0, y + s * 0.088, top + 0.215)), 'enamel', 'key')
    # fins far back, as pikes have them; the tail is a fan of plates
    for line in ([(0.40, 0.10), (0.46, 0.27), (0.58, 0.31), (0.66, 0.20), (0.62, 0.07)], [(0.42, -0.10), (0.48, -0.25), (0.60, -0.29), (0.67, -0.19), (0.63, -0.07)]):
        p.add(plate(outline(line, 4), 0.020, 0.006), 'enamel', w, smooth=50)
        middle = Vector((line[0][0] / 2 + line[-1][0] / 2, line[0][1]))
        for k in range(4):
            tip = Vector(line[1]).lerp(Vector(line[3]), k / 3)
            p.add(tube([(0, *middle), (0, *(middle.lerp(tip, 1.02)))], [0.018, 0.013], 6), 'brass', w)
    for k in range(7):
        a = math.radians(-54 + 18 * k)
        long = 0.265 + 0.045 * abs(k - 3) / 3
        feather = plate(outline([(0, 0.018), (long * 0.6, 0.040), (long, 0.030), (long * 1.05, 0.0), (long, -0.030), (long * 0.6, -0.040), (0, -0.018)], 3), 0.014, 0.004)
        p.add(feather, 'enamel' if k % 2 else 'plates', w, smooth=50, at=place((0.010 * (1 if k % 2 else -1), 0.76, 0), (math.degrees(a), 0, 0)))
    p.add(put(lathe([(0.001, -0.032), (0.050, -0.032), (0.050, 0.032), (0.001, 0.032)], 14), (0, 0.775, 0), (0, 90, 0)), 'brass', w, smooth=40, bevel=0.005)
    at = (0.118, -0.20, -0.085)
    leaf = plate(outline([(0, 0.030), (0.12, 0.065), (0.24, 0.050), (0.28, 0.0), (0.20, -0.050), (0, -0.030)], 4), 0.016, 0.006)
    p.add(leaf, 'enamel', fin('fin_L', w, at, 0.07), smooth=50, at=place(at, (0, 24, -40)), mirror=True)
    p.add(put(ball(0.030, n=10, m=6), at), 'brass', w, mirror=True)


# ---- 8: an umbrella the wind took

def jelly(p, w):
    ribs = [math.pi - i * math.pi / 3 for i in range(6)]

    def held(c, more=1.0):
        """What hangs from the ribs goes with the two next to it."""
        r = math.hypot(c.x, c.z)
        k = between(0.24, 0.46, r) * more
        out = {b: v * (1 - k) for b, v in w(c).items()}
        a = (math.pi - math.atan2(c.z, c.x)) % TAU / (math.pi / 3)
        i, t = int(a) % 6, a - int(a)
        out[f'rib_{i}'] = out.get(f'rib_{i}', 0) + k * (1 - t)
        out[f'rib_{(i + 1) % 6}'] = out.get(f'rib_{(i + 1) % 6}', 0) + k * t
        return out

    def dome(t, a, out=0.0):
        """t from its tip to its edge."""
        sag = 1 - abs(math.cos(3 * a))
        q = t * math.pi / 2 * 0.98
        r = (0.735 + out) * math.sin(q) * (1 - 0.085 * sag * t ** 1.5) + 0.012
        high = 0.36 + (0.565 + out) * math.cos(q) + 0.065 * sag * t ** 3
        return Vector((r * math.cos(a), -high, r * math.sin(a)))
    n, m = 48, 11
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    tint = bm.verts.layers.float_color.new('Paint')
    skins = []
    for out in (0.0, -0.016):
        grid = []
        for k in range(m + 1):
            row = []
            for i in range(n):
                a = TAU * i / n
                v = bm.verts.new(dome(k / m, a, out))
                v[own] = Vector((3.0 * a / TAU, 1.6 * k / m, 0))
                gore = int(((math.pi - a) % TAU) / (math.pi / 3) + 1e-6) % 2
                deep = lerp((0.150, 0.030, 0.270), (0.42, 0.095, 0.40), gore)
                edge = 1.0 if k >= m else 0.0
                v[tint] = (*lerp(lerp(deep, tuple(0.45 * c for c in deep), 1 - k / m), (0.80, 0.52, 0.20), edge), 1)
                if out:
                    v[tint] = (*[0.5 * c for c in deep], 1)
                row.append(v)
            grid.append(row)
        for a, b in zip(grid, grid[1:]):
            for i in range(n):
                j = (i + 1) % n
                bm.faces.new((a[i], a[j], b[j], b[i]) if out == 0 else (a[i], b[i], b[j], a[j]))
        skins.append(grid)
    for i in range(n):
        j = (i + 1) % n
        bm.faces.new((skins[0][-1][i], skins[0][-1][j], skins[1][-1][j], skins[1][-1][i]))
    p.add(bm, 'silk', held, smooth=70, open_=True)
    for i, a in enumerate(ribs):
        p.add(tube([dome(t, a, -0.022) for t in (0.05, 0.2, 0.4, 0.6, 0.8, 1.0)] + [dome(1.0, a, 0.02) + Vector((0, 0.05, 0))], [0.013] * 6 + [0.010], 6), 'steel', held)
        mid = dome(0.62, a, -0.03)
        p.add(tube([(0.03 * math.cos(a), -0.46, 0.03 * math.sin(a)), mid], 0.010, 5), 'steel', held)
        tip = dome(1.0, a, 0.02) + Vector((0, 0.085, 0))
        p.add(put(ball(0.042, 0.055, 0.042, 12, 8), tip), 'dew', held, smooth=180)
        # ribbons, and strings of beads between them
        def trail(c, k=a):
            t = between(-0.30, 0.45, c.y)
            up = held(c)
            down = w(c)
            return {b: up.get(b, 0) * (1 - 0.8 * t) + down.get(b, 0) * 0.8 * t for b in set(up) | set(down)}
        long = 0.95 - 0.16 * (i % 3)
        line, radii = [], []
        for k in range(15):
            t = k / 14
            q = tip.lerp(Vector((tip.x * 0.58, tip.y + long, tip.z * 0.58)), t)
            q += Vector((-math.sin(a), 0, math.cos(a))) * 0.060 * math.sin(7 * t + i) * t ** 0.5 + Vector((math.cos(a), 0, math.sin(a))) * 0.05 * math.sin(5 * t + 2 * i) * t
            line.append(q)
            radii.append(0.040 * (1 - 0.65 * t) + 0.004)
        p.add(tube(line, radii, 6, flat=0.22), 'ribbon', trail, smooth=60)
        b = a + math.pi / 6
        root = dome(1.0, b, 0.0)
        for k in range(5):
            q = root.lerp(Vector((root.x * 0.75, root.y + 0.42, root.z * 0.75)), (k + 0.6) / 5)
            p.add(put(ball(0.024 - 0.003 * k, n=8, m=5), q), 'mother' if k % 2 else 'dew', trail, smooth=180)
        p.add(tube([root, Vector((root.x * 0.75, root.y + 0.42, root.z * 0.75))], 0.005, 4), 'thread', trail)
    p.add(put(lathe([(0.055, 0.0), (0.040, 0.03), (0.020, 0.05), (0.017, 0.10), (0.001, 0.125)], 12), (0, -0.905, 0), (90, 0, 0)), 'brass', w, smooth=50)
    p.add(tube([(0, -0.92, 0), (0, 0.42, 0)], 0.017, 8), 'steel', w)
    p.add(put(lathe([(0.017, -0.05), (0.034, -0.04), (0.034, 0.04), (0.017, 0.05)], 10), (0, -0.46, 0), (90, 0, 0)), 'brass', w)
    crook = smooth_line([(0, 0.34, 0), (0, 0.56, 0), (0, 0.78, 0.0), (0, 0.94, -0.05), (0, 0.985, -0.17), (0, 0.90, -0.275), (0, 0.78, -0.255)], 5)
    p.add(tube(crook, [0.030, 0.031] + [0.034] * (len(crook) - 2), 10), 'wood', w, smooth=180)
    p.add(tube([crook[-1], crook[-1] + Vector((0, -0.03, 0.006))], 0.038, 10), 'brass', w, bevel=0.006)
    p.add(put(lathe([(0.030, -0.025), (0.040, -0.02), (0.040, 0.02), (0.030, 0.025)], 12), (0, 0.36, 0), (90, 0, 0)), 'brass', w)
    # tied once with a bow
    for s in (1, -1):
        p.add(tube(smooth_line([(0, 0.46, 0.03), (0.09 * s, 0.43, 0.07), (0.12 * s, 0.50, 0.05), (0, 0.46, 0.03)], 4), 0.020, 6, flat=0.3), 'ribbon', w)


# ---- 9: a letter that never came

def ray(p, w):
    long, wide = 1.12, 0.37
    front = -0.94

    def flat(bm):
        """From the middle plane to lying down: what was up is aside."""
        return kit.moved(bm, Matrix(((0, 0, -1, 0), (0, 1, 0, 0), (1, 0, 0, 0), (0, 0, 0, 1))))
    # the cover, a cushion of what is in it
    rows, m = [], 10
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')

    def high(u, v):
        return 0.062 * max(0.0, 1 - abs(2 * u - 1) ** 3.5) ** 0.7 * max(0.0, 1 - abs(2 * v - 1) ** 5) ** 0.7
    grids = []
    for s in (1, -1):
        grid = []
        for j in range(m + 1):
            row = []
            for i in range(m + 1):
                u, v = i / m, j / m
                q = bm.verts.new((wide * (1 - 2 * u), front + long * (1 - v), s * (0.008 + high(u, v)) + 0.030 * abs(2 * u - 1) ** 2))
                q[own] = Vector((u, v, 0))
                row.append(q)
            grid.append(row)
        for a, b in zip(grid, grid[1:]):
            for i in range(m):
                bm.faces.new((a[i], a[i + 1], b[i + 1], b[i])).material_index = 0
        grids.append(grid)
    lower = bm.copy()
    keep_top = {v.index for row in grids[0] for v in row}
    bm.verts.index_update()
    p.add(_half(bm, True), 'envelope', w, smooth=60, open_=False)
    p.add(_half(lower, False), 'paper', w, smooth=60, open_=False)
    rim = [(wide * (1 - 2 * u), front + long * (1 - v)) for u, v in [(i / m, 0) for i in range(m)] + [(1, j / m) for j in range(m)] + [(1 - i / m, 1) for i in range(m)] + [(0, 1 - j / m) for j in range(m)]]
    p.add(ring_of([(x, y, 0.030 * (x / wide) ** 2) for x, y in rim], 0.010, 6), 'paper', w)
    # its folds and its seal, on its belly
    for a, b in (((wide, front + 0.02), (0.02, front + 0.62)), ((wide, front + long - 0.02), (0.02, front + 0.52))):
        line = [Vector((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, 0)) for t in np.linspace(0, 1, 8)]
        for q in line:
            u, v = 0.5 - q.x / wide / 2, 1 - (q.y - front) / long
            q.z = -(0.010 + high(u, v)) + 0.030 * abs(2 * u - 1) ** 2
        p.add(tube(line, 0.009, 5), 'paper', w, mirror=True)
    seal = lathe([(0.001, 0), (0.125, 0), (0.135, 0.018), (0.118, 0.038), (0.095, 0.034), (0.085, 0.022), (0.001, 0.022)], 22, wave=lambda a: 1 + 0.05 * math.sin(3 * a + 1) + 0.03 * math.sin(7 * a))
    p.add(put(seal, (0, front + 0.56, -0.064), (180, 0, 0)), 'wax', w, smooth=50)
    p.add(put(slab(outline([(-0.012, -0.045), (0.012, -0.045), (0.018, 0.02), (0.0, 0.055), (-0.018, 0.02)], 3), 0.012), (0, front + 0.56, -0.090), (90, 0, 0)), 'wax', w)
    # the letter itself puts out its leaves on both sides
    for layer, (reach, back, lift, shift) in enumerate(((0.66, 0.0, 0.0, 0.0), (0.47, 0.10, -0.022, 0.35))):
        rows = []
        for j in range(12):
            v = j / 11
            row = []
            for i in range(11):
                u = i / 10
                tip = Vector((0.33 + reach, -0.24 + back, 0.0))
                edge = Vector((0.32, front + 0.10 + back + (long - 0.24 - back) * v, 0.0))
                q = edge.lerp(tip, u ** 1.15)
                q.y += -0.16 * math.sin(math.pi * u) * (1 - 2 * v) * 0.55 + 0.05 * u * (1 - v)
                q.z = 0.028 + lift + 0.050 * u * u + 0.018 * math.sin(7 * v + 2 * u) * u
                row.append(q)
            rows.append(row)

        def wing(c):
            k = between(0.30, 0.52, abs(c.x))
            out = {b: s * (1 - k) for b, s in w(c).items()}
            out['fin_L'] = k
            return out
        p.add(own_by(sheet(rows, 0.012), lambda c, s=shift: (0.5 + s - c.x * 0.80, 0.42 - c.y * 0.80)), 'written', wing, smooth=50, mirror=True)
    # tied with twine, which goes on as its tail
    def over(x, y, s=1):
        u, v = 0.5 - x / wide / 2, 1 - (y - front) / long
        return Vector((x, y, s * (0.020 + high(min(1, max(0, u)), min(1, max(0, v)))) + 0.030 * abs(2 * u - 1) ** 2))
    y1 = front + 0.40
    for s in (1, -1):
        p.add(tube([over(x, y1, s) for x in np.linspace(-wide * 1.01, wide * 1.01, 13)], 0.012, 6), 'twine', w)
        p.add(tube([over(-0.13, y, s) for y in np.linspace(front - 0.003, front + long + 0.003, 15)], 0.012, 6), 'twine', w)
    knot = over(-0.13, y1)
    p.add(put(ball(0.034, 0.030, 0.026, 10, 6), knot), 'twine', w)
    for s in (1, -1):
        p.add(tube(smooth_line([knot, knot + Vector((0.09 * s, 0.05, 0.05)), knot + Vector((0.15 * s, 0.02, 0.03)), knot + Vector((0.10 * s, -0.03, 0.01)), knot], 4), 0.010, 5), 'twine', w)
        p.add(tube(smooth_line([knot, knot + Vector((0.06 * s, 0.09, 0.03)), knot + Vector((0.10 * s, 0.20, 0.0))], 4), 0.010, 5), 'twine', w)
    line = smooth_line([(0, 0.15, 0.0), (0, 0.35, 0.012), (0, 0.60, -0.010), (0, 0.85, 0.010), (0, 1.0, 0.0)], 7)
    for k in range(3):
        twist = [q + Vector((0.013 * math.cos(TAU * (i / 5 + k / 3)), 0, 0.013 * math.sin(TAU * (i / 5 + k / 3)))) for i, q in enumerate(line)]
        p.add(tube(twist, 0.0135, 5), 'twine', w, smooth=60)
    p.add(put(ball(0.040, 0.046, 0.040, 10, 6), (0, 0.17, 0)), 'twine', w)
    p.add(put(ball(0.034, 0.040, 0.034, 10, 6), (0, 0.93, 0.004)), 'wax', w)
    for k in range(6):
        a = TAU * k / 6
        p.add(tube([(0, 0.95, 0), (0.020 * math.cos(a), 1.01, 0.020 * math.sin(a)), (0.038 * math.cos(a), 1.08, 0.034 * math.sin(a))], [0.007, 0.006, 0.003], 4), 'twine', w)
    q = over(0.185, front + 0.13)
    bead_eye(p, q, (0.25, -0.5, 0.85), 0.050, 'spine_0', look=(0, 0.15), ring='brass')


def _half(bm, top):
    """One of the two skins of a cushion, given a little of the other's place by its rim."""
    middle = {f: sum((v.co.z for v in f.verts)) / len(f.verts) for f in bm.faces}
    bm.faces.ensure_lookup_table()
    n = len(bm.faces) // 2
    bmesh.ops.delete(bm, geom=bm.faces[n:] if top else bm.faces[:n], context='FACES')
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if not v.link_faces], context='VERTS')
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    if (sum(f.normal.z for f in bm.faces) > 0) != top:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    bmesh.ops.solidify(bm, geom=bm.faces[:], thickness=0.006)
    return bm


# ---- 10: a glove, the left one

def squid(p, w):
    fingers = ((0.235, 0.60, 0.066), (0.080, 0.78, 0.072), (-0.080, 0.82, 0.072), (-0.235, 0.70, 0.068))
    forms = [Body([(-0.60, 0, 0.17, 0.115), (-0.48, 0, 0.215, 0.140), (-0.25, 0.01, 0.305, 0.175), (0.0, 0.01, 0.325, 0.165), (0.14, 0.0, 0.310, 0.110), (0.20, 0.0, 0.27, 0.07)], 24, 3, power=2.3).skin()]
    for x, end, r in fingers:
        bend = 0.05 * math.sin(9 * x)
        line = smooth_line([(x * 0.92, 0.02, 0), (x * 1.0, 0.25, 0.01), (x * 1.18, 0.25 + (end - 0.25) * 0.55, -0.01 + bend), (x * 1.24, end, -0.03 + bend * 1.4)], 4)
        forms.append(tube(line, [r * (1.12 - 0.20 * k / 12) for k in range(13)], 12))
        forms.append(put(ball(r * 0.95, n=12, m=8), line[-1]))
    thumb = smooth_line([(-0.18, -0.22, 0), (-0.36, -0.10, -0.01), (-0.50, 0.10, -0.03), (-0.55, 0.32, -0.05)], 4)
    forms.append(tube(thumb, [0.115 - 0.045 * k / 12 for k in range(13)], 12))
    forms.append(put(ball(0.072, n=12, m=8), thumb[-1]))
    skin, _ = kit.flesh(forms, 0.022, 5, 3600)

    def held(c):
        k = between(0.30, 0.46, -c.x) * (1 - between(0.30, 0.50, abs(c.y - 0.05))) if c.x < 0 else 0.0
        if c.y > 0.24 and c.x > -0.42:
            k = 0.0
        out = {b: s * (1 - k) for b, s in w(c).items()}
        out['fin_R'] = k
        return out
    p.add(skin, 'leather', held, smooth=180)
    # three seams down its back, and a strap
    for x in (-0.135, 0.0, 0.135):
        line = smooth_line([(x * 0.75, -0.42, 0.150), (x, -0.25, 0.180 - abs(x) * 0.18), (x * 1.05, -0.02, 0.172 - abs(x) * 0.18)], 5)
        p.add(tube(line, [0.006] + [0.016] * 9 + [0.006], 7), 'leather', w, smooth=180)
        stitches(p, [q + Vector((0.026, 0, 0.004)) for q in line], 0.035, 'thread', w, 0.007, 0.8, mirror=False)
        stitches(p, [q + Vector((-0.026, 0, 0.004)) for q in line], 0.035, 'thread', w, 0.007, 0.8, mirror=False)
    loop = [Vector((0.200 * math.cos(TAU * i / 26), -0.555, 0.135 * math.sin(TAU * i / 26))) for i in range(26)]
    strap = ring_of(loop, 0.016, 8)
    for v in strap.verts:
        v.co.y = -0.555 + (v.co.y + 0.555) * 2.6
    p.add(strap, 'jet_leather', w, smooth=60)
    buckle = [(0.055 * math.copysign(1, math.cos(a)) * min(1, abs(1.4 * math.cos(a))), -0.555 + 0.052 * math.copysign(1, math.sin(a)) * min(1, abs(1.4 * math.sin(a))), 0.152) for a in np.linspace(0, TAU, 25)[:-1]]
    p.add(ring_of(buckle, 0.011, 6), 'brass', w, smooth=60)
    p.add(tube([(0, -0.555, 0.156), (0.055, -0.555, 0.160)], 0.008, 6), 'brass', w)
    # the cuff's lace is what it steers with
    rows = []
    for t in (0, 0.25, 0.5, 0.75, 1.0):
        row = []
        for i in range(73):
            a = TAU * i / 72
            ruff = math.sin(12 * a) * 0.075 * t
            wide, high = 0.165 + 0.30 * t ** 1.1, 0.110 + 0.10 * t
            row.append((wide * math.cos(a) * (1 + ruff * 0.4), -0.60 - 0.36 * t + 0.07 * t * abs(math.sin(6 * a)) + ruff * 0.3 - 0.12 * t * abs(math.cos(a)), high * math.sin(a) + ruff * (0.6 + abs(math.cos(a)))))
        rows.append(row)

    def frill(c):
        k = between(0.20, 0.42, abs(c.x)) * between(-0.62, -0.85, c.y)
        out = {b: s * (1 - k) for b, s in w(c).items()}
        out['fin_L' if c.x > 0 else 'fin_R'] = k * 0.7
        return out
    p.add(sheet(rows, 0.014), 'lace', frill, smooth=80)
    p.add(put(ball(0.155, 0.05, 0.10, 16, 8), (0, -0.62, 0)), 'lining', w)
    bead_eye(p, (0.275, -0.03, 0.055), (0.86, 0.0, 0.5), 0.078, w, white='moonpearl', ring='brass', look=(0, 0))
    # press studs under its fingers
    for x, end, r in fingers:
        for k in range(3):
            y = 0.30 + (end - 0.34) * k / 2
            m = place((x * (1.05 + 0.18 * k / 2), y, -r * 1.02), (180, 0, 0))
            p.add(lathe([(0.030, -0.01), (0.032, 0.006), (0.020, 0.010), (0.012, 0.020), (0.001, 0.021)], 10), 'brass', w, smooth=50, at=m)


dye('jet_leather', (0.030, 0.018, 0.018), edge=(0.24, 0.13, 0.10), rough=0.36, scale=2.4, bump=0.2)


# ---- 11: from the sewing box

def swordfish(p, w):
    body = Body([(-0.36, 0.0, 0.118, 0.122), (-0.18, 0, 0.130, 0.155), (0.06, 0, 0.122, 0.162), (0.34, 0, 0.090, 0.120), (0.58, 0, 0.055, 0.070), (0.76, 0, 0.034, 0.040), (0.84, 0, 0.030, 0.034)], 20, 5)

    def tone(c, n):
        low = between(0.02, -0.075, c.z)
        return lerp(lerp((0.022, 0.085, 0.300), (0.012, 0.035, 0.140), between(0.06, 0.15, c.z)), (0.76, 0.74, 0.68), low)
    p.add(paint(body.skin(), tone), 'spool', w, smooth=180)
    # the thimble
    shape = kit.curved([(0.150, 0.0), (0.146, 0.05), (0.132, 0.16), (0.118, 0.215), (0.080, 0.250), (0.001, 0.262)], 4)
    cap = lathe(shape, 26)
    own_by(cap, lambda c: (abs((math.atan2(c.y, c.x) / TAU) % 1.0 - 0.5) * 2, c.z * 1.0))
    front = place((0, -0.315, 0), (90, 0, 0))
    p.add(cap, 'thimble', 'spine_0', smooth=60, at=front)
    p.add(lathe([(0.125, -0.012), (0.158, -0.012), (0.166, 0.002), (0.160, 0.018), (0.150, 0.024)], 26), 'silver', 'spine_0', smooth=60, at=front)
    p.add(ring_of([(0.149 * math.cos(TAU * i / 26), 0.149 * math.sin(TAU * i / 26), 0.050) for i in range(26)], 0.007, 6), 'gold', 'spine_0', at=front)
    # the needle
    p.add(tube([(0, -0.55, 0), (0, -0.62, 0), (0, -0.85, 0), (0, -1.0, 0)], [0.022, 0.020, 0.013, 0.002], 9), 'steel', 'spine_0', smooth=180)
    p.add(put(ball(0.012, 0.030, 0.026, 10, 6), (0, -0.60, 0)), 'soot', 'spine_0')
    red = smooth_line([(0.0, -0.60, 0.0), (0.03, -0.585, 0.05), (0.02, -0.50, 0.13), (0.0, -0.36, 0.19), (0.02, -0.24, 0.20), (0.0, -0.16, 0.155)], 5)
    p.add(tube(red, 0.0075, 5), 'dotted', w)
    q, n = body.level(-0.225, 0.045, -0.006)
    bead_eye(p, q, n, 0.046, 'spine_0', ring='brass', look=(0, 0))
    # a sail of a scrap, stretched on pins
    top = lambda y: body.at(y)[2]
    sail = outline([(-0.10, top(-0.10) - 0.02), (-0.105, 0.34), (-0.06, 0.60), (-0.06, 0.60), (0.06, 0.48), (0.22, 0.33), (0.36, 0.22), (0.44, 0.16), (0.44, 0.16), (0.44, top(0.44) - 0.02), (0.44, top(0.44) - 0.02), (0.18, top(0.18) - 0.02)], 4)
    p.add(plate(sail, 0.012, 0.004), 'dotted', w, smooth=60)
    for k, (y, high, stuff) in enumerate(((-0.085, 0.64, 'pin_red'), (0.03, 0.555, 'pin_yellow'), (0.15, 0.435, 'pin_green'), (0.27, 0.335, 'pin_red'), (0.385, 0.245, 'pin_yellow'))):
        lean = 0.10 * (k - 1) / 4
        p.add(tube([(0, y - lean * 0.3, top(y) - 0.03), (0, y + lean * 0.4, high)], 0.0085, 6), 'steel', w)
        p.add(put(ball(0.030, n=12, m=8), (0, y + lean * 0.42, high + 0.012)), stuff, w, smooth=180)
    edge = [Vector((0.012, y, z)) for y, z in ((-0.045, 0.57), (0.06, 0.455), (0.22, 0.31), (0.42, 0.155))]
    stitches(p, edge, 0.034, 'thread', w, 0.008, 0.7)
    # scissors, open: that is its tail
    pivot = Vector((0, 0.80, 0))
    for s in (1, -1):
        turn = place(pivot + Vector((0.010 * s, 0, 0)), (40 * s, 0, 0))
        blade = plate(outline([(-0.05, 0.022), (0.06, 0.036), (0.22, 0.030), (0.40, 0.0), (0.40, 0.0), (0.22, -0.018), (0.06, -0.026), (-0.05, -0.020)], 3), 0.016, 0.005)
        p.add(blade, 'steel', w, smooth=50, at=turn)
        shank = smooth_line([(0, -0.03, 0.0), (0, -0.10, 0.004), (0, -0.155, 0.020)], 4)
        p.add(tube(shank, 0.016, 7), 'brass', w, at=turn)
        bow = [(0, -0.225 + 0.075 * math.cos(TAU * i / 20), 0.030 + 0.052 * math.sin(TAU * i / 20)) for i in range(20)]
        p.add(ring_of(bow, 0.0165, 8), 'brass', w, smooth=180, at=turn)
    p.add(put(lathe([(0.001, -0.030), (0.026, -0.030), (0.026, 0.030), (0.001, 0.030)], 12), pivot, (0, 90, 0)), 'brass', w, bevel=0.005)
    at = (0.118, -0.08, -0.06)
    leaf = plate(outline([(0, 0.025), (0.14, 0.050), (0.30, 0.030), (0.44, -0.015), (0.44, -0.015), (0.28, -0.045), (0.12, -0.045), (0, -0.025)], 4), 0.012, 0.006)
    p.add(leaf, 'dotted', fin('fin_L', w, at, 0.07), smooth=60, at=place(at, (0, 26, -36)), mirror=True)
    p.add(plate(outline([(0.34, -0.10), (0.40, -0.26), (0.48, -0.30), (0.48, -0.30), (0.52, -0.18), (0.54, -0.07)], 4), 0.012, 0.004), 'dotted', w, smooth=60)


# ---- 12: the moon, or one of them

def sunfish(p, w):
    """A crescent with a face looks where it swims; in its arms it has the night."""
    n, m = 40, 34
    r = 0.80
    y0 = -0.08

    def profile(a):
        """How far the edge is at an angle: 0 is ahead, 90 up; with a brow, a nose, lips and a chin."""
        d = math.degrees(a)
        out = 0.0
        for at, wide, much in ((26, 9, 0.030), (9, 7.0, -0.040), (-3.5, 7.0, 0.135), (-15, 3.2, -0.030), (-20, 3.4, 0.050), (-25, 2.0, -0.030), (-29.5, 3.6, 0.046), (-37, 4.5, -0.040), (-47, 8, 0.060)):
            out += much * math.exp(-((d - at) / wide) ** 2)
        return r + out

    def thick(y, z):
        """Half its thickness, and whether it is moon."""
        a = math.atan2(z, -(y - y0))
        far = math.hypot(y - y0, z) / profile(a)
        dome = 0.205 * max(0.0, 1 - far ** 2.6) ** 0.5
        # the crescent's inner edge
        inner = math.hypot(y - y0 - 0.33, z / 1.06) - 0.60
        moon = between(-0.012, 0.012, inner)
        h = dome * (0.80 + 0.26 * between(0.0, 0.12, inner))
        if inner > -0.05:
            def dent(ay, az, ry, rz, much):
                return much * math.exp(-((y - ay) / ry) ** 2 - ((z - az) / rz) ** 2)
            h += dent(-0.65, 0.15, 0.105, 0.070, -0.050) + dent(-0.57, -0.09, 0.105, 0.105, 0.042) + dent(-0.70, 0.255, 0.14, 0.032, 0.034)
            h += dent(-0.70, -0.262, 0.075, 0.015, -0.030) + dent(-0.625, -0.225, 0.020, 0.030, -0.022) + dent(-0.60, -0.44, 0.12, 0.09, 0.022)
            for ay, az, s in ((-0.40, 0.58, 0.075), (-0.20, 0.70, 0.045), (-0.30, -0.63, 0.070), (-0.54, 0.44, 0.045), (-0.10, -0.74, 0.040), (-0.44, -0.55, 0.030)):
                d = math.hypot(y - ay, z - az) / s
                h += moon * (0.016 * math.exp(-((d - 1) / 0.28) ** 2) - 0.022 * max(0, 1 - d * d))
        return max(h, 0.004), moon, inner

    def tone(moon, y, z, x):
        speck = noise.noise(Vector((y * 7, z * 7, 1.3)))
        base = lerp((0.88, 0.80, 0.60), (0.56, 0.55, 0.56), min(1, max(0, 0.45 + 0.9 * speck)))
        for ay, az, s in ((-0.40, 0.58, 0.075), (-0.20, 0.70, 0.045), (-0.30, -0.63, 0.070), (-0.54, 0.44, 0.045)):
            d = math.hypot(y - ay, z - az) / s
            base = lerp(base, (0.36, 0.36, 0.42), 0.6 * max(0, 1 - d))
        blush = math.exp(-((y + 0.56) / 0.09) ** 2 - ((z + 0.09) / 0.08) ** 2)
        base = lerp(base, (0.86, 0.42, 0.26), 0.45 * blush)
        lips = math.exp(-((y + 0.76) / 0.07) ** 2 - ((z + 0.275) / 0.055) ** 2)
        return lerp(base, (0.62, 0.20, 0.15), 0.6 * lips)
    # both skins as rings round the middle: they follow the face's edge
    for kind in ('moon', 'night'):
        bm = bmesh.new()
        own = bm.verts.layers.float_vector.new('Own')
        tint = bm.verts.layers.float_color.new('Paint')
        grid = {}
        steps = [1 - (1 - k / m) ** 1.35 for k in range(m + 1)]
        angles = []
        for i in range(120):
            angles.append(-math.pi + TAU * i / 120)
        for s in (1, -1):
            for k, f in enumerate(steps):
                for i, a in enumerate(angles):
                    far = f * profile(a)
                    y, z = y0 - far * math.cos(a), far * math.sin(a)
                    h, moon, inner = thick(y, z)
                    if k == m:
                        h = 0.0
                    grid[s, k, i] = (Vector((s * h, y, z)), moon, inner)
        made = {}

        def vertex(key):
            s, k, i = key
            if k == m:
                key = (1, k, i)
            if k == 0:
                key = (s, 0, 0)
            if key not in made:
                q, moon, _ = grid[key]
                v = bm.verts.new(q)
                v[own] = Vector((0.5 + 0.55 * q.y + (0.31 if key[0] < 0 else 0), 0.5 + 0.55 * q.z, 0))
                v[tint] = (*tone(moon, q.y, q.z, q.x), 1)
                made[key] = v
            return made[key]
        for s in (1, -1):
            for k in range(m):
                for i in range(120):
                    j = (i + 1) % 120
                    if k % 2 and k < m // 2 and False:
                        continue
                    keys = [(s, k, i), (s, k + 1, i), (s, k + 1, j), (s, k, j)]
                    lit = sum(grid[q][2] for q in keys) / 4 > 0
                    if lit != (kind == 'moon'):
                        continue
                    verts = []
                    for q in keys:
                        v = vertex(q)
                        if v not in verts:
                            verts.append(v)
                    if len(verts) > 2:
                        bm.faces.new(verts)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        out = sum(f.normal.x * f.calc_center_median().x for f in bm.faces)
        if out < 0:
            bmesh.ops.reverse_faces(bm, faces=bm.faces)
        p.add(bm, kind, w, smooth=60, open_=True)
    # a gold wire where the two meet
    for s in (1, -1):
        line = []
        for t in np.linspace(-1, 1, 41):
            a = math.radians(118 * t)
            y, z = y0 + 0.33 - 0.60 * math.cos(a), 0.60 * 1.06 * math.sin(a)
            if math.hypot(y - y0, z) < profile(math.atan2(z, -(y - y0))) * 0.995:
                line.append((s * (thick(y, z)[0] + 0.004), y, z))
        p.add(tube(line, [0.004] + [0.014] * (len(line) - 2) + [0.004], 6), 'gold', w, smooth=180)
    # its eye is half shut, and looks ahead
    q = Vector((thick(-0.655, 0.150)[0] + 0.004, -0.655, 0.150))
    m_ = facing(q, (0.94, -0.34, 0.02))
    p.add(put(ball(0.088, 0.056, 0.034, 16, 8), (0, 0, 0)), 'pearl', w, smooth=180, at=m_, mirror=True)
    p.add(put(ball(0.040, 0.044, 0.014, 14, 6), (-0.022, -0.006, 0.026)), 'sapphire', w, smooth=180, at=m_, mirror=True)
    p.add(put(ball(0.019, 0.022, 0.008, 10, 5), (-0.024, -0.006, 0.038)), 'jet', w, smooth=180, at=m_, mirror=True)
    for lift, r0, r1, back in ((0.012, 0.050, 0.022, 0.0), (0.030, 0.056, 0.020, 0.006)):
        lid = [(0.100 * math.cos(t), lift + r0 * math.sin(t), 0.030 - 0.026 * abs(math.cos(t)) - back) for t in np.linspace(0.02, math.pi - 0.02, 11)]
        p.add(tube(lid, [0.006] + [r1] * 9 + [0.006], 7), 'moonstone', w, smooth=180, at=m_, mirror=True)
    low = [(0.096 * math.cos(t), -0.012 - 0.040 * math.sin(t), 0.024 - 0.022 * abs(math.cos(t))) for t in np.linspace(0.05, math.pi - 0.05, 9)]
    p.add(tube(low, [0.004] + [0.011] * 7 + [0.004], 6), 'moonstone', w, smooth=180, at=m_, mirror=True)
    # two tall fins, of the night as well, and a frill for a tail
    for s in (1, -1):
        line = outline([(0.02, 0.62 * s), (0.10, 0.92 * s), (0.24, 1.18 * s), (0.36, 1.26 * s), (0.42, 1.16 * s), (0.42, 0.92 * s), (0.46, 0.52 * s), (0.30, 0.50 * s)], 4)
        p.add(own_by(plate(line, 0.030, 0.022), lambda c: (0.5 + 0.55 * c.y, 0.5 + 0.55 * c.z)), 'night', w, smooth=60)
        p.add(ring_of([(0, y, z) for y, z in line], 0.013, 6), 'gold', w, smooth=180)
        for k in range(3):
            a, b = Vector((0, 0.14 + 0.09 * k, 0.66 * s)), Vector((0, 0.22 + 0.075 * k, (1.06 - 0.05 * k) * s))
            for side in (0.030, -0.030):
                p.add(tube([a + Vector((side, 0, 0)), b + Vector((side * 0.6, 0, 0))], [0.010, 0.004], 5), 'gold', w)
    frill = []
    for i in range(13):
        a = math.radians(-62 + 124 * i / 12)
        frill.append((y0 + 0.84 * math.cos(a) + 0.075 * abs(math.sin(math.pi * i / 3)) + 0.06, 0.80 * math.sin(a)))
    inner_ = [(y0 + 0.72 * math.cos(math.radians(a)), 0.72 * math.sin(math.radians(a))) for a in np.linspace(60, -60, 9)]
    p.add(own_by(plate(frill + inner_, 0.026, 0.0), lambda c: (0.5 + 0.55 * c.y, 0.5 + 0.55 * c.z)), 'night', w, smooth=60)
    p.add(tube([(0, *q) for q in frill], 0.012, 6), 'gold', w, smooth=180)
    at = (0.165, -0.16, -0.02)
    leaf = own_by(plate(outline([(0, 0.05), (0.12, 0.12), (0.24, 0.11), (0.31, 0.0), (0.24, -0.11), (0.12, -0.12), (0, -0.05)], 4), 0.018, 0.010), lambda c: (0.3 + 0.55 * c.y, 0.5 + 0.55 * c.z))
    hold = fin('fin_L', w, at, 0.08)
    p.add(leaf, 'night', hold, smooth=60, at=place(at, (0, 10, -34)), mirror=True)
    p.add(ring_of([(0, y, z) for y, z in outline([(0.02, 0.05), (0.12, 0.12), (0.24, 0.11), (0.31, 0.0), (0.24, -0.11), (0.12, -0.12), (0.02, -0.05)], 4)], 0.010, 5), 'gold', hold, at=place(at, (0, 10, -34)), mirror=True)


dye('moonstone', (0.80, 0.74, 0.60), rough=0.6, bump=0.1, glow=0.30)

FISH = {'boatfish': boatfish, 'bream': bream, 'crab': crab, 'eel': eel, 'puffer': puffer, 'trout': trout, 'pike': pike, 'jelly': jelly, 'ray': ray, 'squid': squid,
        'swordfish': swordfish, 'sunfish': sunfish}
