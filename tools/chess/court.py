"""blender ... court.py -- <assets folder> [<preview folder>]: the board and the court round it.

White stands at +y, the a-file on its left at +x; the import turns that to the game's +z and -x. Everything is dressed in
stone.py's pictures, laid on by the metre, two of them a picture, with the shade of corners kept in the vertices' colours.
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
TOP = 0.50
STEP = 0.25
FLOOR = 0.06
RIM = 9.30
STAIR = 10.40
REACH = 16.0
SIDES = {'ivory': 1, 'ember': -1}
rng = random.Random(3)
TINTS = {}


class Court(kit.Parts):
    """Parts whose materials are named by court, and that may be a shade lighter or darker than the next."""

    def put(self, bm, material, tint=1.0, **how):
        self.add(bm, material, 'root', **how)
        mesh = self.objects[-1].data
        colour = mesh.color_attributes.new('Shade', 'FLOAT_COLOR', 'POINT')
        colour.data.foreach_set('color', np.tile([tint, tint, tint, 1.0], len(mesh.vertices)).astype(np.float32))
        shift = mesh.attributes.new('Shift', 'FLOAT_VECTOR', 'POINT')
        shift.data.foreach_set('vector', np.tile([rng.random(), rng.random(), rng.random()], len(mesh.vertices)).astype(np.float32))
        return self


def cut(size_x, size_y, z0, z1, grid=0.0):
    """A block with its top in a grid, fine enough for the shade to fall on it."""
    if grid <= 0:
        return rings([[(-size_x / 2, -size_y / 2, z), (size_x / 2, -size_y / 2, z), (size_x / 2, size_y / 2, z), (-size_x / 2, size_y / 2, z)]
                      for z in (z0, z1)])
    bm = cut(size_x, size_y, z0, z1)
    long = [e for e in bm.edges if e.calc_length() > grid * 1.4]
    for axis, size in ((0, size_x), (1, size_y)):
        n = max(1, round(size / grid))
        for i in range(1, n):
            normal = Vector((1, 0, 0)) if axis == 0 else Vector((0, 1, 0))
            bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=normal * (-size / 2 + size * i / n), plane_no=normal)
    return bm


def tiles():
    c = Court()
    for f in range(8):
        for r in range(8):
            light = (f + r) % 2 == 1
            court, x, y = 'ivory' if light else 'ember', (3.5 - f) * SQUARE, (3.5 - r) * SQUARE
            tint = rng.uniform(0.90, 1.04)
            c.put(cut(1.955, 1.955, TOP - 0.10, TOP, 0.33), court + '_stone', tint, bevel=0.016, at=place((x, y, 0)))
            # an inlaid line, and a small rose at each corner of it
            half, wide = 0.80, 0.022
            for a in range(4):
                turn = place((x, y, 0)) @ Matrix.Rotation(math.pi / 2 * a, 4, 'Z')
                c.put(cut(2 * half - 0.16, wide, TOP - 0.01, TOP + 0.003), court + '_metal', at=turn @ place((0, half, 0)))
                rose = lathe([(0.052, TOP - 0.01), (0.048, TOP + 0.004), (0.020, TOP + 0.006)], 4)
                c.put(rose, court + '_metal', at=turn @ place((half, half, 0)))
    c.put(cut(16.2, 16.2, 0.05, TOP - 0.09), 'ember_stone2', 0.5)
    return c.joined('tiles')


def letters(c):
    """The files along both players' edges, the ranks along the others, each to be read from its own side."""
    font = bpy.data.fonts.load(os.path.join(bpy.utils.resource_path('LOCAL'), 'datafiles', 'fonts', 'Inter.woff2'))

    def sign(text, x, y, turn, court):
        curve = bpy.data.curves.new('sign', 'FONT')
        curve.body, curve.font, curve.size, curve.extrude = text, font, 0.62, 0.012
        curve.align_x, curve.align_y = 'CENTER', 'CENTER'
        obj = bpy.data.objects.new('sign', curve)
        bpy.context.scene.collection.objects.link(obj)
        bpy.context.view_layer.update()
        mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(bpy.context.evaluated_depsgraph_get()))
        bpy.data.objects.remove(obj)
        bm = bmesh.new()
        bm.from_mesh(mesh)
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=0.0005)
        c.put(bm, court + '_metal', at=place((x, y, TOP + 0.004), (0, 0, turn)))

    edge = 8.62
    for i in range(8):
        at = (3.5 - i) * SQUARE
        sign('ABCDEFGH'[i], at, edge, 180, 'ivory')
        sign('ABCDEFGH'[i], at, -edge, 0, 'ember')
        court = 'ivory' if i < 4 else 'ember'
        for side in (1, -1):
            sign(str(i + 1), side * edge, at, 180 if i < 4 else 0, court)


def rim():
    c = Court()
    letters(c)
    for court, s in SIDES.items():
        turn = Matrix.Rotation(0 if s > 0 else math.pi, 4, 'Z')
        # along the player's edge, and half of either side
        for size, at in (((2 * RIM, 1.27), (0, 8.665)), ((1.27, 8.03), (8.665, 4.015)), ((1.27, 8.03), (-8.665, 4.015))):
            c.put(cut(size[0], size[1], 0.03, TOP - 0.02, 0.5), court + '_stone2', 0.86, at=turn @ place((*at, 0)))
        lines = [((2 * 8.10, 0.07), (0, 8.085), 0.02), ((2 * RIM, 0.09), (0, RIM - 0.045), 0.03)]
        for x in (8.085, -8.085):
            lines.append(((0.07, 8.05), (x, 4.025), 0.02))
        for x in (RIM - 0.045, -RIM + 0.045):
            lines.append(((0.09, RIM), (x, RIM / 2), 0.03))
        for size, at, high in lines:
            c.put(cut(size[0], size[1], TOP - 0.06, TOP - 0.02 + high), court + '_metal', at=turn @ place((*at, 0)), bevel=0.008)
        # the stair
        for size, at in (((2 * STAIR, STAIR - RIM), (0, (RIM + STAIR) / 2)), ((STAIR - RIM, RIM), ((RIM + STAIR) / 2, RIM / 2)),
                         ((STAIR - RIM, RIM), (-(RIM + STAIR) / 2, RIM / 2))):
            c.put(cut(size[0], size[1], 0.02, STEP, 0.6), court + '_stone', 0.92, at=turn @ place((*at, 0)), bevel=0.02)
    return c.joined('rim')


def floor():
    """Rings of flagstones, one court's half against the other's, worn darker towards the edge."""
    c = Court()
    inner = STAIR
    bounds = [inner + 0.02, 11.9, 13.5, 14.9, REACH]
    for k, (a, b) in enumerate(zip(bounds, bounds[1:])):
        n = 40 + 4 * k
        for i in range(n):
            lo, hi = 2 * math.pi * (i + 0.5 * (k % 2)) / n, 2 * math.pi * (i + 1 + 0.5 * (k % 2)) / n
            middle = (lo + hi) / 2
            court = 'ivory' if math.sin(middle) > 0 else 'ember'
            gap = 0.018

            def reach(angle, r, k=k):
                # the first ring starts at the stair's square and is a circle by its outer edge
                square = inner / max(abs(math.cos(angle)), abs(math.sin(angle)))
                return square + 0.02 if r == bounds[0] else max(r, square + 0.03)
            steps = spread(lo + gap / a, hi - gap / a, 3)
            loop = [Vector((reach(t, a) * math.cos(t), reach(t, a) * math.sin(t), 0)) for t in steps]
            loop += [Vector((reach(t, b) * math.cos(t), reach(t, b) * math.sin(t), 0)) * (1 - gap / b) for t in reversed(steps)]
            wide = min((loop[-1 - j] - loop[j]).length for j in range(3))
            if wide < 0.12:
                continue
            high = FLOOR + rng.uniform(-0.012, 0.012)
            bm = rings([[p + Vector((0, 0, -0.10)) for p in loop], [p + Vector((0, 0, high)) for p in loop]])
            plain = rng.random() < 0.72
            c.put(bm, court + ('_stone2' if plain else '_stone'), rng.uniform(0.72, 0.98) * (1 - 0.10 * k), bevel=0.014)
    for court, s in SIDES.items():
        band = [((REACH + 0.10) * math.cos(a), (REACH + 0.10) * math.sin(a)) for a in spread(0, math.pi * s, 49)]
        c.put(tube([(x, y, 0.05) for x, y in band], 0.11, 6, 3.0), court + '_metal')
    c.put(lathe([(REACH + 0.05, -0.12), (REACH + 0.05, 0.02)], 64), 'ember_stone2', 0.35)
    return c.joined('floor')


def flutes(count, deep):
    return lambda a: 1 - deep * (0.5 + 0.5 * math.cos(count * a)) ** 2


def column(c, court, at, turn):
    """What stands round the court: a pillar with a lamp over it and its court's colours on it, facing the middle."""
    m = place((*at, 0), (0, 0, turn))
    put = lambda bm, material, tint=1.0, **how: c.put(bm, f'{court}_{material}', tint, at=m @ how.pop('at', Matrix()), **how)
    put(box(1.30, 1.30, 0.32), 'stone2', 0.8, bevel=0.03)
    put(box(1.08, 1.08, 0.24, 0.90), 'stone', at=place((0, 0, 0.32)), bevel=0.02)
    if court == 'ivory':
        put(lathe([(0.44, 0.56), (0.47, 0.60), (0.47, 0.68), (0.40, 0.74)], 28), 'metal')
        put(lathe([(0.375, 0.72), (0.380, 1.6), (0.365, 2.8), (0.330, 4.2)], 72, wave=flutes(12, 0.10)), 'stone', smooth=30)
        put(lathe([(0.33, 4.16), (0.40, 4.24), (0.40, 4.32), (0.34, 4.38)], 28), 'metal')
        put(lathe([(0.34, 4.36), (0.42, 4.55), (0.56, 4.70)], 28), 'stone')
        put(box(1.18, 1.18, 0.16), 'stone2', at=place((0, 0, 4.70)), bevel=0.02)
        for s in (-1, 1):
            curl = [(s * (0.46 + 0.15 * math.cos(t) * k), -0.56, 4.58 + 0.15 * math.sin(t) * k) for t, k in
                    ((math.pi / 2 - s * 0 + 5.2 * i / 14, 1 - 0.055 * i) for i in range(15))]
            put(tube(curl, 0.038, 6), 'metal')
        put(lathe([(0.20, 4.86), (0.26, 4.92), (0.12, 5.02), (0.10, 5.10)], 20), 'metal')
        lamp = [(0.004, 5.14), (0.20, 5.42), (0.004, 5.98)]
        put(lathe(lamp, 6), 'glow', smooth=5)
        for a in range(3):
            put(tube([(0.10, 0, 5.05), (0.34, 0, 5.30), (0.28, 0, 5.62), (0.10, 0, 5.80)], [0.03, 0.028, 0.02, 0.008], 6), 'metal',
                at=place((0, 0, 0), (0, 0, 120 * a + 30)))
    else:
        put(lathe([(0.52, 0.56), (0.46, 0.70), (0.42, 0.78)], 8), 'metal', smooth=10)
        for i in range(5):
            z0, z1 = 0.76 + 0.74 * i, 0.76 + 0.74 * (i + 1)
            r = 0.42 - 0.025 * i
            put(lathe([(r, z0), (r + 0.045, z0 + 0.10), (r - 0.02, z1 - 0.02)], 8), 'stone' if i % 2 == 0 else 'stone2',
                rng.uniform(0.85, 1.05), at=place((0, 0, 0), (0, 0, 11.25 * i)), smooth=10, bevel=0.012)
        put(lathe([(0.33, 4.44), (0.46, 4.54), (0.42, 4.66), (0.30, 4.70)], 8), 'metal', smooth=10)
        for i in range(6):
            a = math.pi / 3 * i
            out = Vector((math.cos(a), math.sin(a), 0))
            put(tube([out * 0.30 + Vector((0, 0, 4.56)), out * 0.52 + Vector((0, 0, 4.86)), out * 0.40 + Vector((0, 0, 5.34)), out * 0.24 + Vector((0, 0, 5.74))],
                     [0.10, 0.085, 0.05, 0.006], 4), 'stone', smooth=10)
        put(ball(0.23, n=10, m=7), 'glow', at=place((0, 0, 5.02)), smooth=5)
    # the banner on its bar, in front
    y = -0.62
    put(tube([(-0.62, y, 4.02), (0.62, y, 4.02)], 0.030, 8), 'metal')
    put(tube([(0, -0.30, 4.10), (0, y, 4.02)], 0.026, 6), 'metal')
    for s in (-1, 1):
        put(ball(0.055, n=10, m=6), 'metal', at=place((s * 0.64, y, 4.02)))

    def cloth(u, v):
        t = 1 - v
        low = 1.50 - 0.34 * (1 - abs(u)) if t >= 1 else 0
        z = 4.00 - t * (4.00 - (1.55 - 0.36 * (1 - abs(u))))
        return Vector((u * 0.52 * (1 - 0.05 * math.sin(t * math.pi)), y - 0.035 - 0.05 * math.sin(u * 5.2 + 0.6) * t - 0.10 * math.sin(t * 2.6) * t, z))
    put(kit.shell(cloth, spread(-1, 1, 11), spread(0, 1, 12), 0.018), 'cloth', smooth=60)
    for s in (-1, 1):
        put(tube([cloth(s * 0.98, v) + Vector((0, -0.012, 0)) for v in spread(0, 1, 12)], 0.016, 5), 'metal')
    put(tube([cloth(u, 0) for u in spread(-1, 1, 11)], 0.018, 5), 'metal')
    emblem(put, court, lambda x, z: cloth(x / 0.52, 1 - (4.00 - z) / 2.27) + Vector((0, -0.024, 0)))


def emblem(put, court, lay):
    """The court's sign on its banner: a sun for the ivory one, a flame for the ember one."""
    def flat(points, thick=0.014):
        front = [lay(x, z) + Vector((0, -thick, 0)) for x, z in points]
        back = [lay(x, z) + Vector((0, 0.004, 0)) for x, z in points]
        return rings([back, front])
    if court == 'ivory':
        ring = [(0.15 * math.cos(a), 3.05 + 0.15 * math.sin(a)) for a in [math.pi * i / 10 for i in range(20)]]
        put(flat(ring), 'metal', smooth=10)
        for i in range(12):
            a = math.pi * i / 6
            long = 0.36 if i % 2 == 0 else 0.27
            put(flat([(0.185 * math.cos(a - 0.12), 3.05 + 0.185 * math.sin(a - 0.12)), (long * math.cos(a), 3.05 + long * math.sin(a)),
                      (0.185 * math.cos(a + 0.12), 3.05 + 0.185 * math.sin(a + 0.12))]), 'metal', smooth=10)
    else:
        for s, tall, wide, lean in ((0, 0.62, 0.13, 0.0), (-1, 0.42, 0.10, -0.17), (1, 0.42, 0.10, 0.17)):
            put(flat([(lean * 0.6, 2.74), (lean * 0.6 + wide, 2.74 + tall * 0.30), (lean + wide * 0.45, 2.74 + tall * 0.66), (lean * 1.25, 2.74 + tall),
                      (lean - wide * 0.7, 2.74 + tall * 0.60), (lean * 0.6 - wide, 2.74 + tall * 0.28)]), 'metal', smooth=10)


def brazier(c, court, at):
    """On the rim's corners, low enough to look over."""
    m = place((*at, TOP - 0.02))
    put = lambda bm, material, tint=1.0, **how: c.put(bm, f'{court}_{material}', tint, at=m @ how.pop('at', Matrix()), **how)
    n = 20 if court == 'ivory' else 6
    smooth = 40 if court == 'ivory' else 10
    put(box(1.02, 1.02, 0.12), 'stone', bevel=0.02)
    put(lathe([(0.34, 0.12), (0.30, 0.20), (0.17, 0.30), (0.15, 0.62), (0.24, 0.74)], n), 'stone2', smooth=smooth)
    put(lathe([(0.175, 0.44), (0.20, 0.47), (0.20, 0.51), (0.175, 0.54)], n), 'metal', smooth=smooth)
    put(lathe([(0.20, 0.72), (0.44, 0.86), (0.54, 1.04), (0.57, 1.08), (0.50, 1.08), (0.42, 0.94), (0.05, 0.90)], n), 'metal', smooth=smooth)
    for i in range(9):
        a, r = 2.4 * i, 0.10 + 0.035 * i
        put(ball(0.11, 0.09, 0.08, 6, 4), 'glow' if i % 3 != 0 else 'stone2', at=place((r * math.cos(a), r * math.sin(a), 0.98), (20 * i, 15, 40 * i)), smooth=5)


def throne(c, court, turn):
    """The player's own seat at the end of the court, on three steps."""
    m = Matrix.Rotation(math.radians(turn), 4, 'Z') @ place((0, 13.4, FLOOR - 0.02))
    put = lambda bm, material, tint=1.0, **how: c.put(bm, f'{court}_{material}', tint, at=m @ how.pop('at', Matrix()), **how)
    for i, (wide, deep) in enumerate(((3.6, 3.0), (3.0, 2.5), (2.4, 2.0))):
        put(cut(wide, deep, 0.2 * i, 0.2 * (i + 1), 0.5), 'stone' if i % 2 == 0 else 'stone2', 0.95, bevel=0.018, at=place((0, 0.12 * i, 0)))
    z = 0.60
    put(box(1.24, 1.04, 0.52), 'stone2', at=place((0, 0.42, z)), bevel=0.02)
    put(box(1.02, 0.86, 0.09), 'cloth', at=place((0, 0.36, z + 0.52)), bevel=0.035, segments=3)
    back = [(-0.66, z), (0.66, z), (0.66, z + 2.0), (0.40, z + 2.55), (0, z + 2.75), (-0.40, z + 2.55), (-0.66, z + 2.0)]
    put(slab(back, 0.22), 'stone', at=place((0, 0.98, 0)), bevel=0.025)
    inner = [(-0.46, z + 0.62), (0.46, z + 0.62), (0.46, z + 1.86), (0.28, z + 2.24), (0, z + 2.40), (-0.28, z + 2.24), (-0.46, z + 1.86)]
    put(slab(inner, 0.10), 'cloth', at=place((0, 0.87, 0)), bevel=0.03, segments=2)
    trim = [Vector((x, 0.86, h)) for x, h in back[1:] + back[:1]]
    put(tube(trim, 0.035, 6), 'metal')
    for s in (-1, 1):
        put(box(0.24, 1.0, 0.20), 'stone', at=place((s * 0.62, 0.38, z + 0.84)), bevel=0.02)
        put(box(0.18, 0.22, 0.84), 'stone', at=place((s * 0.62, 0.02, z)), bevel=0.02)
        put(ball(0.13, n=14, m=8), 'metal', at=place((s * 0.62, -0.08, z + 1.06)))
        if court == 'ivory':
            put(lathe([(0.10, 0), (0.12, 0.05), (0.05, 0.14), (0.09, 0.22), (0.004, 0.42)], 14), 'metal', at=place((s * 0.66, 0.98, z + 2.02)))
        else:
            horn = [(s * 0.60, 0.98, z + 1.9), (s * 0.98, 0.98, z + 2.25), (s * 1.06, 0.96, z + 2.80), (s * 0.84, 0.92, z + 3.30)]
            put(tube(horn, [0.15, 0.13, 0.08, 0.006], 8), 'stone', smooth=40)
    if court == 'ivory':
        for i in range(13):
            a = math.pi * (i + 0.5) / 13
            r = 0.62 if i % 2 == 0 else 0.46
            way = Vector((math.cos(a), 0, math.sin(a)))
            put(tube([Vector((0, 1.0, z + 2.62)) + way * 0.2, Vector((0, 1.0, z + 2.62)) + way * r], [0.035, 0.006], 5), 'metal')
        put(ball(0.20, 0.12, 0.20, 18, 10), 'glow', at=place((0, 0.98, z + 2.64)))
    else:
        put(lathe([(0.004, -0.24), (0.17, 0), (0.004, 0.42)], 4), 'glow', at=place((0, 0.96, z + 2.80)), smooth=5)


def dressing():
    c = Court()
    for court, s in SIDES.items():
        for a in (24, 52, 128, 156):
            angle = math.radians(a * s)
            at = (14.2 * math.cos(angle), 14.2 * math.sin(angle))
            column(c, court, at, a * s - 90 + (0 if s > 0 else 0))
        for x in (8.665, -8.665):
            brazier(c, court, (x, s * 8.665))
        throne(c, court, 0 if s > 0 else 180)
    return c.joined('dressing')


def lay(obj):
    """The pictures by the metre along whichever way a face looks, each stone from a part of them of its own."""
    mesh = obj.data
    while mesh.uv_layers:
        mesh.uv_layers.remove(mesh.uv_layers[0])
    uv = mesh.uv_layers.new(name='uv')
    count = len(mesh.loops)
    normals, sizes = np.empty(len(mesh.polygons) * 3), np.empty(len(mesh.polygons), dtype=int)
    mesh.polygons.foreach_get('normal', normals)
    mesh.polygons.foreach_get('loop_total', sizes)
    axis = np.repeat(np.argmax(np.abs(normals.reshape(-1, 3)), axis=1), sizes)
    which, places = np.empty(count, dtype=int), np.empty(len(mesh.vertices) * 3)
    mesh.loops.foreach_get('vertex_index', which)
    mesh.vertices.foreach_get('co', places)
    shifts = np.empty(len(mesh.vertices) * 3, dtype=np.float32)
    mesh.attributes['Shift'].data.foreach_get('vector', shifts)
    p = (places.reshape(-1, 3) / SQUARE + shifts.reshape(-1, 3))[which]
    mesh.attributes.remove(mesh.attributes['Shift'])
    out = np.empty((count, 2))
    for a, (i, j) in enumerate(((1, 2), (0, 2), (0, 1))):
        out[axis == a] = p[axis == a][:, (i, j)]
    uv.data.foreach_set('uv', out.ravel())
    mesh.update()


def shaded(objects):
    """Multiplies each vertex's shade by how much of the sky it sees."""
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.device, scene.cycles.samples = 'CPU', 48
    scene.world = scene.world or bpy.data.worlds.new('sky')
    scene.world.light_settings.distance = 1.6
    for obj in objects:
        mesh = obj.data
        tints = np.empty(len(mesh.vertices) * 4, dtype=np.float32)
        mesh.color_attributes['Shade'].data.foreach_get('color', tints)
        seen = mesh.color_attributes.new('Seen', 'FLOAT_COLOR', 'POINT')
        mesh.color_attributes.active_color = seen
        kit.select([obj])
        bpy.ops.object.bake(type='AO', target='VERTEX_COLORS')
        ao = np.empty(len(mesh.vertices) * 4, dtype=np.float32)
        mesh.color_attributes['Seen'].data.foreach_get('color', ao)
        rows = tints.reshape(-1, 4)
        rows[:, :3] *= 0.30 + 0.70 * np.clip(ao.reshape(-1, 4)[:, :3], 0, 1) ** 1.1
        rows[:, 3] = 1
        mesh.color_attributes.remove(mesh.color_attributes['Seen'])
        mesh.color_attributes['Shade'].data.foreach_set('color', rows.ravel())
        mesh.color_attributes.active_color = mesh.color_attributes['Shade']
        mesh.color_attributes.render_color_index = 0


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


def dressed(assets):
    """For a preview: each slot with its pictures."""
    folder = f'{assets}/textures/court'
    for material in bpy.data.materials:
        court, _, what = material.name.partition('_')
        if court not in SIDES:
            continue
        n = kit.Nodes(material)
        bsdf = n.new('ShaderNodeBsdfPrincipled')
        n.set(n.new('ShaderNodeOutputMaterial').inputs['Surface'], bsdf.outputs[0])

        def image(name, colour):
            node = n.new('ShaderNodeTexImage', image=bpy.data.images.load(f'{folder}/{name}.png', check_existing=True))
            node.image.colorspace_settings.name = 'sRGB' if colour else 'Non-Color'
            return node.outputs['Color']
        if what == 'glow':
            n.set(bsdf.inputs['Emission Color'], image(court + '_glow', True))
            bsdf.inputs['Emission Strength'].default_value = 4
            continue
        shade = n.new('ShaderNodeVertexColor', layer_name='Shade').outputs['Color']
        n.set(bsdf.inputs['Base Color'], n.mix(1.0, image(f'{court}_{what}', True), shade, 'MULTIPLY'))
        split = n.new('ShaderNodeSeparateColor', {'Color': image(what + '_orm', False)})
        n.set(bsdf.inputs['Roughness'], split.outputs['Green'])
        n.set(bsdf.inputs['Metallic'], split.outputs['Blue'])
        n.set(bsdf.inputs['Normal'], n.new('ShaderNodeNormalMap', {'Color': image(what + '_normal', False)}).outputs[0])


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    began = time.time()
    kit.fresh()
    objects = [tiles(), rim(), floor(), dressing()]
    for obj in objects:
        obj.vertex_groups.clear()
        lay(obj)
        print('LOOK', obj.name, sum(len(p.vertices) - 2 for p in obj.data.polygons), [m.name for m in obj.data.materials])
    shaded(objects)
    print('LOOK shaded', round(time.time() - began, 1))
    os.makedirs(f'{args[0]}/es/sources', exist_ok=True)
    kit.select(objects)
    bpy.ops.export_scene.gltf(
        filepath=f'{args[0]}/es/sources/court.glb', export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=False, export_skins=False, export_materials='EXPORT', export_image_format='NONE', export_texcoords=True,
        export_normals=True, export_tangents=False, export_vertex_color='ACTIVE')
    float_colours(f'{args[0]}/es/sources/court.glb')
    if len(args) > 1:
        dressed(args[0])
        kit.studio(False)
        kit.shoot(f'{args[1]}/court_play.png', (0, 17, 13), (0, -1, 0), 28, (1500, 900), 48)
        kit.shoot(f'{args[1]}/court_low.png', (13, 11, 3.2), (-2, -2, 1.2), 24, (1500, 900), 48)
    print('LOOK done', round(time.time() - began, 1))


main()
