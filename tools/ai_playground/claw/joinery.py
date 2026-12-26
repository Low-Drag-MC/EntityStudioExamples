"""Shapes told in the game's own axes: blocks from the ground under the machine's middle, x to the right of who plays, y up, z to them."""
import math

import bmesh
import bpy
from mathutils import Matrix, Vector

import kit

TAU = 2 * math.pi
OUT = Matrix(((1, 0, 0, 0), (0, 0, -1, 0), (0, 1, 0, 0), (0, 0, 0, 1)))


def G(x, y, z):
    return Vector((x, -z, y))


def moved(bm, at):
    bmesh.ops.transform(bm, matrix=Matrix.Translation(G(*at)), verts=bm.verts)
    return bm


def block(lo, hi):
    """A box between two corners."""
    lo, hi = [min(a, b) for a, b in zip(lo, hi)], [max(a, b) for a, b in zip(lo, hi)]
    return kit.rings([[G(x, y, z) for x, z in ((lo[0], hi[2]), (hi[0], hi[2]), (hi[0], lo[2]), (lo[0], lo[2]))] for y in (lo[1], hi[1])])


def sheet(corners, uvs=((0, 0), (1, 0), (1, 1), (0, 1)), thick=0.0):
    """A flat picture: its left foot, right foot, right head and left head."""
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    made = []
    for p, (u, v) in zip(corners, uvs):
        vert = bm.verts.new(G(*p))
        vert[own] = (u, v, 0)
        made.append(vert)
    bm.faces.new(made)
    return bm


def pierced(corners, hole):
    """The same with a hole, told by its place in the picture: u0, v0, u1, v1."""
    a, b, c, d = [Vector(p) for p in corners]
    at = lambda u, v: (a * (1 - u) + b * u) * (1 - v) + (d * (1 - u) + c * u) * v
    u0, v0, u1, v1 = hole
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    us, vs = (0, u0, u1, 1), (0, v0, v1, 1)
    grid = {}
    for i, u in enumerate(us):
        for k, v in enumerate(vs):
            grid[i, k] = bm.verts.new(G(*at(u, v)))
            grid[i, k][own] = (u, v, 0)
    for i in range(3):
        for k in range(3):
            if (i, k) != (1, 1) and us[i + 1] > us[i] and vs[k + 1] > vs[k]:
                bm.faces.new((grid[i, k], grid[i + 1, k], grid[i + 1, k + 1], grid[i, k + 1]))
    return bm


def round_loop(hx, hz, r, y, at=(0, 0), n=6):
    """A rectangle with round corners, lying."""
    points = []
    for cx, cz, start in ((hx - r, hz - r, 0), (-hx + r, hz - r, 1), (-hx + r, -hz + r, 2), (hx - r, -hz + r, 3)):
        for i in range(n):
            t = TAU / 4 * (start + i / (n - 1))
            points.append(G(at[0] + cx + r * math.cos(t), y, at[1] + cz + r * math.sin(t)))
    return points[::-1]


def turned_square(profile, half, r, at=(0, 0), n=6, caps=True):
    """What a lathe would make if it went round a square: profile is (how far beyond the half breadths, height). Without caps it is a belt."""
    hx, hz = half if hasattr(half, '__len__') else (half, half)
    return kit.rings([round_loop(hx + o, hz + o, max(r + o, 0.004), y, at, n) for o, y in profile], caps=caps)


def rod(a, b, r, n=12):
    return kit.tube([G(*a), G(*b)], [r, r], n)


def disc(at, axis, r, half, n=24, rim=0.0):
    """A round plate about its middle; its edges rounded by rim."""
    axis = Vector(G(*axis)).normalized()
    rows = [(r - rim, -half), (r, -half + rim), (r, half - rim), (r - rim, half)] if rim else [(r, -half), (r, half)]
    bm = kit.rings([kit.oval(q, q, z, n) for q, z in rows])
    bmesh.ops.transform(bm, matrix=Matrix.Translation(G(*at)) @ axis.to_track_quat('Z', 'Y').to_matrix().to_4x4(), verts=bm.verts)
    return bm


def lathe(at, axis, profile, n=24):
    """(radius, how far along the axis) from the foot up."""
    axis = Vector(G(*axis)).normalized()
    bm = kit.lathe(profile, n)
    bmesh.ops.transform(bm, matrix=Matrix.Translation(G(*at)) @ axis.to_track_quat('Z', 'Y').to_matrix().to_4x4(), verts=bm.verts)
    return bm


def ball(at, r, n=16, m=10, squash=(1, 1, 1)):
    bm = kit.ball(r * squash[0], r * squash[2], r * squash[1], n, m)
    bmesh.ops.transform(bm, matrix=Matrix.Translation(G(*at)), verts=bm.verts)
    return bm


def hoop(at, axis, r, thick, n=28, k=8):
    axis = Vector(G(*axis)).normalized()
    turn = axis.to_track_quat('Z', 'Y').to_matrix().to_4x4()
    points = [Matrix.Translation(G(*at)) @ turn @ Vector((r * math.cos(TAU * i / n), r * math.sin(TAU * i / n), 0)) for i in range(n)]
    return kit.ring_of(points, thick, k)


def cut(bm, *cutters, material='chute'):
    """What is left of a closed shape; the faces of the cuts are of another material. Returns an object, not a mesh being made."""
    def obj(b, name):
        bmesh.ops.recalc_face_normals(b, faces=b.faces)
        mesh = bpy.data.meshes.new('cut')
        b.to_mesh(mesh)
        b.free()
        o = bpy.data.objects.new('cut', mesh)
        bpy.context.scene.collection.objects.link(o)
        mesh.materials.append(kit.slot(name))
        return o
    whole = obj(bm, '_whole')
    for cutter in cutters:
        tool = obj(cutter, material)
        mod = whole.modifiers.new('cut', 'BOOLEAN')
        mod.operation, mod.solver, mod.object = 'DIFFERENCE', 'EXACT', tool
        mod.material_mode = 'TRANSFER'
        kit.apply(whole)
        bpy.data.objects.remove(tool)
    return whole


def split(parts, obj, materials, **more):
    """Adds each material's faces of an object as a part: materials maps the slot's name to the one to use."""
    for i, s in enumerate(obj.material_slots):
        bm = bmesh.new()
        bm.from_mesh(obj.data)
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f.material_index != i], context='FACES')
        if not bm.faces:
            bm.free()
            continue
        for f in bm.faces:
            f.material_index = 0
        parts.add(bm, materials[s.material.name], 'root', open_=True, **more)
    bpy.data.objects.remove(obj)
