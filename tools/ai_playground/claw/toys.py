"""blender -b --factory-startup --python toys.py -- <assets folder> [toy...]: the toys as the game reads them.

Writes es/sources/toy_<name>.glb and textures/toy/<name>*.png. They are built four times as large as they are; their bones are the parts of
claw/toys.json, which is also what they are made of for the machine: a changed table and a changed model cannot disagree.
Set LOOK to a folder for a picture of each as well."""
import importlib
import json
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
from mathutils import Matrix, Vector

import kit

SMALL = 0.25
# faces, and how fine its pictures are
TOYS = {'owl': (7000, 768), 'frog': (8500, 768), 'knight': (8500, 768), 'vase': (7500, 1024), 'soldier': (8000, 768), 'mouse': (8500, 768), 'car': (7500, 768),
        'dragon': (15000, 1024), 'capsule': (3500, 512)}


def thinned(mesh, faces):
    have = sum(len(p.vertices) - 2 for p in mesh.data.polygons)
    if have > faces:
        mod = mesh.modifiers.new('fewer', 'DECIMATE')
        mod.ratio = faces / have
        kit.apply(mesh)
        kit.shade(mesh, 55)
    return sum(len(p.vertices) - 2 for p in mesh.data.polygons)


def build(name, kind, assets):
    start = time.time()
    kit.fresh()
    parts = kit.Parts(3)
    importlib.import_module(name).model(parts)
    mesh = parts.joined('toy_' + name)
    faces, res = TOYS[name]
    faces = thinned(mesh, faces)
    kit.unwrap(mesh, 0.004)
    maps = kit.bake_all(mesh, name, f'{assets}/textures/toy', res, 1.0)
    while mesh.data.color_attributes:
        mesh.data.color_attributes.remove(mesh.data.color_attributes[0])
    look = os.environ.get('LOOK')
    if look:
        kit.dress(mesh, kit.finished(name + '_done', maps))
        kit.studio()
        wide = max(max(abs(v.co.x), abs(v.co.y), v.co.z * 0.55) for v in mesh.data.vertices)
        for shot, at in (('front', (1.3, -4.0, 2.0)), ('back', (-1.6, 3.8, 2.4))):
            kit.shoot(f'{os.path.abspath(look)}/{name}_{shot}.png', tuple(wide * a for a in at), (0, 0, wide * 0.8), 62, (640, 640), 24)
        for obj in [o for o in bpy.data.objects if o != mesh]:
            bpy.data.objects.remove(obj)
    kit.dress(mesh, bpy.data.materials.new('toy_' + name))
    mesh.data.transform(Matrix.Scale(SMALL, 4))
    bones = {}
    for part in kind['parts']:
        x, y, z = part['at']
        at = Vector((x, -z, y))
        bones[part['name']] = (at, at + Vector((0, 0, 0.05)), part.get('to'))
    held = {g.name for g in mesh.vertex_groups}
    assert held == set(bones), f'{name}: hangs from {sorted(held)}, has {sorted(bones)}'
    armature = kit.rig(f'toy_{name}_rig', bones)
    kit.bind(mesh, armature)
    os.makedirs(f'{assets}/es/sources', exist_ok=True)
    kit.export(f'{assets}/es/sources/toy_{name}.glb', [armature, mesh])
    print('LOOK', name, faces, 'triangles', round(time.time() - start, 1), 's')


args = sys.argv[sys.argv.index('--') + 1:]
folder = os.path.abspath(args[0])
kit.DRAWN['folder'] = os.path.abspath(os.environ.get('DRAWN', 'build/claw'))
with open(f'{folder}/claw/toys.json', encoding='utf-8') as file:
    KINDS = {kind['id']: kind for kind in json.load(file)['kinds']}
for toy in args[1:] or TOYS:
    build(toy, KINDS[toy], folder)
