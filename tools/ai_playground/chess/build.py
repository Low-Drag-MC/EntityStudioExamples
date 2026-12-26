"""blender -b --factory-startup --python build.py -- <piece> <assets folder> [maps|model|all]: a piece as the game reads it.

Writes es/sources/<piece>.glb with its clips, and textures/piece/<piece>_*.png.
"""
import importlib
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kit

args = sys.argv[sys.argv.index('--') + 1:]
piece, assets = args[0], args[1]
what = (args + ['all'])[2] if len(args) > 2 else 'all'
start = time.time()
kit.fresh()
module, moves = importlib.import_module(piece), importlib.import_module(piece + '_moves')
parts = kit.Parts()
module.model(parts)
mesh = parts.joined(piece)
top = max(v.co.z for v in mesh.data.vertices)
kit.unwrap(mesh)
if what != 'model':
    kit.bake_all(mesh, piece, f'{assets}/textures/piece', 1024, top / 2.0)
    print('LOOK', piece, 'baked', round(time.time() - start, 1))
if what != 'maps':
    kit.dress(mesh, kit.bpy.data.materials.new('statue'))
    armature = kit.rig(piece, module.BODY.bones)
    kit.bind(mesh, armature)
    for clip in moves.clips():
        kit.write_clip(armature, clip, lambda t, c=clip: module.BODY.pose(c.at(t, moves.STAND)), moves.SWINGS)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/{piece}.glb', [armature, mesh])
print('LOOK', piece, 'done', round(time.time() - start, 1), 'height', round(top, 3))
