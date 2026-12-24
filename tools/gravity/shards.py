"""What is left of one of them when it has fallen: its pieces as meshes of their own, each about its own middle, in its own maps.

A model says in BROKEN what breaks into how many: {group: (the bones of it, how many)}. A piece of a wall has a thickness and is
unglazed where it broke.
"""
import random

import bmesh
import bpy
import numpy as np
from mathutils import Vector

import kit


def seeds(points, count, rng):
    picked = [points[rng.randrange(len(points))]]
    far = np.linalg.norm(points - picked[0], axis=1)
    while len(picked) < count:
        k = int(np.argmax(far * (0.6 + 0.4 * np.array([rng.random() for _ in range(len(points))]))))
        picked.append(points[k])
        far = np.minimum(far, np.linalg.norm(points - points[k], axis=1))
    return [Vector(p) for p in picked]


def of_group(mesh, bones):
    """The faces that hang from these bones."""
    names = {g.index: g.name for g in mesh.vertex_groups}
    chief = [max(v.groups, key=lambda g: g.weight).group for v in mesh.data.vertices]
    bm = bmesh.new()
    bm.from_mesh(mesh.data)
    bm.verts.ensure_lookup_table()
    away = [f for f in bm.faces if names[chief[f.verts[0].index]] not in bones]
    bmesh.ops.delete(bm, geom=away, context='FACES')
    return bm


def raw_place(mesh, maps, slot='biscuit'):
    """Where in the maps unglazed clay is. What has it is inside, in the dark: a spot of it is painted as if out in the light."""
    index = [s.material.name for s in mesh.material_slots].index(slot)
    layer = mesh.data.uv_layers.active.data
    whole = Vector((0, 0))
    count = 0
    for p in mesh.data.polygons:
        if p.material_index == index:
            for i in p.loop_indices:
                whole += layer[i].uv
                count += 1
    at = whole / count
    for kind, colour in (('', (0.86, 0.80, 0.71)), ('_normal', (0.5, 0.5, 1.0)), ('_orm', (1.0, 0.85, 0.0))):
        image = bpy.data.images.load(f'{maps}{kind}.png', check_existing=False)
        w, h = image.size
        pixels = np.empty(w * h * 4, dtype=np.float32)
        image.pixels.foreach_get(pixels)
        pixels = pixels.reshape(h, w, 4)
        x, y, r = int(at.x * w), int(at.y * h), w // 100
        print('LOOK clay' + kind, pixels[y, x, :3].round(2))
        pixels[y - r:y + r + 1, x - r:x + r + 1, :3] = colour
        image.pixels.foreach_set(pixels.ravel())
        image.save()
    return at


def thicken(bm, thick, raw):
    """A wall behind its glaze, and the broken edge between the two."""
    layer = bm.loops.layers.uv.active
    bm.normal_update()
    faces, verts = list(bm.faces), list(bm.verts)
    rims = [e for e in bm.edges if len(e.link_faces) == 1]
    inner = {v: bm.verts.new(v.co - v.normal * thick) for v in verts}
    fresh = [bm.faces.new([inner[v] for v in reversed(f.verts)]) for f in faces]
    for e in rims:
        # against the way its face goes along it
        loop = e.link_loops[0]
        b, a = loop.vert, loop.link_loop_next.vert
        fresh.append(bm.faces.new((a, b, inner[b], inner[a])))
    for f in fresh:
        for loop in f.loops:
            loop[layer].uv = raw
        f.smooth = False


def pieces(mesh, broken, raw, size, seed=4):
    """[(name, bmesh)]"""
    rng = random.Random(seed)
    out = []
    for group, (bones, count) in broken.items():
        whole = of_group(mesh, bones)
        if count == 1:
            out.append((group, whole))
            continue
        points = np.array([f.calc_center_median() for f in whole.faces])
        at = seeds(points, count, rng)
        for i, own in enumerate(at):
            cell = whole.copy()
            for j, other in enumerate(at):
                if i == j or not cell.faces:
                    continue
                way = (other - own).normalized()
                bmesh.ops.bisect_plane(cell, geom=cell.verts[:] + cell.edges[:] + cell.faces[:], dist=1e-5, plane_co=(own + other) / 2, plane_no=way, clear_outer=True)
            if not cell.faces:
                continue
            thicken(cell, 0.011 * size, raw)
            out.append((f'{group}_{i}', cell))
        whole.free()
    return out


def export(mesh, broken, raw, size, path):
    """Writes them, and gives how many pieces and triangles."""
    objects = []
    for name, bm in pieces(mesh, broken, raw, size):
        loose = [v for v in bm.verts if not v.link_faces]
        bmesh.ops.delete(bm, geom=loose, context='VERTS')
        places = np.array([v.co for v in bm.verts])
        low, high = places.min(0), places.max(0)
        middle = Vector((low + high) / 2)
        for v in bm.verts:
            v.co -= middle
        data = bpy.data.meshes.new('shard_' + name)
        bm.to_mesh(data)
        bm.free()
        data.materials.append(mesh.data.materials[0])
        obj = bpy.data.objects.new('shard_' + name, data)
        obj.location = middle
        bpy.context.scene.collection.objects.link(obj)
        objects.append(obj)
    kit.select(objects)
    bpy.ops.export_scene.gltf(filepath=path, export_format='GLB', export_yup=True, use_selection=True, export_animations=False, export_materials='EXPORT', export_image_format='AUTO',
                              export_texcoords=True, export_normals=True)
    count, tris = len(objects), sum(len(p.vertices) - 2 for o in objects for p in o.data.polygons)
    for obj in objects:
        bpy.data.objects.remove(obj)
    return count, tris
