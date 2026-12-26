"""blender -b --factory-startup --python portraits.py -- <assets folder> <out folder> <dots> [toy...]: each toy as it is in the game, photographed
before nothing. For the interface's pictures, and for what is printed in the arcade."""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from mathutils import Vector

import kit

args = sys.argv[sys.argv.index('--') + 1:]
ASSETS, OUT, DOTS = os.path.abspath(args[0]), os.path.abspath(args[1]), int(args[2])
# how far each is turned to its left, and how far one looks down on it
SEEN = {'owl': (18, 10), 'frog': (16, 8), 'knight': (38, 8), 'vase': (22, 14), 'soldier': (18, 6), 'mouse': (32, 14), 'car': (40, 20), 'dragon': (32, 14), 'capsule': (20, 12)}


def lamp(at, strength, colour, wide, towards):
    obj = bpy.data.objects.new('lamp', bpy.data.lights.new('lamp', 'AREA'))
    obj.data.energy, obj.data.color, obj.data.size = strength, colour, wide
    obj.location = towards + Vector(at)
    obj.rotation_euler = (-Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(obj)


def photograph(name):
    scene = kit.fresh()
    bpy.ops.import_scene.gltf(filepath=f'{ASSETS}/es/sources/toy_{name}.glb')
    maps = {which: f'{ASSETS}/textures/toy/{name}{end}.png' for which, end in (('base', ''), ('normal', '_normal'), ('orm', '_orm'))}
    look = kit.finished(name, maps, 1.5)
    meshes = [o for o in scene.objects if o.type == 'MESH' and not o.name.startswith('Icosphere')]
    points = []
    for mesh in meshes:
        mesh.data.materials.clear()
        mesh.data.materials.append(look)
        points += [mesh.matrix_world @ v.co for v in mesh.data.vertices]
    turn, down = (math.radians(a) for a in SEEN[name])
    back = Vector((math.sin(turn) * math.cos(down), -math.cos(turn) * math.cos(down), math.sin(down)))
    right = Vector((math.cos(turn), math.sin(turn), 0))
    up = back.cross(right)
    us, vs = [p.dot(right) for p in points], [p.dot(up) for p in points]
    wide = max(max(us) - min(us), max(vs) - min(vs)) * 1.05
    middle = right * (max(us) + min(us)) / 2 + up * (max(vs) + min(vs)) / 2
    camera = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
    camera.data.type, camera.data.ortho_scale = 'ORTHO', wide
    camera.location = middle + back * 6
    camera.rotation_euler = back.to_track_quat('Z', 'Y').to_euler()
    bpy.context.collection.objects.link(camera)
    scene.camera = camera
    k = wide * wide
    lamp((-2.2 * wide, -2.6 * wide, 2.6 * wide), 330 * k, (1, 0.93, 0.82), wide, middle)
    lamp((2.8 * wide, -1.6 * wide, 1.0 * wide), 120 * k, (0.72, 0.80, 1), 2 * wide, middle)
    lamp((1.6 * wide, 2.4 * wide, 2.6 * wide), 420 * k, (1, 0.90, 0.95), wide, middle)
    world = bpy.data.worlds.new('world')
    scene.world = world
    world.use_nodes = True
    world.node_tree.nodes['Background'].inputs[0].default_value = (0.50, 0.48, 0.56, 1)
    scene.cycles.samples = 128
    scene.cycles.use_denoising = True
    scene.render.film_transparent = True
    scene.render.resolution_x = scene.render.resolution_y = DOTS
    scene.render.image_settings.file_format, scene.render.image_settings.color_mode = 'PNG', 'RGBA'
    scene.view_settings.view_transform = 'AgX'
    scene.view_settings.look = 'AgX - High Contrast'
    scene.view_settings.exposure = 0.25
    scene.render.filepath = f'{OUT}/{name}.png'
    bpy.ops.render.render(write_still=True)
    print('LOOK', name)


os.makedirs(OUT, exist_ok=True)
for toy in args[3:] or SEEN:
    photograph(toy)
