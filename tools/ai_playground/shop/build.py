"""blender -b --factory-startup --python build.py -- <model> <assets folder> [maps|model|all]: a body as the game reads it.

Writes es/sources/<model>.glb with its clips and its shapes, and textures/<model>/<model>*.png.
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
what = args[2] if len(args) > 2 else 'all'
start = time.time()


def say(text):
    print('LOOK', name, text, round(time.time() - start, 1))


kit.fresh()
module, moves = importlib.import_module(name), importlib.import_module(name + '_moves')


def shaped(**shape):
    parts = kit.Parts()
    module.model(parts, **shape)
    return parts.joined(name)


mesh = shaped()
kit.unwrap(mesh, 0.0016)
if what != 'model':
    kit.bake_all(mesh, name, f'{assets}/textures/{name}', 2048, 1.0)
    say('baked')
if what != 'maps':
    others = {}
    for shape in module.SHAPES:
        other = shaped(**{shape: 1.0})
        places = np.empty(len(other.data.vertices) * 3, dtype=np.float32)
        other.data.vertices.foreach_get('co', places)
        assert len(places) == len(mesh.data.vertices) * 3, f'{shape} has other points'
        others[shape] = places
        kit.bpy.data.objects.remove(other)
    mesh.name = mesh.data.name = name
    kit.dress(mesh, kit.bpy.data.materials.new(name))
    mesh.shape_key_add(name='Basis')
    for shape, places in others.items():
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
