"""blender ... shards.py -- <piece> <assets folder>: the piece as it braces, broken, and how it flies apart.

The stone is parted along its faces by the nearest of some points in it; behind each part's faces is a lump that fills its
hull, in the material `core`. Every shard hangs on a bone of its own, and each way of breaking is a clip that moves them.
"""
import importlib
import math
import os
import random
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy
import numpy as np
from mathutils import Matrix, Quaternion, Vector

import kit

GRAVITY = 22.0
STEP = 1 / 240


def braced(piece):
    """The piece's mesh with its bake's uv, as it stands at the end of its brace."""
    module, moves = importlib.import_module(piece), importlib.import_module(piece + '_moves')
    parts = kit.Parts()
    module.model(parts)
    mesh = parts.joined(piece)
    kit.unwrap(mesh)
    armature = kit.rig(piece, module.BODY.bones)
    kit.bind(mesh, armature)
    clip = next(c for c in moves.clips() if c.name == 'brace')
    action = kit.write_clip(armature, clip, lambda t: module.BODY.pose(clip.at(t, moves.STAND)), moves.SWINGS)
    armature.animation_data.action = action
    armature.animation_data.action_slot = action.slots[0]
    for track in armature.animation_data.nla_tracks:
        track.mute = True
    bpy.context.scene.frame_set(int(round(clip.seconds * kit.FPS)))
    posed = mesh.evaluated_get(bpy.context.evaluated_depsgraph_get())
    made = bpy.data.meshes.new_from_object(posed)
    for obj in (mesh, armature):
        bpy.data.objects.remove(obj)
    return made


def seeds(points, count, rng):
    """Places in the body far from one another."""
    picked = [points[rng.randrange(len(points))]]
    far = np.linalg.norm(points - picked[0], axis=1)
    while len(picked) < count:
        k = int(np.argmax(far * (0.75 + 0.25 * np.array([rng.random() for _ in range(len(points))]))))
        picked.append(points[k])
        far = np.minimum(far, np.linalg.norm(points - points[k], axis=1))
    return np.array(picked)


class Shard:
    def __init__(self, obj, corners):
        self.obj, self.bone = obj, obj.name
        self.corners = corners
        self.centre = corners.mean(axis=0)
        self.arms = corners - self.centre
        size = np.ptp(corners, axis=0) + 0.03
        self.mass = max(0.02, float(np.prod(size)) * 0.5)
        x, y, z = size
        self.inertia = self.mass / 12 * np.array([y * y + z * z, x * x + z * z, x * x + y * y]) + 1e-5


def islands(bm):
    """The vertices of each part of the mesh that hangs together."""
    left, out = set(bm.verts), []
    while left:
        part, edge = [], [left.pop()]
        while edge:
            v = edge.pop()
            part.append(v)
            for e in v.link_edges:
                w = e.other_vert(v)
                if w in left:
                    left.remove(w)
                    edge.append(w)
        if len(part) > 2:
            out.append(part)
    return out


def lump(verts, shrink=0.93):
    """The hull of the vertices, drawn in a little so that it stays behind their faces."""
    middle = sum((v.co for v in verts), Vector()) / len(verts)
    hull = bmesh.new()
    for v in verts:
        hull.verts.new(middle + (v.co - middle) * shrink)
    bmesh.ops.convex_hull(hull, input=hull.verts)
    bmesh.ops.delete(hull, geom=[v for v in hull.verts if not v.link_faces], context='VERTS')
    bmesh.ops.dissolve_limit(hull, angle_limit=math.radians(12), verts=hull.verts, edges=hull.edges)
    return hull


def fill(bm, hull, uv):
    made = {v: bm.verts.new(v.co) for v in hull.verts}
    for face in hull.faces:
        try:
            new = bm.faces.new([made[v] for v in face.verts])
        except ValueError:
            continue
        new.material_index, new.smooth = 1, False
        n = face.normal
        axis = max(range(3), key=lambda i: abs(n[i]))
        a, b = [(1, 2), (0, 2), (0, 1)][axis]
        for loop in new.loops:
            loop[uv].uv = (loop.vert.co[a] * 0.8, loop.vert.co[b] * 0.8)


def outline(corners, most=26):
    """What of the corners the shard rests on: the farthest out in ways spread evenly round it."""
    points = np.array(corners)
    middle = points.mean(axis=0)
    i = np.arange(most) + 0.5
    z = 1 - 2 * i / most
    a = i * math.pi * (3 - math.sqrt(5))
    r = np.sqrt(1 - z * z)
    ways_ = np.stack([r * np.cos(a), r * np.sin(a), z], axis=1)
    return points[np.unique(np.argmax((points - middle) @ ways_.T, axis=0))]


def broken(mesh, count, rng):
    """The mesh in `count` shards."""
    spots = np.array([p.center for p in mesh.polygons])
    owner = np.argmin(((spots[:, None, :] - seeds(spots, count, rng)[None, :, :]) ** 2).sum(axis=2), axis=1)
    core = bpy.data.materials.new('core')
    statue = bpy.data.materials.new('statue')
    shards = []
    for k in range(count):
        own = np.nonzero(owner == k)[0]
        if len(own) < 4:
            continue
        bm = bmesh.new()
        bm.from_mesh(mesh)
        bm.faces.ensure_lookup_table()
        keep = set(int(i) for i in own)
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f.index not in keep], context='FACES')
        uv = bm.loops.layers.uv.verify()
        for face in bm.faces:
            face.material_index = 0
        corners = []
        for island in islands(bm):
            hull = lump(island)
            corners += [v.co.copy() for v in hull.verts]
            # a part that is closed is as solid as it looks: only what was torn open is filled
            if any(e.is_boundary for v in island for e in v.link_edges):
                fill(bm, hull, uv)
            hull.free()
        out = bpy.data.meshes.new(f'shard{k:02d}')
        # before the faces: a mesh whose slots change forgets which face has which
        out.materials.append(statue)
        out.materials.append(core)
        bm.to_mesh(out)
        bm.free()
        obj = bpy.data.objects.new(out.name, out)
        bpy.context.scene.collection.objects.link(obj)
        shards.append(Shard(obj, outline(corners)))
    return shards


def turn_of(q):
    w, x, y, z = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y)],
                     [2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x)],
                     [2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y)]])


def fall(shard, seconds, start, speed, spin, floor=0.0, light=lambda t: 1.0):
    """The shard's place and turn at every frame: thrown, falling, knocking about on the floor until it lies."""
    frames = int(round(seconds * kit.FPS)) + 1
    at, q = shard.centre.copy(), np.array([1.0, 0, 0, 0])
    v, w = np.array(speed, float), np.array(spin, float)
    path, turns = np.empty((frames, 3)), np.empty((frames, 4))
    per = int(round(1 / kit.FPS / STEP))
    still, clock = 0, -start
    for f in range(frames):
        path[f], turns[f] = at, q
        for _ in range(per):
            clock += STEP
            if clock < 0 or still > 60:
                continue
            v[2] -= GRAVITY * light(clock) * STEP
            at = at + v * STEP
            r = turn_of(q)
            arms = shard.arms @ r.T
            low = arms[:, 2] + at[2] - floor
            for k in np.argsort(low)[:3]:
                if low[k] >= 0:
                    break
                arm = arms[k]
                here = v + np.cross(w, arm)
                inverse = r @ np.diag(1 / shard.inertia) @ r.T
                up = np.array([0, 0, 1.0])
                if here[2] < 0:
                    bounce = 0.24 if here[2] < -1.2 else 0.0
                    heavy = 1 / shard.mass + up @ np.cross(inverse @ np.cross(arm, up), arm)
                    push = -(1 + bounce) * here[2] / heavy
                    slide = np.array([here[0], here[1], 0])
                    fast = np.linalg.norm(slide)
                    pull = np.zeros(3)
                    if fast > 1e-4:
                        way = slide / fast
                        across = 1 / shard.mass + way @ np.cross(inverse @ np.cross(arm, way), arm)
                        pull = -way * min(0.55 * push, fast / across)
                    whole = up * push + pull
                    v = v + whole / shard.mass
                    w = w + inverse @ np.cross(arm, whole)
                at[2] -= low[k] * 0.35
            if low.min() < 0.004:
                v *= 0.996
                w *= 0.985
                still = still + 1 if np.linalg.norm(v) < 0.22 and np.linalg.norm(w) < 0.8 else 0
            q = q + 0.5 * STEP * np.array([-w @ q[1:], *(w * q[0] + np.cross(w, q[1:]))])
            q /= np.linalg.norm(q)
    return path, turns


def ways(shards, top, rng):
    """Each way of breaking: how each shard is thrown. The blow comes from -y and goes on to +y."""
    def wild(k):
        return np.array([rng.uniform(-k, k) for _ in range(3)])
    middle = np.mean([s.centre for s in shards], axis=0)

    def thrust(s):
        out = (s.centre - np.array([0, -0.25, top * 0.6]))
        near = math.exp(-((s.centre[2] - top * 0.62) / (0.33 * top)) ** 2)
        speed = np.array([out[0] * 2.6, 2.2 + 4.2 * near, 1.2 + 2.2 * near + out[2] * 1.2]) + wild(0.8)
        return dict(start=0.03 * (1 - near) + 0.10 * max(0, 0.35 - s.centre[2]), speed=speed, spin=np.array([-5 * near, 0, 0]) + wild(6))

    def crush(s):
        a = math.atan2(s.centre[1], s.centre[0]) + rng.uniform(-0.5, 0.5)
        k = s.centre[2] / top
        out = 2.4 + 2.2 * (1 - k) + rng.uniform(0, 1.6)
        return dict(start=0.10 * (1 - k), speed=(out * math.cos(a), out * math.sin(a), -5.5 * k + 2.4 * (1 - k)), spin=wild(9))

    def burst(s):
        out = s.centre - np.array([0, 0, top * 0.5])
        out = out / (np.linalg.norm(out) + 1e-6)
        return dict(start=0, speed=out * rng.uniform(2.0, 3.4) + np.array([0, 0, 0.7]) + wild(0.4), spin=wild(8), floor=-1.2,
                    light=lambda t: 0.05 if t < 0.30 else 1.0)

    def cleave(s):
        side = 1 if s.centre[0] + rng.uniform(-0.05, 0.05) > 0 else -1
        k = s.centre[2] / top
        return dict(start=0.09 * (1 - k), speed=np.array([side * (2.0 + 2.6 * k), 0.9 + 1.4 * k, 1.4 * k]) + wild(0.7),
                    spin=np.array([0, side * 4.5, 0]) + wild(3.5))

    def slice_(s):
        # the cut runs down from its right to its left; what is over it slips off, what is under it stands a moment more
        over = s.centre[2] - (top * 0.55 + 0.45 * s.centre[0]) > 0
        if over:
            h = s.centre[2] - top * 0.55
            return dict(start=0.0, speed=np.array([-1.7 - 0.9 * h, 0.15, -0.5]) + wild(0.12), spin=np.array([0, -1.6, 0]) + wild(0.25))
        return dict(start=0.42 + 0.3 * rng.random() + 0.25 * (1 - s.centre[2] / top), speed=wild(0.7) + np.array([0.5, 0.2, 0]), spin=wild(3))

    return {'thrust': thrust, 'crush': crush, 'burst': burst, 'cleave': cleave, 'slice': slice_}


def main():
    args = sys.argv[sys.argv.index('--') + 1:]
    piece, assets = args[:2]
    began = time.time()
    kit.fresh()
    rng = random.Random(piece)
    mesh = braced(piece)
    top = max(v.co.z for v in mesh.vertices)
    top = min(top, 2.7)
    shards = broken(mesh, 26, rng)
    armature = kit.rig(piece + '_broken', {
        'root': ((0, 0, 0), (0, 0, 0.2), None),
        **{s.obj.name: (tuple(s.centre), tuple(s.centre + np.array([0, 0, 0.12])), 'root') for s in shards}})
    for s in shards:
        group = s.obj.vertex_groups.new(name=s.obj.name)
        group.add(list(range(len(s.obj.data.vertices))), 1.0, 'REPLACE')
    kit.select([s.obj for s in shards])
    bpy.ops.object.join()
    whole = bpy.context.view_layer.objects.active
    whole.name = piece + '_broken'
    kit.bind(whole, armature)
    for name, way in ways(shards, top, rng).items():
        seconds = 2.8
        clip = kit.Clip(name, seconds)
        flights = {}
        for s in shards:
            flights[s.bone] = (s, *fall(s, seconds, **way(s)))

        def pose(t, flights=flights):
            f = int(round(t * kit.FPS))
            return {bone: (Quaternion(turns[f]), Vector(path[f] - s.centre)) for bone, (s, path, turns) in flights.items()}
        kit.write_clip(armature, clip, pose)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/{piece}_broken.glb', [armature, whole])
    if len(args) > 2:
        look(args[2], piece, armature, whole)
    print('LOOK', piece, 'broken in', len(shards), 'tris', sum(len(p.vertices) - 2 for p in whole.data.polygons), round(time.time() - began, 1))


def look(out, piece, armature, whole):
    for material in whole.data.materials:
        material.diffuse_color = (0.75, 0.35, 0.25, 1) if material.name.startswith('core') else (0.8, 0.78, 0.72, 1)
    kit.studio()
    for track in armature.animation_data.nla_tracks:
        track.mute = True
    for track in armature.animation_data.nla_tracks:
        action = track.strips[0].action
        armature.animation_data.action = action
        armature.animation_data.action_slot = action.slots[0]
        for i, t in enumerate((0, 0.1, 0.25, 0.45, 0.7, 1.0, 1.5, 2.6)):
            bpy.context.scene.frame_set(int(t * kit.FPS))
            bpy.context.scene.display.shading.color_type = 'MATERIAL'
            kit.shoot(f'{out}/{piece}_x{action.name}_{i}.png', (4.6, -4.6, 2.4), (0, 0.6, 0.8), 46, (300, 260), fast=True)


if __name__ == '__main__':
    main()
