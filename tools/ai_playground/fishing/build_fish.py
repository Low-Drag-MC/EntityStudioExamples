"""blender -b --factory-startup --python build_fish.py -- <assets folder> [fish...]: the fish as the game reads them.

Writes es/sources/<fish>.glb with its clips, textures/fish/<fish>*.png and the album's picture of it. Set LOOK to a folder for pictures as well;
with ONLY=1 there is nothing but those, plain and quick, for the shapes."""
import math
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from mathutils import Matrix, Quaternion, Vector

import kit
import rigs
import shapes

# faces, and how fine its pictures are
SIZES = {'boatfish': (3200, 768), 'bream': (8000, 1024), 'crab': (8500, 1024), 'eel': (8000, 1024), 'puffer': (9000, 1024), 'trout': (7500, 1024), 'pike': (10000, 1024),
         'jelly': (9500, 1024), 'ray': (8000, 1024), 'squid': (9500, 1024), 'swordfish': (7500, 1024), 'sunfish': (10000, 1024)}


def triangles(mesh):
    return sum(len(p.vertices) - 2 for p in mesh.data.polygons)


def thinned(mesh, faces):
    have = triangles(mesh)
    if have > faces:
        mod = mesh.modifiers.new('fewer', 'DECIMATE')
        mod.ratio = faces / have
        kit.apply(mesh)
        kit.shade(mesh, 50)
    return have, triangles(mesh)


def plain(mesh):
    """Colours alone, for a quick look."""
    for slot in mesh.material_slots:
        c = kit.LOOKS[slot.material.name]
        slot.material.use_nodes = True
        n = kit.Nodes(slot.material)
        out = n.new('ShaderNodeOutputMaterial')
        b = n.new('ShaderNodeBsdfPrincipled')
        base = c['base']
        if c['kind'] == 'paper':
            at = n.new('ShaderNodeAttribute', attribute_name='Own').outputs['Vector']
            base = n.new('ShaderNodeTexImage', {'Vector': at}, image=bpy.data.images.load(f"{kit.DRAWN['folder']}/{c['sheet']}.png", check_existing=True)).outputs['Color']
        elif c.get('painted') or c['kind'] == 'skin':
            base = n.new('ShaderNodeAttribute', attribute_name='Paint').outputs['Color'] if c.get('painted') else base
        n.set(b.inputs['Base Color'], base)
        n.set(b.inputs['Roughness'], c['rough'])
        n.set(b.inputs['Metallic'], c['metal'])
        n.set(b.inputs['Emission Color'], base)
        n.set(b.inputs['Emission Strength'], c['glow'] * 1.5)
        n.set(out.inputs['Surface'], b.outputs[0])


def views(name, mesh, folder, samples=24):
    os.makedirs(folder, exist_ok=True)
    kit.studio(False)
    bpy.context.scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.5
    for obj in bpy.data.objects:
        if obj.type == 'LIGHT':
            obj.location *= 0.45
            obj.location.z -= 0.6
            obj.data.energy *= 0.13
            obj.data.size *= 0.6
    middle = Vector((0, 0, sum(v.co.z for v in mesh.data.vertices) / len(mesh.data.vertices)))
    for shot, at in (('side', (4.2, -0.5, 0.8)), ('front', (2.2, -3.4, 1.7)), ('top', (1.0, 1.6, 3.9)), ('low', (2.6, -2.4, -2.4))):
        kit.shoot(f'{folder}/{name}_{shot}.png', middle + Vector(at), middle, 58, (640, 480), samples)
    for obj in [o for o in bpy.data.objects if o.type in ('LIGHT', 'CAMERA')]:
        bpy.data.objects.remove(obj)


def album(name, mesh, path):
    """The album's picture: from its left side and a little from above, on nothing, as large as it goes."""
    scene = bpy.context.scene
    kit.studio(False)
    # the moon has light of its own
    dim = 0.42 if name == 'sunfish' else 1.0
    scene.world.node_tree.nodes['Background'].inputs[1].default_value = 0.9 * dim
    for obj in bpy.data.objects:
        if obj.type == 'LIGHT':
            obj.location = Vector((abs(obj.location.x), obj.location.y, obj.location.z)) * 0.45
            obj.rotation_euler = (-obj.location).to_track_quat('-Z', 'Y').to_euler()
            obj.data.energy *= 0.17 * dim
            obj.data.size *= 0.6
    scene.render.film_transparent = True
    scene.view_settings.view_transform = 'Standard'
    scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGBA'
    camera = scene.camera
    camera.data.type = 'ORTHO'
    way = Vector((1, -0.30, {'ray': 0.75, 'crab': 0.45, 'squid': 0.75, 'jelly': 0.25}.get(name, 0.22))).normalized()
    facing = way.to_track_quat('Z', 'Y')
    seen = [facing.inverted() @ v.co for v in mesh.data.vertices]
    low, high = (Vector(f(v[i] for v in seen) for i in range(3)) for f in (min, max))
    size = high - low
    camera.rotation_euler = facing.to_euler()
    camera.location = facing @ ((low + high) / 2) + way * 6
    camera.data.ortho_scale = max(size.x, size.y * 2) * 1.04
    scene.render.engine = 'CYCLES'
    scene.cycles.samples, scene.cycles.use_denoising = 96, True
    scene.render.resolution_x, scene.render.resolution_y = 576, 288
    os.makedirs(os.path.dirname(path), exist_ok=True)
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
    for obj in [o for o in bpy.data.objects if o.type in ('LIGHT', 'CAMERA')]:
        bpy.data.objects.remove(obj)


def export(armature, mesh, path):
    kit.rest_pose(armature)
    for track in armature.animation_data.nla_tracks:
        track.mute = False
    kit.select([armature, mesh])
    bpy.ops.export_scene.gltf(
        filepath=path, export_format='GLB', export_yup=True, export_apply=False, use_selection=True,
        export_animations=True, export_animation_mode='NLA_TRACKS', export_force_sampling=False,
        export_optimize_animation_size=True, export_skins=True, export_def_bones=False, export_leaf_bone=False,
        export_extras=False, export_materials='EXPORT', export_image_format='AUTO', export_texcoords=True,
        export_normals=True, export_tangents=False, export_unused_images=False)


def build(name, model, spec, assets, faces, res, size=1.0):
    start = time.time()
    kit.fresh()
    bpy.context.scene.render.fps = rigs.FPS
    armature, bones = rigs.armature(name, spec)
    parts = kit.Parts(3)
    model(parts, shapes.hung(spec, bones))
    mesh = parts.joined(name + '_body')
    look = os.environ.get('LOOK') and os.path.abspath(os.environ['LOOK'])
    held = {g.name for g in mesh.vertex_groups}
    assert held <= set(bones), f'{name}: hangs from {sorted(held - set(bones))}'
    if os.environ.get('ONLY'):
        plain(mesh)
        views(name, mesh, look, 16)
        print('LOOK', name, triangles(mesh), 'triangles,', sorted(set(bones) - held), 'carry nothing')
        return
    had, faces = thinned(mesh, faces)
    kit.unwrap(mesh, 0.004)
    maps = kit.bake_all(mesh, name, f'{assets}/textures/fish', res, size)
    while mesh.data.color_attributes:
        mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
    kit.dress(mesh, kit.finished(name + '_done', maps))
    if look:
        views(name, mesh, look)
    if name != 'old_one':
        album(name, mesh, f'{assets}/textures/gui/fish/{name}.png')
    kit.dress(mesh, bpy.data.materials.new(name))
    mesh.data.transform(Matrix.Scale(spec['long'] / 2, 4))
    kit.bind(mesh, armature)
    for clip, (seconds, pose) in rigs.clips(name, spec).items():
        rigs.bake(armature, clip, seconds, pose)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    export(armature, mesh, f'{assets}/es/sources/{name}.glb')
    print('LOOK', name, had, '->', faces, 'triangles', round(time.time() - start, 1), 's')


if __name__ == '__main__':
    import fish
    args = sys.argv[sys.argv.index('--') + 1:]
    folder = os.path.abspath(args[0])
    kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/fishing'))
    for which in args[1:] or fish.FISH:
        try:
            build(which, fish.FISH[which], rigs.FISH[which], folder, *SIZES[which])
        except Exception as e:
            import traceback
            for line in traceback.format_exc().splitlines()[-7:]:
                print('LOOK', which, line)
