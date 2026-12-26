"""The interface's portraits: every unit, building and heap as it is in the game, photographed for its picture.

blender -b -P portraits.py -- <assets folder> [names...]
"""
import math
import os
import sys

import bpy
from mathutils import Vector

ASSETS = sys.argv[sys.argv.index('--') + 1]
ONLY = sys.argv[sys.argv.index('--') + 2:]
SIZE = 192
# the part of its height that is shown, from the top, and how far it is turned
BUSTS = {'soldier': 0.62, 'musketeer': 0.62, 'nutcracker': 0.66, 'gatherer': 0.80, 'swordmouse': 0.72, 'slinger': 0.76, 'mouse_king': 0.70, 'robot': 0.92}
WHOLE = ['cannon', 'ram', 'buttons', 'matches'] + [f'{side}_{house}' for side in ('toys', 'mice') for house in ('keep', 'barracks', 'workshop', 'tower', 'supply')]
UNITS = list(BUSTS) + ['cannon', 'ram']


def material(folder, name):
    """The game's own pictures; the first has 1 less its glow in its alpha."""
    made = bpy.data.materials.new(name)
    made.use_nodes = True
    nodes, links = made.node_tree.nodes, made.node_tree.links
    shader = nodes['Principled BSDF']

    def picture(suffix, raw):
        node = nodes.new('ShaderNodeTexImage')
        node.image = bpy.data.images.load(f'{ASSETS}/textures/{folder}/{name}{suffix}.png')
        node.image.alpha_mode = 'CHANNEL_PACKED'
        node.image.colorspace_settings.name = 'Non-Color' if raw else 'sRGB'
        return node

    base = picture('', False)
    links.new(base.outputs['Color'], shader.inputs['Base Color'])
    glow = nodes.new('ShaderNodeMath')
    glow.operation = 'SUBTRACT'
    glow.inputs[0].default_value = 1
    links.new(base.outputs['Alpha'], glow.inputs[1])
    links.new(base.outputs['Color'], shader.inputs['Emission Color'])
    links.new(glow.outputs[0], shader.inputs['Emission Strength'])
    orm = nodes.new('ShaderNodeSeparateColor')
    links.new(picture('_orm', True).outputs['Color'], orm.inputs[0])
    links.new(orm.outputs['Green'], shader.inputs['Roughness'])
    links.new(orm.outputs['Blue'], shader.inputs['Metallic'])
    bend = nodes.new('ShaderNodeNormalMap')
    links.new(picture('_normal', True).outputs['Color'], bend.inputs['Color'])
    links.new(bend.outputs['Normal'], shader.inputs['Normal'])
    return made


def light(at, strength, colour, wide, towards):
    lamp = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'AREA'))
    lamp.data.energy, lamp.data.color, lamp.data.size = strength, colour, wide
    lamp.location = towards + Vector(at)
    lamp.rotation_euler = (-Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(lamp)


def photograph(name):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=f'{ASSETS}/es/sources/{name}.glb')
    unit = name in UNITS
    look = material('unit' if unit else 'thing', name)
    scene = bpy.context.scene
    meshes = [o for o in scene.objects if o.type == 'MESH' and not o.name.startswith('Icosphere')]
    for obj in scene.objects:
        if obj.type == 'ARMATURE' and obj.animation_data:
            idle = next((a for a in bpy.data.actions if a.name.startswith('idle')), None)
            for track in obj.animation_data.nla_tracks:
                track.mute = True
            if idle:
                obj.animation_data.action = idle
                if hasattr(obj.animation_data, 'action_slot') and idle.slots:
                    obj.animation_data.action_slot = idle.slots[0]
    scene.frame_set(1)
    bpy.context.view_layer.update()
    points = []
    seen = bpy.context.evaluated_depsgraph_get()
    for mesh in meshes:
        mesh.data.materials.clear()
        mesh.data.materials.append(look)
        done = mesh.evaluated_get(seen)
        points += [done.matrix_world @ v.co for v in done.to_mesh().vertices]
    turn, down = math.radians(28 if unit else 32), math.radians(12 if unit else 30)
    back = Vector((math.sin(turn) * math.cos(down), -math.cos(turn) * math.cos(down), math.sin(down)))
    right = Vector((math.cos(turn), math.sin(turn), 0))
    up = back.cross(right)
    top, foot = max(p.z for p in points), min(p.z for p in points)
    shown = [p for p in points if p.z > top - (top - foot) * BUSTS.get(name, 1)]
    us, vs = [p.dot(right) for p in shown], [p.dot(up) for p in shown]
    wide = max(max(us) - min(us), max(vs) - min(vs)) * 1.04
    middle = right * (max(us) + min(us)) / 2 + up * (max(vs) + min(vs)) / 2
    if name in BUSTS:
        # cut off below, never above
        wide = max(max(vs) - min(vs), 0.86 * (max(us) - min(us))) * 1.03
        middle = right * (max(us) + min(us)) / 2 + up * (max(vs) + 0.015 * wide - wide / 2)
    camera = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
    camera.data.type, camera.data.ortho_scale = 'ORTHO', wide
    camera.location = middle + back * 6
    camera.rotation_euler = back.to_track_quat('Z', 'Y').to_euler()
    bpy.context.collection.objects.link(camera)
    scene.camera = camera
    k = wide * wide
    light((-2.2 * wide, -2.6 * wide, 2.6 * wide), 330 * k, (1, 0.87, 0.68), wide, middle)
    light((2.8 * wide, -1.6 * wide, 1.0 * wide), 90 * k, (0.62, 0.76, 1), 2 * wide, middle)
    light((1.6 * wide, 2.4 * wide, 2.6 * wide), 330 * k, (1, 0.92, 0.82), wide, middle)
    world = bpy.data.worlds.new('world')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[0].default_value = (0.42, 0.42, 0.50, 1)
    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 96
    scene.cycles.use_denoising = True
    scene.render.film_transparent = True
    scene.render.resolution_x = scene.render.resolution_y = SIZE
    scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGBA'
    scene.view_settings.view_transform = 'AgX'
    scene.view_settings.look = 'AgX - High Contrast'
    scene.view_settings.exposure = 0.1
    scene.render.filepath = f'{ASSETS}/textures/gui/{name}.png'
    bpy.ops.render.render(write_still=True)


for name in ONLY or UNITS + [n for n in WHOLE if n not in UNITS]:
    photograph(name)
