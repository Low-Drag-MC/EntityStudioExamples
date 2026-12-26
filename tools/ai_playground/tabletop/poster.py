"""The picture on the lid: both armies as they meet, on the floor at night.

blender -b -P poster.py -- <assets folder>
"""
import math
import os
import random
import sys

import bpy
from mathutils import Matrix, Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
ASSETS = sys.argv[sys.argv.index('--') + 1]
sys.argv = [sys.argv[0], '--', ASSETS, 'none']
WIDE, HIGH = 1332, 368


def material(folder, name):
    source = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'portraits.py'), encoding='utf-8').read()
    part = source[source.index('def material('):source.index('def light(')]
    space = {'bpy': bpy, 'ASSETS': ASSETS}
    exec(part, space)
    return space['material'](folder, name)


LOOKS = {}


def stand(name, x, y, faces, clip='idle', frame=1, size=1.0, unit=True):
    """{faces}: degrees to the left of the viewer's own way, 0 looks at the viewer."""
    before = set(bpy.data.objects)
    actions = set(bpy.data.actions)
    bpy.ops.import_scene.gltf(filepath=f'{ASSETS}/es/sources/{name}.glb')
    new = [o for o in bpy.data.objects if o not in before]
    acts = [a for a in bpy.data.actions if a not in actions]
    if name not in LOOKS:
        LOOKS[name] = material('unit' if unit else 'thing', name)
    for obj in new:
        if obj.name.startswith('Icosphere'):
            obj.hide_render = True
        elif obj.type == 'MESH':
            obj.data.materials.clear()
            obj.data.materials.append(LOOKS[name])
        if obj.type == 'ARMATURE' and obj.animation_data:
            for track in obj.animation_data.nla_tracks:
                track.mute = True
            act = next((a for a in acts if a.name.split('.')[0].split('_')[0] == clip or a.name.startswith(clip)), None)
            if act:
                # each has its own moment of it
                act = act.copy()
                for curve in [c for layer in act.layers for strip in layer.strips for bag in strip.channelbags for c in bag.fcurves]:
                    for key in curve.keyframe_points:
                        for part in (key.co, key.handle_left, key.handle_right):
                            part[0] -= frame - 1
                obj.animation_data.action = act
                if act.slots:
                    obj.animation_data.action_slot = act.slots[0]
    holder = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(holder)
    for obj in new:
        if obj.parent is None:
            obj.parent = holder
    holder.matrix_world = Matrix.Translation((x, y, 0)) @ Matrix.Rotation(math.radians(faces), 4, 'Z') @ Matrix.Scale(size, 4)


def lamp(at, to, strength, colour, wide):
    one = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'AREA'))
    one.data.energy, one.data.color, one.data.size = strength, colour, wide
    one.location = at
    one.rotation_euler = (Vector(to) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(one)


def glowing(at, r, colour, strength):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=r, location=at)
    made = bpy.data.materials.new('glow')
    made.use_nodes = True
    shader = made.node_tree.nodes['Principled BSDF']
    shader.inputs['Base Color'].default_value = (0, 0, 0, 1)
    shader.inputs['Emission Color'].default_value = (*colour, 1)
    shader.inputs['Emission Strength'].default_value = strength
    bpy.context.object.data.materials.append(made)


bpy.ops.wm.read_factory_settings(use_empty=True)
rng = random.Random(8)
bpy.ops.mesh.primitive_plane_add(size=14)
floor = bpy.context.object
wood = bpy.data.materials.new('wood')
wood.use_nodes = True
nodes, links = wood.node_tree.nodes, wood.node_tree.links
picture = nodes.new('ShaderNodeTexImage')
picture.image = bpy.data.images.load(f'{ASSETS}/textures/thing/grain.png')
picture.image.alpha_mode = 'CHANNEL_PACKED'
where = nodes.new('ShaderNodeTexCoord')
scale = nodes.new('ShaderNodeMapping')
scale.inputs['Scale'].default_value = (0.42, 0.75, 1)
links.new(where.outputs['Object'], scale.inputs[0])
links.new(scale.outputs[0], picture.inputs[0])
links.new(picture.outputs[0], nodes['Principled BSDF'].inputs['Base Color'])
nodes['Principled BSDF'].inputs['Roughness'].default_value = 0.32
floor.data.materials.append(wood)

stand('nutcracker', -0.40, -0.10, 62, 'strike', 9, 1.05)
stand('mouse_king', 0.40, -0.08, -62, 'idle', 6, 1.08)
for i in range(9):
    row = i // 3
    stand('soldier', -0.92 - 0.27 * (i % 3) - 0.06 * row, 0.06 + 0.34 * row, 74, 'idle', 1 + 5 * i, 1)
    stand('swordmouse', 0.92 + 0.27 * (i % 3) + 0.05 * row, 0.02 + 0.34 * row, -74 - 8 * rng.random(), 'idle', 1 + 7 * i, 1.12)
for i in range(3):
    stand('musketeer', -1.83 - 0.26 * i, 0.30 + 0.12 * i, 72, 'idle', 4 * i, 1)
    stand('slinger', 1.80 + 0.26 * i, 0.32 + 0.1 * i, -72, 'idle', 5 * i, 1.1)
stand('cannon', -1.95, -0.32, 66, 'idle', 1, 1)
stand('ram', 1.90, -0.30, -66, 'idle', 1, 1)
stand('toys_keep', -3.0, 3.6, 20, unit=False)
stand('mice_keep', 3.0, 3.6, -20, unit=False)

# the tree's candles far behind, and the moon through the window
for _ in range(90):
    x = 3.4 * (rng.random() - 0.5)
    z = 0.15 + 2.2 * rng.random()
    if abs(x) < 1.7 * (1 - z / 2.9):
        glowing((0.1 + x, 5.6 + rng.random(), z), 0.018 + 0.014 * rng.random(), rng.choice([(1, 0.55, 0.18), (1, 0.62, 0.25), (1, 0.12, 0.08), (0.2, 0.5, 1), (0.3, 1, 0.4)]), 26)
lamp((-3.4, -2.6, 2.6), (0, 0, 0.2), 95, (1, 0.72, 0.42), 0.7)
lamp((3.6, 2.8, 2.8), (0.4, 0, 0.2), 130, (0.45, 0.62, 1), 1.0)
lamp((-3.0, 3.0, 2.0), (-0.6, 0, 0.3), 60, (1, 0.6, 0.3), 0.8)
lamp((0.6, -3.0, 0.9), (0.3, 0, 0.3), 9, (0.8, 0.85, 1), 2.5)

scene = bpy.context.scene
world = bpy.data.worlds.new('world')
scene.world = world
world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (0.010, 0.016, 0.040, 1)
camera = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
camera.location = (0, -3.4, 0.42)
camera.rotation_euler = (Vector((0, 0, 0.36)) - camera.location).to_track_quat('-Z', 'Y').to_euler()
camera.data.lens = 37
# their feet near the lower edge: a ribbon hangs over the upper one
camera.data.shift_y = 0.017
camera.data.sensor_width = 36
camera.data.dof.use_dof = True
camera.data.dof.focus_distance = 3.3
camera.data.dof.aperture_fstop = 0.28
bpy.context.collection.objects.link(camera)
scene.camera = camera
scene.render.engine = 'CYCLES'
try:
    preferences = bpy.context.preferences.addons['cycles'].preferences
    preferences.compute_device_type = 'OPTIX'
    preferences.get_devices()
    for device in preferences.devices:
        device.use = True
    scene.cycles.device = 'GPU'
except Exception as e:
    print('LOOK', e)
scene.cycles.samples = 400
scene.cycles.use_denoising = True
scene.render.resolution_x, scene.render.resolution_y = WIDE, HIGH
scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGB'
scene.view_settings.view_transform = 'AgX'
scene.view_settings.look = 'AgX - High Contrast'
scene.view_settings.exposure = 0.55
scene.render.filepath = f'{ASSETS}/textures/gui/poster.png'
bpy.ops.render.render(write_still=True)
