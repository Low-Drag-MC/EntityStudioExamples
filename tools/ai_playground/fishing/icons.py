"""blender -b --python icons.py -- <assets folder>: photographs of the tackle for the interface, out of the finished models."""
import math
import os
import sys

import bpy
import bmesh
from mathutils import Matrix, Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit  # noqa: E402

# parts, from where, turned, and how large the picture is
SHOTS = {
    'bead': (('tackle_bead',), (0.5, -1, 0.35), 0, 256), 'spoon': (('tackle_spoon',), (0.7, -1, 0.35), 40, 256), 'crumb': (('tackle_crumb',), (0.6, -1, 0.5), 0, 256),
    'cork': (('tackle_cork',), (0.4, -1, 0.25), 20, 256), 'lamp': (('tackle_lantern', 'tackle_light'), (0.5, -1, 0.20), 0, 384), 'reel': (('tackle_reel',), (1, -0.55, 0.35), 0, 384),
    'message': (('tackle_message',), (0.8, -1, 0.35), -38, 512),
}


def shoot(objs, way, roll, res, path):
    scene = bpy.context.scene
    kit.studio(False)
    scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.9
    for obj in bpy.data.objects:
        if obj.type == 'LIGHT':
            obj.location = Vector((obj.location.x, obj.location.y, obj.location.z)) * 0.45
            obj.rotation_euler = (-obj.location).to_track_quat('-Z', 'Y').to_euler()
            obj.data.energy *= 0.17
            obj.data.size *= 0.6
    scene.render.film_transparent = True
    scene.view_settings.view_transform = 'Standard'
    scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGBA'
    camera = scene.camera
    camera.data.type = 'ORTHO'
    camera.data.clip_start = 0.001
    facing = Vector(way).normalized().to_track_quat('Z', 'Y') @ Matrix.Rotation(math.radians(roll), 3, 'Z').to_quaternion()
    seen = [facing.inverted() @ (o.matrix_world @ v.co) for o in objs for v in o.data.vertices]
    low, high = (Vector(f(v[i] for v in seen) for i in range(3)) for f in (min, max))
    size = high - low
    camera.rotation_euler = facing.to_euler()
    camera.location = facing @ ((low + high) / 2) + Vector(way).normalized() * 3
    camera.data.ortho_scale = max(size.x, size.y) * 1.06
    scene.render.engine = 'CYCLES'
    scene.cycles.samples, scene.cycles.use_denoising = 96, True
    scene.render.resolution_x = scene.render.resolution_y = res
    for o in bpy.data.objects:
        if o.type == 'MESH':
            o.hide_render = o not in objs
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
    for obj in [o for o in bpy.data.objects if o.type in ('LIGHT', 'CAMERA')]:
        bpy.data.objects.remove(obj)
    print('LOOK', os.path.basename(path), [round(v, 3) for v in size])


def matter(name, colour, rough, metal=0.0):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    bsdf = material.node_tree.nodes['Principled BSDF']
    bsdf.inputs['Base Color'].default_value = (*colour, 1)
    bsdf.inputs['Roughness'].default_value, bsdf.inputs['Metallic'].default_value = rough, metal
    return material


def turned(name, profile, material, steps=48):
    bm = bmesh.new()
    rings = [[bm.verts.new((r * math.cos(math.tau * k / steps), r * math.sin(math.tau * k / steps), z)) for k in range(steps)] for r, z in profile]
    for a, b in zip(rings, rings[1:]):
        for k in range(steps):
            bm.faces.new((a[k], a[(k + 1) % steps], b[(k + 1) % steps], b[k]))
    for ring in (rings[0], rings[-1]):
        bm.faces.new(ring)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    mesh.shade_smooth()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    mesh.materials.append(material)
    return obj


def spool():
    """A line on its wooden spool; no model of the game's, for there it is wound on the reel."""
    wood = matter('wood', (0.62, 0.36, 0.16), 0.5)
    ends = [turned(f'end_{s}', [(0.010, s * 0.030), (0.034, s * 0.030), (0.036, s * 0.033), (0.036, s * 0.040), (0.033, s * 0.043), (0.010, s * 0.043)], wood) for s in (-1, 1)]
    wound = [(0.012, -0.030)]
    for i in range(12):
        z = -0.0275 + 0.005 * i
        wound += [(0.0245 + 0.0022 * math.sin(t), z + 0.0025 * (t / math.pi - 0.5)) for t in (0.2, 1.0, 1.57, 2.2, 2.95)]
    return ends + [turned('wound', wound + [(0.012, 0.030)], matter('line', (0.78, 0.16, 0.12), 0.55))]


if __name__ == '__main__':
    assets = os.path.abspath(sys.argv[sys.argv.index('--') + 1])
    kit.fresh()
    bpy.ops.import_scene.gltf(filepath=f'{assets}/es/sources/tackle.glb')
    sea = f'{assets}/textures/sea/tackle'
    material = kit.finished('tackle_done', {'base': sea + '.png', 'normal': sea + '_normal.png', 'orm': sea + '_orm.png'}, glow=1.2)
    for obj in bpy.data.objects:
        if obj.type == 'MESH':
            obj.data.materials.clear()
            obj.data.materials.append(material)
    out = f'{assets}/textures/gui/tackle'
    os.makedirs(out, exist_ok=True)
    for name, (parts, way, roll, res) in SHOTS.items():
        shoot([bpy.data.objects[p] for p in parts], way, roll, res, f'{out}/{name}.png')
    shoot(spool(), (0.8, -1, 0.5), 24, 384, f'{out}/line.png')
