"""blender ... stage.py -- <assets folder> [<preview folder>] [quick]: the shell, the swamp it lies in, and all that belongs to the stage.

Its front is towards -y, and the one who puts it down stands three blocks before the origin. Everything wears stuff.py's pictures, laid
on along the grain. In the corners' colours is the light: the part's own dye times all the light that gets there, and in the alpha how
much of that light is the sky's; the rest is the lanterns'.
"""
import json
import math
import os
import random
import struct
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Vector, noise

import kit
from kit import ball, box, lathe, loft, place, rings, slab, spread, toward, tube

SQUARE = 2.0
rng = random.Random(11)
RED, TEAL, CREAM, GREEN = (0.50, 0.045, 0.035), (0.030, 0.165, 0.165), (0.78, 0.62, 0.40), (0.035, 0.120, 0.055)
LEAF, LIME, ROSE, PLUM = (0.070, 0.190, 0.040), (0.200, 0.330, 0.060), (0.80, 0.24, 0.34), (0.170, 0.040, 0.150)
SNAIL, ORANGE, REED = (0.300, 0.150, 0.052), (0.80, 0.24, 0.030), (0.085, 0.150, 0.030)
LAMPS = []


def laid(bm, grain=None, dense=1.0, turn=False):
    """The pictures by the metre in the part's own space, the wood's growth along the grain's axis."""
    if bm.loops.layers.uv.get('uv') is not None:
        return
    uv = bm.loops.layers.uv.new('uv')
    bm.normal_update()
    size = [max(v.co[a] for v in bm.verts) - min(v.co[a] for v in bm.verts) for a in range(3)]
    g = 'xyz'.index(grain) if grain else max(range(3), key=lambda a: size[a])
    du, dv, k = rng.random(), rng.random(), dense / SQUARE
    wide = max(size[0], size[1]) / 2
    for f in bm.faces:
        a = max(range(3), key=lambda i: abs(f.normal[i]))
        if turn and a != 2:
            c = f.calc_center_median()
            middle = math.atan2(c.y, c.x)
            for loop in f.loops:
                p = loop.vert.co
                off = (math.atan2(p.y, p.x) - middle + math.pi) % (2 * math.pi) - math.pi
                loop[uv].uv = ((middle + off) * wide * k + du, p.z * k + dv)
            continue
        across = [i for i in range(3) if i != a]
        i, j = across if g == a else ([x for x in across if x != g][0], g)
        for loop in f.loops:
            p = loop.vert.co
            loop[uv].uv = (p[i] * k + du, p[j] * k + dv)


def finer(bm, step=0.30):
    """Cuts big plain faces up: light is kept at corners, and those of a board are often inside another."""
    if len(bm.verts) > 80:
        return
    for a in range(3):
        low, high = min(v.co[a] for v in bm.verts), max(v.co[a] for v in bm.verts)
        n = round((high - low) / step)
        if high - low < step * 1.5:
            continue
        way = Vector([1.0 if i == a else 0.0 for i in range(3)])
        for i in range(1, n):
            bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=way * (low + (high - low) * i / n), plane_no=way)


def hoop(profile, n):
    """A lathe without its two lids."""
    return rings([kit.oval(r, r, z, n) for r, z in profile], caps=False)


def wheel(profile, n):
    """A ring of any section."""
    return rings([kit.oval(r, r, z, n) for r, z in profile], close=True)


class Set(kit.Parts):
    """Parts that are laid with pictures as they are added, each with a dye of its own: a shade, a colour, or one by place."""

    def put(self, bm, material, dye=1.0, at=None, grain=None, dense=1.0, turn=False, **how):
        laid(bm, grain, dense, turn)
        if not how.get('open_'):
            finer(bm)
        self.add(bm, material, 'root', at=at, **how)
        mesh = self.objects[-1].data
        colour = mesh.color_attributes.new('Shade', 'FLOAT_COLOR', 'POINT')
        if callable(dye):
            rows = np.array([[*dye(v.co), 1.0] for v in mesh.vertices])
        else:
            rows = np.tile([*(dye if hasattr(dye, '__len__') else (dye,) * 3), 1.0], len(mesh.vertices))
        colour.data.foreach_set('color', rows.astype(np.float32).ravel())
        return self

    def at(self, m):
        """The same, about another place."""
        def put(bm, material, dye=1.0, at=None, **how):
            self.put(bm, material, dye, at=m if at is None else m @ at, **how)
        return put


def some(low=0.82, high=1.08):
    return rng.uniform(low, high)


def tinted(colour, k):
    return tuple(c * k for c in colour)


def limb(points, radii, n=8, dense=1.0, power=2.0, flat=1.0, shut=True):
    """A tube whose picture runs along it."""
    points = [Vector(p) for p in points]
    if not hasattr(radii, '__len__'):
        radii = [radii] * len(points)
    loops, side = [], None
    for i, p in enumerate(points):
        ahead = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        if side is None:
            side = ahead.orthogonal().normalized()
        side = (side - ahead * side.dot(ahead)).normalized()
        up = ahead.cross(side)
        loops.append([p + side * q.x * radii[i] + up * q.y * radii[i] * flat for q in kit.oval(1, 1, 0, n, power)])
    bm = bmesh.new()
    uv = bm.loops.layers.uv.new('uv')
    rows = [[bm.verts.new(p) for p in loop] for loop in loops]
    far, du, k = [0.0], rng.random(), dense / SQUARE
    for a, b in zip(points, points[1:]):
        far.append(far[-1] + (b - a).length)
    round_it = max(1.0, round(2 * math.pi * max(radii) * k)) if max(radii) * k > 0.1 else 2 * math.pi * max(radii) * k
    for r in range(len(rows) - 1):
        for i in range(n):
            j = (i + 1) % n
            f = bm.faces.new((rows[r][i], rows[r][j], rows[r + 1][j], rows[r + 1][i]))
            for loop, (u, v) in zip(f.loops, ((i, r), (i + 1, r), (i + 1, r + 1), (i, r + 1))):
                loop[uv].uv = (u / n * round_it + du, far[v] * k + du)
    for row in (list(reversed(rows[0])), rows[-1]) if shut else ():
        f = bm.faces.new(row)
        for loop in f.loops:
            loop[uv].uv = (loop.vert.co.x * k, loop.vert.co.y * k)
    return bm


def words(text, size, deep):
    font = bpy.data.fonts.load(os.path.join(bpy.utils.resource_path('LOCAL'), 'datafiles', 'fonts', 'Inter.woff2'), check_existing=True)
    curve = bpy.data.curves.new('words', 'FONT')
    curve.body, curve.font, curve.size, curve.extrude = text, font, size, deep
    curve.align_x, curve.align_y = 'CENTER', 'CENTER'
    curve.resolution_u = 4
    curve.offset = size * 0.018
    obj = bpy.data.objects.new('words', curve)
    bpy.context.scene.collection.objects.link(obj)
    bpy.context.view_layer.update()
    mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(obj)
    bm = bmesh.new()
    bm.from_mesh(mesh)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=0.0004)
    for layer in list(bm.loops.layers.uv.values()):
        bm.loops.layers.uv.remove(layer)
    # standing up, to be read from -y
    bmesh.ops.transform(bm, matrix=Matrix.Rotation(math.pi / 2, 4, 'X'), verts=bm.verts)
    return bm


def curve(points, n):
    """A smooth line through the points."""
    points = [Vector(p) for p in points]
    ends = [points[0] * 2 - points[1]] + points + [points[-1] * 2 - points[-2]]
    out = []
    for i in range(n):
        x = (len(points) - 1) * i / (n - 1)
        k = min(int(x), len(points) - 2)
        t = x - k
        a, b, c, d = ends[k:k + 4]
        out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out




# ---- the shell

HINGE = Vector((0, 11.7, 1.0))
ROUND, RIBS, WIDE = 5.2, 11, math.radians(72)
OPEN = 68.0
# the middle of the swamp and how far it reaches
POND, FAR = Vector((0, 3.4, 0)), 13.0


def fan(p, v, scale=1.0):
    """A place of the shell seen from above: p runs over the ribs from 0 to RIBS, v from the hinge to the rim."""
    a = (p / RIBS * 2 - 1) * WIDE
    long = 2 * ROUND * math.cos(a) ** 0.92 * (1 + 0.030 * math.cos(2 * math.pi * (p - 0.5)) * v)
    return Vector((math.sin(a) * long * v * scale, -math.cos(a) * long * v * scale, 0)), a


def valve(p, v, deep, ridge=0.17):
    """The shell's skin, over the plane through its rim."""
    q, a = fan(p, v)
    q.z = deep * math.sin(math.pi * min(1, max(0, v)) ** 0.60) ** 0.72 * math.cos(a) ** 0.45
    q.z += ridge * math.cos(2 * math.pi * (p - 0.5)) * min(1.0, 0.25 + v) * math.sin(math.pi * v ** 0.7) ** 0.35
    return q


def sheet(at, us, vs, uv_of, flip=False):
    """A surface with a picture laid on by uv_of(u, v)."""
    bm = bmesh.new()
    uv = bm.loops.layers.uv.new('uv')
    rows = [[bm.verts.new(at(u, v)) for u in us] for v in vs]
    for r in range(len(vs) - 1):
        for c in range(len(us) - 1):
            corners = [(r, c), (r, c + 1), (r + 1, c + 1), (r + 1, c)]
            if flip:
                corners.reverse()
            f = bm.faces.new([rows[i][j] for i, j in corners])
            for loop, (i, j) in zip(f.loops, corners):
                loop[uv].uv = uv_of(us[j], vs[i])
    return bm


def grown(q):
    """Shades of the shell's outside, about its hinge: bands of growth, paler ribs, dark at the hinge and between the ribs."""
    a = math.atan2(q.x, -q.y)
    p = (a / WIDE + 1) / 2 * RIBS
    v = math.hypot(q.x, q.y) / max(0.1, 2 * ROUND * max(0.05, math.cos(a)) ** 0.92)
    rib = 0.5 + 0.5 * math.cos(2 * math.pi * (p - 0.5))
    band = 0.92 + 0.14 * math.sin(v * 30 + 0.8 * math.sin(p * 2.2))
    k = band * (0.50 + 0.50 * min(1, v * 2.0)) * (0.62 + 0.46 * rib)
    warm = 0.5 + 0.5 * math.sin(v * 9.0 + 0.6)
    return (k * 1.05, k * (0.74 + 0.20 * warm), k * (0.72 + 0.28 * warm))


def lid():
    """The upper valve about its hinge, lying shut. Outside chalk and growth, inside mother of pearl with a line of light along each rib."""
    c = Set(seed=2)
    ps, vs = [i / 8 for i in range(8 * RIBS + 1)], [((i + 0.35) / 34.35) for i in range(35)]
    outer = lambda p, v: valve(p, v, 3.15, 0.27)
    inner = lambda p, v: valve(p, v, 3.00, 0.14) * (1 - 0.012 * v) + Vector((0, 0, -0.03 if 0 < v < 1 else 0))
    c.put(sheet(outer, ps, vs, lambda p, v: (p * 0.45, v * 4.6), flip=True), 'shell', grown, open_=True, smooth=70)
    c.put(sheet(inner, ps, vs, lambda p, v: (p * 0.45, v * 4.6), flip=False), 'pearl', lambda q: pearled(q), open_=True, smooth=70)
    # the lip between the two
    rim = sheet(lambda p, k: outer(p, 1.0).lerp(inner(p, 1.0), k) + (outer(p, 1.0) - outer(p, 0.97)).normalized() * 0.05 * math.sin(math.pi * k), ps, spread(0, 1, 5), lambda p, k: (p * 0.45, k * 0.1), flip=True)
    c.put(rim, 'pearl', (1.0, 0.92, 0.86), open_=True, smooth=70)
    for i in range(RIBS):
        middle = i + 0.5
        wide = lambda v: 0.045 + 0.085 * v

        def light(k, v, middle=middle):
            q = inner(middle + k * wide(v), v)
            return q + Vector((0, 0, -0.045))
        c.put(sheet(light, spread(-1, 1, 5), spread(0.10, 0.955, 26), lambda k, v, i=i: ((i + 0.5 + 0.5 * k) / RIBS, (v - 0.10) / 0.855), flip=False), 'rib', 1.0, open_=True, smooth=70)
    # ears by the hinge, and barnacles that grew on its back
    for s in (1, -1):
        ear = [(0.0, 0.0), (s * 1.75, 0.10), (s * 1.95, -0.62), (s * 1.10, -1.25), (0.0, -1.5)]
        ear = ear if s > 0 else list(reversed(ear))
        c.put(rings([[Vector((x, y, z + 0.18 * (1 - abs(x) / 2))) for x, y in ear] for z in (0.02, 0.17)]), 'shell', 0.8, bevel=0.05)
    for i in range(46):
        p, v = rng.uniform(1.2, RIBS - 1.2), rng.uniform(0.12, 0.92)
        at = outer(p, v)
        out = (outer(p + 0.05, v) - outer(p - 0.05, v)).cross(outer(p, v + 0.01) - outer(p, v - 0.01)).normalized()
        out = out if out.z > 0 else -out
        size = rng.uniform(0.05, 0.13)
        c.put(lathe([(size, -0.02), (size * 0.92, size * 0.35), (size * 0.55, size * 0.95), (size * 0.38, size * 0.92), (size * 0.30, size * 0.55), (0.001, size * 0.5)], 9, wave=lambda t: 1 + 0.10 * math.sin(4 * t + i)), 'shell',
              some(1.0, 1.4), at=toward(at, at + out), dense=2)
    for i in range(26):
        p, v = rng.uniform(1.0, RIBS - 1.0), rng.uniform(0.05, 0.42)
        at = outer(p, v)
        tuft(c, at, 0.35, 9, 'moss', (0.9, 1.0, 0.8))
    return c


def pearled(q):
    far = math.hypot(q.x, q.y) / (2 * ROUND)
    return (0.80 + 0.14 * far, 0.72 + 0.10 * far, 0.80 + 0.06 * far)


def tuft(c, at, size, count, stuff='leaf', dye=REED, up=(0, 0, 1), lean=0.6):
    """Blades of something, out of one spot."""
    up = Vector(up).normalized()
    side = up.orthogonal().normalized()
    for i in range(count):
        a = 2.399 * i + rng.random()
        out = Matrix.Rotation(a, 3, up) @ side
        long = size * rng.uniform(0.6, 1.15)
        root = Vector(at) + out * size * 0.10 * rng.random()
        tip = lean * rng.uniform(0.5, 1.2)
        path = [root, root + (up + out * tip * 0.35) * long * 0.45, root + (up * (1 - 0.25 * tip) + out * tip) * long * 0.85]
        k = some(0.7, 1.2)
        c.put(limb(path, [size * 0.050, size * 0.042, 0.001], 3, flat=0.35), stuff, tuple(x * k for x in dye), smooth=40)


def lower(c):
    """The other valve, in the mud; a deck of boards that run together at the hinge; and what is written on its front."""
    ps = [i / 6 for i in range(6 * RIBS + 1)]

    def under(p, v):
        q = valve(p, v, 1.35)
        return HINGE + Vector((q.x, q.y, -q.z))
    c.put(sheet(under, ps, spread(0.30, 1.0, 20), lambda p, v: (p * 0.45, v * 4.6), flip=False), 'shell', lambda q: grown(q - HINGE), open_=True, smooth=70)
    lip = sheet(lambda p, k: HINGE + fan(p, 1.0 - 0.055 * k)[0] + Vector((0, 0, 0.05 * math.sin(math.pi * k))), ps, spread(0, 1, 5), lambda p, k: (p * 0.45, k * 0.3), flip=False)
    c.put(lip, 'pearl', (1.0, 0.90, 0.84), open_=True, smooth=70)
    # the deck: each board a hand wide at the front
    boards = 26
    for i in range(boards):
        p0, p1 = RIBS * i / boards, RIBS * (i + 1) / boards
        k = some(0.72, 1.12)
        gap = 0.012
        plank = sheet(lambda p, v: HINGE + fan(p, v, 0.955)[0] + Vector((0, 0, -0.020 - (0.018 if p in (p0, p1) else 0.0))), [p0, p0 + gap, (p0 + p1) / 2, p1 - gap, p1], spread(0.05, 1.0, 26),
                      lambda p, v, i=i: ((p - p0) / (p1 - p0) * 0.155 + (i % 6) / 6 + 0.006, v * 5.2 + i * 0.37), flip=True)
        c.put(plank, 'boards', k, open_=True, smooth=30)
    # little lamps in the rim's scallops
    for i in range(RIBS):
        if 0 < i < RIBS - 1:
            at = HINGE + fan(i + 0.5, 0.965)[0] + Vector((0, 0, 0.04))
            c.put(lathe([(0.10, -0.03), (0.115, 0.0), (0.105, 0.05), (0.075, 0.06)], 14), 'brass', at=toward(at, at + Vector((0, 0, 1))), smooth=40)
            c.put(ball(0.075, n=12, m=8), 'bulb', 1.0, at=place(at + Vector((0, 0, 0.09))), open_=True, smooth=180)
            LAMPS.append((at + Vector((0, 0, 0.22)), 0.12, 0.22))
    # the board with their name, bent as the front is
    front = lambda x: HINGE.y - 2 * ROUND - 0.22 + 0.055 * x * x
    wide = 2.35
    plank = [[Vector((x * k, front(x) - d, z + (0.10 * (1 - (x / wide) ** 2) if z > 0.5 else 0))) for x in spread(-wide, wide, 25)] for k, d, z in ((1, 0.06, 0.16), (1, 0.06, 0.86))]
    back = [[Vector((v.x, v.y + 0.12, v.z)) for v in row] for row in plank]
    c.put(rings([plank[0] + list(reversed(back[0])), plank[1] + list(reversed(back[1]))]), 'timber', 0.62, grain='x', bevel=0.015)
    text = words('CROAK & ROLL', 0.50, 0.030)
    for v in text.verts:
        v.co.y += front(v.co.x) - 0.095
        v.co.z += 0.50 + 0.07 * (1 - (v.co.x / wide) ** 2)
    c.put(text, 'bulb', (1.0, 0.86, 0.62), dense=1, open_=True)
    edge = words('CROAK & ROLL', 0.50, 0.012)
    for v in edge.verts:
        v.co = Vector((v.co.x * 1.012, v.co.y + front(v.co.x) - 0.070, 0.50 + v.co.z * 1.10 + 0.07 * (1 - (v.co.x / wide) ** 2)))
    c.put(edge, 'paint', RED, open_=True)
    for i in range(30):
        t = i / 29
        for z in (0.215, None):
            x = -wide * 0.965 + 2 * wide * 0.965 * t
            h = z if z else 0.815 + 0.10 * (1 - (x / wide) ** 2)
            c.put(ball(0.030, n=8, m=6), 'bulb', 1.0, at=place((x, front(x) - 0.075, h)), open_=True, smooth=180)
    for s in (1, -1):
        c.put(limb([(s * 1.9, front(1.9) + 0.02, -0.1), (s * 1.95, front(1.9) + 0.05, 0.5), (s * 1.93, front(1.9) + 0.10, 1.02)], [0.085, 0.07, 0.075], 9), 'timber', 0.75)


def riser(c):
    """Where the drummer sits: a slice of a very old tree, moss about its foot."""
    at = Vector((0, 8.05, 0.97))
    wave = lambda a: 1 + 0.030 * math.sin(5 * a) + 0.018 * math.sin(11 * a + 1)
    # two slices, one upon the other: over the singer's head he has to be seen too
    c.put(kit.moved(lathe([(2.10, 0.0), (2.05, 0.24), (2.07, 0.46), (2.03, 0.500)], 56, wave=wave), place(at)), 'timber', 0.72, turn=True, smooth=40)
    c.put(kit.moved(rings([kit.oval(r, r, 0.502, 56, wave=wave) for r in (2.03, 1.75, 1.4)], caps=False), place(at)), 'boards', 0.85, open_=True, dense=0.8)
    c.put(kit.moved(lathe([(1.86, 0.49), (1.83, 0.70), (1.85, 0.92), (1.81, 0.980)], 52, wave=wave), place(at, (0, 0, 40))), 'timber', 0.88, turn=True, smooth=40)
    c.put(kit.moved(rings([kit.oval(r, r, 0.982 + (0.004 if r < 1 else 0), 52, wave=wave) for r in (1.81, 1.3, 0.8, 0.4, 0.02)], caps=False), place(at, (0, 0, 40))), 'boards', 1.0, open_=True, dense=0.8)
    for low, r in ((0.36, 2.095), (0.86, 1.875)):
        for i in range(32):
            a = 2 * math.pi * i / 32
            if math.sin(a) < 0.55:
                c.put(ball(0.040, n=9, m=6), 'bulb', 1.0, at=place(at + Vector((r * math.cos(a), r * math.sin(a), low))), open_=True, smooth=180)
    for i in range(44):
        a = 2 * math.pi * i / 44
        tuft(c, at + Vector((2.13 * math.cos(a), 2.13 * math.sin(a), 0.0)), 0.18, 4, 'moss', (0.9, 1.0, 0.8))
    # the singer's soap box, and one beside it for her glass
    m = place((0, 4.10, 0.98), (0, 0, 3))
    put = c.at(m)
    crate(put, 1.25, 1.02, 0.52)
    put(slab([(-0.66, 0.0), (0.66, 0.0), (0.66, 0.035), (-0.66, 0.035)], 1.08), 'boards', 0.95, at=place((0, 0, 0.52)), grain='x')
    m = place((1.02, 4.55, 0.98), (0, 0, -14))
    put = c.at(m)
    crate(put, 0.52, 0.52, 0.42)
    put(lathe([(0.05, 0), (0.052, 0.01), (0.012, 0.02), (0.010, 0.10), (0.045, 0.14), (0.058, 0.20), (0.054, 0.20), (0.040, 0.145), (0.001, 0.125)], 16), 'gloss', (0.75, 0.88, 0.85), at=place((0.06, -0.05, 0.42)), smooth=60)
    put(lathe([(0.055, 0), (0.060, 0.02), (0.060, 0.17), (0.040, 0.215), (0.020, 0.235), (0.020, 0.30), (0.026, 0.305), (0.026, 0.33), (0.001, 0.33)], 16), 'gloss', (0.05, 0.16, 0.05), at=place((-0.12, 0.08, 0.42)), smooth=50)


def crate(put, w, d, h):
    for z in (0.02, h * 0.36, h * 0.70):
        high = h * 0.28
        for s in (1, -1):
            put(box(w, 0.035, high), 'timber', some(), at=place((0, s * (d / 2 - 0.018), z)), grain='x', bevel=0.006)
            put(box(0.035, d - 0.07, high), 'timber', some(), at=place((s * (w / 2 - 0.018), 0, z)), grain='y', bevel=0.006)
    for x in (1, -1):
        for y in (1, -1):
            put(box(0.075, 0.075, h), 'timber', some(0.6, 0.8), at=place((x * (w / 2 - 0.02), y * (d / 2 - 0.02), 0)), bevel=0.008)


def horn(c, at, s, size):
    """An old conch as a loudspeaker, on a box, its mouth to the crowd."""
    put = c.at(place(at, (0, 0, s * -14)))
    crate(put, 1.15 * size, 0.95 * size, 0.50 * size)
    m = place((0, 0.05, 0.50 * size + 0.62 * size), (0, 0, 0)) @ Matrix.Scale(size, 4)
    # its spire goes back and up; each turn is wider than the last
    path, radii, n = [], [], 78
    for i in range(n):
        t = i / (n - 1)
        a = 2 * math.pi * 3.05 * t
        g = math.exp(2.7 * (t - 1))
        r = 0.36 * g
        path.append(Vector((s * r * math.cos(a), 0.80 - 1.02 * g ** 0.8, r * math.sin(a) + 0.04)))
        radii.append(0.44 * g * (1 + 0.07 * math.sin(a * 5.0)))
    # and the last of them opens
    end, ahead = path[-1], (path[-1] - path[-4]).normalized()
    ahead = (ahead * 0.45 + Vector((s * -0.15, -1, 0.10))).normalized()
    for k, wide in ((0.12, 0.47), (0.24, 0.53), (0.34, 0.63), (0.41, 0.74)):
        path.append(end + ahead * k)
        radii.append(wide)
    shape = limb(path, radii, 26, dense=1.6, shut=False)
    c.put(kit.moved(shape, place(at, (0, 0, s * -14)) @ m), 'shell', (0.98, 0.90, 0.86), open_=True, smooth=70)
    m = place(at, (0, 0, s * -14)) @ m
    mouth = [(0.745, 0.0), (0.70, 0.012), (0.60, -0.05), (0.48, -0.15), (0.36, -0.22), (0.20, -0.27), (0.02, -0.29)]
    tilt = m @ toward(path[-1], path[-1] + ahead)
    c.put(kit.moved(rings([kit.oval(r, r, z + 0.02, 30) for r, z in mouth], caps=False), tilt), 'pearl', lambda q: (1.0, 0.62, 0.58), open_=True, smooth=70)
    for i in range(3):
        a = 2 * math.pi * i / 3 + 0.4
        c.put(kit.moved(tube([Vector((0.40 * math.cos(a), 0.40 * math.sin(a), -0.10)), Vector((0, 0, -0.16))], 0.018, 6), tilt), 'brass')
    c.put(kit.moved(ball(0.085, n=14, m=8), tilt @ place((0, 0, -0.15))), 'brass', smooth=180)


def cables(c):
    """Vines for wires, from the horns and the instruments to somewhere behind."""
    for path in ([(-3.55, 5.9, 1.0), (-3.0, 6.6, 1.0), (-2.4, 7.4, 1.0), (-2.6, 9.2, 1.0)], [(3.55, 5.9, 1.0), (3.1, 7.0, 1.0), (2.3, 7.6, 1.0), (2.7, 9.4, 1.0)], [(-2.2, 5.4, 1.0), (-1.5, 6.2, 1.0), (-1.9, 6.9, 1.0), (-2.5, 7.4, 1.0)]):
        line = curve(path, 26)
        c.put(limb([q + Vector((0, 0, 0.012)) for q in line], 0.022, 6), 'leaf', (0.07, 0.11, 0.03), smooth=80)
        for i in range(3, 24, 3):
            tuft(c, line[i] + Vector((0, 0, 0.02)), 0.09, 2, 'leaf', LEAF, lean=1.0)


# ---- the swamp

def height(x, y):
    """The mud: a bowl with a low bank round it, and islands to stand on."""
    r = math.hypot(x - POND.x, (y - POND.y))
    a = math.atan2(y - POND.y, x)
    bank = FAR - 1.35 + 0.35 * math.sin(3 * a + 1) + 0.25 * math.sin(7 * a)
    n = noise.noise((x * 0.45, y * 0.45, 3.0)) + 0.45 * noise.noise((x * 1.3, y * 1.3, 7.0))
    z = -0.14 + 0.16 * n
    t = min(1.0, max(0.0, (r - bank + 1.3) / 1.5))
    z += (0.52 + 0.16 * n) * t * t * (3 - 2 * t)
    t = min(1.0, max(0.0, (r - FAR + 1.0) / 1.0))
    z -= 0.75 * t * t
    for ix, iy, ir in ISLES:
        d = math.hypot(x - ix, y - iy) / ir
        z = max(z, 0.20 - 0.42 * d ** 3 + 0.05 * n)
    return z


ISLES = [(-4.2, -3.2, 1.7), (4.4, -2.6, 1.8), (-7.4, -0.6, 1.6), (7.5, 0.2, 1.7), (-6.4, 3.4, 1.0), (6.9, 4.4, 1.1), (-2.4, -6.3, 1.2), (3.0, -6.2, 1.3), (-8.8, 6.6, 1.3), (9.0, 7.0, 1.4)]


def ground(c):
    rows, around = 46, 132
    spot = lambda a, r: (POND.x + r * math.cos(a), POND.y + r * math.sin(a))
    angles = [2 * math.pi * i / around for i in range(around + 1)]
    for stuff, off in (('mud', 0.0), ('moss', 1.0)):
        def at(a, r):
            x, y = spot(a if a < 2 * math.pi - 1e-6 else 0.0, r)
            z = height(x, y)
            if off:
                # it dives under the mud where that is wet: where the two meet is a line through the faces, not along them
                grown_ = noise.noise((x * 1.1, y * 1.1, 1.0)) * 0.10
                t = min(1.0, max(0.0, (z + grown_ - 0.03) / 0.14))
                if math.hypot(x - POND.x, y - POND.y) > FAR - 0.75:
                    t = 1.0
                z += -0.07 + 0.11 * t * t * (3 - 2 * t)
            return Vector((x, y, z))
        shade = (lambda q: (0.55 + 0.45 * min(1, max(0, (q.z + 0.1) / 0.3)),) * 3) if not off else (lambda q: (lambda k: (k, k, k * 0.95))(0.80 + 0.35 * noise.noise((q.x * 0.8, q.y * 0.8, 5.0))))
        c.put(sheet(at, angles, [FAR * (i / rows) ** 0.8 if i else 0.02 for i in range(rows + 1)], lambda a, r: tuple(q / SQUARE for q in spot(a, r)), flip=True), stuff, shade, open_=True, smooth=80)


def raft(c):
    """Boards on barrels before the stage, for those who want to dance; and a walk to it from the bank."""
    at = Vector((0, -3.0, 0.0))
    for i in range(13):
        x = -2.4 + 0.4 * i
        half = math.sqrt(max(0.05, 2.62 ** 2 - x * x)) * rng.uniform(0.94, 1.02)
        c.put(box(0.375, 2 * half, 0.07), 'boards', some(0.70, 1.05), at=place(at + Vector((x, 0, 0.095)), (rng.uniform(-0.5, 0.5), 0, rng.uniform(-0.8, 0.8))), grain='y', bevel=0.008)
    for y in (-1.5, 0.2, 1.7):
        c.put(box(4.6 - abs(y) * 0.5, 0.18, 0.10), 'timber', 0.6, at=place(at + Vector((0, y, 0.0))), grain='x')
    for i in range(8):
        y = -5.95 - 0.40 * i
        c.put(box(1.45, 0.36, 0.06), 'boards', some(0.65, 1.0), at=place((0.06 * math.sin(i * 1.7), y, 0.09 + 0.012 * math.sin(i)), (0, rng.uniform(-1, 1), rng.uniform(-3, 3))), grain='x', bevel=0.007)
    for s in (1, -1):
        c.put(limb([(s * 0.55, -5.4, 0.05), (s * 0.55, -9.2, 0.05)], 0.07, 7), 'timber', 0.55)
        for y in (-5.7, -9.0):
            c.put(limb([(s * 0.82, y, -0.2), (s * 0.84, y, 0.55), (s * 0.80, y, 0.98)], [0.07, 0.062, 0.055], 8), 'timber', 0.7)
        line = curve([(s * 0.81, -5.7, 0.92), (s * 0.84, -7.35, 0.62), (s * 0.81, -9.0, 0.92)], 14)
        c.put(limb(line, 0.020, 5), 'cloth', (0.36, 0.25, 0.13), smooth=80)


def lantern(c, foot, high, lean):
    """A jar of fireflies that hangs from a crooked stick."""
    top = Vector(foot) + Vector((lean[0], lean[1], high))
    line = curve([Vector(foot) - Vector((0, 0, 0.3)), Vector(foot).lerp(top, 0.45) + Vector((0.08, -0.04, 0)), top, top + Vector((lean[0], lean[1], 0)) * 0.7 + Vector((0, 0, 0.02))], 12)
    c.put(limb(line, [0.060 - 0.038 * i / 11 for i in range(12)], 7), 'timber', 0.75, smooth=60)
    hook = line[-1]
    c.put(tube([hook, hook + Vector((0, 0, -0.16))], 0.009, 5), 'brass')
    jar = hook + Vector((0, 0, -0.46))
    c.put(kit.moved(lathe([(0.085, 0.265), (0.090, 0.275), (0.088, 0.31), (0.03, 0.325)], 14), place(jar)), 'brass', smooth=40)
    c.put(kit.moved(lathe([(0.02, 0.0), (0.085, 0.005), (0.105, 0.04), (0.108, 0.19), (0.080, 0.245), (0.080, 0.265)], 16), place(jar)), 'glow', 1.0, open_=True, smooth=80)
    LAMPS.append((jar + Vector((0, 0, 0.12)), 0.12, 0.42))


def plants(c):
    # lily pads with their notch, some in flower
    for i in range(46):
        a, r = rng.uniform(0, 2 * math.pi), FAR * math.sqrt(rng.uniform(0.05, 0.80))
        x, y = POND.x + r * math.cos(a), POND.y + r * math.sin(a)
        if height(x, y) > -0.02 or (abs(x) < 6.0 and y > 0.9) or (math.hypot(x, y + 3) < 3.1) or (abs(x) < 1.2 and y < -5):
            continue
        pad(c, (x, y, 0.135), rng.uniform(0.26, 0.62), rng.uniform(0, 360), rng.random() < 0.35)
    # reeds and bulrushes round the bank, thick at the back
    for i in range(150):
        a = rng.uniform(0, 2 * math.pi)
        r = FAR - rng.uniform(0.9, 2.6)
        x, y = POND.x + r * math.cos(a), POND.y + r * math.sin(a)
        if (y < -5.5 and abs(x) < 3.2) or height(x, y) > 0.42:
            continue
        high = rng.uniform(0.7, 1.5) * (1.35 if y > 6 else 1.0)
        tuft(c, (x, y, height(x, y) - 0.05), high, rng.randint(4, 7), 'leaf', REED, lean=0.32)
        if rng.random() < 0.45:
            top = Vector((x + rng.uniform(-0.12, 0.12), y + rng.uniform(-0.12, 0.12), high * 1.12))
            c.put(limb([(x, y, 0), top], [0.014, 0.010], 5), 'leaf', REED)
            c.put(kit.moved(lathe([(0.008, 0), (0.035, 0.02), (0.038, 0.20), (0.012, 0.235), (0.005, 0.32)], 8), toward(top, top + Vector((rng.uniform(-0.1, 0.1), 0, 1)))), 'cloth', (0.125, 0.050, 0.022), smooth=60)
    for ix, iy, ir in ISLES:
        for i in range(9):
            a = rng.uniform(0, 2 * math.pi)
            tuft(c, (ix + ir * 0.8 * math.cos(a), iy + ir * 0.8 * math.sin(a), 0.03), rng.uniform(0.18, 0.40), 5, 'leaf', REED, lean=0.7)
    for i in range(18):
        a = rng.uniform(0, 2 * math.pi)
        r = FAR - rng.uniform(1.2, 2.2)
        stone(c, (POND.x + r * math.cos(a), POND.y + r * math.sin(a)), rng.uniform(0.16, 0.42))


def pad(c, at, r, turn, flower):
    loops = []
    for k, z in ((1.0, 0.035), (0.96, 0.010), (0.6, 0.0), (0.12, 0.004)):
        loops.append([Vector((r * k * math.cos(a) * (1 + 0.03 * math.sin(5 * a)), r * k * math.sin(a), z)) for a in spread(math.radians(13), math.radians(347), 24)] + [Vector((r * 0.10 * k, 0, z))])
    bm = rings(loops, caps=False)
    k = some(0.75, 1.25)
    c.put(kit.moved(bm, place(at, (0, 0, turn))), 'leaf', lambda q: tuple(x * k for x in (LEAF if (q - Vector(at)).length < r * 0.93 else (0.26, 0.16, 0.07))), open_=True, smooth=50)
    if flower:
        lily(c, Vector(at) + Vector((r * 0.25, 0, 0.02)), rng.uniform(0.15, 0.22))


def lily(c, at, size):
    dye = rng.choice([(0.92, 0.52, 0.62), (0.95, 0.88, 0.84), (0.90, 0.68, 0.30)])
    for ring, (count, long, open_) in enumerate(((9, 1.0, 0.45), (7, 0.85, 1.1), (5, 0.62, 2.2))):
        for i in range(count):
            a = 2 * math.pi * (i + 0.5 * (ring % 2)) / count
            out = Vector((math.cos(a), math.sin(a), 0))
            way = (out + Vector((0, 0, open_))).normalized() * size * long
            side = Vector((-math.sin(a), math.cos(a), 0)) * size * 0.27
            root = Vector(at) + out * size * 0.06
            lift = Vector((0, 0, size * 0.05))
            q = [root, root + way * 0.5 + side - out * size * 0.05 + lift, root + way, root + way * 0.5 - side - out * size * 0.05 + lift, root + way * 0.55 - out * size * 0.10 - lift]
            bm = bmesh.new()
            v = [bm.verts.new(p) for p in q]
            for f in ((0, 1, 4), (1, 2, 4), (2, 3, 4), (3, 0, 4), (1, 0, 3), (1, 3, 2)):
                bm.faces.new([v[j] for j in f])
            c.put(bm, 'paint', tuple(x * (1 - 0.12 * ring) for x in dye), open_=True, smooth=40)
    c.put(ball(size * 0.16, size * 0.16, size * 0.11, 8, 5), 'paint', (0.95, 0.58, 0.05), at=place(Vector(at) + Vector((0, 0, size * 0.10))), open_=True)


def stone(c, at, r):
    bm = ball(r, r * rng.uniform(0.7, 1.0), r * rng.uniform(0.45, 0.7), 14, 9)
    seed = rng.random() * 50
    for v in bm.verts:
        v.co *= 1 + 0.18 * noise.noise(v.co * (1.6 / r) + Vector((seed, 0, 0)))
    z = height(*at)
    c.put(kit.moved(bm, place((at[0], at[1], z + r * 0.12), (0, 0, rng.uniform(0, 360)))), 'mud', lambda q: (2.3, 2.5, 2.7) if q.z < z + r * 0.45 else (1.7, 2.6, 1.2), open_=True, smooth=60)


def lanterns(c):
    for foot, high, lean in (((-3.4, -6.9, 0.1), 2.1, (0.25, 0.1)), ((3.9, -6.7, 0.1), 2.3, (-0.3, 0.1)), ((-8.9, 0.4, 0.1), 2.6, (0.35, 0.0)), ((9.0, 1.4, 0.1), 2.5, (-0.35, 0.0)), ((-10.2, 6.5, 0.1), 2.9, (0.35, -0.2)),
                             ((10.3, 7.0, 0.1), 2.7, (-0.35, -0.2)), ((-6.0, 14.2, 0.1), 2.4, (0.2, -0.3)), ((5.6, 14.4, 0.1), 2.6, (-0.2, -0.3))):
        lantern(c, foot, high, lean)


# ---- the lamps: trumpet flowers. Their stems stay, their heads are turned by the game

HEADS = [(-5.15, 2.30, 3.60), (-5.95, 4.40, 4.90), (-5.70, 6.80, 6.30), (5.15, 2.30, 3.60), (5.95, 4.40, 4.90), (5.70, 6.80, 6.30)]


def stems(c):
    for x, y, z in HEADS:
        s = math.copysign(1, x)
        root = Vector((x * 1.10, y + 0.35, -0.1))
        neck = Vector((x, y, z))
        line = curve([root, root + Vector((s * 0.12, 0.1, z * 0.40)), root + Vector((s * 0.02, 0.05, z * 0.80)), neck + Vector((s * 0.02, 0.05, 0.30)), neck + Vector((-s * 0.04, -0.02, 0.10)), neck], 30)
        c.put(limb(line, [0.105 - 0.070 * (i / 29) for i in range(30)], 9), 'leaf', (0.075, 0.135, 0.030), smooth=80)
        for i in (4, 7, 10, 13, 16, 19, 22, 25):
            big(c, line[i], Vector((s * (1 if i % 2 else -0.4), -0.7 if i % 3 else 0.6, 0.55)), 1.05 - 0.018 * i)
        for i in range(5):
            tuft(c, root + Vector((rng.uniform(-0.3, 0.3), rng.uniform(-0.3, 0.3), 0.1)), 0.42, 6, 'leaf', REED, lean=0.6)


def big(c, at, way, long):
    """A broad leaf from a stem, bent down by its weight."""
    way = way.normalized()
    side = way.cross(Vector((0, 0, 1))).normalized()
    up = side.cross(way)

    def skin(u, v, low):
        w = 0.36 * long * math.sin(math.pi * min(1, v * 0.96 + 0.02)) ** 0.8 * (1 - 0.25 * v)
        return at + way * long * v + up * long * (0.10 * math.sin(math.pi * v) - 0.45 * v * v) + side * u * w + up * (abs(u) * w * 0.35 - (0.012 if low else 0))
    dye = tuple(x * some(0.8, 1.25) for x in LEAF)
    for low in (False, True):
        c.put(sheet(lambda u, v, low=low: skin(u, v, low), spread(-1, 1, 5), spread(0, 1, 9), lambda u, v: (0.5 + 0.5 * u, v * 0.6), flip=low), 'leaf', dye, open_=True, smooth=60)


def head():
    """One trumpet flower about its neck, blowing towards -y: what shines is deep inside."""
    c = Set(seed=20)
    turn = place(rot=(90, 0, 0))
    folds = lambda k: (lambda a: 1 + 0.10 * k * math.cos(5 * a))
    profile = [(0.055, -0.02, 0), (0.095, 0.05, 0), (0.115, 0.16, 0), (0.135, 0.32, 0.1), (0.185, 0.48, 0.3), (0.285, 0.62, 0.7), (0.410, 0.70, 1.2), (0.440, 0.690, 1.4)]
    inner = [(0.425, 0.688, 1.4), (0.280, 0.605, 0.7), (0.175, 0.475, 0.3), (0.125, 0.32, 0.1), (0.100, 0.20, 0)]
    c.put(kit.moved(rings([kit.oval(r, r, z, 40, wave=folds(k)) for r, z, k in profile], caps=False), turn), 'gloss', lambda q: kit.lerp((0.85, 0.36, 0.05), (0.92, 0.13, 0.22), min(1, max(0, (-q.y - 0.1) / 0.55))), open_=True, smooth=80)
    c.put(kit.moved(rings([kit.oval(r, r, z, 40, wave=folds(k)) for r, z, k in inner], caps=False), turn), 'gloss', (0.98, 0.72, 0.42), open_=True, smooth=80)
    c.put(kit.moved(rings([kit.oval(r, r, 0.20 + 0.02 * (1 - r / 0.105), 20) for r in (0.105, 0.06, 0.01)], caps=False), turn), 'beam', 1.0, open_=True, smooth=80)
    for i in range(5):
        a = 2 * math.pi * i / 5
        c.put(kit.moved(limb([(0.05 * math.cos(a), 0.05 * math.sin(a), -0.03), (0.125 * math.cos(a), 0.125 * math.sin(a), 0.10), (0.185 * math.cos(a), 0.185 * math.sin(a), 0.22)], [0.045, 0.050, 0.003], 6, flat=0.35), turn), 'leaf', LEAF, smooth=60)
    return c


def lid_of(r):
    """The upper part of a ball: an eye's lid."""
    return sheet(lambda a, b: Vector((r * math.cos(a) * math.sin(b), r * math.sin(a) * math.sin(b), r * math.cos(b))), spread(0, 2 * math.pi, 21), spread(0.02, math.pi * 0.47, 8), lambda a, b: (a * 0.1, b * 0.1), flip=True)


def gramophone():
    """The snail that carries the music: its house is a box with a horn on it. The record is another part."""
    c = Set(seed=21)
    def skin(q):
        # honey, paler below, with a dark back and spots down its sides
        base = kit.lerp(SNAIL, (0.46, 0.29, 0.12), min(1, max(0, (0.14 - q.z) / 0.12)))
        base = kit.lerp(base, (0.24, 0.085, 0.03), 0.75 * min(1, max(0, 1 - abs(q.x) / 0.055)) * min(1, max(0, (q.z - 0.10) / 0.06)))
        spots = noise.noise((q.x * 13, q.y * 13, q.z * 13))
        return kit.lerp(base, (0.34, 0.13, 0.04), 0.7 * min(1, max(0, (spots - 0.16) / 0.10)))
    forms = [kit.tube(curve([(0, 0.95, 0.02), (0, 0.55, 0.055), (0, 0.0, 0.085), (0, -0.45, 0.095), (0, -0.66, 0.16), (0, -0.74, 0.32), (0, -0.78, 0.46)], 16), [0.02, 0.09, 0.15, 0.19, 0.205, 0.20, 0.185, 0.17, 0.165, 0.155, 0.15, 0.145, 0.14, 0.135, 0.13, 0.115], 16),
             kit.put(ball(0.155, 0.150, 0.135, 18, 12), (0, -0.80, 0.50))]
    body, _ = kit.flesh(forms, 0.016, 5, 1500)
    for v in body.verts:
        v.co.z = max(v.co.z, 0.004)
        if v.co.y < 0.7:
            v.co.x *= 1 + 0.35 * max(0, (0.10 - v.co.z) / 0.10)
    c.put(body, 'gloss', skin, open_=True, smooth=180)
    for s in (1, -1):
        stalk = curve([(s * 0.065, -0.83, 0.60), (s * 0.10, -0.88, 0.74), (s * 0.135, -0.93, 0.86)], 7)
        c.put(limb(stalk, [0.034, 0.030, 0.026, 0.024, 0.022, 0.022, 0.026], 8), 'gloss', skin, smooth=80)
        c.put(ball(0.062, n=16, m=10), 'gloss', (0.92, 0.88, 0.76), at=place(stalk[-1] + Vector((0, 0, 0.035))), smooth=180)
        c.put(ball(0.036, 0.020, 0.043, 14, 10), 'paint', (0.004, 0.004, 0.006), at=place(stalk[-1] + Vector((s * -0.006, -0.050, 0.033))), open_=True, smooth=180)
        c.put(ball(0.010, 0.006, 0.010, 8, 6), 'gloss', (1.0, 1.0, 1.0), at=place(stalk[-1] + Vector((s * -0.006 + 0.013, -0.071, 0.050))), open_=True, smooth=180)
        # a heavy lid over each, as it has heard it all before
        c.put(lid_of(0.0665), 'gloss', skin, at=place(stalk[-1] + Vector((0, 0.0, 0.035)), (24, 0, 0)), open_=True, smooth=180)
        c.put(limb([(s * 0.05, -0.92, 0.47), (s * 0.085, -0.99, 0.44)], [0.024, 0.017], 7), 'gloss', skin, smooth=80)
    smile = [Vector((0.075 * math.sin(a), -0.945 + 0.02 * (1 - math.cos(a)), 0.485 - 0.035 * math.cos(a))) for a in spread(-1.1, 1.1, 9)]
    c.put(limb(smile, 0.0075, 5), 'gloss', (0.12, 0.04, 0.03))
    # the box on its back
    put = c.at(place((0, 0.02, 0.215)))
    put(box(0.66, 0.66, 0.045), 'timber', 0.75, at=place((0, 0, 0)), bevel=0.012)
    put(box(0.60, 0.60, 0.20), 'timber', 0.95, at=place((0, 0, 0.045)), grain='x', bevel=0.010)
    put(box(0.68, 0.68, 0.045), 'timber', 0.75, at=place((0, 0, 0.245)), bevel=0.012)
    for x in (1, -1):
        for y in (1, -1):
            put(ball(0.030, n=8, m=6), 'brass', at=place((x * 0.30, y * 0.30, 0.0)))
    put(kit.moved(tube(curve([(0.30, 0.05, 0.15), (0.40, 0.05, 0.15), (0.42, 0.05, 0.10), (0.44, 0.05, 0.02)], 10), 0.013, 6), place()), 'brass')
    put(ball(0.030, n=8, m=6), 'timber', 0.5, at=place((0.47, 0.05, 0.02)))
    put(lathe([(0.235, 0), (0.240, 0.006), (0.235, 0.018), (0.02, 0.020)], 32), 'brass', at=place((0, -0.04, 0.290)), smooth=30)
    # the horn: a morning glory of brass
    pipe = curve([(0.0, 0.27, 0.32), (0.0, 0.36, 0.50), (0.0, 0.30, 0.74), (0.0, 0.10, 0.88)], 14)
    put(limb(pipe, [0.026 + 0.024 * i / 13 for i in range(14)], 12), 'brass', smooth=80)
    way = (pipe[-1] - pipe[-2]).normalized() * 0.4 + Vector((0, -1, 0.42)).normalized()
    bell = toward(pipe[-1], pipe[-1] + way)
    fold = lambda k: (lambda a: 1 + 0.075 * k * abs(math.cos(4 * a)) - 0.03 * k)
    shape = [(0.050, 0.0, 0), (0.070, 0.10, 0.2), (0.105, 0.20, 0.5), (0.165, 0.29, 0.9), (0.250, 0.35, 1.2), (0.340, 0.375, 1.4)]
    put(kit.moved(rings([kit.oval(r, r, z, 48, wave=fold(k)) for r, z, k in shape], caps=False), bell), 'brass', open_=True, smooth=80)
    put(kit.moved(rings([kit.oval(r * 0.985, r * 0.985, z + 0.004, 48, wave=fold(k)) for r, z, k in reversed(shape)], caps=False), bell), 'gloss', (0.50, 0.040, 0.075), open_=True, smooth=80)
    put(kit.moved(tube([(*(0.340 * fold(1.4)(a) * math.cos(a), 0.340 * fold(1.4)(a) * math.sin(a)), 0.377) for a in spread(0, 2 * math.pi, 49)], 0.010, 6), bell), 'brass', smooth=80)
    # the arm with the needle
    put(limb(curve([(0.0, 0.27, 0.32), (0.10, 0.22, 0.36), (0.20, 0.08, 0.355), (0.15, 0.0, 0.330)], 12), 0.012, 6), 'brass', smooth=80)
    return c


def record():
    c = Set(seed=22)
    c.put(lathe([(0.215, 0), (0.217, 0.003), (0.215, 0.006), (0.085, 0.006)], 40, wave=None), 'gloss', (0.012, 0.012, 0.015), smooth=30)
    c.put(lathe([(0.084, 0.0062), (0.084, 0.0075), (0.008, 0.0075)], 28), 'paint', lambda q: (0.85, 0.30, 0.06) if q.x > 0 else (0.80, 0.70, 0.45), smooth=30)
    c.put(lathe([(0.009, 0.0), (0.008, 0.022), (0.001, 0.026)], 8), 'brass')
    return c


def sea():
    """The water, a disc cut fine enough for its waves."""
    c = Set(seed=23)
    n = 72
    rows = [FAR * (i / 22) for i in range(23)]
    rows[0] = 0.02
    c.put(sheet(lambda a, r: Vector((POND.x + (r - (1.35 if r > FAR - 0.1 else 0)) * math.cos(a), POND.y + (r - (1.35 if r > FAR - 0.1 else 0)) * math.sin(a), 0.115)), [2 * math.pi * i / n for i in range(n)] + [0.0], rows,
                lambda a, r: (a, r), flip=True), 'water', 1.0, open_=True, smooth=180)
    return c


def movers():
    """What the game moves, each about its own middle, and where that is; the lamps' six heads are one part."""
    band = Set(seed=24)
    for make in (riser, lambda c: horn(c, (-3.65, 6.35, 0.98), 1, 1.0), lambda c: horn(c, (3.75, 6.55, 0.98), -1, 0.94), cables):
        make(band)
    return {'props': (band, Vector(), (0, 0, 0)), 'lid': (lid(), HINGE + Vector((0, 0, 0.03)), (-OPEN, 0, 0)), 'head': (head(), Vector(HEADS[1]), (30, 0, 0)), 'snail': (gramophone(), Vector((2.35, -1.55, 0.20)), (0, 0, -30)),
            'record': (record(), Vector((2.35, -1.55, 0.20)) + Matrix.Rotation(math.radians(-30), 3, 'Z') @ Vector((0, -0.02, 0.527)), (0, 0, 0)), 'water': (sea(), Vector(), (0, 0, 0))}


# ---- light

WARM = (0.92, 0.86, 0.42)
GLOWS = ('bulb', 'glow', 'rib', 'beam')


def lit(objects, quick):
    """How much of the sky and of the lamps gets to every corner, the light that is thrown back counted in."""
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.device, scene.cycles.samples = 'CPU', 24 if quick else 160
    scene.cycles.max_bounces = scene.cycles.diffuse_bounces = 5
    scene.cycles.sample_clamp_indirect = 4
    world = bpy.data.worlds.new('sky')
    world.use_nodes = True
    scene.world = world
    background = world.node_tree.nodes['Background']
    # light falls back from every stuff as bright as it is; what glows would shade its own lamp
    for material in bpy.data.materials:
        n = kit.Nodes(material)
        out = n.new('ShaderNodeOutputMaterial').inputs['Surface']
        if material.name in GLOWS + ('water',):
            n.set(out, n.new('ShaderNodeBsdfTransparent').outputs[0])
            continue
        grey = {'mud': 0.10, 'moss': 0.14, 'timber': 0.18, 'boards': 0.24, 'shell': 0.45, 'pearl': 0.75}.get(material.name, 0.5)
        bsdf = n.new('ShaderNodeBsdfDiffuse')
        shade = n.new('ShaderNodeVertexColor', layer_name='Shade').outputs['Color']
        n.set(bsdf.inputs['Color'], n.mix(1.0, (grey, grey, grey), shade, 'MULTIPLY'))
        n.set(out, bsdf.outputs[0])
    lights = []
    for at, size, power in LAMPS:
        light = bpy.data.lights.new('lamp', 'POINT')
        light.energy, light.shadow_soft_size = 235 * power, max(size, 0.12)
        obj = bpy.data.objects.new('lamp', light)
        obj.location = at
        scene.collection.objects.link(obj)
        lights.append(obj)
    got = {}
    for what in ('sky', 'lamps'):
        background.inputs[0].default_value = (1, 1, 1, 1)
        background.inputs[1].default_value = 1.0 if what == 'sky' else 0.0
        for obj in lights:
            obj.hide_render = what == 'sky'
        for obj in objects:
            mesh = obj.data
            layer = mesh.color_attributes.new('Seen', 'FLOAT_COLOR', 'POINT')
            mesh.color_attributes.active_color = layer
            kit.select([obj])
            bpy.ops.object.bake(type='DIFFUSE', pass_filter={'DIRECT', 'INDIRECT'}, target='VERTEX_COLORS')
            rows = np.empty(len(mesh.vertices) * 4, dtype=np.float32)
            mesh.color_attributes['Seen'].data.foreach_get('color', rows)
            got[obj.name, what] = rows.reshape(-1, 4)[:, :3].mean(axis=1)
            mesh.color_attributes.remove(mesh.color_attributes['Seen'])
    for obj in objects:
        mesh = obj.data
        sky, lamps = np.clip(got[obj.name, 'sky'], 0, 1.4), np.clip(got[obj.name, 'lamps'], 0, 1.4)
        print('LOOK light', obj.name, 'sky', np.percentile(sky, (5, 50, 95)).round(3), 'lamps', np.percentile(lamps, (5, 50, 95)).round(3))
        rows = np.empty(len(mesh.vertices) * 4, dtype=np.float32)
        mesh.color_attributes['Shade'].data.foreach_get('color', rows)
        rows = rows.reshape(-1, 4)
        if obj.name == 'swamp':
            # the world's own grass knows nothing of these lamps: their light is gone where the two meet
            at = np.empty(len(mesh.vertices) * 3, dtype=np.float32)
            mesh.vertices.foreach_get('co', at)
            at = at.reshape(-1, 3)
            t = np.clip((np.hypot(at[:, 0] - POND.x, at[:, 1] - POND.y) - FAR + 1.6) / 1.4, 0, 1)
            lamps = lamps * np.where(at[:, 2] < 0.35, 1 - t * t * (3 - 2 * t), 1)
        total = unburied(mesh, sky + lamps)
        # as roots: eight bits have to hold the dark corners too
        rows[:, :3] = np.sqrt(np.clip(rows[:, :3] * (total / 2)[:, None], 0, 1))
        rows[:, 3] = np.clip(sky / np.maximum(total, 1e-4), 0, 1)
        mesh.color_attributes['Shade'].data.foreach_set('color', rows.ravel())
        mesh.color_attributes.active_color = mesh.color_attributes['Shade']
        mesh.color_attributes.render_color_index = 0
    for obj in lights:
        bpy.data.objects.remove(obj)


def unburied(mesh, light):
    """Where two skins meet at an edge its corners see nothing at all, and all about them would be dark: they take after the others."""
    thin = [i for i, material in enumerate(mesh.materials) if material.name in ('gloss', 'pearl', 'shell', 'paint', 'brass', 'leaf')]
    edges = np.array([(a, b) for p in mesh.polygons if p.material_index in thin for a, b in p.edge_keys], np.int64)
    if not len(edges):
        return light
    edges = np.concatenate([edges, edges[:, ::-1]])
    for _ in range(3):
        total, count = np.bincount(edges[:, 0], light[edges[:, 1]], len(light)), np.bincount(edges[:, 0], minlength=len(light))
        light = np.maximum(light, 0.82 * total / np.maximum(count, 1))
    return light


def float_colours(path):
    """The exporter writes corners' colours as short integers; the game's importer reads floats only."""
    with open(path, 'rb') as file:
        data = file.read()
    length = struct.unpack_from('<I', data, 12)[0]
    gltf = json.loads(data[20:20 + length])
    binary = bytearray(data[28 + length:])
    done = set()
    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            at = primitive['attributes'].get('COLOR_0')
            if at is None or at in done:
                continue
            done.add(at)
            accessor = gltf['accessors'][at]
            view = gltf['bufferViews'][accessor['bufferView']]
            assert accessor['componentType'] == 5123 and accessor['type'] == 'VEC4'
            begin = view.get('byteOffset', 0) + accessor.get('byteOffset', 0)
            old = np.frombuffer(bytes(binary[begin:begin + accessor['count'] * 8]), np.uint16)
            new = (old.astype(np.float32) / 65535).tobytes()
            binary += bytes(-len(binary) % 4)
            gltf['bufferViews'].append({'buffer': 0, 'byteOffset': len(binary), 'byteLength': len(new)})
            accessor.update(bufferView=len(gltf['bufferViews']) - 1, componentType=5126, byteOffset=0)
            accessor.pop('normalized', None)
            binary += new
    binary += bytes(-len(binary) % 4)
    gltf['buffers'][0]['byteLength'] = len(binary)
    text = json.dumps(gltf, separators=(',', ':')).encode()
    text += b' ' * (-len(text) % 4)
    with open(path, 'wb') as file:
        file.write(struct.pack('<4sII', b'glTF', 2, 28 + len(text) + len(binary)))
        file.write(struct.pack('<I4s', len(text), b'JSON') + text + struct.pack('<I4s', len(binary), b'BIN\0') + binary)


def dressed(assets, day):
    """For a preview: each slot with its pictures under the light that was found, by day or by night."""
    folder = f'{assets}/textures/stage'
    for material in bpy.data.materials:
        n = kit.Nodes(material)
        out = n.new('ShaderNodeOutputMaterial').inputs['Surface']
        emission = n.new('ShaderNodeEmission')
        n.set(out, emission.outputs[0])
        if material.name in GLOWS:
            emission.inputs[0].default_value = {'rib': (0.55, 0.25, 0.95, 1), 'glow': (0.75, 0.95, 0.35, 1)}.get(material.name, (1, 0.72, 0.36, 1))
            emission.inputs[1].default_value = 1.3
            continue
        if material.name == 'water':
            emission.inputs[0].default_value = (0.05, 0.16, 0.20, 1)
            continue
        node = n.new('ShaderNodeTexImage', image=bpy.data.images.load(f'{folder}/{material.name}.png', check_existing=True))
        shade = n.new('ShaderNodeVertexColor', layer_name='Shade')
        c = shade.outputs['Color']
        base = n.mix(1.0, n.mix(1.0, node.outputs['Color'], c, 'MULTIPLY'), c, 'MULTIPLY')
        sky = tuple(2 * day * x for x in ((1.0, 0.97, 0.92) if day > 0.5 else (0.6, 0.75, 1.0)))
        light = n.mix(shade.outputs['Alpha'], tuple(2 * x for x in WARM), sky)
        n.set(emission.inputs[0], n.mix(1.0, base, light, 'MULTIPLY'))


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    quick = len(args) > 2 and args[2] == 'quick'
    began = time.time()
    kit.fresh()
    groups = {'shell': (lower,), 'swamp': (ground, raft, plants, lanterns, stems)}
    objects, home, stands = [], {}, {}
    for name, makers in groups.items():
        c = Set(seed=len(objects) + 1)
        for make in makers:
            make(c)
        obj = c.joined(name)
        objects.append(obj)
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons), [m.name for m in obj.data.materials], round(time.time() - began, 1))
    for name, (c, at, turn) in movers().items():
        obj = c.joined(name)
        # the light is found where it stands
        obj.location, obj.rotation_euler = at, [math.radians(x) for x in turn]
        objects.append(obj)
        home[name] = obj
        stands[name] = at, turn
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons), [m.name for m in obj.data.materials])
    for obj in objects:
        obj.vertex_groups.clear()
        if 'Own' in obj.data.attributes:
            obj.data.attributes.remove(obj.data.attributes['Own'])
    bpy.context.view_layer.update()
    lit(objects, quick)
    print('LOOK lit', round(time.time() - began, 1))
    if not quick:
        os.makedirs(f'{args[0]}/es/sources', exist_ok=True)
        # the import leaves every part's origin where the file's is: what moves lies there, and the game puts it where it belongs
        for obj in home.values():
            obj.location, obj.rotation_euler = (0, 0, 0), (0, 0, 0)
        bpy.context.view_layer.update()
        kit.select(objects)
        path = f'{args[0]}/es/sources/stage.glb'
        bpy.ops.export_scene.gltf(
            filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
            export_animations=False, export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True,
            export_normals=True, export_tangents=False, export_vertex_color='ACTIVE')
        float_colours(path)
        for name, (at, turn) in stands.items():
            home[name].location, home[name].rotation_euler = at, [math.radians(x) for x in turn]
    if len(args) > 1:
        scene = bpy.context.scene
        camera = bpy.data.objects.new('camera', bpy.data.cameras.new('camera'))
        scene.collection.objects.link(camera)
        scene.camera = camera
        camera.data.clip_start = 0.05
        scene.view_settings.view_transform = 'Standard'
        views = {'front': ((0, -7.0, 3.3), (0, 5, 3.0), 18, 1.0), 'wide': ((-13, -14, 9), (0, 4, 2.5), 28, 1.0), 'side': ((9.5, 0.5, 4.0), (-1, 6.5, 2.5), 22, 1.0), 'back': ((12, 24, 9), (0, 6, 3), 30, 1.0), 'dusk': ((-3.5, -8.5, 1.9), (0.5, 5, 3.0), 20, 0.08),
                 'snail': ((1.2, -4.4, 1.5), (2.3, -1.4, 0.6), 45, 1.0), 'lamp': ((-3.4, -0.6, 3.4), (-5.8, 4.4, 4.7), 45, 1.0), 'shut': ((-9, -9, 5), (0, 5.5, 1.5), 26, 1.0)}
        only = args[3].split(',') if len(args) > 3 else views
        for name in only:
            at, to, lens, day = views[name]
            home['lid'].rotation_euler.x = 0 if name == 'shut' else math.radians(-OPEN)
            home['props'].hide_render = name == 'shut'
            dressed(args[0], day)
            scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0.35, 0.55, 0.85, 1) if day > 0.5 else (0.010, 0.016, 0.045, 1)
            scene.world.node_tree.nodes['Background'].inputs[1].default_value = 1.0
            scene.cycles.max_bounces = 0
            kit.shoot(f'{args[1]}/stage_{name}.png', at, to, lens, (1200, 720), 16)
    print('LOOK done', round(time.time() - began, 1))


main()
