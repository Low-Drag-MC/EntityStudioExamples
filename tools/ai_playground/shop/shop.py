"""blender ... shop.py -- <assets folder> [<preview folder>] [quick]: the hollow stump, all that stands in it and before it.

Places are said as the game has them, by G: x to the right of who looks out of the door, y up, the door towards +z.
A piece of furniture is made facing -y about its own foot and set down by facing(). Everything wears stuff.py's
pictures, laid on along the grain. In the corners' colours is the light: the part's own dye times all the light that
gets there, and in the alpha how much of that light is the sky's; the rest is the lamps'.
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
from mathutils import Matrix, Vector

import kit
from kit import ball, box, lathe, loft, place, rings, slab, spread, toward, tube

SQUARE = 2.0
FLOOR = 0.15
INSIDE = 5.4
rng = random.Random(11)
# colours the pale stuffs are dyed with
RED, TEAL, CREAM, GREEN = (0.50, 0.045, 0.035), (0.030, 0.165, 0.165), (0.78, 0.62, 0.40), (0.035, 0.120, 0.055)
MUSTARD, PLUM, NIGHT, ROSE = (0.62, 0.32, 0.045), (0.170, 0.040, 0.110), (0.030, 0.045, 0.110), (0.62, 0.20, 0.17)
WAX, SACK, LEAF, ORANGE = (0.86, 0.72, 0.48), (0.42, 0.29, 0.16), (0.095, 0.200, 0.040), (0.70, 0.19, 0.020)
LAMPS = []


def G(x, y, z):
    return Vector((-x, z, y))


def facing(x, y, z, to=(0.0, 0.0), lean=0.0):
    here, there = G(x, 0, z), G(to[0], 0, to[1])
    d = there - here
    return Matrix.Translation(G(x, y, z)) @ Matrix.Rotation(math.atan2(d.x, -d.y), 4, 'Z') @ Matrix.Rotation(math.radians(lean), 4, 'X')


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


class Shop(kit.Parts):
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


def limb(points, radii, n=8, dense=1.0, power=2.0, flat=1.0):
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
    for row in (list(reversed(rows[0])), rows[-1]):
        f = bm.faces.new(row)
        for loop in f.loops:
            loop[uv].uv = (loop.vert.co.x * k, loop.vert.co.y * k)
    return bm


def carved(bm, cutters):
    """What is left of a solid once the cutters are taken out of it."""
    def solid(b, name):
        bmesh.ops.recalc_face_normals(b, faces=b.faces)
        mesh = bpy.data.meshes.new(name)
        b.to_mesh(mesh)
        b.free()
        obj = bpy.data.objects.new(name, mesh)
        bpy.context.scene.collection.objects.link(obj)
        return obj
    body = solid(bm, 'body')
    tools = [solid(b, 'cutter') for b in cutters]
    for tool in tools:
        mod = body.modifiers.new('cut', 'BOOLEAN')
        mod.operation, mod.solver, mod.object = 'DIFFERENCE', 'EXACT', tool
    bpy.context.view_layer.update()
    out = bmesh.new()
    out.from_mesh(body.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh())
    for obj in [body, *tools]:
        bpy.data.objects.remove(obj)
    return out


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


# ---- the stump

ARCH_WIDE, ARCH_SPRING, ARCH_HIGH = 2.2, 2.0, 2.05
WINDOW_AT, WINDOW_HIGH, WINDOW_WIDE = 44, 2.50, 0.70
# radius, height and how far the hat's tip leans
HAT = [(7.55, 4.62, 0), (6.9, 5.02, 0), (5.9, 5.72, 0), (4.8, 6.62, 0.02), (3.7, 7.75, 0.06), (2.7, 9.05, 0.16), (1.75, 10.45, 0.38), (0.95, 11.70, 0.74), (0.42, 12.55, 1.12),
       (0.10, 13.05, 1.46)]


def hat(t, a, off=0.0):
    """A point of the roof: t up its slope, a round it, off the skin outwards."""
    x = t * (len(HAT) - 1)
    k = min(int(x), len(HAT) - 2)
    r, z, lean = [p + (q - p) * (x - k) for p, q in zip(HAT[k], HAT[k + 1])]
    r *= 1 + 0.012 * math.sin(3 * a + 1) + 0.008 * math.sin(7 * a)
    z += 0.10 * math.sin(2 * a + 0.6) * (1 - t)
    slope = Vector((HAT[k + 1][0] - HAT[k][0], HAT[k + 1][1] - HAT[k][1])).normalized()
    way = Vector((math.cos(a) * slope.y, math.sin(a) * slope.y, -slope.x))
    return Vector((r * math.cos(a) + lean, r * math.sin(a) - lean * 0.35, z)) + way * off


def bark(a, z):
    """How far out the stump's skin is: ribs that wander as they rise, feet that run out into roots."""
    ribs = 0.075 * math.sin(26 * a + 1.8 * math.sin(z * 0.9)) + 0.055 * math.sin(41 * a - 1.3 * math.sin(z * 1.4 + 1)) + 0.05 * math.sin(11 * a + z)
    door = abs((a - math.pi / 2 + math.pi) % (2 * math.pi) - math.pi)
    foot = math.exp(-z / 0.75) * (0.55 + 0.45 * math.sin(9 * a + 0.4)) * min(1, max(0, (door - 0.40) / 0.25))
    return 6.18 + ribs + 1.15 * foot - 0.10 * math.sin(z * 0.8) + 0.06 * z


def heart(a, z):
    return INSIDE + 0.05 * math.sin(6 * a + 1.2 * z) + 0.03 * math.sin(13 * a - z)


def outline(more=0.0, n=17, low=-1.0):
    """The door's opening in x and z, from its left foot over the top."""
    out = [Vector((-ARCH_WIDE - more, 0, low))]
    out += [Vector((-(ARCH_WIDE + more) * math.cos(t), 0, ARCH_SPRING + (ARCH_HIGH + more) * math.sin(t))) for t in spread(0, math.pi, n)]
    return out + [Vector((ARCH_WIDE + more, 0, low))]


def windows():
    for s in (1, -1):
        a = math.radians(90 + s * WINDOW_AT)
        yield Vector((math.cos(a), math.sin(a), 0)), a


def stump(c):
    n = 240
    around = [2 * math.pi * i / n for i in range(n)]
    up = spread(-0.15, 4.95, 20)
    tops = [0.11 * math.sin(5 * a) + 0.06 * math.sin(12 * a + 1) for a in around]
    loops = [[(bark(a, max(z, 0)) * math.cos(a), bark(a, max(z, 0)) * math.sin(a), z + t * max(0, z - 4) / 1.15) for a, t in zip(around, tops)] for z in up]
    inner = [[(heart(a, z) * math.cos(a), heart(a, z) * math.sin(a), z + t * max(0, z - 4) / 1.15) for a, t in zip(around, tops)] for z in reversed(up)]
    arch = rings([[p + Vector((0, y, 0)) for p in outline(0.02)] for y in (4.4, 8.4)])
    holes = [lathe([(WINDOW_WIDE, 4.2), (WINDOW_WIDE, 7.6)], 28) for _ in range(2)]
    for hole, (way, a) in zip(holes, windows()):
        bmesh.ops.transform(hole, matrix=toward(Vector((0, 0, WINDOW_HIGH)), way + Vector((0, 0, WINDOW_HIGH))), verts=hole.verts)
    whole = carved(rings(loops + inner, close=True), [arch, *holes])
    laid(whole, turn=True)
    # one skin outside, another within
    shell_, lining = whole, whole.copy()
    middle = (INSIDE + 6.1) / 2
    for bm, outside in ((shell_, True), (lining, False)):
        gone = [f for f in bm.faces if (math.hypot(*f.calc_center_median().xy) > middle) != outside]
        bmesh.ops.delete(bm, geom=gone, context='FACES')
        bm.normal_update()
    for bm, material in ((shell_, 'bark'), (lining, 'heart')):
        c.put(bm, material, 1.0, smooth=50, open_=True)
    # roots
    for i in range(11):
        a = 2 * math.pi * (i + 0.35 + 0.3 * rng.random()) / 11 + 0.1
        if abs((a - math.pi / 2 + math.pi) % (2 * math.pi) - math.pi) < 0.62:
            continue
        long, bend = rng.uniform(1.7, 3.1), rng.uniform(-0.35, 0.35)
        path = [(6.22, 0.98), (6.75, 0.55), (7.3 + long * 0.2, 0.24), (7.3 + long * 0.6, 0.10), (7.3 + long, -0.18)]
        points = [Vector((r * math.cos(a + bend * k * 0.16), r * math.sin(a + bend * k * 0.16), z)) for k, (r, z) in enumerate(path)]
        c.put(limb(curve(points, 12), spread(0.58, 0.10, 12), 12, 1.0), 'bark', some(0.85, 1.0), smooth=60, open_=True)
        if rng.random() < 0.7:
            fork = [points[2], points[3] + Vector((-math.sin(a), math.cos(a), 0)) * 0.55, points[4] + Vector((-math.sin(a), math.cos(a), -0.05)) * 1.2]
            c.put(limb(curve(fork, 8), spread(0.30, 0.06, 8), 9), 'bark', some(0.8, 1.0), smooth=60, open_=True)
    # what the axe left: a branch's stub, with its rings
    for a, z, r in ((math.radians(200), 3.3, 0.52), (math.radians(-28), 3.75, 0.40)):
        way = Vector((math.cos(a), math.sin(a), 0.32)).normalized()
        foot = Vector((math.cos(a), math.sin(a), 0)) * 5.95 + Vector((0, 0, z))
        c.put(limb([foot, foot + way * 0.5, foot + way * 1.05], [r * 1.25, r, r * 0.94], 14), 'bark', 0.95, smooth=50, open_=True)
        c.put(lathe([(r * 0.88, 0), (r * 0.86, 0.02)], 18), 'heart', 1.0, at=toward(foot + way * 1.04, foot + way * 2))


def door(c):
    """Blocks of oak round the door, a lantern on either side."""
    blocks = 13
    inner, outer = outline(-0.02, 40, FLOOR - 0.05), outline(0.42, 40, FLOOR - 0.05)

    def along(line, t):
        length = [0.0]
        for p, q in zip(line, line[1:]):
            length.append(length[-1] + (q - p).length)
        want = t * length[-1]
        k = max(0, min(len(line) - 2, next((i for i, v in enumerate(length) if v >= want), len(line)) - 1))
        span = length[k + 1] - length[k]
        return line[k].lerp(line[k + 1], (want - length[k]) / span if span else 0)
    for i in range(blocks):
        a, b = i / blocks, (i + 1) / blocks
        key = i == blocks // 2
        steps = spread(a + 0.0012, b - 0.0012, 5)
        face = [along(inner, t) for t in steps] + [along(outer, t) + (Vector((0, 0, 0.10)) if key else Vector()) for t in reversed(steps)]
        near, far = 5.24, 6.62 + (0.10 if key else 0.0) + rng.uniform(-0.015, 0.015)
        c.put(rings([[p + Vector((0, near, 0)) for p in face], [p + Vector((0, far, 0)) for p in face]]), 'timber', some(0.80, 1.10) * (1.15 if key else 1),
              bevel=0.022, grain='x' if 4 <= i <= 8 else 'z', smooth=30)
    front = Matrix.Translation((0, 6.74, 4.33)) @ Matrix.Rotation(math.pi, 4, 'Z')
    owl_sign(c.at(front), 0.17)
    c.put(box(2 * ARCH_WIDE + 0.1, 1.55, 0.10), 'timber', 0.8, at=place((0, 5.95, FLOOR - 0.095)), bevel=0.02, grain='x')
    for i, (w, d, y) in enumerate(((3.9, 0.9, 7.05), (3.2, 0.8, 7.75))):
        c.put(loft([(0, 0, 0, w / 2, d / 2), (0, 0, 0.13 - 0.06 * i, w / 2 - 0.03, d / 2 - 0.03)], 18, 3.2), 'stone', some(), at=place((0.1 * i, y, -0.03)), bevel=0.02, turn=True)
    for s in (1, -1):
        lantern(c, G(s * 3.02, 2.80, 6.42), G(s * 3.02, 3.36, 5.52))


def owl_sign(put, r):
    """The shop's mark in brass: two big eyes and a beak."""
    for s in (1, -1):
        put(lathe([(r * 0.98, 0), (r * 0.95, 0.03), (r * 0.70, 0.035), (r * 0.68, 0.015), (0.001, 0.015)], 20), 'brass', at=place((s * r * 0.86, 0, 0), (90, 0, 0)))
        put(ball(r * 0.40, r * 0.18, r * 0.40, 12, 7), 'gloss', NIGHT, at=place((s * r * 0.80, -0.02, 0)))
        put(tube([(s * r * 0.25, -0.02, r * 0.85), (s * r * 1.1, -0.03, r * 1.25), (s * r * 2.0, -0.01, r * 1.75)], [r * 0.18, r * 0.20, r * 0.03], 6), 'brass')
    put(tube([(0, -0.03, r * 0.05), (0, -0.07, -r * 0.45), (0, -0.03, -r * 0.95)], [r * 0.22, r * 0.24, r * 0.02], 6), 'brass')


def lantern(c, at, hook=None, size=1.0, light=1.0, glow=True):
    """A lantern by its middle, hanging from an iron arm that starts at hook, or from a chain."""
    m = Matrix.Translation(at) @ Matrix.Scale(size, 4)
    put = c.at(m)
    put(lathe([(0.17, -0.26), (0.19, -0.24), (0.17, -0.20), (0.10, -0.19)], 8), 'iron', smooth=20)
    put(lathe([(0.20, 0.20), (0.22, 0.22), (0.14, 0.32), (0.05, 0.38), (0.04, 0.42)], 8), 'iron', smooth=20)
    for i in range(4):
        a = math.radians(45 + 90 * i)
        put(tube([(0.155 * math.cos(a), 0.155 * math.sin(a), z) for z in (-0.21, 0.21)], 0.014, 5), 'iron')
    put(lathe([(0.115, -0.19), (0.135, -0.05), (0.13, 0.10), (0.10, 0.20)], 10), 'lamp', smooth=60)
    put(tube([(0.055 * math.cos(t), 0, 0.46 + 0.055 * math.sin(t)) for t in spread(0, 2 * math.pi, 11)], 0.010, 5), 'iron')
    if hook is not None:
        top = at + Vector((0, 0, 0.52 * size))
        back = Vector(hook)
        middle = back.lerp(top, 0.55) + Vector((0, 0, 0.16))
        c.put(tube(curve([back - (top - back).normalized() * 0.15, middle, top + (top - back).normalized() * 0.10], 9), 0.024, 6), 'iron')
        c.put(tube(curve([back - Vector((0, 0, 0.42)), back.lerp(middle, 0.5) - Vector((0, 0, 0.12)), middle], 7), 0.016, 5), 'iron')
    if light:
        LAMPS.append((Vector(at), 0.14 * size, light))


def roof(c):
    n = 72
    around = [2 * math.pi * i / n for i in range(n)]
    ts = spread(0, 1, 26)
    under = rings([[hat(t, a, -0.13) for a in around] for t in ts], caps=False)
    for f in under.faces:
        f.normal_flip()
    c.put(under, 'boards', 0.75, turn=True, open_=True, smooth=60)
    c.put(rings([[hat(t, a, -0.015) for a in around] for t in ts], caps=False), 'timber', 0.45, turn=True, open_=True, smooth=60)
    c.put(rings([[hat(0, a, off) for a in around] for off in (-0.13, -0.015)], caps=False), 'timber', 0.8, turn=True, smooth=60)
    # shingles, row by row, each a little askew
    rows, t = [], 0.0
    while t < 0.965:
        here, ahead = hat(t, 0), hat(min(1, t + 0.01), 0)
        rows.append(t)
        t += 0.01 * 0.40 / (ahead - here).length
    for i, t in enumerate(rows):
        r = math.hypot(*(hat(t, 0.0).xy - hat(t, math.pi).xy)) / 2
        count = max(5, round(2 * math.pi * r / (0.50 if r > 1.6 else 0.36)))
        for k in range(count):
            a = 2 * math.pi * (k + 0.5 * (i % 2) + rng.uniform(-0.05, 0.05)) / count
            foot, head = hat(t, a, 0.045), hat(min(1.0, t + 0.012), a, 0.045)
            up = (head - foot).normalized()
            side = Vector((-math.sin(a), math.cos(a), 0))
            out = side.cross(up).normalized()
            side = up.cross(out)
            m = Matrix((side, -out, up)).transposed().to_4x4()
            m.translation = foot
            w, long = 2 * math.pi * r / count * 0.485, 0.62 * rng.uniform(0.94, 1.08)
            shape = [(-w, 0.10), (-w * 0.55, 0.012), (0, -0.02), (w * 0.55, 0.012), (w, 0.10), (w * 0.94, long), (-w * 0.94, long)]
            bm = rings([[(x, 0.018, z) for x, z in shape], [(x, -0.030 + 0.034 * max(0, z) / long, z) for x, z in shape]])
            mossy = rng.random() < 0.05 + 0.10 * max(0, math.sin(a * 2 + 1)) and t < 0.6
            c.put(bm, 'moss' if mossy else 'shingle', some(0.62, 1.12), at=m @ place(rot=(rng.uniform(-1.2, 1.2), rng.uniform(-2.5, 2.5), 0)), grain='z', smooth=20)
    # the ends of the rafters under the eaves
    for i in range(26):
        a = 2 * math.pi * (i + 0.5) / 26
        low, high = hat(0.0, a, -0.24), hat(0.24, a, -0.24)
        c.put(box(0.13, 0.17, (high - low).length + 0.1), 'timber', some(0.7, 0.95), at=toward(low + (low - high).normalized() * 0.06, high), bevel=0.012)
    # the tip: a mouse that turns with the wind
    tip = hat(1, 0).lerp(hat(1, math.pi), 0.5)
    put = c.at(Matrix.Translation(tip))
    put(tube([(0, 0, -0.25), (0, 0, 1.05)], 0.028, 7), 'iron')
    put(ball(0.10, n=12, m=8), 'brass', at=place((0, 0, 0.12)))
    put(tube([(-0.62, 0, 0.62), (0.62, 0, 0.62)], 0.020, 6), 'brass')
    put(slab([(0.62, 0.52), (0.86, 0.62), (0.62, 0.72)], 0.03), 'brass')
    put(slab([(-0.62, 0.62), (-0.80, 0.76), (-0.72, 0.62), (-0.80, 0.48)], 0.03), 'brass')
    mouse = [(-0.26, 0.90), (-0.24, 1.04), (-0.10, 1.14), (0.06, 1.12), (0.12, 1.20), (0.20, 1.17), (0.19, 1.08), (0.32, 0.98), (0.30, 0.92)]
    put(slab(mouse, 0.035), 'brass', bevel=0.008)
    put(tube(curve([(-0.24, 0, 0.94), (-0.42, 0, 0.92), (-0.50, 0, 1.06), (-0.64, 0, 1.04)], 9), 0.013, 5), 'brass')
    dormer(c)
    # the stove's pipe, crooked, with a hat of its own
    x, y = G(3.35, 0, -3.35).xy
    pipe = [(x, y, 1.9), (x, y, 7.3), (x + 0.06, y, 8.0), (x - 0.10, y - 0.05, 8.5), (x - 0.08, y - 0.05, 9.2)]
    c.put(tube(pipe, 0.17, 12), 'iron', smooth=50)
    for z in (3.4, 5.0, 7.4, 8.9):
        c.put(lathe([(0.19, 0), (0.20, 0.02), (0.20, 0.07), (0.19, 0.09)], 12), 'iron', at=place((x if z < 8 else x - 0.09, y, z)))
    c.put(lathe([(0.36, 9.32), (0.34, 9.36), (0.02, 9.56)], 12), 'iron', at=place((x - 0.08, y - 0.05, 0)))
    for i in range(3):
        a = 2.1 * i
        c.put(tube([(x - 0.08 + 0.15 * math.cos(a), y - 0.05 + 0.15 * math.sin(a), z) for z in (9.15, 9.36)], 0.014, 4), 'iron')


def pane(c, m, r, glow='pane'):
    """A round window: the pane, its bars, its ring, before m's -y."""
    put = c.at(m)
    put(lathe([(r, -0.012), (r, 0.012)], 28), glow, at=place(rot=(90, 0, 0)))
    for turn in (0, 90):
        put(box(0.055, 0.075, 2 * r), 'timber', 0.8, at=place(rot=(0, turn, 0)) @ place((0, 0, -r)), bevel=0.008)
    put(tube([(0.52 * r * math.cos(t), 0, 0.52 * r * math.sin(t)) for t in spread(0, 2 * math.pi, 25)], 0.026, 5), 'timber', 0.8)


def dormer(c):
    """The round window in the roof over the door, and the board with the name under it."""
    m = Matrix.Translation((0, 5.55, 6.72)) @ Matrix.Rotation(math.pi, 4, 'Z')
    put = c.at(m)
    put(hoop([(0.98, -2.6), (0.98, -1.7), (0.98, -0.8), (0.98, 0.0), (0.80, 0.0), (0.78, -0.10)], 32), 'timber', 0.85, at=place(rot=(90, 0, 0)), turn=True, smooth=40)
    put(wheel([(1.08, -0.03), (1.10, 0.02), (1.08, 0.09), (0.86, 0.10), (0.84, -0.04)], 32), 'timber', 1.1, at=place(rot=(90, 0, 0)), turn=True, bevel=0.012, smooth=40)
    pane(c, m @ place((0, 0.05, 0)), 0.84)
    for i in range(17):
        a = math.radians(-12 + 204 * i / 16)
        for k in range(5):
            out = Vector((math.cos(a), 0, math.sin(a)))
            mm = Matrix((Vector((-out.z, 0, out.x)), out, Vector((0, 1, 0)))).transposed().to_4x4()
            mm.translation = out * (1.06 + 0.03 * (k % 2)) + Vector((0, -0.30 + 0.46 * k, 0))
            put(rings([[(x, 0.0, z) for x, z in ((-0.105, 0.05), (0, 0), (0.105, 0.05), (0.10, 0.60), (-0.10, 0.60))],
                       [(x, 0.05 - 0.04 * z, z) for x, z in ((-0.105, 0.05), (0, 0), (0.105, 0.05), (0.10, 0.60), (-0.10, 0.60))]]), 'shingle', some(0.65, 1.1), at=mm, grain='z', smooth=20)
    put(tube([(-0.55, -0.34, -1.02), (0.55, -0.34, -1.02)], 0.045, 8), 'timber', 0.9)
    for s in (1, -1):
        put(tube([(s * 0.42, 0.1, -0.86), (s * 0.42, -0.34, -1.02)], 0.026, 6), 'iron')
    # the board
    m = Matrix.Translation((0, 7.62, 5.12)) @ Matrix.Rotation(math.pi, 4, 'Z') @ Matrix.Rotation(math.radians(6), 4, 'X')
    put = c.at(m)

    def bent(u, v, off):
        return Vector((2.02 * u, 0.34 * u * u - off, 0.43 * v * (1 + 0.24 * (1 - u * u)) + 0.05))
    for k, (grow, off, material, dye) in enumerate(((1.0, 0.0, 'paint', GREEN), (1.045, -0.03, 'timber', 0.75))):
        rows = [[bent(u * grow, v * grow * (1 if k == 0 else 1.10), off) for u in spread(-1, 1, 21)] for v in (-1, 1)]
        back = [[p + Vector((0, 0.06, 0)) for p in row] for row in rows]
        put(rings([rows[0], rows[1], back[1], back[0]], close=True, caps=False), material, dye, smooth=30, grain='x')
        for u in (0, -1):
            put(rings([[rows[0][u], rows[1][u], back[1][u], back[0][u]], [p + Vector((0.001 * (1 if u else -1), 0, 0)) for p in (rows[0][u], rows[1][u], back[1][u], back[0][u])]]), material, dye)
    put(tube([bent(u * 0.955, 0.86, 0.008) for u in spread(-1, 1, 21)], 0.018, 5), 'brass')
    put(tube([bent(u * 0.955, -0.86, 0.008) for u in spread(-1, 1, 21)], 0.018, 5), 'brass')
    name = words('HOOT & CO.', 0.60, 0.022)
    for v in name.verts:
        v.co.y += 0.34 * (v.co.x / 2.02) ** 2 - 0.018
        v.co.z += 0.03
    put(name, 'brass', smooth=20)
    for s in (1, -1):
        owl_sign(c.at(m @ Matrix.Translation(bent(s * 0.83, 0.02, 0.012)) @ Matrix.Rotation(math.radians(s * 16), 4, 'Z')), 0.11)
        put(tube([(s * 1.3, 0.20, 0.25), (s * 1.25, 1.35, 0.72)], 0.03, 6), 'iron')
        # a lamp bent over it
        x = s * 1.05
        put(tube(curve([(x, 0.13, 0.50), (x, 0.13, 0.92), (x, -0.12, 1.14), (x, -0.46, 1.08), (x, -0.60, 0.94)], 14), 0.020, 6), 'iron')
        put(ball(0.045, n=10, m=6), 'brass', at=place((x, 0.13, 0.60)))
        shade = m @ place((x, -0.62, 0.90), (24, 0, 0))
        c.put(lathe([(0.03, 0.05), (0.06, 0.02), (0.17, -0.13), (0.175, -0.145), (0.155, -0.13), (0.04, 0.0)], 18), 'iron', at=shade, smooth=50)
        c.put(ball(0.062, n=10, m=7), 'lamp', at=shade @ place((0, 0, -0.10)))
        LAMPS.append((shade @ Vector((0, 0, -0.16)), 0.10, 0.42))


# ---- within

def beams(c):
    """What holds the roof, and all that hangs from it."""
    for i in range(12):
        a = 2 * math.pi * (i + 0.5) / 12
        points = [hat(t, a, -0.27) for t in spread(0.20, 0.86, 8)]
        c.put(limb(points, spread(0.13, 0.07, 8), 4, 1.0, 6.0), 'timber', some(0.7, 0.9), smooth=20, open_=True)
    for z in (1.45, -1.45):
        half = math.sqrt(5.75 ** 2 - z * z)
        c.put(box(0.26, 0.30, 2 * half, 1.0), 'timber', 0.85, at=G(-half, 4.72, z).to_track_quat('Z', 'Y').to_matrix().to_4x4() @ Matrix() if False else
              Matrix.Translation(G(-half, 4.72, z)) @ Matrix.Rotation(math.radians(-90), 4, 'Y'), bevel=0.025)
    c.put(box(0.20, 0.24, 2.9), 'timber', 0.8, at=Matrix.Translation(G(0, 4.94, -1.45)) @ Matrix.Rotation(math.radians(-90), 4, 'X'), bevel=0.02)
    # the great lamp: a cart's wheel with jars of light on it
    hub = G(0, 3.98, 0.1)
    put = c.at(Matrix.Translation(hub))
    put(wheel([(1.02, -0.06), (1.10, -0.05), (1.10, 0.05), (1.02, 0.06), (0.95, 0.05), (0.95, -0.05)], 40), 'timber', 0.85, turn=True, smooth=30)
    put(hoop([(1.105, -0.035), (1.118, -0.03), (1.118, 0.03), (1.105, 0.035)], 40), 'iron', smooth=50)
    put(lathe([(0.10, -0.14), (0.16, -0.06), (0.16, 0.08), (0.09, 0.16)], 12), 'timber', 0.9)
    for i in range(6):
        a = math.pi / 3 * i
        out = Vector((math.cos(a), math.sin(a), 0))
        put(tube([out * 0.1, out * 0.98], [0.045, 0.036], 7), 'timber', some())
        at = out.copy()
        at.rotate(Matrix.Rotation(math.pi / 6, 3, 'Z'))
        jar = place(at * 1.03 + Vector((0, 0, 0.05)))
        put(lathe([(0.10, 0), (0.12, 0.02), (0.05, 0.04)], 10), 'brass', at=jar)
        put(lathe([(0.055, 0.03), (0.095, 0.08), (0.10, 0.19), (0.06, 0.27)], 12), 'lamp', at=jar, smooth=60)
        put(lathe([(0.062, 0.26), (0.066, 0.29), (0.03, 0.31)], 10), 'brass', at=jar)
        put(tube([out * 1.02 + Vector((0, 0, 0.05)), Vector((0, 0, 0.72))], 0.012, 4), 'iron')
    put(tube([(0, 0, 0.12), (0, 0, 1.06)], 0.018, 5), 'iron')
    LAMPS.append((hub + Vector((0, 0, 0.45)), 0.5, 1.3))
    LAMPS.append((hub + Vector((0, 0, -0.45)), 0.5, 2.0))
    # two over the counter, two by the shelves
    for s in (1, -1):
        at = G(s * 1.95, 3.42, -1.45)
        lantern(c, at, light=0.8)
        c.put(tube([at + Vector((0, 0, 0.50)), at + Vector((0, 0, 1.2))], 0.010, 4), 'iron')
        lantern(c, G(s * 4.62, 2.55, 2.42), G(s * 5.02, 2.95, 2.62), 0.85, 0.7)
    # little flags from wall to wall
    dyes = (RED, MUSTARD, TEAL, CREAM, ROSE)
    for k, (a, b, deep) in enumerate(((G(-4.9, 3.75, 2.1), G(4.9, 3.75, 2.1), 0.55), (G(-4.6, 3.9, -2.2), G(4.6, 3.9, -2.2), 0.30))):
        line = [a.lerp(b, t) - Vector((0, 0, 4 * deep * t * (1 - t))) for t in spread(0, 1, 40)]
        c.put(tube(line, 0.012, 4), 'cloth', CREAM)
        for i in range(1, 38, 2):
            p, q = line[i], line[i + 1]
            down = Vector((0, 0.03 * math.sin(i), -1)).normalized()
            tip = (p + q) / 2 + down * 0.30
            bm = bmesh.new()
            v = [bm.verts.new(x) for x in (p, q, q.lerp(tip, 0.5) + Vector((0, 0.02, 0)), tip, p.lerp(tip, 0.5) + Vector((0, 0.02, 0)))]
            bm.faces.new(v)
            other = bm.copy()
            bmesh.ops.reverse_faces(other, faces=other.faces)
            c.put(bm, 'cloth', dyes[(i // 2 + k) % 5], open_=True)
            c.put(other, 'cloth', dyes[(i // 2 + k) % 5], open_=True)
    # herbs, garlic, pans and sausages from the beams
    for x, z, what in ((-3.3, 1.45, 'herb'), (-2.6, 1.45, 'garlic'), (-1.9, 1.45, 'herb'), (2.0, 1.45, 'pan'), (2.6, 1.45, 'pan'), (3.3, 1.45, 'herb'),
                       (-3.2, -1.45, 'garlic'), (3.1, -1.45, 'sausage'), (2.55, -1.45, 'sausage')):
        hang = c.at(Matrix.Translation(G(x, 4.60, z)) @ Matrix.Rotation(rng.uniform(-0.5, 0.5), 4, 'Z'))
        if what == 'herb':
            hang(tube([(0, 0, 0.1), (0, 0, -0.22)], 0.018, 5), 'cloth', SACK)
            for i in range(11):
                a, r = 2.4 * i, 0.06 + 0.012 * i
                end = Vector((r * math.cos(a), r * math.sin(a), -0.62 - 0.05 * (i % 3)))
                hang(tube([(0, 0, -0.14), end * 0.5 + Vector((0, 0, -0.03)), end], [0.012, 0.055, 0.008], 5, flat=0.5), 'paint', tinted((0.12, 0.20, 0.06), some(0.7, 1.4)))
        elif what == 'garlic':
            hang(tube([(0, 0, 0.1), (0, 0, -0.75)], 0.016, 5), 'cloth', SACK)
            for i in range(9):
                a = 2.4 * i
                hang(lathe([(0.02, -0.07), (0.068, -0.03), (0.06, 0.02), (0.015, 0.07), (0.01, 0.10)], 9), 'gloss', tinted((0.80, 0.70, 0.56), some()),
                     at=place((0.075 * math.cos(a), 0.075 * math.sin(a), -0.14 - 0.072 * i), (25 * math.sin(a), 25 * math.cos(a), 0)), smooth=60)
        elif what == 'pan':
            r = 0.20 if x > 2.3 else 0.27
            hang(tube([(0, 0, 0.1), (0, 0, -0.40)], 0.016, 5), 'iron')
            hang(lathe([(0.001, 0), (r * 0.8, 0), (r, 0.09), (r * 0.97, 0.09), (r * 0.78, 0.015), (0.001, 0.015)], 20), 'brass', at=place((0, 0, -0.42 - r), (90, 0, 25)), smooth=40)
        else:
            for i in range(4):
                z0 = -0.05 - 0.21 * i
                hang(tube(curve([(0, 0, z0), (0.055 * (-1) ** i, 0, z0 - 0.10), (0, 0, z0 - 0.20)], 6), [0.008, 0.042, 0.05, 0.05, 0.042, 0.008], 8), 'gloss', (0.34, 0.075, 0.045))


def floor(c):
    rows = [(r, FLOOR) for r in reversed(spread(0.02, 5.62, 17))]
    c.put(rings([kit.oval(r, r, z, 72) for r, z in rows], caps=False), 'boards', 0.95, grain='x', open_=True)
        # the rug
    rug = c.at(Matrix.Translation(G(0, FLOOR, 1.25)))
    bands = [(0.0, 0.36, MUSTARD), (0.36, 0.46, CREAM), (0.46, 0.92, TEAL), (0.92, 1.02, CREAM), (1.02, 1.50, RED), (1.50, 1.60, CREAM), (1.60, 1.80, NIGHT)]
    for a, b, dye in bands:
        rug(rings([kit.oval(r, r, 0.022, 56) for r in ((b, (a + b) / 2, max(a, 0.001)) if b - a > 0.2 else (b, max(a, 0.001)))], caps=False), 'cloth', dye, open_=True)
    rug(hoop([(1.82, 0.0), (1.80, 0.022)], 56), 'cloth', NIGHT)
    for i in range(8):
        a = math.pi / 4 * i
        for r, size, dye in ((1.25, 0.13, MUSTARD), (0.69, 0.10, CREAM)):
            p = [(size * math.cos(t), size * math.sin(t) * 1.5, 0.026) for t in spread(0, 2 * math.pi, 5)[:-1]]
            rug(rings([p, [(x * 0.02, y * 0.02, 0.027) for x, y, _ in p]], caps=False), 'cloth', dye, at=Matrix.Rotation(a, 4, 'Z') @ place((0, r, 0)), open_=True)
    for i in range(80):
        a = 2 * math.pi * i / 80
        rug(tube([(1.80 * math.cos(a), 1.80 * math.sin(a), 0.012), (1.92 * math.cos(a + 0.01), 1.92 * math.sin(a + 0.01), 0.006)], [0.012, 0.006], 4), 'cloth', CREAM)
    # boards along the foot of the wall, a rail over them
    for lo, hi in ((90 + 27, 450 - 27),):
        n = 76
        for i in range(n):
            a, b = math.radians(lo + (hi - lo) * i / n + 0.12), math.radians(lo + (hi - lo) * (i + 1) / n - 0.12)
            quad = [(r * math.cos(t), r * math.sin(t)) for r, t in ((5.44, a), (5.44, b), (5.33, b), (5.33, a))]
            c.put(rings([[(x, y, z) for x, y in quad] for z in (FLOOR - 0.02, 1.12)]), 'timber', some(0.72, 0.98), grain='z', bevel=0.008)
        for z0, z1, deep, dye in ((1.10, 1.19, 5.25, 1.1), (FLOOR, FLOOR + 0.13, 5.29, 0.75)):
            c.put(rings([[(r * math.cos(t), r * math.sin(t), z) for r, z in ((5.46, z0), (deep, z0), (deep, z1), (5.46, z1))] for t in [math.radians(x) for x in spread(lo, hi, 90)]]), 'timber', dye,
                  turn=True, bevel=0.010)


def jar(put, at, r, h, dye, lid=RED, kind=0):
    put(lathe([(r * 0.86, 0), (r, h * 0.08), (r, h * 0.70), (r * 0.72, h * 0.84), (r * 0.72, h * 0.90)], 12), 'gloss', dye, at=place(at), smooth=50)
    if kind == 0:
        put(lathe([(r * 0.80, h * 0.88), (r * 0.82, h * 0.98), (r * 0.30, h * 1.02)], 12), 'cloth', lid, at=place(at), smooth=40)
    else:
        put(lathe([(r * 0.50, h * 0.88), (r * 0.55, h * 1.05), (r * 0.45, h * 1.07)], 10), 'timber', at=place(at), smooth=40)


def book(put, at, w, d, h, dye, turn=0.0, flat=False):
    m = place(at, (0, 0, turn)) @ (place((0, 0, w / 2), (0, 90, 0)) @ place((0, 0, -h / 2)) if flat else Matrix())
    put(box(w, d, h), 'paint', dye, at=m, bevel=0.008)
    put(box(w * 0.72, d * 0.96, h * 0.96), 'cloth', CREAM, at=m @ place((0, 0.02, h * 0.02)))
    put(box(w * 1.02, d * 0.2, h * 0.06), 'brass', at=m @ place((0, -d * 0.41, h * 0.75)))


def shelf(c, m, wide, tiers, top, prices, deep=0.58):
    """A case of shelves, its back at y = deep / 2; tiers are the heights its goods stand at, prices what is on each tier's slates."""
    put = c.at(m)
    y = deep / 2
    for s in (1, -1):
        put(box(0.10, deep, top - 0.02), 'timber', 0.9, at=place((s * (wide / 2 + 0.05), 0, 0)), bevel=0.014)
        put(tube([(s * (wide / 2 + 0.05), -y - 0.02, 0.12), (s * (wide / 2 + 0.05), -y - 0.02, top - 0.1)], 0.045, 8), 'timber', 1.05)
        put(ball(0.075, n=10, m=7), 'brass', at=place((s * (wide / 2 + 0.05), -y - 0.02, top + 0.10)))
    put(box(wide, 0.04, top - 0.06), 'boards', 0.62, at=place((0, y - 0.02, 0.04)), grain='z')
    columns = len(prices[0])
    for z, row in zip(tiers, prices):
        put(box(wide, deep - 0.03, 0.065), 'timber', 1.12, at=place((0, 0, z - 0.065)), bevel=0.012, grain='x')
        put(box(wide - 0.01, 0.03, 0.10), 'timber', 0.85, at=place((0, -y, z - 0.105)), bevel=0.008, grain='x')
        for k, price in enumerate(row):
            x = wide * ((k + 0.5) / columns - 0.5)
            put(box(0.30, 0.022, 0.15), 'timber', 1.2, at=place((x, -y - 0.028, z - 0.135)), bevel=0.006, grain='x')
            put(box(0.25, 0.012, 0.105), 'paint', (0.045, 0.055, 0.055), at=place((x, -y - 0.040, z - 0.112)))
            put(words(str(price), 0.115, 0.002), 'paint', (0.95, 0.88, 0.74), at=place((x - 0.030, -y - 0.048, z - 0.060)))
            put(lathe([(0.027, 0), (0.027, 0.005), (0.019, 0.007), (0.017, 0.004)], 12), 'brass', at=place((x + 0.078, -y - 0.046, z - 0.060), (90, 0, 0)))
    if columns > 1:
        put(box(0.05, deep - 0.05, tiers[-1] - tiers[0] + 0.72), 'timber', 0.85, at=place((0, 0.01, tiers[0])), bevel=0.01, grain='z')
    # its crown
    half = wide / 2 + 0.16
    crown = [(-half, top - 0.05), (half, top - 0.05), (half, top + 0.07), (half * 0.55, top + 0.12), (half * 0.28, top + 0.27), (0, top + 0.32), (-half * 0.28, top + 0.27), (-half * 0.55, top + 0.12),
             (-half, top + 0.07)]
    put(slab(crown, 0.07), 'timber', 1.0, at=place((0, -y - 0.01, 0)), bevel=0.016, grain='x')
    put(box(2 * half, deep + 0.06, 0.05), 'timber', 0.95, at=place((0, 0.0, top - 0.05)), bevel=0.012, grain='x')
    return put


def crate(put, at, w, d, h, turn=0.0):
    m = place(at, (0, 0, turn))
    for i in range(3):
        z = h * i / 3
        for s in (1, -1):
            put(box(w, 0.025, h / 3 - 0.018), 'timber', some(0.9, 1.25), at=m @ place((0, s * d / 2, z)), bevel=0.006, grain='x')
            put(box(0.025, d - 0.03, h / 3 - 0.018), 'timber', some(0.9, 1.25), at=m @ place((s * w / 2, 0, z)), bevel=0.006, grain='y')
    for s in (1, -1):
        for t in (1, -1):
            put(box(0.05, 0.05, h), 'timber', 0.8, at=m @ place((s * (w / 2 - 0.035), t * (d / 2 - 0.035), 0)), grain='z')
    put(box(w - 0.02, d - 0.02, 0.02), 'timber', 0.6, at=m)
    return m


def apples(put, m, w, d, z, dyes, r=0.075, many=10):
    for i in range(many):
        p = (rng.uniform(-w / 2 + r, w / 2 - r), rng.uniform(-d / 2 + r, d / 2 - r), z + rng.uniform(-0.03, 0.05))
        put(lathe([(r * 0.35, -r * 0.85), (r * 0.9, -r * 0.45), (r, r * 0.15), (r * 0.65, r * 0.75), (r * 0.12, r * 0.62)], 10), 'gloss', tinted(rng.choice(dyes), some(0.8, 1.2)),
            at=m @ place(p, (rng.uniform(-40, 40), rng.uniform(-40, 40), 0)), smooth=70)
        put(tube([p, Vector(p) + Vector((0.01, 0, r * 1.15))], 0.007, 4), 'timber', 0.5, at=m)


def pumpkin(put, at, r, dye=ORANGE):
    wave = lambda a: 1 - 0.10 * abs(math.sin(4 * a)) ** 0.5 * 0 - 0.085 * (0.5 + 0.5 * math.cos(9 * a)) ** 3
    m = place(at, (rng.uniform(-6, 6), rng.uniform(-6, 6), rng.uniform(0, 90)))
    put(lathe([(r * 0.45, 0), (r * 0.88, r * 0.22), (r, r * 0.62), (r * 0.86, r * 1.06), (r * 0.48, r * 1.30), (r * 0.10, r * 1.22)], 45, wave=wave), 'gloss', tinted(dye, some()), at=m, smooth=70)
    put(tube([(0, 0, r * 1.18), (0.02, 0, r * 1.45), (0.09 * r / 0.3, 0.02, r * 1.62)], [r * 0.13, r * 0.09, r * 0.07], 6), 'paint', LEAF, at=m)


def barrel(put, at, r, h, open_=False, dye=1.0):
    m = place(at)
    belly = lambda t: r * (0.84 + 0.16 * math.sin(math.pi * t))
    profile = [(belly(t), h * t) for t in spread(0, 1, 9)]
    if open_:
        profile += [(belly(1) - 0.05, h), (belly(0.8) - 0.05, h * 0.78), (0.01, h * 0.78)]
    n = 18
    staves = lambda a: 1 - 0.022 * (0.5 + 0.5 * math.cos(n * a)) ** 6
    put(lathe(profile, 72, wave=staves), 'timber', dye, at=m, turn=True, smooth=40)
    for t in (0.10, 0.28, 0.72, 0.90):
        k = belly(t)
        put(hoop([(k * 0.99, h * t - 0.03), (k * 1.018, h * t - 0.026), (k * 1.018, h * t + 0.026), (k * 0.99, h * t + 0.03)], 32), 'iron', at=m)
    return m


def sack(put, at, r, h, dye=SACK, turn=0.0, full=None):
    m = place(at, (0, 0, turn))
    wave = lambda a: 1 + 0.035 * math.sin(3 * a + 1) + 0.02 * math.sin(8 * a)
    body = [(0, 0, 0, r * 0.92, r * 0.80), (0, 0, h * 0.10, r * 1.05, r * 0.92), (0, 0, h * 0.42, r * 1.02, r * 0.90), (0, 0, h * 0.74, r * 0.86, r * 0.78)]
    if full is None:
        body += [(0.02, 0, h * 0.86, r * 0.42, r * 0.36), (0.02, 0, h * 0.90, r * 0.30, r * 0.26), (0.03, 0, h, r * 0.50, r * 0.40)]
        put(loft(body, 20, wave=wave), 'cloth', dye, at=m, smooth=70)
        put(tube([(0.02 + r * 0.33 * math.cos(t), r * 0.29 * math.sin(t), h * 0.895) for t in spread(0, 2 * math.pi, 13)], 0.022, 5), 'cloth', CREAM, at=m)
    else:
        body += [(0, 0, h * 0.86, r * 0.92, r * 0.84), (0, 0, h * 0.94, r * 1.0, r * 0.92), (0, 0, h * 0.90, r * 0.84, r * 0.76), (0, 0, h * 0.84, r * 0.80, r * 0.72)]
        put(loft(body, 20, wave=wave), 'cloth', dye, at=m, smooth=70)
        for i in range(90):
            a, k = 2.4 * i, math.sqrt(i / 90) * 0.80
            put(ball(0.038, 0.032, 0.028, 6, 4), 'gloss', tinted(full, some(0.75, 1.25)), at=m @ place((r * k * math.cos(a), r * 0.9 * k * math.sin(a), h * 0.86 + 0.09 * (1 - k)), (0, 0, 57 * i)), smooth=60)


def fittings(c):
    """The shelves and what fills the room beside the goods for sale."""
    # left and right: two places wide, two high, baskets below
    for s in (1, -1):
        m = facing(s * 4.74, FLOOR, 0.6, (0, 0.6))
        put = shelf(c, m, 2.40, (1.05 - FLOOR, 1.95 - FLOOR), 2.80, ((20, 32), (14, 24)) if s > 0 else ((12, 8), (28, 16)))
        put(box(2.4, 0.55, 0.06), 'timber', 0.8, at=place((0, 0, 0.06)), grain='x')
        for i, x in enumerate((-0.78, 0.0, 0.78)):
            k = crate(put, (x, -0.02, 0.12), 0.66, 0.46, 0.34, rng.uniform(-3, 3))
            if s > 0:
                apples(put, k, 0.62, 0.42, 0.32, ((0.55, 0.035, 0.03), (0.52, 0.10, 0.03)) if i == 0 else ((0.26, 0.40, 0.04),) if i == 1 else ((0.62, 0.40, 0.05),), many=13)
            else:
                apples(put, k, 0.62, 0.42, 0.31, ((0.50, 0.17, 0.02),) if i == 0 else ((0.40, 0.26, 0.13),) if i == 1 else ((0.20, 0.035, 0.09),), r=0.065, many=15)
        # on top, out of anyone's reach
        for i in range(6):
            x = -0.95 + 0.38 * i
            if i % 3 == 2:
                for k in range(3):
                    book(put, (x - 0.08 + 0.085 * k, 0, 2.80), 0.07, 0.24, rng.uniform(0.28, 0.36), rng.choice((RED, TEAL, PLUM, NIGHT, GREEN)))
            else:
                jar(put, (x, rng.uniform(-0.05, 0.1), 2.80), rng.uniform(0.10, 0.14), rng.uniform(0.26, 0.40), rng.choice(((0.45, 0.10, 0.03), (0.16, 0.24, 0.06), (0.52, 0.34, 0.06), PLUM, TEAL)),
                    rng.choice((RED, CREAM, TEAL)), i % 2)
    # behind the counter: a chest with many drawers, two rows of shelves over it
    m = facing(0, FLOOR, -4.87)
    put = shelf(c, m, 2.84, (2.0 - FLOOR, 3.0 - FLOOR), 3.85, ((38, 46), (60, 72)), 0.56)
    put(box(2.80, 0.52, 1.66), 'timber', 0.72, at=place((0, 0.0, 0.06)), grain='x')
    for r in range(5):
        for k in range(6):
            x, z = -1.17 + 0.468 * k, 0.12 + 0.318 * r
            put(box(0.43, 0.05, 0.285), 'timber', some(0.92, 1.25), at=place((x, -0.265, z)), bevel=0.014, grain='x')
            put(box(0.15, 0.012, 0.075), 'paint', CREAM, at=place((x, -0.296, z + 0.155)))
            put(ball(0.024, n=8, m=6), 'brass', at=place((x, -0.312, z + 0.095)))
    for i, x in enumerate((-1.05, -0.62, 0.68, 1.08)):
        jar(put, (x, 0, 3.85), 0.12, 0.34, (PLUM, (0.45, 0.10, 0.03), TEAL, MUSTARD)[i], CREAM, i % 2)
    # an owl that keeps shop has a clock of its own? no: a stove
    stove(c)
    # inside the door: grain and roots on one side, a barrel and the brooms on the other
    put = c.at(facing(-3.75, FLOOR, 3.05))
    sack(put, (0.35, 0.10, 0), 0.34, 0.86, turn=20)
    sack(put, (-0.42, 0.05, 0), 0.33, 0.62, (0.48, 0.36, 0.22), -10, full=(0.62, 0.36, 0.10))
    sack(put, (0.0, -0.42, 0), 0.30, 0.52, (0.36, 0.25, 0.15), 40, full=(0.22, 0.05, 0.03))
    put = c.at(facing(3.75, FLOOR, 3.05))
    top = barrel(put, (0.25, 0.05, 0), 0.40, 0.98, True)
    apples(put, top, 0.50, 0.50, 0.82, ((0.55, 0.035, 0.03), (0.60, 0.22, 0.03)), 0.085, 14)
    barrel(put, (-0.55, 0.15, 0), 0.33, 0.74, False, 0.8)
    pumpkin(put, (-0.55, 0.15, 0.74), 0.24)
    pumpkin(put, (-0.10, -0.52, 0), 0.20, (0.62, 0.30, 0.05))
    for i, x in enumerate((0.86, 1.02)):
        put(tube([(x, 0.30, 0.02), (x + 0.02, 0.62, 1.75)], 0.022, 6), 'timber', 1.1)
        put(lathe([(0.02, 0.52), (0.07, 0.44), (0.13, 0.0)], 10), 'cloth', (0.55, 0.36, 0.13), at=place((x, 0.30, 0.02), (-8, 0, 0)))
    # the walls: windows, pictures of the family, a rack of keys
    for way, a in windows():
        m = facing(-way.x * 5.86, WINDOW_HIGH, way.y * 5.86)
        c.put(rings([kit.oval(r, r, z, 32) for r, z in ((0.66, -0.62), (0.90, -0.62), (0.92, -0.50), (0.88, 0.36), (0.88, 0.54), (0.66, 0.54))], close=True), 'timber', 0.95,
              at=m @ place(rot=(90, 0, 0)), turn=True, bevel=0.012, smooth=35)
        pane(c, m @ place((0, 0.42, 0)), 0.68)
        pane(c, m @ place((0, -0.36, 0)), 0.68)
    for x, z, w, h, dye, kind in ((-4.05, -3.05, 0.62, 0.80, PLUM, 0), (-3.35, -3.95, 0.46, 0.58, TEAL, 1), (-4.72, -2.15, 0.44, 0.56, MUSTARD, 2)):
        r = math.hypot(x, z)
        put = c.at(facing(x / r * 5.27, 2.35 + 0.10 * kind, z / r * 5.27, lean=-4))
        picture(put, w, h, dye, kind)
    r = math.hypot(4.6, -2.2)
    put = c.at(facing(4.6 / r * 5.30, 2.5, -2.2 / r * 5.30))
    put(box(0.9, 0.04, 0.16), 'timber', at=place((0, 0, 0)), bevel=0.012, grain='x')
    for i in range(5):
        x = -0.36 + 0.18 * i
        put(tube([(x, 0, 0.06), (x, -0.07, 0.05), (x, -0.08, 0.09)], 0.009, 5), 'brass')
        long = rng.uniform(0.20, 0.30)
        put(tube([(x + 0.03 * math.cos(t), -0.05, 0.02 + 0.035 * math.sin(t)) for t in spread(0, 2 * math.pi, 9)], 0.008, 4), 'brass' if i % 2 else 'iron')
        put(tube([(x, -0.05, -0.01), (x, -0.05, -long)], 0.010, 5), 'brass' if i % 2 else 'iron')
        put(box(0.05, 0.010, 0.05), 'brass' if i % 2 else 'iron', at=place((x + 0.025, -0.05, -long)))
    # a ladder for those without wings, against the wall by the stove
    a, b = G(4.55, FLOOR, -1.62), G(5.05, 3.5, -1.75)
    side = (b - a).cross(Vector((1, 0, 0))).normalized()
    for s in (1, -1):
        c.put(tube([a + side * 0.24 * s, b + side * 0.20 * s], 0.035, 7), 'timber', 1.0)
    for i in range(9):
        t = (i + 0.7) / 9.4
        c.put(tube([a.lerp(b, t) + side * 0.23, a.lerp(b, t) - side * 0.23], 0.022, 6), 'timber', 1.15)


def picture(put, w, h, dye, kind):
    """An ancestor in a gilt frame."""
    rows = [kit.oval(w / 2 * k, h / 2 * k, z, 24) for k, z in ((1.0, 0), (1.03, 0.03), (0.98, 0.05), (0.88, 0.055), (0.84, 0.02))]
    put(rings(rows, caps=False), 'brass', at=place(rot=(90, 0, 0)), smooth=60)
    put(lathe([(1, 0), (1, 0.018)], 24), 'paint', dye, at=place(rot=(90, 0, 0), scale=(w / 2 * 0.88, h / 2 * 0.88, 1)))
    k = w / 0.62
    feather = ((0.30, 0.17, 0.08), (0.42, 0.40, 0.38), (0.55, 0.42, 0.26))[kind]
    put(loft([(0, 0, -0.40 * h, 0.21 * k, 0.012), (0, 0, -0.12 * h, 0.19 * k, 0.016), (0, 0, -0.02 * h, 0.13 * k, 0.014)], 14), 'paint', feather, at=place((0, -0.024, 0)))
    put(ball(0.145 * k, 0.020, 0.125 * k, 14, 8), 'paint', tinted(feather, 1.25), at=place((0, -0.026, 0.09 * h)))
    for s in (1, -1):
        put(lathe([(0.052 * k, 0), (0.045 * k, 0.008)], 12), 'gloss', MUSTARD if kind != 1 else CREAM, at=place((s * 0.060 * k, -0.044, 0.11 * h), (90, 0, 0)))
        put(lathe([(0.022 * k, 0), (0.018 * k, 0.006)], 8), 'gloss', (0.01, 0.01, 0.012), at=place((s * 0.056 * k, -0.052, 0.11 * h), (90, 0, 0)))
        put(tube([(s * 0.05 * k, -0.03, 0.09 * h + 0.09 * k), (s * 0.15 * k, -0.03, 0.09 * h + 0.19 * k)], [0.03 * k, 0.005], 5, flat=0.4), 'paint', feather)
    put(tube([(0, -0.045, 0.08 * h), (0, -0.055, 0.02 * h)], [0.018 * k, 0.003], 5), 'gloss', (0.30, 0.18, 0.03))
    if kind == 0:
        put(lathe([(0.15 * k, 0), (0.15 * k, 0.012)], 14), 'gloss', (0.02, 0.02, 0.025), at=place((0, -0.036, 0.09 * h + 0.10 * k), scale=(1, 0.16, 1)))
        put(box(0.17 * k, 0.03, 0.14 * k), 'gloss', (0.02, 0.02, 0.025), at=place((0, -0.036, 0.09 * h + 0.10 * k)))
    elif kind == 1:
        put(ball(0.05, 0.02, 0.035, 8, 5), 'cloth', RED, at=place((-0.045, -0.045, -0.05 * h)))
        put(ball(0.05, 0.02, 0.035, 8, 5), 'cloth', RED, at=place((0.045, -0.045, -0.05 * h)))


def stove(c):
    m = facing(3.35, FLOOR, -3.35)
    put = c.at(m)
    put(lathe([(0.72, 0), (0.72, 0.035)], 24), 'iron', at=place((0, 0, 0.0)))
    for i in range(3):
        a = math.radians(90 + 120 * i)
        put(tube([(0.44 * math.cos(a), 0.44 * math.sin(a), 0.03), (0.34 * math.cos(a), 0.34 * math.sin(a), 0.24)], [0.05, 0.04], 6), 'iron')
    put(lathe([(0.34, 0.22), (0.46, 0.30), (0.54, 0.62), (0.52, 0.92), (0.40, 1.16), (0.46, 1.20), (0.46, 1.26), (0.18, 1.30), (0.17, 1.80)], 28), 'iron', smooth=40)
    for z, r in ((0.32, 0.485), (1.13, 0.43)):
        put(tube([(r * math.cos(t), r * math.sin(t), z) for t in spread(0, 2 * math.pi, 29)], 0.022, 5), 'brass')
    hatch = [(0.21 * math.cos(t), 0.62 + 0.21 * math.sin(t)) for t in spread(0, 2 * math.pi, 17)[:-1]]
    put(slab(hatch, 0.14), 'lamp', at=place((0, -0.475, 0)))
    for i in range(5):
        x = -0.15 + 0.075 * i
        h = math.sqrt(max(0, 0.21 ** 2 - x * x))
        put(tube([(x, -0.560, 0.62 - h), (x, -0.560, 0.62 + h)], 0.014, 5), 'iron')
    put(tube([(0.225 * math.cos(t), -0.545, 0.62 + 0.225 * math.sin(t)) for t in spread(0, 2 * math.pi, 21)], 0.030, 6), 'iron')
    # the kettle
    pot = place((0.20, -0.16, 1.27), (0, 0, 35), 0.85)
    put(lathe([(0.15, 0), (0.19, 0.03), (0.17, 0.16), (0.09, 0.22), (0.03, 0.23), (0.03, 0.26), (0.008, 0.27)], 18), 'gloss', RED, at=pot, smooth=50)
    put(tube([(0.15, 0, 0.09), (0.26, 0, 0.15), (0.30, 0, 0.21)], [0.035, 0.026, 0.02], 8), 'gloss', RED, at=pot)
    put(tube([(0.15 * math.cos(t), 0, 0.20 + 0.17 * math.sin(t)) for t in spread(0.1, math.pi - 0.1, 11)], 0.013, 6), 'iron', at=pot)
    # wood for it, and for the winter
    for i, (x, z) in enumerate(((0, 0), (0.17, 0), (0.34, 0), (0.085, 0.145), (0.255, 0.145), (0.17, 0.29))):
        log = c.at(facing(2.55, FLOOR, -4.35))
        log(limb([(x - 0.17, -0.24 + 0.02 * (i % 2), z + 0.08), (x - 0.17, 0.24, z + 0.08)], 0.078, 10), 'bark', some(), open_=True, smooth=50)
        log(lathe([(0.070, 0), (0.068, 0.006)], 10), 'heart', 1.1, at=toward((x - 0.17, -0.238 + 0.02 * (i % 2), z + 0.08), (x - 0.17, -1, z + 0.08)))
    LAMPS.append((m @ Vector((0, -0.80, 0.66)), 0.16, 0.9))


COUNTER_AT, COUNTER_NEAR, COUNTER_FAR, COUNTER_TURN = -5.0, 2.75, 3.45, 46


def counter(c):
    """An arc before the keeper's place, open at its left end for the keeper to come out."""
    middle = G(0, 0, COUNTER_AT)

    def arc(r, a, z):
        """a in degrees from the middle towards the game's right."""
        t = math.radians(a)
        return middle + Vector((-r * math.sin(t), r * math.cos(t), z))

    def band(r0, r1, z0, z1, a0, a1, n, material, dye=1.0, **how):
        section = [(r0, z0), (r1, z0), (r1, z1), (r0, z1)]
        bm = rings([[arc(r, a, z) for r, z in section] for a in spread(a0, a1, n)])
        c.put(bm, material, dye, **how)
    t = COUNTER_TURN
    band(COUNTER_NEAR + 0.06, COUNTER_FAR - 0.10, FLOOR, 1.02, -t + 0.8, t - 0.8, 25, 'timber', 0.72, grain='z')
    band(COUNTER_NEAR - 0.02, COUNTER_FAR + 0.04, 1.02, 1.10, -t - 0.6, t + 0.6, 33, 'timber', 1.20, grain='x', bevel=0.016)
    band(COUNTER_FAR - 0.11, COUNTER_FAR - 0.02, FLOOR, FLOOR + 0.14, -t, t, 33, 'timber', 0.62, grain='x')
    band(COUNTER_FAR + 0.036, COUNTER_FAR + 0.050, 1.035, 1.085, -t - 0.4, t + 0.4, 33, 'brass')
    n = 7
    for i in range(n):
        a0, a1 = -t + 2 * t * i / n, -t + 2 * t * (i + 1) / n
        gap = 1.6
        # a panel, painted, in a frame
        band(COUNTER_FAR - 0.105, COUNTER_FAR - 0.085, FLOOR + 0.24, 0.92, a0 + gap + 0.8, a1 - gap - 0.8, 5, 'paint', TEAL if i % 2 == 0 else (0.42, 0.050, 0.040), grain='z')
        band(COUNTER_FAR - 0.105, COUNTER_FAR - 0.055, 0.90, 0.985, a0, a1, 5, 'timber', 0.95, grain='x', bevel=0.008)
        band(COUNTER_FAR - 0.105, COUNTER_FAR - 0.055, FLOOR + 0.14, FLOOR + 0.25, a0, a1, 5, 'timber', 0.95, grain='x', bevel=0.008)
        rose = arc(COUNTER_FAR - 0.085, (a0 + a1) / 2, 0.66)
        out = (rose - (middle + Vector((0, 0, 0.66)))).normalized()
        put = c.at(Matrix.Translation(rose) @ Matrix.Rotation(math.atan2(out.x, -out.y), 4, 'Z'))
        if i % 2 == 0:
            owl_sign(put, 0.055)
        else:
            for k in range(8):
                b = math.pi / 4 * k
                put(ball(0.045, 0.012, 0.020, 8, 5), 'brass', at=place((0.058 * math.cos(b), -0.004, 0.058 * math.sin(b)), (0, -45 * k, 0)))
            put(ball(0.028, 0.02, 0.028, 8, 6), 'gloss', CREAM, at=place((0, -0.008, 0)))
    for i in range(n + 1):
        a = -t + 2 * t * i / n
        a = max(-t + 0.7, min(t - 0.7, a))
        p = arc(COUNTER_FAR - 0.06, a, 0)
        put = c.at(Matrix.Translation(p))
        put(lathe([(0.075, FLOOR), (0.075, FLOOR + 0.14), (0.045, FLOOR + 0.17), (0.055, 0.40), (0.062, 0.62), (0.048, 0.86), (0.075, 0.92), (0.078, 1.02)], 12), 'timber', 1.05, smooth=40)

    def on(a, r=3.1, turn=0.0):
        """A place on top, facing who comes in."""
        p = arc(r, a, 1.10)
        out = p - middle
        return c.at(Matrix.Translation(p) @ Matrix.Rotation(math.atan2(out.x, -out.y) + math.radians(turn), 4, 'Z'))
    till(on(31, 3.02))
    scales(on(-34, 3.12, 10))
    # the ledger, open, with its pen
    put = on(-17, 2.98, 180)
    put(box(0.50, 0.34, 0.03), 'paint', PLUM, bevel=0.008)
    for s in (1, -1):
        page = rings([[(s * x, -0.155, 0.03 + 0.030 * math.sin(math.pi * min(1, x / 0.23)) ** 0.7) for x in spread(0.002, 0.235, 8)] + [(s * 0.235, -0.155, 0.028), (s * 0.002, -0.155, 0.028)],
                      [(s * x, 0.155, 0.03 + 0.030 * math.sin(math.pi * min(1, x / 0.23)) ** 0.7) for x in spread(0.002, 0.235, 8)] + [(s * 0.235, 0.155, 0.028), (s * 0.002, 0.155, 0.028)]])
        put(page, 'cloth', (0.86, 0.78, 0.60), smooth=60)
        for i in range(7):
            put(box(0.16 - 0.03 * (i % 3), 0.006, 0.0015), 'paint', (0.10, 0.07, 0.06), at=place((s * 0.115, 0.115 - 0.036 * i, 0.0585)))
    put(lathe([(0.045, 0), (0.05, 0.02), (0.045, 0.05), (0.02, 0.06)], 12), 'gloss', NIGHT, at=place((0.36, 0.02, 0)))
    vane = [(0.0, -0.10), (0.012, 0.04), (0.030, 0.07), (0.026, 0.085), (0.044, 0.13), (0.040, 0.15), (0.052, 0.20), (0.046, 0.27), (0.026, 0.335), (0.004, 0.375),
            (-0.020, 0.33), (-0.034, 0.26), (-0.036, 0.19), (-0.024, 0.165), (-0.030, 0.12), (-0.018, 0.09), (-0.016, 0.05)]
    pen = place((0.36, 0.02, 0.12), (12, 24, 30))
    put(slab(vane, 0.004), 'cloth', (0.84, 0.78, 0.70), at=pen)
    put(tube([(0, 0, -0.115), (0.003, 0, 0.1), (0.004, 0, 0.36)], [0.004, 0.006, 0.002], 6), 'paint', CREAM, at=pen)
    # sweets in a jar, and a dish for the coins
    put = on(20.5, 3.22)
    put(lathe([(0.09, 0), (0.115, 0.02), (0.115, 0.17), (0.085, 0.21)], 16), 'gloss', (0.55, 0.62, 0.62), smooth=50)
    for i in range(16):
        a = 2.4 * i
        put(ball(0.030, n=8, m=5), 'gloss', (RED, MUSTARD, TEAL, ROSE)[i % 4], at=place((0.06 * math.cos(a) * (0.4 + i / 26), 0.06 * math.sin(a) * (0.4 + i / 26), 0.215 + 0.03 * (i % 2))))
    put = on(-7.5, 3.30)
    put(lathe([(0.05, 0), (0.10, 0.014), (0.13, 0.034), (0.122, 0.034), (0.09, 0.018), (0.001, 0.014)], 18), 'brass', smooth=50)


def till(put):
    """The box the coins go into, with keys and a bell of its own."""
    put(box(0.62, 0.46, 0.13), 'timber', 0.9, bevel=0.014, grain='x')
    put(box(0.52, 0.03, 0.09), 'timber', 1.15, at=place((0, 0.225, 0.02)), bevel=0.008, grain='x')
    side = [(-0.20, 0.13), (0.22, 0.13), (0.22, 0.22), (0.05, 0.42), (-0.02, 0.52), (-0.20, 0.52)]
    bm = rings([[(-0.28, -y, z) for y, z in side], [(0.28, -y, z) for y, z in side]])
    put(bm, 'brass', bevel=0.014, segments=2, at=Matrix.Rotation(math.pi, 4, 'Z'))
    for r in range(3):
        for k in range(5):
            y, z = 0.205 - 0.055 * r, 0.245 + 0.065 * r
            put(tube([(-0.17 + 0.085 * k, y, z), (-0.17 + 0.085 * k, y + 0.035, z + 0.035)], 0.007, 4), 'iron')
            put(lathe([(0.024, 0), (0.026, 0.008), (0.020, 0.014)], 10), 'gloss', CREAM if (r + k) % 4 else RED, at=toward((-0.17 + 0.085 * k, y + 0.035, z + 0.035), (-0.17 + 0.085 * k, y + 1, z + 1)))
    put(box(0.40, 0.12, 0.15), 'brass', at=place((0, -0.10, 0.52)), bevel=0.02, segments=2)
    for s in (1, -1):
        put(box(0.32, 0.01, 0.085), 'paint', CREAM, at=place((0, -0.10 + s * 0.061, 0.553)))
    put(tube([(0.29, -0.02, 0.32), (0.36, -0.02, 0.32), (0.36, 0.06, 0.48)], 0.014, 6), 'iron')
    put(ball(0.032, n=10, m=7), 'gloss', RED, at=place((0.36, 0.07, 0.50)))


def scales(put):
    put(lathe([(0.15, 0), (0.15, 0.025), (0.06, 0.05), (0.028, 0.08), (0.022, 0.30), (0.030, 0.32), (0.016, 0.36), (0.02, 0.48), (0.004, 0.52)], 18), 'brass', smooth=45)
    tilt = 0.05
    ends = [Vector((s * 0.30, 0, 0.42 + s * tilt)) for s in (1, -1)]
    put(tube([ends[0], (0.15, 0, 0.46 + tilt / 2), (0, 0, 0.45), (-0.15, 0, 0.46 - tilt / 2), ends[1]], [0.008, 0.013, 0.018, 0.013, 0.008], 6), 'brass')
    for s, end in zip((1, -1), ends):
        dish = end + Vector((0, 0, -0.27))
        for i in range(3):
            a = 2.1 * i + 0.4
            put(tube([end, dish + Vector((0.105 * math.cos(a), 0.105 * math.sin(a), 0.03))], 0.004, 3), 'iron')
        put(lathe([(0.03, 0), (0.09, 0.012), (0.12, 0.035), (0.112, 0.035), (0.08, 0.018), (0.001, 0.012)], 16), 'brass', at=place(dish), smooth=50)
        if s < 0:
            for i in range(4):
                put(ball(0.034, 0.03, 0.026, 8, 5), 'gloss', (0.30, 0.16, 0.06), at=place(dish + Vector((0.035 * math.cos(1.6 * i), 0.035 * math.sin(1.6 * i), 0.035))))
        else:
            put(lathe([(0.038, 0), (0.038, 0.06), (0.018, 0.07), (0.022, 0.09)], 12), 'brass', at=place(dish + Vector((0, 0, 0.014))))


# ---- before the door

def yard(c):
    """A round of moss that sinks into whatever ground it is set on, with the shop's yard on it."""
    n = 288
    edge = lambda a: 1 + 0.05 * math.sin(3 * a + 1) + 0.035 * math.sin(7 * a) + 0.02 * math.sin(15 * a + 2)
    # tongues of it between the grass that was there before
    frayed = [rng.uniform(-0.40, 0.35) * (1 if i % 2 else 0.3) for i in range(n)]
    high = lambda r: 0.075 - 0.075 * (r / 10.6) ** 3.0 - (0.10 if r > 10.8 else 0)
    def round_(r):
        torn = max(0.0, (r - 9.4) / 1.6)
        out = [edge(2 * math.pi * i / n) * (r + torn * frayed[i]) for i in range(n)]
        return [(k * math.cos(2 * math.pi * i / n), k * math.sin(2 * math.pi * i / n), high(r)) for i, k in enumerate(out)]

    def green(p):
        # as dark as the world's grass where it meets it, and mossier by the house
        t = min(1.0, max(0.0, (math.hypot(p.x, p.y) - 7.0) / 3.0))
        return tuple(a + (b - a) * t for a, b in zip((0.42, 0.45, 0.38), (0.235, 0.285, 0.235)))
    c.put(rings([round_(r) for r in (11.0, 10.6, 10.0, 9.4, 8.8, 8.2, 7.6, 7.0, 6.4, 5.6)], caps=False), 'moss', green, open_=True, grain='x')
    ground = lambda x, z: high(math.hypot(x, z)) - 0.01
    # stones that lead to the door
    for i, (x, z, r) in enumerate(((0.25, 8.55, 0.52), (-0.35, 9.25, 0.46), (0.30, 9.95, 0.50), (0.95, 8.95, 0.28), (-1.0, 8.35, 0.30), (-0.2, 10.6, 0.38))):
        m = place(G(x, ground(x, z), z), (0, 0, 40 * i))
        c.put(loft([(0, 0, 0, r, r * 0.76), (0, 0, 0.045, r * 0.97, r * 0.73), (0, 0, 0.06, r * 0.86, r * 0.63)], 11, 2.6, wave=lambda a, i=i: 1 + 0.07 * math.sin(3 * a + i)), 'stone', some(0.8, 1.1), at=m, turn=True)
    trough(c)
    # a lamp for those who come at night, that is all of them
    x, z = -4.1, 8.3
    foot = G(x, ground(x, z), z)
    put = c.at(Matrix.Translation(foot))
    put(limb(curve([(0, 0, -0.1), (0.03, 0.02, 1.2), (-0.05, 0.0, 2.4), (0.0, 0.0, 3.35)], 10), spread(0.13, 0.075, 10), 9), 'bark', smooth=50, open_=True)
    for i in range(4):
        a = 1.57 * i + 0.4
        put(loft([(0, 0, 0, 0.17, 0.13), (0, 0, 0.13, 0.13, 0.10), (0, 0, 0.17, 0.07, 0.05)], 8), 'stone', some(), at=place((0.24 * math.cos(a), 0.24 * math.sin(a), 0), (0, 0, 70 * i)))
    lantern(c, foot + Vector((-0.62, 0, 2.75)), foot + Vector((0, 0, 3.15)), 1.1, 1.0)
    # beside the door: a barrel, a milk can, pumpkins
    put = c.at(facing(-3.55, 0.05, 6.95, (-3.55, 20)))
    barrel(put, (0.25, 0, 0), 0.42, 1.0, False)
    pumpkin(put, (0.25, 0, 1.0), 0.27)
    pumpkin(put, (-0.35, -0.28, 0), 0.33)
    pumpkin(put, (0.55, -0.62, 0), 0.20, (0.66, 0.34, 0.06))
    put(lathe([(0.17, 0), (0.18, 0.03), (0.18, 0.40), (0.10, 0.52), (0.10, 0.60), (0.13, 0.62), (0.13, 0.66), (0.05, 0.68)], 16), 'iron', at=place((-0.80, -0.05, 0)), smooth=45)
    # toadstools
    for x, z, k in ((6.6, 5.2, 1.0), (7.1, 5.0, 0.6), (6.9, 5.7, 0.45), (-6.9, 4.6, 0.9), (-7.4, 4.9, 0.55), (-2.55, 7.4, 0.35), (2.75, 7.6, 0.30), (-8.0, -2.0, 1.1), (7.6, -3.4, 0.9), (2.0, -8.6, 1.0), (-2.6, -8.2, 0.7)):
        lean = (rng.uniform(-9, 9), rng.uniform(-9, 9), rng.uniform(0, 360))
        put = c.at(place(G(x, ground(x, z), z), lean, k))
        put(lathe([(0.13, 0), (0.10, 0.10), (0.075, 0.40), (0.085, 0.62)], 12), 'paint', CREAM, smooth=50)
        put(lathe([(0.10, 0.56), (0.40, 0.52), (0.44, 0.55), (0.40, 0.70), (0.26, 0.84), (0.001, 0.90)], 20), 'gloss', RED, smooth=50)
        for i in range(9):
            a, r = 2.4 * i, 0.10 + 0.032 * i
            h = 0.90 - 0.36 * (r / 0.42) ** 2.2
            put(ball(0.045 - 0.002 * i, 0.045 - 0.002 * i, 0.020, 8, 5), 'paint', (0.90, 0.84, 0.72), at=place((r * math.cos(a), r * math.sin(a), h), (-50 * r / 0.42 * math.sin(a) * -1, 50 * r / 0.42 * math.cos(a), 0)))
    # grass and flowers, none where one walks
    def free(x, z):
        r = math.hypot(x, z)
        return 6.9 < r < 10.2 and not (abs(x) < 1.5 and z > 0) and not (3.0 < x < 6.4 and 6.2 < z < 8.6)
    made = 0
    while made < 330:
        # more than half of it along the rim, and lower there
        rim = made >= 150
        a = rng.uniform(0, 2 * math.pi)
        r = edge(math.atan2(math.sin(a), -math.cos(a))) * rng.uniform(9.9, 10.9) if rim else rng.uniform(6.9, 10.3)
        x, z = r * math.cos(a), r * math.sin(a)
        if not (rim and not (abs(x) < 1.0 and z > 0)) and not free(x, z):
            continue
        made += 1
        foot = G(x, max(ground(x, z), -0.01), z)
        low = 0.62 if rim else 1.0
        bm = bmesh.new()
        for _ in range(6):
            b, w, h, far = rng.uniform(0, 6.28), rng.uniform(0.014, 0.024), rng.uniform(0.16, 0.42) * low, rng.uniform(0.04, 0.20)
            way, side = Vector((math.cos(b), math.sin(b), 0)), Vector((-math.sin(b), math.cos(b), 0))
            base = way * 0.05
            p = [base - side * w, base + side * w, base + way * far * 0.4 + Vector((0, 0, h * 0.6)) + side * w * 0.8, base + way * far * 0.4 + Vector((0, 0, h * 0.6)) - side * w * 0.8,
                 base + way * far + Vector((0, 0, h))]
            v = [bm.verts.new(q) for q in p]
            for order in ((0, 1, 2, 3), (3, 2, 4), (3, 2, 1, 0), (4, 2, 3)):
                try:
                    bm.faces.new([v[k] for k in order])
                except ValueError:
                    w_ = [bm.verts.new(v[k].co) for k in order]
                    bm.faces.new(w_)
        c.put(bm, 'paint', tinted((0.17, 0.33, 0.055), some(0.7, 1.25)), at=place(foot), open_=True)
        if made % 5 == 0 and not rim:
            h, dye = rng.uniform(0.28, 0.46), rng.choice(((0.85, 0.80, 0.72), (0.40, 0.26, 0.70), (0.75, 0.45, 0.05), (0.70, 0.18, 0.22)))
            put = c.at(place(foot + Vector((0.08, 0.05, 0)), (rng.uniform(-14, 14), rng.uniform(-14, 14), rng.uniform(0, 90))))
            put(tube([(0, 0, 0), (0, 0, h)], 0.010, 4), 'paint', LEAF)
            for i in range(6):
                put(ball(0.050, 0.024, 0.010, 6, 4), 'paint', dye, at=place(rot=(0, 0, 60 * i)) @ place((0.052, 0, h), (0, -18, 0)))
            put(ball(0.026, 0.026, 0.018, 7, 5), 'paint', MUSTARD, at=place((0, 0, h + 0.008)))


TROUGH = (4.6, 7.4)


def trough(c):
    """A log laid down and hollowed, full to the brim: where thieves end."""
    x, z = TROUGH
    m = facing(x, 0, z, (x + 0.4, 20))
    log = lathe([(0.60, -1.55), (0.64, -1.45), (0.63, 0), (0.65, 1.42), (0.60, 1.52)], 36, wave=lambda a: 1 + 0.025 * math.sin(9 * a) + 0.018 * math.sin(17 * a))
    bmesh.ops.transform(log, matrix=Matrix.Rotation(math.pi / 2, 4, 'Y'), verts=log.verts)
    hole = loft([(0, 0, -0.30, 1.10, 0.36), (0, 0, 0.05, 1.26, 0.47), (0, 0, 0.9, 1.32, 0.56)], 28, 4.5)
    top = box(4, 2, 1)
    bmesh.ops.transform(top, matrix=place((0, 0, 0.36)), verts=top.verts)
    whole = carved(log, [hole, top])
    laid(whole, 'x', 1.0)
    wood, skin = whole, whole.copy()
    whole.normal_update()
    for bm, outside in ((skin, True), (wood, False)):
        gone = []
        for f in bm.faces:
            p = f.calc_center_median()
            out = math.hypot(p.y, p.z) > 0.565 and abs(f.normal.x) < 0.6 and f.normal.z < 0.9
            if out != outside:
                gone.append(f)
        bmesh.ops.delete(bm, geom=gone, context='FACES')
    put = c.at(m @ place((0, 0, 0.62)))
    put(skin, 'bark', 0.95, smooth=45, open_=True)
    put(wood, 'heart', 0.95, smooth=35, open_=True)
    for s in (1, -1):
        for t in (1, -1):
            c.at(m)(loft([(0, 0, 0, 0.24, 0.20), (0, 0, 0.16, 0.21, 0.17), (0, 0, 0.24, 0.12, 0.10)], 9), 'stone', some(), at=place((s * 1.05, t * 0.40, -0.02), (0, 0, 40 * s + 20 * t)))
        put(lathe([(0.655, -0.05), (0.662, 0), (0.655, 0.05)], 36), 'iron', at=place((s * 1.38, 0, 0), (0, 90, 0))) if False else None
    # the pump at its end
    put = c.at(m @ place((-1.90, 0.10, 0)))
    put(box(0.34, 0.34, 0.14), 'stone', bevel=0.02)
    put(lathe([(0.13, 0.12), (0.10, 0.18), (0.085, 0.95), (0.12, 1.0), (0.12, 1.30), (0.09, 1.38), (0.03, 1.42)], 14), 'iron', smooth=40)
    put(tube(curve([(0.05, 0, 1.12), (0.34, 0, 1.16), (0.52, 0, 1.08), (0.55, 0, 0.98)], 9), 0.045, 8), 'iron')
    put(tube([(0, 0, 1.36), (0, 0, 1.52), (-0.04, 0, 1.56)], 0.018, 6), 'iron')
    put(tube(curve([(0.10, 0, 1.58), (-0.10, 0, 1.55), (-0.42, 0, 1.28), (-0.50, 0, 0.98)], 9), [0.022, 0.022, 0.020, 0.018, 0.017, 0.016, 0.016, 0.020, 0.024], 6), 'iron')
    put(ball(0.045, n=10, m=7), 'gloss', RED, at=place((-0.50, 0, 0.95)))


# ---- what moves by itself, each about its own place

def movers():
    out = {}
    # the bell on the counter
    c = Shop(seed=5)
    c.put(lathe([(0.11, 0), (0.12, 0.01), (0.11, 0.025), (0.03, 0.03)], 22), 'timber', 0.8)
    c.put(lathe([(0.088, 0.032), (0.092, 0.036), (0.082, 0.075), (0.050, 0.108), (0.012, 0.118)], 22), 'brass', smooth=60)
    c.put(lathe([(0.008, 0.112), (0.008, 0.135), (0.018, 0.140), (0.016, 0.150)], 10), 'brass', smooth=60)
    out['bell'] = (c, G(-0.78, 1.10, -1.78))
    # the candle: its foot stays, the wax is drawn down by the game
    c = Shop(seed=6)
    c.put(lathe([(0.12, 0), (0.13, 0.012), (0.12, 0.024), (0.05, 0.030), (0.045, 0.045), (0.060, 0.055), (0.052, 0.062)], 20), 'brass', smooth=50)
    c.put(tube([(0.115 + 0.035 * math.cos(t), 0, 0.045 + 0.035 * math.sin(t)) for t in spread(0, 2 * math.pi, 13)], 0.008, 5), 'brass')
    out['candle_foot'] = (c, G(0.92, 1.10, -1.86))
    c = Shop(seed=7)
    drips = lambda a: 1 + 0.10 * max(0, math.sin(3 * a)) ** 3
    c.put(lathe([(0.048, 0), (0.046, 0.12), (0.045, 0.30), (0.047, 0.415), (0.040, 0.425), (0.012, 0.412)], 20, wave=drips), 'gloss', WAX, smooth=60)
    c.put(tube([(0, 0, 0.40), (0.004, 0, 0.45)], 0.005, 4), 'iron')
    out['candle'] = (c, G(0.92, 1.155, -1.86))
    # what is paid, on the counter till it is swept into the box
    c = Shop(seed=10)
    for i in range(26):
        a, r_ = 2.4 * i, 0.030 * math.sqrt(i % 13) * (1.25 if i < 13 else 0.8)
        z = 0.012 * (i // 5) if i < 13 else 0.036 + 0.010 * ((i - 13) // 5)
        c.put(lathe([(0.033, 0), (0.035, 0.002), (0.035, 0.007), (0.033, 0.009), (0.026, 0.0075), (0.001, 0.0075)], 14), 'brass', some(0.85, 1.1),
              at=place((r_ * math.cos(a), r_ * math.sin(a) * 0.85, z), (rng.uniform(-9, 9), rng.uniform(-9, 9), 0)), smooth=30)
    out['coins'] = (c, G(-0.431, 1.116, -1.728))
    # the sign beside the door, OPEN one way round and CLOSED the other
    c = Shop(seed=8)
    outline_ = [(-0.46, -0.52), (0.46, -0.52), (0.50, -0.46), (0.50, -0.20), (0.30, -0.12), (0, -0.09), (-0.30, -0.12), (-0.50, -0.20), (-0.50, -0.46)]
    c.put(slab(outline_, 0.055), 'timber', 1.1, bevel=0.012, grain='x')
    for turn, text, dye in ((0, 'OPEN', GREEN), (180, 'CLOSED', (0.36, 0.035, 0.03))):
        put = c.at(place(rot=(0, 0, turn)))
        put(slab([(x * 0.90, -0.305 + (z + 0.305) * 0.84) for x, z in outline_], 0.012), 'paint', dye, at=place((0, -0.030, 0)))
        put(words(text, 0.22 if turn == 0 else 0.17, 0.008), 'paint', (0.90, 0.80, 0.58), at=place((0, -0.042, -0.325)), smooth=20)
    for s in (1, -1):
        c.put(tube([(s * 0.34, 0, 0.09), (s * 0.34, 0, -0.14)], 0.010, 5), 'iron')
    out['sign'] = (c, G(0, 3.94, 6.05))
    return out


def water():
    x, z = TROUGH
    bm = rings([kit.oval(1.24 * k, 0.455 * k, 0, 32, 4.5) for k in (1.0, 0.75, 0.5, 0.25, 0.01)], caps=False)
    bm.normal_update()
    if bm.faces[:][0].normal.z < 0:
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    c = Shop(seed=9)
    c.put(bm, 'water', 1.0, open_=True)
    return c, facing(x, 0.80, z, (x + 0.4, 20))


# ---- light

WARM = (1.0, 0.62, 0.30)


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
        if material.name in ('lamp', 'pane', 'water'):
            n.set(out, n.new('ShaderNodeBsdfTransparent').outputs[0])
            continue
        grey = {'bark': 0.12, 'moss': 0.14, 'iron': 0.12, 'stone': 0.28, 'timber': 0.18, 'shingle': 0.16, 'boards': 0.26, 'heart': 0.28}.get(material.name, 0.5)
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
        if obj.name == 'yard':
            # the world's own grass knows nothing of these lamps: their light is gone where the two meet
            at = np.empty(len(mesh.vertices) * 3, dtype=np.float32)
            mesh.vertices.foreach_get('co', at)
            at = at.reshape(-1, 3)
            t = np.clip((np.hypot(at[:, 0], at[:, 1]) - 8.2) / 2.2, 0, 1)
            lamps = lamps * np.where(at[:, 2] < 0.35, 1 - t * t * (3 - 2 * t), 1)
        total = sky + lamps
        # as roots: eight bits have to hold the dark corners too
        rows[:, :3] = np.sqrt(np.clip(rows[:, :3] * (total / 2)[:, None], 0, 1))
        rows[:, 3] = np.clip(sky / np.maximum(total, 1e-4), 0, 1)
        mesh.color_attributes['Shade'].data.foreach_set('color', rows.ravel())
        mesh.color_attributes.active_color = mesh.color_attributes['Shade']
        mesh.color_attributes.render_color_index = 0
    for obj in lights:
        bpy.data.objects.remove(obj)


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
    folder = f'{assets}/textures/shop'
    for material in bpy.data.materials:
        n = kit.Nodes(material)
        out = n.new('ShaderNodeOutputMaterial').inputs['Surface']
        emission = n.new('ShaderNodeEmission')
        n.set(out, emission.outputs[0])
        if material.name in ('lamp', 'pane'):
            emission.inputs[0].default_value = (1, 0.62, 0.22, 1) if material.name == 'lamp' else (0.95, 0.50, 0.14, 1)
            emission.inputs[1].default_value = 1.6 if material.name == 'lamp' else 0.9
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
    groups = {'stump': (stump, door, roof), 'room': (floor, beams, fittings, counter), 'yard': (yard,)}
    objects = []
    for name, makers in groups.items():
        c = Shop(seed=len(objects) + 1)
        for make in makers:
            make(c)
        obj = c.joined(name)
        objects.append(obj)
        print('LOOK', name, sum(len(p.vertices) - 2 for p in obj.data.polygons), [m.name for m in obj.data.materials], round(time.time() - began, 1))
    for name, (c, at) in movers().items():
        obj = c.joined(name)
        # the light is found where it stands
        obj.location = at
        objects.append(obj)
    c, at = water()
    obj = c.joined('water')
    obj.matrix_world = at
    objects.append(obj)
    # what stands towards the door faces it
    for obj in objects:
        obj.vertex_groups.clear()
        if obj.name == 'sign':
            obj.rotation_euler.z = math.pi
        if 'Own' in obj.data.attributes:
            obj.data.attributes.remove(obj.data.attributes['Own'])
    bpy.context.view_layer.update()
    lit(objects, quick)
    print('LOOK lit', round(time.time() - began, 1), 'lamps', [tuple(round(x, 2) for x in (-p.x, p.z, p.y)) + (w,) for p, _, w in LAMPS])
    if not quick:
        os.makedirs(f'{args[0]}/es/sources', exist_ok=True)
        kit.select(objects)
        path = f'{args[0]}/es/sources/shop.glb'
        bpy.ops.export_scene.gltf(
            filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
            export_animations=False, export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True,
            export_normals=True, export_tangents=False, export_vertex_color='ACTIVE')
        float_colours(path)
    if len(args) > 1:
        scene = bpy.context.scene
        camera = bpy.data.objects.new('camera', bpy.data.cameras.new('camera'))
        scene.collection.objects.link(camera)
        scene.camera = camera
        camera.data.clip_start = 0.05
        scene.view_settings.view_transform = 'Standard'
        views = {'front': (G(-8.5, 4.6, 17), G(0, 4.6, 0), 27, 1.0), 'dusk': (G(6.5, 2.2, 14.5), G(0.6, 4.0, 2), 24, 0.10), 'inside': (G(0.6, 2.2, 4.8), G(0, 1.9, -3), 17, 0.8),
                 'night': (G(-0.5, 2.0, 3.0), G(0, 1.7, -4), 18, 0.05), 'left': (G(2.6, 1.9, 1.6), G(-4.6, 1.6, 0.2), 20, 0.8), 'right': (G(-2.6, 1.9, 1.2), G(4.4, 1.7, -0.9), 20, 0.8),
                 'counter': (G(0.1, 1.95, -0.35), G(0, 1.55, -3.6), 20, 0.8), 'back': (G(8, 7.5, -15), G(0, 5.0, 0), 27, 1.0), 'roof': (G(9.5, 9.0, -5), G(2.5, 6.5, 0), 40, 1.0), 'up': (G(0, 1.7, 3.6), G(0, 5.2, -1.2), 15, 0.8)}
        only = args[3].split(',') if len(args) > 3 else views
        for name in only:
            at, to, lens, day = views[name]
            dressed(args[0], day)
            scene.world.node_tree.nodes['Background'].inputs[0].default_value = (0.35, 0.55, 0.85, 1) if day > 0.5 else (0.010, 0.016, 0.045, 1)
            scene.world.node_tree.nodes['Background'].inputs[1].default_value = 1.0
            scene.cycles.max_bounces = 0
            kit.shoot(f'{args[1]}/shop_{name}.png', at, to, lens, (1200, 720), 16)
    print('LOOK done', round(time.time() - began, 1))


main()
