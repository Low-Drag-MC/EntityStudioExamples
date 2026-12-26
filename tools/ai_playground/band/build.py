"""blender -b --factory-startup --python build.py -- <model> <assets folder> [size]: one of the band as the game reads it.

Writes es/sources/<model>.glb with its clips and its shapes, and textures/<model>/<model>*.png. Always both: the unwrapping
does not come out the same twice.
"""
import importlib
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np

import kit

args = sys.argv[sys.argv.index('--') + 1:]
name, assets = args[0], args[1]
size = int(args[2]) if len(args) > 2 else 2048
start = time.time()


def say(text):
    print('LOOK', name, text, round(time.time() - start, 1))


kit.fresh()
module, moves = importlib.import_module(name), importlib.import_module(name + '_moves')
parts = kit.Parts()
module.model(parts)
mesh = parts.joined(name)
kit.unwrap(mesh, 0.0016)
kit.bake_all(mesh, name, f'{assets}/textures/{name}', size, 1.0)
say('baked')
rest = np.empty(len(mesh.data.vertices) * 3, dtype=np.float32)
mesh.data.vertices.foreach_get('co', rest)
shapes = {}
slots = [slot.material.name for slot in mesh.material_slots]
for shape, (stuff, change) in module.SHAPES.items():
    own = slots.index(stuff)
    places = rest.reshape(-1, 3).copy()
    for i in {v for p in mesh.data.polygons if p.material_index == own for v in p.vertices}:
        places[i] = change(kit.Vector(places[i]))
    shapes[shape] = places.ravel()
mesh.name = mesh.data.name = name
# its colours are in its pictures now
while mesh.data.color_attributes:
    mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
kit.dress(mesh, kit.bpy.data.materials.new(name))
if shapes:
    mesh.shape_key_add(name='Basis')
    for shape, places in shapes.items():
        key = mesh.shape_key_add(name=shape)
        key.data.foreach_set('co', places)
        key.value = 0.0
armature = kit.rig(name + '_rig', module.BODY.bones)
kit.bind(mesh, armature)
for clip in moves.clips():
    kit.write_clip(armature, clip, lambda t, c=clip: module.BODY.pose(c.at(t, moves.STAND)), moves.SWINGS)
os.makedirs(f'{assets}/es/sources', exist_ok=True)
kit.export(f'{assets}/es/sources/{name}.glb', [armature, mesh])
say('done')
