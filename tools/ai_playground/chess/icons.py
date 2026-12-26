"""blender ... icons.py -- <assets folder>: the pieces' portraits for the interface, in both courts' colours, from their maps.

Also mark.glb, the square of light laid over a square of the board: two blocks wide, its picture drawn by a shader.
"""
import importlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bmesh
import bpy

import kit

SIZE = 128
# how high the camera looks, as a part of the piece's height, and how much of it is in the picture
LOOKS = {'pawn': (0.74, 0.62), 'rook': (0.70, 0.72), 'bishop': (0.76, 0.62), 'queen': (0.77, 0.62), 'king': (0.76, 0.60),
         'knight': (0.70, 0.86)}


def portraits(piece, assets):
    kit.fresh()
    parts = kit.Parts()
    importlib.import_module(piece).model(parts)
    obj = parts.joined(piece)
    kit.unwrap(obj)
    top = max(v.co.z for v in obj.data.vertices)
    kit.studio(False)
    scene = bpy.context.scene
    scene.render.film_transparent = True
    scene.render.image_settings.color_mode = 'RGBA'
    folder = f'{assets}/textures/piece/{piece}_'
    high, part = LOOKS[piece]
    far = 6.0
    for court in ('ivory', 'ember'):
        maps = {name: bpy.data.images.load(f'{folder}{name}.png') for name in ('normal', 'orm', court, court + '_glow')}
        kit.dress(obj, kit.finished(court, maps, court))
        lens = 36 * far / (top * part)
        side = -0.42 if piece == 'knight' else 0.34
        kit.shoot(f'{assets}/textures/gui/{piece}_{court}.png', (side * far, -far * 0.93, top * high + 0.6), (0, -0.08, top * high), lens,
                  (SIZE, SIZE), 64)


def mark(assets):
    kit.fresh()
    mesh = bpy.data.meshes.new('mark')
    bm = bmesh.new()
    corners = [bm.verts.new((x, y, 0)) for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
    face = bm.faces.new(corners)
    uv = bm.loops.layers.uv.new('uv')
    for loop, at in zip(face.loops, ((0, 0), (1, 0), (1, 1), (0, 1))):
        loop[uv].uv = at
    bm.to_mesh(mesh)
    bm.free()
    mesh.materials.append(bpy.data.materials.new('mark'))
    obj = bpy.data.objects.new('mark', mesh)
    bpy.context.scene.collection.objects.link(obj)
    kit.select([obj])
    bpy.ops.export_scene.gltf(filepath=f'{assets}/es/sources/mark.glb', export_format='GLB', export_yup=True, use_selection=True,
                              export_animations=False, export_skins=False)


if __name__ == '__main__':
    assets = sys.argv[sys.argv.index('--') + 1]
    os.makedirs(f'{assets}/textures/gui', exist_ok=True)
    mark(assets)
    for piece in LOOKS:
        portraits(piece, assets)
        print('LOOK', piece)
