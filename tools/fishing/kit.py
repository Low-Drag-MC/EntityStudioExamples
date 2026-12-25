"""What the Blender scripts of the sea in a bottle share: parts, shapes, baked materials, rigs, previews, export.

Blender 5.x, background. A model faces -Y with Z up and its left at +X, which the glTF export turns to face +Z.
"""
import json
import math
import os
import random
import struct
import zlib

import bpy
import bmesh
import numpy as np
from mathutils import Matrix, Quaternion, Vector
from mathutils import noise

FPS = 30


def fresh():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    prefs = bpy.context.preferences.addons['cycles'].preferences
    prefs.compute_device_type = 'OPTIX'
    prefs.get_devices()
    for device in prefs.devices:
        device.use = device.type == 'OPTIX'
    scene = bpy.context.scene
    scene.render.engine = 'CYCLES'
    scene.cycles.device = 'GPU'
    scene.render.fps = FPS
    # the machine has others to serve
    scene.render.threads_mode, scene.render.threads = 'FIXED', max(4, (os.cpu_count() or 8) // 2)
    return scene


# ---- parts: closed meshes, each of one material and one bone (or weighted by a function of the place)

class Parts:
    """Meshes gathered under a name, a material and what they hang from."""

    def __init__(self, seed=1):
        self.objects = []
        self.rng = random.Random(seed)

    def add(self, bm, material, bone, smooth=35, bevel=0.0, segments=1, at=None, name=None, mirror=False, open_=False):
        """open_: a sheet, whose faces keep the side they were made on."""
        own = bm.verts.layers.float_vector.get('Own')
        if own is None:
            own = bm.verts.layers.float_vector.new('Own')
            shift = Vector((self.rng.random(), self.rng.random(), self.rng.random())) * 7
            for v in bm.verts:
                v[own] = v.co + shift
        if at is not None:
            bmesh.ops.transform(bm, matrix=at, verts=bm.verts)
        if not open_:
            bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
            # a thin shell may have been taken for the inside of itself
            if all(e.is_manifold for e in bm.edges) and bm.calc_volume(signed=True) < 0:
                bmesh.ops.reverse_faces(bm, faces=bm.faces)
        copies = [(bm, bone)]
        if mirror:
            other = bm.copy()
            bmesh.ops.transform(other, matrix=Matrix.Scale(-1, 4, (1, 0, 0)), verts=other.verts)
            bmesh.ops.reverse_faces(other, faces=other.faces)
            copies.append((other, swap(bone)))
        for each, hung in copies:
            mesh = bpy.data.meshes.new(name or 'part')
            each.to_mesh(mesh)
            each.free()
            obj = bpy.data.objects.new(name or 'part', mesh)
            bpy.context.scene.collection.objects.link(obj)
            mesh.materials.append(slot(material))
            if bevel > 0:
                mod = obj.modifiers.new('bevel', 'BEVEL')
                mod.width, mod.segments, mod.limit_method = bevel, segments, 'ANGLE'
                mod.angle_limit = math.radians(32)
                mod.use_clamp_overlap = True
            apply(obj)
            shade(obj, smooth)
            weigh(obj, hung)
            self.objects.append(obj)
        return self

    def joined(self, name):
        select(self.objects)
        if len(self.objects) > 1:
            bpy.ops.object.join()
        obj = bpy.context.view_layer.objects.active
        obj.name = obj.data.name = name
        return obj


def swap(bone):
    if callable(bone):
        return lambda p: {swap(b): w for b, w in bone(Vector((-p.x, p.y, p.z))).items()}
    if isinstance(bone, dict):
        return {swap(b): w for b, w in bone.items()}
    for one, other in (('_L', '_R'), ('_R', '_L')):
        if one in bone:
            return bone.replace(one, other)
    return bone


def slot(name):
    return bpy.data.materials.get(name) or bpy.data.materials.new(name)


def select(objects):
    bpy.ops.object.select_all(action='DESELECT')
    for obj in objects:
        obj.select_set(True)
    bpy.context.view_layer.objects.active = objects[0]


def apply(obj):
    if not obj.modifiers:
        return
    deps = bpy.context.evaluated_depsgraph_get()
    mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(deps))
    old = obj.data
    obj.modifiers.clear()
    obj.data = mesh
    bpy.data.meshes.remove(old)


def shade(obj, angle):
    mesh = obj.data
    mesh.polygons.foreach_set('use_smooth', [True] * len(mesh.polygons))
    bm = bmesh.new()
    bm.from_mesh(mesh)
    limit = math.radians(angle)
    for edge in bm.edges:
        edge.smooth = len(edge.link_faces) == 2 and edge.calc_face_angle(0) < limit
    bm.to_mesh(mesh)
    bm.free()


def weigh(obj, bone):
    groups = {}

    def group(name):
        if name not in groups:
            groups[name] = obj.vertex_groups.new(name=name)
        return groups[name]

    if isinstance(bone, dict):
        total = sum(bone.values())
        for name, weight in bone.items():
            if weight > 1e-3:
                group(name).add(range(len(obj.data.vertices)), weight / total, 'REPLACE')
        return
    if not callable(bone):
        group(bone).add(range(len(obj.data.vertices)), 1.0, 'REPLACE')
        return
    for vertex in obj.data.vertices:
        shares = {b: w for b, w in bone(vertex.co).items() if w > 1e-3}
        total = sum(shares.values())
        for name, weight in shares.items():
            group(name).add([vertex.index], weight / total, 'REPLACE')


def between(low, high, z):
    """0 at low and under, 1 at high and over, eased."""
    t = min(1.0, max(0.0, (z - low) / (high - low)))
    return t * t * (3 - 2 * t)


def chain(names, heights):
    """Weights down a chain of bones by height: names[i] owns heights[i], blended to the next."""
    def of(p):
        z = p.z
        if z >= heights[0]:
            return {names[0]: 1.0}
        for i in range(len(names) - 1):
            if z >= heights[i + 1]:
                t = between(heights[i + 1], heights[i], z)
                return {names[i]: t, names[i + 1]: 1 - t}
        return {names[-1]: 1.0}
    return of


# ---- shapes

def place(loc=(0, 0, 0), rot=(0, 0, 0), scale=(1, 1, 1)):
    """rot in degrees: lean forward (X), lean left (Y), turn left (Z)."""
    turn = Matrix.Rotation(math.radians(rot[2]), 4, 'Z') @ Matrix.Rotation(math.radians(rot[1]), 4, 'Y') \
        @ Matrix.Rotation(math.radians(rot[0]), 4, 'X')
    if not hasattr(scale, '__len__'):
        scale = (scale,) * 3
    return Matrix.Translation(loc) @ turn @ Matrix.Diagonal((*scale, 1))


def toward(start, end, roll=0.0):
    """Takes +Z at the origin to run from start to end."""
    start, end = Vector(start), Vector(end)
    turn = (end - start).to_track_quat('Z', 'Y').to_matrix().to_4x4()
    return Matrix.Translation(start) @ turn @ Matrix.Rotation(math.radians(roll), 4, 'Z')


def rings(loops, close=False, caps=True):
    """A skin over loops of points, all of the same count."""
    bm = bmesh.new()
    rows = [[bm.verts.new(p) for p in loop] for loop in loops]
    n = len(rows[0])
    pairs = list(zip(rows, rows[1:])) + ([(rows[-1], rows[0])] if close else [])
    for low, high in pairs:
        for i in range(n):
            j = (i + 1) % n
            face = [low[i], low[j], high[j], high[i]]
            bm.faces.new(face)
    if caps and not close:
        bm.faces.new(list(reversed(rows[0])))
        bm.faces.new(rows[-1])
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-5)
    return bm


def oval(rx, ry, z=0.0, n=20, power=2.0, cx=0.0, cy=0.0, wave=None):
    """A superellipse: 2 is an ellipse, 4 nearly a box."""
    points = []
    for i in range(n):
        a = 2 * math.pi * i / n
        c, s = math.cos(a), math.sin(a)
        k = 1.0 if wave is None else wave(a)
        points.append(Vector((cx + k * rx * math.copysign(abs(c) ** (2 / power), c),
                              cy + k * ry * math.copysign(abs(s) ** (2 / power), s), z)))
    return points


def lathe(profile, n=18, power=2.0, squash=1.0, wave=None):
    """profile: (radius, height) from the foot up."""
    return rings([oval(max(r, 1e-4), max(r * squash, 1e-4), z, n, power, wave=wave) for r, z in profile])


def loft(sections, n=16, power=2.0, wave=None):
    """sections: (cx, cy, z, rx, ry) from the foot up."""
    return rings([oval(rx, ry, z, n, power, cx, cy, wave) for cx, cy, z, rx, ry in sections])


def soft(sections, n=24, steps=3, power=2.0):
    """A loft through sections with a smooth line between them."""
    q = [np.array(row, float) for row in sections]
    rows = []
    for i in range(len(q) - 1):
        a, b, c, d = q[max(i - 1, 0)], q[i], q[i + 1], q[min(i + 2, len(q) - 1)]
        for k in range(steps):
            t = k / steps
            row = 0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
            row[3:] = np.maximum(row[3:], 1e-3)
            rows.append(tuple(row))
    rows.append(tuple(q[-1]))
    return loft(rows, n, power)


def swept(line, n, steps=3):
    """A skin round a line that lies in the middle plane: (place, half its breadth, half its depth) along it."""
    q = [np.array([*p, a, b], float) for p, a, b in line]
    rows = []
    for i in range(len(q) - 1):
        a, b, c, d = q[max(i - 1, 0)], q[i], q[i + 1], q[min(i + 2, len(q) - 1)]
        for k in range(steps):
            t = k / steps
            rows.append(0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    rows.append(q[-1])
    loops = []
    for i, row in enumerate(rows):
        ahead = Vector(rows[min(i + 1, len(rows) - 1)][:3] - rows[max(i - 1, 0)][:3]).normalized()
        up = Vector((1, 0, 0)).cross(ahead).normalized()
        loops.append([Vector(row[:3]) + Vector((math.cos(t) * row[3], 0, 0)) + up * (math.sin(t) * row[4]) for t in [2 * math.pi * k / n for k in range(n)]])
    return rings(loops)


def box(x, y, z, taper=1.0, taper_y=None):
    """Centred in x and y, standing on z = 0; taper is the top's size as a share of the foot's."""
    ty = taper if taper_y is None else taper_y
    foot = [(-x / 2, -y / 2, 0), (x / 2, -y / 2, 0), (x / 2, y / 2, 0), (-x / 2, y / 2, 0)]
    head = [(px * taper, py * ty, z) for px, py, _ in foot]
    return rings([foot, head])


def ball(rx, ry=None, rz=None, n=14, m=8):
    ry, rz = ry or rx, rz or rx
    bm = bmesh.new()
    bmesh.ops.create_uvsphere(bm, u_segments=n, v_segments=m, radius=1.0)
    bmesh.ops.transform(bm, matrix=Matrix.Diagonal((rx, ry, rz, 1)), verts=bm.verts)
    return bm


def slab(outline, thick):
    """A flat outline in x and z, given a thickness along y about 0."""
    return rings([[(x, thick / 2, z) for x, z in outline], [(x, -thick / 2, z) for x, z in outline]])


def tube(points, radii, n=8, power=2.0, flat=1.0):
    """A skin along a path; flat squashes it across the path's side."""
    points = [Vector(p) for p in points]
    if not hasattr(radii, '__len__'):
        radii = [radii] * len(points)
    loops, side = [], None
    for i, p in enumerate(points):
        ahead = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        if side is None:
            side = ahead.orthogonal().normalized() if abs(ahead.x) > 0.9 else Vector((1, 0, 0))
        side = (side - ahead * side.dot(ahead)).normalized()
        up = ahead.cross(side)
        loops.append([p + side * q.x * radii[i] + up * q.y * radii[i] * flat for q in oval(1, 1, 0, n, power)])
    return rings(loops)


def ring_of(points, radius, n=8, flat=1.0):
    """A closed hoop through points that lie round their middle."""
    points = [Vector(p) for p in points]
    middle = sum(points, Vector()) / len(points)
    loops = []
    for i, p in enumerate(points):
        ahead = (points[(i + 1) % len(points)] - points[i - 1]).normalized()
        out = p - middle
        out = (out - ahead * out.dot(ahead)).normalized()
        up = ahead.cross(out)
        loops.append([p + out * q.x * radius * flat + up * q.y * radius for q in oval(1, 1, 0, n)])
    return rings(loops, close=True)


def shell(surface, us, vs, thick):
    """A curved plate: surface(u, v) gives a place, the plate is thickened inwards along its normal."""
    outer = [[Vector(surface(u, v)) for u in us] for v in vs]
    rows, cols = len(vs), len(us)

    def normal(r, c):
        du = outer[r][min(c + 1, cols - 1)] - outer[r][max(c - 1, 0)]
        dv = outer[min(r + 1, rows - 1)][c] - outer[max(r - 1, 0)][c]
        return du.cross(dv).normalized()

    bm = bmesh.new()
    top = [[bm.verts.new(outer[r][c]) for c in range(cols)] for r in range(rows)]
    low = [[bm.verts.new(outer[r][c] - normal(r, c) * thick) for c in range(cols)] for r in range(rows)]
    for r in range(rows - 1):
        for c in range(cols - 1):
            bm.faces.new([top[r][c], top[r][c + 1], top[r + 1][c + 1], top[r + 1][c]])
            bm.faces.new([low[r][c], low[r + 1][c], low[r + 1][c + 1], low[r][c + 1]])
    for r in range(rows - 1):
        bm.faces.new([top[r][0], top[r + 1][0], low[r + 1][0], low[r][0]])
        bm.faces.new([top[r][-1], low[r][-1], low[r + 1][-1], top[r + 1][-1]])
    for c in range(cols - 1):
        bm.faces.new([top[0][c], low[0][c], low[0][c + 1], top[0][c + 1]])
        bm.faces.new([top[-1][c], top[-1][c + 1], low[-1][c + 1], low[-1][c]])
    return bm


def bent(points, steps=5):
    """A smooth line through points in a plane, on both sides of its axes."""
    far = 10.0
    return [(x - far, y) for x, y in curved([(x + far, y) for x, y in points], steps)]


def curved(points, steps=5):
    """A smooth line through (radius, height) points; one given twice is a corner."""
    runs, run = [], [points[0]]
    for p in points[1:]:
        if p == run[-1]:
            runs.append(run)
            run = [p]
        else:
            run.append(p)
    runs.append(run)
    out = []
    for run in runs:
        q = [Vector((*p, 0)) for p in run]
        for i in range(len(q) - 1):
            a, b, c, d = q[max(i - 1, 0)], q[i], q[i + 1], q[min(i + 2, len(q) - 1)]
            for k in range(steps if len(q) > 2 else 1):
                t = k / (steps if len(q) > 2 else 1)
                p = 0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
                out.append((max(p.x, 1e-4), p.y))
        out.append((max(run[-1][0], 1e-4), run[-1][1]))
    kept = [out[0]]
    for p in out[1:]:
        if math.dist(p, kept[-1]) > 1e-5:
            kept.append(p)
    return kept


def spread(low, high, n):
    return [low + (high - low) * i / (n - 1) for i in range(n)]


# ---- flesh: one skin over many forms

def flesh(forms, voxel=0.02, smooth=6, faces=3000, cut=None, over=False):
    """One closed skin of even quads over closed meshes that overlap. cut(x, y) is a height: only what is under it is kept, or what
    is over it. Returns the mesh, and the points of the edge the cut made, in order."""
    made = []
    for bm in forms:
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        mesh = bpy.data.meshes.new('form')
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new('form', mesh)
        bpy.context.scene.collection.objects.link(obj)
        made.append(obj)
    select(made)
    if len(made) > 1:
        bpy.ops.object.join()
    obj = bpy.context.view_layer.objects.active
    mod = obj.modifiers.new('one', 'REMESH')
    mod.mode, mod.voxel_size, mod.adaptivity = 'VOXEL', voxel, 0.0
    mod = obj.modifiers.new('soft', 'SMOOTH')
    mod.factor, mod.iterations = 0.5, smooth
    apply(obj)
    if faces:
        select([obj])
        bpy.ops.object.quadriflow_remesh(target_faces=faces, use_mesh_symmetry=False, seed=1)
        obj = bpy.context.view_layer.objects.active
    bm = bmesh.new()
    bm.from_mesh(obj.data)
    old = obj.data
    bpy.data.objects.remove(obj)
    bpy.data.meshes.remove(old)
    edge = []
    if cut:
        for v in bm.verts:
            v.co.z -= cut(v.co.x, v.co.y)
        done = bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], dist=1e-5, plane_co=(0, 0, 0), plane_no=(0, 0, 1), clear_outer=not over,
                                      clear_inner=over)
        rim = [v for v in done['geom_cut'] if isinstance(v, bmesh.types.BMVert) and v.is_valid]
        for v in bm.verts:
            v.co.z += cut(v.co.x, v.co.y)
        start = rim[0]
        edge, here, seen = [start], start, {start}
        while True:
            ahead = next((e.other_vert(here) for e in here.link_edges if e.is_boundary and e.other_vert(here) not in seen), None)
            if ahead is None:
                break
            edge.append(ahead)
            seen.add(ahead)
            here = ahead
        edge = [v.co.copy() for v in edge]
    return bm, edge


def hollow(edge, depth, steps=(1.0, 0.96, 0.84, 0.62, 0.34, 0.0), middle=None):
    """What closes a cut: from its edge inwards and by depth away, as a bowl."""
    middle = middle or sum(edge, Vector()) / len(edge)
    loops = []
    for k in steps:
        deep = depth * (1 - k ** 3) if k < 1 else 0.0
        loops.append([middle + (p - middle) * max(k, 1e-3) + Vector((0, 0, deep)) for p in edge])
    bm = rings(loops, caps=False)
    up = depth < 0
    for face in bm.faces:
        if (face.normal.z > 0) != up:
            face.normal_flip()
    return bm


def moved(bm, matrix):
    bmesh.ops.transform(bm, matrix=matrix, verts=bm.verts)
    return bm


def put(bm, where, rot=(0, 0, 0), scale=(1, 1, 1)):
    return moved(bm, place(where, rot, scale))


def petal(parts, root, along, out, long, wide, material, bone, mine, lift=0.10, curl=0.0, point=0.55, cup=0.18, rows=4, cols=3):
    """One soft feather or leaf: from root it runs along, its outer side towards out."""
    root, along = Vector(root), Vector(along).normalized()
    out = Vector(out)
    out = (out - along * out.dot(along)).normalized()
    side = out.cross(along)
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    grid = []
    for r in range(rows + 1):
        t = r / rows
        half = wide / 2 * (math.sin(math.pi * min(1.0, t / point) / 2) ** 0.7 if t < point else math.sqrt(max(0.0, 1 - ((t - point) / (1 - point)) ** 2.4)))
        half = max(half, wide * (0.16 if r == 0 else 0.05))
        height = lift * long * t - curl * long * t * t
        row = []
        for c in range(cols):
            u = 2 * c / (cols - 1) - 1
            v = bm.verts.new(root + along * (long * t) + out * (height + cup * half * (1 - u * u)) + side * (u * half))
            v[own] = Vector((u, t, mine))
            row.append(v)
        grid.append(row)
    for r in range(rows):
        for c in range(cols - 1):
            bm.faces.new((grid[r][c], grid[r + 1][c], grid[r + 1][c + 1], grid[r][c + 1]))
    parts.add(bm, material, bone, smooth=180, open_=True)


def paint(bm, colour):
    """colour(place, normal) -> a linear colour, for a slot of the kind 'skin'."""
    layer = bm.verts.layers.float_color.new('Paint')
    bm.normal_update()
    for v in bm.verts:
        v[layer] = (*colour(v.co, v.normal), 1.0)
    return bm


def lerp(a, b, t):
    return tuple(x + (y - x) * t for x, y in zip(a, b))


def near(segments, soft=0.05):
    """Weights by how near a bone's own stretch of flesh is. segments: bone -> (start, end, radius)."""
    held = {b: (Vector(a), Vector(e), r) for b, (a, e, r) in segments.items()}

    def of(p):
        far = {}
        for bone, (a, e, r) in held.items():
            along = e - a
            t = min(1.0, max(0.0, (p - a).dot(along) / max(along.length_squared, 1e-9)))
            far[bone] = (p - (a + along * t)).length - r
        least = min(far.values())
        out = {b: math.exp(-(d - least) / soft) for b, d in far.items()}
        return {b: w for b, w in out.items() if w > 0.04}
    return of


# ---- materials, baked. A part's material is a slot's name; what it looks like is said here

LOOKS = {}


def dye(name, base, vein=None, edge=None, dirt=None, rough=0.6, metal=0.0, scale=1.0, kind='plain', glow=0.0, **more):
    """What a slot looks like. Colours are linear; vein, edge and dirt follow from the base when left out."""
    LOOKS[name] = dict(base=base, vein=vein or tuple(0.55 * v for v in base), edge=edge or tuple(min(1, 1.5 * v + 0.05) for v in base),
                       dirt=dirt or tuple(0.25 * v for v in base), rough=rough, metal=metal, scale=scale, kind=kind, glow=glow, **more)


class Nodes:
    def __init__(self, material):
        material.use_nodes = True
        self.tree = material.node_tree
        self.tree.nodes.clear()

    def new(self, kind, inputs=None, **props):
        node = self.tree.nodes.new(kind)
        for key, value in props.items():
            setattr(node, key, value)
        for key, value in (inputs or {}).items():
            self.set(node.inputs[key], value)
        return node

    def set(self, socket, value):
        if hasattr(value, 'links'):
            self.tree.links.new(value, socket)
        elif isinstance(value, (tuple, list)) and len(value) == 3 and socket.type == 'RGBA':
            socket.default_value = (*value, 1.0)
        else:
            socket.default_value = value

    def mix(self, factor, a, b, blend='MIX'):
        node = self.tree.nodes.new('ShaderNodeMix')
        node.data_type, node.blend_type, node.clamp_factor = 'RGBA', blend, True
        self.set(node.inputs['Factor'], factor)
        sockets = [s for s in node.inputs if s.type == 'RGBA']
        self.set(sockets[0], a)
        self.set(sockets[1], b)
        return next(s for s in node.outputs if s.type == 'RGBA')

    def math(self, op, a, b=0.0, clamp=False):
        node = self.tree.nodes.new('ShaderNodeMath')
        node.operation, node.use_clamp = op, clamp
        self.set(node.inputs[0], a)
        self.set(node.inputs[1], b)
        return node.outputs[0]

    def ramp(self, value, low, high):
        node = self.new('ShaderNodeMapRange', {'Value': value, 'From Min': low, 'From Max': high}, clamp=True,
                        interpolation_type='SMOOTHSTEP')
        return node.outputs['Result']

    def noise(self, at, scale, detail=6.0, rough=0.55, distortion=0.0):
        return self.new('ShaderNodeTexNoise', {'Vector': at, 'Scale': scale, 'Detail': detail, 'Roughness': rough,
                                               'Distortion': distortion}).outputs[0]


def look(material, what, size):
    """Fills a slot's node tree so that its output is one map of the look: base, rough, metal, ao, glow or normal."""
    n = Nodes(material)
    out = n.new('ShaderNodeOutputMaterial')
    c = LOOKS[material.name]
    kind = c['kind']

    def show(value):
        n.set(out.inputs['Surface'], n.new('ShaderNodeEmission', {'Color': value}).outputs[0])

    own = n.new('ShaderNodeAttribute', attribute_name='Own').outputs['Vector']
    at = n.new('ShaderNodeNewGeometry').outputs['Position']
    if what == 'normal':
        rounded = n.new('ShaderNodeBevel', {'Radius': c.get('round', 0.010) * size}, samples=8)
        rough = n.math('ADD', n.math('MULTIPLY', n.noise(at, 7.0 / size, 5), 0.7),
                       n.math('MULTIPLY', n.noise(at, 42.0 / size, 3), 0.3))
        strength = c.get('bump', 0.16)
        if kind == 'wood':
            rough = n.math('ADD', n.math('MULTIPLY', grain(n, own, c), 0.8), n.math('MULTIPLY', rough, 0.3))
        elif kind == 'plush':
            # the pile stands in tufts, and the nap runs one way or the other
            rough = n.math('ADD', n.math('MULTIPLY', n.noise(at, 30.0 / size * c['scale'], 3, 0.7), 0.7), n.math('MULTIPLY', n.noise(at, 80.0 / size * c['scale'], 2), 0.4))
        elif kind == 'felt':
            rough = n.math('ADD', n.math('MULTIPLY', n.noise(at, 60.0 / size, 3, 0.7, 1.5), 0.7), n.math('MULTIPLY', n.noise(at, 11.0 / size, 3), 0.4))
        elif kind == 'cloth':
            rough = n.math('ADD', n.math('MULTIPLY', weave(n, own, c), 0.6), n.math('MULTIPLY', rough, 0.6))
        elif kind == 'glow':
            strength = 0.0
        elif kind == 'sequins':
            rough = n.new('ShaderNodeSeparateColor', {'Color': n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['period'] / size}).outputs['Color']}).outputs[1]
        if c.get('relief'):
            rough = n.math('ADD', relief(n, own, c), n.math('MULTIPLY', rough, 0.12))
        bump = n.new('ShaderNodeBump', {'Strength': strength, 'Distance': 0.03 * size, 'Height': rough,
                                        'Normal': rounded.outputs[0]})
        n.set(out.inputs['Surface'], n.new('ShaderNodeBsdfDiffuse', {'Normal': bump.outputs[0]}).outputs[0])
        return
    if what == 'ao' and c.get('clear'):
        # what lies hidden in the pose it is built in is not dark when it comes out
        show((1.0, 1.0, 1.0))
        return
    if what == 'ao':
        ao = n.new('ShaderNodeAmbientOcclusion', {'Distance': c.get('shade', 0.35) * size}, samples=24)
        show(n.math('POWER', ao.outputs['AO'], 1.2))
        return
    if what == 'metal':
        show((c['metal'],) * 3)
        return
    if what == 'glow':
        show((c['glow'],) * 3)
        return
    if what == 'fuzz':
        show((c.get('fuzz', FUZZ.get(kind, 0.0)),) * 3)
        return
    if kind == 'glow':
        show(c['base'] if what == 'base' else (c['rough'],) * 3)
        return
    k = c['scale'] / size
    if c.get('painted'):
        c = dict(c)
        paint = n.new('ShaderNodeAttribute', attribute_name='Paint').outputs['Color']
        tinted = lambda by: n.mix(1.0, paint, tuple(by), 'MULTIPLY')
        c['base'], c['vein'], c['edge'], c['dirt'] = paint, tinted(c['vein']), n.mix(0.35, paint, (1.0, 1.0, 1.0)), tinted(c['dirt'])
    cloud = n.ramp(n.noise(at, 0.9 * k, 6, 0.6), 0.35, 0.7)
    grime = n.noise(at, 9.0 / size, 5)
    ao = 1.0 if c.get('clear') else n.new('ShaderNodeAmbientOcclusion', {'Distance': 0.16 * size}, samples=16).outputs['AO']
    cavity = n.math('SUBTRACT', 1.0, n.ramp(n.math('ADD', ao, n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.5)),
                                            0.30, 0.86), clamp=True)
    flat = n.new('ShaderNodeNewGeometry').outputs['Normal']
    round_ = n.new('ShaderNodeBevel', {'Radius': 0.018 * size}, samples=8).outputs[0]
    dot = n.new('ShaderNodeVectorMath', {0: flat, 1: round_}, operation='DOT_PRODUCT').outputs['Value']
    edge = n.math('SUBTRACT', 1.0, n.ramp(n.math('ADD', dot, n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.25)),
                                          0.80, 0.985), clamp=True)
    edge = n.math('MULTIPLY', edge, n.ramp(ao, 0.45, 0.8))
    if what == 'rough':
        value = n.math('ADD', c['rough'], n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.45), 0.30))
        value = n.math('ADD', value, n.math('MULTIPLY', cavity, 0.30))
        show(n.math('SUBTRACT', value, n.math('MULTIPLY', edge, 0.10), clamp=True))
        return
    base = n.mix(n.math('MULTIPLY', cloud, 0.45), c['base'], c['vein'] if kind == 'skin' or c.get('painted') else tuple(0.76 * v for v in c['base']))
    if kind == 'wood':
        g = grain(n, own, c)
        base = n.mix(n.math('MULTIPLY', n.ramp(g, 0.45, 0.80), 0.75), base, c['vein'])
        base = n.mix(n.math('MULTIPLY', n.ramp(g, 0.40, 0.15), 0.30), base, c['edge'])
    elif kind == 'cloth':
        base = n.mix(n.math('MULTIPLY', weave(n, own, c), 0.22), base, c['vein'])
    elif kind == 'stripes':
        z = n.new('ShaderNodeSeparateXYZ', {'Vector': own}).outputs[c.get('axis', 'Z')]
        wave = n.math('SINE', n.math('MULTIPLY', z, 2 * math.pi / c['period']))
        base = n.mix(n.ramp(wave, -0.12, 0.12), base, c['vein'])
    elif kind == 'spots':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': own, 'Scale': c['period']}).outputs['Distance']
        base = n.mix(n.ramp(cells, 0.30, 0.24), base, c['vein'])
    elif kind == 'skin':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c.get('spots', 9.0) / size, 'Randomness': 1.0})
        size_ = n.new('ShaderNodeSeparateColor', {'Color': cells.outputs['Color']}).outputs[0]
        near_ = n.math('ADD', cells.outputs['Distance'], n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.25))
        spot = n.math('MULTIPLY', n.ramp(near_, n.math('MULTIPLY', size_, 0.62), n.math('MULTIPLY', size_, 0.42)), n.ramp(size_, 0.45, 0.55))
        base = n.mix(n.math('MULTIPLY', spot, c.get('spotted', 0.0)), base, c['vein'])
    elif kind == 'sequins':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['period'] / size}).outputs['Color']
        one = n.new('ShaderNodeSeparateColor', {'Color': cells}).outputs[0]
        base = n.mix(n.ramp(one, 0.55, 0.95), n.mix(one, c['vein'], c['base']), c['edge'])
    elif kind == 'paper':
        image = bpy.data.images.load(f"{DRAWN['folder']}/{c['sheet']}.png", check_existing=True)
        base = n.new('ShaderNodeTexImage', {'Vector': own}, image=image, extension=c.get('beyond', 'EXTEND')).outputs['Color']
        if c.get('painted'):
            base = n.mix(1.0, base, paint, 'MULTIPLY')
    elif kind == 'plush':
        nap = n.ramp(n.noise(at, 2.4 / size, 3, 0.5, 1.6), 0.38, 0.62)
        tufts = n.ramp(n.math('ADD', n.math('MULTIPLY', n.noise(at, 30.0 * k, 3, 0.7), 0.7), n.math('MULTIPLY', n.noise(at, 80.0 * k, 2), 0.3)), 0.36, 0.64)
        shaded = lambda by: n.mix(1.0, c['base'], (by,) * 3, 'MULTIPLY')
        base = n.mix(tufts, n.mix(nap, shaded(0.58), shaded(0.72)), n.mix(nap, shaded(0.98), n.mix(0.10, c['base'], (1.0, 1.0, 1.0))))
    elif kind == 'felt':
        fibres = n.ramp(n.noise(at, 60.0 * k, 3, 0.7, 1.5), 0.35, 0.65)
        base = n.mix(n.math('MULTIPLY', fibres, 0.22), base, c['edge'])
    elif kind == 'plain':
        base = n.mix(n.math('MULTIPLY', n.ramp(n.noise(at, 4.0 * k, 4), 0.50, 0.75), 0.35), base, c['vein'])
    if c.get('relief'):
        base = n.mix(n.math('MULTIPLY', n.ramp(relief(n, own, c), 0.62, 0.10), c.get('sunk', 0.7)), base, c['dirt'])
    printed = kind == 'paper'
    base = n.mix(n.math('MULTIPLY', edge, c.get('wear', 0.0 if printed else 0.6)), base, c['edge'])
    base = n.mix(n.math('MULTIPLY', cavity, 0.25 if printed else 0.75), base, c['dirt'])
    show(base)


def grain(n, own, c):
    """Wood, its fibres along the part's own z."""
    s = c['scale']
    stretched = n.new('ShaderNodeVectorMath', {0: own, 1: (9.0 * s, 9.0 * s, 0.7 * s)}, operation='MULTIPLY').outputs['Vector']
    fine = n.new('ShaderNodeVectorMath', {0: own, 1: (55.0 * s, 55.0 * s, 2.2 * s)}, operation='MULTIPLY').outputs['Vector']
    return n.math('ADD', n.math('MULTIPLY', n.noise(stretched, 1.0, 5, 0.55, 1.2), 0.75), n.math('MULTIPLY', n.noise(fine, 1.0, 2), 0.25))


def relief(n, own, c):
    """Heights out of a picture that goes on at all sides."""
    image = bpy.data.images.load(f"{DRAWN['folder']}/{c['relief']}.png", check_existing=True)
    image.colorspace_settings.name = 'Non-Color'
    times = c.get('times', (1.0, 1.0))
    uv = n.new('ShaderNodeVectorMath', {0: own, 1: (times[0], times[1], 1.0)}, operation='MULTIPLY').outputs['Vector']
    return n.new('ShaderNodeSeparateColor', {'Color': n.new('ShaderNodeTexImage', {'Vector': uv}, image=image, extension='REPEAT').outputs['Color']}).outputs[0]


# where the drawings are: see drawn.py
DRAWN = {'folder': ''}


def weave(n, own, c):
    split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
    f = 2 * math.pi * 26 * c['scale']
    a = n.math('SINE', n.math('MULTIPLY', n.math('ADD', split.outputs['X'], split.outputs['Y']), f))
    b = n.math('SINE', n.math('MULTIPLY', split.outputs['Z'], f))
    return n.math('ADD', 0.5, n.math('MULTIPLY', n.math('MULTIPLY', a, b), 0.5))


def unwrap(obj, margin=0.004, angle=62, finer=None):
    """finer: materials that get so many times as much of the picture; then the sides are laid into each other's holes."""
    select([obj])
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(angle), island_margin=margin, area_weight=0.0,
                             correct_aspect=True, scale_to_bounds=False)
    bpy.ops.object.mode_set(mode='OBJECT')
    if finer:
        names = [s.material.name for s in obj.material_slots]
        uv = obj.data.uv_layers.active.data
        for polygon in obj.data.polygons:
            times = finer.get(names[polygon.material_index])
            if times:
                for i in polygon.loop_indices:
                    uv[i].uv = uv[i].uv * times
        bpy.ops.object.mode_set(mode='EDIT')
        bpy.ops.mesh.select_all(action='SELECT')
        bpy.ops.uv.select_all(action='SELECT')
        bpy.ops.uv.pack_islands(rotate=True, rotate_method='AXIS_ALIGNED', scale=True, margin_method='FRACTION', margin=margin, shape_method='CONCAVE')
        bpy.ops.object.mode_set(mode='OBJECT')


def bake(obj, what, res, size, samples=8):
    """One map as float RGB rows, foot first. size: how big the model is next to a man, for the wear's scale."""
    scene = bpy.context.scene
    image = bpy.data.images.new('bake', res, res, float_buffer=True, is_data=True)
    for material in {s.material for s in obj.material_slots}:
        look(material, what, size)
        node = material.node_tree.nodes.new('ShaderNodeTexImage')
        node.image = image
        material.node_tree.nodes.active = node
    select([obj])
    # the bevel and occlusion nodes have the card compile a kernel of its own first, minutes of it; the processor has none
    device, scene.cycles.device = scene.cycles.device, 'CPU'
    scene.cycles.samples = samples
    scene.cycles.use_denoising = False
    scene.render.bake.margin = max(4, res // 128)
    scene.render.bake.use_clear = True
    if what == 'normal':
        bpy.ops.object.bake(type='NORMAL', normal_space='TANGENT')
    else:
        bpy.ops.object.bake(type='EMIT')
    scene.cycles.device = device
    pixels = np.empty(res * res * 4, dtype=np.float32)
    image.pixels.foreach_get(pixels)
    bpy.data.images.remove(image)
    return pixels.reshape(res, res, 4)[:, :, :3]


def srgb(x):
    x = np.clip(x, 0, 1)
    return np.where(x <= 0.0031308, x * 12.92, 1.055 * np.power(x, 1 / 2.4) - 0.055)


def png(path, rows):
    """Bytes as they are, the first row at the top: Blender would weigh the colours by the alpha."""
    high, wide, deep = rows.shape
    rows = rows.reshape(high, wide * deep)
    # each row as what differs from the one above it: that packs better
    rows = np.concatenate([rows[:1], rows[1:] - rows[:-1]])
    raw = np.concatenate([np.full((high, 1), 2, np.uint8), rows], axis=1).tobytes()
    chunk = lambda kind, data: struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', wide, high, 8, {1: 0, 3: 2, 4: 6}[deep], 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 7)) + chunk(b'IEND', b''))


def keep(pixels, path, is_colour, alpha=None):
    """Rows from the foot up, as Blender has them."""
    rows = srgb(pixels) if is_colour else np.clip(pixels, 0, 1)
    if alpha is not None:
        rows = np.dstack([rows, np.clip(alpha, 0, 1)])
    png(path, (rows[::-1] * 255 + 0.5).astype(np.uint8))
    return path


FUZZ = {'plush': 1.0, 'felt': 0.55, 'cloth': 0.3}


def bake_all(obj, name, folder, res=1024, size=1.0, lean=None):
    """The maps of a model: a normal's x and y, and how much fuzz stands there; occlusion, roughness and metal in one; and its colour, whose
    alpha is 1 less its glow. lean: how fine the first is, if not as fine as the rest."""
    os.makedirs(folder, exist_ok=True)
    normal = bake(obj, 'normal', res, size, 16)
    normal[:, :, 2] = bake(obj, 'fuzz', res, size, 1)[:, :, 0]
    if lean:
        normal = normal.reshape(lean, res // lean, lean, res // lean, 3).mean(axis=(1, 3))
    maps = {'normal': keep(normal, f'{folder}/{name}_normal.png', False)}
    ao = bake(obj, 'ao', res, size, 24)
    rough = bake(obj, 'rough', res, size, 8)
    metal = bake(obj, 'metal', res, size, 1)
    # how rough a thing is nobody sees that finely
    orm = np.stack([ao[:, :, 0], rough[:, :, 0], metal[:, :, 0]], axis=2).reshape(res // 2, 2, res // 2, 2, 3).mean(axis=(1, 3))
    maps['orm'] = keep(orm, f'{folder}/{name}_orm.png', False)
    glow = bake(obj, 'glow', res, size, 1).max(axis=2) if any(LOOKS[s.material.name]['glow'] for s in obj.material_slots) else np.zeros((res, res))
    maps['base'] = keep(bake(obj, 'base', res, size, 8) * (0.45 + 0.55 * ao), f'{folder}/{name}.png', True, 1 - glow)
    return maps


def finished(name, maps, glow=3.0):
    """The material a game reads: the baked maps on a plain principled surface."""
    material = bpy.data.materials.new(name)
    n = Nodes(material)
    out = n.new('ShaderNodeOutputMaterial')
    bsdf = n.new('ShaderNodeBsdfPrincipled')
    n.set(out.inputs['Surface'], bsdf.outputs[0])

    def image(which, colour):
        node = n.new('ShaderNodeTexImage', image=bpy.data.images.load(maps[which], check_existing=False))
        node.image.colorspace_settings.name = 'sRGB' if colour else 'Non-Color'
        node.image.alpha_mode = 'CHANNEL_PACKED'
        return node.outputs['Color'] if which != 'base' else node.outputs

    base = image('base', True)
    n.set(bsdf.inputs['Base Color'], base['Color'])
    n.set(bsdf.inputs['Emission Color'], base['Color'])
    n.set(bsdf.inputs['Emission Strength'], n.math('MULTIPLY', n.math('SUBTRACT', 1.0, base['Alpha']), glow))
    split = n.new('ShaderNodeSeparateColor', {'Color': image('orm', False)})
    n.set(bsdf.inputs['Roughness'], split.outputs['Green'])
    n.set(bsdf.inputs['Metallic'], split.outputs['Blue'])
    packed = n.new('ShaderNodeSeparateColor', {'Color': image('normal', False)})
    x, y = (n.math('SUBTRACT', n.math('MULTIPLY', packed.outputs[i], 2.0), 1.0) for i in (0, 1))
    up = n.math('SQRT', n.math('MAXIMUM', n.math('SUBTRACT', 1.0, n.math('ADD', n.math('MULTIPLY', x, x), n.math('MULTIPLY', y, y))), 0.0))
    whole = n.new('ShaderNodeCombineColor', {'Red': packed.outputs[0], 'Green': packed.outputs[1], 'Blue': n.math('ADD', n.math('MULTIPLY', up, 0.5), 0.5)})
    n.set(bsdf.inputs['Normal'], n.new('ShaderNodeNormalMap', {'Color': whole.outputs[0]}).outputs[0])
    n.set(bsdf.inputs['Sheen Weight'], n.math('MULTIPLY', packed.outputs[2], 0.14))
    bsdf.inputs['Sheen Roughness'].default_value = 0.4
    return material


def dress(obj, material):
    obj.data.materials.clear()
    obj.data.materials.append(material)
    obj.data.polygons.foreach_set('material_index', [0] * len(obj.data.polygons))


# ---- rigs

def rig(name, bones):
    """bones: name -> (head, tail, parent or None), upright ones rolled so that their axes are the body's."""
    data = bpy.data.armatures.new(name)
    obj = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(obj)
    select([obj])
    bpy.ops.object.mode_set(mode='EDIT')
    for bone, (head, tail, parent) in bones.items():
        edit = data.edit_bones.new(bone)
        edit.head, edit.tail = Vector(head), Vector(tail)
        edit.align_roll(Vector((0, -1, 0)) if abs((edit.tail - edit.head).normalized().y) < 0.9 else Vector((0, 0, 1)))
        if parent:
            edit.parent = data.edit_bones[parent]
    bpy.ops.object.mode_set(mode='OBJECT')
    for bone in obj.pose.bones:
        bone.rotation_mode = 'QUATERNION'
    return obj


def bind(mesh, armature):
    mesh.parent = armature
    mod = mesh.modifiers.new('armature', 'ARMATURE')
    mod.object = armature


def rest_pose(armature):
    for bone in armature.pose.bones:
        bone.rotation_quaternion = Quaternion()
        bone.location = Vector()


# ---- previews and export

def studio(ground=True):
    scene = bpy.context.scene
    world = bpy.data.worlds.new('studio')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[0].default_value = (0.42, 0.50, 0.62, 1)
    world.node_tree.nodes['Background'].inputs[1].default_value = 0.65
    for name, at, power, size, colour in (('key', (-4, -6, 7), 900, 2.5, (1, 0.93, 0.82)),
                                          ('rim', (5, 5, 5), 700, 2.0, (0.7, 0.85, 1)),
                                          ('fill', (6, -5, 2), 160, 4.0, (1, 1, 1))):
        light = bpy.data.lights.new(name, 'AREA')
        light.energy, light.size, light.color = power, size, colour
        obj = bpy.data.objects.new(name, light)
        obj.location = at
        obj.rotation_euler = (Vector((0, 0, 1.2)) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
        scene.collection.objects.link(obj)
    if ground:
        bm = box(40, 40, 0.1)
        mesh = bpy.data.meshes.new('ground')
        bm.to_mesh(mesh)
        bm.free()
        obj = bpy.data.objects.new('ground', mesh)
        obj.location.z = -0.1
        material = bpy.data.materials.new('ground')
        material.use_nodes = True
        material.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0.16, 0.16, 0.18, 1)
        material.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = 0.6
        mesh.materials.append(material)
        scene.collection.objects.link(obj)
    camera = bpy.data.objects.new('camera', bpy.data.cameras.new('camera'))
    scene.collection.objects.link(camera)
    scene.camera = camera
    return camera


def shoot(path, at, target, lens=50, res=(480, 640), samples=32, fast=False):
    scene = bpy.context.scene
    camera = scene.camera
    camera.location = at
    camera.data.lens = lens
    camera.rotation_euler = (Vector(target) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    scene.render.engine = 'BLENDER_WORKBENCH' if fast else 'CYCLES'
    if fast:
        scene.display.shading.light = 'STUDIO'
        scene.display.shading.color_type = 'MATERIAL'
        scene.display.shading.show_cavity = True
        scene.display.shading.show_shadows = True
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.render.resolution_x, scene.render.resolution_y = res
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)


def export(path, objects):
    for obj in objects:
        if obj.type == 'ARMATURE':
            rest_pose(obj)
    select(objects)
    bpy.ops.export_scene.gltf(
        filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=False, export_skins=True, export_def_bones=False, export_leaf_bone=False,
        export_extras=False, export_materials='EXPORT', export_image_format='AUTO', export_texcoords=True,
        export_normals=True, export_tangents=False, export_unused_images=False,
        export_vertex_color='ACTIVE', export_all_vertex_colors=False, export_active_vertex_color_when_no_material=True)
    float_colours(path)


def float_colours(path):
    """The exporter writes corners' colours as short integers; the game's importer reads floats only. It takes them for
    light, and turns them into what a screen shows: here they are numbers, so they are turned the other way first."""
    with open(path, 'rb') as file:
        data = file.read()
    length = struct.unpack_from('<I', data, 12)[0]
    gltf = json.loads(data[20:20 + length])
    binary = data[28 + length:]
    parts = [binary[v.get('byteOffset', 0):v.get('byteOffset', 0) + v['byteLength']] for v in gltf['bufferViews']]
    done = set()
    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            # with colours of its own a mesh gets a white first layer from the exporter, and its own as the second
            at = primitive['attributes'].pop('COLOR_1', primitive['attributes'].get('COLOR_0'))
            if at is None:
                continue
            primitive['attributes']['COLOR_0'] = at
            if at in done:
                continue
            done.add(at)
            accessor = gltf['accessors'][at]
            assert accessor['componentType'] == 5123 and accessor['type'] == 'VEC4' and not accessor.get('byteOffset')
            old = np.frombuffer(parts[accessor['bufferView']], np.uint16)
            colours = (old.astype(np.float32) / 65535).reshape(-1, 4)
            shown = colours[:, :3]
            colours[:, :3] = np.where(shown <= 0.04045, shown / 12.92, ((shown + 0.055) / 1.055) ** 2.4)
            parts[accessor['bufferView']] = colours.tobytes()
            accessor['componentType'] = 5126
            accessor.pop('normalized', None)
    whole = b''
    for view, part in zip(gltf['bufferViews'], parts):
        view['byteOffset'], view['byteLength'] = len(whole), len(part)
        view.pop('byteStride', None)
        whole += part + bytes(-len(part) % 4)
    gltf['buffers'][0]['byteLength'] = len(whole)
    text = json.dumps(gltf, separators=(',', ':')).encode()
    text += b' ' * (-len(text) % 4)
    with open(path, 'wb') as file:
        file.write(struct.pack('<4sII', b'glTF', 2, 28 + len(text) + len(whole)))
        file.write(struct.pack('<I4s', len(text), b'JSON') + text + struct.pack('<I4s', len(whole), b'BIN\0') + whole)

