"""What the Blender scripts of the packing room share: parts, flesh, baked materials, rigs, clips, previews, export.

Blender 5.x, background. A model faces -Y with Z up and its left at +X, which the glTF export turns to face +Z.
"""
import math
import os
import random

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
            if LOOKS.get(material, {}).get('kind') == 'tartan':
                shift *= 0
            for v in bm.verts:
                v[own] = v.co + shift
        if at is not None:
            bmesh.ops.transform(bm, matrix=at, verts=bm.verts)
        if not open_:
            bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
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
    if bone.endswith('.L'):
        return bone[:-2] + '.R'
    if bone.endswith('.R'):
        return bone[:-2] + '.L'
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


def spun(profile, n=40, wave=None, sheet=(0.0, 1.0), turned=0.0, repeat=1, bend=None):
    """China from the wheel: (radius, height) from its mouth to its foot. What is painted round it lies along the profile, from
    sheet[0] to sheet[1] of the picture. bend(z) moves a ring aside, as (x, y)."""
    far = [0.0]
    for a, b in zip(profile, profile[1:]):
        far.append(far[-1] + math.dist(a, b))
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    rows = []
    for (r, z), d in zip(profile, far):
        row = []
        x, y = bend(z) if bend else (0.0, 0.0)
        for i in range(n):
            a = 2 * math.pi * i / n
            k = r * (wave(a, d / far[-1]) if wave else 1.0)
            v = bm.verts.new((x + k * math.cos(a), y + k * math.sin(a), z))
            b = a * repeat + math.radians(turned)
            v[own] = (math.cos(b), math.sin(b), sheet[0] + (sheet[1] - sheet[0]) * d / far[-1])
            row.append(v)
        rows.append(row)
    for low, high in zip(rows, rows[1:]):
        for i in range(n):
            bm.faces.new((low[i], low[(i + 1) % n], high[(i + 1) % n], high[i]))
    for row, (r, z) in ((rows[0], profile[0]), (rows[-1], profile[-1])):
        if r > 2e-4:
            bm.faces.new(row)
    bmesh.ops.remove_doubles(bm, verts=[v for row, (r, z) in zip(rows, profile) if r <= 2e-4 for v in row], dist=1e-3)
    return bm


def glazed(points, radii, n=14, sheet=(0.0, 1.0), flat=1.0):
    """China along a path, a spout or a handle, painted along it."""
    bm = tube(points, radii, n, flat=flat)
    own = bm.verts.layers.float_vector.new('Own')
    points = [Vector(p) for p in points]
    for i, v in enumerate(bm.verts):
        row, k = divmod(i, n)
        a = 2 * math.pi * k / n
        v[own] = (math.cos(a), math.sin(a), sheet[0] + (sheet[1] - sheet[0]) * min(row, len(points) - 1) / (len(points) - 1))
    return bm


def spread(low, high, n):
    return [low + (high - low) * i / (n - 1) for i in range(n)]


def round_plate(rx, ry, z0, z1, a0, a1, thick, bulge=0.0, n=14, m=6, power=2.0, lean=0.0):
    """A plate wrapped round the body from angle a0 to a1 (degrees, 0 its left, -90 its front) between two heights."""
    def surface(u, v):
        a = math.radians(u)
        t = (v - z0) / (z1 - z0)
        k = 1 + bulge * math.sin(math.pi * t) + lean * t
        c, s = math.cos(a), math.sin(a)
        return (k * rx * math.copysign(abs(c) ** (2 / power), c), k * ry * math.copysign(abs(s) ** (2 / power), s), v)
    return shell(surface, spread(a0, a1, n), spread(z0, z1, m), thick)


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


def hull(balls, grow=0.0):
    """Where the outside of upright ellipsoids round the z axis is: (angle, z) -> place. balls: (centre, radii)."""
    def of(a, z):
        best = Vector((0, 0, z))
        for (cx, cy, cz), (rx, ry, rz) in balls:
            k = 1 - ((z - cz) / rz) ** 2
            if k > 0:
                k = math.sqrt(k)
                p = Vector((cx + (rx * k + grow) * math.cos(a), cy + (ry * k + grow) * math.sin(a), z))
                if (p.x ** 2 + p.y ** 2) > (best.x ** 2 + best.y ** 2):
                    best = p
        return best
    return of


def slice_(bm, holes, keep_front=True):
    """Cuts prisms out of a closed mesh from the front. holes: outlines of (x, z)."""
    def made(b):
        mesh = bpy.data.meshes.new('cut')
        bmesh.ops.recalc_face_normals(b, faces=b.faces)
        b.to_mesh(mesh)
        b.free()
        obj = bpy.data.objects.new('cut', mesh)
        bpy.context.scene.collection.objects.link(obj)
        return obj
    whole = made(bm)
    for outline in holes:
        tool = made(rings([[(x, y, z) for x, z in outline] for y in (-3.0, -0.02)]))
        mod = whole.modifiers.new('cut', 'BOOLEAN')
        mod.operation, mod.solver, mod.object = 'DIFFERENCE', 'EXACT', tool
        apply(whole)
        bpy.data.objects.remove(tool)
    out = bmesh.new()
    out.from_mesh(whole.data)
    bpy.data.objects.remove(whole)
    return out


def apart(bm, test):
    """Takes the faces for which test(middle) holds out into a mesh of their own."""
    other = bm.copy()
    chosen = [test(f.calc_center_median()) for f in bm.faces]
    bmesh.ops.delete(bm, geom=[f for f, c in zip(bm.faces, chosen) if c], context='FACES')
    bmesh.ops.delete(other, geom=[f for f, c in zip(other.faces, chosen) if not c], context='FACES')
    return bm, other


def lathed(profile, at, n=18, **more):
    return moved(lathe(profile, n, **more), at)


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

    @classmethod
    def over(cls, material):
        """More nodes for a material that has some."""
        made = cls.__new__(cls)
        made.tree = material.node_tree
        return made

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
        elif kind == 'feather':
            rough = barbs(n, own)
        elif kind == 'fur':
            across, along, mine = feathered(n, own)
            rough = n.noise(n.new('ShaderNodeCombineXYZ', {'X': n.math('MULTIPLY', across, 5.0), 'Y': n.math('MULTIPLY', along, 0.9),
                                                           'Z': n.math('MULTIPLY', mine, 40.0)}).outputs[0], 2.0, 4, 0.7)
        elif kind == 'cloth':
            rough = n.math('ADD', n.math('MULTIPLY', weave(n, own, c), 0.6), n.math('MULTIPLY', rough, 0.6))
        elif kind in ('glow', 'eye'):
            strength = 0.0
        elif kind == 'china':
            gold = n.new('ShaderNodeSeparateColor', {'Color': painted(n, own, c, True)}).outputs[0]
            rough = n.math('ADD', n.math('MULTIPLY', gold, 0.55), n.math('MULTIPLY', n.noise(at, 11.0 / size, 2), 0.45))
        elif kind == 'sequins':
            rough = n.new('ShaderNodeSeparateColor', {'Color': n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['period'] / size}).outputs['Color']}).outputs[1]
        elif kind == 'skin' and c.get('scales'):
            rim = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['scales'] / size}, feature='DISTANCE_TO_EDGE').outputs['Distance']
            rough = n.math('ADD', n.math('MULTIPLY', n.ramp(rim, 0.0, 0.16), 0.85), n.math('MULTIPLY', rough, 0.2))
        elif kind == 'skin' and c.get('warts'):
            cells = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['warts'] / size}).outputs['Distance']
            rough = n.math('ADD', n.math('MULTIPLY', n.ramp(cells, 0.34, 0.10), 0.7), n.math('MULTIPLY', rough, 0.4))
        bump = n.new('ShaderNodeBump', {'Strength': strength, 'Distance': 0.03 * size, 'Height': rough,
                                        'Normal': rounded.outputs[0]})
        n.set(out.inputs['Surface'], n.new('ShaderNodeBsdfDiffuse', {'Normal': bump.outputs[0]}).outputs[0])
        return
    if what == 'cracks':
        show(cracks(n, c, size) if c.get('hits') else (0.0, 1.0, 0.0))
        return
    if what == 'ao' and c.get('clear'):
        # what lies hidden in the pose it is built in is not dark when it comes out
        show((1.0, 1.0, 1.0))
        return
    if what == 'ao':
        ao = n.new('ShaderNodeAmbientOcclusion', {'Distance': c.get('shade', 0.35) * size}, samples=24)
        show(n.math('POWER', ao.outputs['AO'], 1.2))
        return
    if kind == 'china' and what in ('metal', 'rough', 'glow'):
        gold = n.new('ShaderNodeSeparateColor', {'Color': painted(n, own, c, True)}).outputs[0]
        if what == 'glow':
            show((0.0, 0.0, 0.0))
        elif what == 'metal':
            show(n.math('MULTIPLY', gold, 0.95))
        else:
            show(n.math('ADD', n.math('ADD', c['rough'], n.math('MULTIPLY', gold, 0.20)), n.math('MULTIPLY', n.noise(at, 6.0 / size, 4), 0.06)))
        return
    if what == 'metal':
        show((c['metal'],) * 3)
        return
    if kind == 'eye':
        colour, burn = iris(n, own, c)
        show({'base': colour, 'glow': burn, 'rough': (c['rough'],) * 3}[what])
        return
    if what == 'glow':
        show(tuple(c['glow'] * v for v in c['base']))
        return
    if kind == 'glow':
        show(c['base'] if what == 'base' else (c['rough'],) * 3)
        return
    if kind == 'fur':
        across, along, mine = feathered(n, own)
        lines = n.noise(n.new('ShaderNodeCombineXYZ', {'X': n.math('MULTIPLY', across, 5.0), 'Y': n.math('MULTIPLY', along, 0.9),
                                                       'Z': n.math('MULTIPLY', mine, 40.0)}).outputs[0], 2.0, 4, 0.7)
        tone = n.mix(mine, tuple(0.70 * v for v in c['base']), tuple(1.25 * v for v in c['base']))
        hair = n.mix(n.math('MULTIPLY', n.ramp(lines, 0.42, 0.62), 0.6), tone, c['vein'])
        hair = n.mix(n.math('MULTIPLY', n.ramp(along, 0.35, 1.0), n.ramp(lines, 0.65, 0.35)), hair, c['edge'])
        hair = n.mix(n.ramp(along, 0.45, 0.0), hair, c['dirt'])
        show(hair if what == 'base' else (c['rough'],) * 3)
        return
    if kind == 'feather':
        show(plume(n, own, c) if what == 'base' else (c['rough'],) * 3)
        return
    k = c['scale'] / size
    if kind == 'skin':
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
    base = n.mix(n.math('MULTIPLY', cloud, 0.45), c['base'], c['vein'] if kind == 'skin' else tuple(0.76 * v for v in c['base']))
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
    elif kind == 'tartan':
        # round the part's own z and along it: broad dark bands, a thin light line between them
        split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
        round_it = n.math('MULTIPLY', n.math('ARCTAN2', split.outputs['Y'], split.outputs['X']), 6.0)
        along = n.math('MULTIPLY', split.outputs['Z'], 2 * math.pi / c['period'])
        for angle in (round_it, along):
            base = n.mix(n.math('MULTIPLY', n.ramp(n.math('SINE', angle), 0.15, 0.30), 0.62), base, c['vein'])
        for angle in (round_it, along):
            base = n.mix(n.math('MULTIPLY', n.ramp(n.math('SINE', angle), -0.965, -0.985), 0.8), base, c['edge'])
    elif kind == 'spots':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': own, 'Scale': c['period']}).outputs['Distance']
        base = n.mix(n.ramp(cells, 0.30, 0.24), base, c['vein'])
    elif kind == 'skin':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c.get('spots', 9.0) / size, 'Randomness': 1.0})
        size_ = n.new('ShaderNodeSeparateColor', {'Color': cells.outputs['Color']}).outputs[0]
        near_ = n.math('ADD', cells.outputs['Distance'], n.math('MULTIPLY', n.math('SUBTRACT', grime, 0.5), 0.25))
        spot = n.math('MULTIPLY', n.ramp(near_, n.math('MULTIPLY', size_, 0.62), n.math('MULTIPLY', size_, 0.42)), n.ramp(size_, 0.45, 0.55))
        base = n.mix(n.math('MULTIPLY', spot, c.get('spotted', 0.0)), base, c['vein'])
        if c.get('scales'):
            rim = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['scales'] / size}, feature='DISTANCE_TO_EDGE').outputs['Distance']
            base = n.mix(n.math('MULTIPLY', n.ramp(rim, 0.10, 0.01), 0.6), base, c['dirt'])
    elif kind == 'sequins':
        cells = n.new('ShaderNodeTexVoronoi', {'Vector': at, 'Scale': c['period'] / size}).outputs['Color']
        one = n.new('ShaderNodeSeparateColor', {'Color': cells}).outputs[0]
        base = n.mix(n.ramp(one, 0.55, 0.95), n.mix(one, c['vein'], c['base']), c['edge'])
    elif kind == 'china':
        base = painted(n, own, c)
    elif kind == 'paper':
        image = bpy.data.images.load(f"{CHINA['folder']}/{c['sheet']}.png", check_existing=True)
        base = n.new('ShaderNodeTexImage', {'Vector': own}, image=image, extension='EXTEND').outputs['Color']
    elif kind == 'plain':
        base = n.mix(n.math('MULTIPLY', n.ramp(n.noise(at, 4.0 * k, 4), 0.50, 0.75), 0.35), base, c['vein'])
    base = n.mix(n.math('MULTIPLY', edge, c.get('wear', 0.6)), base, c['edge'])
    if c.get('prints'):
        for ink, colour in printed(n, c, size):
            base = n.mix(ink, base, colour)
    base = n.mix(n.math('MULTIPLY', cavity, 0.75), base, c['dirt'])
    show(base)


def grain(n, own, c):
    """Wood, its fibres along the part's own z."""
    s = c['scale']
    stretched = n.new('ShaderNodeVectorMath', {0: own, 1: (9.0 * s, 9.0 * s, 0.7 * s)}, operation='MULTIPLY').outputs['Vector']
    fine = n.new('ShaderNodeVectorMath', {0: own, 1: (55.0 * s, 55.0 * s, 2.2 * s)}, operation='MULTIPLY').outputs['Vector']
    return n.math('ADD', n.math('MULTIPLY', n.noise(stretched, 1.0, 5, 0.55, 1.2), 0.75), n.math('MULTIPLY', n.noise(fine, 1.0, 2), 0.25))


CHINA = {'folder': ''}


def printed(n, c, size):
    """What is stamped on it, as ink by place: a list of dicts of image, at (the middle), right, up (blocks each way), and ink."""
    base = None
    at = n.new('ShaderNodeNewGeometry')
    for one in c['prints']:
        right, up = Vector(one['right']), Vector(one['up'])
        out = right.cross(up).normalized()
        off = n.new('ShaderNodeVectorMath', {0: at.outputs['Position'], 1: tuple(one['at'])}, operation='SUBTRACT').outputs['Vector']
        along = lambda axis: n.new('ShaderNodeVectorMath', {0: off, 1: tuple(axis / axis.length_squared)}, operation='DOT_PRODUCT').outputs['Value']
        u, v = n.math('ADD', along(right), 0.5), n.math('ADD', along(up), 0.5)
        near_ = n.math('LESS_THAN', n.math('ABSOLUTE', along(out)), one.get('deep', 0.05) * size)
        faces = n.math('GREATER_THAN', n.new('ShaderNodeVectorMath', {0: at.outputs['Normal'], 1: tuple(out)}, operation='DOT_PRODUCT').outputs['Value'], 0.6)
        image = bpy.data.images.load(f"{CHINA['folder']}/{one['image']}.png", check_existing=True)
        image.colorspace_settings.name = 'Non-Color'
        ink = n.new('ShaderNodeTexImage', {'Vector': n.new('ShaderNodeCombineXYZ', {'X': u, 'Y': v, 'Z': 0.0}).outputs[0]}, image=image, extension='CLIP').outputs['Color']
        ink = n.new('ShaderNodeSeparateColor', {'Color': ink}).outputs[0]
        yield n.math('MULTIPLY', n.math('MULTIPLY', ink, near_), n.math('MULTIPLY', faces, one.get('strong', 0.9))), one.get('ink', (0.02, 0.02, 0.025))


def cracks(n, c, size):
    """Where it is mended with gold, and when each crack came: they run out from where it was hit."""
    at = n.new('ShaderNodeNewGeometry').outputs['Position']
    bent = n.new('ShaderNodeVectorMath', {0: at, 1: n.new('ShaderNodeVectorMath', {0: n.new('ShaderNodeTexNoise', {'Vector': at, 'Scale': 3.4 / size, 'Detail': 4.0}).outputs['Color'], 1: (0.42 * size,) * 3},
                                                                       operation='MULTIPLY').outputs['Vector']}, operation='ADD').outputs['Vector']
    large = n.new('ShaderNodeTexVoronoi', {'Vector': bent, 'Scale': 1.5 / size}, feature='DISTANCE_TO_EDGE').outputs['Distance']
    small = n.new('ShaderNodeTexVoronoi', {'Vector': bent, 'Scale': 3.6 / size}, feature='DISTANCE_TO_EDGE').outputs['Distance']
    when = 1.0
    for i, (place_, far) in enumerate(c['hits']):
        away = n.new('ShaderNodeVectorMath', {0: at, 1: tuple(place_)}, operation='DISTANCE').outputs['Value']
        mine = n.math('DIVIDE', n.math('ADD', i, n.math('MINIMUM', n.math('DIVIDE', away, far), 0.999)), len(c['hits']))
        mine = n.math('ADD', mine, n.math('GREATER_THAN', away, far))
        when = n.math('MINIMUM', when, mine)
    # the small ones only near a blow
    fresh_ = n.math('FRACT', n.math('MULTIPLY', when, len(c['hits'])))
    line = n.math('MAXIMUM', n.ramp(large, 0.030, 0.010), n.math('MULTIPLY', n.ramp(small, 0.045, 0.018), n.ramp(fresh_, 0.42, 0.30)))
    return n.new('ShaderNodeCombineColor', {'Red': line, 'Green': when, 'Blue': 0.0}).outputs[0]


def painted(n, own, c, gold=False):
    """What was painted round a piece from the wheel: own is the way round it as a point on a circle, and how far down."""
    split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
    round_it = n.math('DIVIDE', n.math('ARCTAN2', split.outputs['Y'], split.outputs['X']), 2 * math.pi)
    at = n.new('ShaderNodeCombineXYZ', {'X': n.math('FRACT', round_it), 'Y': n.math('SUBTRACT', 1.0, n.math('MULTIPLY', n.math('ADD', split.outputs['Z'], 0.0, True), 0.998)), 'Z': 0.0})
    image = bpy.data.images.load(f"{CHINA['folder']}/{c['sheet']}{'_gold' if gold else ''}.png", check_existing=True)
    image.colorspace_settings.name = 'Non-Color' if gold else 'sRGB'
    return n.new('ShaderNodeTexImage', {'Vector': at.outputs[0]}, image=image, extension='EXTEND').outputs['Color']


def weave(n, own, c):
    split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
    f = 2 * math.pi * 26 * c['scale']
    a = n.math('SINE', n.math('MULTIPLY', n.math('ADD', split.outputs['X'], split.outputs['Y']), f))
    b = n.math('SINE', n.math('MULTIPLY', split.outputs['Z'], f))
    return n.math('ADD', 0.5, n.math('MULTIPLY', n.math('MULTIPLY', a, b), 0.5))


def feathered(n, own):
    """A feather's own place: -1 to 1 across, 0 to 1 along, and a number of its own."""
    split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
    return split.outputs['X'], split.outputs['Y'], split.outputs['Z']


def barbs(n, own):
    across, along, mine = feathered(n, own)
    side = n.math('ABSOLUTE', across)
    line = n.math('SINE', n.math('MULTIPLY', n.math('SUBTRACT', along, n.math('MULTIPLY', side, 0.30)), 95.0))
    shaft = n.ramp(side, 0.14, 0.02)
    return n.math('ADD', n.math('MULTIPLY', n.math('ADD', n.math('MULTIPLY', line, 0.5), 0.5), 0.35), n.math('MULTIPLY', shaft, 0.65))


def plume(n, own, c):
    """base to tip: dirt at the hidden root, base, edge at the rim of the tip; vein as a shaft streak and as bars."""
    across, along, mine = feathered(n, own)
    side = n.math('ABSOLUTE', across)
    wild = n.noise(own, 6.0, 3)
    tone = n.mix(mine, tuple(0.72 * v for v in c['base']), tuple(1.22 * v for v in c['base']))
    base = n.mix(n.ramp(along, 0.42, 0.05), tone, c['dirt'])
    bars = c.get('bars', 0.0)
    if bars:
        wave = n.math('SINE', n.math('ADD', n.math('MULTIPLY', n.math('SUBTRACT', along, n.math('MULTIPLY', side, 0.16)), bars * 2 * math.pi),
                                     n.math('MULTIPLY', wild, 3.0)))
        base = n.mix(n.math('MULTIPLY', n.ramp(wave, 0.05, 0.55), c.get('barred', 0.8)), base, c['vein'])
    streak = c.get('streak', 0.0)
    if streak:
        width = n.math('MULTIPLY', n.math('SUBTRACT', 1.0, n.math('MULTIPLY', along, 0.5)), streak)
        inside = n.ramp(n.math('SUBTRACT', side, width), 0.12, -0.05)
        base = n.mix(n.math('MULTIPLY', inside, n.ramp(along, 0.98, 0.80)), base, c['vein'])
    rim = n.math('MAXIMUM', n.ramp(along, 0.82, 0.97), n.ramp(side, 0.74, 0.98))
    base = n.mix(n.math('MULTIPLY', rim, c.get('rim', 0.6)), base, c['edge'])
    shaft = n.math('MULTIPLY', n.ramp(side, 0.10, 0.02), 0.35)
    line = n.math('SINE', n.math('MULTIPLY', n.math('SUBTRACT', along, n.math('MULTIPLY', side, 0.30)), 95.0))
    base = n.mix(n.math('MULTIPLY', n.ramp(line, -0.2, 1.0), 0.16), base, c['dirt'])
    return n.mix(shaft, base, c['edge'])


def iris(n, own, c):
    """An eye looking along the part's own -y: rays of the iris, dark at the rim. Its pupil is a part of its own."""
    split = n.new('ShaderNodeSeparateXYZ', {'Vector': own})
    x, z = split.outputs['X'], split.outputs['Z']
    far = n.math('SQRT', n.math('ADD', n.math('MULTIPLY', x, x), n.math('MULTIPLY', z, z)))
    angle = n.math('ARCTAN2', z, x)
    rays = n.noise(n.new('ShaderNodeCombineXYZ', {'X': n.math('MULTIPLY', angle, 5.0), 'Y': n.math('MULTIPLY', far, 2.0), 'Z': 0.0}).outputs[0],
                   3.0, 4, 0.7)
    base = n.mix(n.ramp(far, 0.25, 0.80), c['edge'], c['base'])
    base = n.mix(n.math('MULTIPLY', n.ramp(rays, 0.45, 0.70), 0.6), base, c['vein'])
    front = n.ramp(split.outputs['Y'], 0.15, 0.0)
    ring = n.math('MAXIMUM', n.ramp(far, 0.84, 0.93), n.math('SUBTRACT', 1.0, front))
    base = n.mix(ring, base, c['dirt'])
    lit = n.math('MULTIPLY', n.math('SUBTRACT', 1.0, ring), c['glow'])
    return base, n.mix(lit, (0.0, 0.0, 0.0), base)


def unwrap(obj, margin=0.004, angle=62):
    select([obj])
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(angle), island_margin=margin, area_weight=0.0,
                             correct_aspect=True, scale_to_bounds=False)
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


def keep(pixels, path, is_colour):
    res = pixels.shape[0]
    image = bpy.data.images.new(os.path.basename(path)[:-4], res, res, is_data=not is_colour)
    rows = srgb(pixels) if is_colour else np.clip(pixels, 0, 1)
    full = np.ones((res, res, 4), dtype=np.float32)
    full[:, :, :3] = rows
    image.pixels.foreach_set(full.ravel())
    image.filepath_raw = path
    image.file_format = 'PNG'
    image.save()
    return image


def bake_all(obj, name, folder, res=1024, size=1.0, glow=True):
    """The maps of a model: base, normal, glow, and occlusion, roughness and metal packed in one."""
    os.makedirs(folder, exist_ok=True)
    maps = {'normal': keep(bake(obj, 'normal', res, size, 16), f'{folder}/{name}_normal.png', False)}
    ao = bake(obj, 'ao', res, size, 24)
    rough = bake(obj, 'rough', res, size, 8)
    metal = bake(obj, 'metal', res, size, 1)
    maps['orm'] = keep(np.stack([ao[:, :, 0], rough[:, :, 0], metal[:, :, 0]], axis=2), f'{folder}/{name}_orm.png', False)
    maps['base'] = keep(bake(obj, 'base', res, size, 8) * (0.45 + 0.55 * ao), f'{folder}/{name}.png', True)
    if glow:
        maps['glow'] = keep(bake(obj, 'glow', res // 2, size, 1), f'{folder}/{name}_glow.png', True)
    return maps


def finished(name, maps, glow=3.0):
    """The material a game reads: the baked maps on a plain principled surface."""
    material = bpy.data.materials.new(name)
    n = Nodes(material)
    out = n.new('ShaderNodeOutputMaterial')
    bsdf = n.new('ShaderNodeBsdfPrincipled')
    n.set(out.inputs['Surface'], bsdf.outputs[0])

    def image(which, colour):
        node = n.new('ShaderNodeTexImage', image=maps[which])
        node.image.colorspace_settings.name = 'sRGB' if colour else 'Non-Color'
        return node.outputs['Color']

    n.set(bsdf.inputs['Base Color'], image('base', True))
    split = n.new('ShaderNodeSeparateColor', {'Color': image('orm', False)})
    n.set(bsdf.inputs['Roughness'], split.outputs['Green'])
    n.set(bsdf.inputs['Metallic'], split.outputs['Blue'])
    n.set(bsdf.inputs['Normal'], n.new('ShaderNodeNormalMap', {'Color': image('normal', False)}).outputs[0])
    if 'glow' in maps:
        n.set(bsdf.inputs['Emission Color'], image('glow', True))
        bsdf.inputs['Emission Strength'].default_value = glow
    return material


def dress(obj, material):
    obj.data.materials.clear()
    obj.data.materials.append(material)
    obj.data.polygons.foreach_set('material_index', [0] * len(obj.data.polygons))


# ---- rigs and clips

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


def euler(lean, turn=0.0, roll=0.0):
    """A turn in the body's own axes, degrees: lean forward, then roll to the left, then turn to the left."""
    return Quaternion((0, 0, 1), math.radians(turn)) @ Quaternion((0, 1, 0), math.radians(roll)) \
        @ Quaternion((1, 0, 0), math.radians(lean))


def hermite(times, values, t):
    """A curve through keys that never overshoots them: it rests where the keys turn back."""
    times = np.asarray(times, float)
    values = np.asarray(values, float)
    if len(times) == 1 or t <= times[0]:
        return values[0]
    if t >= times[-1]:
        return values[-1]
    i = int(np.searchsorted(times, t, side='right') - 1)
    h = np.diff(times)
    d = np.diff(values, axis=0) / h[:, None]

    def slope(k):
        if k == 0 or k == len(times) - 1:
            return np.zeros(values.shape[1])
        a, b = d[k - 1], d[k]
        w1, w2 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
        with np.errstate(divide='ignore', invalid='ignore'):
            m = (w1 + w2) / (w1 / a + w2 / b)
        return np.where(a * b > 0, m, 0.0)

    s = (t - times[i]) / h[i]
    m0, m1 = slope(i) * h[i], slope(i + 1) * h[i]
    return ((2 * s ** 3 - 3 * s ** 2 + 1) * values[i] + (s ** 3 - 2 * s ** 2 + s) * m0
            + (-2 * s ** 3 + 3 * s ** 2) * values[i + 1] + (s ** 3 - s ** 2) * m1)


class Track:
    """Keys of one control. Turns are kept as quaternions on one side, so a curve through them is a turn."""

    def __init__(self, turning):
        self.turning, self.times, self.values = turning, [], []

    def key(self, t, value):
        if self.turning:
            q = value if isinstance(value, Quaternion) else euler(*value)
            if self.values and Quaternion(self.values[-1]).dot(q) < 0:
                q = -q
            value = tuple(q)
        self.times.append(t)
        self.values.append(tuple(value))

    def at(self, t):
        v = hermite(self.times, self.values, t)
        return Quaternion(v).normalized() if self.turning else Vector(v)


class Clip:
    """Keyed controls of a body, by time in seconds. A control not keyed keeps the stance's value."""

    def __init__(self, name, seconds, loop=False):
        self.name, self.seconds, self.loop = name, seconds, loop
        self.tracks = {}
        self.layers = []

    def key(self, t, **controls):
        for control, value in controls.items():
            turning = control.endswith('_r')
            if control not in self.tracks:
                self.tracks[control] = Track(turning)
            self.tracks[control].key(t, value)
        return self

    def layer(self, function):
        """function(t, controls) changes the controls in place after the keys have been read."""
        self.layers.append(function)
        return self

    def at(self, t, stance):
        controls = {k: (v.copy() if hasattr(v, 'copy') else v) for k, v in stance.items()}
        for control, track in self.tracks.items():
            controls[control] = track.at(t)
        for function in self.layers:
            function(t, controls)
        return controls


def solve_limb(top, target, upper, lower, pole):
    """Where a limb's middle joint goes, bent towards pole. The target is brought in reach."""
    reach = target - top
    distance = max(1e-4, min(reach.length, (upper + lower) * 0.9995))
    ahead = reach.normalized()
    target = top + ahead * distance
    along = (upper ** 2 - lower ** 2 + distance ** 2) / (2 * distance)
    out = math.sqrt(max(0.0, upper ** 2 - along ** 2))
    side = pole - top
    side = side - ahead * side.dot(ahead)
    side = side.normalized() if side.length > 1e-5 else ahead.orthogonal().normalized()
    return top + ahead * along + side * out, target


def aim(rest_dir, rest_up, new_dir, new_up):
    """The turn that takes one pair of axes to another."""
    def frame(d, u):
        d = d.normalized()
        s = d.cross(u)
        s = s.normalized() if s.length > 1e-5 else d.orthogonal().normalized()
        return Matrix((d, s, s.cross(d))).transposed()
    return (frame(new_dir, new_up) @ frame(rest_dir, rest_up).transposed()).to_quaternion()


class Swing:
    """A bone that lags behind what it hangs from: a point on a spring, stepped along with the clip."""

    def __init__(self, bone, stiff=90.0, damp=9.0, gravity=0.0, limit=50.0):
        self.bone, self.stiff, self.damp, self.gravity, self.limit = bone, stiff, damp, gravity, limit


def write_clip(armature, clip, pose_of, swings=()):
    """Samples a clip at every frame and writes it as an action on a track of its own.

    pose_of(controls) gives the bones' turns from rest in the body's axes and the places they are moved by:
    {bone: (Quaternion, Vector or None)}; a bone left out follows its parent.
    """
    frames = int(round(clip.seconds * FPS))
    bones = [b for b in armature.data.bones]
    rest = {b.name: b.matrix_local.copy() for b in bones}
    rest_turn = {b.name: rest[b.name].to_quaternion() for b in bones}
    basis_turn = {b.name: np.empty((frames + 1, 4)) for b in bones}
    basis_place = {b.name: np.empty((frames + 1, 3)) for b in bones}
    state = {}
    warm = frames if clip.loop else 0
    for step in range(-warm, frames + 1):
        frame = step % frames if clip.loop and frames else max(step, 0)
        pose = pose_of(frame / FPS)
        turns, places = {}, {}
        for bone in bones:
            name, parent = bone.name, bone.parent
            own, moved = pose.get(name, (Quaternion(), None))
            up = turns[parent.name] if parent else Quaternion()
            origin = rest[name].translation
            if parent:
                here = places[parent.name] + up @ (origin - rest[parent.name].translation)
            else:
                here = origin.copy()
            if moved is not None:
                here = here + up @ moved
            turn = up @ own
            swing = next((s for s in swings if s.bone == name), None)
            if swing is not None:
                reach = Vector(bone.tail_local) - origin
                want = here + turn @ reach
                point, speed = state.get(name, (want.copy(), Vector()))
                for _ in range(4):
                    dt = 1 / FPS / 4
                    pull = (want - point) * swing.stiff - speed * swing.damp + Vector((0, 0, -swing.gravity))
                    speed = speed + pull * dt
                    point = point + speed * dt
                way = point - here
                bend = (turn @ reach).rotation_difference(way)
                if math.degrees(bend.angle) > swing.limit:
                    bend = Quaternion(bend.axis, math.radians(swing.limit))
                turn = bend @ turn
                state[name] = (here + turn @ reach, speed)
            turns[name], places[name] = turn, here
            if step >= 0:
                # what the bone adds to its rest under its parent, in its own axes
                q = rest_turn[name].inverted() @ (up.inverted() @ turn) @ rest_turn[name]
                shift = rest_turn[name].inverted() @ moved if moved is not None else Vector()
                basis_turn[name][step] = q
                basis_place[name][step] = shift
    action = bpy.data.actions.new(clip.name)
    armature.animation_data_create()
    armature.animation_data.action = action
    pose_bones = armature.pose.bones
    # one key through Blender makes the action's slot and bag; the curves are then filled directly
    pose_bones[0].keyframe_insert('rotation_quaternion', frame=0)
    bag = action.layers[0].strips[0].channelbags[0]
    for curve in list(bag.fcurves):
        bag.fcurves.remove(curve)
    times = np.arange(frames + 1, dtype=float)
    for bone in bones:
        q = basis_turn[bone.name]
        for i in range(1, len(q)):
            if np.dot(q[i], q[i - 1]) < 0:
                q[i] = -q[i]
        channels = [('rotation_quaternion', q)]
        if np.abs(basis_place[bone.name]).max() > 1e-6 or bone.parent is None:
            channels.append(('location', basis_place[bone.name]))
        for path, rows in channels:
            for i in range(rows.shape[1]):
                curve = bag.fcurves.new(f'pose.bones["{bone.name}"].{path}', index=i, group_name=bone.name)
                curve.keyframe_points.add(frames + 1)
                points = np.empty((frames + 1) * 2)
                points[0::2], points[1::2] = times, rows[:, i]
                curve.keyframe_points.foreach_set('co', points)
                curve.keyframe_points.foreach_set('interpolation', [1] * (frames + 1))
                curve.update()
    track = armature.animation_data.nla_tracks.new()
    track.name = clip.name
    track.strips.new(clip.name, 0, action)
    track.mute = True
    armature.animation_data.action = None
    return action


def rest_pose(armature):
    armature.animation_data.action = None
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
            obj.animation_data.use_nla = True
            for track in obj.animation_data.nla_tracks:
                track.mute = False
    select(objects)
    bpy.ops.export_scene.gltf(
        filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False,
        export_optimize_animation_size=True, export_skins=True, export_def_bones=False, export_leaf_bone=False,
        export_extras=False, export_materials='EXPORT', export_image_format='AUTO', export_texcoords=True,
        export_normals=True, export_tangents=False, export_unused_images=False)
